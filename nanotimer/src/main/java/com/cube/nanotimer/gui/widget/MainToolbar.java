package com.cube.nanotimer.gui.widget;

import android.content.Context;
import android.util.AttributeSet;
import android.view.MenuItem;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.widget.Toolbar;

import com.cube.nanotimer.R;
import com.cube.nanotimer.util.view.OutlineTextView;

/** Reserve the connected layout even while disconnected, so the Cubench icon stays put. */
public class MainToolbar extends Toolbar {
  private MenuItem appIcon;
  private LinearLayout mark;
  private int markWidth;
  private int reserved;
  private boolean coaching;

  public MainToolbar(Context context, AttributeSet attrs) {
    super(context, attrs);
  }

  @Override
  protected void onFinishInflate() {
    super.onFinishInflate();
    mark = findViewById(R.id.mainWordmark);
    mark.measure(MeasureSpec.UNSPECIFIED, MeasureSpec.UNSPECIFIED);
    markWidth = mark.getMeasuredWidth();
  }

  public void fitAppIcon(MenuItem icon, boolean coaching, View chip) {
    this.appIcon = icon;
    this.coaching = coaching;
    OutlineTextView battery = chip.findViewById(R.id.tvSmartCubeChipBattery);
    int image = chip.findViewById(R.id.imgSmartCubeChip).getLayoutParams().width;
    int chipWidth = chip.getPaddingLeft() + chip.getPaddingRight()
        + Math.max(image, battery.widthFor("100%"));
    chip.setMinimumWidth(chipWidth);
    // Navigation inset, Drills and the optional Coach action.
    reserved = chipWidth + dp(72 + 48 + (coaching ? 48 : 0));
    requestLayout();
  }

  private int dp(int value) {
    return Math.round(value * getResources().getDisplayMetrics().density);
  }

  @Override
  protected void onMeasure(int widthSpec, int heightSpec) {
    if (appIcon != null) {
      int available = MeasureSpec.getSize(widthSpec) - getPaddingLeft() - getPaddingRight();
      int room = available - reserved;
      boolean show = !coaching || room >= markWidth + dp(56 + 12);
      if (appIcon.isVisible() != show) {
        appIcon.setVisible(show);
      }
      // On very small screens with large battery text, keep both lines of the logo intact.
      int space = room - (show ? dp(56) : 0) - dp(6);
      float scale = Math.min(1f, Math.max(0, space) / (float) markWidth);
      for (int i = 0; i < mark.getChildCount(); i++) {
        TextView line = (TextView) mark.getChildAt(i);
        if (line.getTextScaleX() != scale) {
          line.setTextScaleX(scale);
        }
      }
    }
    super.onMeasure(widthSpec, heightSpec);
  }
}
