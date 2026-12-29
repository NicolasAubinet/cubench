package com.cube.nanotimer.scrambler.cross;

import com.cube.nanotimer.Options.CrossNeutrality;
import com.cube.nanotimer.scrambler.cross.CrossSolvers.FaceSolutions;
import com.cube.nanotimer.scrambler.randomstate.Move;
import com.cube.nanotimer.drill.DrillSpec;
import com.cube.nanotimer.smartcube.drill.CrossDrillSession;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.JUnit4;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.List;
import java.util.Random;

@RunWith(JUnit4.class)
public class CrossSolversTest {

  private static final String[] FACES = { "U", "D", "R", "L", "F", "B" };
  private static final String[] SUFFIXES = { "", "2", "'" };

  @Test
  public void drillSolutionsMatchExhaustiveTwoTurnSearchOnEveryFace() {
    CrossSolvers solvers = new CrossSolvers();
    for (CrossFace face : CrossFace.values()) {
      for (int target : new int[] {2, 3, CrossDrillSession.WITH_PAIR}) {
        CrossDrillSession session = new CrossDrillSession(
            DrillSpec.cross("test", face.name(), 1, 0, null), target);
        for (String scramble : new String[] {"R U", "F2 B", "L D'", face.name(), "R2 F'"}) {
          Set<String> expected = new HashSet<>();
          session.nextRep(scramble);
          if (session.isCrossBuilt()) {
            expected.add("");
          } else {
            for (Move first : Move.values()) {
              session.nextRep(scramble + " " + first.name);
              if (session.isCrossBuilt()) {
                expected.add(first.name);
              }
            }
            if (expected.isEmpty()) {
              for (Move first : Move.values()) {
                for (Move second : Move.values()) {
                  String way = first.name + " " + second.name;
                  session.nextRep(scramble + " " + way);
                  if (session.isCrossBuilt()) {
                    expected.add(way);
                  }
                }
              }
            }
          }
          FaceSolutions result = target == CrossDrillSession.WITH_PAIR
              ? CrossPairSolver.solve(face, scramble) : solvers.solveFace(face, scramble, target);
          Set<String> actual = new HashSet<>();
          for (String[] way : result.solutions) {
            Assert.assertTrue(actual.add(String.join(" ", way)));
          }
          Assert.assertEquals(face + " " + target + ": " + scramble, expected, actual);
        }
      }
    }
  }

  @Test
  public void importedNotationIsCheckedBeforeEitherSolverStarts() {
    Assert.assertTrue(ScrambleParser.supports(" U2  D' R\nL' F2 B "));
    Assert.assertTrue(ScrambleParser.supports(""));
    for (String invalid : new String[] {null, "Rw U R'", "x R2", "M2", "r", "U3", "R2'"}) {
      Assert.assertFalse(ScrambleParser.supports(invalid));
    }
  }

  @Test
  public void pairTargetRanksTheCombinedSolutionWithinEachNeutralityMode() {
    CrossSolvers solvers = new CrossSolvers();
    String scramble = "R U R' F U F' L U L' B U B'";
    for (CrossNeutrality mode : CrossNeutrality.values()) {
      List<FaceSolutions> results = solvers.solve(scramble, mode, CrossFace.D, CrossDrillSession.WITH_PAIR);
      Set<CrossFace> expected = switch (mode) {
        case SPECIFIC -> Set.of(CrossFace.D);
        case DUAL -> Set.of(CrossFace.D, CrossFace.U);
        case FULL -> Set.of(CrossFace.values());
      };
      Set<CrossFace> found = new HashSet<>();
      int previous = 0;
      for (FaceSolutions result : results) {
        Assert.assertTrue(found.add(result.face));
        Assert.assertTrue(result.length >= previous);
        previous = result.length;
        if (result.face == CrossFace.D) {
          Assert.assertEquals(3, result.length);
        }
        CrossDrillSession replay = new CrossDrillSession(
            DrillSpec.cross("test", result.face.name(), 1, 0, null), CrossDrillSession.WITH_PAIR);
        Assert.assertFalse(result.solutions.isEmpty());
        for (String[] way : result.solutions) {
          replay.nextRep(scramble + " " + String.join(" ", way));
          Assert.assertTrue(replay.isCrossBuilt());
        }
      }
      Assert.assertEquals(expected, found);
    }
    Assert.assertEquals(0, solvers.solve(scramble, CrossNeutrality.SPECIFIC, CrossFace.D).get(0).length);
  }

  @Test
  public void alreadySolvedPairTargetsKeepAllTiedFaces() {
    List<FaceSolutions> results = new CrossSolvers().solve("", CrossNeutrality.FULL, CrossFace.D,
        CrossDrillSession.WITH_PAIR);
    Assert.assertEquals(6, results.size());
    for (int i = 0; i < results.size(); i++) {
      Assert.assertEquals(CrossFace.values()[i], results.get(i).face);
      Assert.assertEquals(0, results.get(i).length);
      Assert.assertEquals(1, results.get(i).solutions.size());
    }
  }

  @Test
  public void solvedCrossWithNoPairsMatchesExhaustiveThreeTurnSearch() {
    String scramble = "R U R' F U F' L U L' B U B'";
    Assert.assertEquals(0, new CrossSolvers().optimalLength(CrossFace.D, scramble));
    CrossDrillSession session = new CrossDrillSession(
        DrillSpec.cross("test", "D", 1, 0, null), CrossDrillSession.WITH_PAIR);
    Set<String> expected = new HashSet<>();
    for (Move first : Move.values()) {
      for (Move second : Move.values()) {
        String prefix = first.name + " " + second.name;
        session.nextRep(scramble + " " + prefix);
        Assert.assertFalse(session.isCrossBuilt());
        for (Move third : Move.values()) {
          String moves = prefix + " " + third.name;
          session.nextRep(scramble + " " + moves);
          if (session.isCrossBuilt()) {
            expected.add(moves);
          }
        }
      }
    }
    FaceSolutions result = CrossPairSolver.solve(CrossFace.D, scramble);
    Assert.assertEquals(3, result.length);
    Set<String> actual = new HashSet<>();
    for (String[] way : result.solutions) {
      Assert.assertTrue(actual.add(String.join(" ", way)));
    }
    Assert.assertEquals(expected, actual);
  }

  @Test
  public void crossPlusPairSolutionsReplayOnAllFacesWithoutDuplicates() {
    Random random = new Random(7745);
    for (CrossFace face : CrossFace.values()) {
      CrossDrillSession session = new CrossDrillSession(
          DrillSpec.cross("test", face.name(), 1, 0, null), CrossDrillSession.WITH_PAIR);
      Assert.assertEquals(0, CrossPairSolver.solve(face, "").length);
      for (int n = 0; n < 30; n++) {
        String scramble = randomScramble(random, 25);
        FaceSolutions result = CrossPairSolver.solve(face, scramble);
        Set<String> seen = new HashSet<>();
        Assert.assertFalse(result.solutions.isEmpty());
        for (String[] way : result.solutions) {
          Assert.assertEquals(result.length, way.length);
          String moves = String.join(" ", way);
          Assert.assertTrue(seen.add(moves));
          session.nextRep(scramble + " " + moves);
          Assert.assertTrue(face + " " + scramble + ": " + moves, session.isCrossBuilt());
        }
      }
    }
  }

  @Test
  public void randomPartialSolutionsReplayOnTheSmartCubeAndKeepTiedFaces() {
    CrossSolvers solvers = new CrossSolvers();
    Random random = new Random(39);
    for (int edges = 2; edges <= 3; edges++) {
      for (int n = 0; n < 20; n++) {
        String scramble = randomScramble(random, 25);
        List<FaceSolutions> all = solvers.solve(scramble, CrossNeutrality.FULL, CrossFace.D, edges);
        Assert.assertEquals(6, all.size());
        int previous = 0;
        for (FaceSolutions result : all) {
          Assert.assertTrue(result.length >= previous);
          previous = result.length;
          CrossDrillSession session = new CrossDrillSession(
              DrillSpec.cross("test", result.face.name(), 1, 0, null), edges);
          Assert.assertFalse(result.solutions.isEmpty());
          Set<String> seen = new HashSet<>();
          for (String[] way : result.solutions) {
            Assert.assertTrue(seen.add(String.join(" ", way)));
            session.nextRep(scramble + " " + String.join(" ", way));
            Assert.assertTrue(session.isCrossBuilt());
          }
          FaceSolutions chosen = solvers.solveBuilt(result.face, scramble, edges, session.getSolvedSides());
          Assert.assertEquals(result.length, chosen.length);
          Assert.assertFalse(chosen.solutions.isEmpty());
          for (String[] way : chosen.solutions) {
            Assert.assertTrue(seen.contains(String.join(" ", way)));
          }
        }
      }
    }
  }

  @Test
  public void canCompareTheChosenEdgesWithTheEasiestOnes() {
    CrossSolvers solvers = new CrossSolvers();
    String scramble = "R L F";
    FaceSolutions any = solvers.solveFace(CrossFace.D, scramble, 2);
    Assert.assertEquals(1, any.length);
    CrossDrillSession session = new CrossDrillSession(DrillSpec.cross("test", "D", 1, 0, null), 2);
    session.nextRep(scramble + " B F' R'");
    FaceSolutions own = solvers.solveBuilt(CrossFace.D, scramble, 2, session.getSolvedSides());
    Assert.assertEquals(2, own.length);
    for (String[] way : own.solutions) {
      Assert.assertTrue(solvesCross(scramble, way, new byte[] {8, 9}));
    }
  }

  @Test
  public void testEveryFaceSolvedOptimally() {
    CrossSolvers solvers = new CrossSolvers();
    Random random = new Random(123);

    for (int n = 0; n < 150; n++) {
      String scramble = randomScramble(random, 25);
      for (CrossFace face : CrossFace.values()) {
        FaceSolutions result = solvers.solveFace(face, scramble);
        Assert.assertFalse("No solution for face " + face + " on " + scramble,
            result.solutions.isEmpty());
        Assert.assertTrue("Cross must be <= 8 HTM, got " + result.length,
            result.length <= 8);

        byte[] pieces = face.getCrossPieces();
        for (String[] solution : result.solutions) {
          Assert.assertEquals(result.length, solution.length);
          Assert.assertTrue("Solution does not solve " + face + " cross for " + scramble
                  + " : " + Arrays.toString(solution),
              solvesCross(scramble, solution, pieces));
        }
      }
    }
  }

  @Test
  public void testSolvedScrambleIsZeroOnEveryFace() {
    CrossSolvers solvers = new CrossSolvers();
    for (CrossFace face : CrossFace.values()) {
      Assert.assertEquals(0, solvers.solveFace(face, "").length);
    }
  }

  @Test
  public void testSpecificModeReturnsChosenFaceOnly() {
    CrossSolvers solvers = new CrossSolvers();
    List<FaceSolutions> results = solvers.solve("R U R' U'", CrossNeutrality.SPECIFIC, CrossFace.D);
    Assert.assertEquals(1, results.size());
    Assert.assertEquals(CrossFace.D, results.get(0).face);
  }

  @Test
  public void testDualModeReturnsOppositePairSorted() {
    CrossSolvers solvers = new CrossSolvers();
    Random random = new Random(99);
    for (int n = 0; n < 30; n++) {
      String scramble = randomScramble(random, 25);
      List<FaceSolutions> results = solvers.solve(scramble, CrossNeutrality.DUAL, CrossFace.D);
      Assert.assertEquals(2, results.size());
      Assert.assertTrue(results.get(0).length <= results.get(1).length);

      boolean hasD = false, hasU = false;
      for (FaceSolutions r : results) {
        hasD |= r.face == CrossFace.D;
        hasU |= r.face == CrossFace.U;
      }
      Assert.assertTrue("Dual mode for D must contain D and its opposite U", hasD && hasU);
    }
  }

  @Test
  public void testFullModeReturnsAllSixSorted() {
    CrossSolvers solvers = new CrossSolvers();
    Random random = new Random(55);
    for (int n = 0; n < 30; n++) {
      String scramble = randomScramble(random, 25);
      List<FaceSolutions> results = solvers.solve(scramble, CrossNeutrality.FULL, CrossFace.D);
      Assert.assertEquals(6, results.size());
      for (int i = 1; i < results.size(); i++) {
        Assert.assertTrue("Full mode results must be sorted by length",
            results.get(i - 1).length <= results.get(i).length);
      }
    }
  }

  private boolean solvesCross(String scramble, String[] solution, byte[] pieces) {
    String combined = scramble + " " + String.join(" ", solution);
    byte[][] state = ScrambleParser.toEdgeState(combined);
    byte[] perm = state[0];
    byte[] orient = state[1];
    for (byte piece : pieces) {
      if (perm[piece] != piece || orient[piece] != 0) {
        return false;
      }
    }
    return true;
  }

  private String randomScramble(Random random, int length) {
    StringBuilder sb = new StringBuilder();
    int lastFace = -1;
    for (int i = 0; i < length; i++) {
      int face;
      do {
        face = random.nextInt(FACES.length);
      } while (face == lastFace);
      lastFace = face;
      if (i > 0) {
        sb.append(' ');
      }
      sb.append(FACES[face]).append(SUFFIXES[random.nextInt(SUFFIXES.length)]);
    }
    return sb.toString();
  }
}
