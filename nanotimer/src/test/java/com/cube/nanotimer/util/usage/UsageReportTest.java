package com.cube.nanotimer.util.usage;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.cube.nanotimer.smartcube.step.CmllCases;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import org.json.JSONObject;
import org.junit.Test;

public class UsageReportTest {

  private static final Set<String> NONE_CLEAN = Collections.<String>emptySet();

  private static Map<String, String> votes() {
    Map<String, String> votes = new LinkedHashMap<String, String>();
    votes.put("pll_t", "R U R' U' R' F R2 U' R' U' R U R' F'");
    votes.put("oll_27", "R U R' U R U2 R'");
    return votes;
  }

  @Test
  public void bodyCarriesVersionVotesSortedByCaseAndTheCleanOnes() throws Exception {
    String body = UsageReport.of(votes(), Collections.singleton("pll_t")).getBody();
    assertEquals("{\"usage_version\":2,\"votes\":{\"oll_27\":\"R U R' U R U2 R'\","
        + "\"pll_t\":\"R U R' U' R' F R2 U' R' U' R U R' F'\"},\"clean\":[\"pll_t\"]}", body);
    JSONObject read = new JSONObject(body);
    assertEquals(2, read.getInt("usage_version"));
    assertEquals("R U R' U R U2 R'", read.getJSONObject("votes").getString("oll_27"));
  }

  @Test
  public void cleanNamesOnlyCasesInTheSend() {
    Set<String> clean = new TreeSet<String>(Arrays.asList("oll_27", "oll_1"));
    assertTrue(UsageReport.of(votes(), clean).getBody().endsWith(",\"clean\":[\"oll_27\"]}"));
  }

  @Test
  public void requestHashIsHexSha256OfTheExactBodyBytes() throws Exception {
    UsageReport report = UsageReport.of(votes(), NONE_CLEAN);
    byte[] digest = MessageDigest.getInstance("SHA-256")
        .digest(report.getBody().getBytes(StandardCharsets.UTF_8));
    StringBuilder hex = new StringBuilder();
    for (byte b : digest) {
      hex.append(String.format("%02x", b));
    }
    assertEquals(hex.toString(), report.requestHash());
    assertEquals(64, report.requestHash().length());
  }

  @Test
  public void requestHashOfAKnownBody() {
    // sha256sum of {"usage_version":2,"votes":{},"clean":[]}: lowercase hex, leading zeros kept
    assertEquals("d8fd40e785203c93ab3a0d4e4f77178e4e2a771fee2a25c2523cb795226b5add",
        UsageReport.of(Collections.<String, String>emptyMap(), NONE_CLEAN).requestHash());
  }

  @Test
  public void atMostMaxVotesASend() {
    Map<String, String> many = new TreeMap<String, String>();
    for (int i = 0; i < UsageReport.MAX_VOTES + 20; i++) {
      many.put(String.format("pair_%03d", i), "R U R'");
    }
    Map<String, String> sent = UsageReport.of(many, NONE_CLEAN).getVotes();
    assertEquals(UsageReport.MAX_VOTES, sent.size());
    assertTrue(sent.containsKey("pair_000"));
    assertFalse(sent.containsKey(String.format("pair_%03d", UsageReport.MAX_VOTES)));
  }

  /** 57 OLL, 21 PLL, 41 pairs and 42 CMLL: a first send carries them all. */
  @Test
  public void everyCaseGoesInOneSend() {
    Map<String, String> all = new TreeMap<String, String>();
    for (int i = 1; i <= 57; i++) {
      all.put("oll_" + i, "R U R'");
    }
    for (String pll : new String[] {"aa", "ab", "e", "f", "ga", "gb", "gc", "gd", "h", "ja", "jb",
        "na", "nb", "ra", "rb", "t", "ua", "ub", "v", "y", "z"}) {
      all.put("pll_" + pll, "R U R'");
    }
    for (int i = 1; i <= 41; i++) {
      all.put("pair_" + i, "R U R'");
    }
    for (String cmll : CmllCases.codes()) {
      all.put(cmll, "R U R'");
    }
    assertEquals(161, all.size());
    assertEquals(all, UsageReport.of(all, NONE_CLEAN).getVotes());
  }

  @Test
  public void acceptedMarksOnlyTheTakenCases() {
    UsageReport report = UsageReport.of(votes(), NONE_CLEAN);
    UsageReport.Answer answer =
        report.read(202, "{\"status\":\"received\",\"taken\":[\"oll_27\",\"pll_x\"]}");
    assertEquals(UsageReport.Kind.TAKEN, answer.getKind());
    assertEquals(Collections.singletonMap("oll_27", "R U R' U R U2 R'"), answer.getTaken());
  }

  @Test
  public void anUnreadableAcceptMarksNothing() {
    UsageReport.Answer answer = UsageReport.of(votes(), NONE_CLEAN).read(202, "not json");
    assertEquals(UsageReport.Kind.TAKEN, answer.getKind());
    assertTrue(answer.getTaken().isEmpty());
  }

  @Test
  public void integrityFailedDropsTheSend() {
    UsageReport.Answer answer = UsageReport.of(votes(), NONE_CLEAN).read(403,
        "{\"error\":{\"code\":\"integrity_failed\",\"message\":\"x\"}}");
    assertEquals(UsageReport.Kind.DROPPED, answer.getKind());
    assertTrue(answer.getTaken().isEmpty());
  }

  @Test
  public void limitsAndServiceTroubleAreRetried() {
    UsageReport report = UsageReport.of(votes(), NONE_CLEAN);
    assertEquals(UsageReport.Kind.RETRY, report.read(429, null).getKind());
    assertEquals(UsageReport.Kind.RETRY, report.read(503,
        "{\"error\":{\"code\":\"integrity_unavailable\"}}").getKind());
    assertEquals(UsageReport.Kind.RETRY, report.read(500, null).getKind());
  }

  @Test
  public void anInvalidBodyIsDroppedNotRetried() {
    UsageReport report = UsageReport.of(votes(), NONE_CLEAN);
    assertEquals(UsageReport.Kind.DROPPED, report.read(400, null).getKind());
    assertEquals(UsageReport.Kind.DROPPED, report.read(413, null).getKind());
  }

  @Test
  public void onlyALegacyAcknowledgementNeedsOneDelayedForget() {
    assertEquals(UsageReport.Forget.FOLLOW_UP, UsageReport.forget(202, 0, false));
    assertEquals(UsageReport.Forget.FOLLOW_UP, UsageReport.forget(202, 2, false));
    assertEquals(UsageReport.Forget.DONE, UsageReport.forget(202, 2, true));
    assertEquals(UsageReport.Forget.DONE, UsageReport.forget(202, 3, false));
    assertEquals(UsageReport.Forget.DONE, UsageReport.forget(202, 4, false));
    assertEquals(UsageReport.Forget.DONE, UsageReport.forget(400, 0, false));
    assertEquals(UsageReport.Forget.RETRY, UsageReport.forget(429, 0, true));
    assertEquals(UsageReport.Forget.RETRY, UsageReport.forget(503, 0, false));
  }
}
