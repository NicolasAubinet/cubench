package com.cube.nanotimer.smartcube.step;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class CaseAlgorithmsTest {

  @Test
  public void listsTheRestOfTheVotesPastTheShownOnes() {
    for (String code : new String[] {"oll_1", "oll_27", "pll_jb", "pll_ra", "pair_4", "pair_a12"}) {
      // Every case lists each spelling: only the very same one is never offered twice
      for (CaseAlgorithms.Listed extra : CaseAlgorithms.more(code)) {
        for (CaseAlgorithms.Listed shown : CaseAlgorithms.shown(code)) {
          assertFalse(shown.getMoves().equals(extra.getMoves()));
        }
        assertTrue(CaseAlgorithms.solves(code, extra.getMoves()));
      }
    }
    assertFalse(CaseAlgorithms.more("pair_4").isEmpty());
    boolean spelling = false;
    for (CaseAlgorithms.Listed extra : CaseAlgorithms.more("oll_27")) {
      spelling |= CaseAlgorithms.sameTurning("oll_27", "R U R' U R U2 R'", extra.getMoves());
    }
    assertTrue("another spelling of the shown one is offered", spelling);
    assertTrue(CaseAlgorithms.more("pair_4_fl").isEmpty());
  }

  /** A rare short spelling on the sheet does not set the usual length (pair 21's R B U2 B' R'). */
  @Test
  public void measuresLengthAgainstTheAlgorithmsHoldingTheVotes() {
    assertEquals(7, CaseAlgorithms.read("pair_21", "U2 R U R' U R U' R'").getUsualMoves());
    assertEquals(7, CaseAlgorithms.read("pair_19", "U R U2 R' U R U' R'").getUsualMoves());
    assertEquals(12, CaseAlgorithms.read("oll_19", "S' R U R' S U' R' F R F'").getUsualMoves());
  }

  @Test
  public void pointsOutALastLayerAlgorithmHardlyAnybodyUses() {
    assertTrue(CaseAlgorithms.isWorthPointingOut("pll_jb", "R U2 R' U' R U2 L' U R' U' L"));
    assertFalse(CaseAlgorithms.isWorthPointingOut("pll_jb", "R U R' F' R U R' U' R' F R2 U' R'"));
  }

  @Test
  public void pointsOutAPairTurnedWithNoneOfItsAlgorithms() {
    assertTrue(CaseAlgorithms.isWorthPointingOut("pair_4", "R U2 R' U' R U R'"));
    assertFalse(CaseAlgorithms.isWorthPointingOut("pair_4", "R U R'"));
    assertFalse(CaseAlgorithms.isWorthPointingOut("pair_6", "R' U' R U' F' U F")); // a free slot
  }

  @Test
  public void showsAMirrorTheWayItWasTurned() {
    assertEquals("y M' U M2 U M2 U M' U2 M2",
        CaseAlgorithms.asAlgorithm("pll_z", "M' U M2 U M2 U M' U2 M2"));
  }

  @Test
  public void showsAMirrorFoldedIntoARowInTheHandItWasTurnedWith() {
    assertEquals("y R U' R U R' D R D' R U' D R2 U R2 D' R2",
        CaseAlgorithms.asAlgorithm("pll_v", "R U' R U R' D R D' R U' D R2 U R2 D' R2"));
  }

  @Test
  public void showsASpellingFoldedIntoARowOnTheFacesItWasTurnedOn() {
    assertEquals("R U B' U' R' U R B R'",
        CaseAlgorithms.asAlgorithm("oll_32", "R U B' U' R' U R B R'"));
  }

  @Test
  public void writesAMirrorTokenForToken() {
    assertEquals("l' U' L2 M x Lw'", AlgorithmForm.mirroredNotation("r U	R2 M x Rw"));
  }

  @Test
  public void pointsOutNothingWithoutACaseOrMoves() {
    assertFalse(CaseAlgorithms.isWorthPointingOut(null, "R U R'"));
    assertFalse(CaseAlgorithms.isWorthPointingOut("oll_27", " "));
  }

  /** A wide the frame made at a pair's last turn is no reason to read a spelling of another length. */
  @Test
  public void aSpellingOfAnotherLengthDoesNotWinOnAWide() {
    assertEquals("y' U' R' U2 R U' R' U R",
        CaseAlgorithms.asAlgorithm("pair_20", "U' L' U2 L U' r' F L"));
    assertEquals("d' L' U2 L U' L' U L",
        CaseAlgorithms.asAlgorithm("pair_20", "d' L' U2 L U' r' F L"));
    assertEquals("y' U' R' U R", CaseAlgorithms.asAlgorithm("pair_2", "U2 r' F L"));
  }

  /** A pair's r, l, f or b is the gyro frame flickering; a d or a slice is turned. */
  @Test
  public void aPairsSideWideIsNoEvidence() {
    assertEquals("U R U2 R' U R U' R'",
        CaseAlgorithms.asAlgorithm("pair_19", "U' L U2 L' U L U' r'"));
    assertEquals("U F' U' F d' F U F'",
        CaseAlgorithms.asAlgorithm("pair_36", "U2 R' U' R d' l F R'"));
  }

  /** Only a wide at a turn where a spelling has one says which spelling was turned. */
  @Test
  public void keepsAWideOnlyWhereASpellingHasOne() {
    assertTrue(CaseAlgorithms.keptWide("oll_51", "F y2 z R U R' U' R U R' U' f'"));
    assertFalse(CaseAlgorithms.keptWide("oll_51", "F U R U' R' U R U' R' F'"));
    // A perm, 2026-08-12: the l sits where no spelling has a wide
    assertFalse(CaseAlgorithms.keptWide("pll_aa", "U y' z' B' U y R' D2 R U' R' D2 l R"));
    assertTrue(CaseAlgorithms.keptWide("pair_6", "d R' U' R U2 R' U R"));
    assertFalse(CaseAlgorithms.keptWide("pair_19", "U' L U2 L' U L U' r'"));
  }

  /** A flicker that splits a turn changes the length; the wide still lines up from one end. */
  @Test
  public void linesAWideUpFromEitherEndPastASplitTurn() {
    // The l R at the end is the frame splitting R2 x'; the l' at the start is real
    assertTrue(CaseAlgorithms.keptWide("pll_aa", "U l' U R' D2 R U' R' D2 l R"));
    assertEquals("d R' U' R U2 R' U R",
        CaseAlgorithms.asAlgorithm("pair_6", "d U L' U' L U2 L' U L"));
  }

  @Test
  public void oneGripAllowsAnOpeningGripAndClosingRotationsOnly() {
    assertTrue(CaseAlgorithms.turnedInOneGrip("R U R' U R U2 R'"));
    assertTrue(CaseAlgorithms.turnedInOneGrip("y' x R' U R' D2 R U' R' D2 R2 x' y"));
    assertTrue(CaseAlgorithms.turnedInOneGrip("M2 U M U2 M' U M2"));
    assertFalse(CaseAlgorithms.turnedInOneGrip("y' L2 x' B' L x L S"));
    assertFalse(CaseAlgorithms.turnedInOneGrip("r U R' U' r' F R F'"));
    assertFalse(CaseAlgorithms.turnedInOneGrip("Rw U R' U' Rw' F R F'"));
    assertFalse(CaseAlgorithms.turnedInOneGrip("y x"));
    assertFalse(CaseAlgorithms.turnedInOneGrip(" "));
  }
}
