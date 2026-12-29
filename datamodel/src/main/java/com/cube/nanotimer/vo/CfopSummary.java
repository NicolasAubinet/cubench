package com.cube.nanotimer.vo;

import com.cube.nanotimer.coach.CoachPayloadBuilder;
import com.cube.nanotimer.coach.StepSample;
import com.cube.nanotimer.coach.StepTallies;
import com.cube.nanotimer.session.MethodStatistics;

import java.util.List;
import java.util.concurrent.TimeUnit;

/** The Solve tab's four shares and mean solve time. The newest timestamp stays on the phone. */
public final class CfopSummary {
  public static final int WINDOW = 100;
  private static final int NEW_SOLVES = 25;

  public final long newest;
  public final long meanMs;
  public final double cross;
  public final double f2l;
  public final double oll;
  public final double pll;

  private CfopSummary(long newest, long meanMs, long cross, long f2l, long oll, long pll) {
    this.newest = newest;
    this.meanMs = meanMs;
    double total = (double) cross + f2l + oll + pll;
    this.cross = percent(cross, total);
    this.f2l = percent(f2l, total);
    this.oll = percent(oll, total);
    this.pll = percent(pll, total);
  }

  private static double percent(long mean, double total) {
    return Math.round(100000.0 * mean / total) / 1000.0;
  }

  public static boolean due(long now, long lastSent) {
    return lastSent == 0 || now - lastSent >= TimeUnit.DAYS.toMillis(7);
  }

  public static CfopSummary of(long newest, int fresh, List<StepSample> solves,
      List<StepSample> steps) {
    if (solves.size() != WINDOW || fresh < NEW_SOLVES) {
      return null;
    }
    StepStats solve = new StepTallies(solves).get(CoachPayloadBuilder.SOLVE);
    if (solve == null || solve.getCount() < CoachPayloadBuilder.SOLVE_FLOOR) {
      return null;
    }
    long meanMs = solve.getMeanMs();
    StepTallies tallies = new StepTallies(steps);
    MethodStatistics stats = new MethodStatistics(tallies.getSteps(), tallies.getParts(), WINDOW);
    long cross = mean(stats, "cross");
    long f2l = mean(stats, "f2l");
    long oll = mean(stats, "oll");
    long pll = mean(stats, "pll");
    if (meanMs < 1_000 || meanMs > 3_600_000 || Math.min(cross, f2l) <= 0 || Math.min(oll, pll) <= 0) {
      return null;
    }
    return new CfopSummary(newest, meanMs, cross, f2l, oll, pll);
  }

  private static long mean(MethodStatistics stats, String code) {
    StepStats step = stats.getFamily(code);
    return step == null || step.getCount() < CoachPayloadBuilder.FAMILY_FLOOR ? 0 : step.getMeanMs();
  }
}
