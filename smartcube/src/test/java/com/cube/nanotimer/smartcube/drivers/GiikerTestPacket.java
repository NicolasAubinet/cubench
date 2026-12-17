package com.cube.nanotimer.smartcube.drivers;

import com.cube.nanotimer.smartcube.cube.CubieCube;
import com.cube.nanotimer.smartcube.model.Face;

/**
 * Writes the packets a Giiker sends, for a cube turned in notation. The table this writes states by
 * is only as good as the decoder's own, so what pins both is the fixed packets in
 * {@link GiikerParserTest}, worked out from another implementation of the protocol.
 */
final class GiikerTestPacket {

  private static final int[][] CORNERS = {
    {26, 15, 29}, {20, 8, 9}, {18, 38, 6}, {24, 27, 44},
    {51, 35, 17}, {45, 11, 2}, {47, 0, 36}, {53, 42, 33},
  };
  private static final int[][] EDGES = {
    {25, 28}, {23, 12}, {19, 7}, {21, 41}, {32, 16}, {5, 10},
    {3, 37}, {30, 43}, {52, 34}, {48, 14}, {46, 1}, {50, 39},
  };
  private static final int[] TWIST_SIGN = {-1, 1, -1, 1, 1, -1, 1, -1};
  private static final int[] KEY = {
    176, 81, 104, 224, 86, 137, 237, 119, 38, 26, 193, 161, 210, 126, 150, 81, 93, 13,
    236, 249, 89, 235, 88, 24, 113, 81, 214, 131, 130, 199, 2, 169, 39, 165, 171, 41,
  };

  private GiikerTestPacket() {}

  /** A solved cube after {@code moves}, such as "R U2 F'". */
  static CubieCube cube(String moves) {
    CubieCube cube = new CubieCube();
    for (String move : moves.trim().split(" +")) {
      if (!move.isEmpty()) {
        for (int i = 0; i < (move.contains("2") ? 2 : 1); i++) {
          cube.applyMove(Face.valueOf(move.substring(0, 1)), move.endsWith("'"));
        }
      }
    }
    return cube;
  }

  /** The packet for a cube standing in {@code state}, {@code history} being its turns, newest first. */
  static int[] packet(CubieCube state, String... history) {
    String facelets = state.toFaceCube();
    int[] nibbles = new int[40];
    for (int slot = 0; slot < 8; slot++) {
      int found = find(facelets, CORNERS, slot);
      int twist = (3 + found % 3 * TWIST_SIGN[slot]) % 3;
      nibbles[slot] = found / 3 + 1;
      nibbles[8 + slot] = twist == 0 ? 3 : twist;
    }
    for (int slot = 0; slot < 12; slot++) {
      int found = find(facelets, EDGES, slot);
      nibbles[16 + slot] = found / 2 + 1;
      nibbles[28 + slot / 4] |= found % 2 << (3 - slot % 4);
    }
    for (int i = 0; i < history.length; i++) {
      nibbles[32 + i * 2] = "BDLURF".indexOf(history[i].charAt(0)) + 1;
      String amount = history[i].substring(1);
      nibbles[33 + i * 2] = amount.isEmpty() ? 1 : amount.equals("2") ? 2 : amount.equals("'") ? 3 : 9;
    }
    int[] packet = new int[20];
    for (int i = 0; i < 20; i++) {
      packet[i] = nibbles[i * 2] << 4 | nibbles[i * 2 + 1];
    }
    return packet;
  }

  /** The same packet as later firmware sends it, losing the two older turns. */
  static int[] scramble(int[] packet, int keys) {
    int[] out = packet.clone();
    for (int i = 0; i < 18; i++) {
      out[i] = (packet[i] - KEY[i + (keys >> 4)] - KEY[i + (keys & 0x0F)]) & 0xFF;
    }
    out[18] = 0xA7;
    out[19] = keys;
    return out;
  }

  /** {@code piece * stickers + orientation} for what is in {@code slot}. */
  private static int find(String facelets, int[][] slots, int slot) {
    int stickers = slots[slot].length;
    for (int piece = 0; piece < slots.length; piece++) {
      for (int orientation = 0; orientation < stickers; orientation++) {
        boolean matches = true;
        for (int i = 0; i < stickers; i++) {
          matches &= facelets.charAt(slots[slot][(i + orientation) % stickers])
              == "URFDLB".charAt(slots[piece][i] / 9);
        }
        if (matches) {
          return piece * stickers + orientation;
        }
      }
    }
    throw new IllegalArgumentException("No such piece in slot " + slot);
  }
}
