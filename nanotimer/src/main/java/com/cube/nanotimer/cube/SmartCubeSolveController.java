package com.cube.nanotimer.cube;

import android.os.Handler;
import android.os.Looper;
import com.cube.nanotimer.Options;
import com.cube.nanotimer.smartcube.cube.StopPenalty;
import com.cube.nanotimer.smartcube.cube.StopSettle;
import com.cube.nanotimer.smartcube.model.CubeConnection;
import com.cube.nanotimer.smartcube.model.CubeConnectionListener;
import com.cube.nanotimer.smartcube.model.CubeMove;
import com.cube.nanotimer.smartcube.model.CubeMoveListener;
import com.cube.nanotimer.smartcube.model.CubeRotation;
import com.cube.nanotimer.smartcube.model.CubeState;
import com.cube.nanotimer.smartcube.model.CubeStateListener;
import com.cube.nanotimer.smartcube.step.SolveAnalyzer;
import com.cube.nanotimer.smartcube.step.StepTime;
import com.cube.nanotimer.vo.BlindMethod;
import com.cube.nanotimer.vo.CubeMethod;
import com.cube.nanotimer.vo.CubeType;
import com.cube.nanotimer.vo.SolveType;
import java.util.Collections;
import java.util.List;

/**
 * Owns the whole cube-driven solve lifecycle, isolated from the timer screen:
 *
 * <pre>
 *   INACTIVE / NEEDS_SOLVE / FOLLOWING --(scramble complete)--> ARMED
 *   ARMED --(first solve move)--> onCubeAutoStart() --> RUNNING
 *   RUNNING --(cube solved)--> onCubeAutoStop()
 * </pre>
 *
 * The timer screen only sets the scramble, forwards timer start/stop, and re-renders the
 * scramble from the getters whenever {@link Listener#onScrambleFollowChanged()} fires. Tap
 * start/stop keeps working at every point.
 */
public class SmartCubeSolveController
    implements CubeStateListener, CubeMoveListener, ScrambleFollowProgress {

  /** What the timer screen should show for the scramble. */
  public enum FollowMode { INACTIVE, NEEDS_SOLVE, FOLLOWING, SOLVING }

  public interface Listener {
    void onCubeAutoStart();

    void onCubeAutoStop();

    void onScrambleFollowChanged();
  }

  private enum Phase { INACTIVE, NEEDS_SOLVE, FOLLOWING, ARMED, RUNNING }

  /** How far past the last move the moves wait for the gyro: a settled reading, plus a sample period
   * for it to arrive. A solve ending on a slice has none yet when the cube reports it solved. */
  private static final long GYRO_CATCHUP_MS = SliceSpinDetector.SETTLE_MS + 50;

  private final Listener listener;
  private final CubeConnectionListener connectionListener = this::onConnection;
  private MethodAnalyzers analyzers = new MethodAnalyzers(CubeMethod.CFOP); // replaced by the solve type's own at the first setScramble
  // Taken once per gyro session and owned by the manager, so a solve does not re-take it.
  private final GyroReference gyroReference = SmartCubeManager.INSTANCE.getGyroReference();
  private final RotationTracker rotationTracker = new RotationTracker(gyroReference);
  private final SliceSpinDetector sliceSpins = new SliceSpinDetector();
  private final Handler mainHandler = new Handler(Looper.getMainLooper());
  // The window the cube has after a tap to finish the solve it was stopped in.
  private final StopSettle settle = new StopSettle();
  private final Runnable handover = this::recordMoves;

  private CubeConnection connection;
  private List<StepTime> stepTimes = Collections.emptyList();
  private CubeMethod method; // which one the solve just finished fitted, null for none
  private CubeMethod expectedMethod; // what the solve type says its solves are, and the only one read
  private SolveType solveType; // null until the first scramble
  private Integer stoppedStep;
  private String solveMoves = "";
  private String gyroTrack; // the solve's small physical rotations, null without a gyro to read them
  private String[] scramble;
  private CubeType cubeType; // the puzzle being solved: a cube drives the solve only if it is one
  private boolean followable; // scramble-follow + auto-start apply (default scramble)
  private boolean blind; // the solve type memorises first: neither end of the solve is the cube's
  private boolean endsSolved; // the solve is meant to finish solved, so its stop is worth judging
  private ScrambleFollower follower;
  private Phase phase = Phase.INACTIVE;
  private boolean sawUnsolved;
  private boolean analyzing;
  private CubeRotation pickup; // the grip the running solve was picked up in, once it is known
  private boolean pickupRead; // whether the reading before its first move has been asked for
  private CubeRotation usedPickup; // the grip the analysis actually ran on, settled reading or fallback
  private long timerStartMs; // when the tap started the solve, on the cube's (host-fitted) clock
  private long lastSolveMoveHostMs; // host clock at the solve's latest move, 0 before the first
  private Runnable pendingRecord; // set while the stopped solve is still waiting on the cube
  // The last state the callbacks delivered, in step with the moves; the manager's runs ahead of them.
  private CubeState deliveredState;

  public SmartCubeSolveController(Listener listener) {
    this.listener = listener;
  }

  public void start() {
    SmartCubeManager.INSTANCE.addStateListener(this);
    SmartCubeManager.INSTANCE.addMoveListener(this);
    SmartCubeManager.INSTANCE.addConnectionListener(connectionListener);
  }

  public void stop() {
    recordMoves(); // the screen is going away: hand the solve over now rather than lose it
    SmartCubeManager.INSTANCE.setSolving(false);
    SmartCubeManager.INSTANCE.removeStateListener(this);
    SmartCubeManager.INSTANCE.removeMoveListener(this);
    SmartCubeManager.INSTANCE.removeConnectionListener(connectionListener);
  }

  /**
   * @param cubeType the puzzle being solved, which a connected cube of that kind may auto-stop
   * @param followable true when the scramble can be followed + auto-started (full scramble)
   * @param blind true when the solve type is a blindfolded one, which turns both automatic ends of
   *     the solve off (see {@link #onTimerStarted()})
   * @param endsSolved true when the solve is meant to finish on a solved cube, which is what makes
   *     an unsolved stop worth judging. A practice state (a cross, an F2L case) ends unsolved by
   *     design, so its stop earns nothing and waits for nothing; its late moves are still the
   *     solve's, which is the other half of {@link StopSettle}.
   * @param expectedMethod the method the solve type is read as, already resolved against the
   *     preferred one. The solve is read as that method or as none: it is what the type says its
   *     solves are, not a guess to be overruled by whatever else the moves happen to fit.
   * @param solveType the solve type, whose blind method is asked at each tap rather than here: the
   *     blind setup prompt can change it between the scramble and the solve
   */
  public void setScramble(String[] scramble, CubeType cubeType, boolean followable, boolean blind,
      boolean endsSolved, CubeMethod expectedMethod, SolveType solveType) {
    this.scramble = scramble;
    this.cubeType = cubeType;
    this.followable = followable;
    this.blind = blind;
    this.endsSolved = endsSolved;
    this.solveType = solveType;
    if (expectedMethod != this.expectedMethod) {
      this.expectedMethod = expectedMethod;
      analyzers = new MethodAnalyzers(expectedMethod); // another method is read by another detector
    }
    applyScramble();
  }

  /**
   * A blind solve is timed by the taps at both ends and by nothing else.
   *
   * <p><b>Not auto-started</b>, because the tap opens the memorisation and the first move is the
   * end of it, not the beginning of the solve — starting there would swallow the memo whole.
   *
   * <p><b>Not auto-stopped</b>, because the solver cannot see that the cube came out solved. They
   * may well turn on past it, thinking an orientation is still out; and the time that counts is the
   * one they stop, after the blindfold is off. Stopping at the solved state would quietly record a
   * time nobody achieved.
   */
  public void onTimerStarted() {
    timerStartMs = System.currentTimeMillis(); // the cube's stamps are fitted to this same clock
    SmartCubeManager.INSTANCE.setSolving(true); // no gyro reconnect under a running solve
    usedPickup = null; // whatever the last solve was read through is not this one's
    recordMoves(); // this solve's moves would land in the trackers the previous one still reads
    if (isCubeDriven()) {
      phase = Phase.RUNNING;
      sawUnsolved = false;
      pickup = null; // this solve reads its own grip, at its own first move
      pickupRead = false;
      if (blind) {
        beginAnalysis(timerStartMs); // the memo starts here, with the cube untouched
      }
      notifyChanged(); // swap the scramble for the "solving" state
    } else {
      phase = Phase.INACTIVE;
    }
  }

  /**
   * Ends the solve and hands it over through {@code onRecorded}, which runs a moment after this
   * returns: the solve waits on the gyro (see {@link #GYRO_CATCHUP_MS}) and on whatever the cube
   * still has to say about its own end (see {@link StopSettle}). It always runs, and always on the
   * main thread.
   */
  public void onTimerStopped(Runnable onRecorded) {
    // A solve the cube drove has a breakdown as far as its milestones went, whether or not it
    // reached solved — a botched PLL is exactly the solve worth looking at. What still earns none is
    // a method the milestones never fitted, or a prefix too short to tell the methods apart.
    boolean cubeDrove = analyzing;
    SmartCubeManager.INSTANCE.setSolving(false);
    // Judged from the state at the tap rather than the one at the handover, which is late enough
    // for the cube to have been put down and picked up again. A solve is judged on the state it was
    // stopped in, and the window only ever takes that verdict back down (see StopSettle).
    //
    // A cube that dropped mid-solve leaves its last state behind it, and that state is not the one
    // the solve ended in: a solve nothing was watching the end of is judged by nothing.
    boolean readable = cubeDrove && isCubeDriven();
    // The reading is taken whether or not this solve is judged on it: an unjudged practice state
    // still has a last move that can be late, and the window is what waits for it.
    // The setting is read at the stop, not with the scramble: one changed in between must count.
    settle.onStop(readable ? penaltyOf(SmartCubeManager.INSTANCE.getCurrentState())
        : StopPenalty.none(), endsSolved && Options.INSTANCE.isSmartCubeAutoPenalty(),
        System.currentTimeMillis());
    phase = Phase.INACTIVE; // the next setScramble (after a new scramble) re-activates follow
    if (!cubeDrove) {
      method = null;
      stepTimes = Collections.emptyList();
      stoppedStep = null;
      solveMoves = "";
      gyroTrack = null;
      onRecorded.run();
      return;
    }
    pendingRecord = onRecorded;
    scheduleHandover();
  }

  /**
   * Arms the handover for the latest of what the stopped solve is still owed, and re-arms it
   * whenever that changes: a move landing after the tap brings its own gyro catch-up with it, and a
   * cube reporting itself solved takes the rest of the wait away.
   */
  private void scheduleHandover() {
    if (pendingRecord == null) {
      return;
    }
    long readyAtMs =
        Math.max(lastSolveMoveHostMs + GYRO_CATCHUP_MS, settle.getVerdictOpenUntilMs());
    mainHandler.removeCallbacks(handover);
    mainHandler.postDelayed(handover, Math.max(0, readyAtMs - System.currentTimeMillis()));
  }

  /** Reads the solve's moves off the trackers and hands it over. Runs once per stop, whoever calls. */
  private void recordMoves() {
    if (pendingRecord == null) {
      return;
    }
    Runnable onRecorded = pendingRecord;
    pendingRecord = null;
    mainHandler.removeCallbacks(handover);
    settle.close();
    analyzing = false; // the solve is over: no later state may still reach the analyzers
    // Resolved here rather than at the tap, so the moves that landed after it are read too. Taken
    // at the tap, a solve whose last algorithm was still in flight was called abandoned.
    // A 2x2x2 is read for its moves alone: what its missing edges would say fits no method.
    method = isTwoByTwo() ? null : analyzers.resolve();
    SolveAnalyzer analyzer = method == null ? null : analyzers.get(method);
    stepTimes = analyzer == null ? Collections.<StepTime>emptyList() : analyzer.getStepTimes();
    stoppedStep = analyzer == null ? null : analyzer.getStoppedStep();
    long solveStartMs = analyzers.moves().getSolveStartMs();
    List<CubeMove> moves = analyzers.moves().getMoves();
    long gyroOffsetMs = GyroClock.offsetMs(moves);
    // The moves need no method: an unrecognised solve still has a solution worth keeping.
    solveMoves = SolveMovesFormat.format(moves,
        rotationTracker.getRotations(sliceSpins.coreSpins(
            moveMs -> SmartCubeManager.INSTANCE.getOrientationAt(moveMs + gyroOffsetMs))),
        solveStartMs, gripToStore());
    // The same window the moves cover, read off the buffer the gyro has been filling all along —
    // no sampling of our own during the solve, so recording costs nothing until it is over.
    gyroTrack = GyroTrackFormat.format(
        SmartCubeManager.INSTANCE.getOrientationsBetween(
            solveStartMs + gyroOffsetMs, lastSolveMoveHostMs + GYRO_CATCHUP_MS),
        gyroReference.get(), solveStartMs, gyroOffsetMs);
    onRecorded.run();
  }

  /**
   * The grip the stored stream carries: the one the analysis actually named the solve through, so
   * reading it back gives the same names. A blind solve's is settled by the pieces it shot from, or
   * by the orientation its solver declares where they leave more than one; anything else keeps the
   * gyro's.
   */
  private String gripToStore() {
    CubeRotation settled = analyzers.getPickupRotation();
    if (settled != null) {
      return settled.getNotation();
    }
    return usedPickup == null ? null : usedPickup.getNotation();
  }

  /**
   * What the state the solve just finished was stopped in earned it. Never null, and always none
   * for a solve that is not judged on it: the reading is taken for the window's sake either way, and
   * a caller should not have to know which solves it means anything for.
   */
  public StopPenalty getStopPenalty() {
    return endsSolved ? settle.getPenalty() : StopPenalty.none();
  }

  /** The method the solve just finished was solved with, null when its milestones fitted none. */
  public CubeMethod getMethod() {
    return method;
  }

  /** The breakdown of the solve just finished, as far as it got. Empty unless the cube drove it and
   * its milestones fitted a method. */
  public List<StepTime> getStepTimes() {
    return stepTimes;
  }

  /** The step the solve just finished stopped in, null when the cube saw it through to solved. */
  public Integer getStoppedStep() {
    return stoppedStep;
  }

  /** The moves of the solve just finished, stored form. Empty unless the cube drove it. */
  public String getSolveMoves() {
    return solveMoves;
  }

  /**
   * The gyro track of the solve just finished, stored form, or null where there is none — a cube
   * with no gyro (every GAN Gen3, and not every other GAN has one), or a solve the cube did not
   * drive. The moves stand without it: it is what the discrete rotation tokens leave out.
   */
  public String getGyroTrack() {
    return gyroTrack;
  }

  /** True when the cube would drive a solve now: one of the puzzle being solved is connected. */
  public boolean isCubeDriven() {
    return SmartCubeManager.INSTANCE.isConnectedFor(cubeType);
  }

  private boolean isTwoByTwo() {
    return cubeType == CubeType.TWO_BY_TWO;
  }

  private StopPenalty penaltyOf(CubeState state) {
    return StopPenalty.of(state, SmartCubeManager.sizeOf(cubeType));
  }

  public FollowMode getFollowMode() {
    switch (phase) {
      case NEEDS_SOLVE:
        return FollowMode.NEEDS_SOLVE;
      case FOLLOWING:
      case ARMED:
        return FollowMode.FOLLOWING;
      case RUNNING:
        return FollowMode.SOLVING;
      default:
        return FollowMode.INACTIVE;
    }
  }

  public int getDoneCount() {
    if (follower == null) {
      return 0;
    }
    return phase == Phase.ARMED ? follower.getMoveCount() : follower.getDoneCount();
  }

  public boolean isWrong() {
    return follower != null && follower.isWrong();
  }

  /** See {@link ScrambleFollower#getHalfTurnLeft}. */
  public int getHalfTurnLeft() {
    return follower == null || phase == Phase.ARMED ? 0 : follower.getHalfTurnLeft();
  }

  /** True once the whole scramble has been followed and the timer is armed. */
  public boolean isReadyToSolve() {
    return phase == Phase.ARMED;
  }

  /**
   * Whether the cube is carrying an attempt: from the <b>first scramble move applied to it</b> until
   * the solve ends. Through that window what the cube shows <em>is</em> the attempt — the scramble
   * being built, then the solve coming apart — which is why a blind solve type hides the live mirror
   * on it. Deliberately not the whole of {@code FOLLOWING}: that begins with the cube still solved,
   * and there is nothing to give away yet.
   */
  public boolean isAttemptUnderway() {
    switch (phase) {
      case FOLLOWING:
        return follower != null && follower.getDoneCount() > 0;
      case ARMED:
      case RUNNING:
        return true;
      default:
        return false;
    }
  }

  /** Notation to execute to undo the wrong moves, e.g. "U' R2". Empty when on track. */
  public String getReverseMoves() {
    return follower == null ? "" : follower.getReverseMoves();
  }

  /**
   * Only a real change restarts the follow. Re-subscribing (the screen coming back from the
   * background) replays the connection we already had, and rebuilding on that would drop a scramble
   * the user is halfway through; the state replayed on re-subscribe reconciles the progress instead.
   */
  private void onConnection(CubeConnection connection) {
    if (connection != this.connection) {
      this.connection = connection;
      deliveredState = null; // another connection's state says nothing about this one
      reevaluate();
    }
  }

  private void reevaluate() {
    if (phase != Phase.RUNNING && phase != Phase.ARMED) {
      applyScramble();
    }
  }

  private void applyScramble() {
    recordMoves(); // the resets below are what a solve still waiting on the gyro reads
    follower = null;
    analyzing = false;
    rotationTracker.reset();
    // ⚠️ The reference is deliberately NOT restarted here. A new scramble used to re-anchor at its
    // own first move, which swung the cube on screen by however differently it was being held from
    // the grip the last solve ended in. Uprighting settles the up face from gravity anyway, so a
    // fresh reading only re-picks the yaw — and yaw holds for a whole session.
    sliceSpins.reset();
    pickup = null;
    pickupRead = false;
    lastSolveMoveHostMs = 0;
    if (!followable || scramble == null || !isCubeDriven()) {
      phase = Phase.INACTIVE;
      notifyChanged();
      return;
    }
    try {
      follower = isTwoByTwo()
          ? ScrambleFollower.ofTwoByTwo(scramble) : new ScrambleFollower(scramble);
    } catch (RuntimeException e) {
      follower = null;
      phase = Phase.INACTIVE;
      notifyChanged();
      return;
    }
    // The delivered state, not the manager's: moves still queued behind it then reach the follower.
    CubeState state = deliveredState != null ? deliveredState
        : SmartCubeManager.INSTANCE.getCurrentState();
    if (!followFrom(state)) {
      phase = Phase.NEEDS_SOLVE;
    }
    notifyChanged();
  }

  /**
   * Follows from {@code state} if it is on the scramble's path. Not only solved: a turn made before
   * the scramble was up, or a solved state the cube never reported alone, would strand the follow.
   */
  private boolean followFrom(CubeState state) {
    if (state == null || !follower.startAt(state)) {
      return false;
    }
    phase = follower.isComplete() && follower.getMoveCount() > 0 ? Phase.ARMED : Phase.FOLLOWING;
    return true;
  }

  @Override
  public void onState(CubeState state) {
    deliveredState = state;
    long nowMs = System.currentTimeMillis();
    // Past the window the cube is being handled, and a state from there would let the detectors
    // mark milestones the solve itself never reached.
    if (analyzing && (pendingRecord == null || settle.acceptsReading(nowMs))) {
      analyzers.onState(state);
    }
    if (pendingRecord != null && settle.onState(penaltyOf(state), nowMs)) {
      scheduleHandover(); // a softer verdict shortens what is left to wait for
    }
    switch (phase) {
      case RUNNING:
        if (!state.isSolved()) {
          sawUnsolved = true;
        } else if (sawUnsolved && stopsItself()) {
          phase = Phase.INACTIVE;
          listener.onCubeAutoStop();
        }
        break;
      case NEEDS_SOLVE:
        if (followFrom(state)) {
          notifyChanged();
        }
        break;
      case FOLLOWING:
        if (follower.onState(state)) { // reconcile only; moves drive the follow
          if (follower.isLost()) {
            phase = Phase.NEEDS_SOLVE; // the cube is somewhere we cannot place: ask for a solved one
          } else if (follower.isComplete()) {
            phase = Phase.ARMED;
          }
          notifyChanged();
        }
        break;
      default:
        break;
    }
  }

  // Asked here and not at the timer: a solve nothing stops stays RUNNING, so its later moves still
  // reach the analyzers. A blind one is stopped by its solver; the setting says so for the rest.
  private boolean stopsItself() {
    return !blind && Options.INSTANCE.isSmartCubeAutoStop();
  }

  @Override
  public void onMove(CubeMove move) {
    if (!gyroReference.isSet()) {
      // The connection takes the reference, but a cube's gyro stream can start later than the two
      // seconds it waits. Turning one proves there is a cube in a hand, so ask again.
      SmartCubeManager.INSTANCE.anchorGyroIfUnset();
    }
    // The moves that finish a solve can reach us after the tap that ended it. Inside the settle
    // window they are still that solve's: dropping them left the stored stream a few moves short of
    // the end, which the breakdown then read as a solve given up on.
    if (pendingRecord != null && settle.acceptsReading(System.currentTimeMillis())) {
      trackOrientation(move);
      readPickup(); // the same refresh a running solve does: the tracker has just moved on
      analyzers.onMove(move);
      scheduleHandover(); // the move brings its own gyro catch-up with it
      return;
    }
    switch (phase) {
      case FOLLOWING:
        boolean changed = follower.onMove(move);
        if (follower.isComplete()) {
          phase = Phase.ARMED;
          changed = true;
        }
        if (changed) {
          notifyChanged();
        }
        break;
      case ARMED:
        if (blind) {
          break; // only the tap starts a blind solve: a turn before it opens nothing
        }
        // Stays ARMED if the timer refused to start, so later moves must not re-anchor the analyzer.
        trackOrientation(move);
        if (analyzing) {
          analyzers.onMove(move);
        } else {
          beginAnalysis(move); // the delivered state is still the scrambled one: its state comes next
        }
        listener.onCubeAutoStart(); // scramble is done; any move starts the solve
        break;
      case RUNNING:
        trackOrientation(move);
        readPickup();
        if (analyzing) {
          analyzers.onMove(move);
        } else if (!blind) {
          beginAnalysis(move); // tap-started solve: the first move opens the breakdown
        }
        // A blind solve that could not anchor at the tap gets no breakdown rather than one anchored
        // at the first move, which would report a memo of zero it never had.
        break;
      default:
        break;
    }
  }

  /**
   * The grip the solve was picked up in, read across everything <b>before</b> its first move and
   * then left alone. It is stored with the moves, so they replay in the orientation they were made
   * in.
   *
   * <p>A blind solve is not named through it: the reading is a coin flip over a memorisation that
   * does not hold still, so its targets are spelled in the orientation its solver declares and in
   * the pieces it shot from. See {@code BlindFrame}.
   *
   * <p>Every reading at a move has the solve's own slices in it — a slice carries the core, and the
   * gyro and the face labels with it — while the names are spelled off states carried back to the
   * frame the solve started in. So a solve opening on a slice spelled every target a quarter turn
   * out, and re-asking each move moved the spelling mid-solve. Before the first move nothing has
   * turned, so the core has not spun and the whole stretch is of one grip.
   *
   * <p>Read from all of it rather than from one reading in it: a blind memorisation is half a minute
   * of holding the cube and peeking at it, and the instant before the first move is the worst of it,
   * with the hands settling back onto the cube. One reading there named a whole solve through the
   * scramble's grip. Falls back on the frame at the first move where the gyro said nothing earlier.
   */
  private void readPickup() {
    if (pickup != null) {
      return;
    }
    if (!pickupRead) {
      pickupRead = true;
      // Both bounds on the host clock, the one the readings are filed under. The move's own is the
      // cube's, fitted to host time only within a couple of seconds, so asking the history with it
      // silently answers from the wrong moment rather than not at all.
      pickup = gyroReference.frameOver(
          SmartCubeManager.INSTANCE.getOrientationsBetween(timerStartMs, lastSolveMoveHostMs),
          lastSolveMoveHostMs);
    }
    // Kept as the grip the analysis actually ran on, fallback included, since that is the one the
    // stored moves have to be read back through for the names to come out the same.
    usedPickup = pickup != null ? pickup
        : rotationTracker.getPickupRotation(sliceSpins.possiblePairs());
  }

  /** Both readers of the gyro: the frame the solve is turned in, and the slices it is turned with. */
  private void trackOrientation(CubeMove move) {
    rotationTracker.onMove(SmartCubeManager.INSTANCE.getOrientation(), move.getCubeTimestampMs());
    sliceSpins.onMove(move);
    // Host time, not the move's own: the gyro samples are filed under the host clock, and the cube's
    // is only fitted to it, re-anchoring at a 2 s error — too coarse to time a 250 ms wait on.
    lastSolveMoveHostMs = System.currentTimeMillis();
  }

  // Anchors on the delivered state: the manager's already holds the opening move, so a PLL opened
  // with R started from a broken cross and drew cross, F2L and OLL as solved during the solve.
  private void beginAnalysis(long startTimestampMs) {
    CubeState state = deliveredState != null ? deliveredState
        : SmartCubeManager.INSTANCE.getCurrentState();
    if (state == null) {
      return;
    }
    // Asked here, at every solve, rather than once with the scramble: a solver who has only just
    // been asked how and what they shoot from, or who has changed it, is answered on the
    // very next solve and not on the one after it.
    BlindMethod blindMethod = solveType == null ? BlindMethod.THREE_STYLE
        : SolveTypeMethod.blindMethodOf(solveType);
    analyzers.setBlindMethod(blindMethod);
    analyzers.setBlindBuffers(Options.INSTANCE.getBlindEdgeBuffer(blindMethod),
        Options.INSTANCE.getBlindCornerBuffer(blindMethod));
    analyzers.setPickupRotation(declaredGrip());
    analyzers.start(state, startTimestampMs);
    analyzing = true;
  }

  /**
   * The orientation the solver declares they hold the cube in blindfolded, as the frame a blind
   * solve is named through wherever the pieces it shot from leave more than one way to hold it.
   * Read at every solve, so a solver who has just declared one is answered on the very next.
   */
  private static CubeRotation declaredGrip() {
    CubeRotation declared = CubeRotation.holding(
        Options.INSTANCE.getBlindUpFace().charAt(0), Options.INSTANCE.getBlindFrontFace().charAt(0));
    // Null only for a pair naming one axis twice, which no picker can produce: read as square on.
    return declared == null ? CubeRotation.byNotation("") : declared;
  }

  private void beginAnalysis(CubeMove move) {
    beginAnalysis(move.getCubeTimestampMs());
    if (analyzing) {
      analyzers.onMove(move);
    }
  }


  private void notifyChanged() {
    listener.onScrambleFollowChanged();
  }
}
