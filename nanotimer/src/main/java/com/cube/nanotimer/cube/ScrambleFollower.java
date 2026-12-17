package com.cube.nanotimer.cube;

import com.cube.nanotimer.smartcube.cube.CubieCube;
import com.cube.nanotimer.smartcube.cube.TwoByTwo;
import com.cube.nanotimer.smartcube.model.CubeMove;
import com.cube.nanotimer.smartcube.model.CubeState;
import com.cube.nanotimer.smartcube.model.Face;
import com.cube.nanotimer.smartcube.step.AlgorithmForm;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Tracks progress through a 3x3 scramble by matching the live cube state against the scramble's
 * per-move target states (including the two mid-states of each half turn, so a double can be
 * done or undone in either direction). When the cube leaves the scramble path the deviating
 * moves are remembered so their reverse can be shown. Pure and unit-testable — no Android or BLE.
 *
 * <p>A slice or wide token is followed as the outer turns the cube reports for it ({@code M} as
 * {@code R L'}, {@code r} as {@code L}), since the cube measures every turn against its own
 * centres. Progress still counts tokens, which is what the scramble on screen is written in.
 *
 * <p>A 2x2x2 scramble is followed as well (see {@link #ofTwoByTwo}): the same turns, with the states
 * compared as the cube without centres or edges that it is.
 */
public class ScrambleFollower {

  private static final class Step {
    final Face face;
    final int quarters; // clockwise: 1, 2 or 3

    Step(Face face, int quarters) {
      this.face = face;
      this.quarters = quarters;
    }
  }

  /** A face the user turned off the path, and by how many quarter turns clockwise (1, 2 or 3). */
  private static final class Deviation {
    final Face face;
    final int quarters;

    Deviation(Face face, int quarters) {
      this.face = face;
      this.quarters = quarters;
    }
  }

  private final Map<String, Integer> fullStates = new HashMap<>(); // facelets -> tokens complete
  private final Map<String, Integer> partStates = new HashMap<>(); // mid-token -> its index
  private final Map<String, Integer> halfStates = new HashMap<>(); // half turn one quarter in -> 1 or 3
  private final CubieCube tracked = new CubieCube();
  private final boolean twoByTwo;
  private final String start; // facelets the scramble is turned from, solved unless given
  private final Deque<Deviation> wrongMoves = new ArrayDeque<>(); // newest first: undo order

  private int moveCount;
  private int doneCount;
  private int halfLeft;
  private boolean lost;

  public ScrambleFollower(String[] scramble) {
    this(parseOrThrow(scramble), CubieCube.SOLVED_FACELET, false);
  }

  /** Follows a 2x2x2 scramble, on a cube read as {@link TwoByTwo} describes. */
  public static ScrambleFollower ofTwoByTwo(String[] scramble) {
    return new ScrambleFollower(parseOrThrow(scramble), CubieCube.SOLVED_FACELET, true);
  }

  /** Follows {@code scramble} turned from {@code startFacelets} rather than from solved. */
  public static ScrambleFollower from(String[] scramble, String startFacelets) {
    ScrambleFollower follower = new ScrambleFollower(parseOrThrow(scramble), startFacelets, false);
    follower.reset();
    return follower;
  }

  /** Follows tokens already read as the outer turns each is made of: "R", "L'", "U2". */
  static ScrambleFollower ofTurns(List<List<String>> turnsPerToken) {
    List<List<Step>> tokens = new ArrayList<>();
    for (List<String> turns : turnsPerToken) {
      List<Step> steps = new ArrayList<>();
      for (String turn : turns) {
        steps.add(parseToken(turn));
      }
      tokens.add(steps);
    }
    return new ScrambleFollower(tokens, CubieCube.SOLVED_FACELET, false);
  }

  private static List<List<Step>> parseOrThrow(String[] scramble) {
    List<List<Step>> tokens = parse(scramble);
    if (tokens == null) {
      throw new IllegalArgumentException("Unsupported scramble: " + String.join(" ", scramble));
    }
    return tokens;
  }

  private ScrambleFollower(List<List<Step>> tokens, String start, boolean twoByTwo) {
    this.twoByTwo = twoByTwo;
    this.start = start;
    tokens.removeIf(List::isEmpty); // a blank: skipping it tracks the same scramble
    CubieCube cube = new CubieCube();
    cube.fromFacelet(start);
    fullStates.put(key(cube.toFaceCube()), 0);
    for (int i = 0; i < tokens.size(); i++) {
      List<Step> turns = tokens.get(i);
      if (i + 1 < tokens.size() && commute(turns, tokens.get(i + 1))) {
        // Opposite faces turned together often land second-first: that is still this token.
        List<Step> pair = new ArrayList<>(turns);
        pair.addAll(tokens.get(i + 1));
        putPartStates(cube.toFaceCube(), pair, 0, new int[pair.size()], moveCount);
      }
      putPartStates(cube.toFaceCube(), turns, 0, new int[turns.size()], moveCount);
      for (Step step : turns) {
        applyStep(cube, step, step.quarters);
      }
      // A state met twice keeps its first index: turns that come back to it have done nothing.
      fullStates.putIfAbsent(key(cube.toFaceCube()), ++moveCount);
    }
  }

  /**
   * What says two states are the same place on the path. A 2x2x2 gets there by turning either half,
   * and by turns that would leave different edges behind if it had any.
   */
  private String key(String facelets) {
    CubieCube cube = new CubieCube();
    return twoByTwo && cube.fromFacelet(facelets) ? TwoByTwo.held(cube).toFaceCube() : facelets;
  }

  /**
   * True when every token is a turn the cube can report: face turns, and the slices and wides some
   * scramble types append, read as the outer turns they are made of.
   */
  public static boolean canFollow(String[] scramble) {
    return scramble != null && parse(scramble) != null;
  }

  /** Each token's outer turns, or null if any token is not a turn the cube reports. */
  private static List<List<Step>> parse(String[] scramble) {
    String[] tokens = new String[scramble.length];
    for (int i = 0; i < tokens.length; i++) {
      // Older scrambles, still cached and in the history, write a slice lower case.
      tokens[i] = scramble[i] == null ? "" : scramble[i].trim().replace('m', 'M')
          .replace('e', 'E').replace('s', 'S');
    }
    List<List<String>> perToken;
    try {
      perToken = AlgorithmForm.perToken(tokens);
    } catch (IllegalArgumentException e) {
      return null;
    }
    List<List<Step>> parsed = new ArrayList<>();
    for (int i = 0; i < tokens.length; i++) {
      if (!tokens[i].isEmpty() && perToken.get(i).isEmpty()) {
        return null; // a rotation turns nothing the cube can see, so it could never be followed
      }
      List<Step> turns = new ArrayList<>();
      for (String turn : perToken.get(i)) {
        turns.add(parseToken(turn));
      }
      parsed.add(turns);
    }
    return parsed;
  }

  private static Step parseToken(String token) {
    Face face = Face.valueOf(token.substring(0, 1));
    String modifier = token.substring(1);
    return new Step(face, modifier.startsWith("'") ? 3 : modifier.startsWith("2") ? 2 : 1);
  }

  /** True when two tokens turn different faces of one axis, so either can be done first. */
  private static boolean commute(List<Step> first, List<Step> second) {
    int axis = axis(first.get(0).face);
    for (Step a : first) {
      for (Step b : second) {
        if (axis(a.face) != axis || axis(b.face) != axis || a.face == b.face) {
          return false;
        }
      }
    }
    return true;
  }

  private static int axis(Face face) {
    switch (face) {
      case U: case D: return 0;
      case L: case R: return 1;
      default: return 2;
    }
  }

  /** Every state part-way through one token, its faces turned in any order (they share an axis). */
  private void putPartStates(String start, List<Step> turns, int face, int[] quarters, int index) {
    if (face == turns.size()) {
      boolean untouched = true;
      boolean done = true;
      CubieCube cube = new CubieCube();
      cube.fromFacelet(start);
      for (int i = 0; i < turns.size(); i++) {
        untouched &= quarters[i] == 0;
        done &= quarters[i] == turns.get(i).quarters;
        applyStep(cube, turns.get(i), quarters[i]);
      }
      if (!untouched && !done) {
        String state = key(cube.toFaceCube());
        partStates.put(state, index);
        if (turns.size() == 1 && turns.get(0).quarters == 2) {
          halfStates.put(state, quarters[0]); // R left after R, R' left after R'
        } else {
          halfStates.remove(state);
        }
      }
      return;
    }
    Step step = turns.get(face);
    for (int turned = 0; turned < 4; turned++) {
      if (turned == 0 || turned == step.quarters || step.quarters == 2) {
        quarters[face] = turned;
        putPartStates(start, turns, face + 1, quarters, index);
      }
    }
  }

  private static void applyStep(CubieCube cube, Step step, int quarters) {
    for (int i = 0; i < quarters; i++) {
      cube.applyMove(step.face, false);
    }
  }

  /** Feed one quarter turn from the cube; returns true if the display should refresh. */
  public boolean onMove(CubeMove move) {
    tracked.applyMove(move.getFace(), move.isPrime());
    return apply(tracked.toFaceCube(), move);
  }

  /** Turns the cube made but never reported, applied on top of those it did. */
  public boolean onMissed(CubieCube missed) {
    tracked.fromFacelet(tracked.multiply(missed).toFaceCube());
    return apply(tracked.toFaceCube(), null);
  }

  /** Reconcile against an absolute state; only re-anchors when the move stream desynced. */
  public boolean onState(CubeState state) {
    String facelets = state.getFacelets();
    String before = tracked.toFaceCube();
    if (before.equals(facelets)) {
      return false;
    }
    tracked.fromFacelet(facelets);
    return !key(before).equals(key(facelets)) && apply(facelets, null);
  }

  private boolean apply(String facelets, CubeMove move) {
    int prevDone = doneCount;
    int prevHalf = halfLeft;
    String prevReverse = getReverseMoves();
    boolean prevLost = lost;
    String state = key(facelets);
    Integer full = fullStates.get(state);
    Integer part = partStates.get(state);
    halfLeft = full == null && part != null ? halfStates.getOrDefault(state, 0) : 0;
    if (full != null) {
      doneCount = full;
      wrongMoves.clear();
      lost = false;
    } else if (part != null) {
      doneCount = part;
      wrongMoves.clear();
      lost = false;
    } else if (move != null) {
      addWrongMove(move.getFace(), move.isPrime());
    } else {
      // The cube jumped somewhere the moves cannot account for, so the follow is worthless: the
      // wrong moves are unknown, and doneCount is a memory of a cube that is no longer this one.
      wrongMoves.clear();
      doneCount = 0;
      lost = true;
    }
    return doneCount != prevDone || halfLeft != prevHalf || lost != prevLost || !getReverseMoves().equals(prevReverse);
  }

  /**
   * Folds a deviating turn into the newest deviation on the same face, and drops that face once it
   * has come full circle. A face back where it started must leave nothing behind: kept, it would sit
   * between two turns of a face still to undo and split them, and the undo is printed off these one
   * for one, so its first move would no longer be the one that answers the user's next turn.
   */
  private void addWrongMove(Face face, boolean prime) {
    Deviation newest = wrongMoves.peek();
    int quarters = prime ? 3 : 1;
    if (newest != null && newest.face == face) {
      wrongMoves.pop();
      quarters = (newest.quarters + quarters) % 4;
    }
    if (quarters != 0) {
      wrongMoves.push(new Deviation(face, quarters));
    }
  }

  public void reset() {
    tracked.fromFacelet(start);
    wrongMoves.clear();
    doneCount = 0;
    halfLeft = 0;
    lost = false;
  }

  /**
   * Starts the follow from {@code state} rather than from solved, for a cube that may already be a
   * turn or two into the scramble. Returns false when the state is not on the scramble's path.
   */
  public boolean startAt(CubeState state) {
    reset();
    onState(state);
    return !lost;
  }

  /** True when the cube turned up somewhere the moves cannot explain: the follow means nothing. */
  public boolean isLost() {
    return lost;
  }

  public int getDoneCount() {
    return doneCount;
  }

  /**
   * The quarter turn left of the current token when it is a half turn of one face and the cube is
   * a quarter into it: 1 clockwise, 3 counter-clockwise, 0 otherwise.
   */
  public int getHalfTurnLeft() {
    return halfLeft;
  }

  /** {@code token}, a half turn such as "R2" or "(Rw2)", written as the quarter turn {@code left}. */
  public static String asQuarterLeft(String token, int left) {
    return token.replaceFirst("2'?(?=\\)*$)", left == 3 ? "'" : "");
  }

  /** The scramble with its current token written as the quarter turn left of it, if any. */
  public static String[] withHalfTurnLeft(String[] scramble, int doneCount, int left) {
    String[] shown = scramble.clone();
    if (left == 0) {
      return shown;
    }
    int turning = 0; // blank tokens are not followed, so they do not count
    for (int i = 0; i < shown.length; i++) {
      if (shown[i] != null && !shown[i].trim().isEmpty() && turning++ == doneCount) {
        shown[i] = asQuarterLeft(shown[i], left);
        break;
      }
    }
    return shown;
  }

  public boolean isWrong() {
    return !wrongMoves.isEmpty();
  }

  /** How many faces are off the path, each undone by one move of {@link #getReverseMoves}. */
  public int getWrongCount() {
    return wrongMoves.size();
  }

  /** The moves the user must execute to undo their wrong moves, e.g. "U' R2". Empty when on track. */
  public String getReverseMoves() {
    StringBuilder sb = new StringBuilder();
    for (Deviation deviation : wrongMoves) { // iterates newest first: exactly undo order
      if (sb.length() > 0) {
        sb.append(' ');
      }
      sb.append(deviation.face.name());
      int undo = 4 - deviation.quarters;
      if (undo == 2) {
        sb.append('2');
      } else if (undo == 3) {
        sb.append('\'');
      }
    }
    return sb.toString();
  }

  public int getMoveCount() {
    return moveCount;
  }

  public boolean isComplete() {
    return doneCount == moveCount && wrongMoves.isEmpty();
  }
}
