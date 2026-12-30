package com.cube.nanotimer.util;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class ScaleUtilsTest {
  @Test
  public void phonesKeepTheirOriginalScaleEvenAtHighDensity() {
    checkBothOrientations(720, 1600, 2f, 1.5f);
    checkBothOrientations(1080, 2400, 2.75f, 2.25f);
    checkBothOrientations(1440, 3200, 3.5f, 3f);
    checkBothOrientations(960, 1524, 2f, 2f);
  }

  @Test
  public void tabletCapTracksDensity() {
    checkBothOrientations(1600, 2560, 2f, 2f);
    checkBothOrientations(1600, 2560, 1.75f, 1.75f);
  }

  @Test
  public void shortWindowsStillFitTheLimitingDimension() {
    checkBothOrientations(800, 900, 2f, 900f / 762);
  }

  private static void checkBothOrientations(int width, int height, float density, float expected) {
    assertEquals(expected, ScaleUtils.layoutScale(width / 480f, height / 762f, density), 0.0001f);
    assertEquals(expected, ScaleUtils.layoutScale(height / 762f, width / 480f, density), 0.0001f);
  }
}
