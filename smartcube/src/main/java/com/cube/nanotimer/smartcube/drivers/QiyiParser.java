package com.cube.nanotimer.smartcube.drivers;

import com.cube.nanotimer.smartcube.crypto.Aes128;
import com.cube.nanotimer.smartcube.cube.CubeStateCorrection;
import com.cube.nanotimer.smartcube.cube.CubieCube;
import com.cube.nanotimer.smartcube.model.CubeMove;
import com.cube.nanotimer.smartcube.model.CubeState;
import com.cube.nanotimer.smartcube.model.Face;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Pure decoder + protocol parser for the QiYi Smart Cube ({@code QY-QYSC}) and the Tornado V4
 * ({@code XMD-TornadoV4-i}, same protocol), from the reverse-engineered spec at
 * {@code codeberg.org/Flying-Toast/qiyi_smartcube_protocol} and csTimer's {@code qiyicube.js}
 * (GPL-3.0). No BLE/Android dependencies.
 *
 * <p>Unlike every other brand here, <b>the cube is authoritative</b>: each state change carries the
 * full facelet state, so there is no move tracking, no serial, and consequently no desync to detect
 * or heal. The move byte is informational — the state is the truth.
 *
 * <p>A state change can still go missing on the way (a fast double turn arriving as one quarter, a
 * pair-insert turn gone, seen in two user reports on 2.2.2). Each one carries the cube's last moves
 * with their timestamps, 5 bytes each from offset 86 down, as csTimer reads them, so the turns
 * dated after the previous packet are replayed before the current one. They are kept only when
 * undoing them from the reported state lands exactly on the state the previous packet gave.
 *
 * <p>A state can also be ahead of every record: report 8b7c5478 (2.2.2 build 91) auto-stopped
 * solved with the closing turn of its PLL missing, most likely a needs-ACK sent on the turn before
 * (no raw capture). Up to two turns no record names are then added, dated at the packet, after the
 * packet's own turn where either order fits. An inferred path must never pass through solved:
 * each intermediate state reaches the timer and can end a solve. Check against the user's
 * solved reference while keeping the packet history and emitted states in the firmware's frame.
 *
 * <p>A turn can also come in no packet at all until the next one, which never comes after the
 * solving turn. {@code QiyiCube} asks for the state once the cube goes quiet, and a reply ahead of
 * the known state by up to two turns gives them, unnamed.
 */
public final class QiyiParser {

  /** The QiYi key is fixed firmware-wide — no MAC derivation (the MAC is App Hello payload only). */
  public static final int[] FIXED_KEY = {
    0x57, 0xB1, 0xF9, 0xAB, 0xCD, 0x5A, 0xE8, 0xA7,
    0x9C, 0xB9, 0x8C, 0xE7, 0x57, 0x8C, 0x51, 0x08,
  };

  /** Cube&rarr;app opcodes, at byte 2 of a decoded message. */
  public static final int OP_CUBE_HELLO = 0x02;
  public static final int OP_STATE_CHANGE = 0x03;
  public static final int OP_SYNC_CONFIRMATION = 0x04;
  public static final int OP_CURRENT_STATE = 0x05;

  private static final int MSG_HEADER = 0xFE;

  /** App Hello content, less the trailing MAC. */
  private static final int[] APP_HELLO_PREFIX = {
    0x00, 0x6B, 0x01, 0x00, 0x00, 0x22, 0x06, 0x00, 0x02, 0x08, 0x00,
  };

  /**
   * Facelet nibble to face letter: 0=orange(L) 1=red(R) 2=yellow(D) 3=white(U) 4=green(F)
   * 5=blue(B).
   */
  private static final String FACE_BY_COLOUR = "LRDUFB";

  /**
   * Move byte {@code 1..12}, in the cube's order: L then R then D then U then F then B, each
   * counter-clockwise before clockwise. An odd code is therefore the prime turn.
   */
  private static final Face[] FACE_BY_CODE = {
    null, Face.L, Face.L, Face.R, Face.R, Face.D, Face.D,
    Face.U, Face.U, Face.F, Face.F, Face.B, Face.B,
  };

  /** Byte offsets into a decoded message. */
  private static final int TS_OFFSET = 3; // u32 big-endian, 1.6 ticks to the millisecond
  private static final int STATE_OFFSET = 7; // 27 bytes -> 54 facelet nibbles
  private static final int MOVE_OFFSET = 34; // state change only
  private static final int BATTERY_OFFSET = 35;
  private static final int NEEDS_ACK_OFFSET = 91; // state change only
  private static final int HISTORY_RECORD = 5; // u32 timestamp + move byte, newest at offset 86
  private static final int HISTORY_DEPTH = 9;
  private static final int MAX_UNREPORTED = 2; // turns a packet's state may be ahead of its records
  private static final long MAX_REPLY_TICKS = 8000; // 5 s: a state reply dated past this is not trusted

  private final Aes128 aes = new Aes128(FIXED_KEY);
  private final CubeClock clock = new CubeClock();
  private final int[] mac;

  private int batteryLevel = 0;
  private boolean batteryReported; // so a genuine 0% is still reported once
  private long lastTicks = -1; // cube time of the previous packet, -1 before any
  private CubieCube known; // state the previous packet gave
  private boolean forcedSolved; // a poll must not undo the firmware's solved flag
  private volatile CubeStateCorrection correction = CubeStateCorrection.none();

  public QiyiParser(int[] macBytes) {
    this.mac = macBytes.clone();
  }

  public int getBatteryLevel() {
    return batteryLevel;
  }

  void setRecoveryCorrection(CubeStateCorrection correction) {
    this.correction = correction;
  }

  CubeState corrected(CubeState reported) {
    return correction.apply(reported);
  }

  /**
   * The first thing the app must write. The cube ignores everything — and reports nothing — until
   * it has been told its own MAC.
   */
  public int[] encodeAppHello() {
    int[] content = new int[APP_HELLO_PREFIX.length + 6];
    System.arraycopy(APP_HELLO_PREFIX, 0, content, 0, APP_HELLO_PREFIX.length);
    for (int i = 0; i < 6; i++) {
      content[APP_HELLO_PREFIX.length + i] = mac[5 - i];
    }
    return encodeMessage(content);
  }

  /** Ask the cube for its current state; answered with {@link #OP_CURRENT_STATE}. */
  public int[] encodeRequestState() {
    return encodeMessage(new int[] {5, 5, 5, 5, 5});
  }

  public List<QiyiEvent> parse(int[] raw, long hostTimeMs) {
    int[] msg = mapBlocks(raw, false);
    // Length-bounded from here down: this decodes raw radio input, and a truncated notification
    // must not throw out of the BLE stream handler.
    if (msg.length < 4 || msg[0] != MSG_HEADER) {
      return List.of();
    }
    int length = msg[1];
    if (length < 5 || length > msg.length) {
      return List.of();
    }
    int crc = msg[length - 2] | (msg[length - 1] << 8);
    if (crc16Modbus(msg, length - 2) != crc) {
      return List.of();
    }

    switch (msg[2]) {
      case OP_CUBE_HELLO:
        return parseHello(msg, length);
      case OP_STATE_CHANGE:
        return parseStateChange(msg, length, hostTimeMs);
      case OP_CURRENT_STATE:
        return parseCurrentState(msg, length, hostTimeMs);
      default:
        return List.of(); // including OP_SYNC_CONFIRMATION, which is only ever seen as a reply
    }
  }

  private List<QiyiEvent> parseHello(int[] msg, int length) {
    CubeState state = decodeState(msg, length);
    if (state == null) {
      return List.of();
    }
    List<QiyiEvent> events = new ArrayList<>();
    events.add(new QiyiEvent.AckRequestEvent(encodeAck(msg)));
    long ticks = readTicks(msg);
    if (lastTicks >= 0 && ticks <= lastTicks) {
      return events; // a turn can beat the greeting back
    }
    addBattery(events, msg, length);
    lastTicks = ticks;
    forcedSolved = false;
    known = cubie(state);
    events.add(new QiyiEvent.HelloEvent(state));
    return events;
  }

  private List<QiyiEvent> parseStateChange(int[] msg, int length, long hostTimeMs) {
    if (!has(length, NEEDS_ACK_OFFSET)) {
      return List.of();
    }
    // ACK even a retransmission, but never replay a turn a newer packet or poll already covered.
    boolean needsAck = msg[NEEDS_ACK_OFFSET] == 1;
    List<QiyiEvent> events = new ArrayList<>();
    if (needsAck) {
      events.add(new QiyiEvent.AckRequestEvent(encodeAck(msg)));
    }
    long ticks = readTicks(msg);
    if (lastTicks >= 0 && ticks < lastTicks) {
      return events;
    }
    // Fast slices can leave the state bytes a turn behind the solved flag.
    CubeState reported = decodeState(msg, length);
    CubeState state = needsAck ? CubeState.SOLVED : reported;
    addBattery(events, msg, length);
    if (state == null) {
      return events; // lastTicks stays put, so the next packet's history still covers this turn
    }
    CubieCube target = cubie(state);
    if (ticks == lastTicks && known != null && known.equals(target)) {
      return events; // the same packet again, re-sent until acknowledged: its turns are already in
    }
    // A clean firmware finish can still be short of the user's finish after a resync.
    forcedSolved = needsAck && (correction.isNone() || !CubeState.SOLVED.equals(reported));
    int code = has(length, MOVE_OFFSET) ? msg[MOVE_OFFSET] : 0;
    Face face = code > 0 && code < FACE_BY_CODE.length ? FACE_BY_CODE[code] : null;
    List<QiyiEvent> turns = turnsTo(msg, ticks, face == null ? 0 : code, state, target, hostTimeMs);
    if (!turns.isEmpty()) {
      events.addAll(turns);
    } else if (confirmsFinish(target)) {
      // A newer confirmation of an inferred finish has no intervening turns to replay.
      lastTicks = ticks;
      return events;
    } else if (face == null) {
      events.add(new QiyiEvent.StateEvent(state));
    } else {
      events.add(new QiyiEvent.MoveEvent(
          new CubeMove(face, code % 2 == 1, fitTimestamp(ticks, hostTimeMs), hostTimeMs), state));
    }
    lastTicks = ticks;
    known = target;
    return events;
  }

  private boolean confirmsFinish(CubieCube target) {
    return target != null && target.equals(known) && (target.isSolved() || correction.isSolved(target));
  }

  // The reply layout is assumed. Require a fresh timestamp and a state that round-trips exactly.
  private List<QiyiEvent> parseCurrentState(int[] msg, int length, long hostTimeMs) {
    if (known == null || forcedSolved || !has(length, STATE_OFFSET + 26)) {
      return List.of();
    }
    long ticks = readTicks(msg);
    if (ticks <= lastTicks || ticks - lastTicks > MAX_REPLY_TICKS) {
      return List.of();
    }
    CubeState state = decodeState(msg, length);
    CubieCube target = cubie(state);
    if (target == null || !target.toFaceCube().equals(state.getFacelets())) {
      return List.of();
    }
    List<QiyiEvent> events = new ArrayList<>();
    addBattery(events, msg, length);
    if (!known.equals(target)) {
      int[] found = null;
      for (int extra = 1; extra <= MAX_UNREPORTED && found == null; extra++) {
        found = unreported(List.of(), 0, extra, target);
      }
      if (found == null) {
        events.add(new QiyiEvent.StateEvent(state));
      } else {
        // Turned somewhere between the last packet and this reply: dated halfway.
        long at = (lastTicks + ticks) / 2;
        long arrivedMs = hostTimeMs - Math.round((ticks - at) / 1.6);
        events.addAll(emit(List.of(), 0, found, at, state, arrivedMs));
      }
    }
    lastTicks = ticks;
    known = target;
    return events;
  }

  /** History turns, this packet's own and the fewest unnamed ones from the known state to after. */
  private List<QiyiEvent> turnsTo(int[] msg, long ticks, int code, CubeState after,
      CubieCube target, long hostTimeMs) {
    if (lastTicks < 0 || known == null || target == null) {
      return List.of();
    }
    List<long[]> history = historySince(msg, ticks);
    List<List<long[]>> prefixes = history.isEmpty() ? List.of(history) : List.of(history, List.of());
    int limit = confirmsFinish(target) ? 0 : MAX_UNREPORTED;
    for (int extra = 0; extra <= limit; extra++) {
      for (List<long[]> prefix : prefixes) {
        int[] unreported = unreported(prefix, code, extra, target);
        if (unreported != null) {
          return emit(prefix, code, unreported, ticks, after, hostTimeMs);
        }
      }
    }
    return List.of();
  }

  /** History records dated after the previous packet, {ticks, code}, oldest first. */
  private List<long[]> historySince(int[] msg, long ticks) {
    List<long[]> found = new ArrayList<>();
    for (int k = 1; k <= HISTORY_DEPTH; k++) {
      int off = NEEDS_ACK_OFFSET - HISTORY_RECORD * k;
      long at = readTicks(msg, off);
      if (at <= lastTicks || at > ticks) {
        break;
      }
      int missed = msg[off + 4];
      if (missed < 1 || missed >= FACE_BY_CODE.length) {
        return List.of();
      }
      found.add(0, new long[] {at, missed});
    }
    return found;
  }

  // Element 0 says how many inferred turns go before the packet's own turn.
  private int[] unreported(List<long[]> prefix, int code, int extra, CubieCube target) {
    CubieCube start = prefix.isEmpty() ? known : cubie(known);
    for (long[] record : prefix) {
      apply(start, (int) record[1]);
      if (extra > 0 && correction.isSolved(start)) {
        return null;
      }
    }
    int combos = 1;
    for (int i = 0; i < extra; i++) {
      combos *= FACE_BY_CODE.length - 1;
    }
    int splits = code == 0 ? 1 : extra + 1;
    for (int combo = 0; combo < combos; combo++) {
      int[] turns = new int[extra];
      for (int i = 0, c = combo; i < extra; i++, c /= FACE_BY_CODE.length - 1) {
        turns[i] = 1 + c % (FACE_BY_CODE.length - 1);
      }
      for (int before = 0; before < splits; before++) {
        if (matches(start, turns, code, before, target)) {
          int[] found = new int[extra + 1];
          found[0] = before;
          System.arraycopy(turns, 0, found, 1, extra);
          return found;
        }
      }
    }
    return null;
  }

  private boolean matches(CubieCube start, int[] turns, int code, int before,
      CubieCube target) {
    CubieCube walk = cubie(start);
    int count = turns.length + (code == 0 ? 0 : 1);
    int previous = 0;
    for (int i = 0, inferred = 0; i < count; i++) {
      int next = code != 0 && i == before ? code : turns[inferred++];
      if (i > 0 && (correction.isSolved(walk)
          || next == (previous % 2 == 1 ? previous + 1 : previous - 1))) {
        return false; // no invented finish or cancelling pair
      }
      apply(walk, next);
      previous = next;
    }
    return walk.equals(target);
  }

  private List<QiyiEvent> emit(List<long[]> prefix, int code, int[] found, long ticks,
      CubeState after, long hostTimeMs) {
    int[] unreported = Arrays.copyOfRange(found, 1, found.length);
    List<QiyiEvent> events = new ArrayList<>();
    CubieCube walk = cubie(known);
    for (long[] record : prefix) {
      int missed = (int) record[1];
      // Dated back from the delivery by its own age, so a clock fitted on it is not fitted late.
      long arrivedMs = hostTimeMs - Math.round((ticks - record[0]) / 1.6);
      events.add(move(walk, missed, fitTimestamp(record[0], arrivedMs), null));
    }
    for (int i = 0; i <= unreported.length; i++) {
      if (i == found[0] && code != 0) {
        events.add(move(walk, code, fitTimestamp(ticks, hostTimeMs), hostTimeMs));
      }
      if (i < unreported.length) {
        // No record of its own: dated at the packet that showed it, the nearest the cube says.
        events.add(move(walk, unreported[i], fitTimestamp(ticks, hostTimeMs), null));
      }
    }
    if (events.isEmpty()) {
      return events; // nothing turned: the caller reports the state alone
    }
    // The last turn carries the state as the packet gave it, which a needs-ACK forces to solved.
    QiyiEvent.MoveEvent last = (QiyiEvent.MoveEvent) events.remove(events.size() - 1);
    events.add(new QiyiEvent.MoveEvent(last.getMove(), after));
    return events;
  }

  private static QiyiEvent.MoveEvent move(CubieCube walk, int code, long timestampMs,
      Long hostTimestampMs) {
    apply(walk, code);
    CubeMove move = new CubeMove(FACE_BY_CODE[code], code % 2 == 1, timestampMs, hostTimestampMs);
    return new QiyiEvent.MoveEvent(move, new CubeState(walk.toFaceCube()));
  }

  private static void apply(CubieCube cube, int code) {
    cube.applyMove(FACE_BY_CODE[code], code % 2 == 1);
  }

  private static CubieCube cubie(CubieCube cube) {
    CubieCube copy = new CubieCube();
    copy.fromFacelet(cube.toFaceCube());
    return copy;
  }

  private static CubieCube cubie(CubeState state) {
    CubieCube cube = new CubieCube();
    return state != null && cube.fromFacelet(state.getFacelets()) ? cube : null;
  }

  private long readTicks(int[] msg) {
    return readTicks(msg, TS_OFFSET);
  }

  private long readTicks(int[] msg, int off) {
    long raw = ((long) msg[off] << 24) | (msg[off + 1] << 16) | (msg[off + 2] << 8) | msg[off + 3];
    // The signed 32-bit difference stays small across the unsigned counter's wrap.
    return lastTicks < 0 ? raw : lastTicks + (int) (raw - lastTicks);
  }

  /**
   * Whether the byte at {@code index} lies inside the message content — i.e. before the trailing
   * 2-byte CRC, which a naive {@code index < length} would read as data.
   */
  private static boolean has(int length, int index) {
    return index < length - 2;
  }

  /**
   * The level rides on every state change, which is every quarter turn — and each event costs the
   * app a main-thread hop and a pass over its battery listeners. A number that moves once an hour is
   * not news sixty times a solve, so only a change is reported.
   */
  private void addBattery(List<QiyiEvent> events, int[] msg, int length) {
    if (!has(length, BATTERY_OFFSET)) {
      return;
    }
    int level = Math.min(100, Math.max(0, msg[BATTERY_OFFSET]));
    if (batteryReported && level == batteryLevel) {
      return;
    }
    batteryLevel = level;
    batteryReported = true;
    events.add(new QiyiEvent.BatteryEvent(level));
  }

  /**
   * Facelets are 4-bit colour nibbles over 27 bytes, <b>low nibble first</b>, in U,R,F,D,L,B
   * face-block order — which is already our facelet string, so this is a nibble walk and nothing
   * more. An out-of-range nibble means a corrupt packet (or a wrong offset): drop it rather than
   * build a bogus state.
   */
  private static CubeState decodeState(int[] msg, int length) {
    if (!has(length, STATE_OFFSET + 26)) {
      return null;
    }
    StringBuilder out = new StringBuilder(54);
    for (int i = 0; i < 27; i++) {
      int b = msg[STATE_OFFSET + i];
      int lo = b & 0x0F;
      int hi = b >> 4;
      if (lo > 5 || hi > 5) {
        return null;
      }
      out.append(FACE_BY_COLOUR.charAt(lo)).append(FACE_BY_COLOUR.charAt(hi));
    }
    return new CubeState(out.toString());
  }

  /**
   * The cube's clock, pulled onto host time the way the V10/GAN parsers do, so
   * {@link CubeMove#getCubeTimestampMs()} means the same thing on every brand.
   *
   * <p>A tick is 1/1.6 ms, as csTimer's {@code qiyicube.js} reads it. The spec calls that "units of
   * 1.6 milliseconds" and then says to divide by 1.6, which is the half that is right.
   */
  private long fitTimestamp(long ticks, long hostTimeMs) {
    return clock.stamp(Math.round(ticks / 1.6), hostTimeMs);
  }

  /** An ACK echoes bytes 2..6 of the message being acknowledged — its opcode and timestamp. */
  private int[] encodeAck(int[] msg) {
    int[] content = new int[5];
    System.arraycopy(msg, 2, content, 0, 5);
    return encodeMessage(content);
  }

  /**
   * Frame {@code content} as {@code 0xFE | length | content | crc16}, where {@code length} counts
   * the whole message, then zero-pad to a 16-byte multiple and encrypt.
   */
  private int[] encodeMessage(int[] content) {
    int length = content.length + 4;
    int[] msg = new int[(length + 15) / 16 * 16];
    msg[0] = MSG_HEADER;
    msg[1] = length;
    System.arraycopy(content, 0, msg, 2, content.length);
    int crc = crc16Modbus(msg, length - 2);
    msg[length - 2] = crc & 0xFF;
    msg[length - 1] = crc >> 8;
    return mapBlocks(msg, true);
  }

  public static int crc16Modbus(int[] data) {
    return crc16Modbus(data, data.length);
  }

  /**
   * CRC-16/MODBUS over the first {@code length} bytes — init {@code 0xFFFF}, reflected polynomial
   * {@code 0xA001}.
   */
  public static int crc16Modbus(int[] data, int length) {
    int crc = 0xFFFF;
    for (int i = 0; i < length; i++) {
      crc ^= data[i] & 0xFF;
      for (int bit = 0; bit < 8; bit++) {
        crc = (crc & 1) != 0 ? (crc >> 1) ^ 0xA001 : crc >> 1;
      }
    }
    return crc;
  }

  /** AES-128-ECB over every whole block — no IV, no chaining, so {@code GanCipher} does not fit. */
  private int[] mapBlocks(int[] data, boolean encrypt) {
    int[] out = data.clone();
    int[] block = new int[16];
    for (int off = 0; off + 16 <= out.length; off += 16) {
      System.arraycopy(out, off, block, 0, 16);
      System.arraycopy(encrypt ? aes.encrypt(block) : aes.decrypt(block), 0, out, off, 16);
    }
    return out;
  }
}
