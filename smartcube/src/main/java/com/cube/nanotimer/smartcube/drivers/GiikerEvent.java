package com.cube.nanotimer.smartcube.drivers;

import com.cube.nanotimer.smartcube.model.CubeMove;
import com.cube.nanotimer.smartcube.model.CubeState;

/** One decoded event from a Giiker cube. */
public sealed interface GiikerEvent
    permits GiikerEvent.StateEvent, GiikerEvent.MoveEvent, GiikerEvent.BatteryEvent {

  /** A full state snapshot with no turn attached: the state read on connect, or one read again. */
  final class StateEvent implements GiikerEvent {
    private final CubeState state;

    public StateEvent(CubeState state) {
      this.state = state;
    }

    public CubeState getState() {
      return state;
    }
  }

  /** A single quarter turn plus the full state after it. */
  final class MoveEvent implements GiikerEvent {
    private final CubeMove move;
    private final CubeState stateAfter;

    public MoveEvent(CubeMove move, CubeState stateAfter) {
      this.move = move;
      this.stateAfter = stateAfter;
    }

    public CubeMove getMove() {
      return move;
    }

    public CubeState getStateAfter() {
      return stateAfter;
    }
  }

  final class BatteryEvent implements GiikerEvent {
    private final int level;

    public BatteryEvent(int level) {
      this.level = level;
    }

    public int getLevel() {
      return level;
    }
  }
}
