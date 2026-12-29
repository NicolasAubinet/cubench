package com.cube.nanotimer.vo;

import com.cube.nanotimer.coach.CoachPayloadBuilder;
import com.cube.nanotimer.coach.StepSample;
import com.cube.nanotimer.coach.StepTallies;
import com.cube.nanotimer.session.MethodStatistics;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/** One method's Solve tab shares and mean solve time. The newest timestamp stays on the phone. */
public final class StepSummary {
  public static final int WINDOW = 100;
  private static final int NEW_SOLVES = 25;

  public static final class Request {
    public final CubeMethod method;
    public final List<String> families;
    public final long since;

    public Request(CubeMethod method, List<String> families, long since) {
      this.method = method;
      this.families = families;
      this.since = since;
    }
  }

  public final CubeMethod method;
  public final long newest;
  public final long meanMs;
  public final Map<String, Double> percentages;

  private StepSummary(CubeMethod method, long newest, long meanMs, Map<String, Double> percentages) {
    this.method = method;
    this.newest = newest;
    this.meanMs = meanMs;
    this.percentages = Collections.unmodifiableMap(percentages);
  }

  public static boolean due(long now, long lastSent) {
    return lastSent == 0 || now - lastSent >= TimeUnit.DAYS.toMillis(7);
  }

  public static StepSummary of(Request request, long newest, int fresh, List<StepSample> solves,
      List<StepSample> steps) {
    if (solves.size() != WINDOW || fresh < NEW_SOLVES || request.families.size() < 2) {
      return null;
    }
    StepStats solve = new StepTallies(solves).get(CoachPayloadBuilder.SOLVE);
    if (solve == null || solve.getCount() < CoachPayloadBuilder.SOLVE_FLOOR
        || solve.getMeanMs() < 1_000 || solve.getMeanMs() > 3_600_000) {
      return null;
    }
    StepTallies tallies = new StepTallies(steps);
    MethodStatistics stats = new MethodStatistics(tallies.getSteps(), tallies.getParts(), WINDOW);
    Map<String, Double> shares = new LinkedHashMap<>();
    double total = 0;
    for (StepStats family : stats.getFamilies()) {
      if (request.families.contains(family.getCode())
          && family.getCount() >= CoachPayloadBuilder.FAMILY_FLOOR && family.getMeanMs() > 0) {
        shares.put(family.getCode(), (double) family.getMeanMs());
        total += family.getMeanMs();
      }
    }
    if (shares.size() != request.families.size()) {
      return null;
    }
    for (Map.Entry<String, Double> entry : shares.entrySet()) {
      double percent = Math.round(entry.getValue() * 100_000 / total) / 1000.0;
      if (percent <= 0) {
        return null;
      }
      entry.setValue(percent);
    }
    return new StepSummary(request.method, newest, solve.getMeanMs(), shares);
  }
}
