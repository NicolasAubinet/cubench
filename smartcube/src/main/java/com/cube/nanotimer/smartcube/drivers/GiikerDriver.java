package com.cube.nanotimer.smartcube.drivers;

import com.cube.nanotimer.smartcube.SmartCube;
import com.cube.nanotimer.smartcube.driver.CubeAdvertisement;
import com.cube.nanotimer.smartcube.driver.CubeDriver;
import com.cube.nanotimer.smartcube.model.CubeBrand;
import com.cube.nanotimer.smartcube.model.DiscoveredCube;
import com.cube.nanotimer.smartcube.transport.BlePeripheral;
import java.util.Collections;
import java.util.List;

/**
 * Driver for the Giiker Super Cubes: the 3x3x3, also sold by Xiaomi as the Mi Smart Magic Cube, and
 * the 2x2x2, which speaks the same protocol with the edges missing.
 */
public final class GiikerDriver extends CubeDriver {

  public static final String STATE_SERVICE_UUID = "0000aadb-0000-1000-8000-00805f9b34fb";
  public static final String STATE_CHR_UUID = "0000aadc-0000-1000-8000-00805f9b34fb";

  /** Battery and reset: commands written to one characteristic, answered on the other. */
  public static final String CONTROL_SERVICE_UUID = "0000aaaa-0000-1000-8000-00805f9b34fb";
  public static final String CONTROL_READ_CHR_UUID = "0000aaab-0000-1000-8000-00805f9b34fb";
  public static final String CONTROL_WRITE_CHR_UUID = "0000aaac-0000-1000-8000-00805f9b34fb";

  private static final String XIAOMI_PREFIX = "Mi Smart Magic Cube";

  /** The 2x2x2, which nothing but its name tells from the 3x3x3. */
  private static final String TWO_BY_TWO_PREFIX = "Gi2";

  @Override
  public CubeBrand getBrand() {
    return CubeBrand.GIIKER;
  }

  @Override
  public List<String> getNamePrefixes() {
    return List.of("Gi", "Hi-", XIAOMI_PREFIX);
  }

  /** Not the control service: {@code aaaa} is a number anyone picks for a service of their own. */
  @Override
  public List<String> getServiceUuids() {
    return Collections.singletonList(STATE_SERVICE_UUID);
  }

  @Override
  public int getSize(CubeAdvertisement adv) {
    return adv.getName() != null && adv.getName().startsWith(TWO_BY_TWO_PREFIX) ? 2 : 3;
  }

  @Override
  public String getModelName(CubeAdvertisement adv) {
    if (getSize(adv) == 2) {
      return "Giiker Super Cube 2x2x2";
    }
    String name = adv.getName();
    return name != null && name.startsWith(XIAOMI_PREFIX) ? XIAOMI_PREFIX : "Giiker Super Cube";
  }

  @Override
  public SmartCube connect(BlePeripheral peripheral, CubeAdvertisement adv, String macAddress) {
    DiscoveredCube device = new DiscoveredCube(peripheral.getId(), peripheral.getName(),
        CubeBrand.GIIKER, getModelName(adv), macAddress, false, null, getSize(adv));
    GiikerCube cube =
        new GiikerCube(device, peripheral, new GiikerParser(device.getSize() == 2));
    try {
      cube.start();
    } catch (RuntimeException e) {
      // Hang up, or a retry stacks another connection on top of a half-open one.
      cube.disconnect();
      throw e;
    }
    return cube;
  }
}
