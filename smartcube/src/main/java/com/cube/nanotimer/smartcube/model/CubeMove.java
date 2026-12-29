package com.cube.nanotimer.smartcube.model;

/**
 * A single quarter-turn reported by the cube. A double turn arrives as two moves.
 */
public final class CubeMove {

  private final Face face;
  private final boolean prime;
  private final long cubeTimestampMs;
  private final Long hostTimestampMs;
  private final Long historyKnownByMs;
  private final Long nextCubeStampMs;

  public CubeMove(Face face, boolean prime, long cubeTimestampMs) {
    this(face, prime, cubeTimestampMs, null);
  }

  public CubeMove(Face face, boolean prime, long cubeTimestampMs, Long hostTimestampMs) {
    this(face, prime, cubeTimestampMs, hostTimestampMs, null, null);
  }

  private CubeMove(Face face, boolean prime, long cubeTimestampMs, Long hostTimestampMs,
      Long historyKnownByMs, Long nextCubeStampMs) {
    this.face = face;
    this.prime = prime;
    this.cubeTimestampMs = cubeTimestampMs;
    this.hostTimestampMs = hostTimestampMs;
    this.historyKnownByMs = historyKnownByMs;
    this.nextCubeStampMs = nextCubeStampMs;
  }

  /** Undated GAN history retains the preceding stamp for reconstruction. The snapshot or
   * following live turn that revealed the gap gives an upper bound for inspection checks. */
  public static CubeMove undatedHistory(Face face, boolean prime, long previousStampMs,
      long knownByHostMs, Long nextCubeStampMs) {
    return new CubeMove(face, prime, previousStampMs, null, knownByHostMs, nextCubeStampMs);
  }

  /** Latest possible time on the fitted cube clock, using the offset known before the turn. */
  public long latestCubeTimeMs(long hostMinusCubeMs) {
    if (historyKnownByMs == null) {
      return cubeTimestampMs;
    }
    long limit = historyKnownByMs - hostMinusCubeMs;
    return nextCubeStampMs == null ? limit : Math.min(limit, nextCubeStampMs);
  }

  public Face getFace() {
    return face;
  }

  /** {@code true} for a counter-clockwise (prime) turn, {@code false} for clockwise. */
  public boolean isPrime() {
    return prime;
  }

  /** The move's timestamp on the cube's clock, fitted to host time. Monotonic within a connection. */
  public long getCubeTimestampMs() {
    return cubeTimestampMs;
  }

  /** Host wall-clock (ms since epoch) the move was processed; null except on a packet's most recent move. */
  public Long getHostTimestampMs() {
    return hostTimestampMs;
  }

  public String getNotation() {
    return face.name() + (prime ? "'" : "");
  }

  @Override
  public String toString() {
    return "CubeMove(" + getNotation() + " @ " + cubeTimestampMs + "ms)";
  }
}
