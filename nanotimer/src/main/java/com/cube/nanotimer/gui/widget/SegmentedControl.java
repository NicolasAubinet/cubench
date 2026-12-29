package com.cube.nanotimer.gui.widget;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ReplacementSpan;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.cube.nanotimer.R;
import com.cube.nanotimer.util.helper.GUIUtils;
import com.cube.nanotimer.util.view.ViewSegments;

import java.util.ArrayList;
import java.util.List;

/**
 * A row of cells where exactly one is picked: the same control the cross solver's neutrality modes
 * are chosen with, made shared so a screen that needs three of them does not grow three copies.
 *
 * <p>The container is expected to carry {@code view_segment_group} as its background, which is the
 * trough the picked cell sits in.
 */
public class SegmentedControl {

  public interface Listener {
    void onSegmentPicked(int index);
  }

  private final Context context;
  private final Listener listener;
  private final List<TextView> cells = new ArrayList<TextView>();

  private int selection;
  private int accent;

  public SegmentedControl(Context context, LinearLayout container, String[] labels,
      Listener listener) {
    this.context = context;
    this.listener = listener;
    for (int i = 0; i < labels.length; i++) {
      final int index = i;
      TextView cell = GUIUtils.newTextView(context);
      cell.setText(labels[i]);
      cell.setTextSize(14);
      cell.setGravity(Gravity.CENTER);
      cell.setPadding(dp(8), dp(8), dp(8), dp(8));
      cell.setLayoutParams(
          new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
      cell.setClickable(true);
      cell.setOnClickListener(new View.OnClickListener() {
        @Override
        public void onClick(View v) {
          if (selection != index) {
            setSelection(index);
            listener.onSegmentPicked(index);
          }
        }
      });
      cells.add(cell);
      container.addView(cell);
    }
    refresh();
  }

  /**
   * Marks a cell as a paid one, with the same star the drawer puts on a paid row. The mark rides at
   * the cell's own edge rather than beside the label, so a marked segment is the same width as the
   * rest.
   */
  public void setSegmentMarked(int index, boolean marked) {
    cells.get(index).setCompoundDrawablesWithIntrinsicBounds(0, 0,
        marked ? R.drawable.premium_mark : 0, 0);
  }

  /** An inline pill that can wrap as a unit below the label at large font sizes. */
  public void setSegmentTag(int index, String label, String tag) {
    TextView cell = cells.get(index);
    if (tag == null) {
      cell.setText(label);
      return;
    }
    SpannableString marked = new SpannableString(label + " " + tag);
    TextView pill = new TextView(context, null, 0, R.style.CoachBetaTag);
    pill.setPadding(dp(5), dp(1), dp(5), dp(1));
    pill.setText(tag);
    pill.measure(0, 0);
    pill.layout(0, 0, pill.getMeasuredWidth(), pill.getMeasuredHeight());
    marked.setSpan(new ReplacementSpan() {
      @Override
      public int getSize(Paint paint, CharSequence text, int start, int end, Paint.FontMetricsInt fm) {
        return pill.getWidth();
      }

      @Override
      public void draw(Canvas canvas, CharSequence text, int start, int end, float x, int top,
          int y, int bottom, Paint paint) {
        canvas.save();
        canvas.translate(x, (top + bottom - pill.getHeight()) / 2f);
        pill.draw(canvas);
        canvas.restore();
      }
    }, label.length() + 1, marked.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    cell.setText(marked);
  }

  /** Takes a cell out of the row, for a choice that does not apply to what is being set up. */
  public void setSegmentVisible(int index, boolean visible) {
    cells.get(index).setVisibility(visible ? View.VISIBLE : View.GONE);
  }

  /** Fills the picked cell with this colour instead of the app's accent wash; 0 restores that. */
  public void setAccent(int colour) {
    accent = colour;
    refresh();
  }

  /** Smaller cells sized to their label, at least this wide, for a row ending a settings line. */
  public void setCompact(int minCellWidthDp) {
    for (TextView cell : cells) {
      cell.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT,
          LinearLayout.LayoutParams.WRAP_CONTENT));
      cell.setMinWidth(dp(minCellWidthDp));
      cell.setTextSize(13);
      cell.setPadding(dp(6), dp(6), dp(6), dp(6));
    }
  }

  /** Shows a pick without announcing it, for a caller restoring one. */
  public void setSelection(int index) {
    selection = index;
    refresh();
  }

  public int getSelection() {
    return selection;
  }

  private void refresh() {
    for (int i = 0; i < cells.size(); i++) {
      ViewSegments.style(cells.get(i), i == selection, accent);
    }
  }

  private int dp(int value) {
    return (int) (value * context.getResources().getDisplayMetrics().density);
  }
}
