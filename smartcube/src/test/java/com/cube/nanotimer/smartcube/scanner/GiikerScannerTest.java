package com.cube.nanotimer.smartcube.scanner;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.cube.nanotimer.smartcube.SmartCube;
import com.cube.nanotimer.smartcube.drivers.GiikerDriver;
import com.cube.nanotimer.smartcube.model.CubeBrand;
import com.cube.nanotimer.smartcube.model.CubeConnection;
import com.cube.nanotimer.smartcube.model.CubeState;
import com.cube.nanotimer.smartcube.model.DiscoveredCube;
import com.cube.nanotimer.smartcube.transport.BleScanResult;
import com.cube.nanotimer.smartcube.transport.BleService;
import com.cube.nanotimer.smartcube.transport.BleUuid;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.Test;

/** Scan to connect to decode for a Giiker through the fake transport, as for the other brands. */
public class GiikerScannerTest {

  private static final String NAME = "GiC12345";
  private static final String R_FACELETS =
      "UUFUUFUUFRRRRRRRRRFFDFFDFFDDDBDDBDDBLLLLLLLLLUBBUBBUBB";
  private static final int[] SOLVED = {
    0x12, 0x34, 0x56, 0x78, 0x33, 0x33, 0x33, 0x33, 0x12, 0x34,
    0x56, 0x78, 0x9a, 0xbc, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00,
  };
  private static final int[] AFTER_R = {
    0x51, 0x34, 0x62, 0x78, 0x11, 0x33, 0x11, 0x33, 0x15, 0x34,
    0xa2, 0x78, 0x96, 0xbc, 0x00, 0x00, 0x51, 0x00, 0x00, 0x00,
  };

  private final FakeBle.Chr stateChr = chr(GiikerDriver.STATE_CHR_UUID);
  private final FakeBle.Chr answerChr = chr(GiikerDriver.CONTROL_READ_CHR_UUID);
  private final FakeBle.Chr commandChr = chr(GiikerDriver.CONTROL_WRITE_CHR_UUID);
  private final BleService stateService = new FakeBle.Service(
      BleUuid.normalize(GiikerDriver.STATE_SERVICE_UUID), Collections.singletonList(stateChr));
  private final BleService controlService = new FakeBle.Service(
      BleUuid.normalize(GiikerDriver.CONTROL_SERVICE_UUID), Arrays.asList(answerChr, commandChr));

  private static FakeBle.Chr chr(String uuid) {
    return new FakeBle.Chr(BleUuid.normalize(uuid));
  }

  private static SmartCube connect(BleService... services) {
    CubeScanner scanner = CubeScannerFactory.create(new FakeBle.Transport(
        new FakeBle.Peripheral("dev1", NAME, Arrays.asList(services)),
        new BleScanResult("dev1", NAME, null, null)));
    List<DiscoveredCube> discovered = new ArrayList<>();
    scanner.scan(discovered::add);
    assertEquals(1, discovered.size());
    assertEquals(CubeBrand.GIIKER, discovered.get(0).getBrand());
    assertFalse(discovered.get(0).needsMac());
    return scanner.connect(discovered.get(0));
  }

  /** It says nothing until it is turned, so a cube connected scrambled would read as solved. */
  @Test
  public void readsWhereTheCubeStandsOnConnect() {
    stateChr.value = AFTER_R;
    SmartCube cube = connect(stateService, controlService);
    assertEquals(CubeConnection.READY, cube.getConnection());
    assertEquals(R_FACELETS, cube.getCurrentState().getFacelets());
  }

  @Test
  public void reportsMovesStatesAndBattery() {
    stateChr.value = SOLVED;
    SmartCube cube = connect(stateService, controlService);
    List<String> heard = new ArrayList<>();
    cube.addMoveListener(move -> heard.add(move.getNotation()));
    cube.addStateListener(state -> heard.add(state.getFacelets()));

    stateChr.push(AFTER_R);
    assertEquals(Arrays.asList("R", R_FACELETS), heard);
    assertEquals(R_FACELETS, cube.getCurrentState().getFacelets());

    assertNull(cube.getBatteryLevel());
    cube.requestBattery();
    assertArrayEquals(new int[] {0xB5}, commandChr.written.get(0));
    answerChr.push(new int[] {0xB5, 64});
    assertEquals(Integer.valueOf(64), cube.getBatteryLevel());
  }

  @Test
  public void requestStateReadsItAgain() {
    stateChr.value = SOLVED;
    SmartCube cube = connect(stateService, controlService);
    stateChr.value = AFTER_R;
    cube.requestState();
    assertEquals(2, stateChr.reads);
    assertEquals(R_FACELETS, cube.getCurrentState().getFacelets());
  }

  @Test
  public void syncingToSolvedTellsTheCube() {
    stateChr.value = AFTER_R;
    SmartCube cube = connect(stateService, controlService);
    assertTrue(cube.supportsStateReset());
    cube.syncState(CubeState.SOLVED);
    assertArrayEquals(new int[] {0xA1}, commandChr.written.get(0));
    assertEquals(CubeState.SOLVED, cube.getCurrentState());
  }

  @Test
  public void aCubeWithoutTheControlServiceStillConnects() {
    stateChr.value = SOLVED;
    SmartCube cube = connect(stateService);
    assertEquals(CubeConnection.READY, cube.getConnection());
    assertFalse(cube.supportsStateReset());
    cube.requestBattery();
    assertNull(cube.getBatteryLevel());
  }

  @Test
  public void aMissingStateServiceFailsTheConnect() {
    try {
      connect(controlService);
      fail("expected the missing service to fail the connect");
    } catch (IllegalStateException expected) {
      assertTrue(expected.getMessage().contains("Giiker state"));
    }
  }
}
