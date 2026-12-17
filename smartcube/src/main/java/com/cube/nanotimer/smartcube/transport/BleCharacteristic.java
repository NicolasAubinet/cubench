package com.cube.nanotimer.smartcube.transport;

import java.util.function.Consumer;

public interface BleCharacteristic {

  String getUuid();

  /** Subscribe to notification/indication values pushed by the peripheral. */
  void addValueListener(Consumer<int[]> onValue);

  void enableNotifications();

  /**
   * Ask for the current value, delivered to the value listeners as a notification would be. Queued
   * behind whatever was asked before it, and answered by silence where it cannot be read.
   */
  void read();

  void write(int[] data);
}
