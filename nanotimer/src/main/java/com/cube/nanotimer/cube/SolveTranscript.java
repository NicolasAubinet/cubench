package com.cube.nanotimer.cube;

import com.cube.nanotimer.vo.SolveStep;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * A reconstruction as the lines a replay follows it by: one per part of a step that has parts, one
 * per step otherwise, each holding the moves its breakdown row shows.
 *
 * <p>A line takes over where its step or part window starts, which is right after the last move of
 * the line before: the pause spent recognising a case is spent on that case's line, its first move
 * waiting. A group no move landed in has no line.
 *
 * <p>A rotation is done with the turn before it, as on the timer's scramble follow, and one leading
 * a line is done from the start: stamped with the turn after it, it would hold the highlight through
 * the regrip and that turn would never light up.
 */
public final class SolveTranscript {

  private SolveTranscript() {
  }

  /** One row of moves, and where in the solve it was turned. */
  public static final class Line {

    private final int stepIndex;
    private final int partIndex;
    private final long startMs;
    private final List<SolveSolution.Token> tokens;
    private final long[] doneMs;

    Line(int stepIndex, int partIndex, long startMs, List<SolveSolution.Token> tokens) {
      this.stepIndex = stepIndex;
      this.partIndex = partIndex;
      this.startMs = startMs;
      this.tokens = Collections.unmodifiableList(tokens);
      doneMs = new long[tokens.size()];
      long previous = Long.MIN_VALUE;
      for (int i = 0; i < doneMs.length; i++) {
        SolveSolution.Token token = tokens.get(i);
        // Never earlier than the token before, so a respelled or joined turn cannot stall the count.
        previous = SolveMovesFormat.isRotation(token.getNotation()) ? previous
            : Math.max(previous, token.getAtMs());
        doneMs[i] = previous;
      }
    }

    public int getStepIndex() {
      return stepIndex;
    }

    /** The part it is the moves of, or -1 for a whole step or the moves trailing its parts. */
    public int getPartIndex() {
      return partIndex;
    }

    public long getStartMs() {
      return startMs;
    }

    public List<SolveSolution.Token> getTokens() {
      return tokens;
    }

    /** How many of its moves are done at {@code ms}: the run of them whose turn has ended. */
    public int doneAt(long ms) {
      int done = 0;
      while (done < doneMs.length && doneMs[done] <= ms) {
        done++;
      }
      return done;
    }
  }

  /**
   * @param steps the steps the breakdown shows, tails included: their windows are the lines'
   * @param usual each last layer case's usual spelling, as {@link SolveSolution#asShownGroups}
   */
  public static List<Line> of(SolveSolution solution, List<SolveStep> steps,
      Map<String, String> usual) {
    List<Line> lines = new ArrayList<Line>();
    long stepStartMs = 0;
    for (int i = 0; i < steps.size() && i < solution.getSteps().size(); i++) {
      SolveStep step = steps.get(i);
      List<List<SolveSolution.Token>> groups =
          SolveSolution.asShownGroups(step, solution.getSteps().get(i).getGroups(), usual);
      List<SolveStep> parts = step.getSubSteps();
      long startMs = stepStartMs;
      for (int k = 0; k < groups.size(); k++) {
        boolean part = k < parts.size();
        if (!groups.get(k).isEmpty()) {
          lines.add(new Line(i, part ? k : -1, startMs, groups.get(k)));
        }
        if (part) {
          startMs += parts.get(k).getTotalMs();
        }
      }
      stepStartMs += step.getTotalMs();
    }
    return lines;
  }

  /** The line being turned at {@code ms}: the last one started by then, the first before any has. */
  public static int lineAt(List<Line> lines, long ms) {
    int at = 0;
    for (int i = 0; i < lines.size() && lines.get(i).getStartMs() <= ms; i++) {
      at = i;
    }
    return at;
  }
}
