package com.cube.nanotimer.gui.widget;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.res.Configuration;
import android.view.ContextThemeWrapper;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.TextView;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.runner.AndroidJUnit4;
import com.cube.nanotimer.R;
import java.util.Locale;
import java.util.concurrent.FutureTask;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class CoachWeekLayoutTest {
  @Test
  public void fitsNarrowAnalysisScreenAndRespectsLargeText() throws Exception {
    FutureTask<Void> task = new FutureTask<>(() -> {
      for (String language : new String[] {"en", "fr", "es", "pt"}) {
        check(language, 1f);
        check(language, 1.6f);
      }
    }, null);
    InstrumentationRegistry.getInstrumentation().runOnMainSync(task);
    task.get();
  }

  private void check(String language, float scale) {
    Context app = InstrumentationRegistry.getInstrumentation().getTargetContext();
    Configuration config = new Configuration(app.getResources().getConfiguration());
    config.setLocale(Locale.forLanguageTag(language));
    config.fontScale = scale;
    Context context = new ContextThemeWrapper(app.createConfigurationContext(config), R.style.NanoTimerTheme);
    View screen = LayoutInflater.from(context).inflate(R.layout.analysis_screen, null);
    CoachWeekView row = screen.findViewById(R.id.vCoachWeek);
    for (View view = row; view != screen; view = (View) view.getParent()) {
      view.setVisibility(View.VISIBLE);
    }
    TextView title = (TextView) row.getChildAt(0);
    TextView reps = (TextView) row.getChildAt(1);
    reps.setText(context.getResources().getQuantityString(R.plurals.coach_week_reps, 1234, 1234));
    float density = context.getResources().getDisplayMetrics().density;
    for (int dp : new int[] {320, 360, 320}) {
      int width = Math.round(dp * density);
      screen.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
          View.MeasureSpec.makeMeasureSpec(width * 2, View.MeasureSpec.EXACTLY));
      screen.layout(0, 0, width, width * 2);
      assertEquals(language, 1, title.getLineCount());
      assertEquals(language, 1, reps.getLineCount());
      assertTrue(language, reps.getBottom() <= row.getHeight());
      if (scale == 1f) {
        assertEquals(language, 0, reps.getTop());
        assertTrue(language, reps.getLeft() - title.getRight() >= 60 * density);
      } else {
        assertTrue(language, reps.getTop() >= title.getBottom());
      }
    }
  }
}
