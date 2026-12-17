package com.cube.nanotimer.smartcube.drivers;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.cube.nanotimer.smartcube.driver.CubeAdvertisement;
import java.util.List;
import org.junit.Test;

public class GiikerDriverTest {

  private final GiikerDriver driver = new GiikerDriver();

  private static CubeAdvertisement named(String name, String... services) {
    return new CubeAdvertisement("x", name, List.of(services), null);
  }

  @Test
  public void claimsTheNamesTheCubeIsSoldUnder() {
    for (String name : List.of("GiC12345", "GiS12345", "Hi-G1234", "Mi Smart Magic Cube")) {
      assertTrue(name, driver.matches(named(name)));
      assertFalse(name, driver.needsExplicitMac(named(name)));
    }
  }

  @Test
  public void claimsANamelessCubeByItsStateService() {
    assertTrue(driver.matches(named(null, GiikerDriver.STATE_SERVICE_UUID)));
    assertTrue(driver.matches(named(null, "AADB")));
  }

  @Test
  public void leavesTheTwoByTwoOutWhateverItAdvertises() {
    assertFalse(driver.matches(named("Gi2ABCDE")));
    assertFalse(driver.matches(named("Gi2ABCDE", GiikerDriver.STATE_SERVICE_UUID)));
  }

  @Test
  public void leavesOtherDevicesAlone() {
    assertFalse(driver.matches(named("GAN-1234")));
    assertFalse(driver.matches(named("Mi Band 7")));
    assertFalse(driver.matches(named("sensor", GiikerDriver.CONTROL_SERVICE_UUID)));
  }

  @Test
  public void namesTheModel() {
    assertEquals("Giiker Super Cube", driver.getModelName(named("GiC12345")));
    assertEquals("Giiker Super Cube", driver.getModelName(named(null)));
    assertEquals("Mi Smart Magic Cube", driver.getModelName(named("Mi Smart Magic Cube")));
  }
}
