package com.cube.nanotimer.util.coach;

import com.cube.nanotimer.Options;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.StringJoiner;

/** Cumulative local weeks. Day masks stay on the phone; only their counts travel. */
public final class DrillWeeks {
  public enum Source { DAILY, PLAN, PRACTICE, MANUAL }

  private static final class Row {
    int sets;
    int reps;
    int days;
    int completed;
    int legacyDays;
    final int[] daily = new int[7];
  }

  private final Map<String, Row> rows = new LinkedHashMap<>();
  private final LocalDate today;
  private final LocalDate monday;

  DrillWeeks(String saved, LocalDate today) {
    this.today = today;
    monday = today.minusDays(today.getDayOfWeek().getValue() - 1);
    for (String line : saved.split(";")) {
      String[] fields = line.split(",");
      if ((fields.length != 6 && fields.length != 14) || !(fields[0].equals(monday.toString())
          || fields[0].equals(monday.minusWeeks(1).toString()))) {
        continue;
      }
      try {
        Source source = Source.valueOf(fields[1]);
        Row row = new Row();
        row.sets = Integer.parseInt(fields[2]);
        row.reps = Integer.parseInt(fields[3]);
        row.days = Integer.parseInt(fields[4]);
        row.completed = Integer.parseInt(fields[5]);
        row.legacyDays = fields.length == 6 ? row.days : Integer.parseInt(fields[6]);
        for (int i = 7; i < fields.length; i++) {
          row.daily[i - 7] = Integer.parseInt(fields[i]);
        }
        rows.put(fields[0] + "," + source, row);
      } catch (IllegalArgumentException ignored) {
        // Ignore an unreadable row without interrupting practice.
      }
    }
  }

  void add(Source source, boolean first, boolean completed) {
    int day = today.getDayOfWeek().getValue() - 1;
    String key = monday + "," + source;
    Row row = rows.computeIfAbsent(key, k -> new Row());
    // A daily set can be resumed, even after pruning a rep from a completed set.
    if (source == Source.DAILY ? (row.days & (1 << day)) == 0 : first || row.reps == 0) {
      row.sets++;
    }
    row.reps++;
    row.daily[day]++;
    row.days |= 1 << day;
    if (completed) {
      row.completed |= 1 << day;
    }
  }

  /** Today and the preceding six local dates, across all drill sources. */
  public static Summary lastSevenDays() {
    return current().summary();
  }

  Summary summary() {
    int mask = 0;
    int reps = 0;
    boolean exact = true;
    LocalDate start = today.minusDays(6);
    for (int week = 0; week <= 1; week++) {
      LocalDate first = monday.minusWeeks(week);
      int offset = (int) (first.toEpochDay() - start.toEpochDay());
      for (Source source : Source.values()) {
        Row row = rows.get(first + "," + source);
        if (row == null) {
          continue;
        }
        int legacyReps = row.reps;
        int included = 0;
        for (int day = 0; day < 7; day++) {
          legacyReps -= row.daily[day];
          int dot = offset + day;
          if (dot >= 0 && dot < 7 && (row.days & (1 << day)) != 0) {
            mask |= 1 << dot;
            included |= 1 << day;
            reps += row.daily[day];
          }
        }
        // Older versions saved a single total for all marked days of a source.
        if ((row.legacyDays & included) != 0) {
          exact &= (row.legacyDays & included) == row.legacyDays;
          reps += legacyReps;
        }
      }
    }
    return new Summary(start, mask, exact ? reps : null);
  }

  public static final class Summary {
    private final LocalDate start;
    private final int mask;
    private final Integer reps;

    private Summary(LocalDate start, int mask, Integer reps) {
      this.start = start;
      this.mask = mask;
      this.reps = reps;
    }

    public LocalDate date(int day) {
      return start.plusDays(day);
    }

    /** Today is day six. */
    public boolean practiced(int day) {
      return (mask & (1 << day)) != 0;
    }

    public int getDays() {
      return Integer.bitCount(mask);
    }

    /** Null when a weekly total from an older version straddles the cutoff. */
    public Integer getReps() {
      return reps;
    }
  }

  String encode(boolean sending) {
    StringJoiner joined = new StringJoiner(";");
    rows.forEach((key, row) -> {
      String prefix = key + "," + row.sets + "," + row.reps + ",";
      if (sending) {
        joined.add(prefix + Integer.bitCount(row.days) + "," + Integer.bitCount(row.completed));
      } else {
        StringJoiner local = new StringJoiner(",");
        local.add(prefix + row.days + "," + row.completed + "," + row.legacyDays);
        for (int reps : row.daily) {
          local.add(Integer.toString(reps));
        }
        joined.add(local.toString());
      }
    });
    return joined.toString();
  }

  public static void record(Source source, boolean first, boolean completed) {
    DrillWeeks weeks = current();
    weeks.add(source, first, completed);
    Options.INSTANCE.setCoachDrillWeeks(weeks.encode(false));
  }

  static DrillWeeks current() {
    return new DrillWeeks(Options.INSTANCE.getCoachDrillWeeks(), LocalDate.now());
  }
}
