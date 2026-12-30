package com.cube.nanotimer.cube;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

import com.cube.nanotimer.smartcube.model.CubeOrientation;
import com.cube.nanotimer.smartcube.model.CubeRotation;
import com.cube.nanotimer.smartcube.model.OrientationHistory;
import org.junit.Before;
import org.junit.Test;

public class YawSquarerTest {
  private static final CubeOrientation ANCHOR = yaw(51);
  private final OrientationHistory history = new OrientationHistory();
  private final YawSquarer squarer = new YawSquarer(history::between);
  private long now;

  @Before
  public void connect() {
    squarer.reset(ANCHOR, now);
  }

  @Test
  public void ordinaryScreenChangesKeepBothThePreviousGripAndPendingTurns() {
    repeat(18, 1);
    burst(reading(18));
    squarer.setSuspended(false, now);
    assertPose(yawInScene(12), squarer.nextCaseReference(null, now), reading(18));
  }

  @Test
  public void crossEntryDropsPendingTurnsAndAnInterruptionKeepsTheSameHeading() {
    repeat(24, 1);
    burst(reading(24));
    squarer.setSuspended(true, now);
    assertSame(ANCHOR, squarer.nextCaseReference(null, now));
    repeat(24, 4);
    squarer.setSuspended(true, now);
    assertSame(ANCHOR, squarer.reference());
    squarer.setSuspended(false, now);
    repeat(24, 2);
    assertPose(yawInScene(18), squarer.reference(), reading(24));
  }

  @Test
  public void crossTurnsPreserveTheCorrectionAndOtherDrillsResumeWithFreshEvidence() {
    repeat(12, 3);
    CubeOrientation held = squarer.reference();
    assertPose(yawInScene(0), held, reading(12));
    burst(reading(18));
    squarer.setSuspended(true, now);
    assertSame(held, squarer.nextCaseReference(null, now));
    repeat(-25, 5);
    burst(reading(-25));
    assertSame(held, squarer.reference());

    squarer.setSuspended(false, now + 600);
    repeat(18, 1); // queued before leaving the drill
    repeat(18, 1);
    assertSame(held, squarer.reference());
    repeat(18, 1);
    assertPose(yawInScene(0), squarer.reference(), reading(18));
  }

  @Test
  public void straighteningAndReconnectingStillWorkWhileCrossTurnsAreIgnored() {
    squarer.setSuspended(true, now);
    CubeOrientation straightened = reading(15);
    squarer.reset(straightened, now);
    repeat(30, 4);
    assertSame(straightened, squarer.reference());
    squarer.reset(null, now);
    assertNull(squarer.reference());
    squarer.reset(ANCHOR, now);
    repeat(25, 4);
    assertSame(ANCHOR, squarer.reference());
  }

  @Test
  public void aPauseCannotEraseARealQuarterTurnTakenInSmallSteps() {
    CubeOrientation held = squarer.nextCaseReference(null, now);
    for (int angle = 9; angle <= 90; angle += 9) {
      for (int i = 0; i < 40; i++) {
        history.onSample(reading(angle), now += 100);
      }
      held = squarer.nextCaseReference(held, now);
      assertPose(yawInScene(angle), held, reading(angle));
    }
  }

  @Test
  public void aPreviousCorrectionCannotLockOutTheReturnGrip() {
    repeat(9, 3);
    assertPose(yawInScene(0), squarer.reference(), reading(9));
    repeat(-2, 3);
    assertPose(yawInScene(0), squarer.reference(), reading(-2));
  }

  @Test
  public void aLongPeekBetweenShortRepsDoesNotVote() {
    burst(reading(18));
    CubeOrientation held = squarer.nextCaseReference(null, now);
    assertSame(ANCHOR, held);
    for (int i = 0; i < 100; i++) {
      history.onSample(reading(-30), now += 100);
    }
    burst(reading(18));
    held = squarer.nextCaseReference(held, now);
    assertPose(yawInScene(-42), held, reading(-36));
    assertPose(yawInScene(12), held, reading(18));
  }

  @Test
  public void aCaseKeepsItsHeadingUntilTheResultAndThenMovesOnlyOneStep() {
    CubeOrientation held = squarer.nextCaseReference(null, now);
    for (int i = 0; i < 6; i++) {
      burst(reading(27));
      now += 500;
    }
    assertPose(yawInScene(27), held, reading(27));
    assertPose(yawInScene(3), squarer.reference(), reading(27));
    held = squarer.nextCaseReference(held, now);
    assertPose(yawInScene(21), held, reading(27));
    assertPose(yawInScene(0), squarer.reference(), reading(27));
    assertSame(held, squarer.nextCaseReference(held, now + 2000));
  }

  @Test
  public void aSliceOrRegripChangesNeitherTheEstimateNorTheTilt() {
    double half = Math.toRadians(15) / 2;
    CubeOrientation tilt = new CubeOrientation(Math.cos(half), Math.sin(half), 0, 0);
    for (CubeRotation grip : CubeRotation.all()) {
      CubeOrientation q = grip.quaternion();
      CubeOrientation held = new CubeOrientation(q.getW(), q.getX(), -q.getZ(), q.getY());
      CubeOrientation tilted = tilt.multiply(held);
      CubeOrientation input = reading(-17).multiply(tilted);
      burst(input);
      squarer.finishWindow(now);
    }
    for (CubeRotation grip : CubeRotation.all()) {
      CubeOrientation q = grip.quaternion();
      CubeOrientation held = new CubeOrientation(q.getW(), q.getX(), -q.getZ(), q.getY());
      assertPose(tilt.multiply(q), squarer.reference(), reading(-17).multiply(tilt).multiply(held));
    }
  }

  @Test
  public void gradualDriftCanCrossTheFortyFiveDegreeBoundaryInEitherDirection() {
    for (int direction : new int[] {-1, 1}) {
      squarer.reset(ANCHOR, now);
      for (int angle = 4; angle <= 100; angle += 4) {
        repeat(direction * angle, 2);
        assertPose(yawInScene(0), squarer.reference(), reading(direction * angle));
      }
    }
  }

  @Test
  public void anAmbiguousFrontOrDisagreeingBurstsLeaveTheHeadingAlone() {
    repeat(44, 3);
    repeat(-44, 2);
    repeat(16, 1);
    repeat(-12, 1);
    now += 30_000;
    repeat(-12, 1);
    assertSame(ANCHOR, squarer.reference());
  }

  @Test
  public void theFirstMoveAfterABreakDoesNotApplyAnOldBurst() {
    repeat(18, 1);
    burst(reading(18));
    squarer.onTurn(now + 30_000);
    assertSame(ANCHOR, squarer.reference());
  }

  @Test
  public void finishingARepAfterABreakDoesNotUseAnOldBurstEither() {
    repeat(18, 1);
    burst(reading(18));
    assertSame(ANCHOR, squarer.nextCaseReference(ANCHOR, now + 30_000));
    assertSame(ANCHOR, squarer.reference());
  }

  @Test
  public void lateDeliveriesFromBeforeStraightenDoNotVoteAgainstIt() {
    squarer.reset(ANCHOR, 1500);
    repeat(18, 2);
    assertSame(ANCHOR, squarer.reference());
    repeat(18, 3);
    assertPose(yawInScene(6), squarer.reference(), reading(18));
  }

  @Test
  public void aSwingThroughSeveralHeadingsIsNotAConsistentGrip() {
    for (int i = 0; i < 3; i++) {
      for (int angle = -10; angle <= 40; angle += 10) {
        history.onSample(reading(angle), now += 100);
        squarer.onTurn(now);
      }
      squarer.finishWindow(now);
    }
    assertSame(ANCHOR, squarer.reference());
  }

  @Test
  public void onePacketAndAHighTiltAreNotEvidence() {
    for (int i = 0; i < 3; i++) {
      squarer.onTurn(now);
      squarer.onTurn(now);
      for (int j = 0; j < 5; j++) {
        history.onSample(reading(20), now += 100);
      }
      squarer.finishWindow(now);
      burst(reading(20).multiply(new CubeOrientation(Math.cos(0.3), Math.sin(0.3), 0, 0)));
      squarer.finishWindow(now);
    }
    assertSame(ANCHOR, squarer.reference());
  }

  @Test
  public void straightenAndDisconnectDiscardTheEstimateAndAnyPendingEvidence() {
    repeat(20, 3);
    burst(reading(20));
    CubeOrientation fresh = yaw(-39);
    squarer.reset(fresh, now);
    repeat(20, 1);
    assertSame(fresh, squarer.reference());
    squarer.reset(null, now);
    repeat(20, 3);
    assertNull(squarer.nextCaseReference(fresh, now));
  }

  @Test
  public void theCorrectedDealAndTheRecordedSolveUseTheirOwnFronts() {
    repeat(-30, 6);
    CubeOrientation held = squarer.nextCaseReference(null, now);
    history.onSample(reading(-48), now);
    assertEquals('F', GyroReference.frameOver(held, history.between(now, now), now + 500).faceAt('F'));
    assertEquals('R', GyroReference.frameOf(ANCHOR, reading(-48)).faceAt('F'));
  }

  private void repeat(double angle, int times) {
    for (int i = 0; i < times; i++) {
      burst(reading(angle));
      squarer.finishWindow(now);
    }
  }

  private void burst(CubeOrientation reading) {
    for (int i = 0; i < 6; i++) {
      now += 100;
      history.onSample(reading, now);
      squarer.onTurn(now);
    }
  }

  private static void assertPose(CubeOrientation expected, CubeOrientation reference,
      CubeOrientation reading) {
    assertEquals(0, CubeRotation.continuousFrame(reference, reading).angleToDegrees(expected), 0.01);
  }

  private static CubeOrientation reading(double angle) {
    return ANCHOR.multiply(yaw(angle));
  }

  private static CubeOrientation yaw(double degrees) {
    double half = Math.toRadians(degrees) / 2;
    return new CubeOrientation(Math.cos(half), 0, 0, Math.sin(half));
  }

  private static CubeOrientation yawInScene(double degrees) {
    double half = Math.toRadians(degrees) / 2;
    return new CubeOrientation(Math.cos(half), 0, Math.sin(half), 0);
  }
}
