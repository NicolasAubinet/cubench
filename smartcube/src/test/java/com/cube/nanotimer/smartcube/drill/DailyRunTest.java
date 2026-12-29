package com.cube.nanotimer.smartcube.drill;

import com.cube.nanotimer.drill.DrillSpec;
import com.cube.nanotimer.smartcube.model.CubeMove;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.JUnit4;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

@RunWith(JUnit4.class)
public class DailyRunTest {

  private static final String REPLY = "{\"blocks\":["
      + "{\"family\":\"oll\",\"cases\":[{\"code\":\"oll_21\",\"reason\":\"due\",\"days\":9,"
      + "\"reps\":2}],\"drill\":{}},"
      + "{\"family\":\"pll\",\"cases\":["
      + "{\"code\":\"pll_t\",\"reason\":\"review\",\"days\":2,\"slip_kind\":\"two_looks\","
      + "\"reps\":5},"
      + "{\"code\":\"pll_h\",\"reason\":\"pause\",\"recognition_ms\":1800,\"reps\":2}],"
      + "\"drill\":{}}]}";

  @Test
  public void parsesTheBlocksWithEachCasesReasonAndFigure() {
    List<DailyRun.Block> blocks = DailyRun.parse(REPLY);

    Assert.assertEquals(2, blocks.size());
    DailyRun.Entry review = blocks.get(1).getEntries().get(0);
    Assert.assertTrue(review.isReview());
    Assert.assertEquals(Integer.valueOf(2), review.getDays());
    Assert.assertEquals("two_looks", review.getSlipKind());
    Assert.assertEquals(Long.valueOf(1800), blocks.get(1).getEntries().get(1).getRecognitionMs());
    Assert.assertTrue(DailyRun.parse("not an answer").isEmpty());
  }

  @Test
  public void zeroRepsLeaveNoDailyDrill() {
    Assert.assertTrue(DailyRun.parse("{\"blocks\":[]}").isEmpty());
    Assert.assertTrue(DailyRun.parse("{\"blocks\":[{\"family\":\"pll\",\"cases\":["
        + "{\"code\":\"pll_t\",\"reps\":0}]}]}").isEmpty());
  }

  @Test
  public void unsupportedCasesDoNotAdvertiseUnplayableReps() {
    String unknown = "{\"code\":\"pll_unknown\",\"reps\":3}";
    String start = "{\"blocks\":[{\"family\":\"pll\",\"cases\":[";
    Assert.assertTrue(DailyRun.parse(start + unknown + "]}]}").isEmpty());
    String mixed = start + unknown + ",{\"code\":\"pll_t\",\"reps\":1}]}]}";
    DailyRun run = new DailyRun(DailyRun.parse(mixed));
    Assert.assertEquals(1, run.repsPlanned());
    Assert.assertEquals("pll_t", run.next());
    run.record(rep("pll_t", false));
    Assert.assertTrue(run.isDone());
  }

  @Test
  public void progressFromBeforeAnUpgradeCountsOnlyPlayableCases() {
    DailyRun run = new DailyRun(DailyRun.parse("{\"blocks\":[{\"family\":\"pll\",\"cases\":["
        + "{\"code\":\"pll_t\",\"reps\":0},{\"code\":\"pll_h\",\"reps\":2}]}]}"));
    run.restore("{\"dealt\":{\"pll_t\":1,\"pll_h\":1},\"clean_run\":{\"pll_t\":1},"
        + "\"clean\":{\"pll_t\":1,\"pll_h\":1},\"slipped\":[\"pll_t\"],"
        + "\"grown\":[\"pll_t\"],\"last\":\"pll_t\",\"done\":false}");
    Assert.assertEquals(1, run.repsPlanned() - run.getRepsDealt());
    Assert.assertEquals(1, run.getCleanReps());
    Assert.assertEquals("pll_h", run.next());
    Assert.assertFalse(run.progressJson().contains("pll_t"));
  }

  @Test
  public void onlyCasesWithRepsLeftCanKeepADrillOpen() {
    DailyRun run = new DailyRun(DailyRun.parse("{\"blocks\":[{\"family\":\"pll\",\"cases\":["
        + "{\"code\":\"pll_t\",\"reps\":0},{\"code\":\"pll_h\",\"reps\":1}]}]}"));
    Assert.assertEquals(1, run.repsPlanned());
    Assert.assertEquals("pll_h", run.next());
    run.record(rep("pll_h", false));
    Assert.assertTrue(run.isDone());
  }

  @Test
  public void dealsBlockByBlockAndAReviewCaseUntilThreeCleanRunning() {
    DailyRun run = new DailyRun(DailyRun.parse(REPLY));
    List<String> dealt = new ArrayList<String>();
    String next;
    int rep = 0;
    while ((next = run.next()) != null && dealt.size() < 20) {
      dealt.add(next);
      // The T perm's second rep is looked up, which starts its run again.
      run.record(rep(next, next.equals("pll_t") && count(dealt, "pll_t") == 2));
      rep++;
    }

    Assert.assertEquals(Arrays.asList("oll_21", "oll_21", "pll_t", "pll_h", "pll_t", "pll_h",
        "pll_t", "pll_t", "pll_t"), dealt);
    Assert.assertEquals(Collections.singletonList("pll_t"), run.getBackToKnown());
    Assert.assertTrue(run.getSlipped().isEmpty());
    Assert.assertEquals(8, run.getCleanReps());
  }

  @Test
  public void aReviewCaseStopsAtItsPlannedRepsAndComesBackTomorrow() {
    DailyRun run = new DailyRun(DailyRun.parse(REPLY));
    String next;
    while ((next = run.next()) != null) {
      run.record(rep(next, next.equals("pll_t") && run.getRepsDealt() % 2 == 0));
    }

    Assert.assertTrue(run.getBackToKnown().isEmpty());
    Assert.assertEquals(Collections.singletonList("pll_t"), run.getSlipped());
  }

  @Test
  public void opensABlockOnlyAtTheFamilyChange() {
    DailyRun run = new DailyRun(DailyRun.parse(REPLY));
    Assert.assertFalse(run.opensBlock("oll_21")); // the first case has no pause before it
    run.record(rep("oll_21", false));
    Assert.assertFalse(run.opensBlock("oll_21"));
    run.record(rep("oll_21", false));
    Assert.assertTrue(run.opensBlock("pll_t"));
  }

  @Test
  public void theBlocksRepCountGrowsWithASlip() {
    DailyRun run = new DailyRun(DailyRun.parse(REPLY));
    DailyRun.Block pll = run.getBlocks().get(1);
    Assert.assertEquals(3 + 2, run.repsInBlock(pll));
    run.record(rep("pll_t", true));
    Assert.assertEquals(1 + 3 + 2, run.repsInBlock(pll));
    Assert.assertEquals(2, run.repInBlock(pll));
  }

  @Test
  public void aSessionDealsWhatTheRunSaysAndEndsWithIt() {
    List<DailyRun.Block> blocks = DailyRun.parse(REPLY);
    DrillSpec spec = DailyRun.spec(blocks, null);
    Assert.assertTrue(spec.isDaily());
    Assert.assertEquals(9, spec.getReps());
    DrillSession session = new DrillSession(spec, new Random(1));
    DailyRun run = new DailyRun(DailyRun.dealable(blocks, session.getCases()));
    session.setDealer(run);

    Assert.assertTrue(session.nextRep());
    Assert.assertEquals("oll_21", session.getCurrentCase());
    run.record(rep("oll_21", false));
    run.record(rep("oll_21", false));
    Assert.assertTrue(session.nextRep());
    Assert.assertEquals("pll_t", session.getCurrentCase());
    for (String code : Arrays.asList("pll_t", "pll_t", "pll_t", "pll_h", "pll_h")) {
      run.record(rep(code, false));
    }
    Assert.assertFalse(session.nextRep());
  }

  @Test
  public void thePlannedRepsCountAReviewCaseAtItsRunAndGrowWithASlip() {
    DailyRun run = new DailyRun(DailyRun.parse(REPLY));
    Assert.assertEquals(2 + 3 + 2, run.repsPlanned());
    run.record(rep("pll_t", true));
    Assert.assertEquals(2 + 1 + 3 + 2, run.repsPlanned());
  }

  @Test
  public void anInterruptedDayPicksUpWhereItLeft() {
    DailyRun first = new DailyRun(DailyRun.parse(REPLY));
    first.record(rep("oll_21", false));
    first.record(rep("oll_21", false));
    first.record(rep("pll_t", false));
    first.record(rep("pll_h", true));
    DailyRun again = new DailyRun(DailyRun.parse(REPLY));
    again.restore(first.progressJson());

    Assert.assertEquals("pll_t", again.next());
    Assert.assertEquals(4, again.getRepsDealt());
    Assert.assertEquals(first.repsPlanned(), again.repsPlanned());
    Assert.assertEquals(Collections.singletonList("pll_h"), again.getSlipped());
    Assert.assertFalse(DailyRun.isDone(first.progressJson()));
    while (again.next() != null) {
      again.record(rep(again.next(), false));
    }
    Assert.assertTrue(DailyRun.isDone(again.progressJson()));
    again.restore("not progress");
    Assert.assertEquals(0, again.getRepsDealt());
  }

  @Test
  public void aCaseThisAppCannotDealIsDropped() {
    List<DailyRun.Block> blocks = DailyRun.dealable(DailyRun.parse(REPLY),
        Arrays.asList("pll_t", "pll_h"));
    Assert.assertEquals(1, blocks.size());
    Assert.assertEquals("pll", blocks.get(0).getFamily());
  }

  @Test
  public void theBlocksSurviveARoundTrip() {
    List<DailyRun.Block> blocks = DailyRun.parse(DailyRun.toJson(DailyRun.parse(REPLY)));
    Assert.assertEquals(DailyRun.toJson(DailyRun.parse(REPLY)), DailyRun.toJson(blocks));
    Assert.assertEquals("two_looks", blocks.get(1).getEntries().get(0).getSlipKind());
  }

  private static final String SHAKY = "{\"blocks\":[{\"family\":\"pll\",\"cases\":["
      + "{\"code\":\"pll_h\",\"reason\":\"due\",\"reps\":2},"
      + "{\"code\":\"pll_z\",\"reason\":\"slip\",\"reps\":3},"
      + "{\"code\":\"pll_e\",\"reason\":\"cost\",\"reps\":2}]}]}";

  @Test
  public void aBadRepDealsItsCaseOnceMoreUpToThree() {
    DailyRun run = shaky();
    Assert.assertEquals(2 + 3 + 2, run.repsPlanned());

    run.record(rep("pll_h", 800, false)); // 300 ms over a 500 ms usual: slow
    run.record(rep("pll_z", 400, true)); // already at three
    run.record(rep("pll_e", 400, false));
    Assert.assertEquals(3 + 3 + 2, run.repsPlanned());
    run.record(rep("pll_h", 800, true));
    Assert.assertEquals(3 + 3 + 2, run.repsPlanned());

    DailyRun again = shaky();
    again.restore(run.progressJson());
    Assert.assertEquals(run.repsPlanned(), again.repsPlanned());
  }

  @Test
  public void aCleanQuickRepOrASkipKeepsThePlannedReps() {
    DailyRun run = shaky();
    run.record(rep("pll_h", 700, false)); // 200 ms over: within the case's usual
    run.record(new DrillRep("pll_e", "", Collections.<CubeMove>emptyList(), 0, 900, 1500, 12, 0,
        true, true)); // skipped
    Assert.assertEquals(2 + 3 + 2, run.repsPlanned());
  }

  /** A prune replays the day's reps into a fresh run, which must still find the slow ones. */
  @Test
  public void aReplayedDayStillFindsTheSlowRep() {
    DailyRun again = shaky().afresh();
    again.record(rep("pll_h", 800, false));
    Assert.assertEquals(3 + 3 + 2, again.repsPlanned());
  }

  @Test
  public void aCaseWithNoDrillBaselineIsNeverSlow() {
    DailyRun run = new DailyRun(DailyRun.parse(SHAKY));
    run.record(rep("pll_h", 5000, false));
    Assert.assertEquals(2 + 3 + 2, run.repsPlanned());
  }

  private static DailyRun shaky() {
    DailyRun run = new DailyRun(DailyRun.parse(SHAKY));
    run.setUsualRecognition(Collections.singletonMap("pll_h", Long.valueOf(500)));
    return run;
  }

  private static DrillRep rep(String code, long recognitionMs, boolean revealed) {
    return new DrillRep(code, "", Collections.<CubeMove>emptyList(), 0, recognitionMs, 1500, 12, 0,
        revealed, false);
  }

  private static int count(List<String> dealt, String code) {
    return Collections.frequency(dealt, code);
  }

  private static DrillRep rep(String code, boolean revealed) {
    return new DrillRep(code, "", Collections.<CubeMove>emptyList(), 0, 800, 1500, 12, 0,
        revealed, false);
  }
}
