package com.cube.nanotimer.util.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.time.LocalDate;
import org.junit.Test;

public class DrillWeeksTest {
  private final LocalDate monday = LocalDate.of(2026, 12, 28);

  @Test
  public void countsEveryRepButEachDayOnlyOnceAcrossSources() {
    DrillWeeks weeks = new DrillWeeks("", monday);
    weeks.add(DrillWeeks.Source.DAILY, true, false);
    weeks.add(DrillWeeks.Source.DAILY, false, false);
    weeks.add(DrillWeeks.Source.MANUAL, true, false);
    weeks.add(DrillWeeks.Source.MANUAL, true, false);
    weeks = new DrillWeeks(weeks.encode(false), monday.plusDays(1));
    weeks.add(DrillWeeks.Source.PRACTICE, true, false);
    weeks = new DrillWeeks(weeks.encode(false), monday.plusDays(3));
    weeks.add(DrillWeeks.Source.PLAN, true, false);
    weeks.add(DrillWeeks.Source.DAILY, true, true);

    String saved = weeks.encode(false);
    DrillWeeks.Summary summary = new DrillWeeks(saved, monday.plusDays(4)).summary();
    assertEquals(7, summary.getReps().intValue());
    assertEquals(3, summary.getDays());
    for (int day = 0; day < 7; day++) {
      assertEquals(day == 2 || day == 3 || day == 5, summary.practiced(day));
    }
    assertEquals(saved, weeks.encode(false));
  }

  @Test
  public void sundayMovesLeftOnMondayAcrossNewYear() {
    DrillWeeks weeks = new DrillWeeks("", monday.plusDays(6));
    weeks.add(DrillWeeks.Source.PRACTICE, true, false);
    assertTrue(weeks.summary().practiced(6));
    assertEquals(1, weeks.summary().getDays());
    weeks = new DrillWeeks(weeks.encode(false), monday.plusWeeks(1));
    DrillWeeks.Summary before = weeks.summary();
    assertEquals(1, before.getReps().intValue());
    assertEquals(1, before.getDays());
    assertTrue(before.practiced(5));
    assertEquals(monday.plusDays(6), before.date(5));
    assertFalse(before.practiced(6));

    weeks.add(DrillWeeks.Source.PLAN, true, false);
    assertEquals(2, weeks.summary().getReps().intValue());
    assertTrue(weeks.summary().practiced(6));
    assertEquals(1, before.getReps().intValue());
  }

  @Test
  public void dropsOnlyTheExpiredDaysRepsFromTheSameSource() {
    String saved = "";
    for (int day = 0; day < 14; day++) {
      DrillWeeks weeks = new DrillWeeks(saved, monday.plusDays(day));
      for (int rep = 0; rep <= day; rep++) {
        weeks.add(DrillWeeks.Source.DAILY, rep == 0, false);
      }
      saved = weeks.encode(false);
      if (day >= 6) {
        DrillWeeks.Summary summary = new DrillWeeks(saved, monday.plusDays(day)).summary();
        assertEquals(7, summary.getDays());
        assertEquals(7 * (day - 2), summary.getReps().intValue());
      }
    }
    DrillWeeks.Summary empty = new DrillWeeks(saved, monday.plusDays(20)).summary();
    assertEquals(0, empty.getDays());
    assertEquals(0, empty.getReps().intValue());
  }

  @Test
  public void legacyTotalsAreHiddenOnlyWhileSplitAcrossTheCutoff() {
    DrillWeeks weeks = new DrillWeeks("2026-12-28,MANUAL,2,30,5,0", monday.plusDays(4));
    weeks.add(DrillWeeks.Source.MANUAL, true, false);
    String saved = weeks.encode(false);
    assertEquals(31, new DrillWeeks(saved, monday.plusDays(6)).summary().getReps().intValue());
    DrillWeeks.Summary split = new DrillWeeks(saved, monday.plusDays(7)).summary();
    assertNull(split.getReps());
    assertEquals(2, split.getDays());
    assertTrue(split.practiced(1));
    assertTrue(split.practiced(3));
    assertEquals(1, new DrillWeeks(saved, monday.plusDays(9)).summary().getReps().intValue());
    assertEquals("2026-12-28,MANUAL,3,31,3,0", weeks.encode(true));
  }

  @Test
  public void aFullWeekCountsAllSevenDaysWithoutChangingWhatTravels() {
    DrillWeeks weeks = new DrillWeeks("2026-12-28,MANUAL,10,186,127,0", monday.plusDays(6));
    assertEquals(7, weeks.summary().getDays());
    assertEquals(186, weeks.summary().getReps().intValue());
    assertEquals("2026-12-28,MANUAL,10,186,7,0", weeks.encode(true));
  }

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
