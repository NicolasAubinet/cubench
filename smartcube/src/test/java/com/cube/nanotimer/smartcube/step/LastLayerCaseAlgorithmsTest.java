package com.cube.nanotimer.smartcube.step;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.Test;

/**
 * What makes a table taken off a website safe to ship: every algorithm in it is applied to a solved
 * cube backwards and handed to {@link LastLayerCases}, which must name the case it is filed under.
 * A mistyped turn, a dropped prime or a row filed against the wrong case all land somewhere else and
 * fail here rather than in front of someone trying to learn it.
 *
 * <p>The vote counts cannot be checked this way, and are not: they only ever decide the order and
 * how many of the algorithms are shown.
 */
public class LastLayerCaseAlgorithmsTest {

  /** The last layer is up, so the cross is on D. */
  private static final int CROSS = Cubies.D;

  /** The stickers the picture shows: the nine cells of the layer, then the twelve down its sides. */
  private static final int[] LAYER = {
    0, 1, 2, 3, 4, 5, 6, 7, 8, 45, 46, 47, 9, 10, 11, 18, 19, 20, 36, 37, 38,
  };

  /** A permutation is solved whichever way the layer is left facing. */
  private static final String[] AUFS = {"", "U", "U2", "U'"};

  @Test
  public void everyAlgorithmSolvesTheCaseItIsFiledUnder() {
    List<String> wrong = new ArrayList<String>();
    for (String[] row : LastLayerCaseAlgorithms.rows()) {
      String named;
      try {
        named = nameOf(row[0], Notation.caseState(row[1]));
      } catch (RuntimeException e) {
        named = e.getClass().getSimpleName() + ": " + e.getMessage();
      }
      if (!row[0].equals(named)) {
        wrong.add(row[0] + " | " + row[1] + " | landed on " + named);
      }
    }
    assertEquals(join(wrong), 0, wrong.size());
  }

  @Test
  public void namesOnlyCasesThereAreScramblesFor() {
    Set<String> cases = new HashSet<String>(LastLayerScrambles.cases());
    for (String[] row : LastLayerCaseAlgorithms.rows()) {
      assertTrue(row[0], cases.contains(row[0]));
    }
  }

  @Test
  public void hasAtLeastOneAlgorithmForEveryCase() {
    for (String code : LastLayerScrambles.cases()) {
      assertFalse(code, LastLayerCaseAlgorithms.forCase(code).isEmpty());
    }
  }

  /** Most used first, and never anything but the first one recommended. */
  @Test
  public void putsTheMostUsedFirst() {
    for (String code : LastLayerScrambles.cases()) {
      List<LastLayerCaseAlgorithms.Algorithm> shown = LastLayerCaseAlgorithms.listed(code);
      int previous = shown.get(0).getShare();
      for (int i = 1; i < shown.size(); i++) {
        assertFalse(code, shown.get(i).isRecommended());
        assertTrue(code, shown.get(i).getShare() <= previous);
        previous = shown.get(i).getShare();
      }
    }
  }

  /** A case the world is split on is not handed a recommendation it does not have. */
  @Test
  public void recommendsOnlyWhereTheVoteIsNotClose() {
    // OLL 13's top two are level; the Na's first is more than twice its second.
    assertFalse(LastLayerCaseAlgorithms.listed("oll_13").get(0).isRecommended());
    assertTrue(LastLayerCaseAlgorithms.listed("pll_na").get(0).isRecommended());
    // Nothing to be clearer than, so nothing is claimed.
    List<LastLayerCaseAlgorithms.Algorithm> alone = LastLayerCaseAlgorithms.listed("pll_jb");
    assertEquals(1, alone.size());
    assertFalse(alone.get(0).isRecommended());
  }

  /** What guards an algorithm a user types in: it has to solve the case it is being filed under. */
  @Test
  public void acceptsOnlyAnAlgorithmThatSolvesTheCase() {
    assertTrue(LastLayerCaseAlgorithms.solves("oll_27", "R U R' U R U2 R'"));
    assertTrue(LastLayerCaseAlgorithms.solves("pll_t", "R U R' U' R' F R2 U' R' U' R U R' F'"));
    // Right algorithm, wrong case.
    assertFalse(LastLayerCaseAlgorithms.solves("oll_26", "R U R' U R U2 R'"));
    // An OLL is done when the layer is oriented, so another correct algorithm still passes.
    assertTrue(LastLayerCaseAlgorithms.solves("oll_27", "y' R' U2 R U R' U R"));
    assertFalse(LastLayerCaseAlgorithms.solves("oll_27", "R U R' U R U2 R"));
    // An OLL moving pieces the way Ab does is not an Ab: a PLL must leave the layer oriented.
    assertFalse(LastLayerCaseAlgorithms.solves("pll_ab", "r U R' U' r' F R F'"));
    // Swapping two F2L edges breaks what an algorithm must keep, whatever the layer shows.
    assertFalse(LastLayerCaseAlgorithms.solves("pll_skip", "M2 U2 M2 U2"));
    assertFalse(LastLayerCaseAlgorithms.solves("oll_27", "R U R' banana"));
    assertFalse(LastLayerCaseAlgorithms.solves("oll_27", ""));
    assertFalse(LastLayerCaseAlgorithms.solves("oll_27", null));
    assertFalse(LastLayerCaseAlgorithms.solves(null, "R U R' U R U2 R'"));
  }

  /** Every algorithm on file passes the check the user's own entries are put through. */
  @Test
  public void acceptsEveryAlgorithmItAlreadyHolds() {
    for (String[] row : LastLayerCaseAlgorithms.rows()) {
      assertTrue(row[0] + " | " + row[1], LastLayerCaseAlgorithms.solves(row[0], row[1]));
    }
  }

  /** Listed until most of the votes are held, and not one spelling further but those tied. */
  @Test
  public void listsTheFewestAlgorithmsHoldingMostOfTheVotes() {
    for (String code : LastLayerScrambles.cases()) {
      List<LastLayerCaseAlgorithms.Algorithm> listed = LastLayerCaseAlgorithms.listed(code);
      List<LastLayerCaseAlgorithms.Algorithm> rest = LastLayerCaseAlgorithms.unshown(code);
      int held = 0;
      for (LastLayerCaseAlgorithms.Algorithm algorithm : listed) {
        held += algorithm.getShare();
      }
      int last = listed.get(listed.size() - 1).getShare();
      int beforeLast = held;
      for (int i = listed.size() - 1; i >= 0 && listed.get(i).getShare() == last; i--) {
        beforeLast -= last; // a tie at the line comes in whole
      }
      boolean cut = !rest.isEmpty() && rest.get(0).getShare() <= AlgorithmList.SHOWN_SHARE;
      assertTrue(code + " holds " + held, cut || held >= AlgorithmList.COVERED_VOTES - 2);
      for (LastLayerCaseAlgorithms.Algorithm left : rest) {
        assertTrue(code + " left off " + left.getMoves(),
            left.getShare() <= listed.get(listed.size() - 1).getShare());
      }
      assertTrue(code + " already held " + beforeLast, beforeLast < AlgorithmList.COVERED_VOTES + 2);
    }
  }

  @Test
  public void standardTakesUpToSixtyPercentThenWhatIsCloseBehind() {
    assertEquals(4, AlgorithmList.standardCount(Arrays.asList(40, 20, 17, 14, 8, 5), 104));
    assertEquals(8, AlgorithmList.standardCount(
        Arrays.asList(12, 12, 11, 10, 10, 9, 8, 8, 3, 2), 85));
  }

  @Test
  public void standardIsNotDraggedInByATopJustShortOfTheFill() {
    assertEquals(1, AlgorithmList.standardCount(Arrays.asList(53, 7, 5, 5, 4, 3, 2, 1), 100));
    assertEquals(1, AlgorithmList.standardCount(Arrays.asList(41, 8, 8, 7, 5, 4), 73));
  }

  @Test
  public void standardKeepsAQuarterOfTheVotesWhateverTheTop() {
    assertEquals(2, AlgorithmList.standardCount(Arrays.asList(64, 36), 100));
  }

  @Test
  public void standardDoesNotSlideDownAGentleTail() {
    assertEquals(4, AlgorithmList.standardCount(Arrays.asList(35, 18, 13, 9, 7, 5, 3), 90));
  }

  @Test
  public void standardKeepsSplitCasesWhole() {
    assertEquals(4, AlgorithmList.standardCount(Arrays.asList(29, 26, 23, 22), 100));
    assertEquals(2, AlgorithmList.standardCount(Arrays.asList(35, 32, 17, 16), 100));
  }

  /** Ga perm's second algorithm (14%) stays on show as a choice but is not standard. */
  @Test
  public void listsAnAlgorithmThatIsNotStandard() {
    String second = "R2 u R' U R' U' R u' R2 F' U F";
    assertEquals(second, LastLayerCaseAlgorithms.listed("pll_ga").get(1).getMoves());
    assertTrue(LastLayerCaseAlgorithms.read("pll_ga", second).isUnusual());
    assertFalse(LastLayerCaseAlgorithms.read("pll_ga", "R2 U R' U R' U' R U' R2 D U' R' U R D'")
        .isUnusual());
  }

  /** A case everyone solves the same way is listed one way, whatever else is on file. */
  @Test
  public void listsOneAlgorithmForACaseWithOneAnswer() {
    assertEquals(1, LastLayerCaseAlgorithms.listed("pll_jb").size());
    assertEquals(1, LastLayerCaseAlgorithms.listed("oll_46").size());
    assertTrue(LastLayerCaseAlgorithms.listed("pll_ua").size() > 1);
  }

  /**
   * What the picture beside them promises: every algorithm of a case is written for the cube held
   * one way, so the reader turns nothing between recognising the case and starting. The first one is
   * the one {@link LastLayerDiagram} draws, so the rest are held to it.
   */
  @Test
  public void writesEveryAlgorithmForThePicture() {
    List<String> wrong = new ArrayList<String>();
    String code = null;
    String picture = null;
    for (String[] row : LastLayerCaseAlgorithms.rows()) {
      if (!row[0].equals(code)) {
        code = row[0];
        picture = Notation.caseState(row[1]);
      } else if (!worksFrom(picture, row[1], code.startsWith("oll_"))) {
        wrong.add(code + " | " + row[1]);
      }
    }
    assertEquals(join(wrong), 0, wrong.size());
  }

  /** A turn of the cube before the most used algorithm would be a turn of the picture. */
  @Test
  public void turnsNothingBeforeTheFirstAlgorithm() {
    String code = null;
    for (String[] row : LastLayerCaseAlgorithms.rows()) {
      if (row[0].equals(code)) {
        continue;
      }
      code = row[0];
      assertFalse(code + " | " + row[1], row[1].split(" ")[0].matches("y('|2)?"));
    }
  }

  /**
   * Whether an algorithm does its job on the case as it is drawn: an orientation has to find the
   * same stickers facing up, and a permutation the same pieces in the same places. An orientation is
   * held to where the layer starts rather than where it ends, since it is the picture it has to
   * agree with; a permutation may leave the layer facing any way it likes.
   */
  /** Every algorithm on file is recognised from its own moves, which is the floor for the rest. */
  @Test
  public void recognisesEveryAlgorithmItHolds() {
    List<String> missed = new ArrayList<String>();
    for (String[] row : LastLayerCaseAlgorithms.rows()) {
      LastLayerCaseAlgorithms.Algorithm matched = LastLayerCaseAlgorithms.matching(row[0], row[1]);
      if (matched == null || !(sameAlgorithm(matched.getMoves(), row[1])
          || mirrorOf(matched.getMoves(), row[1]))) {
        missed.add(row[0] + " | " + row[1] + " | read as "
            + (matched == null ? "none of them" : matched.getMoves()));
      }
    }
    assertEquals(join(missed), 0, missed.size());
  }

  /** What an execution actually looks like: aligned, held somewhere, and turned into the next case. */
  @Test
  public void recognisesOneThroughAnAlignmentAndAGrip() {
    String tperm = "R U R' U' R' F R2 U' R' U' R U R' F'";
    assertNotNull(LastLayerCaseAlgorithms.matching("pll_t", "U " + tperm + " U2"));
    assertNotNull(LastLayerCaseAlgorithms.matching("pll_t", "y2 " + tperm));
    assertNotNull(LastLayerCaseAlgorithms.matching("pll_t", "U' y " + tperm + " y' U"));
    // The regrip in the middle of it, turned back before the algorithm goes on.
    assertNotNull(LastLayerCaseAlgorithms.matching("pll_t", "R U R' U' R' F R2 U' R' U' R U R' D D' F'"));
  }

  /** A misread is the whole point of asking: the algorithm run is not the case it was handed. */
  @Test
  public void doesNotRecogniseAnAlgorithmOfAnotherCase() {
    assertNull(LastLayerCaseAlgorithms.matching("oll_21", "R U R' U R U2 R'")); // that is OLL 27
    assertNull(LastLayerCaseAlgorithms.matching("oll_27", "R U R' banana"));
    assertNull(LastLayerCaseAlgorithms.matching("oll_27", ""));
    assertNull(LastLayerCaseAlgorithms.matching("oll_27", null));
    assertNull(LastLayerCaseAlgorithms.matching(null, "R U R' U R U2 R'"));
  }

  /**
   * A sixth of the table is one algorithm written twice, and the mirrored spelling turns the cube
   * exactly as the first one does. Nothing reading the moves can tell those apart, so the most used
   * of them answers for all of them rather than a coin being tossed.
   */
  @Test
  public void answersWithTheMostUsedOfTheSpellingsThatTurnTheCubeAlike() {
    String mirrored = "y2 l' U2 L U L' U l"; // OLL 5's most used, mirrored behind the rotation
    assertTrue(sameAlgorithm("r' U2 R U R' U r", mirrored));
    assertEquals("r' U2 R U R' U r", LastLayerCaseAlgorithms.matching("oll_5", mirrored).getMoves());
    assertEquals("r' U2 R U R' U r",
        LastLayerCaseAlgorithms.matching("oll_5", "r' U2 R U R' U r").getMoves());
    // And for a cube that was standing on its side when the case came up.
    assertEquals("r' U2 R U R' U r",
        LastLayerCaseAlgorithms.matching("oll_5", "z r' U2 R U R' U r z'").getMoves());
  }

  /** OLL 3's r' R2 and M R rows turn the same faces, so their votes add up and rank them first. */
  @Test
  public void foldsTheRowsThatAreOneAlgorithmSaidTwice() {
    List<LastLayerCaseAlgorithms.Algorithm> folded = LastLayerCaseAlgorithms.folded("oll_3");

    assertEquals(4, rowsFor("oll_3"));
    assertEquals(3, folded.size());
    assertEquals("y r' R2 U R' U r U2 r' U M'", folded.get(0).getMoves());
    assertEquals(38, folded.get(0).getShare()); // 29 + 19 of 128
  }

  /** OLL 45 is one algorithm turned with either hand, and each hand keeps its own row. */
  @Test
  public void keepsAMirrorInItsOwnRow() {
    assertEquals(2, LastLayerCaseAlgorithms.folded("oll_45").size());
    assertEquals("M2 U' M2 U2 M2 U' M2", LastLayerCaseAlgorithms.folded("pll_h").get(1).getMoves());
  }

  /**
   * How much of the table it is, pinned. A new row changing these two numbers is expected; one
   * changing only the second is a duplicate that was not spotted when it was added.
   */
  @Test
  public void foldsAwayTheRepeatedSpellings() {
    int folded = 0;
    for (String caseCode : LastLayerScrambles.cases()) {
      folded += LastLayerCaseAlgorithms.folded(caseCode).size();
    }

    assertEquals(304, LastLayerCaseAlgorithms.rows().size());
    assertEquals(247, folded);
  }

  /** Folding moves votes between spellings of a case and never in or out of it. */
  @Test
  public void foldingAddsUpToTheWholeCase() {
    for (String caseCode : LastLayerScrambles.cases()) {
      int share = 0;
      for (LastLayerCaseAlgorithms.Algorithm algorithm : LastLayerCaseAlgorithms.folded(caseCode)) {
        share += algorithm.getShare();
      }
      assertTrue(caseCode + " came to " + share, Math.abs(share - 100) <= 2); // rounding, per row
    }
  }

  /** A top-heavy case: nine solvers in ten turn one algorithm, and the tail is what is unusual. */
  @Test
  public void readsTheRareSpellingOfATopHeavyCaseAsUnusual() {
    assertFalse(LastLayerCaseAlgorithms
        .read("pll_jb", "R U R' F' R U R' U' R' F R2 U' R'").isUnusual());
    assertTrue(LastLayerCaseAlgorithms
        .read("pll_jb", "R U2 R' U' R U2 L' U R' U' L").isUnusual());
    assertTrue(LastLayerCaseAlgorithms
        .read("pll_jb", "r' F R F' r U2 R' U R U2 R'").isUnusual());
  }

  /** The Z perm's four rows are two algorithms and their mirrors: no hand of a listed one is unusual. */
  @Test
  public void readsTheMirrorOfAListedAlgorithmAsUsual() {
    assertEquals(4, LastLayerCaseAlgorithms.folded("pll_z").size());
    assertEquals(3, LastLayerCaseAlgorithms.listed("pll_z").size());
    for (String z : new String[] {"M' U M2 U M2 U M' U2 M2", "M2 U' M2 U' M' U2 M2 U2 M'",
        "M' U' M2 U' M2 U' M' U2 M2", "M2 U M2 U M' U2 M2 U2 M'"}) {
      assertFalse(z, LastLayerCaseAlgorithms.read("pll_z", z).isUnusual());
    }
  }

  /** What most people turn is never unusual, which is the rule {@code forCase} already follows. */
  @Test
  public void neverReadsWhatMostPeopleTurnAsUnusual() {
    for (String caseCode : LastLayerScrambles.cases()) {
      String mostUsed = LastLayerCaseAlgorithms.folded(caseCode).get(0).getMoves();
      assertFalse(caseCode, LastLayerCaseAlgorithms.read(caseCode, mostUsed).isUnusual());
    }
  }

  /** An algorithm the table has not got is unusual too, and this one is two algorithms. */
  @Test
  public void readsAnAlgorithmTheTableHasNotGotAsUnusual() {
    String twoSunes = "R U R' U R U2 R' U2 R U R' U R U2 R'";
    AlgorithmExecution execution = LastLayerCaseAlgorithms.read("oll_45", twoSunes);

    assertTrue(execution.isUnusual());
    assertTrue(execution.isLonger());
    assertEquals(15, execution.getMoves());
    assertEquals(6, execution.getUsualMoves());
  }

  /** Rare is not long: a spelling few people turn can be the shortest thing on the list. */
  @Test
  public void saysNothingAboutTheLengthOfAShortRareAlgorithm() {
    AlgorithmExecution execution =
        LastLayerCaseAlgorithms.read("pll_jb", "R U2 R' U' R U2 L' U R' U' L");

    assertTrue(execution.isUnusual());
    assertFalse(execution.isLonger());
  }

  @Test
  public void hasNothingToSayAboutNothing() {
    assertFalse(LastLayerCaseAlgorithms.read("oll_27", null).isUnusual());
    assertFalse(LastLayerCaseAlgorithms.read(null, "R U R' U R U2 R'").isUnusual());
    assertFalse(LastLayerCaseAlgorithms.read("oll_27", "R U R' banana").isLonger());
    assertTrue(LastLayerCaseAlgorithms.folded("pll_nothing").isEmpty());
  }

  /**
   * An execution comes back named from wherever the solver was holding the cube, and counting it
   * there reads the turns that align the layer as part of the algorithm. All 24 ways of holding the
   * same eleven-move Jb have to come to eleven, or a solver is told their own algorithm is long
   * because of how they picked the cube up.
   */
  @Test
  public void countsAnExecutionFromTheFrameTheCaseIsDrawnIn() {
    String jb = "R U2 R' U' R U2 L' U R' U' L";
    for (char[] grip : AlgorithmForm.grips()) {
      String stood = written(AlgorithmForm.conjugatedBy(AlgorithmForm.of(jb), grip));
      AlgorithmExecution execution = LastLayerCaseAlgorithms.read("pll_jb", stood);

      assertEquals(stood, 11, execution.getMoves());
      assertFalse(stood, execution.isLonger());
    }
  }

  /** And the alignment still comes off, wherever the layer was pointing when it was turned. */
  @Test
  public void takesTheAlignmentOffAnExecutionInAnyFrame() {
    String tperm = "R U R' U' R' F R2 U' R' U' R U R' F'";
    int plain = LastLayerCaseAlgorithms.read("pll_t", tperm).getMoves();

    assertEquals(plain, LastLayerCaseAlgorithms.read("pll_t", "U " + tperm + " U2").getMoves());
    assertEquals(plain, LastLayerCaseAlgorithms.read("pll_t", "y " + tperm).getMoves());
    assertEquals(plain, LastLayerCaseAlgorithms.read("pll_t", "z " + tperm + " z'").getMoves());
  }

  /**
   * It cannot call an execution unusual when it could not read the execution at all: that would be
   * a claim about something it knows nothing about. Unreadable, not merely unrecognised, since
   * {@code b} is a wide B and a great deal of nonsense parses.
   */
  @Test
  public void saysNothingAboutNotationItCannotRead() {
    AlgorithmExecution execution = LastLayerCaseAlgorithms.read("oll_27", "R U 7");

    assertFalse(execution.isUnusual());
    assertFalse(execution.isLonger());
    assertEquals(0, execution.getMoves());
  }

  private static String written(List<String> turns) {
    StringBuilder written = new StringBuilder();
    for (String turn : turns) {
      written.append(written.length() == 0 ? "" : " ").append(turn);
    }
    return written.toString();
  }

  private static int rowsFor(String caseCode) {
    int rows = 0;
    for (String[] row : LastLayerCaseAlgorithms.rows()) {
      if (row[0].equals(caseCode)) {
        rows++;
      }
    }
    return rows;
  }

  private static boolean mirrorOf(String one, String other) {
    String mirror = AlgorithmForm.written(AlgorithmForm.mirrored(AlgorithmForm.of(other)));
    return AlgorithmForm.keyFromAnyGrip(one).equals(AlgorithmForm.keyFromAnyGrip(mirror));
  }

  private static boolean sameAlgorithm(String one, String other) {
    return AlgorithmForm.withoutAlignment(AlgorithmForm.of(one))
        .equals(AlgorithmForm.withoutAlignment(AlgorithmForm.of(other)));
  }

  private static boolean worksFrom(String picture, String alg, boolean orientation) {
    for (String auf : orientation ? new String[] {""} : AUFS) {
      String state = Notation.caseState((alg + " " + auf).trim());
      if (orientation ? sameStickersUp(state, picture) : state.equals(picture)) {
        return true;
      }
    }
    return false;
  }

  private static boolean sameStickersUp(String state, String picture) {
    for (int facelet : LAYER) {
      if ((state.charAt(facelet) == 'U') != (picture.charAt(facelet) == 'U')) {
        return false;
      }
    }
    return true;
  }

  private static String nameOf(String code, String state) {
    String name = code.startsWith("oll_") ? LastLayerCases.orientation(state, CROSS)
        : LastLayerCases.permutation(state, CROSS);
    assertNotNull(code, name);
    return (code.startsWith("oll_") ? "oll_" : "pll_") + name;
  }

  private static String join(List<String> lines) {
    StringBuilder joined = new StringBuilder("\n");
    for (String line : lines) {
      joined.append(line).append("\n");
    }
    return joined.toString();
  }

  /** OLL 51's f and F spellings turn the cube alike, and each is shown on its own votes. */
  @Test
  public void showsEachSpellingOnItsOwnVotes() {
    List<LastLayerCaseAlgorithms.Algorithm> listed = LastLayerCaseAlgorithms.listed("oll_51");

    assertEquals(2, listed.size());
    assertEquals("F U R U' R' U R U' R' F'", listed.get(0).getMoves());
    assertEquals(51, listed.get(0).getShare()); // 64 of 125
    assertEquals("y2 f R U R' U' R U R' U' f'", listed.get(1).getMoves());
    assertEquals(42, listed.get(1).getShare()); // 53 of 125
    assertTrue(LastLayerCaseAlgorithms.sameTurning("oll_51", listed.get(0).getMoves(),
        listed.get(1).getMoves()));
    assertFalse(listed.get(0).isRecommended()); // 64 is not half again 53
  }

  /** A gyro cube's reconstruction writes the wide it saw, which only one spelling has. */
  @Test
  public void readsAWideExecutionAsTheWideSpelling() {
    String wide = "y2 f R U R' U' R U R' U' f'";
    assertEquals(wide, LastLayerCaseAlgorithms.matching("oll_51",
        "f R U R' U' R U R' U' f'").getMoves());
    assertEquals(wide, LastLayerCaseAlgorithms.matching("oll_51",
        "U2 f R U R' U' R U R' U' f' U").getMoves());
    assertEquals(wide, CaseAlgorithms.asAlgorithm("oll_51", "f R U R' U' R U R' U' f'"));
    // Faces only, as a cube with no gyro reports it: nothing says wide, so the most voted
    assertEquals("F U R U' R' U R U' R' F'", LastLayerCaseAlgorithms.matching("oll_51",
        "y2 B U L U' L' U L U' L' B'").getMoves());
    assertEquals("F U R U' R' U R U' R' F'", LastLayerCaseAlgorithms.matching("oll_51",
        "F U R U' R' U R U' R' F'").getMoves());
    // Recorded with one of its two wides and the frame flickering: still the wide spelling
    assertEquals(wide, LastLayerCaseAlgorithms.matching("oll_51",
        "F y2 z R U R' U' R U R' U' f'").getMoves());
    assertEquals(wide, LastLayerCaseAlgorithms.matching("oll_51",
        "l F U y' R' U' R U R' U' y x R'").getMoves());
    assertEquals("F U R U' R' U R U' R' F'", LastLayerCaseAlgorithms.matching("oll_51",
        "y B y x' F y' U R' U' y F y' U R' U' y R'").getMoves());
    // Faces never pick a rarer face spelling over the most used one with a wide
    assertEquals("r' U2 R U R' U r", LastLayerCaseAlgorithms.matching("oll_5",
        "L' B2 R B R' B L").getMoves());
    assertEquals("f R U R' U' f'", LastLayerCaseAlgorithms.matching("oll_44",
        "B U L U' L' B'").getMoves());
  }

  /** But the spellings are one algorithm to whether an execution is standard. */
  @Test
  public void aSpellingOfAStandardAlgorithmIsStandard() {
    assertFalse(LastLayerCaseAlgorithms.read("oll_51", "y2 f R U R' U' R U R' U' f'").isUnusual());
    assertFalse(LastLayerCaseAlgorithms.read("oll_51", "F U R U' R' U R U' R' F'").isUnusual());
  }

  /** And folding is what puts the algorithm most people turn in front, not just what tidies up. */
  @Test
  public void foldingCanChangeWhichRowComesFirst() {
    int moved = 0;
    for (String code : LastLayerScrambles.cases()) {
      List<LastLayerCaseAlgorithms.Algorithm> folded = LastLayerCaseAlgorithms.folded(code);
      List<LastLayerCaseAlgorithms.Algorithm> unfolded = LastLayerCaseAlgorithms.forCase(code);
      if (!folded.isEmpty() && !unfolded.isEmpty()
          && !LastLayerCaseAlgorithms.sameTurning(code, folded.get(0).getMoves(),
              unfolded.get(0).getMoves())) {
        moved++;
      }
    }
    assertTrue("folding moved no case's first row", moved > 0);
  }

  /** A pick is kept as text, so the row it belongs to has to be found by what it turns. */
  @Test
  public void aSpellingFoldedAwayIsStillTheRowItWasFoldedInto() {
    assertTrue(LastLayerCaseAlgorithms.sameTurning("oll_27", "R U R' U R U2 R'",
        "y' L U L' U L U2 L'"));
    assertTrue(LastLayerCaseAlgorithms.sameTurning("oll_27", "U R U R' U R U2 R' U'",
        "R U R' U R U2 R'"));
    assertFalse(LastLayerCaseAlgorithms.sameTurning("oll_27", "R U R' U R U2 R'",
        "R U2 R' U' R U' R'"));
    assertFalse(LastLayerCaseAlgorithms.sameTurning("oll_27", "R U R' U R U2 R'", null));
  }

  /** What an execution loses on its way to being shown, and what it must never lose. */
  @Test
  public void tidyingTakesTheAlignmentAndTheRegripOffAndNothingElse() {
    // The turn that squared the case up, the one left for the next case, and a regrip turned back.
    assertEquals("R U R' U R U2 R'",
        LastLayerCaseAlgorithms.tidied("oll_27", "U R U R' U R U2 R' D D' U'"));
    // The grip it was picked up in is not part of the algorithm.
    assertEquals("R U R' U R U2 R'",
        LastLayerCaseAlgorithms.tidied("oll_27", "y y R U R' U R U2 R'"));
    // But the faces the solver turned stay the faces they turned.
    assertEquals("L U L' U L U2 L'",
        LastLayerCaseAlgorithms.tidied("oll_27", "L U L' U L U2 L' U"));
  }

  /** A rotation that lifts the layer off the top is written away from the frame that has it on top. */
  @Test
  public void anExecutionIsWrittenFromTheFrameWithItsLayerOnTop() {
    String executed = "x' R U' R' D R U R' D' R U R' D R U' R' D' x";
    assertEquals("R B' R' F R B R' F' R B R' F R B' R' F'",
        LastLayerCaseAlgorithms.tidied("pll_e", executed));
  }

  @Test
  public void anExecutionItCannotReadIsHandedBack() {
    assertEquals("R U R' banana", LastLayerCaseAlgorithms.tidied("oll_27", "R U R' banana"));
    assertNull(LastLayerCaseAlgorithms.tidied("oll_27", null));
  }

  /** The owner's 3-style Ua of 2026-12-02 (solve 6853): the gyro flickered and marked both slices. */
  private static final String UA_COMM = "R2 y z R' F y' x' R S l' R' E B y F2";
  /** Solve 6829: the same comm, its alignment after it. */
  private static final String UA_COMM_U = "R2 x B' R2 E' x' R2 S' x B R2 x' U";

  @Test
  public void anUnlistedFlickerIsWrittenFromOneFrameKeepingTheGyrosSlices() {
    assertEquals("R2 U' R2 S R2 S' U R2", LastLayerCaseAlgorithms.tidied("pll_ua", UA_COMM));
    assertEquals("R2 U' R2 S R2 S' U R2", LastLayerCaseAlgorithms.tidied("pll_ua", UA_COMM_U));
  }

  /** Solve 6842: no slice marked, so none is made up from the two faces (V perm's U D' is real). */
  @Test
  public void anUnmarkedSliceStaysTwoFaces() {
    assertEquals("R2 U' R2 B F' U2 F B' U R2", LastLayerCaseAlgorithms.tidied("pll_ua",
        "y R2 U' R2 B F' U' z R' x U D' y' x' U R2"));
  }

  /** Solve 6627: the flicker outlasted the grip, so the letters it left would put the Ja on F. */
  @Test
  public void aLongFlickerDoesNotPickTheFrame() {
    assertEquals("R' U2 R U R' U2 L U' R U L'", LastLayerCaseAlgorithms.tidied("pll_ja",
        "y2 R' U2 y F U F' U z R x' U R' x F x' R y U'"));
  }

  @Test
  public void theBreakdownKeepsEveryTurnAndTheFrameItEndsIn() {
    String written = LastLayerCaseAlgorithms.inOneFrame("pll_ua", UA_COMM_U);
    assertEquals("R2 U' R2 S R2 S' U R2 U", written);
    assertEquals(AlgorithmForm.of(UA_COMM_U), AlgorithmForm.of(written));
    assertArrayEquals(AlgorithmForm.frameAfter(UA_COMM_U), AlgorithmForm.frameAfter(written));
    // Solve 6790: no flicker inside, so no rotations are added around it.
    assertNull(LastLayerCaseAlgorithms.inOneFrame("oll_25", "L' U' R' U L U' R U"));
    // A listed algorithm is asListedExecution's to spell.
    assertNull(LastLayerCaseAlgorithms.inOneFrame("pll_t", NOV_20));
  }

  /**
   * A recorded Ua of 2026-09-03, whose gyro put a {@code y2} in the middle: every move after it is
   * named from the solver's new frame, so keeping them is keeping the R moves they turned. Folded
   * instead, the same execution came back written on L, which is the one thing a solver can tell is
   * wrong about their own solve.
   */
  @Test
  public void tidiesARegrippedExecutionOntoTheFacesItWasTurnedOn() {
    assertEquals("R U' R U R U R U' R' U' R2", LastLayerCaseAlgorithms.tidied("pll_ua",
        "x' U y2 R x B' x' R U R U R U' R' x B' R x' R"));
    // The same algorithm turned without the regrip, which is what it has to agree with.
    assertEquals("R U' R U R U R U' R' U' R2",
        LastLayerCaseAlgorithms.tidied("pll_ua", "R U' R U R U R U' R' U' R2 U2"));
  }

  /**
   * An execution is written as one of the table's own spellings of the row it matched, and as one
   * that was turned the way it was: never as the mirror of it, and never as text the table does not
   * hold. A row is one algorithm and several spellings of it, and the spellings are not
   * interchangeable to the solver — one of them is written for the other hand.
   *
   * <p>The row it is written as need not be spelled the way the list draws it, and the dialog
   * compares turnings rather than text throughout so that the two halves still meet.
   */
  @Test
  public void anExecutionIsWrittenAsASpellingOfItsOwnTurning() {
    int checked = 0;
    for (String[] row : LastLayerCaseAlgorithms.rows()) {
      for (char[] grip : AlgorithmForm.grips()) {
        String executed =
            String.join(" ", AlgorithmForm.conjugatedBy(AlgorithmForm.of(row[1]), grip));
        LastLayerCaseAlgorithms.Algorithm written =
            LastLayerCaseAlgorithms.matching(row[0], executed);
        if (written == null) {
          // Alignment comes off the face named U, so a grip that stands the layer elsewhere
          // leaves turns on it that no algorithm of the case has. Nothing is claimed about those.
          continue;
        }
        checked++;
        assertTrue(row[0] + " turned as " + executed + " is written as " + written.getMoves(),
            LastLayerCaseAlgorithms.sameTurning(row[0], executed, written.getMoves()));
        assertTrue(written.getMoves() + " is no spelling the table holds",
            holdsSpelling(row[0], written.getMoves()));
      }
    }
    assertTrue("no execution was written as a row, so this proves nothing", checked > 0);
  }

  private static boolean holdsSpelling(String caseCode, String moves) {
    for (String[] row : LastLayerCaseAlgorithms.rows()) {
      if (row[0].equals(caseCode) && row[1].equals(moves)) {
        return true;
      }
    }
    return false;
  }

  private static final String T_PERM = "R U R' U' R' F R2 U' R' U' R U R' F'";
  /** The 2026-11-20 T perm as the gyro wrote it: the frame flickered between x2 and x' six times. */
  private static final String NOV_20 =
      "L U y2 R' U' R' x U R x' R U' R' x B' x' R U x R' U' x' U'";

  @Test
  public void aFlickeringFrameIsSpelledAsTheAlgorithmTurned() {
    String spelled = LastLayerCaseAlgorithms.asListedExecution("pll_t", NOV_20);
    assertEquals("y2 " + T_PERM + " U'", spelled);
    assertEquals(AlgorithmForm.of(NOV_20), AlgorithmForm.of(spelled));
  }

  @Test
  public void anExecutionWithNoFlickerKeepsItsLetters() {
    assertNull(LastLayerCaseAlgorithms.asListedExecution("pll_t", "U " + T_PERM + " U2"));
    // The solver's own way of turning OLL 44's f R U R' U' f', from 2026-11-19.
    assertNull(LastLayerCaseAlgorithms.asListedExecution("oll_44", "F U R U' R' F'"));
    assertNull(LastLayerCaseAlgorithms.asListedExecution("oll_44", "y F U R U' R' F'"));
  }

  /** Ja 6865: fake wides and a y pair inside; the clean one needs a grip and a close instead. */
  @Test
  public void rotationsInsideTheAlgorithmWeighMoreThanAGrip() {
    String recorded = "U f' B' R y R F' R y' U2 b' U b U2";
    String spelled = LastLayerCaseAlgorithms.asListedExecution("pll_ja", recorded);
    assertEquals("y U x R2 F R F' R U2 r' U r U2 y'", spelled);
    assertEquals(AlgorithmForm.of(recorded), AlgorithmForm.of(spelled));
  }

  /** Ja 6836 ends on an overshot AUF, kept as turned so the row counts the same moves. */
  @Test
  public void anOvershotAlignmentStaysAsRecorded() {
    String recorded = "y R' x R' y L F L' y' R U2 x' L' U L x U2 x' U U2";
    String spelled = LastLayerCaseAlgorithms.asListedExecution("pll_ja", recorded);
    assertEquals("z' y R2 F R F' R U2 r' U r U2 x' U U2", spelled);
  }

  /** V 6864: the AUF is written before the grip it sat inside, y leaving U where it was. */
  @Test
  public void anAlignmentBetweenTwoSpinsComesFirst() {
    String recorded = "U2 R U' R U R' D R y' D' B U' D B2 U B2 D' B2 U'";
    String spelled = LastLayerCaseAlgorithms.asListedExecution("pll_v", recorded);
    assertEquals("U2 R U' R U R' D R D' R U' D R2 U R2 D' R2 U' y'", spelled);
    assertEquals(AlgorithmForm.of(recorded), AlgorithmForm.of(spelled));
  }

  @Test
  public void endsInTheFrameTheRecordedMovesEndedIn() {
    String recorded = NOV_20 + " y";
    String spelled = LastLayerCaseAlgorithms.asListedExecution("pll_t", recorded);
    assertEquals("y2 " + T_PERM + " U' y", spelled);
    assertArrayEquals(AlgorithmForm.frameAfter(recorded), AlgorithmForm.frameAfter(spelled));
  }

  /** A y2 in front of the recording and the y2 the algorithm needs come to nothing. */
  @Test
  public void rotationsAreWrittenTheShortestWay() {
    assertEquals(T_PERM + " U'",
        LastLayerCaseAlgorithms.asListedExecution("pll_t", "y y " + NOV_20));
  }

  @Test
  public void anythingButAListedAlgorithmIsLeftAlone() {
    // The 2026-11-21 T perm with its F skipped, then fixed by hand.
    assertNull(LastLayerCaseAlgorithms.asListedExecution("pll_t",
        "R U R' U' R' R2 U' R' U' R U R' F' x U x' U' x B' x' R U R' U' R U R' U' R U R'"));
    assertNull(LastLayerCaseAlgorithms.asListedExecution("pll_t",
        AlgorithmForm.mirroredNotation(T_PERM)));
    assertNull(LastLayerCaseAlgorithms.asListedExecution("pll_t", "R U R'"));
    assertNull(LastLayerCaseAlgorithms.asListedExecution("pll_t", "not moves"));
  }

  /** The 2026-11-27 OLL 51, 16.91 s: the gyro kept no wide, so faces and a flickering frame. */
  private static final String OLL_51_FACES = "y B y x' F y' U R' U' y F y' U R' U' y R'";

  @Test
  public void faceOnlyRecordingIsSpelledTheWayTheSolverUsuallyTurnsIt() {
    String wide = "y2 f R U R' U' R U R' U' f'";
    String spelled = LastLayerCaseAlgorithms.asListedExecution("oll_51", OLL_51_FACES, wide);
    assertEquals("y f R U R' U' R U R' U' f' z y", spelled);
    assertEquals(AlgorithmForm.of(OLL_51_FACES), AlgorithmForm.of(spelled));
    // No usual known: the most voted spelling
    assertEquals("y' F U R U' R' U R U' R' F' z' y'",
        LastLayerCaseAlgorithms.asListedExecution("oll_51", OLL_51_FACES, null));
    // A usual of another algorithm is no spelling of this one
    assertEquals("y' F U R U' R' U R U' R' F' z' y'",
        LastLayerCaseAlgorithms.asListedExecution("oll_51", OLL_51_FACES, "R U R' U R U2 R'"));
  }

  /** A kept wide says which spelling was turned, whatever the usual one is. */
  @Test
  public void aKeptWideOutranksTheUsualSpelling() {
    assertEquals("y2 f R U R' U' R U R' U' f'", LastLayerCaseAlgorithms.asListedExecution(
        "oll_51", "F y2 z R U R' U' R U R' U' f'", "F U R U' R' U R U' R' F'"));
  }

  /** A recorded wide where the spelling has none says nothing (A perm, 2026-08-12). */
  @Test
  public void aWideAtAnotherTurnLeavesTheUsualSpelling() {
    assertEquals("U x R' U R' D2 R U' R' D2 R2 x'", LastLayerCaseAlgorithms.asListedExecution(
        "pll_aa", "U y' z' B' U y R' D2 R U' R' D2 l R", "x R' U R' D2 R U' R' D2 R2 x'"));
  }
}
