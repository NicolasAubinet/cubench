package com.cube.nanotimer.cube;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.cube.nanotimer.smartcube.cube.CubieCube;
import com.cube.nanotimer.smartcube.model.CubeMove;
import com.cube.nanotimer.smartcube.model.CubeState;
import com.cube.nanotimer.smartcube.model.Face;
import org.junit.Test;

public class ScrambleFollowerTest {

  private static CubeMove move(Face face, boolean prime) {
    return new CubeMove(face, prime, 0L);
  }

  /** Feed a move through both the follower and a mirror cube, then reconcile with the state. */
  private static void turn(ScrambleFollower follower, CubieCube mirror, Face face, boolean prime) {
    follower.onMove(move(face, prime));
    mirror.applyMove(face, prime);
    follower.onState(new CubeState(mirror.toFaceCube()));
  }

  @Test
  public void tracksProgressThroughScramble() {
    String[] scramble = {"R", "U'", "F2"};
    ScrambleFollower follower = new ScrambleFollower(scramble);
    CubieCube mirror = new CubieCube();

    assertEquals(0, follower.getDoneCount());
    assertFalse(follower.isComplete());

    turn(follower, mirror, Face.R, false);
    assertEquals(1, follower.getDoneCount());

    turn(follower, mirror, Face.U, true);
    assertEquals(2, follower.getDoneCount());

    turn(follower, mirror, Face.F, false);
    assertEquals(2, follower.getDoneCount()); // half turn in progress
    assertFalse(follower.isComplete());

    turn(follower, mirror, Face.F, false);
    assertEquals(3, follower.getDoneCount());
    assertTrue(follower.isComplete());
    assertFalse(follower.isWrong());
  }

  @Test
  public void aHalfTurnStartedLeavesAQuarter() {
    String[] scramble = {"R", "", "U2", "F"};
    ScrambleFollower follower = new ScrambleFollower(scramble);
    CubieCube mirror = new CubieCube();
    turn(follower, mirror, Face.R, false);
    turn(follower, mirror, Face.U, false);
    assertEquals(1, follower.getHalfTurnLeft());
    assertEquals("R  U F", String.join(" ", ScrambleFollower.withHalfTurnLeft(scramble,
        follower.getDoneCount(), follower.getHalfTurnLeft())));
    turn(follower, mirror, Face.U, true);
    turn(follower, mirror, Face.U, true);
    assertEquals(3, follower.getHalfTurnLeft());
    turn(follower, mirror, Face.U, true);
    assertEquals(0, follower.getHalfTurnLeft());
    assertEquals(2, follower.getDoneCount());
  }

  @Test
  public void aQuarterLeftKeepsTheBrackets() {
    assertEquals("(Rw')", ScrambleFollower.asQuarterLeft("(Rw2')", 3));
    assertEquals("(U)", ScrambleFollower.asQuarterLeft("(U2)", 1));
    assertEquals("F'", ScrambleFollower.asQuarterLeft("F2", 3));
  }

  @Test
  public void aWrongHalfTurnPartlyUndoneLeavesAQuarter() {
    ScrambleFollower follower = new ScrambleFollower(new String[] {"F"});
    CubieCube mirror = new CubieCube();
    turn(follower, mirror, Face.R, false);
    turn(follower, mirror, Face.R, false);
    assertEquals("R2", follower.getReverseMoves());
    turn(follower, mirror, Face.R, true);
    assertEquals("R'", follower.getReverseMoves());
  }

  @Test
  public void doubleTurnAcceptsEitherDirection() {
    String[] scramble = {"R2"};
    ScrambleFollower follower = new ScrambleFollower(scramble);
    CubieCube mirror = new CubieCube();

    turn(follower, mirror, Face.R, true); // R' toward R2 is valid, not wrong
    assertFalse(follower.isWrong());
    assertEquals(0, follower.getDoneCount());

    turn(follower, mirror, Face.R, true); // R' R' == R2
    assertTrue(follower.isComplete());
    assertFalse(follower.isWrong());
  }

  @Test
  public void reversingAPartialDoubleTurnIsNeutral() {
    String[] scramble = {"R2", "U"};
    ScrambleFollower follower = new ScrambleFollower(scramble);
    CubieCube mirror = new CubieCube();

    turn(follower, mirror, Face.R, false);
    turn(follower, mirror, Face.R, true); // undo the first quarter, back to token start
    assertFalse(follower.isWrong());
    assertEquals(0, follower.getDoneCount());

    turn(follower, mirror, Face.R, false);
    turn(follower, mirror, Face.R, false);
    assertEquals(1, follower.getDoneCount());
  }

  @Test
  public void flagsWrongMoveAndRecovers() {
    String[] scramble = {"R", "U'", "F2"};
    ScrambleFollower follower = new ScrambleFollower(scramble);
    CubieCube mirror = new CubieCube();

    turn(follower, mirror, Face.R, false);
    assertFalse(follower.isWrong());

    turn(follower, mirror, Face.D, false); // not the expected U'
    assertTrue(follower.isWrong());
    assertEquals(1, follower.getDoneCount()); // progress unchanged
    assertEquals("D'", follower.getReverseMoves());

    turn(follower, mirror, Face.D, true); // undo -> back on track
    assertFalse(follower.isWrong());
    assertEquals(1, follower.getDoneCount());
    assertEquals("", follower.getReverseMoves());
  }

  @Test
  public void reverseMovesMergeAndOrder() {
    String[] scramble = {"R"};
    ScrambleFollower follower = new ScrambleFollower(scramble);
    CubieCube mirror = new CubieCube();

    turn(follower, mirror, Face.R, false); // complete the scramble
    assertTrue(follower.isComplete());

    turn(follower, mirror, Face.L, false); // extra moves after completion
    turn(follower, mirror, Face.U, false);
    turn(follower, mirror, Face.U, false);
    assertTrue(follower.isWrong());
    assertEquals("U2 L'", follower.getReverseMoves());
  }

  @Test
  public void wrongMovesThatCancelOutClear() {
    String[] scramble = {"R"};
    ScrambleFollower follower = new ScrambleFollower(scramble);
    CubieCube mirror = new CubieCube();

    turn(follower, mirror, Face.R, false);
    assertTrue(follower.isComplete());

    for (int i = 0; i < 4; i++) { // four D turns net to identity
      turn(follower, mirror, Face.D, false);
    }
    assertFalse(follower.isWrong());
    assertTrue(follower.isComplete());
  }

  /**
   * Doing the first move of the undo must leave the rest of it standing. A face spun all the way
   * round changes nothing on the cube, so it must not sit in the middle of the deviation either.
   */
  @Test
  public void undoShrinksAsEachOfItsMovesIsDone() {
    String[] scramble = {"R", "U'", "F2"};
    ScrambleFollower follower = new ScrambleFollower(scramble);
    CubieCube mirror = new CubieCube();

    turn(follower, mirror, Face.R, false);

    turn(follower, mirror, Face.B, true); // off the path
    turn(follower, mirror, Face.F, false);
    for (int i = 0; i < 4; i++) { // and a whole turn of a face, which leaves the cube where it was
      turn(follower, mirror, Face.L, false);
    }
    assertEquals("F' B", follower.getReverseMoves());

    turn(follower, mirror, Face.F, true); // the first move it asked for
    assertEquals("B", follower.getReverseMoves());

    turn(follower, mirror, Face.B, false);
    assertFalse(follower.isWrong());
    assertEquals(1, follower.getDoneCount());
  }

  @Test
  public void stepsBackWhenAMoveIsUndone() {
    String[] scramble = {"R", "U", "F"};
    ScrambleFollower follower = new ScrambleFollower(scramble);
    CubieCube mirror = new CubieCube();

    turn(follower, mirror, Face.R, false);
    turn(follower, mirror, Face.U, false);
    assertEquals(2, follower.getDoneCount());

    turn(follower, mirror, Face.U, true); // undo the U, no wrong move recorded
    assertEquals(1, follower.getDoneCount());
    assertFalse(follower.isWrong());
  }

  @Test
  public void undoesADoubleTurnInEitherDirection() {
    String[] scramble = {"U2", "R"};
    ScrambleFollower follower = new ScrambleFollower(scramble);
    CubieCube mirror = new CubieCube();

    turn(follower, mirror, Face.U, false);
    turn(follower, mirror, Face.U, false); // U2 done as U U
    assertEquals(1, follower.getDoneCount());

    // Undo the U2 the "other way" (U U again), not the strict inverse (U' U').
    turn(follower, mirror, Face.U, false);
    assertFalse(follower.isWrong()); // mid-state of the U2 is recognized, no undo prompt
    turn(follower, mirror, Face.U, false);
    assertEquals(0, follower.getDoneCount());
    assertFalse(follower.isWrong());
  }

  @Test
  public void reanchorsFromStateAfterDesync() {
    String[] scramble = {"R", "U'", "F2"};
    ScrambleFollower follower = new ScrambleFollower(scramble);

    CubieCube target = new CubieCube();
    target.applyMove(Face.R, false);
    target.applyMove(Face.U, true);
    follower.onState(new CubeState(target.toFaceCube())); // missed both moves
    assertEquals(2, follower.getDoneCount());
    assertFalse(follower.isWrong());
  }

  @Test
  public void followsASpecialScrambleTypeSequence() {
    // A last-layer scramble is a plain face-turn sequence like any other, so it must be followable.
    String[] scramble = {"R", "U", "R'", "U'"};
    assertTrue(ScrambleFollower.canFollow(scramble));

    ScrambleFollower follower = new ScrambleFollower(scramble);
    CubieCube mirror = new CubieCube();
    turn(follower, mirror, Face.R, false);
    turn(follower, mirror, Face.U, false);
    turn(follower, mirror, Face.R, true);
    turn(follower, mirror, Face.U, true);
    assertTrue(follower.isComplete());
  }

  @Test
  public void acceptsSlicesAndWidesButNotRotations() {
    assertTrue(ScrambleFollower.canFollow(new String[] {"R", "U", "M'"}));
    assertTrue(ScrambleFollower.canFollow(new String[] {"R", "U", "m'"})); // older scrambles' spelling
    assertTrue(ScrambleFollower.canFollow(new String[] {"R", "U", "r2"}));
    assertTrue(ScrambleFollower.canFollow(new String[] {"F", "e'", "s2", "u", "f'"})); // turned layer
    assertFalse(ScrambleFollower.canFollow(new String[] {"R", "U", "y"}));
    assertFalse(ScrambleFollower.canFollow(null));
    assertTrue(ScrambleFollower.canFollow(new String[] {"R", "", "U2"})); // blanks are harmless
  }

  @Test(expected = IllegalArgumentException.class)
  public void refusesToBuildFromAnUnsupportedMove() {
    new ScrambleFollower(new String[] {"R", "Q", "U"});
  }

  /** The cube reports m as R and L', in whichever order the hand turned them. */
  @Test
  public void followsASliceAsItsTwoOuterTurnsInEitherOrder() {
    for (boolean rFirst : new boolean[] {true, false}) {
      ScrambleFollower follower = new ScrambleFollower(new String[] {"U", "m"});
      CubieCube mirror = new CubieCube();
      turn(follower, mirror, Face.U, false);
      assertEquals(1, follower.getDoneCount());
      turn(follower, mirror, rFirst ? Face.R : Face.L, !rFirst);
      assertFalse("half a slice is not a wrong move", follower.isWrong());
      assertEquals(1, follower.getDoneCount());
      turn(follower, mirror, rFirst ? Face.L : Face.R, rFirst);
      assertEquals(2, follower.getDoneCount());
      assertTrue(follower.isComplete());
    }
  }

  @Test
  public void followsASliceHalfTurnAnyWayRound() {
    ScrambleFollower follower = new ScrambleFollower(new String[] {"U", "m2"});
    CubieCube mirror = new CubieCube();
    turn(follower, mirror, Face.U, false);
    turn(follower, mirror, Face.L, true);
    turn(follower, mirror, Face.R, false);
    turn(follower, mirror, Face.L, true);
    assertFalse(follower.isWrong());
    assertEquals(1, follower.getDoneCount());
    turn(follower, mirror, Face.R, false);
    assertTrue(follower.isComplete());
    assertEquals(2, follower.getMoveCount());
  }

  /** A wide is one outer turn, the face opposite the one it is named after. */
  @Test
  public void followsAWideAsTheOppositeFace() {
    ScrambleFollower follower = new ScrambleFollower(new String[] {"F", "r'", "m"});
    CubieCube mirror = new CubieCube();
    turn(follower, mirror, Face.F, false);
    turn(follower, mirror, Face.L, true);
    assertEquals(2, follower.getDoneCount());
    turn(follower, mirror, Face.R, false);
    turn(follower, mirror, Face.L, true);
    assertTrue(follower.isComplete());
  }

  @Test
  public void aWrongFaceDuringASliceIsStillWrong() {
    ScrambleFollower follower = new ScrambleFollower(new String[] {"U", "m"});
    CubieCube mirror = new CubieCube();
    turn(follower, mirror, Face.U, false);
    turn(follower, mirror, Face.R, true); // m wants R, not R'
    assertTrue(follower.isWrong());
    assertEquals("R", follower.getReverseMoves());
  }

  @Test
  public void oppositeFacesMayLandInEitherOrder() {
    ScrambleFollower follower = new ScrambleFollower(new String[] {"U", "R", "L2", "F"});
    CubieCube mirror = new CubieCube();
    turn(follower, mirror, Face.U, false);
    turn(follower, mirror, Face.L, true); // L2 started before R
    assertFalse(follower.isWrong());
    assertEquals(1, follower.getDoneCount());
    turn(follower, mirror, Face.R, false);
    assertEquals(2, follower.getDoneCount());
    turn(follower, mirror, Face.L, true);
    assertEquals(3, follower.getDoneCount());
    turn(follower, mirror, Face.F, false);
    assertTrue(follower.isComplete());
  }

  @Test
  public void aWrongWayOppositeFaceIsStillWrong() {
    ScrambleFollower follower = new ScrambleFollower(new String[] {"R", "L", "F"});
    CubieCube mirror = new CubieCube();
    turn(follower, mirror, Face.L, true); // the pair wants L, not L'
    assertTrue(follower.isWrong());
    assertEquals("L", follower.getReverseMoves());
  }

  @Test
  public void onlyTheNextTokenMayJumpTheQueue() {
    ScrambleFollower follower = new ScrambleFollower(new String[] {"R", "U", "L"});
    CubieCube mirror = new CubieCube();
    turn(follower, mirror, Face.L, false); // L commutes with R but not across U
    assertTrue(follower.isWrong());
  }

  @Test
  public void startsPartWayWhenTheFirstTurnCameBeforeTheScramble() {
    ScrambleFollower follower = new ScrambleFollower(new String[] {"R", "U'", "F2"});
    CubieCube mirror = new CubieCube();
    mirror.applyMove(Face.R, false); // turned while the last solve was still being saved
    assertTrue(follower.startAt(new CubeState(mirror.toFaceCube())));
    assertEquals(1, follower.getDoneCount());
    assertFalse(follower.isWrong());

    turn(follower, mirror, Face.U, true);
    assertEquals(2, follower.getDoneCount());
  }

  @Test
  public void startsAtSolvedAndRefusesAStateOffThePath() {
    ScrambleFollower follower = new ScrambleFollower(new String[] {"R", "U'", "F2"});
    assertTrue(follower.startAt(CubeState.SOLVED));
    assertEquals(0, follower.getDoneCount());

    CubieCube mirror = new CubieCube();
    mirror.applyMove(Face.L, false);
    assertFalse(follower.startAt(new CubeState(mirror.toFaceCube())));
    assertTrue(follower.isLost());
  }

  private static final String[] TWO_BY_TWO = "R U' F2 R' U F R2 U2 F' R U'".split(" ");

  private static CubieCube turned(String... moves) {
    CubieCube cube = new CubieCube();
    for (String move : moves) {
      for (int i = 0; i < (move.endsWith("2") ? 2 : 1); i++) {
        cube.applyMove(Face.valueOf(move.substring(0, 1)), move.endsWith("'"));
      }
    }
    return cube;
  }

  @Test
  public void followsATwoByTwoScramble() {
    ScrambleFollower follower = ScrambleFollower.ofTwoByTwo(TWO_BY_TWO);
    CubieCube mirror = new CubieCube();
    for (int i = 0; i < TWO_BY_TWO.length; i++) {
      for (int turn = 0; turn < (TWO_BY_TWO[i].endsWith("2") ? 2 : 1); turn++) {
        turn(follower, mirror, Face.valueOf(TWO_BY_TWO[i].substring(0, 1)),
            TWO_BY_TWO[i].endsWith("'"));
      }
      assertEquals(i + 1, follower.getDoneCount());
      assertFalse(follower.isWrong());
    }
    assertTrue(follower.isComplete());
  }

  /** On a 2x2x2 these are one state, and on a 3x3x3 two: only the edges tell them apart. */
  @Test
  public void aTwoByTwoIsOnThePathWhateverTheWayThere() {
    String[] scramble = {"R2", "U2", "R2", "F"};
    CubeState other = new CubeState(turned("U2", "R2", "U2").toFaceCube());
    ScrambleFollower follower = ScrambleFollower.ofTwoByTwo(scramble);
    assertTrue(follower.startAt(other));
    assertEquals(3, follower.getDoneCount());
    assertFalse(new ScrambleFollower(scramble).startAt(other));
  }

  /** Scrambled on the far half and held differently, it is the same cube. */
  @Test
  public void aTwoByTwoIsOnThePathHoweverItIsHeld() {
    ScrambleFollower follower = ScrambleFollower.ofTwoByTwo(new String[] {"R", "U"});
    assertTrue(follower.startAt(new CubeState(turned("L").toFaceCube())));
    assertEquals(1, follower.getDoneCount());
  }

  @Test
  public void aWrongTurnOfATwoByTwoIsUndone() {
    ScrambleFollower follower = ScrambleFollower.ofTwoByTwo(TWO_BY_TWO);
    CubieCube mirror = new CubieCube();
    turn(follower, mirror, Face.R, false);
    turn(follower, mirror, Face.F, false);
    assertTrue(follower.isWrong());
    assertEquals("F'", follower.getReverseMoves());
    turn(follower, mirror, Face.F, true);
    assertFalse(follower.isWrong());
    assertEquals(1, follower.getDoneCount());
  }

  /** The edges are forgotten when a 2x2x2 comes out solved: that is not a turn, nor a jump. */
  @Test
  public void aTwoByTwoLosingItsEdgesHasNotMoved() {
    ScrambleFollower follower = ScrambleFollower.ofTwoByTwo(TWO_BY_TWO);
    String[] edgesOnly = "R U' R U R U R U' R' U' R2".split(" ");
    assertTrue(follower.startAt(new CubeState(turned(edgesOnly).toFaceCube())));
    assertFalse(follower.onState(CubeState.SOLVED));
    assertFalse(follower.isLost());
    assertEquals(0, follower.getDoneCount());
  }
}
