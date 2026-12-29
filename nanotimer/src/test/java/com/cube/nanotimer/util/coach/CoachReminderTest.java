package com.cube.nanotimer.util.coach;

import com.cube.nanotimer.util.coach.CoachReminder.Reason;

import org.junit.Assert;
import org.junit.Test;

public class CoachReminderTest {
  @Test
  public void noPlanOrNothingToPractiseStaysQuiet() {
    Assert.assertEquals(Reason.NONE, CoachReminder.reason(0, 0, false, true));
    Assert.assertEquals(Reason.NONE, CoachReminder.reason(10, 10, false, false));
  }

  @Test
  public void firstVisitShowsTheNewPlanEvenWhenThereIsAlsoADrill() {
    Assert.assertEquals(Reason.PLAN, CoachReminder.reason(10, 0, false, false));
    Assert.assertEquals(Reason.PLAN, CoachReminder.reason(10, 5, false, true));
    Assert.assertEquals(Reason.DRILL, CoachReminder.reason(10, 10, false, true));
  }

  @Test
  public void visitDismissesForTodayEvenIfTheDrillIsUnfinished() {
    Assert.assertEquals(Reason.NONE, CoachReminder.reason(10, 10, true, true));
    Assert.assertEquals(Reason.NONE, CoachReminder.reason(20, 10, true, true));
  }
}
