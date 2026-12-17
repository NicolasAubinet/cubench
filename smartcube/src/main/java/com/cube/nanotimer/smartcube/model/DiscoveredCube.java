package com.cube.nanotimer.smartcube.model;

/** A cube found during a scan, before connecting. */
public final class DiscoveredCube {

  private final String id;
  private final String name;
  private final CubeBrand brand;
  private final String modelName;
  private final String macAddress;
  private final boolean needsMac;
  private final Integer rssi;
  private final int size;

  public DiscoveredCube(String id, String name, CubeBrand brand, String modelName,
      String macAddress, boolean needsMac) {
    this(id, name, brand, modelName, macAddress, needsMac, null);
  }

  public DiscoveredCube(String id, String name, CubeBrand brand, String modelName,
      String macAddress, boolean needsMac, Integer rssi) {
    this(id, name, brand, modelName, macAddress, needsMac, rssi, 3);
  }

  public DiscoveredCube(String id, String name, CubeBrand brand, String modelName,
      String macAddress, boolean needsMac, Integer rssi, int size) {
    this.id = id;
    this.name = name;
    this.brand = brand;
    this.modelName = modelName;
    this.macAddress = macAddress;
    this.needsMac = needsMac;
    this.rssi = rssi;
    this.size = size;
  }

  /** Platform BLE id (not the MAC — the MAC may still need deriving). */
  public String getId() {
    return id;
  }

  public String getName() {
    return name;
  }

  public CubeBrand getBrand() {
    return brand;
  }

  /** Human-readable model label (e.g. "MoYu WeiLong V11 AI"), from the driver. */
  public String getModelName() {
    return modelName;
  }

  /** The cube's MAC address when the driver could derive it, else null. */
  public String getMacAddress() {
    return macAddress;
  }

  /** True when a MAC must be supplied because it couldn't be derived automatically. */
  public boolean needsMac() {
    return needsMac;
  }

  /**
   * Signal strength of the advertisement this cube was found in, in dBm, or null when the scan
   * didn't report one. Only meaningful while scanning — it is not refreshed after connecting.
   */
  public Integer getRssi() {
    return rssi;
  }

  /**
   * How many layers the cube has: 3, or 2 for a 2x2x2. A 2x2x2 reports its turns and states as a
   * 3x3x3 whose edges mean nothing, so what reads them has to ask.
   */
  public int getSize() {
    return size;
  }

  @Override
  public String toString() {
    return "DiscoveredCube(" + name + ", " + modelName + ")";
  }
}
