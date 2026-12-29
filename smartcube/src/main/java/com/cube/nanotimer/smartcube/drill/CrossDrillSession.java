package com.cube.nanotimer.smartcube.drill;

import com.cube.nanotimer.drill.DrillSpec;

import com.cube.nanotimer.smartcube.cube.CubieCube;
import com.cube.nanotimer.smartcube.model.CubeMove;
import com.cube.nanotimer.smartcube.model.Face;
import com.cube.nanotimer.smartcube.step.CFOPStepDetector;
import com.cube.nanotimer.smartcube.step.FaceTurns;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A cross drill being run: a whole scramble stands on the virtual cube, the smart cube is the input,
 * and the rep is over the moment the cross is there.
 *
 * <p>All four cross pieces are visible during planning. The rep ends when any two, three or
 * four of them are home and oriented. The advanced target also requires one complete F2L slot
 * alongside the cross, whether inserted later or solved with the cross.
 *
 * <p><b>A wrong cross cannot end itself, so it is announced.</b> There is no state that says "this
 * user believes they are finished", and waiting for one that never comes would leave a rep running
 * for good. {@link #declareFinished} is that announcement, and it produces a rep either way: a cross
 * that was not there is a result, not a rep that did not happen.
 *
 * <p><b>Moves are counted in HTM, not in quarter turns.</b> That is the metric the optimal handed
 * to {@link #setOptimalLength} is in, and a rep is scored on the difference between the two, so a
 * half turn counted as the two quarter turns the cube reports it as would put every cross
 * containing one a move over an optimal that spells it as one. Consecutive identical turns pair
 * off, as they do in the reconstruction's own folding, and nothing else does: {@code U U'} is two
 * turns that came to nothing, and calling that one move, or none, would flatter a fumble into a
 * shorter cross than the user found.
 *
 * <p>The scramble comes from outside. Generating one is the app's business and there is a good
 * generator over there already; what belongs here is only what a scramble is turned into.
 */
public final class CrossDrillSession {

  /** The fifth edge is a middle edge, and its matching corner must be in place too. */
  public static final int WITH_PAIR = 5;

  private static final long NOT_SHOWN = -1;

  /**
   * The four edges each face's cross is made of, as {@link CubieCube}'s own slot numbers (UR UF UL
   * UB DR DF DL DB FR FL BL BR). A face's cross edges are the four that face's quarter turn moves.
   */
  private static final int[][] CROSS_EDGES = {
    {0, 1, 2, 3},   // U: UR UF UL UB
    {4, 5, 6, 7},   // D: DR DF DL DB
    {2, 6, 9, 10},  // L: UL DL FL BL
    {0, 4, 8, 11},  // R: UR DR FR BR
    {1, 5, 8, 9},   // F: UF DF FR FL
    {3, 7, 10, 11}, // B: UB DB BL BR
  };

  private static final String FACE_ORDER = "UDLRFB";

  private final DrillSpec spec;
  private final int[] crossEdges;
  private final int targetEdges;
  private final List<CrossDrillRep> reps = new ArrayList<CrossDrillRep>();

  private CubieCube cube = new CubieCube();
  private String currentScramble;
  private boolean running;
  private final List<CubeMove> moves = new ArrayList<CubeMove>();
  private long firstMoveMs;
  private long lastMoveMs;
  private long shownAtMs = NOT_SHOWN;
  /** Host clock minus cube clock, from the last move that carried both. */
  private long clockSkewMs;
  private int optimalLength;
  private boolean planningExpired;

  public CrossDrillSession(DrillSpec spec) {
    this(spec, 4);
  }

  public CrossDrillSession(DrillSpec spec, int targetEdges) {
    if (spec.getType() != DrillSpec.Type.CROSS) {
      throw new IllegalArgumentException("Not a cross drill: " + spec.getType());
    }
    if (targetEdges < 2 || targetEdges > WITH_PAIR) {
      throw new IllegalArgumentException("Expected 2–4 cross edges or a cross with a pair");
    }
    this.targetEdges = targetEdges;
    this.spec = spec;
    this.crossEdges = CROSS_EDGES[FACE_ORDER.indexOf(spec.getCrossFace())];
  }

  public DrillSpec getSpec() {
    return spec;
  }

  /** The face the cross goes on, as its letter. */
  public String getFace() {
    return spec.getCrossFace();
  }

  /**
   * Puts a scramble on the virtual cube, or returns false when the drill is over. Like a case drill,
   * the rep does not start here but when the scramble reaches the user's eyes
   * ({@link #markCaseShown}).
   *
   * <p>Calling this again before a rep has finished simply replaces the scramble, which is what a
   * caller handed one whose cross was already built should do.
   */
  public boolean nextRep(String scramble) {
    if (isFinished()) {
      running = false;
      return false;
    }
    cube = new CubieCube();
    FaceTurns.apply(cube, scramble);
    currentScramble = scramble;
    running = true;
    moves.clear();
    firstMoveMs = 0;
    lastMoveMs = 0;
    shownAtMs = NOT_SHOWN;
    optimalLength = 0;
    planningExpired = false;
    return true;
  }

  /**
   * Stands a scramble up for looking at rather than as a rep: the cube as {@code turns} left it,
   * nothing timed or counted, and {@link #resetToStart} going back to the scramble.
   *
   * @param turns moves already made on it, in the cube's own frame, or null for the bare scramble
   */
  public void review(String scramble, String turns) {
    cube = new CubieCube();
    FaceTurns.apply(cube, scramble);
    FaceTurns.apply(cube, turns);
    currentScramble = scramble;
    running = false;
    moves.clear();
    optimalLength = 0;
  }

  /**
   * The scramble is now in front of the user, which is where the planning time runs from. A host
   * wall-clock timestamp, converted where it is read: a move is stamped on the cube's own clock,
   * and the two sit as far apart as that clock's fit to host time is out. See
   * {@link DrillSession#markCaseShown}.
   */
  public void markCaseShown(long hostMs) {
    shownAtMs = hostMs;
  }

  /** The planning limit ran out before the user turned anything. */
  public void markPlanningExpired() {
    planningExpired = true;
  }

  /**
   * The fewest moves this cross could have taken, once the search has found it. Handed in rather
   * than worked out here: the solver lives with the scrambler, and it runs while the user looks.
   *
   * <p>It can land after the rep it belongs to, since a cross solved in two moves takes less time
   * than a table being built, so a rep already finished takes it too. The caller is what says which
   * scramble an answer is for; nothing arrives here that belongs to another one.
   */
  public void setOptimalLength(int optimalLength) {
    this.optimalLength = optimalLength;
    if (!running && !reps.isEmpty()) {
      reps.get(reps.size() - 1).setOptimalLength(optimalLength);
    }
  }

  /**
   * Feeds one turn to the virtual cube. Turns made before the scramble was shown are dropped rather
   * than queued, so the two cubes stay in step.
   *
   * @return the finished rep if that turn built the cross, null while it is still going
   */
  public CrossDrillRep onMove(CubeMove move) {
    if (!running || shownAtMs == NOT_SHOWN) {
      return null;
    }
    if (move.getHostTimestampMs() != null) {
      clockSkewMs = move.getHostTimestampMs() - move.getCubeTimestampMs();
    }
    long at = move.getCubeTimestampMs();
    if (at < shownOnCubeClock()) {
      // Turned before the scramble was up and delivered late: the cube takes it, the clock and the
      // stored solution do not.
      cube.applyMove(move.getFace(), move.isPrime());
      return isCrossBuilt() ? complete() : null;
    }
    if (moves.isEmpty()) {
      firstMoveMs = at;
    }
    moves.add(move);
    lastMoveMs = at;
    cube.applyMove(move.getFace(), move.isPrime());
    return isCrossBuilt() ? complete() : null;
  }

  /**
   * The user says they are finished. Ends the rep on whatever is really there, which for a cross
   * that was built is the same rep {@link #onMove} would have ended and for one that was not is the
   * only way the rep could ever end.
   *
   * @return the rep, or null when there is none running
   */
  public CrossDrillRep declareFinished() {
    return running ? complete() : null;
  }

  /**
   * Turns the cube without timing anything, for the rep that is over: the user is trying the short
   * way they were shown, or seeing what their own extra move did, and the picture has to follow
   * their hands or there is nothing to see. Ignored while a rep is running, which is what
   * {@link #onMove} is for.
   */
  public void explore(CubeMove move) {
    if (!running) {
      cube.applyMove(move.getFace(), move.isPrime());
    }
  }

  /**
   * Puts the cube back to the scramble the rep started from, so the solution can be tried on it.
   *
   * <p>Only between reps, and that is the whole point of the restriction: the cube goes grey on the
   * first turn of a rep so that the cross is built from what was read, and a rewind mid-rep would
   * hand back the look the drill just took away.
   */
  public void resetToStart() {
    if (running) {
      return;
    }
    cube = new CubieCube();
    FaceTurns.apply(cube, currentScramble);
  }

  /** Whether the selected target is present on the drilled face right now. */
  public boolean isCrossBuilt() {
    if (targetEdges == WITH_PAIR) {
      String state = getFacelets();
      Face face = Face.valueOf(getFace());
      return CFOPStepDetector.isCrossDone(state, face) && CFOPStepDetector.slotsDoneCount(state, face) > 0;
    }
    return Integer.bitCount(homeEdges()) >= targetEdges;
  }

  private int homeEdges() {
    int[] cp = new int[8];
    int[] co = new int[8];
    int[] ep = new int[12];
    int[] eo = new int[12];
    cube.toPermutation(cp, co, ep, eo);
    int home = 0;
    for (int slot : crossEdges) {
      if (ep[slot] == slot && eo[slot] == 0) {
        home |= 1 << slot;
      }
    }
    return home;
  }

  /** Other face of each solved edge, independent of the solver's cubie numbering. */
  public List<String> getSolvedSides() {
    int home = homeEdges();
    List<String> sides = new ArrayList<>();
    for (int i = 0; i < CROSS_EDGES.length; i++) {
      if (CROSS_EDGES[i] == crossEdges) {
        continue;
      }
      for (int slot : CROSS_EDGES[i]) {
        if ((home & (1 << slot)) != 0) {
          sides.add(String.valueOf(FACE_ORDER.charAt(i)));
        }
      }
    }
    return sides;
  }

  /**
   * The four edges this cross is made of, by the slot each one belongs in, for a screen that shows
   * those four and greys the rest.
   *
   * <p><b>The pieces, not where they are.</b> Which is a fact about the drawn cube rather than about
   * this class: the player owns one object per piece and moves it to wherever the piece sits, so a
   * mask names pieces and travels with them. Naming the occupied slots instead lights four
   * arbitrary edges, and only looks right on a solved cube, where the two readings agree.
   */
  public int[] getCrossEdges() {
    return crossEdges.clone();
  }

  /** When the scramble went up, said in the clock the moves are stamped on. */
  private long shownOnCubeClock() {
    return shownAtMs - clockSkewMs;
  }

  private CrossDrillRep complete() {
    boolean built = isCrossBuilt();
    // On the cube's clock, not the host's: the turns are stamped on that one, and the offsets the
    // rep is stored with are measured from this.
    long shownAt = shownOnCubeClock();
    long planning = moves.isEmpty() ? 0 : Math.max(0, firstMoveMs - shownAt);
    long execution = moves.isEmpty() ? 0 : Math.max(0, lastMoveMs - firstMoveMs);
    CrossDrillRep rep = new CrossDrillRep(getFace(), currentScramble,
        new ArrayList<CubeMove>(moves), shownAt, planning, execution, halfTurnCount(moves),
        optimalLength, built, planningExpired, targetEdges);
    reps.add(rep);
    running = false;
    shownAtMs = NOT_SHOWN;
    return rep;
  }

  /** The virtual cube as it stands, for drawing. */
  public String getFacelets() {
    return cube.toFaceCube();
  }

  /** What the virtual cube was set up with. */
  public String getCurrentScramble() {
    return currentScramble;
  }

  /** Moves made in the rep so far, in the metric the optimal is measured in. */
  public int getMoveCount() {
    return halfTurnCount(moves);
  }

  /**
   * The moves of the rep as they are counted, for a screen that shows them: the quarter turn pairs
   * the metric folds into one half turn are written as that half turn, so a strip of them can never
   * disagree with the count beside it.
   */
  public List<String> getFoldedMoves() {
    return fold(moves);
  }

  /** Quarter turns in HTM: an identical pair is the one half turn the cube reported as two. */
  private static int halfTurnCount(List<CubeMove> moves) {
    return fold(moves).size();
  }

  /** The turns in notation, an identical consecutive pair written as the half turn it was. */
  private static List<String> fold(List<CubeMove> moves) {
    List<String> folded = new ArrayList<String>();
    for (int i = 0; i < moves.size(); i++) {
      CubeMove move = moves.get(i);
      boolean half = i + 1 < moves.size() && sameTurn(move, moves.get(i + 1));
      if (half) {
        i++;
      }
      folded.add(move.getFace().name() + (half ? "2" : move.isPrime() ? "'" : ""));
    }
    return folded;
  }

  private static boolean sameTurn(CubeMove a, CubeMove b) {
    return a.getFace() == b.getFace() && a.isPrime() == b.isPrime();
  }

  /** Whether a scramble is in front of the user, waiting to be turned or already being turned. */
  public boolean isRunning() {
    return running;
  }

  public List<CrossDrillRep> getReps() {
    return Collections.unmodifiableList(reps);
  }

  public boolean isFinished() {
    return reps.size() >= spec.getReps();
  }
}
