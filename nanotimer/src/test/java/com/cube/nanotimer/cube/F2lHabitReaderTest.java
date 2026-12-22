package com.cube.nanotimer.cube;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.cube.nanotimer.coach.PairExecution;
import com.cube.nanotimer.vo.CubeMethod;
import com.cube.nanotimer.vo.SolveTime;

import java.util.List;
import java.util.Map;

import org.junit.Test;

/** The F2L pairs the coach's moves are read from, off solves built as {@link CaseExecutionsTest} builds them. */
public class F2lHabitReaderTest {

  private static final String SUNE = "R U R' U R U U R'";
  private static final String TPERM = "R U R' U' R' F R R U' R' U' R U R' F'";
  /** F2L case 4 into each slot in turn, front right first. */
  private static final String PAIRS = "R U R' B U B' L U L' F U F'";

  /** Every occurrence comes back, not the latest of each case. */
  @Test
  public void readsEveryPairOfTheSolve() {
    List<PairExecution> pairs =
        F2lHabitReader.readFrom(CaseExecutionsTest.solves(PAIRS + " " + SUNE + " " + TPERM));

    assertEquals(4, pairs.size());
    for (PairExecution pair : pairs) {
      assertEquals("pair_4", pair.getCaseCode());
      assertEquals(1, pair.getSolveId());
      assertTrue(pair.isComparable());
      assertTrue(pair.isListed());
      assertEquals(pair.getUsualMoves(), pair.getMoves());
    }
  }

  @Test
  public void newestPairComesFirstEvenWhenACaseRepeatsInOneSolve() {
    List<SolveTime> solves = CaseExecutionsTest.solves(PAIRS);
    solves.addAll(CaseExecutionsTest.solves(PAIRS));
    solves.get(0).setId(2);
    solves.get(1).setId(9);
    SolveReading.Execution off = new SolveReading.Execution("f2l", "pair_4", 800, 8, 3, false, 1);
    SolveReading.Execution on = new SolveReading.Execution("f2l", "pair_4", 500, 3, 3, true, 1);
    SolveReadings readings = new SolveReadings(Map.of(
        2L, SolveReading.toJson(new SolveReading(List.of(off, on))),
        9L, SolveReading.toJson(new SolveReading(List.of(on)))));

    List<PairExecution> pairs = F2lHabitReader.readFrom(solves, readings);
    assertEquals(3, pairs.size());
    assertEquals(2, pairs.get(0).getSolveId());
    assertTrue(pairs.get(0).isListed());
    assertEquals(8, pairs.get(1).getMoves());
    assertEquals(9, pairs.get(2).getSolveId());
  }

  @Test
  public void readsNothingOutOfASolveThatIsNotCfop() {
    List<SolveTime> solves = CaseExecutionsTest.solves(PAIRS + " " + SUNE + " " + TPERM);
    solves.get(0).getSolveType().setMethod(CubeMethod.ROUX);

    assertTrue(F2lHabitReader.readFrom(solves).isEmpty());
  }
}
