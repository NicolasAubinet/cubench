package com.cube.nanotimer.util.view;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class ScrambleStatePreviewTest {
  @Test
  public void landscapeFitsBothCubesAroundActualResults() {
    // OnePlus 8T: timer, two scramble lines and their margin, then optional breakdown and verdict.
    int spare = 833 - 238 - 133 - 18;
    for (boolean live : new boolean[]{true, false}) {
      assertEquals(174, size(spare, true, live));
      assertEquals(102, size(spare - 148, true, live));
      assertEquals(78, size(spare - 148 - 94, true, live));
      assertEquals(0, size(spare - 148 - 94 - 66, true, live));
    }
  }

  @Test
  public void landscapeStillRequiresReadableFacelets() {
    assertEquals(0, ScrambleStatePreview.pictureSize(202, 2.25f, 222, true, false, 315));
  }

  @Test
  public void portraitKeepsItsMinimumAndMargins() {
    assertEquals(0, size(336, false, true));
    assertEquals(150, size(337, false, true));
    assertEquals(0, size(394, false, false));
    assertEquals(150, size(395, false, false));
  }

  private int size(int spare, boolean landscape, boolean live) {
    return ScrambleStatePreview.pictureSize(spare, 2.25f, 222, landscape, live, 90);
  }
}
