package com.cube.nanotimer.smartcube.drivers;

import static com.cube.nanotimer.smartcube.drivers.GiikerTestPacket.cube;
import static com.cube.nanotimer.smartcube.drivers.GiikerTestPacket.packet;
import static com.cube.nanotimer.smartcube.drivers.GiikerTestPacket.scramble;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.cube.nanotimer.smartcube.cube.CubieCube;
import com.cube.nanotimer.smartcube.cube.TwoByTwo;
import com.cube.nanotimer.smartcube.model.CubeState;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

public class GiikerTwoByTwoTest {

  private final GiikerParser parser = new GiikerParser(true);

  /**
   * Recorded from a cube held white up and green in front: solved, then R R' L' L U U' D D' F F' B B'
   * in the hands.
   */
  private static final String[] EACH_FACE = {
    "fa03980ff03320a22b79c77d1f9c23e2e82da702",
    "0075771aa467ebac0ecfb0f3acd2ddedb287a7fa",
    "75f47b16c0e31f4c64ca61b73527d3d0aa6fa787",
    "118f0e01549bcf74d261f8d837551fa2c93aa701",
    "2b79c359cb6440d5c92e15b8d6684dd7ea5fa7a8",
    "2168ec1a8465bb34d6ef31df3d6ca86662bea77d",
    "9c8d707ed014c087194a6bb5608b878d483fa73e",
    "73763f409acc40f487220c868f5705760515a795",
    "90f2b27c079179193a42a8c6d73b349e973ba7aa",
    "0bfcbe7bf4fc10586ff70436e125a5c46855a769",
    "59f7f3034d6322c1392237486e98f2317ef1a7f2",
    "a1424b094759e9af002140108ee00f7ede83a70a",
    "4ab12fcb9908ca45a966fcda0b9064e65279a7f7",
  };

  /** The same cube, held the same way: solved, then R U F R' U F' and the way back. */
  private static final String[] THERE_AND_BACK = {
    "4ab12fcb9908ca45a966fcda0b9064e65279a7f7",
    "9bf1b58dd8a6269a9b6bcde9b0eb6ccbb3d6a781",
    "40b82ff30a1aae498f82a99a5c5329f773d3a708",
    "d7ec22ac8fe4cdbc3b58e5d81f8d235d74bca7ad",
    "09c0ce5aa5674ca1692fd85ef997aa1119f7a77e",
    "ac244225a14b688ff3fc88b86a4a0dcb5d82a735",
    "3a05b0341e4b83a7197f056746cc8a5eece8a79a",
    "3a05cfe81e4b75b8197f056785238a4eeabaa7a9",
    "c1e0c985841a2b8abbb2271046296138ff00a762",
    "0425661da377dbbd0e3fac73ede1dfddb299a7fa",
    "efacd6d33bc6c6049b3288a7bce596b79eb3a707",
    "70ae6942b1cbd193e007680c8654fde18d00a7f1",
    "c600d4368f370791581a82aad595661051a1a788",
  };

  /** A 2x2x2's packet: no edges, and the corners numbered from the other end. */
  private static int[] corners(CubieCube cube) {
    int[] threeByThree = packet(cube);
    int[] packet = new int[20];
    for (int slot = 0; slot < 8; slot++) {
      put(packet, slot, 9 - nibble(threeByThree, 7 - slot));
      put(packet, 8 + slot, nibble(threeByThree, 15 - slot));
    }
    return packet;
  }

  private static int nibble(int[] packet, int index) {
    return packet[index / 2] >> (index % 2 == 0 ? 4 : 0) & 0x0F;
  }

  private static void put(int[] packet, int index, int nibble) {
    packet[index / 2] |= nibble << (index % 2 == 0 ? 4 : 0);
  }

  private String report(CubieCube cube) {
    return report(corners(cube));
  }

  private String report(int[] packet) {
    List<String> moves = new ArrayList<>();
    for (GiikerEvent event : parser.parseState(packet, 1000)) {
      if (event instanceof GiikerEvent.MoveEvent move) {
        moves.add(move.getMove().getNotation());
      }
    }
    return String.join(" ", moves);
  }

  private static CubeState last(List<GiikerEvent> events) {
    GiikerEvent event = events.get(events.size() - 1);
    return event instanceof GiikerEvent.MoveEvent move
        ? move.getStateAfter() : ((GiikerEvent.StateEvent) event).getState();
  }

  private String replay(String[] recorded) {
    List<String> turns = new ArrayList<>();
    for (String packet : recorded) {
      turns.add(report(bytes(packet)));
    }
    return String.join(" ", turns).trim();
  }

  private static int[] bytes(String hex) {
    int[] bytes = new int[hex.length() / 2];
    for (int i = 0; i < bytes.length; i++) {
      bytes[i] = Integer.parseInt(hex.substring(i * 2, i * 2 + 2), 16);
    }
    return bytes;
  }

  @Test
  public void aRealCubeReadsAsItWasTurned() {
    assertEquals("R U F R' U F' F U' R F' U' R'", replay(THERE_AND_BACK));
  }

  /** Only which half turned against the other can be told, so the far ones read as the near ones. */
  @Test
  public void aRealCubeReadsItsFarHalvesAsTheNearOnes() {
    assertEquals("R R' R' R U U' U U' F F' F F'", replay(EACH_FACE));
  }

  /** The colours on screen have to be the ones in the hands, or nobody can follow them. */
  @Test
  public void aRealCubeShowsTheColoursInTheHands() {
    String moves = "";
    String[] turns = "R U F R' U F'".split(" ");
    parser.parseState(bytes(THERE_AND_BACK[0]), 0);
    for (int i = 0; i < turns.length; i++) {
      moves += " " + turns[i];
      assertEquals(cube(moves).toFaceCube(),
          last(parser.parseState(bytes(THERE_AND_BACK[i + 1]), 0)).getFacelets());
    }
  }

  @Test
  public void theFirstPacketIsAStateAndNotAMove() {
    List<GiikerEvent> events = parser.parseState(corners(cube("R U")), 0);
    assertEquals(1, events.size());
    assertTrue(events.get(0) instanceof GiikerEvent.StateEvent);
    assertFalse(last(events).isSolved());
  }

  @Test
  public void aThreeByThreeStillNeedsItsEdges() {
    assertTrue(new GiikerParser().parseState(corners(cube("R U")), 0).isEmpty());
  }

  @Test
  public void readsTurnsFromTheStates() {
    report(cube(""));
    assertEquals("R", report(cube("R")));
    assertEquals("U'", report(cube("R U'")));
    assertEquals("F F", report(cube("R U' F2")));
    assertEquals("", report(cube("R U' F2"))); // the same again
    assertEquals("R", report(scramble(corners(cube("R U' F2 R")), 0x5B)));
  }

  @Test
  public void aLostPacketIsMadeUpFor() {
    report(cube("F"));
    assertEquals("R U' F", report(cube("F R U' F")));
  }

  @Test
  public void tooManyLostLeaveTheStateAlone() {
    report(cube(""));
    List<GiikerEvent> events = parser.parseState(corners(cube("R U F R U F R U")), 0);
    assertEquals(1, events.size());
    assertTrue(events.get(0) instanceof GiikerEvent.StateEvent);
    CubieCube read = new CubieCube();
    read.fromFacelet(last(events).getFacelets());
    assertTrue(TwoByTwo.same(cube("R U F R U F R U"), read));
    assertEquals("R", report(cube("R U F R U F R U R")));
  }

  /** The state is the one a 3x3x3 turned the same way would be in, which is how it is followed. */
  @Test
  public void aScrambleFromSolvedReadsAsTheSameTurnsOnAThreeByThree() {
    report(cube(""));
    String moves = "";
    for (String move : "R U' F2 R' U F R2 U2 F' R U'".split(" ")) {
      moves += " " + move;
      assertEquals(cube(moves).toFaceCube(),
          last(parser.parseState(corners(cube(moves)), 0)).getFacelets());
    }
  }

  /** A U perm's worth of edges is out by the end, and a 2x2x2 has none. */
  @Test
  public void solvedIsSolvedWhateverTheTurnsDidToTheEdges() {
    String moves = "";
    report(cube(""));
    List<GiikerEvent> events = List.of();
    for (String move : "R U' R U R U R U' R' U' R2".split(" ")) {
      moves += " " + move;
      events = parser.parseState(corners(cube(moves)), 0);
    }
    assertEquals(CubeState.SOLVED, last(events));
    assertEquals(cube("R").toFaceCube(),
        last(parser.parseState(corners(cube(moves + " R")), 0)).getFacelets());
  }
}
