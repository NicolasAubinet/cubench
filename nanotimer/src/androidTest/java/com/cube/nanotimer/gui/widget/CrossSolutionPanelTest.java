package com.cube.nanotimer.gui.widget;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.view.ContextThemeWrapper;
import android.view.View;

import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.runner.AndroidJUnit4;

import com.cube.nanotimer.R;
import com.cube.nanotimer.scrambler.cross.CrossFace;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.FutureTask;

import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class CrossSolutionPanelTest {
  @Test
  public void mixedTurnsAndButtonsStayOnTheSameMove() throws Exception {
    FutureTask<Void> task = new FutureTask<>(this::exercise, null);
    InstrumentationRegistry.getInstrumentation().runOnMainSync(task);
    task.get();
  }

  private void exercise() {
    Context app = InstrumentationRegistry.getInstrumentation().getTargetContext();
    CrossSolutionPanel panel = new CrossSolutionPanel(new ContextThemeWrapper(app, R.style.NanoTimerTheme), null);
    panel.setCrossFace(CrossFace.D);
    List<String> sent = new ArrayList<>();
    panel.setListener(new CrossSolutionPanel.Listener() {
      @Override
      public void onSolutionMove(String notation) {
        sent.add(notation);
      }

      @Override
      public void onRewind() {
        sent.add("reset");
      }
    });
    View start = panel.findViewById(R.id.btCrossStepStart);
    View back = panel.findViewById(R.id.btCrossStepBack);
    View next = panel.findViewById(R.id.btCrossStepNext);
    panel.showSolutionsAtStart(Collections.singletonList(new String[] {"D2", "R2"}), 2);

    panel.onCubeTurned("D");
    assertTrue(start.isEnabled());
    assertTrue(back.isEnabled());
    next.performClick();
    assertEquals("D", sent.get(0));
    panel.onCubeTurned("R'");
    back.performClick();
    assertEquals("R", sent.get(1));
    next.performClick();
    assertEquals("R2", sent.get(2));
    assertFalse(next.isEnabled());

    panel.onCubeTurned("R");
    assertTrue(next.isEnabled());
    next.performClick();
    assertEquals("R'", sent.get(3));
    assertFalse(next.isEnabled());
    start.performClick();
    assertEquals("reset", sent.get(4));

    panel.onCubeTurned("D'");
    panel.onCubeTurned("D");
    assertFalse(start.isEnabled());
    assertFalse(back.isEnabled());
    assertTrue(next.isEnabled());
    panel.onCubeTurned("D'");
    start.performClick();
    next.performClick();
    assertEquals("reset", sent.get(5));
    assertEquals("D2", sent.get(6));
    panel.onCubeTurned("R");
    panel.onCubeTurned("F");
    assertTrue(start.isEnabled());
    assertFalse(back.isEnabled());
    assertFalse(next.isEnabled());
  }
}
