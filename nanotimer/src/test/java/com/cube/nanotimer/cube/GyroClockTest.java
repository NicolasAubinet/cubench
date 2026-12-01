package com.cube.nanotimer.cube;

import static org.junit.Assert.assertEquals;

import com.cube.nanotimer.smartcube.model.CubeMove;
import com.cube.nanotimer.smartcube.model.Face;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.Test;

public class GyroClockTest {

  @Test
  public void theOffsetIsHowFarTheMovesArrivedFromTheirStamps() {
    assertEquals(1900, GyroClock.offsetMs(arriving(1890, 1900, 1910)));
    assertEquals(-250, GyroClock.offsetMs(arriving(-240, -250, -260)));
  }

  @Test
  public void aFewLateDeliveriesDoNotMoveIt() {
    assertEquals(20, GyroClock.offsetMs(arriving(10, 3000, 20, 30, 2500, 15, 18)));
  }

  @Test
  public void aMoveThatWasNeverSeenArrivingIsLeftOut() {
    List<CubeMove> moves = arriving(700, 710, 720);
    for (int i = 0; i < 5; i++) {
      moves.add(new CubeMove(Face.R, false, 9000 + i));
    }
    assertEquals(710, GyroClock.offsetMs(moves));
  }

  @Test
  public void noArrivalMeansNoOffset() {
    assertEquals(0, GyroClock.offsetMs(Collections.<CubeMove>emptyList()));
    assertEquals(0, GyroClock.offsetMs(
        Collections.singletonList(new CubeMove(Face.R, false, 1000))));
  }

  private static List<CubeMove> arriving(long... lateMs) {
    List<CubeMove> moves = new ArrayList<CubeMove>();
    for (int i = 0; i < lateMs.length; i++) {
      long stamp = 1000 + i * 200;
      moves.add(new CubeMove(Face.R, false, stamp, stamp + lateMs[i]));
    }
    return moves;
  }
}
