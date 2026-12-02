package com.cube.nanotimer.cube;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.cube.nanotimer.smartcube.cube.CubieCube;
import com.cube.nanotimer.smartcube.model.Face;
import com.cube.nanotimer.vo.CubeMethod;
import com.cube.nanotimer.vo.CubeType;
import com.cube.nanotimer.vo.SolveTime;
import com.cube.nanotimer.vo.SolveType;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.Test;

public class FirstPairHesitationTest {

  /** Moves that keep the D cross and the front right pair home, scrambling much of the rest. */
  private static final String[] KEEPING = {"U", "U'", "L U L'", "L U' L'", "B U B'", "B' U' B",
      "L' U L", "B U' B'"};

  @Test
  public void hesitationIsTheTimeTheTurnsDoNotAccountFor() {
    FirstPairHesitation.Segment segment = new FirstPairHesitation.Segment(10, 3000);
    assertEquals(3000 - 9 * 150, segment.hesitationMs(150));
    assertEquals(0, new FirstPairHesitation.Segment(10, 1000).hesitationMs(150));
  }

  @Test
  public void aSmearedPauseCountsAsMuchAsAStop() {
    Random random = new Random(21);
    String start = randomState(random);
    String[] path = quarters(CubePath.between(cube(start), crossAndPair(random)));
    long[] stop = timeline(path.length, 150);
    long[] smeared = timeline(path.length, 150);
    int cut = Math.max(1, path.length - 6);
    for (int i = cut; i < stop.length; i++) {
      stop[i] += 1000; // one stop before the last turns
    }
    for (int i = cut; i < smeared.length; i++) {
      smeared[i] += Math.min(1000, 250L * (i - cut + 1)); // the same second, spread over four turns
    }
    FirstPairHesitation.Segment stopped = FirstPairHesitation.of(start, moves(path, stop));
    FirstPairHesitation.Segment slowed = FirstPairHesitation.of(start, moves(path, smeared));
    assertNotNull(stopped);
    assertNotNull(slowed);
    assertEquals(stopped.getMoves(), slowed.getMoves());
    if (stopped.getMoves() == path.length) {
      assertEquals(stopped.hesitationMs(150), slowed.hesitationMs(150));
      assertTrue(stopped.hesitationMs(150) >= 1000);
    }
  }

  @Test
  public void endsOnTheFirstCrossAndPairOfAnyColour() {
    Random random = new Random(4);
    for (int run = 0; run < 20; run++) {
      String start = randomState(random);
      String[] path = quarters(CubePath.between(cube(start), crossAndPair(random)));
      FirstPairHesitation.Segment segment =
          FirstPairHesitation.of(start, moves(path, timeline(path.length, 100)));
      assertNotNull(segment);
      CubieCube walked = cube(start);
      int turns = 0;
      for (String move : path) {
        turn(walked, move);
        turns++;
        if (turns < segment.getMoves()) {
          assertFalse(FirstPairHesitation.firstPairIn(walked.toFaceCube()));
        } else {
          break;
        }
      }
      assertTrue(FirstPairHesitation.firstPairIn(walked.toFaceCube()));
      assertEquals((segment.getMoves() - 1) * 100L, segment.getDurationMs());
    }
  }

  @Test
  public void nothingToMeasureWhenThePairStoodBeforeTheFirstTurn() {
    assertNull(FirstPairHesitation.of(CubieCube.SOLVED_FACELET,
        moves(new String[] {"R", "R'"}, timeline(2, 100))));
  }

  @Test
  public void baselineReadsTheSolvesAndAimsUnderThem() {
    Random random = new Random(30);
    List<SolveTime> solves = new ArrayList<SolveTime>();
    for (int i = 0; i < FirstPairHesitation.MIN_SOLVES; i++) {
      String start = randomState(random);
      String scramble = String.join(" ",
          CubePath.between(new CubieCube(), cube(start)));
      String[] path = quarters(CubePath.between(cube(start), crossAndPair(random)));
      long[] times = timeline(path.length, 150); // the pace a short solve is read at
      for (int t = 3; t < times.length; t++) {
        times[t] += 800; // one 800 ms stop inside each segment
      }
      solves.add(solve(scramble, moves(path, times)));
    }
    FirstPairHesitation.Baseline baseline = FirstPairHesitation.fromSolves(solves);
    assertNotNull(baseline);
    assertEquals(FirstPairHesitation.MIN_SOLVES, baseline.getSolves());
    assertTrue(baseline.getHesitationMs() >= 800);
    assertEquals(Math.round(baseline.getHesitationMs() * 0.8), baseline.getTargetMs());
    assertNull(FirstPairHesitation.fromSolves(solves.subList(1, solves.size())));
  }

  private static SolveTime solve(String scramble, List<SolveMovesFormat.Move> moves) {
    SolveType solveType = new SolveType(1, "3x3", false, null, CubeType.THREE_BY_THREE.getId());
    solveType.setMethod(CubeMethod.CFOP);
    SolveTime solve = new SolveTime();
    solve.setSolveType(solveType);
    solve.setScramble(scramble);
    StringBuilder stored = new StringBuilder();
    for (SolveMovesFormat.Move move : moves) {
      stored.append(stored.length() == 0 ? "" : " ").append(move.getNotation()).append('@')
          .append(move.getOffsetMs());
    }
    solve.setSmartcubeMoves(stored.toString());
    return solve;
  }

  /** The path as the quarter turns a cube reports, a half turn as two. */
  private static String[] quarters(String[] path) {
    List<String> turns = new ArrayList<String>();
    for (String move : path) {
      if (move.endsWith("2")) {
        turns.add(move.substring(0, 1));
        turns.add(move.substring(0, 1));
      } else {
        turns.add(move);
      }
    }
    return turns.toArray(new String[0]);
  }

  private static List<SolveMovesFormat.Move> moves(String[] path, long[] times) {
    List<SolveMovesFormat.Move> moves = new ArrayList<SolveMovesFormat.Move>();
    for (int i = 0; i < path.length; i++) {
      moves.add(new SolveMovesFormat.Move(path[i], times[i]));
    }
    return moves;
  }

  private static long[] timeline(int turns, long gapMs) {
    long[] times = new long[turns];
    for (int i = 0; i < turns; i++) {
      times[i] = 1000 + i * gapMs;
    }
    return times;
  }

  private static CubieCube crossAndPair(Random random) {
    CubieCube cube = new CubieCube();
    for (int i = 0; i < 30; i++) {
      for (String move : KEEPING[random.nextInt(KEEPING.length)].split(" ")) {
        turn(cube, move);
      }
    }
    return cube;
  }

  private static String randomState(Random random) {
    CubieCube cube = new CubieCube();
    do {
      for (int i = 0; i < 40; i++) {
        cube.applyMove(Face.values()[random.nextInt(6)], random.nextBoolean());
      }
    } while (FirstPairHesitation.firstPairIn(cube.toFaceCube()));
    return cube.toFaceCube();
  }

  private static CubieCube cube(String facelets) {
    CubieCube cube = new CubieCube();
    cube.fromFacelet(facelets);
    return cube;
  }

  private static void turn(CubieCube cube, String move) {
    Face face = Face.valueOf(move.substring(0, 1));
    if (move.endsWith("2")) {
      cube.applyMove(face, false);
      cube.applyMove(face, false);
    } else {
      cube.applyMove(face, move.endsWith("'"));
    }
  }
}
