package com.cube.nanotimer.util.view;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.res.Configuration;
import android.view.ContextThemeWrapper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.WebView;
import android.widget.TextView;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.runner.AndroidJUnit4;
import com.cube.nanotimer.R;
import com.cube.nanotimer.cube.SolveSolution;
import com.cube.nanotimer.cube.SolveTranscript;
import com.cube.nanotimer.vo.SolveStep;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.FutureTask;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class ReplayLayoutTest {
  @Test
  public void shortLandscape() throws Exception {
    checkLayout(534, 272, 1f);
    checkLayout(404, 272, 1.6f);
  }

  @Test
  public void smallPortrait() throws Exception {
    checkLayout(294, 400, 1.6f);
  }

  @Test
  public void tabletShowsSixLinesInBothOrientations() throws Exception {
    checkLayout(800, 1280, 1f);
    checkLayout(1280, 800, 1f);
  }

  private void checkLayout(int width, int height, float scale) throws Exception {
    FutureTask<Void> task = new FutureTask<>(() -> measureReplay(width, height, scale), null);
    InstrumentationRegistry.getInstrumentation().runOnMainSync(task);
    task.get();
  }

  private void measureReplay(int width, int height, float scale) {
    Context app = InstrumentationRegistry.getInstrumentation().getTargetContext();
    Configuration config = new Configuration(app.getResources().getConfiguration());
    config.orientation = width > height ? Configuration.ORIENTATION_LANDSCAPE
        : Configuration.ORIENTATION_PORTRAIT;
    config.fontScale = scale;
    config.screenWidthDp = width;
    config.screenHeightDp = height;
    Context context = new ContextThemeWrapper(app.createConfigurationContext(config), R.style.NanoTimerTheme);
    float density = context.getResources().getDisplayMetrics().density;
    View root = LayoutInflater.from(context).inflate(R.layout.solvereplay_dialog, null);
    WebView cube = root.findViewById(R.id.wvReplay);
    try {
      ReplayMovesStrip strip = root.findViewById(R.id.replayStrip);
      List<SolveStep> steps = new ArrayList<>();
      for (int i = 0; i < 7; i++) {
        steps.add(new SolveStep(0, "step" + i, 0, 100, Collections.emptyList()));
      }
      SolveSolution solution = SolveSolution.from("R@50 U@150 F@250 L@350 B@450 D@550 R@650", steps);
      strip.setLines(SolveTranscript.of(solution, steps, Collections.emptyMap()),
          Collections.nCopies(7, "Step"), new int[7]);
      strip.setPosition(650);
      strip.setVisibility(View.VISIBLE);
      root.findViewById(R.id.replayBar).setVisibility(View.VISIBLE);
      ((TextView) root.findViewById(R.id.tvReplayHeroTime)).setText("1:23.456");
      ((TextView) root.findViewById(R.id.tvReplayPosition)).setText("1:12.345");
      ViewGroup speeds = root.findViewById(R.id.replaySpeeds);
      String[] values = {"0.25", "0.5", "1", "2"};
      for (int i = 0; i < values.length; i++) {
        ((TextView) speeds.getChildAt(i)).setText(context.getString(R.string.replay_speed, values[i]));
      }

      root.measure(View.MeasureSpec.makeMeasureSpec(Math.round(width * density), View.MeasureSpec.EXACTLY),
          View.MeasureSpec.makeMeasureSpec(Math.round(height * density), View.MeasureSpec.AT_MOST));
      root.layout(0, 0, root.getMeasuredWidth(), root.getMeasuredHeight());
      View stage = root.findViewById(R.id.replayStage);
      if (Math.min(width, height) >= 800) {
        ViewGroup column = (ViewGroup) strip.getChildAt(0);
        assertEquals(6 * column.getChildAt(0).getHeight(), strip.getHeight());
        assertEquals(strip.getHeight(), column.getHeight() + column.getTranslationY(), 0f);
        assertEquals(Math.round(320 * density), Math.min(stage.getWidth(), stage.getHeight()));
      }
      assertTrue(width > height ? stage.getRight() <= strip.getLeft() : stage.getBottom() <= strip.getTop());
      assertTrue(strip.getBottom() <= root.findViewById(R.id.replayPanel).getTop());
      for (int id : new int[]{R.id.wvReplay, R.id.replayStrip, R.id.replayBar, R.id.buReplayPlay,
          R.id.tvReplayPosition, R.id.buReplaySpeed0, R.id.buReplaySpeed1, R.id.buReplaySpeed2,
          R.id.buReplaySpeed3, R.id.buReplayClose}) {
        View child = root.findViewById(id);
        String name = context.getResources().getResourceEntryName(id);
        while (child != root) {
          View parent = (View) child.getParent();
          assertTrue(name, child.getWidth() > 0 && child.getHeight() > 0);
          assertTrue(name, child.getLeft() >= 0 && child.getRight() <= parent.getWidth());
          assertTrue(name, child.getTop() >= 0 && child.getBottom() <= parent.getHeight());
          child = parent;
        }
      }
    } finally {
      ((ViewGroup) cube.getParent()).removeView(cube);
      cube.destroy();
    }
  }
}
