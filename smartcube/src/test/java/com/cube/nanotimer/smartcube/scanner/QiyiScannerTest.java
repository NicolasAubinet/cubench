package com.cube.nanotimer.smartcube.scanner;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.cube.nanotimer.smartcube.SmartCube;
import com.cube.nanotimer.smartcube.crypto.Aes128;
import com.cube.nanotimer.smartcube.cube.CubeStateCorrection;
import com.cube.nanotimer.smartcube.cube.CubieCube;
import com.cube.nanotimer.smartcube.drivers.QiyiDriver;
import com.cube.nanotimer.smartcube.drivers.QiyiParser;
import com.cube.nanotimer.smartcube.model.CubeBrand;
import com.cube.nanotimer.smartcube.model.CubeConnection;
import com.cube.nanotimer.smartcube.model.CubeMove;
import com.cube.nanotimer.smartcube.model.CubeState;
import com.cube.nanotimer.smartcube.model.DiscoveredCube;
import com.cube.nanotimer.smartcube.model.Face;
import com.cube.nanotimer.smartcube.transport.BleScanResult;
import com.cube.nanotimer.smartcube.transport.BleService;
import com.cube.nanotimer.smartcube.transport.BleUuid;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.junit.Test;

/**
 * Scan to connect to decode through the fake transport, the way {@link ScannerTest} does for the
 * MoYu: what differs between brands is the UUIDs and the packets, never the pipeline.
 */
public class QiyiScannerTest {

  private static final Aes128 AES = new Aes128(QiyiParser.FIXED_KEY);
  private static final String NAME = "QY-QYSC-1-ABCD";
  private static final String U_FACELETS =
      "UUUUUUUUUBBBRRRRRRRRRFFFFFFDDDDDDDDDFFFLLLLLLLLLBBBBBB";

  private FakeBle.Chr chr;

  private CubeScanner rig() {
    chr = new FakeBle.Chr(BleUuid.normalize(QiyiDriver.CHR_UUID));
    FakeBle.Service service = new FakeBle.Service(
        BleUuid.normalize(QiyiDriver.SERVICE_UUID), Collections.singletonList(chr));
    FakeBle.Peripheral peripheral =
        new FakeBle.Peripheral("dev1", NAME, Collections.singletonList(service));
    BleScanResult scanResult = new BleScanResult("dev1", NAME,
        Collections.singletonList(BleUuid.normalize(QiyiDriver.SERVICE_UUID)), null);
    return CubeScannerFactory.create(new FakeBle.Transport(peripheral, scanResult));
  }

  @Test
  public void scanConnectHelloThenDecodeMovesAndStates() {
    CubeScanner scanner = rig();

    List<DiscoveredCube> discovered = new ArrayList<>();
    scanner.scan(discovered::add);
    assertEquals(1, discovered.size());
    assertEquals(CubeBrand.QIYI, discovered.get(0).getBrand());
    assertEquals("QiYi Smart Cube", discovered.get(0).getModelName());
    assertFalse(discovered.get(0).needsMac()); // MAC derived from the name
    assertEquals("CC:A3:00:00:AB:CD", discovered.get(0).getMacAddress());

    SmartCube cube = scanner.connect(discovered.get(0));
    assertEquals(CubeConnection.READY, cube.getConnection());

    // The app must greet the cube first, or it never says anything.
    assertEquals(1, chr.written.size());
    int[] hello = unframe(chr.written.get(0));
    assertArrayEquals(new int[] {0xCD, 0xAB, 0x00, 0x00, 0xA3, 0xCC},
        Arrays.copyOfRange(hello, 13, 19));

    List<CubeState> states = new ArrayList<>();
    List<CubeMove> moves = new ArrayList<>();
    cube.addStateListener(states::add);
    cube.addMoveListener(moves::add);

    chr.push(cubeHello(CubeState.SOLVED_FACELETS));
    chr.push(stateChange(U_FACELETS, 8, false));

    assertEquals(CubeState.SOLVED, states.get(0));
    assertEquals(1, moves.size());
    assertEquals(Face.U, moves.get(0).getFace());
    assertFalse(moves.get(0).isPrime());
    assertEquals(U_FACELETS, states.get(states.size() - 1).getFacelets());
    assertEquals(U_FACELETS, cube.getCurrentState().getFacelets());
    assertEquals(Integer.valueOf(88), cube.getBatteryLevel());

    // The cube hello is acked; the app has stopped repeating its own hello.
    assertEquals(2, chr.written.size());
    cube.disconnect();
  }

  @Test
  public void aStateChangeNeedingAnAckIsAckedAndReadAsSolved() {
    CubeScanner scanner = rig();
    List<DiscoveredCube> discovered = new ArrayList<>();
    scanner.scan(discovered::add);
    SmartCube cube = scanner.connect(discovered.get(0));

    List<CubeState> states = new ArrayList<>();
    cube.addStateListener(states::add);

    chr.push(cubeHello(U_FACELETS));
    chr.push(stateChange(U_FACELETS, 8, true));

    assertEquals(CubeState.SOLVED, states.get(states.size() - 1));
    assertEquals(3, chr.written.size()); // hello + 2 acks
    cube.disconnect();
  }

  @Test
  public void recoveryNeverPublishesAnInferredFinishAtTheUsersSolvedReference() {
    CubeScanner scanner = rig();
    List<DiscoveredCube> discovered = new ArrayList<>();
    scanner.scan(discovered::add);
    SmartCube cube = scanner.connect(discovered.get(0));
    try {
      CubieCube reported = new CubieCube();
      reported.applyMove(Face.F, false);
      CubeStateCorrection captured = CubeStateCorrection.capturedFrom(new CubeState(reported.toFaceCube()));
      CubeStateCorrection restored = CubeStateCorrection.stored(captured.getFacelets());
      cube.setRecoveryCorrection(restored);
      reported.applyMove(Face.L, true);
      chr.push(cubeHello(reported.toFaceCube()));

      List<CubeState> states = new ArrayList<>();
      cube.addStateListener(state -> states.add(restored.apply(state)));
      reported.applyMove(Face.R, false);
      reported.applyMove(Face.L, false);
      chr.push(stateChange(reported.toFaceCube(), 2, false)); // only L was named
      assertEquals(2, states.size());
      assertFalse(states.get(0).isSolved());
      assertFalse(states.get(1).isSolved());
      assertEquals(reported.toFaceCube(), cube.getCurrentState().getFacelets());

      reported.applyMove(Face.R, true);
      chr.push(stateChange(reported.toFaceCube(), 3, false, 2200));
      assertEquals(CubeState.SOLVED, states.get(2));
    } finally {
      cube.disconnect();
    }
  }

  @Test
  public void aFirmwareFinishCanStillBeOneTurnShortOfTheUsersFinish() throws InterruptedException {
    CubeScanner scanner = rig();
    List<DiscoveredCube> discovered = new ArrayList<>();
    scanner.scan(discovered::add);
    SmartCube cube = scanner.connect(discovered.get(0));
    try {
      chr.push(cubeHello(U_FACELETS));
      CubeStateCorrection correction = CubeStateCorrection.capturedFrom(cube.getCurrentState());
      cube.setRecoveryCorrection(correction);
      BlockingQueue<int[]> writes = new LinkedBlockingQueue<>();
      chr.onWrite = writes::add;
      chr.push(stateChange(CubeState.SOLVED_FACELETS, 7, true));
      assertEquals(QiyiParser.OP_STATE_CHANGE, unframe(writes.remove())[2]);
      assertFalse(correction.apply(cube.getCurrentState()).isSolved());
      assertArrayEquals(new QiyiParser(new int[6]).encodeRequestState(),
          writes.poll(2, TimeUnit.SECONDS));
      chr.push(snapshot(QiyiParser.OP_CURRENT_STATE, U_FACELETS, 2160));
      assertTrue(correction.apply(cube.getCurrentState()).isSolved());
      assertNull(writes.poll(400, TimeUnit.MILLISECONDS));
    } finally {
      cube.disconnect();
    }
  }

  @Test
  public void aSolvingNotificationCancelsAllOutstandingPolls() throws InterruptedException {
    CubeScanner scanner = rig();
    List<DiscoveredCube> discovered = new ArrayList<>();
    scanner.scan(discovered::add);
    SmartCube cube = scanner.connect(discovered.get(0));
    try {
      chr.push(cubeHello(CubeState.SOLVED_FACELETS));
      BlockingQueue<int[]> writes = new LinkedBlockingQueue<>();
      chr.onWrite = writes::add;
      chr.push(stateChange(U_FACELETS, 8, false));
      chr.push(stateChange(CubeState.SOLVED_FACELETS, 7, true, 2100));
      assertEquals(QiyiParser.OP_STATE_CHANGE, unframe(writes.remove())[2]); // ACK
      assertNull(writes.poll(400, TimeUnit.MILLISECONDS));
    } finally {
      cube.disconnect();
    }
  }

  @Test
  public void aQuietCubeGetsAnotherChanceIfTheEarlyPollWasBeforeTheTurn() throws InterruptedException {
    CubeScanner scanner = rig();
    List<DiscoveredCube> discovered = new ArrayList<>();
    scanner.scan(discovered::add);
    SmartCube cube = scanner.connect(discovered.get(0));
    try {
      chr.push(cubeHello(CubeState.SOLVED_FACELETS));
      BlockingQueue<int[]> writes = new LinkedBlockingQueue<>();
      chr.onWrite = writes::add;
      List<CubeMove> moves = new ArrayList<>();
      cube.addMoveListener(moves::add);
      chr.push(stateChange(U_FACELETS, 8, false));
      int[] request = new QiyiParser(new int[6]).encodeRequestState();
      assertArrayEquals(request, writes.poll(2, TimeUnit.SECONDS));
      chr.push(snapshot(QiyiParser.OP_CURRENT_STATE, U_FACELETS, 2160));
      assertArrayEquals(request, writes.poll(2, TimeUnit.SECONDS));
      chr.push(snapshot(QiyiParser.OP_CURRENT_STATE, CubeState.SOLVED_FACELETS, 2400));
      chr.push(stateChange(CubeState.SOLVED_FACELETS, 7, true, 2240));
      assertEquals(QiyiParser.OP_STATE_CHANGE, unframe(writes.remove())[2]);
      assertEquals(2, moves.size());
      assertEquals("U'", moves.get(1).getNotation());
      assertEquals(CubeState.SOLVED, cube.getCurrentState());
    } finally {
      cube.disconnect();
    }
  }

  /** The cube is mute until greeted, so anything it says at all is proof the hello landed. */
  @Test
  public void anyMessageStopsTheHelloLoopNotJustTheHelloReply() {
    CubeScanner scanner = rig();
    List<DiscoveredCube> discovered = new ArrayList<>();
    scanner.scan(discovered::add);
    SmartCube cube = scanner.connect(discovered.get(0));
    assertEquals(1, chr.written.size()); // the hello

    // A turn made during the handshake: its state change beats the hello reply back.
    chr.push(stateChange(U_FACELETS, 8, false));

    assertEquals(U_FACELETS, cube.getCurrentState().getFacelets());
    assertEquals(1, chr.written.size()); // nothing further written: not acked, and not re-greeted
    cube.disconnect();
  }

  @Test
  public void aMissingServiceFailsTheConnectAndHangsUpTheLink() {
    FakeBle.Peripheral peripheral =
        new FakeBle.Peripheral("dev1", NAME, Collections.<BleService>emptyList());
    CubeScanner scanner = CubeScannerFactory.create(new FakeBle.Transport(
        peripheral, new BleScanResult("dev1", NAME, null, null)));
    List<DiscoveredCube> discovered = new ArrayList<>();
    scanner.scan(discovered::add);

    try {
      scanner.connect(discovered.get(0));
      fail("expected the missing service to fail the connect");
    } catch (IllegalStateException expected) {
      assertTrue(expected.getMessage().contains("QiYi service"));
    }
  }

  // ---- fixtures ----------------------------------------------------------------------------

  // Content layout: opcode, 4-byte big-endian tick count, 27 state bytes, move, battery.
  private static int[] cubeHello(String facelets) {
    return snapshot(QiyiParser.OP_CUBE_HELLO, facelets, 1000);
  }

  private static int[] snapshot(int opcode, String facelets, int ticks) {
    int[] content = new int[34];
    content[0] = opcode;
    content[3] = ticks >> 8;
    content[4] = ticks & 0xFF;
    System.arraycopy(stateBytes(facelets), 0, content, 5, 27);
    content[33] = 88; // battery
    return frame(content);
  }

  /** The state change runs on past the battery to a needs-ACK flag 55 spare bytes later. */
  private static int[] stateChange(String facelets, int move, boolean needsAck) {
    return stateChange(facelets, move, needsAck, 2000);
  }

  private static int[] stateChange(String facelets, int move, boolean needsAck, int ticks) {
    int[] content = new int[90];
    content[0] = QiyiParser.OP_STATE_CHANGE;
    content[3] = ticks >> 8;
    content[4] = ticks & 0xFF;
    System.arraycopy(stateBytes(facelets), 0, content, 5, 27);
    content[32] = move;
    content[33] = 88; // battery
    content[89] = needsAck ? 1 : 0;
    return frame(content);
  }

  private static int[] stateBytes(String facelets) {
    int[] out = new int[27];
    for (int i = 0; i < 27; i++) {
      out[i] = "LRDUFB".indexOf(facelets.charAt(i * 2))
          | ("LRDUFB".indexOf(facelets.charAt(i * 2 + 1)) << 4);
    }
    return out;
  }

  private static int[] frame(int[] content) {
    int length = content.length + 4;
    int[] msg = new int[(length + 15) / 16 * 16];
    msg[0] = 0xFE;
    msg[1] = length;
    System.arraycopy(content, 0, msg, 2, content.length);
    int crc = QiyiParser.crc16Modbus(msg, length - 2);
    msg[length - 2] = crc & 0xFF;
    msg[length - 1] = crc >> 8;
    return mapBlocks(msg, true);
  }

  private static int[] unframe(int[] raw) {
    return mapBlocks(raw, false);
  }

  private static int[] mapBlocks(int[] data, boolean encrypt) {
    int[] out = data.clone();
    int[] block = new int[16];
    for (int off = 0; off + 16 <= out.length; off += 16) {
      System.arraycopy(out, off, block, 0, 16);
      System.arraycopy(encrypt ? AES.encrypt(block) : AES.decrypt(block), 0, out, off, 16);
    }
    return out;
  }
}
