package com.cube.nanotimer.util.view;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.text.Layout;
import android.text.TextPaint;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.core.content.ContextCompat;
import com.cube.nanotimer.R;
import com.cube.nanotimer.cube.SolveSolution;
import com.cube.nanotimer.cube.SolveTranscript;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A replay's reconstruction, with the current move lit as on the timer and surrounding lines
 * dimmed. As a line is finished the strip slides up one, and a line too long for the width keeps
 * its current move in sight by scrolling along.
 *
 * <p>Driven entirely by {@link #setPosition}, a moment of the solve, so playing, pausing and seeking
 * are all the same call.
 */
public class ReplayMovesStrip extends ViewGroup {

  private static final int LINE_SP = 28;
  private static final int NAME_SP = 13;
  private static final int NAME_MIN_DP = 48;
  private static final int NAME_MAX_DP = 120;
  private static final float NEXT_ALPHA = 0.42f;
  private static final long SLIDE_MS = 280;
  // Where the current move is held once a line has to scroll: a third of the way in.
  private static final float FOLLOW_AT = 0.3f;

  private final LinearLayout column;
  private final List<Row> rows = new ArrayList<Row>();
  private final int lineHeight;
  private final float density;
  private final int pendingColor;
  private final int markColor;
  private List<SolveTranscript.Line> lines = Collections.emptyList();
  private int current = -1;
  private int shownDone = -1;

  private static final class Row {
    View root;
    TextView moves;
    HorizontalScrollView scroller;
    ScrambleFollowAnimator animator;
    List<List<SolveSolution.Token>> groups;
    MovesText counted; // what the done count is read off; the shown text is built afresh
  }

  public ReplayMovesStrip(Context context) {
    this(context, null);
  }

  public ReplayMovesStrip(Context context, AttributeSet attrs) {
    super(context, attrs);
    density = getResources().getDisplayMetrics().density;
    // In sp like the text it holds, so a larger font setting never clips it.
    lineHeight = Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, LINE_SP,
        getResources().getDisplayMetrics()));
    pendingColor = ContextCompat.getColor(context, R.color.white);
    markColor = ContextCompat.getColor(context, R.color.secondary_text);
    column = new LinearLayout(context);
    column.setOrientation(LinearLayout.VERTICAL);
    addView(column);
  }

  /**
   * @param labels each line's name, as the breakdown writes it
   * @param dotColors each line's step colour
   */
  public void setLines(List<SolveTranscript.Line> lines, List<CharSequence> labels,
      int[] dotColors) {
    this.lines = lines;
    rows.clear();
    column.removeAllViews();
    int nameWidth = nameWidth(labels);
    for (int i = 0; i < lines.size(); i++) {
      Row row = row(labels.get(i), dotColors[i], nameWidth);
      row.groups = Collections.singletonList(lines.get(i).getTokens());
      row.counted = text(row);
      row.moves.setText(text(row).getText());
      row.root.setAlpha(0f);
      rows.add(row);
      column.addView(row.root, new LinearLayout.LayoutParams(
          LinearLayout.LayoutParams.MATCH_PARENT, lineHeight));
    }
    current = -1;
    shownDone = -1;
  }

  /** Shows the moves as they stood at {@code ms}, a moment of the solve. */
  public void setPosition(long ms) {
    if (rows.isEmpty()) {
      return;
    }
    int at = SolveTranscript.lineAt(lines, ms);
    if (at != current) {
      moveTo(at, current >= 0);
    }
    Row row = rows.get(at);
    int done = row.counted.unitsDone(lines.get(at).doneAt(ms));
    if (done == shownDone) {
      return;
    }
    shownDone = done;
    MovesText text = text(row);
    row.animator.show(text.getText(), text.getUnits(), done);
    follow(row, text, done);
  }

  private void moveTo(int at, boolean animate) {
    if (current >= 0) {
      Row left = rows.get(current);
      left.animator.reset();
      left.moves.setText(text(left).getText()); // read again from the top if it comes back
      left.scroller.scrollTo(0, 0);
    }
    current = at;
    shownDone = -1;
    rows.get(at).animator.reset();
    for (int i = 0; i < rows.size(); i++) {
      float alpha = i == at ? 1f : NEXT_ALPHA;
      View root = rows.get(i).root;
      if (animate) {
        root.animate().alpha(alpha).setDuration(SLIDE_MS).start();
      } else {
        root.setAlpha(alpha);
      }
    }
    float y = columnOffset();
    if (animate) {
      column.animate().translationY(y).setDuration(SLIDE_MS).start();
    } else {
      column.setTranslationY(y);
    }
  }

  /** Keeps the current move in sight on a line wider than the strip. */
  private void follow(final Row row, final MovesText text, final int done) {
    row.scroller.post(new Runnable() {
      @Override
      public void run() {
        if (current < 0 || current >= rows.size() || rows.get(current) != row || done != shownDone) {
          return; // the line moved on before this ran
        }
        Layout layout = row.moves.getLayout();
        List<int[]> units = text.getUnits();
        if (layout == null || units.isEmpty()) {
          return;
        }
        int unit = Math.min(done, units.size() - 1);
        float x = layout.getPrimaryHorizontal(units.get(unit)[0]);
        row.scroller.smoothScrollTo(Math.max(0, Math.round(x - row.scroller.getWidth() * FOLLOW_AT)), 0);
      }
    });
  }

  /** Built anew each time: the animator colours the spans it is handed in place. */
  private MovesText text(Row row) {
    return MovesText.of(row.groups, markColor, markColor, density);
  }

  /** One width for every name, the widest's within bounds, so the moves all start in one column. */
  private int nameWidth(List<CharSequence> labels) {
    TextPaint paint = new TextPaint();
    paint.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, NAME_SP,
        getResources().getDisplayMetrics()));
    float widest = 0;
    for (CharSequence label : labels) {
      widest = Math.max(widest, Layout.getDesiredWidth(label, paint));
    }
    return Math.max(Math.round(NAME_MIN_DP * density),
        Math.min(Math.round(NAME_MAX_DP * density), (int) Math.ceil(widest)));
  }

  private Row row(CharSequence label, int dotColor, int nameWidth) {
    Context context = getContext();
    Row row = new Row();
    LinearLayout line = new LinearLayout(context);
    line.setGravity(Gravity.CENTER_VERTICAL);

    View dot = new View(context);
    GradientDrawable circle = new GradientDrawable();
    circle.setShape(GradientDrawable.OVAL);
    circle.setColor(dotColor);
    dot.setBackground(circle);
    int size = Math.round(8 * density);
    LinearLayout.LayoutParams dotParams = new LinearLayout.LayoutParams(size, size);
    dotParams.rightMargin = Math.round(6 * density);
    line.addView(dot, dotParams);

    TextView name = new TextView(context);
    name.setText(label);
    name.setTextSize(TypedValue.COMPLEX_UNIT_SP, NAME_SP);
    name.setTextColor(markColor);
    name.setSingleLine(true);
    name.setEllipsize(TextUtils.TruncateAt.END);
    LinearLayout.LayoutParams nameParams = new LinearLayout.LayoutParams(
        nameWidth, LinearLayout.LayoutParams.WRAP_CONTENT);
    nameParams.rightMargin = Math.round(8 * density);
    line.addView(name, nameParams);

    row.scroller = new HorizontalScrollView(context);
    row.scroller.setHorizontalScrollBarEnabled(false);
    row.scroller.setHorizontalFadingEdgeEnabled(true);
    row.scroller.setFadingEdgeLength(Math.round(20 * density));
    row.scroller.setOnTouchListener((v, event) -> true); // it follows the replay, not the finger
    row.moves = new TextView(context);
    row.moves.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
    row.moves.setTextColor(pendingColor);
    row.moves.setMaxLines(1);
    row.scroller.addView(row.moves, new HorizontalScrollView.LayoutParams(
        LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER_VERTICAL));
    line.addView(row.scroller, new LinearLayout.LayoutParams(0,
        LinearLayout.LayoutParams.WRAP_CONTENT, 1));
    row.animator = new ScrambleFollowAnimator(row.moves);
    row.root = line;
    return row;
  }

  @Override
  protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
    int width = MeasureSpec.getSize(widthMeasureSpec);
    int limit = new CubeDialogSize(getResources().getConfiguration()).moveLines();
    int wanted = Math.min(limit, rows.size()) * lineHeight;
    int count = Math.max(1, resolveSize(wanted, heightMeasureSpec) / lineHeight);
    setMeasuredDimension(width, count * lineHeight);
    column.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
        MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
  }

  private int columnOffset() {
    int lastStart = Math.max(0, rows.size() - getHeight() / lineHeight);
    return -Math.min(current, lastStart) * lineHeight;
  }

  @Override
  protected void onSizeChanged(int w, int h, int oldw, int oldh) {
    super.onSizeChanged(w, h, oldw, oldh);
    if (h != oldh && current >= 0) {
      column.animate().cancel();
      column.setTranslationY(columnOffset());
    }
    if (w != oldw && current >= 0) {
      // A paused replay gets no new position update to recenter the move after rotation.
      Row row = rows.get(current);
      follow(row, row.counted, shownDone);
    }
  }

  @Override
  protected void onLayout(boolean changed, int l, int t, int r, int b) {
    column.layout(0, 0, column.getMeasuredWidth(), column.getMeasuredHeight());
  }
}
