package com.cube.nanotimer.cube;

import com.cube.nanotimer.scrambler.randomstate.Move;
import com.cube.nanotimer.scrambler.randomstate.StateTables;
import com.cube.nanotimer.smartcube.cube.CubieCube;
import com.cube.nanotimer.smartcube.model.Face;
import com.cube.nanotimer.vo.ThreeCubeState;
import org.junit.Assert;
import org.junit.Test;

import java.util.Arrays;
import java.util.Random;

public class CubePathTest {

  private static final Move[] QUARTERS = {Move.U, Move.UP, Move.D, Move.DP, Move.R, Move.RP,
      Move.L, Move.LP, Move.F, Move.FP, Move.B, Move.BP};

  @Test
  public void solverStateMatchesTheSolversOwnMoves() {
    Random random = new Random(7);
    for (int run = 0; run < 200; run++) {
      CubieCube cube = new CubieCube();
      ThreeCubeState expected = solved();
      for (int i = 0; i < 30; i++) {
        Move move = QUARTERS[random.nextInt(QUARTERS.length)];
        apply(cube, move.name);
        expected.edgeOrientations = StateTables.getOrientResult(expected.edgeOrientations, move.edgPerm, move.edgOrient, 2);
        expected.cornerOrientations = StateTables.getOrientResult(expected.cornerOrientations, move.corPerm, move.corOrient, 3);
        expected.edgePermutations = StateTables.getPermResult(expected.edgePermutations, move.edgPerm);
        expected.cornerPermutations = StateTables.getPermResult(expected.cornerPermutations, move.corPerm);
      }
      ThreeCubeState actual = CubePath.toSolverState(cube);
      Assert.assertArrayEquals(expected.cornerPermutations, actual.cornerPermutations);
      Assert.assertArrayEquals(expected.cornerOrientations, actual.cornerOrientations);
      Assert.assertArrayEquals(expected.edgePermutations, actual.edgePermutations);
      Assert.assertArrayEquals(expected.edgeOrientations, actual.edgeOrientations);
    }
  }

  @Test
  public void pathTakesOneStateToTheOther() {
    Random random = new Random(11);
    for (int run = 0; run < 20; run++) {
      CubieCube from = randomCube(random);
      CubieCube to = randomCube(random);
      String[] path = CubePath.between(from, to);
      Assert.assertNotNull(path);
      Assert.assertTrue(Arrays.toString(path), path.length <= 23);
      for (String move : path) {
        apply(from, move);
      }
      Assert.assertEquals(to.toFaceCube(), from.toFaceCube());
    }
  }

  @Test
  public void noPathFromAStateToItself() {
    CubieCube cube = randomCube(new Random(3));
    Assert.assertEquals(0, CubePath.between(cube, cube).length);
  }

  private static CubieCube randomCube(Random random) {
    CubieCube cube = new CubieCube();
    for (int i = 0; i < 40; i++) {
      apply(cube, QUARTERS[random.nextInt(QUARTERS.length)].name);
    }
    return cube;
  }

  private static void apply(CubieCube cube, String move) {
    Face face = Face.valueOf(move.substring(0, 1));
    if (move.endsWith("2")) {
      cube.applyMove(face, false);
      cube.applyMove(face, false);
    } else {
      cube.applyMove(face, move.endsWith("'"));
    }
  }

  private static ThreeCubeState solved() {
    ThreeCubeState state = new ThreeCubeState();
    for (byte i = 0; i < 8; i++) {
      state.cornerPermutations[i] = i;
    }
    for (byte i = 0; i < 12; i++) {
      state.edgePermutations[i] = i;
    }
    return state;
  }
}
