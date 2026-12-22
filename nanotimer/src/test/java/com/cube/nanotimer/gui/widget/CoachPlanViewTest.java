package com.cube.nanotimer.gui.widget;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.cube.nanotimer.coach.CoachPayload;
import com.cube.nanotimer.coach.FocusArea;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

public class CoachPlanViewTest {

  @Test
  public void priorityKeepsTheStepWhenTheTitleCanAlsoDescribeAnotherStep() {
    String title = "Freezes while turning";
    assertEquals("F2L — Freezes while turning",
        CoachPlanView.priorityName(Arrays.asList("F2L", "Cross", "F2L"), title));
    assertEquals("F2L", CoachPlanView.priorityName(Arrays.asList("F2L", "Cross", "PLL"), title));
  }

  @Test
  public void moreLookingThanTurningRequiresMoreThanHalfOfThatStep() {
    FocusArea area = new FocusArea(FocusArea.Reason.RECOGNITION_HEAVY,
        Collections.singletonList("f2l"), Collections.emptyList(), null, null);
    assertFalse(CoachPlanView.moreLooking(area, looking("f2l", 900)));
    assertFalse(CoachPlanView.moreLooking(area, looking("f2l", 1750)));
    assertTrue(CoachPlanView.moreLooking(area, looking("f2l", 1751)));
    assertFalse(CoachPlanView.moreLooking(area, looking("pll", 2000)));
  }

  private static CoachPayload looking(String step, long lookingMs) {
    return CoachPayload.parse("{\"schema_version\":22,\"puzzle\":\"3x3\",\"method\":\"cfop\","
        + "\"families\":[{\"code\":\"" + step + "\",\"count\":100,\"mean_ms\":3500,"
        + "\"recognition_ms\":" + lookingMs + ",\"std_dev_ms\":100,\"best_ms\":100,"
        + "\"rejection_rate\":0}]}");
  }

  @Test
  public void splitsTheFirstOfTwoSentences() {
    assertArrayEquals(new String[] {"Your F2L pairs are 0.6 seconds faster than last week.",
        "This week the time is in your last layer."},
        CoachPlanView.splitWin("Your F2L pairs are 0.6 seconds faster than last week. "
            + "This week the time is in your last layer."));
  }

  /** Every plan written before the opening sentence was asked for is one sentence. */
  @Test
  public void keepsASingleSentenceWhole() {
    assertArrayEquals(new String[] {null, "Your Gb perm is losing 2.35 seconds, so drill it."},
        CoachPlanView.splitWin("Your Gb perm is losing 2.35 seconds, so drill it."));
  }

  @Test
  public void hasNothingToSplitWithoutAHeadline() {
    assertArrayEquals(new String[] {null, null}, CoachPlanView.splitWin(null));
    assertArrayEquals(new String[] {null, null}, CoachPlanView.splitWin("  "));
  }
}
