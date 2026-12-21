package com.cube.nanotimer.cube;

import com.cube.nanotimer.smartcube.model.CubeOrientation;
import com.cube.nanotimer.smartcube.model.CubeRotation;
import com.cube.nanotimer.smartcube.model.OrientationHistory;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The grip every frame of a solve is measured from, and the starting point for the live mirror:
 * one uprighted reading, taken once per gyro session and held for the whole of it.
 *
 * <p>Owned by {@link SmartCubeManager}, which takes it, and shared by everything that reads the
 * gyro: {@link RotationTracker} resolves its frames against it, {@link YawSquarer} adjusts it for display,
 * and the stored gyro track is written beside it. One holder rather than one per reader.
 *
 * <p>⚠️ <b>It used to be re-taken at the first move of every scramble, and that is the fault this
 * replaced.</b> Uprighting already settles the up face from gravity, so a fresh reading adds
 * nothing but the yaw. What re-taking it did add was a jump: the grip you finish a solve in is
 * not the grip you start scrambling in, and at that first move the cube on screen swung by the
 * difference. Taken once, there is nothing to swing.
 *
 * <p>The anchor fixes the <em>offset</em> — where front is. It does not fix drift, which is why the
 * track is stored raw beside the reference rather than composed with it — see
 * {@link GyroTrackFormat}.
 *
 * <p>⚠️ <b>Only the yaw is the anchor's to give.</b> The fusion is gravity-referenced, so which
 * face is up is absolute and cannot drift; yaw is arbitrary per gyro session and can. Holding the
 * whole grip made whatever face was up when it was taken read as the top of the cube, so a solver
 * who connected with yellow up, or whose cube dropped and reconnected while it sat on the table,
 * was drawn yellow down for the rest of the session. See {@link CubeRotation#yawOnly}.
 */
public final class GyroReference {

  /** How long before the first move the grip is read over. Why two seconds: {@link #frameOver}. */
  private static final long GRIP_WINDOW_MS = 2000;

  // Volatile because the live mirror's page polls it from the WebView's own thread, while the
  // manager anchors it on the main one.
  private volatile CubeOrientation reference;

  /**
   * The grip to measure from, <b>reduced to its yaw</b>, replacing whatever stood before. Deliberately overwrites: it is taken
   * at moments that mean it — a fresh connection, or the solver saying so — rather than fed
   * speculatively, so the newest answer is the right one. A reading that is not there anchors
   * nothing, and leaves the previous grip standing.
   *
   * <p>With a side face up, front is whichever face the smallest tilt from white up and green front
   * leaves there. Yellow up has no smallest tilt, so it is taken as held with green in front.
   */
  public void anchor(CubeOrientation reading) {
    if (reading == null) {
      return;
    }
    CubeOrientation upright = CubeRotation.upright(reading);
    // Yellow up is a half turn about a horizontal axis, so it has no yaw to keep: front is declared.
    if (CubeRotation.upFace(reading) == 'D' && anchorHolding(upright, YELLOW_UP_GREEN_FRONT)) {
      return;
    }
    reference = CubeRotation.yawOnly(upright);
  }

  private static final CubeRotation YELLOW_UP_GREEN_FRONT = CubeRotation.holding('D', 'F');

  /**
   * The reference that reads {@code reading} as {@code grip} exactly, for a solver saying how they
   * hold the cube. Unlike {@link #anchor} this fixes the yaw however far it has drifted, past 45°
   * included: the declared front settles which quarter, and the reading gives the rest.
   *
   * @return false, anchoring nothing, when gravity puts another face on top than {@code grip} does
   */
  public boolean anchorHolding(CubeOrientation reading, CubeRotation grip) {
    if (reading == null || grip == null) {
      return false;
    }
    // Searched rather than solved, so it holds whatever the frame conventions: a whole-degree
    // sweep, then narrowed to a hundredth. Raw, not uprighted: a tilt adds error at every yaw alike.
    double best = 0;
    double bestError = Double.MAX_VALUE;
    for (double step = 1; step >= 0.01; step /= 10) {
      double from = step == 1 ? -180 : best - 10 * step;
      double to = step == 1 ? 180 : best + 10 * step;
      for (double yaw = from; yaw <= to; yaw += step) {
        double error = drawnError(yaw, reading, grip);
        if (error < bestError) {
          bestError = error;
          best = yaw;
        }
      }
    }
    if (bestError > HOLDING_TOLERANCE_DEGREES) {
      return false;
    }
    reference = aboutVertical(best);
    return true;
  }

  /** Past this, no yaw draws the reading as the grip: another face is on top, not a hand's tilt. */
  private static final double HOLDING_TOLERANCE_DEGREES = 40;

  private static double drawnError(double yaw, CubeOrientation reading, CubeRotation grip) {
    return CubeRotation.continuousFrame(aboutVertical(yaw), reading)
        .angleToDegrees(grip.quaternion());
  }

  /** A turn about the gyro's vertical, its z axis. */
  private static CubeOrientation aboutVertical(double degrees) {
    double half = Math.toRadians(degrees) / 2;
    return new CubeOrientation(Math.cos(half), 0, 0, Math.sin(half));
  }

  /** Forget it: the gyro zero it was measured against went with the connection. */
  public void restart() {
    reference = null;
  }

  public boolean isSet() {
    return reference != null;
  }

  /** The reference itself, for storing beside a track. Null until a session has anchored one. */
  public CubeOrientation get() {
    return reference;
  }

  /** The frame a reading was taken in: the delta from the reference, snapped to the nearest of 24. */
  public CubeRotation frameOf(CubeOrientation reading) {
    return reference == null || reading == null ? null : frameOf(reference, reading);
  }

  /** As above, from a reference kept from when the reading was taken. */
  static CubeRotation frameOf(CubeOrientation reference, CubeOrientation reading) {
    return CubeRotation.closest(reference.deltaTo(CubeRotation.upright(reading)));
  }

  /**
   * As above, for a cube last known to stand in {@code held}: a tilt no longer flips which face is
   * up, only a turn well past it does.
   */
  static CubeRotation frameOf(CubeOrientation reference, CubeOrientation reading,
      CubeRotation held) {
    char up = CubeRotation.upFace(reading, held.faceAt('U'));
    return CubeRotation.closest(reference.deltaTo(CubeRotation.upright(reading, up)));
  }

  /**
   * The frame a stretch of readings agrees on, or null where none of them gave one. A grip held for
   * seconds is a hundred readings, and any single one can be caught mid-tilt and snapped to a
   * neighbouring frame — which is how a blind solve turned red in front came to be named through the
   * scramble's own grip, off one reading taken while the hands were still settling.
   *
   * <p>Weighted by <b>how long each reading stands</b>, not by how many there are: readings pile up
   * while the cube is being turned, so counting them lets a peek outvote the grip it is turned back
   * to. Measured over one blind memorisation, counting made the solving grip 39% of the window and
   * timing made it 47%.
   *
   * <p>⚠️ <b>Read over the last {@link #GRIP_WINDOW_MS} of the stretch, not all of it.</b> A blind
   * memorisation is spent peeking, and a solver peeks in long blocks and passes back through their
   * grip in short hops between them — so the pose held longest over a whole memorisation is the one
   * they <em>inspect</em> in, not the one they solve in. Measured on the memorisation that forced
   * this: the peek took 36% of the 40 seconds and the grip 27%, and every target of the solve came
   * out a quarter turn from where the solver held the cube. What they settle into before the first
   * move is the grip, and two seconds of it is long enough that one settling reading cannot carry
   * it and short enough that a peek cannot.
   *
   * @param untilMs when the stretch ends, so the last reading is worth the time it actually stood
   */
  public CubeRotation frameOver(List<OrientationHistory.Sample> readings, long untilMs) {
    return frameOver(reference, readings, untilMs);
  }

  static CubeRotation frameOver(CubeOrientation reference, List<OrientationHistory.Sample> readings,
      long untilMs) {
    if (reference == null) {
      return null;
    }
    CubeRotation settled = mostHeldOver(reference, readings, untilMs - GRIP_WINDOW_MS, untilMs);
    // A gyro silent through the window says nothing about the grip; the stretch before it may.
    return settled != null ? settled : mostHeldOver(reference, readings, Long.MIN_VALUE, untilMs);
  }

  /**
   * The frame held longest between two moments. A reading stands until the next one, so one taken
   * before the window still counts for the part of it that falls inside — a grip held without a
   * fresh reading is held all the same.
   */
  private static CubeRotation mostHeldOver(CubeOrientation reference,
      List<OrientationHistory.Sample> readings, long fromMs, long untilMs) {
    Map<String, Long> held = new HashMap<String, Long>();
    CubeRotation best = null;
    long bestMs = -1;
    for (int i = 0; i < readings.size(); i++) {
      long stands = Math.max(readings.get(i).getTimestampMs(), fromMs);
      long until = Math.min(
          i + 1 < readings.size() ? readings.get(i + 1).getTimestampMs() : untilMs, untilMs);
      CubeRotation frame = until <= stands ? null : frameOf(reference, readings.get(i).getOrientation());
      if (frame == null) {
        continue;
      }
      Long seen = held.get(frame.getNotation());
      long ms = (seen == null ? 0 : seen) + until - stands;
      held.put(frame.getNotation(), ms);
      if (ms >= bestMs) { // ties to the later reading, the nearer to what the frame is wanted for
        best = frame;
        bestMs = ms;
      }
    }
    return best;
  }
}
