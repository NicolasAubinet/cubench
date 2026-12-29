package com.cube.nanotimer.scrambler.cross;

import com.cube.nanotimer.Options.CrossNeutrality;
import com.cube.nanotimer.smartcube.drill.CrossDrillSession;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Orchestrates per-face {@link CrossSolver}s and the three color-neutrality modes.
 *
 * <ul>
 *   <li><b>Specific</b> &mdash; one chosen face (fixed-color solver).</li>
 *   <li><b>Dual</b> &mdash; the chosen face and its opposite (dual color neutral).</li>
 *   <li><b>Full</b> &mdash; all six faces (full color neutral).</li>
 * </ul>
 *
 * <p>For Dual/Full the eligible faces are returned sorted by optimal cross length &mdash; the
 * "which color is easiest this scramble" comparison CN solvers train with. Per-face tables are
 * built lazily on first use and cached.
 */
public class CrossSolvers {

  private final Map<Integer, CrossSolver> byPieces = new HashMap<>();

  /** All optimal solutions for one face's cross, with their (shared, optimal) length. */
  public static class FaceSolutions {
    public final CrossFace face;
    public final int length;
    public final List<String[]> solutions;

    FaceSolutions(CrossFace face, List<String[]> solutions) {
      this.face = face;
      this.length = solutions.isEmpty() ? 0 : solutions.get(0).length;
      this.solutions = solutions;
    }
  }

  private synchronized CrossSolver forPieces(int mask) {
    CrossSolver solver = byPieces.get(mask);
    if (solver == null) {
      byte[] pieces = new byte[Integer.bitCount(mask)];
      int i = 0;
      for (int bits = mask; bits != 0; bits &= bits - 1) {
        pieces[i++] = (byte) Integer.numberOfTrailingZeros(bits);
      }
      solver = new CrossSolver(pieces);
      byPieces.put(mask, solver);
    }
    return solver;
  }

  /** The optimal cross length (HTM) on a single face, without listing the solutions. */
  public int optimalLength(CrossFace face, String scramble) {
    return forPieces(maskOf(face)).optimalLength(scramble);
  }

  private static int maskOf(CrossFace face) {
    int mask = 0;
    for (byte piece : face.getCrossPieces()) {
      mask |= 1 << piece;
    }
    return mask;
  }

  /** All optimal solutions for a single face. */
  public FaceSolutions solveFace(CrossFace face, String scramble) {
    return new FaceSolutions(face, forPieces(maskOf(face)).solve(scramble));
  }

  public FaceSolutions solveFace(CrossFace face, String scramble, int targetEdges) {
    return switch (targetEdges) {
      case CrossDrillSession.WITH_PAIR -> CrossPairSolver.solve(face, scramble);
      case 4 -> solveFace(face, scramble);
      default -> shortest(face, scramble, targetEdges, maskOf(face));
    };
  }

  /** Best way to place the requested number among the edges home when the rep ended. */
  public FaceSolutions solveBuilt(CrossFace face, String scramble, int edges, List<String> sides) {
    int home = 0;
    for (String side : sides) {
      home |= maskOf(CrossFace.valueOf(side));
    }
    return shortest(face, scramble, edges, home & maskOf(face));
  }

  private FaceSolutions shortest(CrossFace face, String scramble, int edges, int available) {
    if (edges < 2 || edges > 4) {
      throw new IllegalArgumentException("Expected 2, 3 or 4 cross edges");
    }
    byte[][] start = ScrambleParser.toEdgeState(scramble);
    int best = Integer.MAX_VALUE;
    List<CrossSolver> winners = new ArrayList<>();
    for (int mask = available; mask != 0; mask = (mask - 1) & available) {
      if (Integer.bitCount(mask) != edges) {
        continue;
      }
      CrossSolver solver = forPieces(mask);
      int length = solver.optimalLength(start[0], start[1]);
      if (length < best) {
        best = length;
        winners.clear();
      }
      if (length == best) {
        winners.add(solver);
      }
    }
    // One last turn can solve several subsets at once.
    Map<List<String>, String[]> ways = new LinkedHashMap<>();
    for (CrossSolver solver : winners) {
      for (String[] way : solver.solve(start[0], start[1])) {
        ways.put(Arrays.asList(way), way);
      }
    }
    return new FaceSolutions(face, new ArrayList<>(ways.values()));
  }

  /**
   * Solves the eligible faces for the given mode and chosen face, sorted by optimal length
   * (shortest first; ties broken by face order). For Specific the list holds the chosen face only.
   */
  public List<FaceSolutions> solve(String scramble, CrossNeutrality mode, CrossFace chosen) {
    return solve(scramble, mode, chosen, 4);
  }

  public List<FaceSolutions> solve(String scramble, CrossNeutrality mode, CrossFace chosen, int edges) {
    List<FaceSolutions> results = new ArrayList<>();
    for (CrossFace face : eligibleFaces(mode, chosen)) {
      results.add(solveFace(face, scramble, edges));
    }
    if (mode != CrossNeutrality.SPECIFIC) {
      results.sort(Comparator.comparingInt(r -> r.length));
    }
    return results;
  }

  static List<CrossFace> eligibleFaces(CrossNeutrality mode, CrossFace chosen) {
    switch (mode) {
      case SPECIFIC:
        return Collections.singletonList(chosen);
      case DUAL:
        List<CrossFace> dual = new ArrayList<>(2);
        dual.add(chosen);
        dual.add(chosen.opposite());
        return dual;
      case FULL:
      default:
        List<CrossFace> all = new ArrayList<>(6);
        Collections.addAll(all, CrossFace.values());
        return all;
    }
  }
}
