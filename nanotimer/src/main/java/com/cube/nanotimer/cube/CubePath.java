package com.cube.nanotimer.cube;

import com.cube.nanotimer.scrambler.randomstate.ThreeSolver;
import com.cube.nanotimer.smartcube.cube.CubieCube;
import com.cube.nanotimer.vo.ThreeCubeState;

/**
 * A path between any two 3x3 states, found by the random-state solver: what lets a scramble start
 * from wherever the smart cube happens to be. The solver numbers its pieces differently from
 * {@link CubieCube} (see {@code randomstate.Move}); twists and flips use the same reference.
 */
public final class CubePath {

  /** Solver corner slot (UBL UFL UFR UBR DBL DFL DFR DBR) to its {@link CubieCube} slot. */
  private static final int[] CORNER_SLOT = {2, 1, 0, 3, 6, 5, 4, 7};
  /** Solver edge slot (FR BR BL FL UF UR UB UL DF DR DB DL) to its {@link CubieCube} slot. */
  private static final int[] EDGE_SLOT = {8, 11, 10, 9, 1, 0, 3, 2, 5, 4, 7, 6};
  private static final int[] CORNER_PIECE = inverse(CORNER_SLOT);
  private static final int[] EDGE_PIECE = inverse(EDGE_SLOT);

  private CubePath() {
  }

  /**
   * The moves that take {@code from} to {@code to}, at most 23. Blocking: builds the solver's
   * tables on first use (seconds) and searches for about 150 ms, so never call it on the UI thread.
   */
  public static String[] between(CubieCube from, CubieCube to) {
    ThreeSolver.genTables();
    // from * path = to, and the solver returns the inverse of what it is given
    return new ThreeSolver().getSolution(toSolverState(to.inverse().multiply(from)));
  }

  static ThreeCubeState toSolverState(CubieCube cube) {
    int[] cp = new int[8];
    int[] co = new int[8];
    int[] ep = new int[12];
    int[] eo = new int[12];
    cube.toPermutation(cp, co, ep, eo);
    ThreeCubeState state = new ThreeCubeState();
    for (int slot = 0; slot < 8; slot++) {
      state.cornerPermutations[slot] = (byte) CORNER_PIECE[cp[CORNER_SLOT[slot]]];
      state.cornerOrientations[slot] = (byte) co[CORNER_SLOT[slot]];
    }
    for (int slot = 0; slot < 12; slot++) {
      state.edgePermutations[slot] = (byte) EDGE_PIECE[ep[EDGE_SLOT[slot]]];
      state.edgeOrientations[slot] = (byte) eo[EDGE_SLOT[slot]];
    }
    return state;
  }

  private static int[] inverse(int[] map) {
    int[] inverse = new int[map.length];
    for (int i = 0; i < map.length; i++) {
      inverse[map[i]] = i;
    }
    return inverse;
  }
}
