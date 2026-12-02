package com.cube.nanotimer.cube;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.cube.nanotimer.smartcube.cube.CubieCube;
import com.cube.nanotimer.smartcube.model.CubeMove;
import com.cube.nanotimer.smartcube.model.Face;
import java.util.Random;
import org.junit.Test;

public class TargetScrambleFollowerTest {

  private static final Face[] FACES = Face.values();

  @Test
  public void followsAPathFromAnUnsolvedCube() {
    Random random = new Random(5);
    CubieCube start = randomCube(random);
    CubieCube target = randomCube(random);
    TargetScrambleFollower follower = new TargetScrambleFollower(start.toFaceCube(), target);
    answer(follower);
    turnPath(follower);
    assertTrue(follower.isComplete());
  }

  @Test
  public void aFewStrayMovesShowTheirUndo() {
    TargetScrambleFollower follower = started(new Random(8));
    follower.onMove(new CubeMove(Face.R, false, 0L));
    follower.onMove(new CubeMove(Face.U, false, 0L));
    assertFalse(follower.needsPath());
    assertTrue(follower.isWrong());
    follower.onMove(new CubeMove(Face.U, true, 0L));
    follower.onMove(new CubeMove(Face.R, true, 0L));
    assertFalse(follower.isWrong());
    turnPath(follower);
    assertTrue(follower.isComplete());
  }

  @Test
  public void aSecondAnswerToOneAskIsRefused() {
    Random random = new Random(11);
    TargetScrambleFollower follower =
        new TargetScrambleFollower(randomCube(random).toFaceCube(), randomCube(random));
    CubieCube from = follower.getPathFrom();
    String[] path = CubePath.between(from, follower.getTarget());
    assertTrue(follower.setPath(from, path));
    String first = follower.getScramble()[0];
    follower.onMove(new CubeMove(Face.valueOf(first.substring(0, 1)), first.endsWith("'"), 0L));
    assertFalse(follower.setPath(from, path)); // a late search would undo the move just followed
  }

  @Test
  public void wanderingOffAsksForANewPathAndKeepsTheMovesMeanwhile() {
    Random random = new Random(9);
    TargetScrambleFollower follower = started(random);
    Face[] wander = {Face.R, Face.U, Face.F, Face.L, Face.D};
    for (Face face : wander) {
      follower.onMove(new CubeMove(face, false, 0L));
    }
    assertTrue(follower.needsPath());
    assertNull(follower.getScramble());
    CubieCube from = follower.getPathFrom();
    String[] path = CubePath.between(from, follower.getTarget());
    // Turned while the path was being found, then undone along it.
    follower.onMove(new CubeMove(Face.B, false, 0L));
    assertTrue(follower.setPath(from, path));
    assertEquals("B'", follower.getReverseMoves());
    follower.onMove(new CubeMove(Face.B, true, 0L));
    turnPath(follower);
    assertTrue(follower.isComplete());
  }

  @Test
  public void aStalePathIsIgnored() {
    Random random = new Random(10);
    TargetScrambleFollower follower = new TargetScrambleFollower(
        randomCube(random).toFaceCube(), randomCube(random));
    CubieCube first = follower.getPathFrom();
    String[] stale = CubePath.between(first, follower.getTarget());
    follower.onState(new com.cube.nanotimer.smartcube.model.CubeState(
        randomCube(random).toFaceCube()));
    assertFalse(follower.setPath(first, stale));
    assertTrue(follower.needsPath());
  }

  @Test
  public void reachingTheTargetAnotherWayCompletes() {
    CubieCube target = new CubieCube();
    target.applyMove(Face.R, false);
    TargetScrambleFollower follower = new TargetScrambleFollower(CubieCube.SOLVED_FACELET, target);
    answer(follower);
    follower.onMove(new CubeMove(Face.R, true, 0L));
    follower.onMove(new CubeMove(Face.R, true, 0L));
    follower.onMove(new CubeMove(Face.R, true, 0L));
    assertTrue(follower.isComplete());
  }

  private static TargetScrambleFollower started(Random random) {
    TargetScrambleFollower follower = new TargetScrambleFollower(
        randomCube(random).toFaceCube(), randomCube(random));
    answer(follower);
    return follower;
  }

  private static void answer(TargetScrambleFollower follower) {
    assertTrue(follower.needsPath());
    CubieCube from = follower.getPathFrom();
    assertTrue(follower.setPath(from, CubePath.between(from, follower.getTarget())));
    assertNotNull(follower.getScramble());
  }

  /** Turns what is left of the path, half turns as two quarters. */
  private static void turnPath(TargetScrambleFollower follower) {
    String[] path = follower.getScramble();
    for (int i = follower.getDoneCount(); i < path.length; i++) {
      Face face = Face.valueOf(path[i].substring(0, 1));
      boolean half = path[i].endsWith("2");
      boolean prime = path[i].endsWith("'");
      follower.onMove(new CubeMove(face, prime, 0L));
      if (half) {
        follower.onMove(new CubeMove(face, false, 0L));
      }
    }
  }

  private static CubieCube randomCube(Random random) {
    CubieCube cube = new CubieCube();
    for (int i = 0; i < 40; i++) {
      cube.applyMove(FACES[random.nextInt(6)], random.nextBoolean());
    }
    return cube;
  }
}
