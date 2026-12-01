package com.cube.nanotimer.cube;

import com.cube.nanotimer.smartcube.model.CubeMove;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Reads a solve's moves against its gyro, which are dated by two different clocks. A move carries
 * the cube's own time, fitted to the host's only within a couple of seconds; a gyro reading carries
 * the host time it arrived at. Asking the gyro history with a move's stamp therefore reads the wrong
 * moment whenever the two have drifted: one GAN12 ui solve was 1.9 s out, and its slices and wides
 * were judged on the pose of other moves.
 *
 * <p>One offset serves a whole solve, so the cube's spacing between moves, the steadier of the two,
 * is kept. It is the median of how far each move arrived from its stamp: deliveries bunch up and
 * run late, and no single one of them can be trusted with it. On 412 recorded CFOP solves from
 * cubes hardly skewed, re-read with an offset fitted to each, the last layer algorithms read exactly
 * as listed went from 267 to 262 of 584 and the kept wides from 215 to 219: close to neutral.
 */
final class GyroClock {

  private GyroClock() {
  }

  /** What to add to a move's time to get the gyro's; 0 where no move says when it arrived. */
  static long offsetMs(List<CubeMove> moves) {
    List<Long> offsets = new ArrayList<Long>();
    for (CubeMove move : moves) {
      if (move.getHostTimestampMs() != null) {
        offsets.add(move.getHostTimestampMs() - move.getCubeTimestampMs());
      }
    }
    if (offsets.isEmpty()) {
      return 0;
    }
    Collections.sort(offsets);
    return offsets.get(offsets.size() / 2);
  }
}
