package com.cube.nanotimer.cube;

import com.cube.nanotimer.smartcube.cube.CubieCube;
import com.cube.nanotimer.smartcube.model.CubeMove;
import com.cube.nanotimer.smartcube.model.Face;
import com.cube.nanotimer.smartcube.step.CFOPStepDetector;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * One first-pair drill rep as it is turned: from the first turn to the first state with a cross of
 * any colour and a pair beside it, read the way {@link FirstPairHesitation} reads a solve. Turn
 * times are the cube's own stamps, as solves store them, so the pace from solves applies as is.
 */
public final class FirstPairRep {

  private final CubieCube cube = new CubieCube();
  private final List<CubeMove> moves = new ArrayList<CubeMove>();
  private final List<String> states = new ArrayList<String>();
  private Face face; // the cross the pair stands beside, once it does

  /** @param startFacelets the cube as the scramble left it, before the first turn */
  public FirstPairRep(String startFacelets) {
    cube.fromFacelet(startFacelets);
  }

  /** Feeds a quarter turn; returns true on the turn that puts the first pair in. */
  public boolean onMove(CubeMove move) {
    if (isDone()) {
      return false;
    }
    cube.applyMove(move.getFace(), move.isPrime());
    moves.add(move);
    String facelets = cube.toFaceCube();
    states.add(facelets);
    face = pairedFace(facelets);
    return face != null;
  }

  public boolean isDone() {
    return face != null;
  }

  public boolean isStarted() {
    return !moves.isEmpty();
  }

  public List<CubeMove> getMoves() {
    return Collections.unmodifiableList(moves);
  }

  public int getMoveCount() {
    return moves.size();
  }

  /** The cube's stamp of the first turn. */
  public long getStartMs() {
    return moves.isEmpty() ? 0 : moves.get(0).getCubeTimestampMs();
  }

  public long getDurationMs() {
    return moves.isEmpty() ? 0 : offset(moves.size() - 1);
  }

  /**
   * The turns up to the first time the cross the pair went in beside was built: an insert such as
   * L U L' takes a cross edge out and back, so the cross need not stand until the end.
   */
  public int getCrossMoves() {
    if (face == null) {
      return 0;
    }
    int i = 0;
    while (!CFOPStepDetector.isCrossDone(states.get(i), face)) {
      i++;
    }
    return i + 1;
  }

  /** First turn to that cross built. */
  public long getCrossMs() {
    int crossMoves = getCrossMoves();
    return crossMoves == 0 ? 0 : offset(crossMoves - 1);
  }

  /** See {@link FirstPairHesitation.Segment#hesitationMs}. */
  public long hesitationMs(long turnMs) {
    return new FirstPairHesitation.Segment(moves.size(), getDurationMs()).hesitationMs(turnMs);
  }

  /**
   * The time not turning, one {from, to} per gap between turns that ran over the pace, placed at
   * the start of its gap, in ms from the first turn. Scaled so they add up to
   * {@link #hesitationMs}: a quick gap's spare time is netted against the slow ones there too.
   */
  public List<long[]> pauses(long turnMs) {
    long hesitation = hesitationMs(turnMs);
    long excess = 0;
    for (int i = 1; i < moves.size(); i++) {
      excess += Math.max(0, gap(i) - turnMs);
    }
    List<long[]> pauses = new ArrayList<long[]>();
    if (hesitation <= 0 || excess <= 0) {
      return pauses;
    }
    for (int i = 1; i < moves.size(); i++) {
      long over = Math.max(0, gap(i) - turnMs);
      if (over > 0) {
        long from = offset(i - 1);
        pauses.add(new long[] {from, from + Math.round((double) over * hesitation / excess)});
      }
    }
    return pauses;
  }

  private long gap(int i) {
    return offset(i) - offset(i - 1);
  }

  private long offset(int i) {
    return moves.get(i).getCubeTimestampMs() - moves.get(0).getCubeTimestampMs();
  }

  private static Face pairedFace(String facelets) {
    for (Face face : Face.values()) {
      if (CFOPStepDetector.isCrossDone(facelets, face)
          && CFOPStepDetector.slotsDoneCount(facelets, face) > 0) {
        return face;
      }
    }
    return null;
  }
}
