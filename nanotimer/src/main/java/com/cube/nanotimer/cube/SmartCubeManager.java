package com.cube.nanotimer.cube;

import android.Manifest;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothManager;
import android.content.Context;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import com.cube.nanotimer.Options;
import com.cube.nanotimer.smartcube.SmartCube;
import com.cube.nanotimer.smartcube.cube.CubeStateCorrection;
import com.cube.nanotimer.smartcube.model.CubeBatteryListener;
import com.cube.nanotimer.smartcube.model.CubeConnection;
import com.cube.nanotimer.smartcube.model.CubeConnectionListener;
import com.cube.nanotimer.smartcube.model.CubeMove;
import com.cube.nanotimer.smartcube.model.CubeMoveListener;
import com.cube.nanotimer.smartcube.model.CubeOrientation;
import com.cube.nanotimer.smartcube.model.CubeRotation;
import com.cube.nanotimer.smartcube.model.CubeState;
import com.cube.nanotimer.smartcube.model.CubeStateListener;
import com.cube.nanotimer.smartcube.model.DiscoveredCube;
import com.cube.nanotimer.smartcube.model.OrientationHistory;
import com.cube.nanotimer.smartcube.scanner.CubeScanner;
import com.cube.nanotimer.smartcube.scanner.CubeScannerFactory;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Owns the live smart-cube connection for the whole app, surviving navigation. Consumers
 * register with the manager (not the cube), so listeners persist across reconnections; the
 * manager re-wires each new {@link SmartCube} internally. Blocking BLE work runs off-thread
 * and every listener callback is marshalled to the main thread.
 *
 * <p>It also owns the {@link GyroReference}: the grip everything measuring the gyro measures from.
 * It lives here because it is worth exactly one gyro session — the cube's own fusion establishes
 * its yaw zero at power-up, so a reference outliving the connection measures against a zero that no
 * longer exists.
 *
 * <p>It also watches that gyro. A GAN i4 sometimes opens a connection with its gyro silent while
 * moves arrive normally, and only a new connection starts it again (2026-11-15: Reset orientation
 * did nothing, disconnecting and reconnecting fixed it). So a cube that has streamed a reading
 * before, and is awake but silent for {@link #GYRO_SILENT_MS} (over 30 GAN report periods), is
 * reconnected, never under a running timed solve, and at most {@link #GYRO_RECONNECTS} times in a row.
 */
public enum SmartCubeManager {
  INSTANCE;

  /**
   * Two gyro periods of the <em>slowest</em> cube, so each tick of {@link #anchorWhenStill} sees a
   * genuinely new reading. A GAN reports a new orientation every 91 ms (measured 2026-08-14), so the
   * 100 ms this used to be was 1.1 of its periods, not 2 — see that method for why that matters.
   */
  private static final long STILL_POLL_MS = 200;

  /**
   * How far the cube may drift between two ticks and still count as held still. Sits between the
   * two measured things it has to tell apart: over one tick a GAN held still drifts at most 3°
   * (2026-08-14), while the core this exists to reject is 25° to 110° into a spin. Raising it was
   * tried and reverted — at 12° a cube turning at 60°/s reads as still, which is the very thing
   * being guarded against, and the headroom below was never the problem.
   */
  private static final double STILL_DEGREES = 8.0;

  /** Long enough for a slice to finish, short enough not to leave a fresh cube unanchored. */
  private static final long STILL_TIMEOUT_MS = 2000;

  /**
   * How often to re-ask a connected cube for its battery, and how fast to keep asking until the
   * first answer lands.
   *
   * <p>A GAN or a MoYu reports its level only when asked, and only the app asks — so without this
   * the number the chip shows is whichever reply happened to arrive during the handshake, frozen for
   * the rest of the session. Worse, if that one reply is missed (or the cube dozes off and comes
   * back), nothing ever asks again and the chip has no number to show at all.
   */
  private static final long BATTERY_POLL_MS = 5 * 60 * 1000;
  private static final long BATTERY_RETRY_MS = 3000;

  /**
   * How many fast retries before settling into the slow poll. Bounded rather than "keep trying until
   * an answer": a QiYi has no battery request at all — it volunteers the level with every turn — so
   * an unbounded retry would hammer the BLE queue every 3 seconds for the whole session on a cube
   * that was never going to answer.
   */
  private static final int BATTERY_RETRIES = 5;

  /** No reading for this long from an awake cube known to have a gyro: its stream has stopped. */
  private static final long GYRO_SILENT_MS = 3000;

  /** Reconnects tried for one silence before deciding the gyro is off for good (or disabled). */
  private static final int GYRO_RECONNECTS = 2;

  /** How long after a failed gyro reconnect to try once more. */
  private static final long GYRO_RETRY_MS = 1000;

  /** No gyro reconnect this soon after a solve ends: its last moves can still be arriving. */
  private static final long SOLVE_QUIET_MS = 2000;

  private Context context;
  private CubeScanner scanner;
  private SmartCubeScanListener scanOwner; // main thread only
  private final Handler mainHandler = new Handler(Looper.getMainLooper());
  private final ExecutorService bleExecutor = Executors.newSingleThreadExecutor();

  private volatile SmartCube cube;
  private volatile DiscoveredCube connectedDevice;
  private volatile CubeConnection connection = CubeConnection.DISCONNECTED;
  private volatile Integer battery;
  private volatile int batteryAttempts;
  private volatile CubeState currentState;
  private volatile CubeStateCorrection correction = CubeStateCorrection.none();

  // Only the live mirror follows the drift estimate. Recorded solves keep the original anchor.
  private final GyroReference gyroReference = new GyroReference();
  private final YawSquarer yaw = new YawSquarer(this::getOrientationsBetween);
  private CubeOrientation stillCandidate; // main thread only, like the two below
  private long stillSince;
  private boolean anchoring;
  /** The grip a straighten waiting on the cube to be still declared, or null for a plain anchor. */
  private CubeRotation holdingGrip;
  private StraightenListener holdingListener;

  // The gyro watch, main thread only. See GYRO_SILENT_MS.
  private boolean gyroCheckPending;
  private boolean solving;
  private boolean gyroReconnectOwed;
  private long solveEndedAt = Long.MIN_VALUE / 2;
  private int gyroReconnects;
  /** A retry of a failed gyro reconnect, dropped if the user connects or disconnects first. */
  private Runnable gyroRetry;
  /** What the last connect was given, so the watch can make the same one again. */
  private volatile DiscoveredCube lastDevice;
  private volatile String lastMacAddress;

  private final CopyOnWriteArrayList<CubeConnectionListener> connectionListeners = new CopyOnWriteArrayList<>();
  private final CopyOnWriteArrayList<GyroReferenceListener> gyroReferenceListeners = new CopyOnWriteArrayList<>();
  private final CopyOnWriteArrayList<CubeBatteryListener> batteryListeners = new CopyOnWriteArrayList<>();
  private final CopyOnWriteArrayList<CubeStateListener> stateListeners = new CopyOnWriteArrayList<>();
  private final CopyOnWriteArrayList<CubeMoveListener> moveListeners = new CopyOnWriteArrayList<>();
  private final List<CubeMove> recentLiveMoves = new ArrayList<>();

  public void init(Context context) {
    this.context = context.getApplicationContext();
  }

  /** Replaces any scan already running: there is one radio, and the newest asker owns it. */
  public void startScan(SmartCubeScanListener listener) {
    ensureScanner();
    scanner.scan(found -> mainHandler.post(() -> listener.onCubeDiscovered(found)));
    scanOwner = listener;
  }

  /** Stops the scan only if this listener still owns it: an auto-connect must not end the sheet's. */
  public void stopScan(SmartCubeScanListener owner) {
    if (scanOwner == owner) {
      stopScan();
    }
  }

  public boolean isScanning() {
    return scanOwner != null;
  }

  /** What scanning and connecting need granted, by Android version: none below Android 6. */
  public static String[] requiredPermissions() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      return new String[] {Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT};
    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
      return new String[] {Manifest.permission.ACCESS_FINE_LOCATION};
    }
    return new String[0];
  }

  /** Whether the device has a Bluetooth adapter and it is currently on. */
  public boolean isBluetoothEnabled() {
    BluetoothAdapter adapter;
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
      BluetoothManager manager = context.getSystemService(BluetoothManager.class);
      adapter = manager != null ? manager.getAdapter() : null;
    } else {
      adapter = BluetoothAdapter.getDefaultAdapter();
    }
    return adapter != null && adapter.isEnabled();
  }

  public void stopScan() {
    scanOwner = null;
    if (scanner != null) {
      scanner.stopScan();
    }
  }

  public void connect(DiscoveredCube device, ConnectCallback callback) {
    connect(device, null, callback);
  }

  public void connect(DiscoveredCube device, String macAddress, ConnectCallback callback) {
    mainHandler.post(() -> {
      gyroReconnects = 0; // a connect the user asked for starts the count over
      cancelGyroRetry();
    });
    connectInternal(device, macAddress, callback);
  }

  private void cancelGyroRetry() {
    if (gyroRetry != null) {
      mainHandler.removeCallbacks(gyroRetry);
      gyroRetry = null;
    }
  }

  private void connectInternal(DiscoveredCube device, String macAddress, ConnectCallback callback) {
    lastDevice = device;
    lastMacAddress = macAddress;
    ensureScanner();
    stopScan();
    updateConnection(CubeConnection.CONNECTING);
    bleExecutor.execute(() -> {
      disconnectInternal();
      try {
        SmartCube connected = scanner.connect(device, macAddress);
        wireCube(device, connected);
        if (callback != null) {
          mainHandler.post(callback::onConnected);
        }
      } catch (Exception e) {
        cube = null;
        connectedDevice = null;
        updateConnection(CubeConnection.DISCONNECTED);
        if (callback != null) {
          mainHandler.post(() -> callback.onError(e));
        }
      }
    });
  }

  public void disconnect() {
    mainHandler.post(this::cancelGyroRetry);
    stopScan();
    bleExecutor.execute(this::disconnectInternal);
  }

  public void requestBattery() {
    SmartCube current = cube;
    if (current != null) {
      bleExecutor.execute(current::requestBattery);
    }
  }

  /**
   * Realign the tracked state to a solved cube. A cube whose own model has drifted keeps reporting
   * a state the cube is not in (and can even report an impossible one), which no amount of
   * reconnecting fixes: it is the cube that is wrong, and only the solver can say so.
   */
  public void syncSolved() {
    SmartCube current = cube;
    if (current == null) {
      return;
    }
    // "My cube is solved" says how the cube is held as much as how it is turned: the grip at the
    // press is the one to square the mirror to and to measure every later frame from.
    reanchorGyro();
    if (current.supportsStateReset()) {
      setCorrection(current, CubeStateCorrection.none());
      bleExecutor.execute(() -> current.syncState(new CubeState(CubeState.SOLVED_FACELETS)));
      return;
    }
    // Nothing to tell the cube, so measure how far out it is and correct it from here instead.
    // Deliberately not realigning the cube's own model as well: it would then no longer be reporting
    // from its own anchor, and the correction measured against that anchor would land twice.
    CubeState reported = current.getCurrentState();
    setCorrection(current, CubeStateCorrection.capturedFrom(reported));
    publishState(correction.apply(reported));
  }

  private void setCorrection(SmartCube current, CubeStateCorrection newCorrection) {
    correction = newCorrection;
    current.setRecoveryCorrection(newCorrection);
    DiscoveredCube device = connectedDevice;
    // A cube reached without its MAC (a manual pairing that never learnt one) still gets corrected
    // for as long as it stays connected; there is just no key to store the correction under.
    if (device != null && device.getMacAddress() != null) {
      Options.INSTANCE.setSmartCubeStateOffset(device.getMacAddress(), newCorrection.getFacelets());
    }
  }

  /** The grip every reader of the gyro measures from. Never null, though it may hold nothing yet. */
  public GyroReference getGyroReference() {
    return gyroReference;
  }

  CubeOrientation displayReference() {
    return yaw.reference();
  }

  /** Main thread. Keep the current correction while the user's turning grip is unreliable. */
  public void setYawCorrectionSuspended(boolean suspended) {
    yaw.setSuspended(suspended, System.currentTimeMillis());
  }

  /** Include even a short rep's last turns in the heading for the next case. */
  CubeOrientation nextCaseReference(CubeOrientation held) {
    return yaw.nextCaseReference(held, System.currentTimeMillis());
  }

  /**
   * Take the grip again, whatever stands now: the cube is being held the way it should be measured
   * from. The old one stays up until the new one is ready, so nothing on screen goes blank while the
   * cube settles.
   */
  public void reanchorGyro() {
    probe("PRESS " + System.currentTimeMillis());
    mainHandler.post(() -> anchorGyro(true));
  }

  /**
   * Traces what the straighten button actually waited for, for {@code tools/gyroprobe.py}. Pair it
   * with {@code GanCube.CAPTURE}: this says what the wait concluded, that says what it had to
   * conclude it from. Off for release.
   */
  private static final boolean GYRO_PROBE = false;

  private static void probe(String line) {
    if (GYRO_PROBE) {
      Log.i("GyroProbe", line);
    }
  }

  /**
   * Take one only if the session never got one — for callers noticing there is nothing to measure
   * from. Safe to call as often as it is noticed: it stands aside for a grip and for a wait already
   * under way, so it cannot keep restarting the wait it is asking for.
   */
  public void anchorGyroIfUnset() {
    mainHandler.post(() -> anchorGyro(false));
  }

  public void addGyroReferenceListener(GyroReferenceListener listener) {
    gyroReferenceListeners.add(listener);
  }

  public void removeGyroReferenceListener(GyroReferenceListener listener) {
    gyroReferenceListeners.remove(listener);
  }

  /** @param force take one even where a grip already stands; otherwise only fill an empty one */
  private void anchorGyro(boolean force) {
    if (!force && (anchoring || gyroReference.isSet())) {
      return;
    }
    // Forced, this restarts a wait already under way rather than being swallowed by it: the solver
    // pressing the button a second after connecting means the grip they are in now, not that one.
    mainHandler.removeCallbacks(anchorWhenStill);
    holdingGrip = null; // a plain anchor supersedes a straighten still waiting
    holdingListener = null;
    anchoring = true;
    stillCandidate = null;
    stillSince = SystemClock.uptimeMillis();
    mainHandler.postDelayed(anchorWhenStill, STILL_POLL_MS);
  }

  /** Told whether a {@link #straightenTo} took: false when another face was on top, or no gyro. */
  public interface StraightenListener {
    void onStraightened(boolean held);
  }

  /**
   * Takes the grip again as {@code grip}: the solver is holding it that way. Exact however far the
   * yaw has drifted, unlike {@link #reanchorGyro}, which only knows "square" and so cannot tell
   * which way the cube faces once the drift passes 45°.
   *
   * <p>Taken off the latest reading at once, not after waiting for the cube to be still: a press of
   * the button is a deliberate hold, not a core spinning down from a slice. Only a gyro with no
   * reading yet is waited for.
   */
  public void straightenTo(CubeRotation grip, StraightenListener listener) {
    mainHandler.post(() -> {
      mainHandler.removeCallbacks(anchorWhenStill);
      CubeOrientation now = getOrientation();
      if (now != null) {
        anchoring = false;
        holdingGrip = null;
        holdingListener = null;
        boolean held = gyroReference.anchorHolding(now, grip);
        if (held) {
          notifyGyroReferenceChanged();
        }
        if (listener != null) {
          listener.onStraightened(held);
        }
        return;
      }
      holdingGrip = grip;
      holdingListener = listener;
      anchoring = true;
      stillCandidate = null;
      stillSince = SystemClock.uptimeMillis();
      mainHandler.postDelayed(anchorWhenStill, STILL_POLL_MS);
    });
  }

  /**
   * Takes the reference off the first reading with the cube <em>at rest</em>, not off whatever it
   * reads right now.
   *
   * <p>⚠️ <b>This is the whole of the fast-slice bug.</b> A cube calls a turn done the moment it
   * registers the last quarter turn — measured on hardware, with 25° to 110° of core rotation still
   * to come. Anchoring there pins the frame to a spinning core, and since the reference stands for
   * the session, the cube stays that far out until something re-takes it.
   *
   * <p>Polled at {@link #STILL_POLL_MS}, which is two gyro periods, so every tick is a genuinely new
   * sample rather than the same one read twice — that would read as perfectly still and is the trap
   * this is shaped around.
   *
   * <p>⚠️ The two constants are one number: {@link #STILL_DEGREES} over this window is a <em>speed</em>,
   * currently 40°/s. That is what decides whether a cube counts as still, so neither can be changed
   * on its own — doubling this window halved the speed, and 8° would have had to become 16° to leave
   * it alone. A cube being held sits far below 40°/s; a core spinning down from a slice is far above.
   *
   * <p>⚠️ The period is the <em>slowest</em> cube's, and it is measured, not assumed. This was
   * written against a MoYu V10 at 20 Hz and sat at 100 ms for that; a GAN turned out to report a new
   * orientation only every 91 ms, and one packet in five repeats the previous value outright, so
   * 100 ms was a coin flip on reading the same sample twice rather than the two clear periods the
   * paragraph above claims. Measure a new brand with {@code tools/gyroprobe.py} before trusting this.
   *
   * <p>Keeps polling through readings that are not there: a cube's gyro stream can start well after
   * its connection is ready. Past the timeout it settles for whatever it can get, since a cube that
   * is simply never held still is better followed from a mid-turn frame than from none at all.
   */
  private final Runnable anchorWhenStill = new Runnable() {
    @Override
    public void run() {
      CubeOrientation reading = getOrientation();
      boolean timedOut = SystemClock.uptimeMillis() - stillSince >= STILL_TIMEOUT_MS;
      if (reading != null) {
        double moved = stillCandidate == null ? -1 : stillCandidate.angleToDegrees(reading);
        boolean still = stillCandidate != null && moved < STILL_DEGREES;
        probe("A " + System.currentTimeMillis() + " " + moved + " still=" + still
            + " timedOut=" + timedOut);
        stillCandidate = reading;
        if (still || timedOut) {
          anchoring = false;
          CubeRotation grip = holdingGrip;
          StraightenListener listener = holdingListener;
          holdingGrip = null;
          holdingListener = null;
          boolean held = true;
          if (grip == null) {
            gyroReference.anchor(reading);
          } else {
            held = gyroReference.anchorHolding(reading, grip);
          }
          if (held) {
            probe("ANCHOR " + System.currentTimeMillis() + " via=" + (still ? "still" : "timeout")
                + " " + reading.getW() + " " + reading.getX()
                + " " + reading.getY() + " " + reading.getZ());
            notifyGyroReferenceChanged(); // a slot deal in the callback needs the new heading
          }
          if (listener != null) {
            listener.onStraightened(held);
          }
          return;
        }
      } else if (timedOut) {
        anchoring = false;
        StraightenListener listener = holdingListener;
        holdingGrip = null;
        holdingListener = null;
        if (listener != null) {
          listener.onStraightened(false);
        }
        return; // no gyro on this cube, or its stream never started: nothing to measure from
      }
      mainHandler.postDelayed(this, STILL_POLL_MS);
    }
  };

  private void forgetGyroReference() {
    mainHandler.removeCallbacks(anchorWhenStill);
    anchoring = false;
    holdingGrip = null;
    holdingListener = null;
    if (gyroReference.isSet()) {
      gyroReference.restart();
      notifyGyroReferenceChanged();
    }
  }

  private void notifyGyroReferenceChanged() {
    yaw.reset(gyroReference.get(), System.currentTimeMillis());
    for (GyroReferenceListener listener : gyroReferenceListeners) {
      listener.onGyroReferenceChanged();
    }
  }

  public boolean isConnected() {
    return cube != null && connection == CubeConnection.READY;
  }

  public CubeConnection getConnection() {
    return connection;
  }

  public Integer getBattery() {
    return battery;
  }

  public CubeState getCurrentState() {
    return currentState;
  }

  /** How the cube is being held, or null without a connected cube or a gyro reading yet. */
  public CubeOrientation getOrientation() {
    SmartCube connected = cube;
    return connected == null ? null : connected.getOrientation();
  }

  /** How the cube was held at a moment already past, or null if nothing was read near it. */
  public CubeOrientation getOrientationAt(long timestampMs) {
    SmartCube connected = cube;
    return connected == null ? null : connected.getOrientationAt(timestampMs);
  }

  /** Every reading taken across a window already past, oldest first; empty with no cube or no gyro. */
  public List<OrientationHistory.Sample> getOrientationsBetween(long fromMs, long toMs) {
    SmartCube connected = cube;
    return connected == null ? Collections.<OrientationHistory.Sample>emptyList()
        : connected.getOrientationsBetween(fromMs, toMs);
  }

  public DiscoveredCube getConnectedDevice() {
    return connectedDevice;
  }

  public void addConnectionListener(CubeConnectionListener listener) {
    connectionListeners.add(listener);
    listener.onConnection(connection);
  }

  public void removeConnectionListener(CubeConnectionListener listener) {
    connectionListeners.remove(listener);
  }

  public void addBatteryListener(CubeBatteryListener listener) {
    batteryListeners.add(listener);
    if (battery != null) {
      listener.onBattery(battery);
    }
  }

  public void removeBatteryListener(CubeBatteryListener listener) {
    batteryListeners.remove(listener);
  }

  public void addStateListener(CubeStateListener listener) {
    stateListeners.add(listener);
    if (currentState != null) {
      listener.onState(currentState);
    }
  }

  public void removeStateListener(CubeStateListener listener) {
    stateListeners.remove(listener);
  }

  public void addMoveListener(CubeMoveListener listener) {
    moveListeners.add(listener);
  }

  public void removeMoveListener(CubeMoveListener listener) {
    moveListeners.remove(listener);
  }

  private void ensureScanner() {
    if (scanner == null) {
      scanner = CubeScannerFactory.create(context);
    }
  }

  private void wireCube(DiscoveredCube device, SmartCube connected) {
    mainHandler.post(recentLiveMoves::clear);
    cube = connected;
    connectedDevice = device;
    correction = device.getMacAddress() == null ? CubeStateCorrection.none()
        : CubeStateCorrection.stored(Options.INSTANCE.getSmartCubeStateOffset(device.getMacAddress()));
    connected.setRecoveryCorrection(correction);
    currentState = correction.apply(connected.getCurrentState());
    battery = connected.getBatteryLevel();
    // Each listener checks the cube is still the current one. A replaced cube's transport reports
    // its own disconnect late, and that LOST must not drop the cube that replaced it.
    connected.addConnectionListener(c -> {
      if (cube == connected) {
        onCubeConnection(c);
      }
    });
    connected.addBatteryListener(level -> {
      if (cube == connected) {
        onCubeBattery(level);
      }
    });
    connected.addStateListener(state -> {
      if (cube == connected) {
        onCubeState(state);
      }
    });
    connected.addMoveListener(move -> {
      if (cube == connected) {
        onCubeMove(move);
      }
    });
    connected.requestBattery();
    updateConnection(connected.getConnection());
    mainHandler.removeCallbacks(batteryPoll);
    batteryAttempts = 0;
    mainHandler.postDelayed(batteryPoll, BATTERY_RETRY_MS);
  }

  /** Asks quickly until there is a level to show, then just keeps it current. */
  private final Runnable batteryPoll = new Runnable() {
    @Override
    public void run() {
      if (cube == null) {
        return;
      }
      requestBattery();
      boolean keepTrying = battery == null && ++batteryAttempts < BATTERY_RETRIES;
      mainHandler.postDelayed(this, keepTrying ? BATTERY_RETRY_MS : BATTERY_POLL_MS);
    }
  };

  private void disconnectInternal() {
    mainHandler.removeCallbacks(batteryPoll);
    SmartCube toDisconnect = cube;
    cube = null;
    connectedDevice = null;
    battery = null;
    currentState = null;
    correction = CubeStateCorrection.none();
    if (toDisconnect != null) {
      try {
        toDisconnect.disconnect();
      } catch (Exception ignored) {
      }
    }
    updateConnection(CubeConnection.DISCONNECTED);
  }

  private void onCubeConnection(CubeConnection newConnection) {
    if (newConnection == CubeConnection.LOST || newConnection == CubeConnection.DISCONNECTED) {
      cube = null;
    }
    updateConnection(newConnection);
  }

  private void onCubeBattery(int level) {
    battery = level;
    mainHandler.post(() -> {
      for (CubeBatteryListener listener : batteryListeners) {
        listener.onBattery(level);
      }
    });
  }

  /** Every state a cube reports passes through the correction, so no consumer has to know of one. */
  private void onCubeState(CubeState state) {
    publishState(correction.apply(state));
  }

  private void publishState(CubeState state) {
    currentState = state;
    mainHandler.post(() -> {
      for (CubeStateListener listener : stateListeners) {
        listener.onState(state);
      }
    });
  }

  /** Median host minus cube time before inspection, independent of the next packet's delay. */
  public long moveClockOffsetMs() {
    return GyroClock.offsetMs(recentLiveMoves);
  }

  private void onCubeMove(CubeMove move) {
    mainHandler.post(() -> {
      if (move.getHostTimestampMs() != null) {
        recentLiveMoves.add(move);
        if (recentLiveMoves.size() > 5) {
          recentLiveMoves.remove(0);
        }
        yaw.onTurn(move.getHostTimestampMs());
      }
      for (CubeMoveListener listener : moveListeners) {
        listener.onMove(move);
      }
      scheduleGyroCheck(); // a turn says the cube is awake, so a silent gyro then is a stopped one
    });
  }

  /**
   * Tells the gyro watch a timed solve is running, so it does not reconnect under it. A reconnect
   * that came due meanwhile waits for one more check after the solve ends, which is past the
   * solve's own settle window for late moves.
   */
  public void setSolving(boolean solving) {
    mainHandler.post(() -> {
      this.solving = solving;
      if (!solving) {
        yaw.finishWindow(System.currentTimeMillis());
        solveEndedAt = SystemClock.uptimeMillis();
      }
      if (!solving && gyroReconnectOwed) {
        gyroReconnectOwed = false;
        scheduleGyroCheck();
      }
    });
  }

  /** Main thread. One check at a time: rescheduling on every move would push it back forever. */
  private void scheduleGyroCheck() {
    if (!gyroCheckPending) {
      gyroCheckPending = true;
      mainHandler.postDelayed(gyroCheck, GYRO_SILENT_MS);
    }
  }

  private final Runnable gyroCheck = () -> {
    gyroCheckPending = false;
    checkGyro();
  };

  private void checkGyro() {
    SmartCube current = cube;
    DiscoveredCube device = connectedDevice;
    if (current == null || device == null || connection != CubeConnection.READY) {
      return;
    }
    String mac = device.getMacAddress();
    long now = System.currentTimeMillis();
    if (!current.getOrientationsBetween(now - GYRO_SILENT_MS, now).isEmpty()) {
      gyroReconnects = 0;
      if (mac != null) {
        Options.INSTANCE.setSmartCubeGyroSeen(mac);
      }
      return;
    }
    // Only a cube seen streaming before: one with no gyro, or with it switched off, is silent always.
    if (mac == null || !Options.INSTANCE.isSmartCubeGyroSeen(mac) || gyroReconnects >= GYRO_RECONNECTS) {
      return;
    }
    if (solving) {
      gyroReconnectOwed = true;
      return;
    }
    if (SystemClock.uptimeMillis() - solveEndedAt < SOLVE_QUIET_MS) {
      scheduleGyroCheck(); // a check left over from the solve's moves: let its late moves land first
      return;
    }
    gyroReconnects++;
    Log.i("SmartCube", "gyro silent for " + GYRO_SILENT_MS + " ms, reconnecting (" + gyroReconnects + ")");
    reconnectForGyro(lastDevice != null ? lastDevice : device, lastMacAddress, true);
  }

  /** A reconnect straight after a disconnect can fail, and must not leave the solver with no cube. */
  private void reconnectForGyro(DiscoveredCube device, String macAddress, boolean retry) {
    connectInternal(device, macAddress, new ConnectCallback() {
      @Override
      public void onConnected() {
      }

      @Override
      public void onError(Exception e) {
        if (retry && connection == CubeConnection.DISCONNECTED) {
          gyroRetry = () -> {
            gyroRetry = null;
            reconnectForGyro(device, macAddress, false);
          };
          mainHandler.postDelayed(gyroRetry, GYRO_RETRY_MS);
        }
      }
    });
  }

  private void updateConnection(CubeConnection newConnection) {
    connection = newConnection;
    mainHandler.post(() -> {
      if (newConnection == CubeConnection.READY) {
        // A fresh gyro session, with a yaw zero of its own: take the grip it opens in. Not forced,
        // so a cube merely re-reporting ready does not re-square what the solver already squared.
        anchorGyro(false);
        scheduleGyroCheck();
      } else if (newConnection != CubeConnection.CONNECTING) {
        forgetGyroReference(); // the zero it was measured against went with the connection
      }
      for (CubeConnectionListener listener : connectionListeners) {
        listener.onConnection(newConnection);
      }
    });
  }
}
