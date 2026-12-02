package com.cube.nanotimer.cube;

import com.cube.nanotimer.smartcube.cube.CubieCube;
import com.cube.nanotimer.smartcube.model.CubeMove;
import com.cube.nanotimer.smartcube.model.CubeState;
import java.util.ArrayList;
import java.util.List;

/**
 * Leads the cube to a fixed target state from wherever it is, so a solver can scramble straight
 * from an unsolved cube. A stray move or two shows its undo as in {@link ScrambleFollower}; further
 * off the path (the solver finishing the solve out of habit, say), a new path to the same target
 * is asked for. The scramble is done when the cube is in the target state, by any path.
 *
 * <p>Pure: finding a path is slow, so the caller runs {@link CubePath#between} on a background
 * thread whenever {@link #needsPath} is true and hands the result to {@link #setPath}. Moves made
 * meanwhile are kept and replayed onto the new path.
 */
public class TargetScrambleFollower implements ScrambleFollowProgress {

  /** Faces off the path still shown as an undo; one more and a new path is found instead. */
  static final int MAX_UNDO = 3;

  private final CubieCube target;
  private final CubieCube tracked = new CubieCube();
  private final List<CubeMove> sinceAsked = new ArrayList<>();
  private ScrambleFollower follower; // null while a path is being found
  private String[] scramble;
  private CubieCube askedFrom;

  public TargetScrambleFollower(String currentFacelets, CubieCube target) {
    this.target = target;
    tracked.fromFacelet(currentFacelets);
    ask();
  }

  /** True when a path is wanted from {@link #getPathFrom} and none has been set yet. */
  public boolean needsPath() {
    return follower == null;
  }

  /** The state the wanted path must start from: the cube as it was when the path was asked for. */
  public CubieCube getPathFrom() {
    return askedFrom;
  }

  public CubieCube getTarget() {
    return target;
  }

  /**
   * The path found from {@code from}; ignored if a newer one has been asked for since. Returns
   * true when it was taken.
   */
  public boolean setPath(CubieCube from, String[] path) {
    if (from != askedFrom || follower != null || path == null) { // a second answer to one ask
      return false;
    }
    scramble = path;
    follower = ScrambleFollower.from(path, from.toFaceCube());
    List<CubeMove> moves = new ArrayList<>(sinceAsked);
    sinceAsked.clear();
    for (CubeMove move : moves) {
      follower.onMove(move);
    }
    checkOffPath();
    return true;
  }

  /** Feed one quarter turn from the cube; returns true if the display should refresh. */
  public boolean onMove(CubeMove move) {
    tracked.applyMove(move.getFace(), move.isPrime());
    if (follower == null) {
      sinceAsked.add(move);
      return false;
    }
    boolean changed = follower.onMove(move);
    return checkOffPath() || changed;
  }

  /** Reconcile against an absolute state, for a move stream that desynced. */
  public boolean onState(CubeState state) {
    if (tracked.toFaceCube().equals(state.getFacelets())) {
      return false;
    }
    tracked.fromFacelet(state.getFacelets());
    if (follower == null) {
      ask(); // the moves kept no longer explain the cube
      return true;
    }
    boolean changed = follower.onState(state);
    return checkOffPath() || changed;
  }

  private boolean checkOffPath() {
    if (follower != null && !isComplete()
        && (follower.isLost() || follower.getWrongCount() > MAX_UNDO)) {
      ask();
      return true;
    }
    return false;
  }

  private void ask() {
    follower = null;
    scramble = null;
    sinceAsked.clear();
    askedFrom = new CubieCube();
    askedFrom.fromFacelet(tracked.toFaceCube());
  }

  public boolean isComplete() {
    return tracked.equals(target);
  }

  /** The path being followed, null while one is found. */
  public String[] getScramble() {
    return scramble;
  }

  public int getDoneCount() {
    return follower == null ? 0 : follower.getDoneCount();
  }

  /** See {@link ScrambleFollower#getHalfTurnLeft}. */
  public int getHalfTurnLeft() {
    return follower == null ? 0 : follower.getHalfTurnLeft();
  }

  public boolean isWrong() {
    return follower != null && follower.isWrong();
  }

  /** See {@link ScrambleFollower#getReverseMoves}. */
  public String getReverseMoves() {
    return follower == null ? "" : follower.getReverseMoves();
  }

  public String getFacelets() {
    return tracked.toFaceCube();
  }
}
