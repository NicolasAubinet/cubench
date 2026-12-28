package com.cube.nanotimer.util.coach;

import static org.junit.Assert.assertEquals;

import java.time.LocalDate;
import org.junit.Test;

public class DrillWeeksTest {
  private final LocalDate monday = LocalDate.of(2026, 12, 28);

  @Test
  public void resumesCountOnceAndOnlyDayCountsTravel() {
    DrillWeeks weeks = new DrillWeeks("", monday.plusDays(2));
    weeks.add(DrillWeeks.Source.DAILY, true, false);
    weeks.add(DrillWeeks.Source.DAILY, false, false);
    weeks = new DrillWeeks(weeks.encode(false), monday.plusDays(2));
    weeks.add(DrillWeeks.Source.DAILY, true, true);
    weeks.add(DrillWeeks.Source.DAILY, true, true);
    weeks.add(DrillWeeks.Source.PLAN, true, false);
    weeks = new DrillWeeks(weeks.encode(false), monday.plusDays(5));
    weeks.add(DrillWeeks.Source.DAILY, true, false);
    assertEquals("2026-12-28,DAILY,2,5,2,1;2026-12-28,PLAN,1,1,1,0", weeks.encode(true));
  }

  @Test
  public void onlyThisAndLastWeekTravelEvenAcrossNewYear() {
    DrillWeeks weeks = new DrillWeeks("", monday.plusDays(6));
    weeks.add(DrillWeeks.Source.MANUAL, true, false);
    weeks = new DrillWeeks(weeks.encode(false), monday.plusWeeks(1));
    weeks.add(DrillWeeks.Source.PRACTICE, true, false);
    assertEquals("2026-12-28,MANUAL,1,1,1,0;2027-01-04,PRACTICE,1,1,1,0", weeks.encode(true));
    assertEquals("2027-01-04,PRACTICE,1,1,1,0",
        new DrillWeeks(weeks.encode(false), monday.plusWeeks(2)).encode(true));
  }
}
