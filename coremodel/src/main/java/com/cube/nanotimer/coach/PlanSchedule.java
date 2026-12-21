package com.cube.nanotimer.coach;

/**
 * When the next plan may be asked for. A plan is due a week after the last one and then waits for
 * enough new solves, so an idle week neither loses a plan nor repeats one.
 *
 * <p>The times are the device's own and never leave it. Only solves of the plans' solve type are
 * counted: drill reps are not.
 */
public final class PlanSchedule {

  private static final long HOUR_MS = 60L * 60 * 1000;
  private static final long DAY_MS = 24 * HOUR_MS;

  /** How long after a plan the next one is due. */
  public static final long PERIOD_MS = 7 * DAY_MS;

  /** How long after a solve a plan is not asked for, so it reads the whole session. */
  public static final long QUIET_MS = 15L * 60 * 1000;

  /** The day before the next plan is due, the solver is told how many solves it still needs. */
  public static final long NUDGE_AFTER_MS = PERIOD_MS - DAY_MS;

  /** Two days after that, a solver who still has not rated the last plan is told once more. */
  public static final long SECOND_NUDGE_AFTER_MS = NUDGE_AFTER_MS + 2 * DAY_MS;

  public enum State {
    /** Less than a week since the last plan. */
    NOT_DUE,
    /** Due, and short of solves by {@link #getSolvesNeeded}. */
    NEEDS_SOLVES,
    /** Due with enough solves, but the last solve is too recent. */
    QUIET,
    READY
  }

  private final long lastPlanAt;
  private final long lastSolveAt;
  private final long now;
  private final int solvesNeeded;

  private PlanSchedule(long lastPlanAt, long lastSolveAt, long now, int solvesNeeded) {
    this.lastPlanAt = lastPlanAt;
    this.lastSolveAt = lastSolveAt;
    this.now = now;
    this.solvesNeeded = solvesNeeded;
  }

  /**
   * @param lastPlanAt when the last plan was written for any solve type, 0 when there is none
   * @param solves how many solves the plans' solve type has under its method
   * @param solvesSince how many of those were done after the last plan
   * @param lastSolveAt when the newest of them was done, 0 when there is none
   */
  public static PlanSchedule of(long lastPlanAt, int solves, int solvesSince, long lastSolveAt,
      long now) {
    // A time ahead of the clock means the clock was set back. The week is counted from now, which
    // only holds if the caller also stores now as the last plan's time.
    long plan = Math.min(lastPlanAt, now);
    int needed = CoachPayloadBuilder.PLAN_FLOOR - solves;
    if (plan != 0) {
      needed = Math.max(needed, CoachPayloadBuilder.SINCE_FLOOR - solvesSince);
    }
    // A solve dated ahead of the clock is no session: it would hold the plan back until then.
    return new PlanSchedule(plan, lastSolveAt > now ? 0 : lastSolveAt, now, Math.max(needed, 0));
  }

  public State getState() {
    if (!isFirst() && now < getDueAt()) {
      return State.NOT_DUE;
    }
    if (solvesNeeded > 0) {
      return State.NEEDS_SOLVES;
    }
    return inSession() ? State.QUIET : State.READY;
  }

  /** True when no plan was ever written, so neither the week nor the new solves are waited for. */
  public boolean isFirst() {
    return lastPlanAt == 0;
  }

  /** How many more solves the next plan needs, 0 when it has them. Counted before it is due too. */
  public int getSolvesNeeded() {
    return solvesNeeded;
  }

  /** When the next plan is due, 0 for a first plan. */
  public long getDueAt() {
    return isFirst() ? 0 : lastPlanAt + PERIOD_MS;
  }

  /** How many days are left before the next plan is due, a started day counting, 0 once it is. */
  public int getDaysUntilDue() {
    long left = getDueAt() - now;
    return left <= 0 ? 0 : (int) ((left + DAY_MS - 1) / DAY_MS);
  }

  /** How many hours are left before the next plan is due, a started hour counting, 0 once it is. */
  public int getHoursUntilDue() {
    long left = getDueAt() - now;
    return left <= 0 ? 0 : (int) ((left + HOUR_MS - 1) / HOUR_MS);
  }

  /** When the last solve stops holding a plan back, 0 when there is no solve. */
  public long getQuietUntil() {
    return lastSolveAt == 0 ? 0 : lastSolveAt + QUIET_MS;
  }

  /**
   * Whether to ask now. A first plan asked for from the screen does not wait for the session to
   * end: the solver is looking at it.
   */
  public boolean mayAsk(boolean onScreen) {
    State state = getState();
    return state == State.READY || (state == State.QUIET && isFirst() && onScreen);
  }

  /**
   * Whether to tell the solver how many solves are missing: once per plan, the day before the next
   * one is due, and never during a session.
   *
   * @param lastNudgeAt when the solver was last told, 0 when never
   */
  public boolean nudgeDue(long lastNudgeAt) {
    return nudgeDue(lastNudgeAt, false);
  }

  /**
   * As {@link #nudgeDue(long)}, but with the next plan also held for the last one's rating, which
   * is worth telling even with enough solves.
   */
  public boolean nudgeDue(long lastNudgeAt, boolean ratingOwed) {
    return nudgeOwed(lastNudgeAt, ratingOwed) && !inSession();
  }

  /** Whether the solver is still to be told, whether or not a session holds it back for now. */
  public boolean nudgeOwed(long lastNudgeAt) {
    return nudgeOwed(lastNudgeAt, false);
  }

  /**
   * As {@link #nudgeOwed(long)}, with the next plan held for the last one's rating or not. A rating
   * still owed is told a second time, {@link #SECOND_NUDGE_AFTER_MS} after the plan.
   */
  public boolean nudgeOwed(long lastNudgeAt, boolean ratingOwed) {
    if (isFirst() || (solvesNeeded == 0 && !ratingOwed)) {
      return false;
    }
    if (lastNudgeAt < lastPlanAt) {
      return now >= lastPlanAt + NUDGE_AFTER_MS;
    }
    long secondAt = secondNudgeAt(lastNudgeAt);
    return ratingOwed && secondAt != 0 && now >= secondAt;
  }

  private long secondNudgeAt(long lastNudgeAt) {
    long dayEight = lastPlanAt + SECOND_NUDGE_AFTER_MS;
    return isFirst() || lastNudgeAt < lastPlanAt || lastNudgeAt >= dayEight
        ? 0 : Math.max(dayEight, lastNudgeAt + DAY_MS);
  }

  /** When to retry a day-eight reminder held back by a late first one, or 0 if no retry is needed. */
  public long deferredRatingReminderAt(long lastNudgeAt) {
    long retry = secondNudgeAt(lastNudgeAt);
    return now >= lastPlanAt + SECOND_NUDGE_AFTER_MS && retry > now ? retry : 0;
  }

  private boolean inSession() {
    return lastSolveAt != 0 && now < getQuietUntil();
  }
}
