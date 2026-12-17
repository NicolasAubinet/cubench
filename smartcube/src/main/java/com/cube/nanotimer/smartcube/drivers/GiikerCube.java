package com.cube.nanotimer.smartcube.drivers;

import com.cube.nanotimer.smartcube.SmartCube;
import com.cube.nanotimer.smartcube.model.CubeBatteryListener;
import com.cube.nanotimer.smartcube.model.CubeConnection;
import com.cube.nanotimer.smartcube.model.CubeConnectionListener;
import com.cube.nanotimer.smartcube.model.CubeMove;
import com.cube.nanotimer.smartcube.model.CubeMoveListener;
import com.cube.nanotimer.smartcube.model.CubeOrientation;
import com.cube.nanotimer.smartcube.model.CubeState;
import com.cube.nanotimer.smartcube.model.CubeStateListener;
import com.cube.nanotimer.smartcube.model.DiscoveredCube;
import com.cube.nanotimer.smartcube.model.OrientationHistory;
import com.cube.nanotimer.smartcube.transport.BleCharacteristic;
import com.cube.nanotimer.smartcube.transport.BlePeripheral;
import com.cube.nanotimer.smartcube.transport.BleService;
import com.cube.nanotimer.smartcube.transport.BleUuid;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * A connected Giiker cube, translating parser events into the {@link SmartCube} callbacks.
 *
 * <p>The cube reports its whole state with every turn, so there is no local model to anchor. It
 * reports nothing until it is turned, though, so where it stands on connect has to be read.
 */
final class GiikerCube implements SmartCube {

  private final DiscoveredCube device;
  private final BlePeripheral peripheral;
  private final GiikerParser parser;

  private final List<CubeMoveListener> moveListeners = new CopyOnWriteArrayList<>();
  private final List<CubeStateListener> stateListeners = new CopyOnWriteArrayList<>();
  private final List<CubeConnectionListener> connectionListeners = new CopyOnWriteArrayList<>();
  private final List<CubeBatteryListener> batteryListeners = new CopyOnWriteArrayList<>();

  private BleCharacteristic stateChr;
  private BleCharacteristic commandChr; // null on a cube without the control service
  private volatile CubeState lastState = CubeState.SOLVED;
  private volatile CubeConnection connection = CubeConnection.CONNECTING;
  private volatile Integer batteryLevel;

  GiikerCube(DiscoveredCube device, BlePeripheral peripheral, GiikerParser parser) {
    this.device = device;
    this.peripheral = peripheral;
    this.parser = parser;
  }

  void start() {
    List<BleService> services = peripheral.discoverServices();
    stateChr = find(services, GiikerDriver.STATE_SERVICE_UUID, GiikerDriver.STATE_CHR_UUID);
    if (stateChr == null) {
      throw new IllegalStateException("Giiker state characteristic not found");
    }
    BleCharacteristic answerChr = find(
        services, GiikerDriver.CONTROL_SERVICE_UUID, GiikerDriver.CONTROL_READ_CHR_UUID);
    commandChr = find(
        services, GiikerDriver.CONTROL_SERVICE_UUID, GiikerDriver.CONTROL_WRITE_CHR_UUID);

    peripheral.addConnectionListener(up -> {
      if (!up) {
        setConnection(CubeConnection.LOST);
      }
    });
    stateChr.addValueListener(
        raw -> onEvents(parser.parseState(raw, System.currentTimeMillis())));
    stateChr.enableNotifications();
    if (answerChr != null) {
      answerChr.addValueListener(raw -> onEvents(parser.parseControl(raw)));
      answerChr.enableNotifications();
    }
    stateChr.read(); // after subscribing, so no turn falls between the two
    setConnection(CubeConnection.READY);
  }

  private static BleCharacteristic find(List<BleService> services, String serviceUuid,
      String chrUuid) {
    for (BleService service : services) {
      if (!service.getUuid().equals(BleUuid.normalize(serviceUuid))) {
        continue;
      }
      for (BleCharacteristic candidate : service.getCharacteristics()) {
        if (candidate.getUuid().equals(BleUuid.normalize(chrUuid))) {
          return candidate;
        }
      }
    }
    return null;
  }

  private void onEvents(List<GiikerEvent> events) {
    for (GiikerEvent event : events) {
      if (event instanceof GiikerEvent.StateEvent state) {
        lastState = state.getState();
        notifyState(lastState);
      } else if (event instanceof GiikerEvent.MoveEvent move) {
        notifyMove(move.getMove());
        lastState = move.getStateAfter();
        notifyState(lastState);
      } else if (event instanceof GiikerEvent.BatteryEvent battery) {
        batteryLevel = battery.getLevel();
        notifyBattery(battery.getLevel());
      }
    }
  }

  private void setConnection(CubeConnection newConnection) {
    connection = newConnection;
    for (CubeConnectionListener listener : connectionListeners) {
      listener.onConnection(newConnection);
    }
  }

  private void notifyMove(CubeMove move) {
    for (CubeMoveListener listener : moveListeners) {
      listener.onMove(move);
    }
  }

  private void notifyState(CubeState state) {
    for (CubeStateListener listener : stateListeners) {
      listener.onState(state);
    }
  }

  private void notifyBattery(int level) {
    for (CubeBatteryListener listener : batteryListeners) {
      listener.onBattery(level);
    }
  }

  @Override
  public DiscoveredCube getDevice() {
    return device;
  }

  @Override
  public void addMoveListener(CubeMoveListener listener) {
    moveListeners.add(listener);
  }

  @Override
  public void addStateListener(CubeStateListener listener) {
    stateListeners.add(listener);
  }

  @Override
  public void addConnectionListener(CubeConnectionListener listener) {
    connectionListeners.add(listener);
  }

  @Override
  public void addBatteryListener(CubeBatteryListener listener) {
    batteryListeners.add(listener);
  }

  @Override
  public CubeConnection getConnection() {
    return connection;
  }

  @Override
  public CubeState getCurrentState() {
    return lastState;
  }

  @Override
  public Integer getBatteryLevel() {
    return batteryLevel;
  }

  /** Always null: the Giiker cube has no gyroscope. */
  @Override
  public CubeOrientation getOrientation() {
    return null;
  }

  @Override
  public CubeOrientation getOrientationAt(long timestampMs) {
    return null;
  }

  @Override
  public List<OrientationHistory.Sample> getOrientationsBetween(long fromMs, long toMs) {
    return Collections.emptyList();
  }

  @Override
  public void requestState() {
    stateChr.read();
  }

  @Override
  public void requestBattery() {
    if (commandChr != null) {
      commandChr.write(new int[] {GiikerParser.OP_BATTERY});
    }
  }

  /**
   * Solved is the one state the cube can be told to adopt; anything else only moves the model here,
   * until its next turn says otherwise.
   */
  @Override
  public void syncState(CubeState state) {
    parser.setState(state); // before the reset, or its answer would be measured from the old state
    if (state.isSolved() && commandChr != null) {
      commandChr.write(new int[] {GiikerParser.OP_RESET});
    }
    lastState = state;
    notifyState(state); // the screens track the cube by its state stream, so the realignment must show
  }

  @Override
  public boolean supportsStateReset() {
    return commandChr != null;
  }

  @Override
  public void resetGyro() {
    // The Giiker cube has no gyro.
  }

  @Override
  public void disconnect() {
    peripheral.disconnect();
    setConnection(CubeConnection.DISCONNECTED);
  }
}
