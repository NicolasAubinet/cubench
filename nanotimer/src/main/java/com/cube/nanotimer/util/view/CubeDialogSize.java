package com.cube.nanotimer.util.view;

import android.content.res.Configuration;
import android.view.View;

/** Scale with the shorter window edge so a tall phone or a short split screen stays compact. */
public final class CubeDialogSize {
  private final float growth;
  private final int scrambleLimit;

  public CubeDialogSize(Configuration config) {
    this(config.screenWidthDp, config.screenHeightDp);
  }

  CubeDialogSize(int widthDp, int heightDp) {
    int shorter = Math.min(widthDp, heightDp);
    growth = Math.max(0f, Math.min(1f, (shorter - 480) / 320f));
    // Reserve room for the header, Close button and dialog margins on short landscape screens.
    scrambleLimit = widthDp > heightDp ? Math.max(150, heightDp - 260) : 320;
  }

  int replayHeightDp() {
    return 240 + Math.round(80 * growth);
  }

  int moveLines() {
    return 2 + Math.round(4 * growth);
  }

  int connectionHeightDp() {
    return 72 + Math.round(88 * growth);
  }

  public void sizeConnection(View view) {
    setHeight(view, connectionHeightDp());
  }

  int scrambleHeightDp() {
    return Math.min(replayHeightDp(), scrambleLimit);
  }

  public void sizeScramble(View view) {
    setHeight(view, scrambleHeightDp());
  }

  private static void setHeight(View view, int dp) {
    int height = Math.round(dp * view.getResources().getDisplayMetrics().density);
    if (view.getLayoutParams().height != height) {
      view.getLayoutParams().height = height;
      view.requestLayout();
    }
  }
}
