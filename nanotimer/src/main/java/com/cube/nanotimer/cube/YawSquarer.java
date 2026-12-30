package com.cube.nanotimer.cube;

import com.cube.nanotimer.smartcube.model.CubeOrientation;
import com.cube.nanotimer.smartcube.model.CubeRotation;
import com.cube.nanotimer.smartcube.model.OrientationHistory;
import java.util.ArrayList;
import java.util.List;

/**
 * The connection's estimate of yaw drift, for the live mirror only. A pause can be a long look
 * round the back of a case. Instead, look for a grip the hands repeatedly turn in. Two separate
 * bursts must agree, and each can move the display only a few degrees.
 *
 * <p>Measure against the original anchor every time. Squaring a single 9° peek used to put a
 * subsequent -2° grip outside the 10° correction limit. The agreement test here compares
 * observations with one another, not with the last correction. Near half way between two fronts
 * we cannot choose the right quarter; that is still a job for Straighten.
 *
 * <p>Fed on the main thread, independently of whether a WebView is drawing. Only the resulting
 * reference crosses to the renderer. The reference stored with a solve never changes here.
 */
final class YawSquarer {
  interface History {
    List<OrientationHistory.Sample> between(long fromMs, long toMs);
  }

  private static final long WINDOW_MS = 1000;
  private static final long NEAR_TURN_MS = 180;
  private static final long AGREEMENT_MS = 15_000;
  private static final double MAX_TILT = 25;
  private static final double MIN_CONCENTRATION = 0.8;
  private static final double AGREEMENT_DEGREES = 10;
  private static final double MAX_UNAMBIGUOUS = 36;
  private static final double MAX_STEP = 6;

  private final History history;
  private final List<Long> turns = new ArrayList<>();
  private CubeOrientation anchor;
  private volatile CubeOrientation display;
  private double correction;
  private Double previous;
  private long previousMs;
  private long lastHostMs;
  private boolean suspended;

  YawSquarer(History history) {
    this.history = history;
  }

  void reset(CubeOrientation reference, long nowMs) {
    discardObservations(nowMs);
    correction = 0;
    anchor = reference;
    display = reference;
  }

  void setSuspended(boolean suspended, long nowMs) {
    if (this.suspended == suspended) {
      return;
    }
    this.suspended = suspended;
    discardObservations(nowMs);
  }

  private void discardObservations(long nowMs) {
    turns.clear();
    previous = null;
    lastHostMs = nowMs; // Ignore queued deliveries from before the change.
  }

  CubeOrientation reference() {
    return display;
  }

  /** A long rep may have earned several steps. Show at most one during its result beat. */
  CubeOrientation nextCaseReference(CubeOrientation held, long nowMs) {
    boolean turned = finishWindow(nowMs);
    if (held == null || display == null) {
      return display;
    }
    if (!turned) {
      return held; // skipping an untouched case must not spend another step
    }
    CubeOrientation delta = held.deltaTo(display);
    double degrees = Math.IEEEremainder(
        2 * Math.toDegrees(Math.atan2(delta.getZ(), delta.getW())), 360);
    return Math.abs(degrees) <= MAX_STEP ? display : turn(held, Math.copySign(MAX_STEP, degrees));
  }

  /** One timestamp per delivery, on the same clock as the gyro, even for a packet of old turns. */
  void onTurn(long hostMs) {
    if (suspended || anchor == null || hostMs <= lastHostMs) {
      return;
    }
    if (!turns.isEmpty() && hostMs - turns.get(0) >= WINDOW_MS) {
      finishWindow(hostMs);
    }
    lastHostMs = hostMs;
    turns.add(hostMs);
  }

  /** Returns whether the window has recent turns, even if too few to form a new estimate. */
  boolean finishWindow(long nowMs) {
    boolean recent = !turns.isEmpty() && nowMs - lastHostMs <= AGREEMENT_MS;
    if (recent && turns.size() >= 2) {
      long first = turns.get(0);
      observe(history.between(first, lastHostMs));
    }
    turns.clear();
    return recent;
  }

  private void observe(List<OrientationHistory.Sample> samples) {
    double x = 0;
    double y = 0;
    int count = 0;
    for (OrientationHistory.Sample sample : samples) {
      if (!nearTurn(sample.getTimestampMs())) {
        continue;
      }
      CubeOrientation reading = sample.getOrientation();
      CubeOrientation upright = CubeRotation.upright(reading);
      if (reading.angleToDegrees(upright) > MAX_TILT) {
        continue;
      }
      // Four times the angle puts all four fronts at the same point on the circle.
      double angle = Math.toRadians(4 * CubeRotation.yawOffSquare(anchor.deltaTo(upright)));
      x += Math.cos(angle);
      y += Math.sin(angle);
      count++;
    }
    if (count < 3 || Math.hypot(x, y) < MIN_CONCENTRATION * count) {
      return;
    }
    double heading = Math.toDegrees(Math.atan2(y, x)) / 4;
    if (previous != null && lastHostMs - previousMs <= AGREEMENT_MS) {
      double difference = Math.IEEEremainder(heading - previous, 90);
      double step = Math.IEEEremainder(previous + difference / 2 - correction, 90);
      if (Math.abs(difference) <= AGREEMENT_DEGREES && Math.abs(step) <= MAX_UNAMBIGUOUS) {
        correction += Math.max(-MAX_STEP, Math.min(MAX_STEP, step));
        display = turn(anchor, correction);
      }
    }
    previous = heading;
    previousMs = lastHostMs;
  }

  private static CubeOrientation turn(CubeOrientation reference, double degrees) {
    double half = Math.toRadians(degrees) / 2;
    return reference.multiply(new CubeOrientation(Math.cos(half), 0, 0, Math.sin(half)));
  }

  private boolean nearTurn(long timestampMs) {
    for (long turn : turns) {
      if (Math.abs(turn - timestampMs) <= NEAR_TURN_MS) {
        return true;
      }
    }
    return false;
  }
}
