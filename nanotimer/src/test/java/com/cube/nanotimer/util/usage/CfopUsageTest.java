package com.cube.nanotimer.util.usage;

import static org.junit.Assert.*;

import com.cube.nanotimer.coach.StepBaseline;
import com.cube.nanotimer.coach.StepSample;
import com.cube.nanotimer.vo.CfopSummary;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import org.json.JSONObject;
import org.junit.Test;

public class CfopUsageTest {
  private static final long NEWEST = 1798500000123L;
  private final List<StepSample> solves = new ArrayList<>();
  private final List<StepSample> steps = new ArrayList<>();

  public CfopUsageTest() {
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
    assertTrue(CfopSummary.due(123, 0));
    long week = TimeUnit.DAYS.toMillis(7);
    assertFalse(CfopSummary.due(NEWEST + week - 1, NEWEST));
    assertTrue(CfopSummary.due(NEWEST + week, NEWEST));
    assertNull(CfopSummary.of(NEWEST, 99, solves.subList(1, 100), steps));
    assertNull(CfopSummary.of(NEWEST, 24, solves, steps));
    assertNotNull(CfopSummary.of(NEWEST, 25, solves, steps));
    steps.removeIf(step -> step.getCode().equals("cross"));
    assertNull(CfopSummary.of(NEWEST, 25, solves, steps));
  }

  @Test
  public void sendsOnlyTheSplitAndMillisecondMeanEvenWithSkipsAndNoChangedVotes() throws Exception {
    CfopSummary summary = CfopSummary.of(NEWEST, 100, solves, steps);
    UsageReport report = UsageReport.of(Collections.emptyMap(), Collections.emptySet(), summary);
    JSONObject root = new JSONObject(report.getBody());
    assertEquals(3, root.getInt("usage_version"));
    assertEquals(4, root.length());
    assertEquals(0, root.getJSONObject("votes").length());
    JSONObject cfop = root.getJSONObject("cfop");
    assertEquals(6, cfop.length());
    assertEquals(100, cfop.getInt("solves"));
    assertEquals(20_437, cfop.getInt("mean_ms"));
    assertEquals(13, cfop.getDouble("cross"), 1e-8);
    assertEquals(52, cfop.getDouble("f2l"), 1e-8);
    assertEquals(15, cfop.getDouble("oll"), 1e-8);
    assertEquals(20, cfop.getDouble("pll"), 1e-8);
    assertFalse(report.getBody().contains(Long.toString(NEWEST)));
  }

  @Test
  public void summaryAndVotesHaveIndependentAcknowledgements() {
    UsageReport report = UsageReport.of(Collections.singletonMap("pll_t", "R"),
        Collections.emptySet(), CfopSummary.of(NEWEST, 25, solves, steps));
    assertEquals(1, report.getVotes().size());
    assertFalse(report.read(202, "{\"taken\":[\"pll_t\"]}").cfopTaken);
    assertFalse(report.read(202, "{}").cfopTaken);
    assertFalse(report.read(503, "{\"taken\":[\"cfop\"]}").cfopTaken);
    UsageReport.Answer answer = report.read(202, "{\"taken\":[\"cfop\"]}");
    assertTrue(answer.cfopTaken);
    assertTrue(answer.getTaken().isEmpty());
  }

  @Test
  public void versionRefusalRetriesOnlyVotesWithTheCleanFlagsAndANewBody() throws Exception {
    String refusal = "{\"error\":{\"code\":\"payload_too_new\"}}";
    UsageReport report = UsageReport.of(Collections.singletonMap("pll_t", "R"),
        Collections.singleton("pll_t"), CfopSummary.of(NEWEST, 25, solves, steps));
    List<String> calls = new ArrayList<>();
    UsageReport.Answer answer = UsageWorker.send(report, Collections.singleton("pll_t"), next -> {
      if (next == report) {
        calls.add("v3");
        return next.read(400, refusal);
      }
      calls.add(next.getBody());
      assertNotEquals(report.requestHash(), next.requestHash());
      return next.read(202, "{\"taken\":[\"pll_t\",\"cfop\"]}");
    }, () -> calls.add("pause"));
    assertEquals(Arrays.asList("v3", "pause",
        "{\"usage_version\":2,\"votes\":{\"pll_t\":\"R\"},\"clean\":[\"pll_t\"]}"), calls);
    assertEquals(report.getVotes(), answer.getTaken());
    assertFalse(answer.cfopTaken);
    assertEquals(UsageReport.Kind.DROPPED, report.read(400, "bad").getKind());
    assertEquals(UsageReport.Kind.DROPPED, report.read(400, refusal.replace("too_new", "invalid")).getKind());
    assertEquals(UsageReport.Kind.DROPPED, UsageReport.of(report.getVotes(), Collections.emptySet())
        .read(400, refusal).getKind());
  }

  @Test
  public void versionRefusalOnSummaryAloneDoesNotSendAnEmptyReport() throws Exception {
    UsageReport report = UsageReport.of(Collections.emptyMap(), Collections.emptySet(),
        CfopSummary.of(NEWEST, 25, solves, steps));
    List<String> calls = new ArrayList<>();
    assertNull(UsageWorker.send(report, Collections.emptySet(), next -> {
      calls.add("send");
      return next.read(400, "{\"error\":{\"code\":\"payload_too_new\"}}");
    }, () -> calls.add("pause")));
    assertEquals(Arrays.asList("send", "pause"), calls);
  }

  @Test
  public void oldSmallOrMalformedSnapshotsKeepTheFallbackAndTheAlgorithmData() {
    String valid = "{\"usage_version\":3,\"cases\":{},\"cfop\":{\"users\":30,\"cross\":14,"
        + "\"f2l\":51,\"oll\":15,\"pll\":20}}";
    List<String> codes = Arrays.asList("cross", "f2l", "oll", "pll");
    Map<String, Double> live = UsageShares.snapshot(valid).cfop;
    assertEquals(0.14, StepBaseline.typicalShares("cfop", codes, live).get("cross"), 1e-8);
    assertTrue(StepBaseline.typicalShares("roux", codes, live).isEmpty());
    for (String text : Arrays.asList("{\"cases\":{}}", valid.replace("30", "29"),
        valid.replace("14", "15"), valid.replace("14", "\"14\""), valid.replace("oll", "other"))) {
      UsageShares.Snapshot snapshot = UsageShares.snapshot(text);
      assertNotNull(snapshot.figures);
      assertNull(snapshot.cfop);
      assertEquals(0.13017, StepBaseline.typicalShares("cfop", codes, snapshot.cfop).get("cross"), 1e-8);
    }
  }
}
