package com.cube.nanotimer.smartcube.drivers;

import static com.cube.nanotimer.smartcube.drivers.GiikerTestPacket.cube;
import static com.cube.nanotimer.smartcube.drivers.GiikerTestPacket.packet;
import static com.cube.nanotimer.smartcube.drivers.GiikerTestPacket.scramble;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.cube.nanotimer.smartcube.model.CubeState;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

public class GiikerParserTest {

  private static final String SCRAMBLE = "R U R' F2 L D' B L2 U' F R2 D B' U2 L'";
  private static final String SCRAMBLE_FACELETS =
      "UUURURFFRDBRURURFDLUFLFBLLDFBBFDLUFLLDUBLDFDDBLBRBDBRR";

  private final GiikerParser parser = new GiikerParser();

  // ---- state -------------------------------------------------------------------------------

  /** Packets worked out with hakatashi's giiker library, which has tables of its own. */
  @Test
  public void readsTheStatesAnotherImplementationReads() {
    assertState(CubeState.SOLVED_FACELETS, "1234567833333333123456789abc000041000000");
    assertState(cube("U").toFaceCube(), "162457383223322312645b389a7c262041000000");
    assertState(cube("R").toFaceCube(), "51346278113311331534a27896bc000041000000");
    assertState(cube("F'").toFaceCube(), "4123567833333333412356789abc000041000000");
    assertState(SCRAMBLE_FACELETS, "5134867213113332cb384a512679bef041000000");
  }

  @Test
  public void theTestPacketsMatchTheFixedOnes() {
    assertArrayEquals(bytes("5134867213113332cb384a512679bef041000000"),
        packet(cube(SCRAMBLE), "U"));
  }

  @Test
  public void readsAScrambledPacketUnderEveryKey() {
    for (int keys = 0; keys < 256; keys++) {
      GiikerParser fresh = new GiikerParser();
      List<GiikerEvent> events = fresh.parseState(scramble(packet(cube(SCRAMBLE), "L'"), keys), 0);
      assertEquals(SCRAMBLE_FACELETS, state(events));
    }
  }

  @Test
  public void dropsWhatIsNotAState() {
    assertTrue(parser.parseState(new int[0], 0).isEmpty());
    assertTrue(parser.parseState(new int[19], 0).isEmpty());
    assertTrue(parser.parseState(new int[20], 0).isEmpty());
    // A corner there twice, and a 2x2x2's missing edges.
    assertTrue(parser.parseState(bytes("1134567833333333123456789abc000041000000"), 0).isEmpty());
    assertTrue(parser.parseState(bytes("1234567833333333000000000000000041000000"), 0).isEmpty());
  }

  // ---- moves -------------------------------------------------------------------------------

  /** The history of the first packet was turned before connecting, so none of it is a move. */
  @Test
  public void theFirstPacketIsAStateAndNotAMove() {
    List<GiikerEvent> events = parser.parseState(packet(cube("R U"), "U", "R"), 1000);
    assertEquals("", moves(events));
    assertEquals(cube("R U").toFaceCube(), state(events));
  }

  @Test
  public void readsEveryFaceBothWays() {
    for (String move : "U U' D D' L L' R R' F F' B B'".split(" ")) {
      GiikerParser fresh = connectedAt("");
      List<GiikerEvent> events = fresh.parseState(packet(cube(move), move), 1000);
      assertEquals(move, moves(events));
      assertEquals(cube(move).toFaceCube(), state(events));
    }
  }

  @Test
  public void aHalfTurnIsTwoQuarterTurnsEitherWay() {
    GiikerParser fresh = connectedAt("");
    List<GiikerEvent> events = fresh.parseState(packet(cube("R2"), "R2"), 1000);
    assertEquals("R R", moves(events));
    assertEquals(cube("R").toFaceCube(), stateAfter(events, 0));
    assertEquals(cube("R2").toFaceCube(), stateAfter(events, 1));

    events = fresh.parseState(packet(cube("R2 U2"), "U2'", "R2"), 2000);
    assertEquals("U' U'", moves(events));
    assertEquals(cube("R2 U'").toFaceCube(), stateAfter(events, 0));
  }

  @Test
  public void aRepeatedPacketIsNotATurn() {
    GiikerParser fresh = connectedAt("");
    int[] turned = packet(cube("R"), "R");
    assertEquals("R", moves(fresh.parseState(turned, 1000)));
    List<GiikerEvent> again = fresh.parseState(turned, 1100);
    assertEquals("", moves(again));
    assertEquals(cube("R").toFaceCube(), state(again));
  }

  // ---- lost packets ------------------------------------------------------------------------

  @Test
  public void turnsLostOnTheWayAreReplayedFromTheHistory() {
    GiikerParser fresh = connectedAt("F");
    List<GiikerEvent> events =
        fresh.parseState(packet(cube("F R U R' U'"), "U'", "R'", "U", "R"), 1000);
    assertEquals("R U R' U'", moves(events));
    assertEquals(cube("F R").toFaceCube(), stateAfter(events, 0));
    assertEquals(cube("F R U R' U'").toFaceCube(), state(events));
  }

  @Test
  public void aScrambledPacketGoesBackTwoTurns() {
    GiikerParser fresh = connectedAt("F");
    assertEquals("R U", moves(
        fresh.parseState(scramble(packet(cube("F R U"), "U", "R", "F"), 0x3C), 1000)));
  }

  /** The turns cancel out, so the state alone would say nothing happened. */
  @Test
  public void aTurnLostAndTurnedBackIsStillTwoTurns() {
    GiikerParser fresh = connectedAt("F");
    assertEquals("R R'", moves(fresh.parseState(packet(cube("F"), "R'", "R", "F"), 1000)));
  }

  @Test
  public void moreTurnsLostThanTheHistoryHoldsKeepTheNewestAndTheState() {
    GiikerParser fresh = connectedAt("");
    List<GiikerEvent> events =
        fresh.parseState(packet(cube("F R U B L D"), "D", "L", "B", "U"), 1000);
    assertEquals("D", moves(events));
    assertEquals(cube("F R U B L D").toFaceCube(), state(events));
    assertEquals("R", moves(fresh.parseState(
        packet(cube("F R U B L D R"), "R", "D", "L", "B"), 2000)));
  }

  // ---- told where it stands ----------------------------------------------------------------

  @Test
  public void aResetAnsweredWithTheNewStateIsNotATurn() {
    GiikerParser fresh = connectedAt("");
    fresh.parseState(packet(cube("R"), "R"), 1000);
    fresh.setState(CubeState.SOLVED);
    List<GiikerEvent> events = fresh.parseState(packet(cube(""), "R"), 1100);
    assertEquals("", moves(events));
    assertEquals(CubeState.SOLVED_FACELETS, state(events));
    assertEquals("U", moves(fresh.parseState(packet(cube("U"), "U", "R"), 2000)));
  }

  /** The cube that does not take the reset is believed over the app, without inventing a turn. */
  @Test
  public void aResetTheCubeIgnoredIsPutRightByItsNextPacket() {
    GiikerParser fresh = connectedAt("F L");
    fresh.parseState(packet(cube("F L R"), "R", "L", "F"), 1000);
    fresh.setState(CubeState.SOLVED);
    List<GiikerEvent> again = fresh.parseState(packet(cube("F L R"), "R", "L", "F"), 1100);
    assertEquals("", moves(again));
    assertEquals(cube("F L R").toFaceCube(), state(again));
    assertEquals("U", moves(fresh.parseState(packet(cube("F L R U"), "U", "R", "L", "F"), 2000)));
  }

  // ---- time --------------------------------------------------------------------------------

  @Test
  public void aMoveIsDatedByItsArrival() {
    GiikerParser fresh = connectedAt("");
    GiikerEvent.MoveEvent move =
        (GiikerEvent.MoveEvent) fresh.parseState(packet(cube("R"), "R"), 5000).get(0);
    assertEquals(5000, move.getMove().getCubeTimestampMs());
    assertEquals(Long.valueOf(5000), move.getMove().getHostTimestampMs());
  }

  @Test
  public void movesArrivingTogetherKeepTheirOrderAndTheLastOneItsTime() {
    GiikerParser fresh = connectedAt("");
    List<GiikerEvent> events = fresh.parseState(packet(cube("R U2"), "U2", "R"), 5000);
    long[] stamps = new long[3];
    for (int i = 0; i < 3; i++) {
      stamps[i] = ((GiikerEvent.MoveEvent) events.get(i)).getMove().getCubeTimestampMs();
    }
    assertArrayEquals(new long[] {4998, 4999, 5000}, stamps);
    assertNull(((GiikerEvent.MoveEvent) events.get(0)).getMove().getHostTimestampMs());
  }

  @Test
  public void stampsNeverGoBackWhenTheHostClockDoes() {
    GiikerParser fresh = connectedAt("");
    fresh.parseState(packet(cube("R"), "R"), 5000);
    GiikerEvent.MoveEvent next =
        (GiikerEvent.MoveEvent) fresh.parseState(packet(cube("R U"), "U", "R"), 4000).get(0);
    assertEquals(5001, next.getMove().getCubeTimestampMs());
  }

  // ---- battery -----------------------------------------------------------------------------

  @Test
  public void readsTheBatteryAndNothingElseFromTheControlAnswers() {
    assertEquals(77, battery(0xB5, 77));
    assertEquals(0, battery(0xB5, 0));
    assertEquals(100, battery(0xB5, 130));
    assertTrue(parser.parseControl(new int[] {0xB7, 0x30}).isEmpty()); // firmware version
    assertTrue(parser.parseControl(new int[] {0xB5}).isEmpty());
    assertTrue(parser.parseControl(new int[0]).isEmpty());
  }

  // ---- helpers -----------------------------------------------------------------------------

  private static GiikerParser connectedAt(String moves) {
    GiikerParser parser = new GiikerParser();
    assertEquals(1, parser.parseState(packet(cube(moves)), 0).size());
    return parser;
  }

  private int battery(int... answer) {
    return ((GiikerEvent.BatteryEvent) parser.parseControl(answer).get(0)).getLevel();
  }

  private static void assertState(String facelets, String hex) {
    assertEquals(facelets, state(new GiikerParser().parseState(bytes(hex), 0)));
  }

  private static String moves(List<GiikerEvent> events) {
    List<String> moves = new ArrayList<>();
    for (GiikerEvent event : events) {
      if (event instanceof GiikerEvent.MoveEvent move) {
        moves.add(move.getMove().getNotation());
      }
    }
    return String.join(" ", moves);
  }

  /** Where the last event leaves the cube. */
  private static String state(List<GiikerEvent> events) {
    return stateAfter(events, events.size() - 1);
  }

  private static String stateAfter(List<GiikerEvent> events, int index) {
    GiikerEvent event = events.get(index);
    return event instanceof GiikerEvent.MoveEvent move
        ? move.getStateAfter().getFacelets()
        : ((GiikerEvent.StateEvent) event).getState().getFacelets();
  }

  private static int[] bytes(String hex) {
    int[] out = new int[hex.length() / 2];
    for (int i = 0; i < out.length; i++) {
      out[i] = Integer.parseInt(hex.substring(i * 2, i * 2 + 2), 16);
    }
    return out;
  }
}
