package com.cube.nanotimer.smartcube.cube;

import com.cube.nanotimer.smartcube.model.Face;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * A 2x2x2 read as the corners of a {@link CubieCube}, whose edges then mean nothing.
 *
 * <p>With no centres to say which way up it is, a 2x2x2 turned on one face is the same cube as one
 * turned on the opposite face and held differently. So two states are the same cube when some
 * rotation takes one to the other, and every state has one way of being held that stands for all 24:
 * the one with the corner at the back, left and bottom home. That corner stays put through U, R and
 * F, which is what 2x2x2 scrambles are written in, so a cube followed this way is described in the
 * frame its solver is reading the scramble in.
 */
public final class TwoByTwo {

  /** The corner that is held still: down, back, left. */
  private static final int HELD = 6;

  private static final Face[] FACES = {Face.U, Face.R, Face.F};

  /** The 24 ways of holding a cube, as what each does to the corners. */
  private static final List<CubieCube> ROTATIONS = rotations();

  private TwoByTwo() {}

  /** {@code cube} held with its back, left and bottom corner home, the edges solved. */
  public static CubieCube held(CubieCube cube) {
    for (CubieCube rotation : ROTATIONS) {
      int[][] corners = corners(cube.multiply(rotation));
      if (corners[0][HELD] == HELD && corners[1][HELD] == 0) {
        CubieCube held = new CubieCube();
        held.fromPermutation(corners[0], corners[1],
            new int[] {0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11}, new int[12]);
        return held;
      }
    }
    throw new IllegalArgumentException("Not a cube: " + cube.toFaceCube());
  }

  /** Whether the two are the same cube, however each is held. */
  public static boolean same(CubieCube a, CubieCube b) {
    return held(a).equals(held(b));
  }

  public static boolean isSolved(CubieCube cube) {
    return held(cube).isSolved();
  }

  /**
   * The shortest way from one state to the other in turns of U, R and F, or null where it takes more
   * than {@code max}. Spelled as quarter turns, a half turn being the same face twice.
   */
  public static List<Quarter> turnsBetween(CubieCube from, CubieCube to, int max) {
    CubieCube start = held(from);
    CubieCube end = held(to);
    for (int length = 0; length <= max; length++) {
      List<Quarter> turns = new ArrayList<>();
      if (search(start, end, length, null, turns)) {
        return turns;
      }
    }
    return null;
  }

  /** One quarter turn. */
  public static final class Quarter {
    private final Face face;
    private final boolean prime;

    Quarter(Face face, boolean prime) {
      this.face = face;
      this.prime = prime;
    }

    public Face getFace() {
      return face;
    }

    public boolean isPrime() {
      return prime;
    }
  }

  private static boolean search(CubieCube at, CubieCube end, int left, Face last,
      List<Quarter> turns) {
    if (left == 0) {
      return sameCorners(at, end);
    }
    for (Face face : FACES) {
      if (face == last) {
        continue;
      }
      CubieCube turned = at.multiply(new CubieCube());
      for (int quarters = 1; quarters <= 3; quarters++) {
        turned.applyMove(face, false);
        int size = turns.size();
        turns.add(new Quarter(face, quarters == 3));
        if (quarters == 2) {
          turns.add(new Quarter(face, false));
        }
        if (search(turned, end, left - 1, face, turns)) {
          return true;
        }
        turns.subList(size, turns.size()).clear();
      }
    }
    return false;
  }

  private static boolean sameCorners(CubieCube a, CubieCube b) {
    return Arrays.deepEquals(corners(a), corners(b));
  }

  /** Which corner is in each slot, and how it is twisted. */
  private static int[][] corners(CubieCube cube) {
    int[] pieces = new int[8];
    int[] twists = new int[8];
    cube.toPermutation(pieces, twists, new int[12], new int[12]);
    return new int[][] {pieces, twists};
  }

  /** Two opposite faces turned the same way round carry all the corners with them, as a rotation. */
  private static List<CubieCube> rotations() {
    List<CubieCube> found = new ArrayList<>();
    found.add(new CubieCube());
    for (int i = 0; i < found.size(); i++) {
      for (Face[] axis : new Face[][] {{Face.R, Face.L}, {Face.U, Face.D}}) {
        CubieCube next = found.get(i).multiply(new CubieCube());
        next.applyMove(axis[0], false);
        next.applyMove(axis[1], true);
        boolean known = false;
        for (CubieCube rotation : found) {
          known |= sameCorners(rotation, next);
        }
        if (!known) {
          found.add(next);
        }
      }
    }
    return Collections.unmodifiableList(found);
  }
}
