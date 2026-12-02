package com.cube.nanotimer.cube;

import com.cube.nanotimer.smartcube.cube.CubieCube;
import com.cube.nanotimer.smartcube.model.Face;
import com.cube.nanotimer.smartcube.step.CFOPStepDetector;
import com.cube.nanotimer.vo.SolveTime;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * How long a solver spent not turning between their first turn and their first F2L pair, the
 * figure the first-pair drill scores (owner, 2026-12-02).
 *
 * <p>Hesitation is the segment's time minus what its turns take at the solver's own pace
 * ({@link SolveSolution#turnMsOf}, read from their solves so nothing in a rep moves it). A pause
 * smeared over the last cross turns still adds its time, so slowing down instead of stopping
 * gains nothing; a short cross and a long one are judged on the same scale. The segment ends at
 * the first state with a cross of any colour and a pair beside it, so an x-cross counts too.
 */
public final class FirstPairHesitation {

  /** A clean rep stays under this share of the solver's usual hesitation in solves. */
  public static final double TARGET_SHARE = 0.8;

  /** Solves needed before a baseline means anything. */
  public static final int MIN_SOLVES = 10;

  private static final Face[] FACES = Face.values();

  private FirstPairHesitation() {
  }

  /** The turns from the first one to the first pair in, and how long they took. */
  public static final class Segment {

    private final int moves;
    private final long durationMs;

    Segment(int moves, long durationMs) {
      this.moves = moves;
      this.durationMs = durationMs;
    }

    public int getMoves() {
      return moves;
    }

    public long getDurationMs() {
      return durationMs;
    }

    /**
     * The time no turn accounts for. The cube stamps a turn when it ends, so the segment holds
     * every turn but the first.
     */
    public long hesitationMs(long turnMs) {
      return Math.max(0, durationMs - (moves - 1) * turnMs);
    }
  }

  /** A solver's pace and their usual hesitation, read from their solves. */
  public static final class Baseline {

    private final long turnMs;
    private final long hesitationMs;
    private final int solves;

    Baseline(long turnMs, long hesitationMs, int solves) {
      this.turnMs = turnMs;
      this.hesitationMs = hesitationMs;
      this.solves = solves;
    }

    public long getTurnMs() {
      return turnMs;
    }

    /** The median over the solves read. */
    public long getHesitationMs() {
      return hesitationMs;
    }

    public long getTargetMs() {
      return Math.round(hesitationMs * TARGET_SHARE);
    }

    public int getSolves() {
      return solves;
    }
  }

  /**
   * Turns the moves from {@code startFacelets}, rotations skipped, until a cross and a pair beside
   * it stand; null if they never do, or if they already stood before the first turn.
   */
  public static Segment of(String startFacelets, List<SolveMovesFormat.Move> moves) {
    CubieCube cube = new CubieCube();
    if (!cube.fromFacelet(startFacelets) || firstPairIn(startFacelets)) {
      return null;
    }
    Long firstMs = null;
    int turned = 0;
    for (SolveMovesFormat.Move move : moves) {
      if (SolveMovesFormat.isRotation(move.getNotation()) || !apply(cube, move.getNotation())) {
        continue;
      }
      if (firstMs == null) {
        firstMs = move.getOffsetMs();
      }
      turned++;
      if (firstPairIn(cube.toFaceCube())) {
        return new Segment(turned, move.getOffsetMs() - firstMs);
      }
    }
    return null;
  }

  /**
   * The solver's baseline over {@code solves}, each read from its scramble; null with fewer than
   * {@link #MIN_SOLVES} read. Pace is the median of each solve's own, so one odd solve cannot set it.
   */
  public static Baseline fromSolves(List<SolveTime> solves) {
    List<Long> paces = new ArrayList<Long>();
    List<Segment> segments = new ArrayList<Segment>();
    for (SolveTime solve : solves) {
      String start = scrambled(solve.getScramble());
      List<SolveMovesFormat.Move> moves = SolveMovesFormat.parse(solve.getSmartcubeMoves());
      Segment segment = start == null ? null : of(start, moves);
      if (segment != null) {
        segments.add(segment);
        paces.add(SolveSolution.turnMsOf(moves));
      }
    }
    if (segments.size() < MIN_SOLVES) {
      return null;
    }
    long turnMs = median(paces);
    List<Long> hesitations = new ArrayList<Long>();
    for (Segment segment : segments) {
      hesitations.add(segment.hesitationMs(turnMs));
    }
    return new Baseline(turnMs, median(hesitations), segments.size());
  }

  /** Whether a cross of any colour stands with a pair beside it. */
  public static boolean firstPairIn(String facelets) {
    for (Face face : FACES) {
      if (CFOPStepDetector.isCrossDone(facelets, face)
          && CFOPStepDetector.slotsDoneCount(facelets, face) > 0) {
        return true;
      }
    }
    return false;
  }

  /** The state a scramble of face turns leaves, or null for one with anything else in it. */
  static String scrambled(String scramble) {
    if (scramble == null) {
      return null;
    }
    CubieCube cube = new CubieCube();
    for (String token : scramble.trim().split("\\s+")) {
      if (!token.isEmpty() && !apply(cube, token)) {
        return null;
      }
    }
    return cube.toFaceCube();
  }

  /** A face turn, quarter or half; false for anything else. */
  private static boolean apply(CubieCube cube, String token) {
    if (token.isEmpty() || "URFDLB".indexOf(token.charAt(0)) < 0) {
      return false;
    }
    String modifier = token.substring(1);
    Face face = Face.valueOf(token.substring(0, 1));
    if (modifier.isEmpty() || modifier.equals("'")) {
      cube.applyMove(face, !modifier.isEmpty());
    } else if (modifier.equals("2") || modifier.equals("2'")) {
      cube.applyMove(face, false);
      cube.applyMove(face, false);
    } else {
      return false;
    }
    return true;
  }

  private static long median(List<Long> values) {
    List<Long> sorted = new ArrayList<Long>(values);
    Collections.sort(sorted);
    return sorted.get(sorted.size() / 2);
  }
}
