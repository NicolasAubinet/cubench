package com.cube.nanotimer.smartcube.step;

import com.cube.nanotimer.step.F2lPairCases;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Rotationless F2L solutions ranked by votes for the exact moves in the actual slot.
 * The drill needs the cross and other slots intact and excludes x/y/z, u and E.
 * Keep the competing votes before filtering, including rotations and alternate spellings.
 */
public final class F2LSlotAlgorithms {
  public static final String FRONT_RIGHT = "fr";
  public static final String FRONT_LEFT = "fl";
  public static final String BACK_RIGHT = "br";
  public static final String BACK_LEFT = "bl";
  public static final List<String> SLOTS = F2lPairCases.SLOTS;

  private static final Map<String, Votes> TABLE = new HashMap<>();
  static {
    SlotVotes.load(TABLE);
  }

  public static final class Votes {
    public final int recommended;
    public final int bestOther;
    public final int totalRotating;
    private final List<String> algorithms;

    Votes(int recommended, int bestOther, int totalRotating, String... moves) {
      this.recommended = recommended;
      this.bestOther = bestOther;
      this.totalRotating = totalRotating;
      algorithms = Collections.unmodifiableList(Arrays.asList(moves));
    }
  }

  private F2LSlotAlgorithms() {
  }

  public static boolean isSlot(String slot) {
    return FRONT_RIGHT.equals(slot) || FRONT_LEFT.equals(slot) || BACK_RIGHT.equals(slot)
        || BACK_LEFT.equals(slot);
  }

  /** Vote counts for the first drill solution and its alternatives, or null for an unknown pair. */
  public static Votes votes(String pairCase, String slot) {
    return isSlot(slot) ? TABLE.get(pairCase + slot) : null;
  }

  public static List<String> forCase(String pairCase, String slot) {
    Votes votes = votes(pairCase, slot);
    return votes == null ? Collections.emptyList() : votes.algorithms;
  }

  public static String crossUpFacelets(String pairCase, String slot) {
    List<String> algorithms = forCase(pairCase, slot);
    return algorithms.isEmpty() ? null
        : Notation.caseState("z2 " + algorithms.get(0) + " z2");
  }

  /** Whether the moves put the case's pair into the slot, with the cross and the other slots in. */
  public static boolean solves(String pairCase, String slot, String moves) {
    if (pairCase == null || moves == null || moves.trim().isEmpty() || !isSlot(slot)) {
      return false;
    }
    try {
      String state = Notation.caseState(moves);
      if (!pairCase.equals(caseIn(state, slot))) {
        return false;
      }
      // Only that pair may be out: the algorithm must leave every other slot as it found it.
      String after = Notation.apply(state, moves);
      for (int face = 0; face < 6; face++) {
        if (face == Cubies.U) {
          continue;
        }
        char centre = after.charAt(face * 9 + 4);
        for (int i = face == Cubies.D ? 0 : 3; i < 9; i++) {
          if (after.charAt(face * 9 + i) != centre) {
            return false;
          }
        }
      }
      return true;
    } catch (RuntimeException e) {
      return false; // unreadable, or a sequence that does not put the cube back down
    }
  }

  /** Compare in the dealt grip, ignoring top-layer alignment at either end. */
  public static boolean sameTurning(String moves, String other) {
    if (moves == null || other == null) {
      return false;
    }
    List<String> turned = AlgorithmForm.comparable(moves);
    return !turned.isEmpty() && turned.equals(AlgorithmForm.comparable(other));
  }

  private static String caseIn(String state, String slot) {
    int corner = FRONT_RIGHT.equals(slot) ? Cubies.DFR : FRONT_LEFT.equals(slot) ? Cubies.DLF
        : BACK_RIGHT.equals(slot) ? Cubies.DRB : Cubies.DBL;
    int edge = FRONT_RIGHT.equals(slot) ? Cubies.FR : FRONT_LEFT.equals(slot) ? Cubies.FL
        : BACK_RIGHT.equals(slot) ? Cubies.BR : Cubies.BL;
    return F2LCases.pairCase(state, Cubies.D, corner, edge);
  }
}
