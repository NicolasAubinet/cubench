package com.cube.nanotimer.scrambler.cross;

import com.cube.nanotimer.scrambler.randomstate.Move;
import com.cube.nanotimer.scrambler.randomstate.StateTables;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Queue;

/**
 * Solves a fixed set of two, three or four cross edges, placing each home with correct orientation.
 *
 * <p>The cross is a tiny sub-problem &mdash; 4 distinguishable edges among 12 slots
 * ({@code 12*11*10*9 = 11880}) each flipped or not ({@code 2^4 = 16}) gives {@value #N_STATES}
 * states, always solvable in &le; 8 HTM. We therefore precompute a full BFS distance-to-solved
 * table once, then "solve" a scramble by gradient descent: from the scrambled state, follow every
 * move that strictly decreases the distance. This yields <em>all</em> optimal solutions instantly.
 *
 * <p>For a partial cross the same ranking gives 528 states per pair or 10,560 per triple.
 *
 * <p>Pure synchronous analysis &mdash; no Service/DB, no caching, no generation pool.
 */
public class CrossSolver {

  /** {@code 12*11*10*9 * 16} = ordered placements of 4 edges among 12 slots, times 2^4 orientations. */
  static final int N_STATES = 190080;

  /** All 18 face turns, in {@link Move} declaration order. */
  private static final Move[] MOVES = Move.values();

  private final int edgeCount;
  /** {@code crossIndex[homeIndex]} = 0..3 for a cross edge, -1 otherwise. */
  private final int[] crossIndex;
  /** Distance-to-solved for every cross coordinate. */
  private final byte[] distance;

  public CrossSolver(byte[] crossPieces) {
    edgeCount = crossPieces.length;
    if (edgeCount < 2 || edgeCount > 4) {
      throw new IllegalArgumentException("Expected 2, 3 or 4 cross edges");
    }
    this.crossIndex = new int[12];
    Arrays.fill(crossIndex, -1);
    for (int k = 0; k < edgeCount; k++) {
      crossIndex[crossPieces[k]] = k;
    }
    this.distance = buildTable();
  }

  /** Solver for the standard D (bottom) cross. */
  public static CrossSolver dCross() {
    return new CrossSolver(facePieces(Move.D));
  }

  /**
   * The 4 edge home indices belonging to a face, derived from its quarter turn (the slots it moves).
   * E.g. {@code Move.D -> {8,9,10,11}}, {@code Move.R -> {0,1,5,9}}.
   */
  public static byte[] facePieces(Move quarterTurn) {
    byte[] pieces = new byte[4];
    int n = 0;
    for (byte i = 0; i < 12; i++) {
      if (quarterTurn.edgPerm[i] != i) {
        pieces[n++] = i;
      }
    }
    if (n != 4) {
      throw new IllegalArgumentException("Move " + quarterTurn.name + " does not move exactly 4 edges");
    }
    return pieces;
  }

  /** All optimal solutions to this cross for the given scramble string. */
  public List<String[]> solve(String scramble) {
    byte[][] state = ScrambleParser.toEdgeState(scramble);
    return solve(state[0], state[1]);
  }

  /** All optimal solutions to this cross for the given edge state ({@code perm}, {@code orient}). */
  public List<String[]> solve(byte[] perm, byte[] orient) {
    int depth = optimalLength(perm, orient);
    List<String[]> solutions = new ArrayList<>();
    descend(perm, orient, depth, new String[depth], 0, solutions);
    return solutions;
  }

  /** Optimal cross length (HTM) for the given scramble. */
  public int optimalLength(String scramble) {
    byte[][] state = ScrambleParser.toEdgeState(scramble);
    return optimalLength(state[0], state[1]);
  }

  int optimalLength(byte[] perm, byte[] orient) {
    return distance[encode(perm, orient)];
  }

  // Collects every move sequence of the minimal length that solves the cross, by following the
  // distance gradient (each move strictly decreases distance-to-solved).
  private void descend(byte[] perm, byte[] orient, int remaining, String[] path, int depth, List<String[]> out) {
    if (remaining == 0) {
      out.add(path.clone());
      return;
    }
    for (Move m : MOVES) {
      byte[] nextPerm = StateTables.getPermResult(perm, m.edgPerm);
      byte[] nextOrient = StateTables.getOrientResult(orient, m.edgPerm, m.edgOrient, 2);
      if (distance[encode(nextPerm, nextOrient)] == remaining - 1) {
        path[depth] = m.name;
        descend(nextPerm, nextOrient, remaining - 1, path, depth + 1, out);
      }
    }
  }

  // One BFS from the solved cross over the whole sub-space, deduped by cross coordinate.
  private byte[] buildTable() {
    int states = 1 << edgeCount;
    for (int k = 0; k < edgeCount; k++) {
      states *= 12 - k;
    }
    byte[] dist = new byte[states];
    Arrays.fill(dist, (byte) -1);

    byte[] perm = new byte[12];
    byte[] orient = new byte[12];
    for (byte i = 0; i < 12; i++) {
      perm[i] = i;
    }
    dist[encode(perm, orient)] = 0;

    Queue<byte[]> queue = new ArrayDeque<>();
    queue.add(pack(perm, orient));
    while (!queue.isEmpty()) {
      byte[] cur = queue.poll();
      byte[] curPerm = Arrays.copyOfRange(cur, 0, 12);
      byte[] curOrient = Arrays.copyOfRange(cur, 12, 24);
      byte d = dist[encode(curPerm, curOrient)];
      for (Move m : MOVES) {
        byte[] nextPerm = StateTables.getPermResult(curPerm, m.edgPerm);
        byte[] nextOrient = StateTables.getOrientResult(curOrient, m.edgPerm, m.edgOrient, 2);
        int idx = encode(nextPerm, nextOrient);
        if (dist[idx] < 0) {
          dist[idx] = (byte) (d + 1);
          queue.add(pack(nextPerm, nextOrient));
        }
      }
    }
    return dist;
  }

  // Mixed-radix placement rank (12, 11, ...) followed by one flip bit per target edge.
  private int encode(byte[] perm, byte[] orient) {
    int[] slotOf = new int[edgeCount];
    for (int s = 0; s < 12; s++) {
      int k = crossIndex[perm[s]];
      if (k >= 0) {
        slotOf[k] = s;
      }
    }

    int rank = 0;
    int orientBits = 0;
    boolean[] used = new boolean[12];
    for (int k = 0; k < edgeCount; k++) {
      int slot = slotOf[k];
      int r = 0;
      for (int s = 0; s < slot; s++) {
        if (!used[s]) {
          r++;
        }
      }
      rank = rank * (12 - k) + r;
      used[slot] = true;
      orientBits = orientBits * 2 + orient[slot];
    }
    return (rank << edgeCount) + orientBits;
  }

  private static byte[] pack(byte[] perm, byte[] orient) {
    byte[] packed = new byte[24];
    System.arraycopy(perm, 0, packed, 0, 12);
    System.arraycopy(orient, 0, packed, 12, 12);
    return packed;
  }
}
