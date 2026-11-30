package com.cube.nanotimer.cube;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.cube.nanotimer.smartcube.model.CubeMove;
import com.cube.nanotimer.smartcube.model.CubeOrientation;
import com.cube.nanotimer.smartcube.model.Face;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.Test;

public class RotationTrackerTest {

  /** Orientations captured off a real V10: at rest, after a y, and after a further x. */
  private static final CubeOrientation REST = new CubeOrientation(0.99661, -0.08238, -0.00879, 0.00311);
  private static final CubeOrientation AFTER_Y = new CubeOrientation(0.73423, -0.00566, -0.00588, -0.67894);
  private static final CubeOrientation AFTER_Y_X = new CubeOrientation(0.48876, -0.51064, -0.51134, -0.48876);

  private static final CubeOrientation SQUARE = new CubeOrientation(1, 0, 0, 0);

  /** A gyro-frame quaternion for a turn about the cube's U axis, per the measured axis map. */
  private static CubeOrientation aboutCubeU(double degrees) {
    double half = Math.toRadians(degrees) / 2;
    // cube (w, 0, s, 0) sits in gyro axes (R=+X, U=+Z, F=−Y) as (w, 0, 0, s)
    return new CubeOrientation(Math.cos(half), 0, 0, Math.sin(half));
  }

  /** A gyro-frame quaternion for a turn about the cube's R axis, per the measured axis map. */
  private static CubeOrientation aboutCubeR(double degrees) {
    double half = Math.toRadians(degrees) / 2;
    // cube (w, s, 0, 0) sits in gyro axes (R=+X, U=+Z, F=−Y) as (w, s, 0, 0)
    return new CubeOrientation(Math.cos(half), Math.sin(half), 0, 0);
  }

  /** A gyro-frame quaternion for a turn about the cube's F axis, per the measured axis map. */
  private static CubeOrientation aboutCubeF(double degrees) {
    double half = Math.toRadians(degrees) / 2;
    // cube (w, 0, 0, s) sits in gyro axes (R=+X, U=+Z, F=−Y) as (w, 0, -s, 0)
    return new CubeOrientation(Math.cos(half), 0, -Math.sin(half), 0);
  }

  /** The orientation the gyro reports after turning the cube by {@code gyroDelta} from {@code from}. */
  private static CubeOrientation turnedFrom(CubeOrientation from, CubeOrientation gyroDelta) {
    return from.multiply(gyroDelta); // the gyro zero multiplies on the left, deltas on the right
  }

  /** A tracker whose reference is {@code grip}: the cube read that way at the first scramble move. */
  private static RotationTracker anchoredAt(CubeOrientation grip) {
    GyroReference reference = new GyroReference();
    reference.anchor(grip);
    return new RotationTracker(reference);
  }

  /** A tracker sharing {@code reference}, as the controller wires them. */
  private static RotationTracker tracking(GyroReference reference) {
    return new RotationTracker(reference);
  }

  @Test
  public void withoutAReferenceNothingIsRecorded() {
    RotationTracker tracker = tracking(new GyroReference());
    tracker.onMove(AFTER_Y, 100);
    assertTrue(tracker.getRotations().isEmpty());
  }

  @Test
  public void holdingTheGripTheScrambleBeganInRecordsNothing() {
    RotationTracker tracker = anchoredAt(REST);
    tracker.onMove(REST, 100);
    assertTrue(tracker.getRotations().isEmpty());
  }

  /** The opening is the plain difference from the grip the scramble was begun in. */
  @Test
  public void theOpeningIsTheDeltaFromTheGripTheScrambleBeganIn() {
    RotationTracker tracker = anchoredAt(REST);
    tracker.onMove(AFTER_Y, 250);
    assertEquals(1, tracker.getRotations().size());
    assertEquals("y", tracker.getRotations().get(0).getNotation());
    assertEquals(250, tracker.getRotations().get(0).getTimestampMs());
  }

  /**
   * A cube turned away from the anchored grip and left there is a {@code y} from where the session
   * was anchored, and that is what has to be recorded — the reference is not re-taken to follow it.
   */
  @Test
  public void aGripTurnedAwayFromTheReferenceIsRecordedAgainstIt() {
    GyroReference reference = new GyroReference();
    reference.anchor(REST);
    RotationTracker tracker = tracking(reference);
    tracker.onMove(AFTER_Y, 100);
    assertEquals(1, tracker.getRotations().size());
    assertEquals("y", tracker.getRotations().get(0).getNotation());
  }

  /** The "y R y R" pattern: a rotation before every single move, each one recorded. */
  @Test
  public void aRotationBeforeEveryMoveIsRecordedEachTime() {
    CubeOrientation grip = new CubeOrientation(1, 0, 0, 0);
    RotationTracker tracker = anchoredAt(grip);
    CubeOrientation reading = grip;
    for (int i = 0; i < 4; i++) {
      reading = turnedFrom(reading, aboutCubeU(-90));
      tracker.onMove(reading, 100 * (i + 1));
    }
    assertEquals(4, tracker.getRotations().size());
    for (RotationTracker.Rotation rotation : tracker.getRotations()) {
      assertEquals("y", rotation.getNotation()); // each is the step from the frame before it
    }
  }

  /**
   * A frame read per move has no memory to be poisoned, so a rotation taken back is simply a second
   * rotation. Requiring a later move to confirm the first was measured: the frame fell 78% to 66%.
   */
  @Test
  public void aRotationTheCubeComesBackFromIsRecordedBothWays() {
    RotationTracker tracker = anchoredAt(REST);
    tracker.onMove(AFTER_Y, 100);
    tracker.onMove(REST, 300);
    assertEquals(Arrays.asList("y@100", "y'@300"), tokens(tracker.getRotations()));
  }

  /** Short of the halfway point between two grips the cube is still in the one it started in. */
  @Test
  public void aWobbleShortOfHalfAQuarterTurnIsNotARotation() {
    CubeOrientation grip = new CubeOrientation(1, 0, 0, 0);
    RotationTracker tracker = anchoredAt(grip);
    tracker.onMove(turnedFrom(grip, aboutCubeU(-40)), 100);
    assertTrue(tracker.getRotations().isEmpty());
  }

  @Test
  public void aTiltPastHalfAQuarterTurnIsNotARotationEither() {
    GyroReference reference = new GyroReference();
    reference.anchor(SQUARE);
    RotationTracker tracker = tracking(reference);
    tracker.onMove(SQUARE, 100);
    tracker.onMove(turnedFrom(SQUARE, aboutCubeR(-55)), 200);
    tracker.onMove(SQUARE, 300);
    assertTrue(tracker.getRotations().isEmpty());
  }

  @Test
  public void aTurnWellPastATiltIsARotation() {
    GyroReference reference = new GyroReference();
    reference.anchor(SQUARE);
    RotationTracker tracker = tracking(reference);
    tracker.onMove(SQUARE, 100);
    tracker.onMove(turnedFrom(SQUARE, aboutCubeR(-70)), 200);
    assertEquals(Arrays.asList("x@200"), tokens(tracker.getRotations()));
  }

  /** A slice turns the core, so what it left up is what the next tilt is held against. */
  @Test
  public void aTiltAfterASliceIsHeldAgainstWhatTheSliceLeftUp() {
    GyroReference reference = new GyroReference();
    reference.anchor(SQUARE);
    RotationTracker tracker = tracking(reference);
    tracker.onMove(SQUARE, 100);
    tracker.onMove(turnedFrom(SQUARE, aboutCubeR(-35)), 400); // 55 degrees short of the x it stands in
    assertEquals(Arrays.asList("x@200"), tokens(tracker.getRotations(spins("x", 200))));
  }

  @Test
  public void aMoveLongAfterAWideIsNotReadAsItsLag() {
    GyroReference reference = new GyroReference();
    reference.anchor(SQUARE);
    RotationTracker tracker = tracking(reference);
    tracker.onMove(SQUARE, 100);
    tracker.onMove(SQUARE, 200);
    tracker.onMove(SQUARE, 1500); // the swing never came: the wide was a tilt
    RotationTracker.Rotation wide = wideX(null);
    assertEquals(Arrays.asList("x@199", "x'@1500"),
        tokens(tracker.getRotations(Arrays.asList(wide))));
  }

  /** A reading part way round a wide fits the grip on both sides of it, so it confirms nothing. */
  @Test
  public void aWideReadPartWayRoundIsStillOwedItsSwing() {
    GyroReference reference = new GyroReference();
    reference.anchor(SQUARE);
    RotationTracker tracker = tracking(reference);
    tracker.onMove(SQUARE, 100);
    tracker.onMove(turnedFrom(SQUARE, aboutCubeR(-32)), 200);
    tracker.onMove(turnedFrom(SQUARE, aboutCubeR(-28)), 240); // the hands give a little back
    tracker.onMove(turnedFrom(SQUARE, aboutCubeR(-80)), 400);
    RotationTracker.Rotation wide = wideX(null);
    assertEquals(Arrays.asList("x@199"), tokens(tracker.getRotations(Arrays.asList(wide))));
  }

  @Test
  public void aWristRolledAcrossTheTopFaceIsNotAWide() {
    GyroReference reference = new GyroReference();
    reference.anchor(SQUARE);
    RotationTracker tracker = tracking(reference);
    tracker.onMove(turnedFrom(SQUARE, aboutCubeR(40)), 100);
    tracker.onMove(SQUARE, 200);
    tracker.onMove(turnedFrom(SQUARE, aboutCubeR(-40)), 400);
    tracker.onMove(turnedFrom(SQUARE, aboutCubeR(-20)), 600);
    assertTrue(tracker.getRotations(Arrays.asList(wideX(turnedFrom(SQUARE, aboutCubeR(-40)))))
        .isEmpty());
  }

  /** Two faces as near the vertical as each other: the moves after the turn say which is up. */
  @Test
  public void aRollSettlingLevelBetweenTwoFacesIsLeftToTheNextMoves() {
    GyroReference reference = new GyroReference();
    reference.anchor(SQUARE);
    RotationTracker tracker = tracking(reference);
    tracker.onMove(turnedFrom(SQUARE, aboutCubeR(40)), 100);
    tracker.onMove(SQUARE, 200);
    tracker.onMove(turnedFrom(SQUARE, aboutCubeR(-20)), 700);
    assertTrue(tracker.getRotations(Arrays.asList(wideX(turnedFrom(SQUARE, aboutCubeR(-46)))))
        .isEmpty());
    assertEquals(Arrays.asList("x@199", "x'@700"), tokens(
        tracker.getRotations(Arrays.asList(wideX(turnedFrom(SQUARE, aboutCubeR(-60)))))));
  }

  /** A real wide can settle short of its new face too, but the moves after it are made there. */
  @Test
  public void aWideSettlingShortIsKeptWhereTheNextMovesStandInIt() {
    GyroReference reference = new GyroReference();
    reference.anchor(SQUARE);
    RotationTracker tracker = tracking(reference);
    tracker.onMove(SQUARE, 100);
    tracker.onMove(SQUARE, 200);
    tracker.onMove(turnedFrom(SQUARE, aboutCubeR(-70)), 450);
    tracker.onMove(turnedFrom(SQUARE, aboutCubeR(-85)), 600);
    assertEquals(Arrays.asList("x@199"),
        tokens(tracker.getRotations(Arrays.asList(wideX(turnedFrom(SQUARE, aboutCubeR(-40)))))));
  }

  /**
   * The 23.50s regression: differencing two tilted grips puts <em>both</em> tilts into the rotation
   * between them. Gravity takes each reading's tilt out before the two are ever compared.
   */
  @Test
  public void aRegripBetweenTiltedGripsIsStillAQuarterTurn() {
    CubeOrientation square = new CubeOrientation(1, 0, 0, 0);
    CubeOrientation held = turnedFrom(square, aboutCubeR(25)); // the solver's own tilt
    RotationTracker tracker = anchoredAt(held);
    tracker.onMove(held, 100);
    tracker.onMove(turnedFrom(turnedFrom(square, aboutCubeU(-90)), aboutCubeR(-25)), 300);
    assertEquals(Arrays.asList("y@300"), tokens(tracker.getRotations()));
  }

  /** Several rotations with no move between them are the composite the solver effectively did. */
  @Test
  public void rotationsBetweenTwoMovesCollapseIntoOne() {
    RotationTracker tracker = anchoredAt(REST);
    tracker.onMove(REST, 100);
    tracker.onMove(AFTER_Y_X, 400);
    assertEquals(Arrays.asList("y x@400"), tokens(tracker.getRotations()));
  }

  /** A rotation is written in the frame the cube is already in, since that is how a replay reads it. */
  @Test
  public void aRotationIsWrittenInTheFrameTheCubeIsAlreadyIn() {
    RotationTracker tracker = anchoredAt(REST);
    tracker.onMove(AFTER_Y, 100);
    tracker.onMove(AFTER_Y_X, 300);
    // A physical x on the y-rotated cube: the cube's own z', which display maps back to an x.
    assertEquals(Arrays.asList("y@100", "z'@300"), tokens(tracker.getRotations()));
  }

  /**
   * The gyro rides the core, so a slice turns the frame exactly as a regrip does. Folding the spins
   * in first writes that turning once, as the slice's own spin, not again as a regrip.
   */
  @Test
  public void aFrameTurnedByACoreSpinIsNotWrittenDownTwice() {
    CubeOrientation grip = new CubeOrientation(1, 0, 0, 0);
    RotationTracker tracker = anchoredAt(grip);
    tracker.onMove(grip, 1000);
    tracker.onMove(turnedFrom(grip, aboutCubeR(-90)), 1200); // the core has rocked an x under it
    assertEquals(Arrays.asList("x@1031"), tokens(tracker.getRotations(spins("x", 1031))));
  }

  /** What the spins do not account for is the solver's own turning, and is written down. */
  @Test
  public void whatTheSpinsDoNotAccountForIsARegrip() {
    CubeOrientation grip = new CubeOrientation(1, 0, 0, 0);
    RotationTracker tracker = anchoredAt(grip);
    tracker.onMove(grip, 1000);
    tracker.onMove(turnedFrom(grip, aboutCubeR(-180)), 1200); // half a turn, of which one rock
    assertEquals(Arrays.asList("x@1031", "x@1200"), tokens(tracker.getRotations(spins("x", 1031))));
  }

  /**
   * Both faces of a pair are reported while the core is still turning, so the frame read at either
   * is part-rocked. Writing that would print a slice as {@code x M' x'} — and split the pair, which
   * makes the display fold give up and show the raw {@code L R'} instead of the {@code M}.
   */
  @Test
  public void aFrameReadMidRockIsNotTheSolverRegripping() {
    CubeOrientation grip = new CubeOrientation(1, 0, 0, 0);
    RotationTracker tracker = anchoredAt(grip);
    tracker.onMove(grip, 1000); // the pair's first face
    tracker.onMove(turnedFrom(grip, aboutCubeR(-90)), 1030); // its second, the rock already read
    tracker.onMove(turnedFrom(grip, aboutCubeR(-90)), 1200);
    assertEquals(Arrays.asList("x@1031"), tokens(tracker.getRotations(spins("x", 1031, 1000))));
  }

  /** Even a frame the rock cannot explain is mid-rock, not a regrip: writing it splits the pair. */
  @Test
  public void aFrameTheRockCannotExplainIsStillNotARegripInsideThePair() {
    CubeOrientation grip = new CubeOrientation(1, 0, 0, 0);
    RotationTracker tracker = anchoredAt(grip);
    tracker.onMove(grip, 1000); // the pair's first face
    tracker.onMove(turnedFrom(grip, aboutCubeR(-180)), 1030); // its second, read a half turn out
    assertEquals(Arrays.asList("x@1031"), tokens(tracker.getRotations(spins("x", 1031, 1000))));
  }

  /** Only the pair is forgiven: the solver's own turning, once past it, is written down. */
  @Test
  public void aRegripAfterASliceIsStillRecorded() {
    CubeOrientation grip = new CubeOrientation(1, 0, 0, 0);
    RotationTracker tracker = anchoredAt(grip);
    tracker.onMove(grip, 800); // a move of its own first, so the grip is settled: see the next test
    tracker.onMove(grip, 1000);
    tracker.onMove(turnedFrom(grip, aboutCubeR(-90)), 1030); // the pair, mid-rock: nothing written
    CubeOrientation regripped =
        turnedFrom(turnedFrom(grip, aboutCubeR(-90)), aboutCubeU(-90)); // and then a real y
    tracker.onMove(regripped, 1400);
    assertEquals(Arrays.asList("x@1031", "y@1400"),
        tokens(tracker.getRotations(spins("x", 1031, 1000))));
  }

  /**
   * A solve opening on a slice has no frame read at its first moves, so the first one that is read
   * already has that slice's spin in it and the grip is what is left over. Written where it shows,
   * it lands after the slice instead of before it; written first, the slice is named through it.
   *
   * <p>The difference could as well be a regrip made between the second move and the third, and
   * nothing in the stream tells the two apart. It is read as the grip because a grip is what nearly
   * every solve has one of — the scramble is turned green in front and the solve in whatever grip
   * the solver prefers — while a regrip one move in is rare.
   */
  @Test
  public void theGripOfASolveOpeningOnASliceIsWrittenBeforeIt() {
    CubeOrientation square = new CubeOrientation(1, 0, 0, 0);
    RotationTracker tracker = anchoredAt(square);
    CubeOrientation grip = turnedFrom(square, aboutCubeU(-90)); // picked up in a y
    CubeOrientation rocked = turnedFrom(grip, aboutCubeF(90)); // the slice rocked the core by z'
    tracker.onMove(rocked, 1000); // the pair's first face, its reading already past the rock
    tracker.onMove(rocked, 1002); // its second
    tracker.onMove(rocked, 1200);

    assertEquals(Arrays.asList("y@1000", "z'@1003"),
        tokens(tracker.getRotations(spins("z'", 1003, 1000))));
  }

  /**
   * The same solve end to end, which is what the grip is written first <em>for</em>: the opening
   * slice comes out as the {@code M'} it was, where written after the slice the same grip named it
   * {@code S'} and printed itself as an {@code x} the solver never turned. That is the 2026-08-23
   * blind solve, whose gyro track was not captured — this is the shape of it, built by hand.
   */
  @Test
  public void theOpeningSliceIsNamedThroughTheGripItWasTurnedIn() {
    CubeOrientation square = new CubeOrientation(1, 0, 0, 0);
    RotationTracker tracker = anchoredAt(square);
    CubeOrientation rocked =
        turnedFrom(turnedFrom(square, aboutCubeU(-90)), aboutCubeF(90));
    List<CubeMove> moves = Arrays.asList(cubeMove("B'", 1000), cubeMove("F", 1002),
        cubeMove("U", 1200), cubeMove("R", 1400));
    for (CubeMove move : moves) {
      tracker.onMove(rocked, move.getCubeTimestampMs());
    }
    String stored = SolveMovesFormat.format(moves,
        tracker.getRotations(spins("z'", 1003, 1000)), 1000, "y");

    assertEquals("[y] y@0 B'@0 F@2 z'@3 U@200 R@400", stored);
    assertEquals("y M' B U", new RecordedSolveReplay("", stored).display());
  }

  private static CubeMove cubeMove(String notation, long timestampMs) {
    return new CubeMove(Face.valueOf(notation.substring(0, 1)), notation.endsWith("'"),
        timestampMs);
  }

  /** A Roux solve usually ends on an M2: the last rock has no move after it to be read against. */
  @Test
  public void aSpinAfterTheLastMoveIsStillKept() {
    RotationTracker tracker = anchoredAt(REST);
    tracker.onMove(REST, 1000);
    assertEquals(Arrays.asList("x@1031"), tokens(tracker.getRotations(spins("x", 1031))));
  }

  /** Without a reading there is nothing to read a frame from, so the last one stands. */
  @Test
  public void aMissingReadingLeavesTheFrameAsItWas() {
    RotationTracker tracker = anchoredAt(REST);
    tracker.onMove(AFTER_Y, 100);
    tracker.onMove(null, 200);
    assertEquals(Arrays.asList("y@100"), tokens(tracker.getRotations()));
  }

  /** With nothing turned inside a pair, the pick-up is the frame of the very first move. */
  @Test
  public void thePickupIsTheFrameTheSolveOpenedIn() {
    RotationTracker tracker = anchoredAt(REST);
    tracker.onMove(AFTER_Y, 1000);
    tracker.onMove(AFTER_Y, 1400);

    assertEquals("y", tracker.getPickupRotation(noPairs()).getNotation());
  }

  /**
   * A solve can open on a slice — one captured blind solve opens on two faces 3 ms apart — and the
   * reading there is mid-rock, landing the frame a quarter turn out. Every blind target is then
   * spelled through a grip the solver never held, and nothing about the names looks wrong. So the
   * pick-up is read past the pair, at the first move whose frame the core was not still turning
   * under.
   */
  @Test
  public void thePickupIsNotReadInsideASlicePair() {
    CubeOrientation grip = new CubeOrientation(1, 0, 0, 0);
    RotationTracker tracker = anchoredAt(grip);
    tracker.onMove(turnedFrom(grip, aboutCubeR(-50)), 1000); // the pair's first face, mid-rock
    tracker.onMove(turnedFrom(grip, aboutCubeR(-90)), 1003); // its second, the rock nearly done
    tracker.onMove(turnedFrom(grip, aboutCubeU(-90)), 1400); // settled: the grip it was picked up in

    assertEquals("x", tracker.getPickupRotation(noPairs()).getNotation()); // read at the pair
    assertEquals("y", tracker.getPickupRotation(pairs(1000, 1003)).getNotation());
  }

  /** Asked before the solve has turned anything the pair does not cover, the best there is stands. */
  @Test
  public void thePickupInsideAPairStandsUntilAMoveComesOutsideOne() {
    CubeOrientation grip = new CubeOrientation(1, 0, 0, 0);
    RotationTracker tracker = anchoredAt(grip);
    tracker.onMove(turnedFrom(grip, aboutCubeR(-90)), 1000);
    tracker.onMove(turnedFrom(grip, aboutCubeR(-90)), 1003);

    assertEquals("x", tracker.getPickupRotation(pairs(1000, 1003)).getNotation());
  }

  @Test
  public void withoutAMoveThereIsNoPickup() {
    assertEquals(null, anchoredAt(REST).getPickupRotation(noPairs()));
  }

  /**
   * A reading of its own is what the pick-up is really read from — one taken before the solve's
   * first move, where no slice has carried the core round yet. Read at a move instead, a solve
   * opening on a slice is a quarter turn out however far past the pair it waits, since the frame
   * every later move is in has that slice in it.
   */
  @Test
  public void aReadingOfItsOwnIsReadAsTheFrameItWasTakenIn() {
    CubeOrientation grip = new CubeOrientation(1, 0, 0, 0);
    GyroReference reference = new GyroReference();
    reference.anchor(grip);
    RotationTracker tracker = tracking(reference);
    tracker.onMove(turnedFrom(grip, aboutCubeR(-90)), 1000); // the solve's first move, on a slice

    assertEquals("x", tracker.getPickupRotation(noPairs()).getNotation());
    assertEquals("y", reference.frameOf(turnedFrom(grip, aboutCubeU(-90))).getNotation());
  }

  /** The reference outlives a tracker: only the solve's frames are the tracker's to forget. */
  @Test
  public void resetDropsTheFramesAndKeepsTheReference() {
    GyroReference reference = new GyroReference();
    reference.anchor(REST);
    RotationTracker tracker = tracking(reference);
    tracker.onMove(AFTER_Y, 100);
    tracker.reset();
    assertTrue(tracker.getRotations().isEmpty());
    tracker.onMove(AFTER_Y, 200);
    assertEquals(1, tracker.getRotations().size());
  }

  private static List<RotationTracker.Rotation> noPairs() {
    return new ArrayList<RotationTracker.Rotation>();
  }

  /** A pair of faces as {@link SliceSpinDetector#possiblePairs} reports one, by its shape alone. */
  private static List<RotationTracker.Rotation> pairs(long fromMs, long toMs) {
    return spins("x", toMs, fromMs);
  }

  private static List<RotationTracker.Rotation> spins(String notation, long timestampMs) {
    return new ArrayList<RotationTracker.Rotation>(
        Arrays.asList(new RotationTracker.Rotation(notation, timestampMs)));
  }

  /** A spin that knows the pair it was measured across, as {@link SliceSpinDetector} reports it. */
  private static List<RotationTracker.Rotation> spins(String notation, long timestampMs,
      long pairFromMs) {
    return new ArrayList<RotationTracker.Rotation>(
        Arrays.asList(new RotationTracker.Rotation(notation, timestampMs, pairFromMs)));
  }

  /** The spin of a wide made at 200 ms, with the reading it settled at. */
  private static RotationTracker.Rotation wideX(CubeOrientation settled) {
    return new RotationTracker.Rotation("x", 199, 199, true, settled);
  }

  private static List<String> tokens(List<RotationTracker.Rotation> rotations) {
    List<String> tokens = new ArrayList<String>();
    for (RotationTracker.Rotation rotation : rotations) {
      tokens.add(rotation.getNotation() + "@" + rotation.getTimestampMs());
    }
    return tokens;
  }
}
