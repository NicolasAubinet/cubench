package com.cube.nanotimer.cube;

import com.cube.nanotimer.cube.SolveMovesFormat.Move;
import com.cube.nanotimer.vo.CubeMethod;
import com.cube.nanotimer.vo.PieceMark;
import com.cube.nanotimer.vo.SolveStep;
import com.cube.nanotimer.vo.SolveTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Assembles the step lists a solve is displayed through: the user's own steps from their tap times,
 * and the cube's own, completed by adding back what is deliberately not stored — the tail
 * of a solve the cube never saw finish. The steps run back to back from the start, so whatever the
 * solve lasted beyond their total is turning that reached no milestone — a botched PLL, a blind
 * attempt that came out wrong. Deriving it keeps the step table free of a row that is not a step.
 */
public final class SolveBreakdown {

  /** Name code of the tail, localized when displayed. */
  public static final String UNFINISHED_STEP = "unfinished";

  /**
   * Name code of the other tail: a solve that <em>did</em> finish, with time left over after it.
   * Only a blind solve has one — nothing stops its timer when the cube comes out solved, so what
   * follows is the blindfold coming off, and possibly a few more turns made before the solver knew
   * they were done.
   */
  public static final String GAP_STEP = "gap";

  private SolveBreakdown() {
  }

  /**
   * How long a stored solve was spent turning, which its recorded time is not: a +2 inflates it by a
   * penalty, and a DNF replaces it with a sentinel. A DNF falls back to its last move — a floor, since
   * nothing records the staring after it. What both the tail and the turn rate are measured against.
   */
  public static long solvingDurationMs(SolveTime solveTime) {
    if (!solveTime.isDNF()) {
      return solveTime.getTime() - (solveTime.isPlusTwo() ? SolveTime.PLUS_TWO_PENALTY_MS : 0);
    }
    return lastMoveOffsetMs(solveTime.getSmartcubeMoves());
  }

  /**
   * @param solveDurationMs what the solve spent turning, from {@link #solvingDurationMs} for a stored
   *     solve, or straight off the timer for the one just finished
   * @param stoppedStep the step the solve stopped in, null when it ran to the end
   * @param method what the solve was read as, which decides whether a finished solve can still have
   *     a tail: only a blind one is stopped by hand rather than by the cube, so only there does time
   *     survive the last milestone. Everywhere else a finished solve's steps account for all of it
   *     and the list is returned untouched.
   */
  public static List<SolveStep> withTail(List<SolveStep> steps, Integer stoppedStep,
      long solveDurationMs, String moves, CubeMethod method) {
    return withTail(steps, stoppedStep, null, solveDurationMs, moves, method);
  }

  /**
   * As above, with the code of the step the solve stopped in carried on the unfinished tail, for a
   * display that names the case the tail was spent on.
   */
  public static List<SolveStep> withTail(List<SolveStep> steps, Integer stoppedStep,
      String stoppedStepName, long solveDurationMs, String moves, CubeMethod method) {
    if (steps == null) {
      return null;
    }
    boolean finished = stoppedStep == null;
    if (steps.isEmpty() || (finished && method != CubeMethod.BLIND)) {
      return new ArrayList<SolveStep>(steps); // always a copy, so no caller can alias the input
    }
    long accountedMs = 0;
    int index = 0;
    for (SolveStep step : steps) {
      accountedMs += step.getTotalMs();
      index = step.getStepIndex() + 1;
    }
    long tailMs = solveDurationMs - accountedMs;
    if (tailMs <= 0) { // the timer stopped before the last milestone reached us: only clock skew
      return new ArrayList<SolveStep>(steps);
    }
    // A finished solve's tail is a blind one's stop: the cube is already solved and the time is the
    // blindfold coming off and the reach for the timer, which is doing rather than thinking.
    long recognitionMs = finished ? 0 : recognitionOf(moves, accountedMs, tailMs);
    List<SolveStep> result = new ArrayList<SolveStep>(steps);
    result.add(new SolveStep(index, finished ? GAP_STEP : UNFINISHED_STEP, recognitionMs,
        tailMs - recognitionMs, new ArrayList<SolveStep>(), true,
        Collections.<PieceMark>emptyList(), null, 0, finished ? null : stoppedStepName));
    return result;
  }

  /**
   * The same breakdown without either derived tail — for the timer screen, where the legend is a
   * share of the screen and neither segment is something the solver acts on. Both are still real,
   * and the detail sheet shows them; here they cost a cell to say the cube was put down, or that the
   * turning after the last milestone reached no other. A fourth cell also wraps the legend onto a
   * second line, which is how the tail came to be noticed at all.
   */
  public static List<SolveStep> withoutTail(List<SolveStep> steps) {
    List<SolveStep> result = new ArrayList<SolveStep>();
    for (SolveStep step : steps) {
      if (!GAP_STEP.equals(step.getName()) && !UNFINISHED_STEP.equals(step.getName())) {
        result.add(step);
      }
    }
    return result;
  }

  /**
   * The user's own steps as a breakdown, so the recorded moves can be split at the taps that ended
   * them. The taps are the only boundaries, which is what lets this work without knowing what a step
   * means — no name, and no thinking/turning split: a tap says when a step ended, nothing more.
   *
   * <p>Approximate by design, unlike the state-derived method split: a tap lands after the move it
   * follows, and it is timed on the phone's clock while the moves are timed on the cube's.
   */
  public static List<SolveStep> fromStepTimes(Long[] stepTimes) {
    List<SolveStep> steps = new ArrayList<SolveStep>();
    if (stepTimes == null) {
      return steps;
    }
    for (int i = 0; i < stepTimes.length; i++) {
      long durationMs = stepTimes[i] == null ? 0 : stepTimes[i];
      steps.add(new SolveStep(i, "", 0, durationMs, new ArrayList<SolveStep>()));
    }
    return steps;
  }

  /**
   * The breakdown of a solve still running: the steps already tapped, followed by an empty slot for
   * each one still to come. A slot is given what the steps before it averaged, so the bar is full
   * width from the first tap and grows into the solve's true shape rather than snapping to it at
   * the end; before any step is taken they are all the same width.
   *
   * @param totalSteps how many steps the solve type has, slots included
   */
  public static List<SolveStep> inProgress(Long[] stepTimes, int totalSteps) {
    List<SolveStep> steps = fromStepTimes(stepTimes);
    long taken = 0;
    for (SolveStep step : steps) {
      taken += step.getTotalMs();
    }
    long slotMs = steps.isEmpty() ? 1 : Math.max(1, taken / steps.size());
    for (int i = steps.size(); i < totalSteps; i++) {
      steps.add(new SolveStep(i, "", 0, slotMs, new ArrayList<SolveStep>()));
    }
    return steps;
  }

  private static long lastMoveOffsetMs(String moves) {
    List<Move> parsed = SolveMovesFormat.parse(moves);
    return parsed.isEmpty() ? 0 : parsed.get(parsed.size() - 1).getOffsetMs();
  }

  /** The wait before the tail's first move, so a long stare reads as thinking rather than turning. */
  private static long recognitionOf(String moves, long fromMs, long tailMs) {
    for (Move move : SolveMovesFormat.parse(moves)) {
      if (move.getOffsetMs() > fromMs) {
        return Math.max(0, Math.min(tailMs, move.getOffsetMs() - fromMs));
      }
    }
    return tailMs; // it turned nothing after the milestone: all of it was staring
  }
}
