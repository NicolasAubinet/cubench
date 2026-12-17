package com.cube.nanotimer.smartcube.drivers;

import com.cube.nanotimer.smartcube.cube.CubieCube;
import com.cube.nanotimer.smartcube.cube.TwoByTwo;
import com.cube.nanotimer.smartcube.model.CubeMove;
import com.cube.nanotimer.smartcube.model.CubeState;
import com.cube.nanotimer.smartcube.model.Face;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Pure decoder for the Giiker Super Cube, also sold by Xiaomi as the Mi Smart Magic Cube, after
 * csTimer's {@code giikercube.js} (GPL-3.0). No BLE/Android dependencies.
 *
 * <p>The cube is authoritative: every packet is 20 bytes carrying the full state and the last turns,
 * newest first. Read as nibbles:
 *
 * <pre>
 *  0-7    corner in each slot, 1-8
 *  8-15   corner twists, 1-3
 *  16-27  edge in each slot, 1-12
 *  28-30  edge flips, one bit each
 *  32-39  last four turns, a face and an amount each
 * </pre>
 *
 * <p>Later firmware scrambles the first 18 bytes and spends the last two on saying so, which leaves
 * room for two turns instead of four.
 *
 * <p>Nothing in a packet says when a turn was made or numbers it, so turns are dated by their
 * arrival, and a lost packet shows only as a state the newest turn does not explain. The older turns
 * are then replayed before it, as many as it takes to get from the last known state to this one.
 *
 * <p>The 2x2x2 fills in the corners alone, and counts them from the other end: held white up and
 * green in front, its numbers are those of a 3x3x3 with blue in front. Its core is fixed to the
 * corner at the back, left and bottom, so that one never moves and every turn is one of U, R and F,
 * the far halves reading as the near ones. The turns are worked out from the states, which makes up
 * for more lost packets than the history does. It is reported as a 3x3x3 turned the same way, see
 * {@link TwoByTwo}.
 */
public final class GiikerParser {

  /** Commands, one byte each. The battery is answered by the same byte followed by the level. */
  public static final int OP_RESET = 0xA1;
  public static final int OP_BATTERY = 0xB5;

  private static final int PACKET_BYTES = 20;

  private static final int SCRAMBLED_BYTES = 18;
  private static final int SCRAMBLED_MARK = 0xA7; // at byte 18, where a clear packet has a turn
  private static final int[] KEY = {
    176, 81, 104, 224, 86, 137, 237, 119, 38, 26, 193, 161, 210, 126, 150, 81, 93, 13,
    236, 249, 89, 235, 88, 24, 113, 81, 214, 131, 130, 199, 2, 169, 39, 165, 171, 41,
  };

  /** Nibble offsets into a decoded packet. */
  private static final int CORNER_TWISTS = 8;
  private static final int EDGES = 16;
  private static final int EDGE_FLIPS = 28;
  private static final int TURNS = 32;

  /** Facelets of each corner slot, in the cube's own order: DFR, URF, UFL, ... */
  private static final int[][] C_FACELET = {
    {26, 15, 29}, {20, 8, 9}, {18, 38, 6}, {24, 27, 44},
    {51, 35, 17}, {45, 11, 2}, {47, 0, 36}, {53, 42, 33},
  };

  /** Facelets of each edge slot, in the cube's own order: FD, FR, FU, ... */
  private static final int[][] E_FACELET = {
    {25, 28}, {23, 12}, {19, 7}, {21, 41}, {32, 16}, {5, 10},
    {3, 37}, {30, 43}, {52, 34}, {48, 14}, {46, 1}, {50, 39},
  };

  /** Twists count the other way round in every second corner slot. */
  private static final int[] TWIST_SIGN = {-1, 1, -1, 1, 1, -1, 1, -1};

  private static final String FACES = "URFDLB";
  private static final Face[] FACE_BY_CODE = {null, Face.B, Face.D, Face.L, Face.U, Face.R, Face.F};

  /** How many turns apart two states of a 2x2x2 are looked at. Past this, only the state is told. */
  private static final int MAX_TURNS_APART = 3;

  private final boolean twoByTwo;
  private int[] lastPacket; // decoded, null before any
  private CubieCube known; // where the cube stood after the last packet, null before any
  private long lastStampMs;

  /** For the 3x3x3. */
  public GiikerParser() {
    this(false);
  }

  public GiikerParser(boolean twoByTwo) {
    this.twoByTwo = twoByTwo;
  }

  /** One turn of the history: {@code quarters} is 1 or 2, negative when counter-clockwise. */
  private static final class Turn {
    private final Face face;
    private final int quarters;

    Turn(Face face, int quarters) {
      this.face = face;
      this.quarters = quarters;
    }

    void undo(CubieCube cube) {
      for (int i = 0; i < Math.abs(quarters); i++) {
        cube.applyMove(face, quarters > 0);
      }
    }
  }

  /** The cube now stands in {@code state}, whatever it last said. */
  public synchronized void setState(CubeState state) {
    CubieCube cube = new CubieCube();
    known = cube.fromFacelet(state.getFacelets()) ? cube : null;
  }

  /** A value of the state characteristic, read or notified. */
  public synchronized List<GiikerEvent> parseState(int[] raw, long hostTimeMs) {
    int[] packet = decode(raw);
    CubieCube reported = packet == null ? null : readState(packet);
    if (reported == null) {
      return List.of();
    }
    if (twoByTwo) {
      return followTwoByTwo(reported, hostTimeMs);
    }
    List<Turn> turns = readTurns(packet);
    int made = countMade(packet, turns, reported);
    lastPacket = packet;
    known = reported;
    if (made == 0) {
      return List.of(new GiikerEvent.StateEvent(new CubeState(reported.toFaceCube())));
    }
    return replay(turns.subList(0, made), reported, hostTimeMs);
  }

  private List<GiikerEvent> followTwoByTwo(CubieCube reported, long hostTimeMs) {
    List<TwoByTwo.Quarter> made = known == null
        ? null : TwoByTwo.turnsBetween(known, reported, MAX_TURNS_APART);
    if (made == null) {
      known = TwoByTwo.held(reported); // the first state, or too many turns lost to tell which
    }
    if (made == null || made.isEmpty()) {
      return List.of(new GiikerEvent.StateEvent(new CubeState(known.toFaceCube())));
    }
    List<GiikerEvent> events = new ArrayList<>();
    for (int i = 0; i < made.size(); i++) {
      TwoByTwo.Quarter turn = made.get(i);
      known.applyMove(turn.getFace(), turn.isPrime());
      if (TwoByTwo.isSolved(known)) {
        known = new CubieCube(); // the edges were carried along, and are not there to be unsolved
      }
      events.add(moveEvent(turn.getFace(), turn.isPrime(), known, made.size() - 1 - i, hostTimeMs));
    }
    return events;
  }

  /** A value of the control characteristic, where the answers to the commands arrive. */
  public List<GiikerEvent> parseControl(int[] raw) {
    if (raw.length < 2 || raw[0] != OP_BATTERY) {
      return List.of();
    }
    return List.of(new GiikerEvent.BatteryEvent(Math.min(100, raw[1])));
  }

  /** How many of {@code turns}, newest first, were made since the last packet. */
  private int countMade(int[] packet, List<Turn> turns, CubieCube reported) {
    if (known == null || turns.isEmpty() || isRepeat(packet, reported)) {
      return 0;
    }
    CubieCube walk = copy(reported);
    for (int i = 0; i < turns.size(); i++) {
      turns.get(i).undo(walk);
      if (walk.equals(known)) {
        return i + 1;
      }
    }
    // More turns went missing than the history goes back. The newest is still a turn just made,
    // and the state it comes with puts right whatever the others did.
    return reported.equals(known) ? 0 : 1;
  }

  /**
   * Whether this packet only says again where the cube stands: a read, or the notification some
   * cubes send on being subscribed to. Its history holds turns already reported, or made before
   * connecting, which must not be counted twice.
   */
  private boolean isRepeat(int[] packet, CubieCube reported) {
    if (Arrays.equals(packet, lastPacket)) {
      return true;
    }
    return reported.equals(known) && lastPacket != null && Arrays.equals(
        Arrays.copyOfRange(packet, TURNS, packet.length),
        Arrays.copyOfRange(lastPacket, TURNS, lastPacket.length));
  }

  /** {@code made}, newest first, as quarter turns in the order they were made, up to {@code end}. */
  private List<GiikerEvent> replay(List<Turn> made, CubieCube end, long hostTimeMs) {
    CubieCube walk = copy(end);
    int left = 0;
    for (Turn turn : made) {
      turn.undo(walk);
      left += Math.abs(turn.quarters);
    }
    List<GiikerEvent> events = new ArrayList<>();
    for (int i = made.size() - 1; i >= 0; i--) {
      Turn turn = made.get(i);
      boolean prime = turn.quarters < 0;
      for (int quarter = 0; quarter < Math.abs(turn.quarters); quarter++) {
        left--;
        walk.applyMove(turn.face, prime);
        events.add(moveEvent(turn.face, prime, walk, left, hostTimeMs));
      }
    }
    return events;
  }

  /**
   * One quarter turn, with {@code left} more to come from the same packet. All of them arrived at
   * once, so they are set just before the arrival: the last one, which is what a solve is stopped
   * on, keeps the time it really came in at.
   */
  private GiikerEvent moveEvent(Face face, boolean prime, CubieCube after, int left,
      long hostTimeMs) {
    lastStampMs = Math.max(hostTimeMs - left, lastStampMs + 1);
    return new GiikerEvent.MoveEvent(
        new CubeMove(face, prime, lastStampMs, left == 0 ? hostTimeMs : null),
        new CubeState(after.toFaceCube()));
  }

  /** The packet as nibbles, unscrambled and without the bytes that say how; null if not one. */
  private static int[] decode(int[] raw) {
    if (raw.length != PACKET_BYTES) {
      return null;
    }
    boolean scrambled = raw[SCRAMBLED_BYTES] == SCRAMBLED_MARK;
    int length = scrambled ? SCRAMBLED_BYTES : PACKET_BYTES;
    int first = raw[PACKET_BYTES - 1] >> 4;
    int second = raw[PACKET_BYTES - 1] & 0x0F;
    int[] nibbles = new int[length * 2];
    for (int i = 0; i < length; i++) {
      int value = scrambled ? (raw[i] + KEY[i + first] + KEY[i + second]) & 0xFF : raw[i];
      nibbles[i * 2] = value >> 4;
      nibbles[i * 2 + 1] = value & 0x0F;
    }
    return nibbles;
  }

  /** The state, or null unless every piece is there once, as in a packet that is corrupt. */
  private CubieCube readState(int[] packet) {
    if (!isPermutation(packet, 0, 8) || !twoByTwo && !isPermutation(packet, EDGES, 12)) {
      return null;
    }
    char[] facelets = new char[54];
    for (int i = 0; i < 54; i++) {
      // The centres, and the edges of a 2x2x2; every other one is written below.
      facelets[i] = FACES.charAt(i / 9);
    }
    for (int slot = 0; slot < 8; slot++) {
      int twist = packet[CORNER_TWISTS + slot];
      if (twist > 3) {
        return null;
      }
      place(facelets, corner(slot), corner(packet[slot] - 1),
          (3 + twist * TWIST_SIGN[slot]) % 3);
    }
    for (int slot = 0; slot < (twoByTwo ? 0 : 12); slot++) {
      int flip = packet[EDGE_FLIPS + slot / 4] >> (3 - slot % 4) & 1;
      place(facelets, E_FACELET[slot], E_FACELET[packet[EDGES + slot] - 1], flip);
    }
    CubieCube cube = new CubieCube();
    return cube.fromFacelet(new String(facelets)) ? cube : null;
  }

  /**
   * The facelets of a corner by the cube's number for it. Half a turn about the vertical axis, which
   * is what the 2x2x2 is off by, swaps the first of the table with the last, and so on inwards.
   */
  private int[] corner(int number) {
    return C_FACELET[twoByTwo ? C_FACELET.length - 1 - number : number];
  }

  private static void place(char[] facelets, int[] slot, int[] piece, int orientation) {
    for (int i = 0; i < slot.length; i++) {
      facelets[slot[(i + orientation) % slot.length]] = FACES.charAt(piece[i] / 9);
    }
  }

  private static boolean isPermutation(int[] packet, int offset, int count) {
    int seen = 0;
    for (int i = 0; i < count; i++) {
      seen |= 1 << packet[offset + i];
    }
    return seen == ((1 << count) - 1) << 1; // 1 to count, each once
  }

  /** The turns in the history, newest first, ending where it was not filled yet. */
  private static List<Turn> readTurns(int[] packet) {
    List<Turn> turns = new ArrayList<>();
    for (int i = TURNS; i < packet.length; i += 2) {
      int quarters = quarters(packet[i + 1]);
      if (packet[i] < 1 || packet[i] >= FACE_BY_CODE.length || quarters == 0) {
        break;
      }
      turns.add(new Turn(FACE_BY_CODE[packet[i]], quarters));
    }
    return turns;
  }

  /** A half turn has a code for each direction. */
  private static int quarters(int amount) {
    switch (amount) {
      case 1: return 1;
      case 2: return 2;
      case 3: return -1;
      case 9: return -2;
      default: return 0;
    }
  }

  private static CubieCube copy(CubieCube cube) {
    return cube.multiply(new CubieCube());
  }
}
