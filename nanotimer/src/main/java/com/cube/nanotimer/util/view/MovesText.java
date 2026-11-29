package com.cube.nanotimer.util.view;

import android.text.SpannableStringBuilder;
import android.text.Spanned;
import com.cube.nanotimer.cube.SolveMovesFormat;
import com.cube.nanotimer.cube.SolveSolution;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

/**
 * A reconstruction's moves as text, the way the breakdown writes them: each run of whole-cube
 * rotations as one grip mark ({@link GripSpan}), and the moves that undid each other struck
 * through ({@link CancelledMoveSpan}). A pair is struck only where the text holds both halves of
 * it, so what is crossed out always reads as one run; see {@link SolveSolution#cancelledIn}.
 *
 * <p>Besides the text it keeps where each unit sits, a unit being one move or one grip mark, and
 * how many of the tokens are done once that unit is: what a display that follows the moves along
 * ({@link ScrambleFollowAnimator}) addresses them by.
 */
public final class MovesText {

  private final SpannableStringBuilder text;
  private final List<int[]> units;
  private final List<Integer> tokensThrough;

  private MovesText(SpannableStringBuilder text, List<int[]> units, List<Integer> tokensThrough) {
    this.text = text;
    this.units = units;
    this.tokensThrough = tokensThrough;
  }

  /**
   * @param groups the moves, one list per part, written apart by {@link SolveSolution#GROUP_SEPARATOR}
   * @param gripColor the grip marks' text colour
   * @param struckColor the struck moves' colour
   */
  public static MovesText of(List<List<SolveSolution.Token>> groups, int gripColor,
      int struckColor, float density) {
    SpannableStringBuilder text = new SpannableStringBuilder();
    List<int[]> units = new ArrayList<int[]>();
    List<Integer> through = new ArrayList<Integer>();
    Set<SolveSolution.Token> cancelled = SolveSolution.cancelledIn(groups);
    int seen = 0;
    for (List<SolveSolution.Token> group : groups) {
      if (group.isEmpty()) { // a part built with no move of its own would show as a stray separator
        continue;
      }
      if (text.length() > 0) {
        text.append(SolveSolution.GROUP_SEPARATOR);
      }
      int grip = -1; // where the run of rotations being gathered starts, or -1 outside one
      for (int i = 0; i < group.size(); i++, seen++) {
        SolveSolution.Token token = group.get(i);
        boolean struck = cancelled.contains(token);
        if (!struck && SolveMovesFormat.isRotation(token.getNotation())) {
          if (grip >= 0) {
            text.append(' '); // one mark: the line must not break inside it
          } else {
            if (i > 0) {
              text.append(' ');
            }
            grip = text.length();
          }
          text.append(token.getNotation());
          continue;
        }
        closeGrip(text, grip, gripColor, density, units, through, seen);
        grip = -1;
        if (i > 0) {
          text.append(' ');
        }
        int start = text.length();
        text.append(token.getNotation());
        if (struck) {
          text.setSpan(new CancelledMoveSpan(struckColor), start, text.length(),
              Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        units.add(new int[] {start, text.length()});
        through.add(seen + 1);
      }
      closeGrip(text, grip, gripColor, density, units, through, seen);
    }
    return new MovesText(text, units, through);
  }

  private static void closeGrip(SpannableStringBuilder text, int start, int color, float density,
      List<int[]> units, List<Integer> through, int seen) {
    if (start >= 0) {
      text.setSpan(new GripSpan(color, density), start, text.length(),
          Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
      units.add(new int[] {start, text.length()});
      through.add(seen);
    }
  }

  public SpannableStringBuilder getText() {
    return text;
  }

  /** Each unit's {@code [start, end)} in the text, in order. */
  public List<int[]> getUnits() {
    return Collections.unmodifiableList(units);
  }

  /** How many units are done once {@code doneTokens} of the tokens are: a grip mark with its last. */
  public int unitsDone(int doneTokens) {
    int done = 0;
    while (done < tokensThrough.size() && tokensThrough.get(done) <= doneTokens) {
      done++;
    }
    return done;
  }
}
