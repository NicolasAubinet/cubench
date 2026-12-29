package com.cube.nanotimer.gui.widget;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Rect;
import android.view.ContextThemeWrapper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.WebView;
import android.widget.ScrollView;
import android.widget.TextView;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.runner.AndroidJUnit4;
import com.cube.nanotimer.R;
import java.util.concurrent.FutureTask;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class DrillRunningLayoutTest {
  @Test
  public void caseAndAlgorithmChoice() throws Exception {
    check(R.layout.drill_screen);
  }

  @Test
  public void firstPair() throws Exception {
    check(R.layout.firstpair_drill_screen);
  }

  private void check(int layout) throws Exception {
    FutureTask<Void> task = new FutureTask<>(() -> {
      exercise(layout, 1f);
      exercise(layout, 2f);
    }, null);
    InstrumentationRegistry.getInstrumentation().runOnMainSync(task);
    task.get();
  }

  private void exercise(int layout, float fontScale) {
    Context app = InstrumentationRegistry.getInstrumentation().getTargetContext();
    Configuration config = new Configuration(app.getResources().getConfiguration());
    config.fontScale = fontScale;
    Context context = new ContextThemeWrapper(app.createConfigurationContext(config), R.style.NanoTimerTheme);
    View screen = LayoutInflater.from(context).inflate(layout, null);
    DrillRunningLayout root = screen.findViewById(R.id.drillRunning);
    WebView web = root.findViewById(R.id.wvDrillCube);
    View cube = root.findViewById(web == null ? R.id.flFirstPairCube : R.id.drillCubePane);
    View skip = root.findViewById(web == null ? R.id.btFirstPairSkip : R.id.btDrillSkip);
    skip.setVisibility(View.VISIBLE);
    View card = root.findViewById(R.id.llDrillCard);
    try {
      rotate(root, false);
      int portraitHeight = cube.getHeight();
      rotate(root, true);
      assertTrue(cube.getWidth() > 0 && cube.getHeight() >= root.getHeight() * 0.8);
      visible(root, skip);
      ScrollView scroll = (ScrollView) card.getParent().getParent();
      // At large fonts the card can be taller than the viewport. Both ends must be reachable.
      scroll.scrollTo(0, card.getTop());
      visible(scroll, card.findViewById(R.id.tvDrillProgress));
      scroll.scrollTo(0, scroll.getChildAt(0).getHeight());
      visible(scroll, card.findViewById(R.id.tvDrillLiveMean));
      root.scrollToStart();
      assertEquals(0, scroll.getScrollY());
      rotate(root, false);
      assertSame(root, card.getParent());
      assertEquals(portraitHeight, cube.getHeight());
      if (web != null) {
        ((TextView) root.findViewById(R.id.tvDrillLastRep)).setText("1.23");
        rotate(root, true);
        root.setResultInDial(true);
        assertSame(cube, root.findViewById(R.id.flDrillLastRepStage).getParent());
        root.setResultInDial(false);
        card.setVisibility(View.GONE);
        root.findViewById(R.id.llDrillButtons).setVisibility(View.GONE);
        root.findViewById(R.id.llDrillChooseButtons).setVisibility(View.VISIBLE);
        root.findViewById(R.id.svDrillChoose).setVisibility(View.VISIBLE);
        root.findViewById(R.id.llDrillChoose).setMinimumHeight(root.getHeight() * 2);
        rotate(root, true);
        visible(root, root.findViewById(R.id.btDrillUseThis));
        assertTrue(((ScrollView) card.getParent().getParent()).canScrollVertically(1));
        assertSame(web, root.findViewById(R.id.wvDrillCube));
      }
    } finally {
      if (web != null) {
        ((ViewGroup) web.getParent()).removeView(web);
        web.destroy();
      }
    }
  }

  private void rotate(View root, boolean landscape) {
    Configuration config = new Configuration(root.getResources().getConfiguration());
    config.orientation = landscape ? Configuration.ORIENTATION_LANDSCAPE : Configuration.ORIENTATION_PORTRAIT;
    root.dispatchConfigurationChanged(config);
    float dp = root.getResources().getDisplayMetrics().density;
    int w = Math.round((landscape ? 534 : 320) * dp);
    int h = Math.round((landscape ? 220 : 560) * dp);
    root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
        View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
    root.layout(0, 0, w, h);
  }

  private void visible(ViewGroup root, View child) {
    Rect bounds = new Rect();
    child.getDrawingRect(bounds);
    root.offsetDescendantRectToMyCoords(child, bounds);
    Rect viewport = new Rect();
    root.getDrawingRect(viewport);
    assertTrue(bounds + " in " + viewport, !bounds.isEmpty() && viewport.contains(bounds));
  }
}
