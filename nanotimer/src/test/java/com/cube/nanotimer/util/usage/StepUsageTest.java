package com.cube.nanotimer.util.usage;

import static org.junit.Assert.*;

import com.cube.nanotimer.coach.StepBaseline;
import com.cube.nanotimer.coach.StepSample;
import com.cube.nanotimer.vo.CubeMethod;
import com.cube.nanotimer.vo.StepSummary;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import org.json.JSONObject;
import org.junit.Test;

public class StepUsageTest {
  private static final long NEWEST = 1798500000123L;
  private static final List<String> CFOP = Arrays.asList("cross", "f2l", "oll", "pll");
  private static final List<String> ROUX = Arrays.asList("fb", "sb", "cmll", "lse");
  private static final StepSummary.Request REQUEST = new StepSummary.Request(CubeMethod.CFOP, CFOP, 0);
  private final List<StepSample> solves = new ArrayList<>();
  private final List<StepSample> steps = new ArrayList<>();

  public StepUsageTest() {
    for (int i = 0; i < 100; i++) {
      solves.add(new StepSample("solve", i % 2 == 0 ? 20_400 : 20_474, 0, false, i));
      steps.add(new StepSample("cross", 2600, 0, false, i));
      steps.add(new StepSample("f2l", 10400, 3000, false, i));
      steps.add(new StepSample("oll_27", 3000, 800, false, i));
      steps.add(new StepSample(i < 5 ? "pll_skip" : "pll_t", i < 5 ? 0 : 4000, 0, false, i));
    }
  }

  @Test
  public void requiresAFullWindowAndBothRefreshConditions() {
    assertTrue(StepSummary.due(123, 0));
    long week = TimeUnit.DAYS.toMillis(7);
    assertFalse(StepSummary.due(NEWEST + week - 1, NEWEST));
    assertTrue(StepSummary.due(NEWEST + week, NEWEST));
    assertNull(StepSummary.of(REQUEST, NEWEST, 99, solves.subList(1, 100), steps));
    assertNull(StepSummary.of(REQUEST, NEWEST, 24, solves, steps));
    assertNotNull(summary());
    steps.removeIf(step -> step.getCode().equals("cross"));
    assertNull(summary());
  }

  private StepSummary summary() {
    return StepSummary.of(REQUEST, NEWEST, 25, solves, steps);
  }

  @Test
  public void sendsOnlyTheSplitAndMillisecondMeanEvenWithSkipsAndNoChangedVotes() throws Exception {
    UsageReport report = UsageReport.of(Collections.emptyMap(), Collections.emptySet(),
        Collections.singletonList(summary()));
    JSONObject root = new JSONObject(report.getBody());
    assertEquals(3, root.getInt("usage_version"));
    assertEquals(4, root.length());
    assertEquals(0, root.getJSONObject("votes").length());
    JSONObject sent = root.getJSONObject("summaries").getJSONObject("cfop");
    assertEquals(3, sent.length());
    assertEquals(100, sent.getInt("solves"));
    assertEquals(20_437, sent.getInt("mean_ms"));
    JSONObject cfop = sent.getJSONObject("steps");
    assertEquals(4, cfop.length());
    assertEquals(13, cfop.getDouble("cross"), 1e-8);
    assertEquals(52, cfop.getDouble("f2l"), 1e-8);
    assertEquals(15, cfop.getDouble("oll"), 1e-8);
    assertEquals(20, cfop.getDouble("pll"), 1e-8);
    assertFalse(report.getBody().contains(Long.toString(NEWEST)));
  }

  @Test
  public void eachMethodAndVotesHaveIndependentAcknowledgements() throws Exception {
    List<StepSample> roux = new ArrayList<>();
    for (int i = 0; i < 100; i++) {
      roux.add(new StepSample("fb", 4000, 0, false, i));
      roux.add(new StepSample("sb", 6000, 0, false, i));
      roux.add(new StepSample("cmll_1", 3000, 0, false, i));
      roux.add(new StepSample("lse", 7000, 0, false, i));
      roux.add(new StepSample("lse_eo", 1800, 0, true, i));
    }
    StepSummary.Request request = new StepSummary.Request(CubeMethod.ROUX, ROUX, 0);
    assertNull(StepSummary.of(request, NEWEST, 25, solves, steps));
    StepSummary blocks = StepSummary.of(request, NEWEST, 25, solves, roux);
    assertEquals(35.0, blocks.percentages.get("lse"), 1e-8);
    assertEquals(4, blocks.percentages.size());
    UsageReport report = UsageReport.of(Collections.singletonMap("pll_t", "R"),
        Collections.emptySet(), Arrays.asList(summary(), blocks));
    assertEquals(2, new JSONObject(report.getBody()).getJSONObject("summaries").length());
    assertEquals(1, report.getVotes().size());
    assertTrue(report.read(202, "{\"taken\":[\"pll_t\"]}").methodsTaken.isEmpty());
    assertTrue(report.read(202, "{}").methodsTaken.isEmpty());
    assertTrue(report.read(503, "{\"taken\":[\"steps:cfop\"]}").methodsTaken.isEmpty());
    UsageReport.Answer answer = report.read(202, "{\"taken\":[\"steps:roux\",\"steps:lbl\"]}");
    assertEquals(Collections.singleton(CubeMethod.ROUX), answer.methodsTaken);
    assertTrue(answer.getTaken().isEmpty());
  }

  @Test
  public void versionRefusalRetriesOnlyVotesWithTheCleanFlagsAndANewBody() throws Exception {
    String refusal = "{\"error\":{\"code\":\"payload_too_new\"}}";
    UsageReport report = UsageReport.of(Collections.singletonMap("pll_t", "R"),
        Collections.singleton("pll_t"), Collections.singletonList(summary()));
    List<String> calls = new ArrayList<>();
    UsageReport.Answer answer = UsageWorker.send(report, Collections.singleton("pll_t"), next -> {
      if (next == report) {
        calls.add("v3");
        return next.read(400, refusal);
      }
      calls.add(next.getBody());
      assertNotEquals(report.requestHash(), next.requestHash());
      return next.read(202, "{\"taken\":[\"pll_t\",\"steps:cfop\"]}");
    }, () -> calls.add("pause"));
    assertEquals(Arrays.asList("v3", "pause",
        "{\"usage_version\":2,\"votes\":{\"pll_t\":\"R\"},\"clean\":[\"pll_t\"]}"), calls);
    assertEquals(report.getVotes(), answer.getTaken());
    assertTrue(answer.methodsTaken.isEmpty());
    assertEquals(UsageReport.Kind.DROPPED, report.read(400, "bad").getKind());
    assertEquals(UsageReport.Kind.DROPPED, report.read(400, refusal.replace("too_new", "invalid")).getKind());
    assertEquals(UsageReport.Kind.DROPPED, UsageReport.of(report.getVotes(), Collections.emptySet())
        .read(400, refusal).getKind());
  }

  @Test
  public void versionRefusalOnSummaryAloneDoesNotSendAnEmptyReport() throws Exception {
    UsageReport report = UsageReport.of(Collections.emptyMap(), Collections.emptySet(),
        Collections.singletonList(summary()));
    List<String> calls = new ArrayList<>();
    assertNull(UsageWorker.send(report, Collections.emptySet(), next -> {
      calls.add("send");
      return next.read(400, "{\"error\":{\"code\":\"payload_too_new\"}}");
    }, () -> calls.add("pause")));
    assertEquals(Arrays.asList("send", "pause"), calls);
  }

  @Test
  public void oldSmallOrMalformedSnapshotsKeepTheFallbackAndTheAlgorithmData() {
    String valid = "{\"usage_version\":3,\"cases\":{},\"step_families\":{"
        + "\"cfop\":[\"cross\",\"f2l\",\"oll\",\"pll\"],\"roux\":[\"fb\",\"sb\",\"cmll\",\"lse\"]},"
        + "\"baselines\":{\"cfop\":{\"users\":30,\"steps\":{\"cross\":14,\"f2l\":51,\"oll\":15,\"pll\":20}},"
        + "\"roux\":{\"users\":43,\"steps\":{\"fb\":19.45,\"sb\":28.55,\"cmll\":18,\"lse\":34}}}}";
    Map<String, Map<String, Double>> live = UsageShares.snapshot(valid).baselines;
    assertEquals(0.14, StepBaseline.typicalShares("cfop", CFOP, live).get("cross"), 1e-8);
    assertEquals(0.1945, StepBaseline.typicalShares("roux", ROUX, live).get("fb"), 1e-8);
    assertTrue(StepBaseline.typicalShares("roux", CFOP, live).isEmpty());
    assertTrue(StepBaseline.typicalShares("lbl", CFOP, live).isEmpty());
    assertTrue(UsageShares.snapshot(valid.replace("30", "29")).baselines.containsKey("roux"));
    for (String text : Arrays.asList("{\"cases\":{}}", valid.replace("30", "29"),
        valid.replace("14", "15"), valid.replace("14", "\"14\""), valid.replace("\"oll\":", "\"other\":"))) {
      UsageShares.Snapshot snapshot = UsageShares.snapshot(text);
      assertNotNull(snapshot.figures);
      assertFalse(snapshot.baselines.containsKey("cfop"));
      assertEquals(0.13017, StepBaseline.typicalShares("cfop", CFOP, snapshot.baselines).get("cross"), 1e-8);
    }
  }
}
