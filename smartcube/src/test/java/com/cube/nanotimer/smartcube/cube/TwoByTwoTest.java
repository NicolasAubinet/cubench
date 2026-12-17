package com.cube.nanotimer.smartcube.cube;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.cube.nanotimer.smartcube.model.Face;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.Test;

public class TwoByTwoTest {

  private static CubieCube turned(String moves) {
    CubieCube cube = new CubieCube();
    for (String move : moves.trim().split(" +")) {
      for (int i = 0; !move.isEmpty() && i < (move.endsWith("2") ? 2 : 1); i++) {
        cube.applyMove(Face.valueOf(move.substring(0, 1)), move.endsWith("'"));
      }
    }
    return cube;
  }

  private static String between(String from, String to, int max) {
    List<TwoByTwo.Quarter> turns = TwoByTwo.turnsBetween(turned(from), turned(to), max);
    if (turns == null) {
      return null;
    }
    List<String> names = new ArrayList<>();
    for (TwoByTwo.Quarter turn : turns) {
      names.add(turn.getFace() + (turn.isPrime() ? "'" : ""));
    }
    return String.join(" ", names);
  }

  @Test
  public void oppositeFacesTurnTheSameCube() {
    assertTrue(TwoByTwo.same(turned("U"), turned("D")));
    assertTrue(TwoByTwo.same(turned("R'"), turned("L'")));
    assertTrue(TwoByTwo.same(turned("F2"), turned("B2")));
    assertFalse(TwoByTwo.same(turned("U"), turned("D'")));
    assertFalse(TwoByTwo.same(turned("U"), turned("R")));
  }

  @Test
  public void solvedHoweverItIsHeld() {
    assertTrue(TwoByTwo.isSolved(turned("")));
    assertTrue(TwoByTwo.isSolved(turned("R L' U D'"))); // x y
    assertFalse(TwoByTwo.isSolved(turned("R")));
    assertFalse(TwoByTwo.isSolved(turned("R L")));
  }

  /** The T perm moves two corners, the U perm none: to a 2x2x2 that one never happened. */
  @Test
  public void edgesDoNotCount() {
    assertTrue(TwoByTwo.isSolved(turned("R U' R U R U R U' R' U' R2")));
    assertFalse(TwoByTwo.isSolved(turned("R U R' U' R' F R2 U' R' U' R U R' F'")));
  }

  @Test
  public void theHeldCornerIsHomeAfterAnyTurns() {
    Random random = new Random(7);
    CubieCube cube = new CubieCube();
    for (int i = 0; i < 500; i++) {
      cube.applyMove(Face.values()[random.nextInt(6)], random.nextBoolean());
      CubieCube held = TwoByTwo.held(cube);
      assertTrue(TwoByTwo.same(cube, held));
      assertEquals(held, TwoByTwo.held(held));
      // The stickers of the down, back, left corner, as 54 facelets number them.
      String facelets = held.toFaceCube();
      assertEquals("DBL", "" + facelets.charAt(33) + facelets.charAt(53) + facelets.charAt(42));
    }
  }

  @Test
  public void findsTheTurnsBetweenTwoStates() {
    assertEquals("", between("R U", "R U", 1));
    assertEquals("F'", between("R U", "R U F'", 1));
    assertEquals("R R", between("U", "U R2", 1));
    assertEquals("R U'", between("F", "F R U'", 3));
    assertEquals("R U F'", between("F2", "F2 R U F'", 3));
    assertNull(between("", "R U F'", 2));
  }

  /** Turned on the left, the cube has gone round under the hands: what follows is renamed with it. */
  @Test
  public void namesTurnsOfTheFarHalvesByTheNearOnes() {
    assertEquals("R", between("", "L", 1));
    assertEquals("U", between("R", "R D", 1));
  }
}
