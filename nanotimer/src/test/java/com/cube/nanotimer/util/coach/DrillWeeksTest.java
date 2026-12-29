package com.cube.nanotimer.util.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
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
    assertEquals(7, summary.getReps());
    assertEquals(3, summary.getDays());
    for (int day = 0; day < 7; day++) {
      assertEquals(day == 0 || day == 1 || day == 3, summary.practiced(day));
    }
    assertEquals(saved, weeks.encode(false));
  }

  @Test
  public void mondayStartsEmptyEvenWithSundayStillStored() {
    DrillWeeks weeks = new DrillWeeks("", monday.plusDays(6));
    weeks.add(DrillWeeks.Source.PRACTICE, true, false);
    assertTrue(weeks.summary().practiced(6));
    assertEquals(1, weeks.summary().getDays());
    weeks = new DrillWeeks(weeks.encode(false), monday.plusWeeks(1));
    DrillWeeks.Summary empty = weeks.summary();
    assertEquals(0, empty.getReps());
    assertEquals(0, empty.getDays());
    assertFalse(empty.practiced(6));

    weeks.add(DrillWeeks.Source.PLAN, true, false);
    assertEquals(1, weeks.summary().getReps());
    assertTrue(weeks.summary().practiced(0));
    assertFalse(weeks.summary().practiced(6));
    assertEquals(0, empty.getReps());
  }

  @Test
  public void aFullWeekCountsAllSevenDaysWithoutChangingWhatTravels() {
    DrillWeeks weeks = new DrillWeeks("2026-12-28,MANUAL,10,186,127,0", monday.plusDays(6));
    assertEquals(7, weeks.summary().getDays());
    assertEquals(186, weeks.summary().getReps());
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
