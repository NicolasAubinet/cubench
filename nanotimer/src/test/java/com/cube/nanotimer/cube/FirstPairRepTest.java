package com.cube.nanotimer.cube;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import com.cube.nanotimer.smartcube.cube.CubieCube;
import com.cube.nanotimer.smartcube.model.CubeMove;
import com.cube.nanotimer.smartcube.model.Face;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.Test;

public class FirstPairRepTest {

  private static final long PACE = 120;

  @Test
  public void endsWhereTheSolveReadingDoesAndOnTheSameFigures() {
    Random random = new Random(5);
    for (int run = 0; run < 20; run++) {
      String start = randomState(random);
      String[] path = quarters(CubePath.between(cube(start), crossAndPairOnD(random)));
      long[] times = new long[path.length];
      for (int i = 0; i < path.length; i++) {
        times[i] = i == 0 ? 5000 : times[i - 1] + 150 + (i % 4 == 0 ? 600 : 0);
      }
      FirstPairRep rep = new FirstPairRep(start);
      List<SolveMovesFormat.Move> stored = new ArrayList<SolveMovesFormat.Move>();
      boolean ended = false;
      for (int i = 0; i < path.length && !ended; i++) {
        ended = rep.onMove(move(path[i], times[i]));
        stored.add(new SolveMovesFormat.Move(path[i], times[i]));
      }
      assertTrue(rep.isDone());
      FirstPairHesitation.Segment segment = FirstPairHesitation.of(start, stored);
      assertNotNull(segment);
      assertEquals(segment.getMoves(), rep.getMoveCount());
      assertEquals(segment.getDurationMs(), rep.getDurationMs());
      assertEquals(segment.hesitationMs(PACE), rep.hesitationMs(PACE));
      assertTrue(rep.getCrossMoves() >= 1 && rep.getCrossMoves() <= rep.getMoveCount());
      assertEquals(times[rep.getCrossMoves() - 1] - times[0], rep.getCrossMs());
      assertFalse(rep.onMove(move("U", times[path.length - 1] + 100)));
    }
  }

  @Test
  public void anInsertThatLiftsACrossEdgeKeepsTheCrossTime() {
    // The owner's phone rep: the pair goes in with D L D' L', L lifting the DL cross edge.
    String scramble = "R2 U L2 D F2 L2 D' B2 L2 D' B2 R2 B U' B' L B' U F' R' B2";
    String[] turns = "U' F D B R' D' R' B R D D F D' F' D L D' L'".split(" ");
    CubieCube start = new CubieCube();
    for (String move : scramble.split(" ")) {
      int times = move.endsWith("2") ? 2 : 1;
      for (int t = 0; t < times; t++) {
        start.applyMove(Face.valueOf(move.substring(0, 1)), move.endsWith("'"));
      }
    }
    FirstPairRep rep = new FirstPairRep(start.toFaceCube());
    for (int i = 0; i < turns.length; i++) {
      rep.onMove(move(turns[i], i * 400L));
    }
    assertTrue(rep.isDone());
    assertTrue(rep.getCrossMoves() < turns.length - 1);
    assertTrue(rep.getCrossMs() < rep.getDurationMs());
  }

  @Test
  public void thePausesAddUpToTheHesitationAndSitInTheirGaps() {
    Random random = new Random(8);
    String start = randomState(random);
    String[] path = quarters(CubePath.between(cube(start), crossAndPairOnD(random)));
    FirstPairRep rep = new FirstPairRep(start);
    long at = 0;
    long[] times = new long[path.length];
    for (int i = 0; i < path.length && !rep.isDone(); i++) {
      at += i == 3 ? 1500 : i % 2 == 0 ? 90 : 200; // one long stop, quick and slow gaps besides
      times[i] = at;
      rep.onMove(move(path[i], at));
    }
    long sum = 0;
    long largest = 0;
    for (long[] pause : rep.pauses(PACE)) {
      assertTrue(pause[1] > pause[0]);
      sum += pause[1] - pause[0];
      largest = Math.max(largest, pause[1] - pause[0]);
    }
    assertEquals(rep.hesitationMs(PACE), sum, rep.pauses(PACE).size());
    assertEquals(times[2] - times[0], rep.pauses(PACE).get(1)[0]); // the stop starts at its gap
    assertTrue(largest > 1000);
  }

  private static CubeMove move(String notation, long at) {
    return new CubeMove(Face.valueOf(notation.substring(0, 1)), notation.endsWith("'"), at);
  }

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

  /** A state with the D cross and front right pair in, the rest scrambled. */
  private static CubieCube crossAndPairOnD(Random random) {
    String[] keeping = {"U", "U'", "L U L'", "L U' L'", "B U B'", "B' U' B", "L' U L", "B U' B'"};
    CubieCube cube = new CubieCube();
    for (int i = 0; i < 30; i++) {
      for (String move : keeping[random.nextInt(keeping.length)].split(" ")) {
        cube.applyMove(Face.valueOf(move.substring(0, 1)), move.endsWith("'"));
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
}
