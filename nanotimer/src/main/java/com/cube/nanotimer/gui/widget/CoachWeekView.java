package com.cube.nanotimer.gui.widget;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.cube.nanotimer.R;
import com.cube.nanotimer.util.coach.DrillWeeks;

import java.time.format.TextStyle;
import java.util.Locale;
import java.util.StringJoiner;

/** One row when it fits. On narrow screens the markers and totals move below the title. */
public final class CoachWeekView extends ViewGroup {
  private final TextView title;
  private final TextView totals;
  private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final int active;
  private final int inactive;
  private final int pitch;
  private final int compactPitch;
  private int spacing;
  private final int gap;
  private boolean narrow;
  private DrillWeeks.Summary week;
  private int dotsLeft;
  private int dotsCenterY;
  private int totalsLeft;
  private int totalsTop;

  public CoachWeekView(Context context, AttributeSet attrs) {
    super(context, attrs);
    float density = getResources().getDisplayMetrics().density;
    pitch = Math.round(14 * density);
    compactPitch = Math.round(9 * density);
    gap = Math.round(6 * density);
    paint.setStrokeWidth(1.25f * density);
    active = ContextCompat.getColor(context, R.color.lightblue);
    inactive = ContextCompat.getColor(context, R.color.white_wash_50);
    title = label();
    title.setText(R.string.coach_week_drills);
    totals = label();
    setWillNotDraw(false);
  }

  private TextView label() {
    TextView label = new TextView(getContext());
    label.setTextSize(13);
    label.setTextColor(ContextCompat.getColor(getContext(), R.color.white));
    label.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    addView(label);
    return label;
  }

  void show(DrillWeeks.Summary week) {
    this.week = week;
    int days = week.getDays();
    Integer reps = week.getReps();
    totals.setText(reps == null ? null
        : getResources().getQuantityString(R.plurals.coach_week_reps, reps, reps));
    StringJoiner description = new StringJoiner(", ");
    description.add(title.getText());
    description.add(getResources().getQuantityString(R.plurals.coach_days, days, days));
    if (reps != null) {
      description.add(getResources().getQuantityString(R.plurals.drill_summary_reps, reps, reps));
    }
    for (int day = 0; day < 7; day++) {
      if (week.practiced(day)) {
        description.add(week.date(day).getDayOfWeek().getDisplayName(TextStyle.FULL, Locale.getDefault()));
      }
    }
    setContentDescription(description.toString());
    invalidate();
  }

  @Override
  protected void onMeasure(int widthSpec, int heightSpec) {
    int width = MeasureSpec.getSize(widthSpec);
    float density = getResources().getDisplayMetrics().density;
    boolean compact = width < 280 * density;
    if (compact != narrow) {
      narrow = compact;
      title.setTextSize(narrow ? 12 : 13);
      totals.setTextSize(narrow ? 12 : 13);
    }
    measureChildren(widthSpec, heightSpec);
    int titleWidth = title.getMeasuredWidth();
    int titleHeight = title.getMeasuredHeight();
    int totalsHeight = totals.getMeasuredHeight();
    totalsLeft = width - totals.getMeasuredWidth();
    int available = totalsLeft - titleWidth - 2 * (narrow ? Math.round(4 * density) : gap);
    spacing = pitch;
    if (available >= 7 * compactPitch) {
      spacing = Math.min(pitch, available / 7);
      totalsTop = 0;
      dotsLeft = (titleWidth + totalsLeft - 7 * spacing) / 2;
      dotsCenterY = titleHeight / 2;
    } else if (totalsLeft >= 7 * compactPitch + gap) {
      spacing = Math.min(pitch, (totalsLeft - gap) / 7);
      totalsTop = titleHeight + gap;
      dotsLeft = 0;
      dotsCenterY = totalsTop + totalsHeight / 2;
    } else {
      totalsTop = titleHeight + pitch + 2 * gap;
      totalsLeft = 0;
      dotsLeft = 0;
      dotsCenterY = titleHeight + gap + pitch / 2;
    }
    int height = Math.max(titleHeight, totalsTop + totalsHeight);
    setMeasuredDimension(width, resolveSize(height, heightSpec));
  }

  @Override
  protected void onLayout(boolean changed, int l, int t, int r, int b) {
    title.layout(0, 0, title.getMeasuredWidth(), title.getMeasuredHeight());
    totals.layout(totalsLeft, totalsTop, totalsLeft + totals.getMeasuredWidth(),
        totalsTop + totals.getMeasuredHeight());
  }

  @Override
  protected void onDraw(Canvas canvas) {
    if (week == null) {
      return;
    }
    for (int day = 0; day < 7; day++) {
      boolean filled = week.practiced(day);
      paint.setColor(filled ? active : inactive);
      paint.setStyle(filled ? Paint.Style.FILL : Paint.Style.STROKE);
      float radius = spacing * 0.31f - (filled ? 0 : paint.getStrokeWidth() / 2);
      canvas.drawCircle(dotsLeft + (day + 0.5f) * spacing, dotsCenterY, radius, paint);
    }
  }
}
