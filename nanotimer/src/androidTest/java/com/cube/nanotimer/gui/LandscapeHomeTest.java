package com.cube.nanotimer.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.res.Configuration;
import android.view.ContextThemeWrapper;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ScrollView;

import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.runner.AndroidJUnit4;

import com.cube.nanotimer.R;

import java.util.concurrent.FutureTask;

import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class LandscapeHomeTest {
  @Test
  public void fullCardFitsAboveStartAtEachLandscapeSize() throws Exception {
    FutureTask<Void> task = new FutureTask<>(() -> {
      for (int height : new int[] {320, 350, 360, 390, 420, 600, 800}) {
        checkLayout(height, height - 54, 1f, true);
      }
      // The OnePlus 8T reports its usable landscape height with the status bar already excluded.
      checkLayout(326, 326, 0.9f, true);
      checkLayout(326, 326, 0.9f, false);
    }, null);
    InstrumentationRegistry.getInstrumentation().runOnMainSync(task);
    task.get();
  }

  private void checkLayout(int height, int usableHeight, float fontScale, boolean showSteps) {
    Context app = InstrumentationRegistry.getInstrumentation().getTargetContext();
    Configuration config = new Configuration();
    config.orientation = Configuration.ORIENTATION_LANDSCAPE;
    config.screenHeightDp = height;
    config.screenWidthDp = height * 16 / 9;
    config.smallestScreenWidthDp = height;
    config.fontScale = fontScale;
    Context context = new ContextThemeWrapper(app.createConfigurationContext(config), R.style.NanoTimerTheme);
    float density = context.getResources().getDisplayMetrics().density;
    View home = LayoutInflater.from(context).inflate(R.layout.mainscreen_screen, null);
    home.findViewById(R.id.stepBarBlock).setVisibility(showSteps ? View.VISIBLE : View.GONE);
    int widthPx = Math.round(config.screenWidthDp * density);
    int heightPx = Math.round(usableHeight * density);
    home.measure(View.MeasureSpec.makeMeasureSpec(widthPx, View.MeasureSpec.EXACTLY),
        View.MeasureSpec.makeMeasureSpec(heightPx, View.MeasureSpec.EXACTLY));
    home.layout(0, 0, widthPx, heightPx);

    View card = home.findViewById(R.id.heroCard);
    ScrollView scroll = (ScrollView) card.getParent();
    View start = home.findViewById(R.id.buStart);
    String size = height + "dp";
    assertTrue(size + ": card overflow " + (card.getBottom() - scroll.getHeight()),
        card.getBottom() <= scroll.getHeight());
    int graphHeight = home.findViewById(R.id.sparkline).getHeight();
    if (height < 600) {
      assertEquals(size, scroll.getHeight(), card.getBottom());
      assertTrue(size, graphHeight >= context.getResources().getDimensionPixelSize(R.dimen.home_land_graph_height));
    } else {
      assertEquals(size, Math.round(120 * density), graphHeight);
    }
    assertTrue(size, start.getHeight() >= Math.round(48 * density));
    assertEquals(size, ((View) start.getParent()).getHeight() - start.getBottom(),
        context.getResources().getDimensionPixelSize(R.dimen.home_land_gap));
  }
}
