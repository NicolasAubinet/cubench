package com.cube.nanotimer.scrambler.cross;

import com.cube.nanotimer.scrambler.randomstate.Move;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Shortest cross plus any first pair in HTM. Reframe the scramble four ways so each candidate
 * slot becomes FR with the cross down. Three groups of two pieces track the six required pieces:
 * the two near cross edges, the two far edges, and the slot's edge and corner.
 *
 * <p>Each pair of groups has an exact distance table. Their maximum is a lower bound for all six,
 * so iterative deepening can prune without losing a shortest solution. Each piece has 24 possible
 * positions including orientation. The three byte tables together use less than 1 MiB.
 */
public final class CrossPairSolver {
  private static final Move[] MOVES = Move.values();
  private static final int TURNS = MOVES.length;
  private static final int GROUPS = 24 * 24;
  private static final String SIDES = "FRBL";

  // Home slots in Move's numbering: DF, DR, DB, DL, FR and DFR.
  private static final int NEAR = group(8 * 2, 9 * 2);
  private static final int FAR = group(10 * 2, 11 * 2);
  private static final int PAIR = group(0, 6 * 3);

  private static final int[] EDGES = transitions(false);
  private static final int[] SLOT = transitions(true);
  private static final byte[] CROSS = distances(NEAR, FAR, EDGES);
  private static final byte[] FRONT = distances(NEAR, PAIR, SLOT);
  private static final byte[] BACK = distances(FAR, PAIR, SLOT);

  private CrossPairSolver() {
  }

  public static CrossSolvers.FaceSolutions solve(CrossFace face, String scramble) {
    Frame[] frames = new Frame[4];
    String[] turns = scramble.trim().isEmpty() ? new String[0]
        : CrossFormatter.movesOnBottom(face, scramble.trim().split("\\s+"));
    for (int i = 0; i < frames.length; i++) {
      frames[i] = new Frame(face, turns, i);
    }
    Map<List<String>, String[]> ways = new LinkedHashMap<>();
    for (int depth = 0; depth <= 20; depth++) {
      String[] path = new String[depth];
      for (Frame frame : frames) {
        frame.search(frame.near, frame.far, frame.pair, path, 0, -1, ways);
      }
      if (!ways.isEmpty()) {
        return new CrossSolvers.FaceSolutions(face, new ArrayList<>(ways.values()));
      }
    }
    throw new IllegalStateException("No solution within the full cube diameter");
  }

  private static final class Frame {
    final String[] original = new String[TURNS];
    int near = NEAR;
    int far = FAR;
    int pair = PAIR;

    Frame(CrossFace face, String[] turns, int yaw) {
      for (Move move : MOVES) {
        String bottom = CrossFormatter.moveOnBottom(face, move.name);
        original[rotated(bottom, yaw)] = move.name;
      }
      for (String turn : turns) {
        int move = rotated(turn, yaw);
        near = EDGES[near * TURNS + move];
        far = EDGES[far * TURNS + move];
        pair = SLOT[pair * TURNS + move];
      }
    }

    private static int rotated(String token, int yaw) {
      int side = SIDES.indexOf(token.charAt(0));
      String name = side < 0 ? token : SIDES.charAt((side + yaw) % 4) + token.substring(1);
      for (Move move : MOVES) {
        if (move.name.equals(name)) {
          return move.ordinal();
        }
      }
      throw new IllegalArgumentException("Invalid turn: " + token);
    }

    void search(int a, int b, int c, String[] path, int at, int previous,
        Map<List<String>, String[]> ways) {
      int left = path.length - at;
      if (CROSS[a * GROUPS + b] > left || FRONT[a * GROUPS + c] > left
          || BACK[b * GROUPS + c] > left) {
        return;
      }
      if (left == 0) {
        String[] answer = path.clone();
        ways.put(Arrays.asList(answer), answer);
        return;
      }
      for (int m = 0; m < TURNS; m++) {
        if (m / 3 == previous) {
          continue;
        }
        path[at] = original[m];
        search(EDGES[a * TURNS + m], EDGES[b * TURNS + m], SLOT[c * TURNS + m],
            path, at + 1, m / 3, ways);
      }
    }
  }

  private static int group(int first, int second) {
    return first * 24 + second;
  }

  private static int[] transitions(boolean pair) {
    int[] table = new int[GROUPS * TURNS];
    for (Move move : MOVES) {
      int[] edge = destinations(move.edgPerm, move.edgOrient, 2);
      int[] second = pair ? destinations(move.corPerm, move.corOrient, 3) : edge;
      for (int i = 0; i < GROUPS; i++) {
        table[i * TURNS + move.ordinal()] = group(edge[i / 24], second[i % 24]);
      }
    }
    return table;
  }

  private static int[] destinations(byte[] perm, byte[] delta, int orientations) {
    int[] next = new int[24];
    for (int dest = 0; dest < perm.length; dest++) {
      for (int o = 0; o < orientations; o++) {
        next[perm[dest] * orientations + o] = dest * orientations + (o + delta[dest]) % orientations;
      }
    }
    return next;
  }

  private static byte[] distances(int first, int second, int[] moves) {
    byte[] distance = new byte[GROUPS * GROUPS];
    Arrays.fill(distance, (byte) -1);
    int[] queue = new int[distance.length];
    int tail = 1;
    queue[0] = first * GROUPS + second;
    distance[queue[0]] = 0;
    for (int head = 0; head < tail; head++) {
      int state = queue[head];
      int a = (state / GROUPS) * TURNS;
      int b = (state % GROUPS) * TURNS;
      for (int m = 0; m < TURNS; m++) {
        int next = EDGES[a + m] * GROUPS + moves[b + m];
        if (distance[next] == -1) {
          distance[next] = (byte) (distance[state] + 1);
          queue[tail++] = next;
        }
      }
    }
    return distance;
  }
}
