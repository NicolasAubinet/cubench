package com.cube.nanotimer.gui.widget;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

import android.content.Context;
import android.content.res.Configuration;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import com.cube.nanotimer.R;
import com.cube.nanotimer.util.ScaleUtils;
import com.cube.nanotimer.util.view.ScrambleStatePreview;
import java.util.ArrayList;
import java.util.List;

/** Keeps the running cube attached across rotations. Only the rows around it change parents. */
public class DrillRunningLayout extends LinearLayout {
  private final List<View> rows = new ArrayList<>();
  private FrameLayout cube;
  private LayoutParams portraitCube;
  private int cubeIndex;
  private LinearLayout panel;
  private ScrollView scroll;
  private LinearLayout details;
  private View result;

  public DrillRunningLayout(Context context, AttributeSet attrs) {
    super(context, attrs);
  }

  @Override
  protected void onFinishInflate() {
    super.onFinishInflate();
    cube = findViewById(R.id.flFirstPairCube);
    if (cube != null) {
      cube.getLayoutParams().height =
          Math.round(ScrambleStatePreview.PICTURE_PX * ScaleUtils.getScale(getContext()));
    } else {
      cube = findViewById(R.id.drillCubePane);
    }
    portraitCube = (LayoutParams) cube.getLayoutParams();
    cubeIndex = indexOfChild(cube);
    result = findViewById(R.id.flDrillLastRepStage);
    for (int i = 0; i < getChildCount(); i++) {
      if (i != cubeIndex) {
        rows.add(getChildAt(i));
      }
    }
    arrange(getResources().getConfiguration());
  }

  @Override
  protected void onConfigurationChanged(Configuration config) {
    super.onConfigurationChanged(config);
    arrange(config);
  }

  private void arrange(Configuration config) {
    boolean landscape = config.orientation == Configuration.ORIENTATION_LANDSCAPE;
    if (landscape == (panel != null)) {
      return;
    }
    MaxHeightScrollView choices = findViewById(R.id.svDrillChoose);
    if (choices != null) {
      choices.setCapped(!landscape); // One scroll for the whole column in landscape.
      TextView time = findViewById(R.id.tvDrillLastRep);
      result.setVisibility(landscape && time.length() == 0 ? GONE : VISIBLE);
    }
    if (landscape) {
      showPanel();
    } else {
      restoreStack();
    }
  }

  private void showPanel() {
    setOrientation(HORIZONTAL);
    // Three sevenths leaves the pause dial its full width on a 568 dp phone.
    cube.setLayoutParams(new LayoutParams(0, MATCH_PARENT, 3));
    panel = new LinearLayout(getContext());
    panel.setOrientation(VERTICAL);
    LayoutParams params = new LayoutParams(0, MATCH_PARENT, 4);
    params.leftMargin = getPaddingLeft();
    addView(panel, params);

    scroll = new ScrollView(getContext());
    scroll.setFillViewport(true);
    scroll.setVerticalScrollBarEnabled(true);
    panel.addView(scroll, new LayoutParams(MATCH_PARENT, 0, 1));
    details = new LinearLayout(getContext());
    details.setOrientation(VERTICAL);
    details.setGravity(Gravity.CENTER_VERTICAL);
    scroll.addView(details, MATCH_PARENT, WRAP_CONTENT);
    for (View row : rows) {
      int id = row.getId();
      boolean action = id == R.id.llDrillButtons || id == R.id.llDrillChooseButtons
          || id == R.id.btFirstPairSkip;
      removeView(row);
      (action ? panel : details).addView(row);
    }
  }

  private void restoreStack() {
    removeView(panel);
    panel = details = null;
    scroll = null;
    setOrientation(VERTICAL);
    cube.setLayoutParams(portraitCube);
    for (int i = 0; i < rows.size(); i++) {
      View row = rows.get(i);
      ((ViewGroup) row.getParent()).removeView(row);
      addView(row, i < cubeIndex ? i : i + 1);
    }
  }

  /** Bring the new case or scramble back into view after the solver scrolled to the stats. */
  public void scrollToStart() {
    if (scroll != null) {
      scroll.scrollTo(0, 0);
    }
  }

  /** The pause draws the result over the cube, outside the scrolling column's clip. */
  public void setResultInDial(boolean inDial) {
    if (details == null || result == null || (result.getParent() == cube) == inDial) {
      return;
    }
    if (inDial) {
      details.removeView(result);
      cube.addView(result, new FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.CENTER));
    } else {
      cube.removeView(result);
      details.addView(result, rows.indexOf(result), new LayoutParams(MATCH_PARENT, WRAP_CONTENT));
    }
  }
}
