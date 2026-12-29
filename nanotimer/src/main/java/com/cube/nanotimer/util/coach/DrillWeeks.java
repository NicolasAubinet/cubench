package com.cube.nanotimer.util.coach;

import com.cube.nanotimer.Options;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.StringJoiner;

/** Cumulative local weeks. Day masks stay on the phone; only their counts travel. */
public final class DrillWeeks {
  public enum Source { DAILY, PLAN, PRACTICE, MANUAL }

  private final Map<String, int[]> rows = new LinkedHashMap<>();
  private final LocalDate today;
  private final LocalDate monday;

  DrillWeeks(String saved, LocalDate today) {
    this.today = today;
    monday = today.minusDays(today.getDayOfWeek().getValue() - 1);
    for (String line : saved.split(";")) {
      String[] fields = line.split(",");
      if (fields.length != 6 || !(fields[0].equals(monday.toString())
          || fields[0].equals(monday.minusWeeks(1).toString()))) {
        continue;
      }
      try {
        Source source = Source.valueOf(fields[1]);
        rows.put(fields[0] + "," + source, new int[] {Integer.parseInt(fields[2]),
            Integer.parseInt(fields[3]), Integer.parseInt(fields[4]), Integer.parseInt(fields[5])});
      } catch (IllegalArgumentException ignored) {
        // Ignore an unreadable row without interrupting practice.
      }
    }
  }

  void add(Source source, boolean first, boolean completed) {
    int day = today.getDayOfWeek().getValue() - 1;
    String key = monday + "," + source;
    int[] counts = rows.computeIfAbsent(key, k -> new int[4]);
    // A daily set can be resumed, even after pruning a rep from a completed set.
    if (source == Source.DAILY ? (counts[2] & (1 << day)) == 0 : first || counts[1] == 0) {
      counts[0]++;
    }
    counts[1]++;
    counts[2] |= 1 << day;
    if (completed) {
      counts[3] |= 1 << day;
    }
  }

  /** This phone's current Monday to Sunday, across all drill sources. */
  public static Summary thisWeek() {
    return current().summary();
  }

  Summary summary() {
    int mask = 0;
    int reps = 0;
    for (Source source : Source.values()) {
      int[] counts = rows.get(monday + "," + source);
      if (counts != null && counts[1] > 0) {
        mask |= counts[2];
        reps += counts[1];
      }
    }
    return new Summary(mask & 0x7f, reps);
  }

  public static final class Summary {
    private final int mask;
    private final int reps;

    private Summary(int mask, int reps) {
      this.mask = mask;
      this.reps = reps;
    }

    /** Monday is day zero. */
    public boolean practiced(int day) {
      return (mask & (1 << day)) != 0;
    }

    public int getDays() {
      return Integer.bitCount(mask);
    }

    public int getReps() {
      return reps;
    }
  }

  String encode(boolean sending) {
    StringJoiner joined = new StringJoiner(";");
    rows.forEach((key, c) -> joined.add(key + "," + c[0] + "," + c[1] + ","
        + (sending ? Integer.bitCount(c[2]) : c[2]) + ","
        + (sending ? Integer.bitCount(c[3]) : c[3])));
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
