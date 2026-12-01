package com.cube.nanotimer.smartcube.step;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The algorithms one CMLL took, as {@link AlgorithmTrack} reads an OLL's: each return of both blocks
 * with the corners somewhere else ends one. An algorithm begun and taken back is a restart, and a
 * turn of the layer is nothing.
 *
 * <p>A turn of the middle slice is nothing either, though the cube reports it as two outer turns
 * that leave the blocks and bring them back: it is told from a restart by the slice having moved.
 */
final class CmllTrack {

  private final String handed;
  private final List<String> landings = new ArrayList<String>(); // the cases, not the final skip
  private final List<Part> parts = new ArrayList<Part>();
  private String position;
  private int slice;
  private boolean left;
  private boolean finished;

  /**
   * @param position the corners the blocks handed over, as {@link CmllCases#position} reads them
   * @param slice where the middle slice stands, as any number that changes when it turns
   */
  CmllTrack(String position, int slice) {
    this.position = position;
    this.slice = slice;
    handed = CmllCases.caseAt(position);
    finished = CmllCases.SKIP.equals(handed);
  }

  /** @param nowAt the corners' position, or null while the blocks are not both home */
  void track(String nowAt, int nowSlice, long timestampMs) {
    if (finished) {
      return;
    }
    if (nowAt == null) {
      left = true;
      return;
    }
    boolean sliceTurned = nowSlice != slice;
    slice = nowSlice;
    if (!left) {
      return;
    }
    left = false;
    if (nowAt.equals(position)) {
      if (!sliceTurned) {
        parts.add(new Part(Kind.RESTART, timestampMs));
      }
      return;
    }
    parts.add(new Part(kindTo(nowAt), timestampMs));
    position = nowAt;
    String landed = CmllCases.caseAt(nowAt);
    finished = CmllCases.SKIP.equals(landed);
    if (!finished) {
      landings.add(landed);
    }
  }

  private Kind kindTo(String nowAt) {
    boolean permutes = CmllCases.oriented(position) || (!CmllCases.oriented(nowAt)
        && !CmllCases.permuted(position) && CmllCases.permuted(nowAt));
    return permutes ? Kind.PERMUTE : Kind.ORIENT;
  }

  /** The case the blocks handed over, without its prefix. */
  String getHanded() {
    return handed;
  }

  boolean isFinished() {
    return finished;
  }

  /** The cases landed on between the one handed and the skip. */
  List<String> getLandings() {
    return landings;
  }

  /** How many algorithms a finished CMLL took: a listed one's halves are one, a restart is none. */
  int algorithms() {
    return CmllCases.isListed(handed, landings) ? 1 : landings.size() + 1;
  }

  /** The parts the step is in: none where they are only the halves of a listed algorithm. */
  List<Part> getParts() {
    boolean restarted = parts.size() > landings.size() + 1;
    return finished && !restarted && CmllCases.isListed(handed, landings)
        ? Collections.<Part>emptyList() : parts;
  }

  enum Kind { ORIENT, PERMUTE, RESTART }

  /** One algorithm, or the moves that got back to where they started. */
  static final class Part {

    final Kind kind;
    final long timestampMs;

    Part(Kind kind, long timestampMs) {
      this.kind = kind;
      this.timestampMs = timestampMs;
    }
  }
}
