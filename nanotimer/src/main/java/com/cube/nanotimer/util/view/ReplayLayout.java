package com.cube.nanotimer.util.view;

import android.content.Context;
import android.content.res.Configuration;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import com.cube.nanotimer.R;

/** Reflows the open replay on rotation without replacing the WebView or restarting playback. */
public class ReplayLayout extends ViewGroup {
  private View header;
  private View stage;
  private View strip;
  private View panel;
  private LinearLayout controls;
  private View clock;
  private View speeds;
  private boolean sideBySide;

  public ReplayLayout(Context context, AttributeSet attrs) {
    super(context, attrs);
  }

  @Override
  protected void onFinishInflate() {
    super.onFinishInflate();
    header = findViewById(R.id.replayHeader);
    stage = findViewById(R.id.replayStage);
    strip = findViewById(R.id.replayStrip);
    panel = findViewById(R.id.replayPanel);
    controls = findViewById(R.id.replayControls);
    clock = findViewById(R.id.replayClock);
    speeds = findViewById(R.id.replaySpeeds);
  }

  @Override
  protected void onMeasure(int widthSpec, int heightSpec) {
    int width = MeasureSpec.getSize(widthSpec);
    int content = width - getPaddingLeft() - getPaddingRight();
    int padding = getPaddingTop() + getPaddingBottom();
    int available = MeasureSpec.getSize(heightSpec) - padding;
    int preferred = dp(new CubeDialogSize(getResources().getConfiguration()).replayHeightDp());
    sideBySide = controls.getVisibility() == VISIBLE
        && getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;

    clock.measure(0, 0);
    speeds.measure(0, 0);
    int rowWidth = clock.getMeasuredWidth() + dp(8) + speeds.getMeasuredWidth();
    int gap = dp(10);
    int stageWidth = content;
    int panelWidth = content;
    if (sideBySide) {
      // Allow the speeds to wrap before the cube shrinks below a third of the dialog.
      int reserve = Math.min(content * 2 / 3, Math.max(dp(280), rowWidth));
      stageWidth = Math.min(preferred, content - reserve - gap);
      panelWidth = content - stageWidth - gap;
    }
    controls.setOrientation(rowWidth > panelWidth ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
    header.measure(exact(panelWidth), 0);
    panel.measure(exact(panelWidth), 0);
    int fixed = header.getMeasuredHeight() + panel.getMeasuredHeight();
    if (strip.getVisibility() == VISIBLE) {
      int space = available - fixed - gap - (sideBySide ? 0 : preferred / 2 + gap);
      strip.measure(exact(panelWidth - gap), MeasureSpec.makeMeasureSpec(Math.max(0, space),
          MeasureSpec.AT_MOST));
      fixed += strip.getMeasuredHeight() + gap;
    }
    int height = sideBySide ? Math.max(fixed, preferred) : fixed + gap + preferred;
    height = resolveSize(height + padding, heightSpec);
    int stageHeight = height - padding - (sideBySide ? 0 : fixed + gap);
    stage.measure(exact(stageWidth), exact(Math.max(0, stageHeight)));
    setMeasuredDimension(width, height);
  }

  @Override
  protected void onLayout(boolean changed, int l, int t, int r, int b) {
    int x = getPaddingLeft();
    int y = getPaddingTop();
    int right = getWidth() - getPaddingRight();
    int bottom = getHeight() - getPaddingBottom();
    int panelLeft = right - panel.getMeasuredWidth();
    int gap = dp(10);
    int stageTop = sideBySide ? y : y + header.getMeasuredHeight() + gap;
    stage.layout(x, stageTop, x + stage.getMeasuredWidth(), stageTop + stage.getMeasuredHeight());
    int stripHeight = strip.getVisibility() == VISIBLE ? strip.getMeasuredHeight() + gap : 0;
    if (sideBySide) {
      int extra = bottom - y - header.getMeasuredHeight() - panel.getMeasuredHeight() - stripHeight;
      y += extra / 3;
      bottom -= extra / 3;
    }
    header.layout(panelLeft, y, right, y + header.getMeasuredHeight());
    int panelTop = bottom - panel.getMeasuredHeight();
    panel.layout(panelLeft, panelTop, right, bottom);
    if (stripHeight > 0) {
      int left = panelLeft + gap / 2;
      strip.layout(left, panelTop - strip.getMeasuredHeight(), left + strip.getMeasuredWidth(), panelTop);
    }
  }

  private int dp(int value) {
    return Math.round(value * getResources().getDisplayMetrics().density);
  }

  private static int exact(int size) {
    return MeasureSpec.makeMeasureSpec(size, MeasureSpec.EXACTLY);
  }
}
