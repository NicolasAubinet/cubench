package com.cube.nanotimer.cube;

/** How far a cube has got through the scramble it is following, as the scramble's text shows it. */
public interface ScrambleFollowProgress {

  /** Moves of the scramble done so far. */
  int getDoneCount();

  /** See {@link ScrambleFollower#getHalfTurnLeft}. */
  int getHalfTurnLeft();

  /** Whether the cube is off the scramble, to be brought back by {@link #getReverseMoves}. */
  boolean isWrong();

  /** See {@link ScrambleFollower#getReverseMoves}. */
  String getReverseMoves();
}
