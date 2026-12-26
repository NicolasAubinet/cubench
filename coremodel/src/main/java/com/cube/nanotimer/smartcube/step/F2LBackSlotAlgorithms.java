package com.cube.nanotimer.smartcube.step;

import java.util.Collections;
import java.util.List;

/** Back-slot API retained for callers of the original two-slot table. */
public final class F2LBackSlotAlgorithms {
  public static final String BACK_RIGHT = F2LSlotAlgorithms.BACK_RIGHT;
  public static final String BACK_LEFT = F2LSlotAlgorithms.BACK_LEFT;

  private F2LBackSlotAlgorithms() {
  }

  private static boolean back(String slot) {
    return BACK_RIGHT.equals(slot) || BACK_LEFT.equals(slot);
  }

  public static List<String> forCase(String pairCase, String slot) {
    return back(slot) ? F2LSlotAlgorithms.forCase(pairCase, slot) : Collections.emptyList();
  }

  public static String crossUpFacelets(String pairCase, String slot) {
    return back(slot) ? F2LSlotAlgorithms.crossUpFacelets(pairCase, slot) : null;
  }

  public static boolean solves(String pairCase, String slot, String moves) {
    return back(slot) && F2LSlotAlgorithms.solves(pairCase, slot, moves);
  }

  public static boolean sameTurning(String moves, String other) {
    return F2LSlotAlgorithms.sameTurning(moves, other);
  }
}
