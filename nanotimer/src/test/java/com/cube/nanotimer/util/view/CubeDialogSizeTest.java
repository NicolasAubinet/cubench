package com.cube.nanotimer.util.view;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class CubeDialogSizeTest {
  @Test
  public void phoneAndShortSplitScreenStayCompact() {
    check(360, 800, 240, 240, 2, 72);
    check(800, 360, 240, 150, 2, 72);
    check(1280, 460, 240, 200, 2, 72);
  }

  @Test
  public void tabletGrowsInBothOrientationsAndStopsAtTheCap() {
    check(640, 960, 280, 280, 4, 116);
    check(960, 640, 280, 280, 4, 116);
    check(800, 1280, 320, 320, 6, 160);
    check(1280, 800, 320, 320, 6, 160);
    check(1440, 1920, 320, 320, 6, 160);
  }

  private void check(int width, int height, int replay, int scramble, int lines, int connection) {
    CubeDialogSize size = new CubeDialogSize(width, height);
    assertEquals(replay, size.replayHeightDp());
    assertEquals(scramble, size.scrambleHeightDp());
    assertEquals(lines, size.moveLines());
    assertEquals(connection, size.connectionHeightDp());
  }
}
