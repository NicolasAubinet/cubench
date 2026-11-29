package com.cube.nanotimer.cube;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import com.cube.nanotimer.smartcube.step.AlgorithmForm;
import com.cube.nanotimer.smartcube.step.LastLayerCaseAlgorithms;
import com.cube.nanotimer.vo.CubeMethod;
import com.cube.nanotimer.vo.SolveStep;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import org.junit.Test;

public class SolveSolutionTest {

  private static SolveStep step(String name, long recognitionMs, long executionMs, SolveStep... parts) {
    return new SolveStep(0, name, recognitionMs, executionMs, Arrays.asList(parts));
  }

  private static String moves(String... notationAtOffset) {
    StringBuilder sb = new StringBuilder();
    for (String move : notationAtOffset) {
      if (sb.length() > 0) {
        sb.append(' ');
      }
      sb.append(move);
    }
    return sb.toString();
  }

  /**
   * After a y the cube's B face is on the solver's right, so the turn the cube still calls B is
   * the one they would write as R. Without this the sequence cannot be followed at all.
   */
  @Test
  public void faceLettersAreRewrittenIntoTheSolversFrame() {
    SolveSolution solution =
        SolveSolution.from(moves("y@0", "B@10"), Arrays.asList(step("cross", 0, 100)));

    assertEquals("y R", solution.getSteps().get(0).getMoves());
  }

  /**
   * Rotations need the same treatment. After a y the cube's F axis has swung to the solver's
   * left, so a further half turn about it is one they would write as x2, not z2.
   */
  @Test
  public void rotationsAreRewrittenIntoTheSolversFrame() {
    SolveSolution solution =
        SolveSolution.from(moves("y@0", "z2@10"), Arrays.asList(step("cross", 0, 100)));

    assertEquals("y x2", solution.getSteps().get(0).getMoves());
  }

  /**
   * A reorientation of more than a quarter turn is stored as its tokens at one offset. They must
   * be read back as one rotation: "y z2" is y then z2 where the solver stands, and relabelling
   * the z2 as if the y had already turned its axes would name a different reorientation.
   */
  @Test
  public void aStoredReorientationsTokensAreReadBackAsOneRotation() {
    // The 28.24 solve's opening: y' x2, minted by the tracker under its minimal spelling y z2.
    SolveSolution solution = SolveSolution.from(moves("y@0", "z2@0", "U@10", "F@20"),
        Arrays.asList(step("cross", 0, 100)));

    // It flips the cube over, so the cube's U is at the solver's D and its F at their R.
    assertEquals("y z2 D R", solution.getSteps().get(0).getMoves());
  }

  @Test
  public void foldsASlicePairThatCarriesItsCoreSpin() {
    // A real slice turns the middle layer and rocks the core, which the gyro reports as x'. The
    // pair plus that spin is one M; the spin is not shown but still turns the frame, so the U the
    // cube reports next — measured from the rocked core — reads as an F.
    SolveSolution solution = SolveSolution.from(
        moves("R@0", "L'@10", "x'@20", "U@30"), Arrays.asList(step("cross", 0, 100)));

    assertEquals("M F", solution.getSteps().get(0).getMoves());
    assertEquals(2, solution.getMoveCount()); // the slice and the U, not the hidden spin
  }

  @Test
  public void leavesASlicePairLiteralWithoutItsCoreSpin() {
    // No spin means no slice: either a cube with no gyro, or a genuine two-handed R then L'. Either
    // way the raw faces stand and still replay to a solved cube — the whole point for gyroless cubes.
    SolveSolution solution = SolveSolution.from(
        moves("R@0", "L'@10", "U@20"), Arrays.asList(step("cross", 0, 100)));

    assertEquals("R L' U", solution.getSteps().get(0).getMoves());
    assertEquals(3, solution.getMoveCount());
  }

  @Test
  public void leavesAGenuineTwoHandedFaceMoveLiteral() {
    // The bug that started this: F then B' with no core-spin is two honest face turns, not an S'.
    SolveSolution solution = SolveSolution.from(
        moves("F@0", "B'@10", "R@20", "D@30"), Arrays.asList(step("cross", 0, 100)));

    assertEquals("F B' R D", solution.getSteps().get(0).getMoves());
    assertEquals(4, solution.getMoveCount());
  }

  @Test
  public void keepsANonSlicePairLiteral() {
    // R and L turn opposite ways in space: never a slice, so it never folds even with a core spin.
    SolveSolution solution =
        SolveSolution.from(moves("R@0", "L@10"), Arrays.asList(step("cross", 0, 100)));

    assertEquals("R L", solution.getSteps().get(0).getMoves());
    assertEquals(2, solution.getMoveCount());
  }

  @Test
  public void doesNotConsumeAGenuineRotationAsACoreSpin() {
    // The pair is followed by a y, not the x' a real slice spins, so it does not fold: the faces
    // stay literal and the y is a real reorientation that relabels what comes after.
    SolveSolution solution = SolveSolution.from(
        moves("R@0", "L'@10", "y@20", "F@30"), Arrays.asList(step("cross", 0, 100)));

    assertEquals("R L' y L", solution.getSteps().get(0).getMoves());
    assertEquals(3, solution.getMoveCount()); // R, L', F; the y is not counted
  }

  @Test
  public void foldsTwoSlicesWithCoreSpinsIntoAHalfSlice() {
    // Each M rocks the core, so both pairs carry an x'; M then M is M2 — one move, the way the
    // double-turn fold already handles faces.
    String stored = moves("R@0", "L'@10", "x'@20", "R@30", "L'@40", "x'@50");
    SolveSolution solution =
        SolveSolution.from(stored, Arrays.asList(step("cross", 0, 100)));

    assertEquals("M2", solution.getSteps().get(0).getMoves());
    assertEquals(1, solution.getMoveCount());
  }

  @Test
  public void namesTheSliceInTheSolversFrameAfterARotation() {
    // After a y the cube's R/L axis has swung to front/back; an M turns like L, and L has gone to
    // B, so the solver would write the same slice as S'.
    SolveSolution solution = SolveSolution.from(
        moves("y@0", "R@10", "L'@20", "x'@30"), Arrays.asList(step("cross", 0, 100)));

    assertEquals("y S'", solution.getSteps().get(0).getMoves());
    assertEquals(1, solution.getSteps().get(0).getMoveCount());
  }

  @Test
  public void withoutRotationsTheLettersAreLeftAlone() {
    SolveSolution solution = SolveSolution.from(moves("R@0", "U'@10", "B@20"),
        Arrays.asList(step("cross", 0, 100)));

    assertEquals("R U' B", solution.getSteps().get(0).getMoves());
  }

  @Test
  public void rotationsAreShownButNotCounted() {
    // Turning the whole cube solves nothing, so it must not inflate the count or deflate the TPS.
    String stored = moves("y@0", "R@10", "U@20", "x@30", "F@40");
    List<SolveStep> steps = Arrays.asList(step("cross", 0, 1000));

    SolveSolution solution = SolveSolution.from(stored, steps);

    // Stored cube-frame "y R U x F" reads as "y F U z U" where the solver stands: the body-frame
    // x is their z, and after it the cube's F faces up.
    assertEquals("y F U z U", solution.getSteps().get(0).getMoves());
    assertEquals(3, solution.getMoveCount()); // the three turns, not the two rotations
    assertEquals(3, solution.getSteps().get(0).getMoveCount());
    assertEquals(3.0, solution.getTps(), 1e-9); // 3 moves in one second, not 5
  }

  @Test
  public void aStepOfNothingButRotationsCountsZeroMoves() {
    String stored = moves("y@0", "x@10");
    List<SolveStep> steps = Arrays.asList(step("cross", 0, 100));

    SolveSolution solution = SolveSolution.from(stored, steps);

    // A turn about the cube's R axis, after a y has swung it to the front, is the solver's z.
    assertEquals("y z", solution.getSteps().get(0).getMoves());
    assertEquals(0, solution.getMoveCount());
  }

  @Test
  public void splitsMovesAcrossStepsOnTheirDurations() {
    String stored = moves("R@0", "U@100", "F@200", "L@300", "D@400");
    List<SolveStep> steps = Arrays.asList(step("cross", 0, 200), step("f2l", 0, 200),
        step("oll", 0, 0), step("pll", 0, 0));

    SolveSolution solution = SolveSolution.from(stored, steps);

    assertEquals("R U F", solution.getSteps().get(0).getMoves()); // through offset 200
    assertEquals("L D", solution.getSteps().get(1).getMoves()); // through offset 400
    assertEquals("", solution.getSteps().get(2).getMoves()); // a skip owns no moves
    assertEquals(5, solution.getMoveCount());
  }

  @Test
  public void aPllSkipKeepsItsFinalAuf() {
    // A skipped PLL is stored with no execution, but the AUF that solved the cube is in its window.
    String stored = moves("R@0", "U@100", "F@200", "U@500");
    List<SolveStep> steps = Arrays.asList(step("cross", 0, 200), step("oll", 0, 0),
        step("pll_skip", 300, 0));

    SolveSolution solution = SolveSolution.from(stored, steps);

    assertEquals("R U F", solution.getSteps().get(0).getMoves());
    assertEquals("U", solution.getSteps().get(2).getMoves());
    assertEquals(4, solution.getMoveCount());
  }

  @Test
  public void foldsConsecutiveSameFaceTurnsIntoAHalfTurn() {
    // The cube reports R2 as two quarter turns; a cuber counts it as one move.
    String stored = moves("R@0", "R@50", "U'@100", "U'@150", "F@200");
    List<SolveStep> steps = Arrays.asList(step("cross", 0, 200));

    SolveSolution solution = SolveSolution.from(stored, steps);

    assertEquals("R2 U2 F", solution.getSteps().get(0).getMoves()); // two U' turns are U2, not U'2
    assertEquals(3, solution.getMoveCount());
  }

  @Test
  public void keepsOppositeTurnsOfTheSameFaceApart() {
    // R then R' is a turn and a turn back, not a half turn: two moves, honestly shown.
    SolveSolution solution =
        SolveSolution.from(moves("R@0", "R'@50"), Arrays.asList(step("cross", 0, 50)));

    assertEquals("R R'", solution.getSteps().get(0).getMoves());
    assertEquals(2, solution.getMoveCount());
  }

  @Test
  public void separatesAStepsPartsSoSlotBoundariesStayReadable() {
    String stored = moves("R@0", "U@100", "L@200", "D@300");
    List<SolveStep> steps = Arrays.asList(
        step("f2l", 0, 300, step("pair", 0, 100), step("pair", 0, 200)));

    SolveSolution solution = SolveSolution.from(stored, steps);

    assertEquals("R U · L D", solution.getSteps().get(0).getMoves());
  }

  @Test
  public void countsAPartThatTookNoMoveWithoutShiftingTheOnesAfterIt() {
    // The middle pair was already in its slot: it owns no move, and must not take the next one's.
    String stored = moves("R@0", "U@100", "L@200");
    List<SolveStep> steps = Arrays.asList(step("f2l", 0, 200,
        step("pair_rf", 0, 100), step("pair_fl", 0, 0), step("pair_lb", 0, 100)));

    SolveSolution.Step f2l = SolveSolution.from(stored, steps).getSteps().get(0);

    assertEquals(2, f2l.getPartMoveCount(0));
    assertEquals(0, f2l.getPartMoveCount(1));
    assertEquals(1, f2l.getPartMoveCount(2));
    assertEquals("R U · L", f2l.getMoves()); // the empty part leaves no stray separator
  }

  @Test
  public void rebuildsARealSolveRecordedOnTheCube() {
    // Step durations and move offsets taken from a solve recorded on a MoYu WeiLong V10.
    List<SolveStep> steps = Arrays.asList(
        step("cross", 0, 2251), step("f2l", 2538, 9758), step("oll", 1519, 1196),
        step("pll", 2701, 5453));
    long[] offsets = {0, 151, 320, 610, 910, 999, 1290, 1437, 2085, 2251, // cross: 10
        2794, 3431, 3904, 4053, 4252, 4451, 4908, 14000, 14547, // f2l (abridged): 9
        14600, 15000, 15500, 16000, 16500, 17000, 17100, 17262, // oll: 8
        18000, 19000, 20000, 25416}; // pll: 4
    String[] faces = {"R", "U", "F", "L", "D", "B"}; // cycled so nothing folds and counts stay exact
    List<String> tokens = new ArrayList<String>();
    for (int i = 0; i < offsets.length; i++) {
      tokens.add(faces[i % faces.length] + "@" + offsets[i]);
    }

    SolveSolution solution = SolveSolution.from(moves(tokens.toArray(new String[0])), steps);

    assertEquals(4, solution.getSteps().size());
    assertEquals("cross", solution.getSteps().get(0).getName());
    assertEquals(10, solution.getSteps().get(0).getMoveCount());
    assertEquals(9, solution.getSteps().get(1).getMoveCount());
    assertEquals(8, solution.getSteps().get(2).getMoveCount());
    assertEquals(4, solution.getSteps().get(3).getMoveCount());
    // Every move lands in exactly one step: what makes storing only the offsets enough.
    assertEquals(offsets.length, solution.getMoveCount());
    assertTrue(solution.getTps() > 0);
  }

  @Test
  public void hasNothingToShowWithoutMoves() {
    assertTrue(SolveSolution.from(null, Arrays.asList(step("cross", 0, 10))).isEmpty());
    assertTrue(SolveSolution.from("", Arrays.asList(step("cross", 0, 10))).isEmpty());
    assertTrue(SolveSolution.from("R@0", null).isEmpty());
  }

  @Test
  public void survivesACorruptedMove() {
    SolveSolution solution =
        SolveSolution.from("R@0 U@bad F@100", Arrays.asList(step("cross", 0, 100)));

    assertEquals("R F", solution.getSteps().get(0).getMoves());
  }

  /**
   * A blind solve is mostly a step that moves nothing: 10s of memorising, 5s of turning, then 2s
   * before the timer was stopped. The rate the hands went at is the middle one — over the whole 17s
   * it would read as a third of what it was.
   */
  @Test
  public void measuresTheRateOverTheStepsThatTurnedSomething() {
    List<SolveStep> steps = Arrays.asList(step("memo", 10000, 0),
        step("execution", 0, 5000), step("gap", 2000, 0));

    SolveSolution solution =
        SolveSolution.from(moves("R@10000", "U@11000", "F@12000", "L@13000", "B@14000"), steps);

    assertEquals(5, solution.getMoveCount());
    assertEquals(1.0, solution.getTps(), 1e-9);
  }

  /**
   * What a replay plays is not what the breakdown prints. The displayed reconstruction folds a
   * sensed pair into a half turn; the replay must not, because the offsets of the two turns are
   * what tell one flick apart from two deliberate moves.
   */
  @Test
  public void keepsQuarterTurnsAndTheirOffsetsForReplay() {
    List<SolveMovesFormat.Move> replayed = SolveSolution.timedSolution(moves("R@0", "R@40", "U@500"));

    assertEquals(3, replayed.size());
    assertEquals("R", replayed.get(0).getNotation());
    assertEquals(0, replayed.get(0).getOffsetMs());
    assertEquals("R", replayed.get(1).getNotation());
    assertEquals(40, replayed.get(1).getOffsetMs());
    assertEquals("U", replayed.get(2).getNotation());
    assertEquals(500, replayed.get(2).getOffsetMs());

    // The same stream shown as a reconstruction does fold them.
    assertEquals("R2 U", SolveSolution.from(moves("R@0", "R@40", "U@500"),
        Arrays.asList(step("cross", 0, 1000))).getSteps().get(0).getPartMoves(0));
  }

  /**
   * A replay turns the cube with the solver, so rotations stay in the stream — and the faces after
   * one are named in the frame it left, not the frame the cube reports in.
   */
  @Test
  public void keepsRotationsAndRelabelsWhatFollowsThem() {
    List<SolveMovesFormat.Move> replayed = SolveSolution.timedSolution(moves("y@0", "B@100"));

    assertEquals(2, replayed.size());
    assertEquals("y", replayed.get(0).getNotation());
    assertEquals("R", replayed.get(1).getNotation()); // the cube's B is on the solver's right after a y
  }

  /** Stored as the far face plus the core's spin a millisecond ahead; folded, it is one move. */
  @Test
  public void foldsAFaceAndItsCoreSpinIntoAWide() {
    // The R after it is on the wide's own axis, which the spin leaves put: this reads the fold alone.
    SolveSolution solution =
        SolveSolution.from(moves("x@99", "L@100", "R@400"), Arrays.asList(step("f2l", 0, 1000)));

    assertEquals("r R", solution.getSteps().get(0).getMoves());
    assertEquals(2, solution.getMoveCount()); // the wide is one move; the spin is not a move at all
  }

  /** All twelve, so a sign error cannot hide behind whichever axis the test happened to pick. */
  @Test
  public void foldsEveryWide() {
    assertEquals("u", wideFrom("y@99", "D@100"));
    assertEquals("u'", wideFrom("y'@99", "D'@100"));
    assertEquals("d", wideFrom("y'@99", "U@100"));
    assertEquals("d'", wideFrom("y@99", "U'@100"));
    assertEquals("r", wideFrom("x@99", "L@100"));
    assertEquals("r'", wideFrom("x'@99", "L'@100"));
    assertEquals("l", wideFrom("x'@99", "R@100"));
    assertEquals("l'", wideFrom("x@99", "R'@100"));
    assertEquals("f", wideFrom("z@99", "B@100"));
    assertEquals("f'", wideFrom("z'@99", "B'@100"));
    assertEquals("b", wideFrom("z'@99", "F@100"));
    assertEquals("b'", wideFrom("z@99", "F'@100"));
  }

  /**
   * A wide's spin undercuts its face by a millisecond; a regrip shares the offset of the move that
   * revealed it. Sharing it must stay two moves, or every stored {@code y D} becomes a {@code u}.
   */
  @Test
  public void leavesARegripAndAFaceTurnAsTheTwoMovesTheyAre() {
    SolveSolution solution =
        SolveSolution.from(moves("y@100", "D@100", "U@400"), Arrays.asList(step("f2l", 0, 1000)));

    assertEquals("y D U", solution.getSteps().get(0).getMoves());
  }

  /** Further out than the millisecond is not the signature either, whichever way it falls. */
  @Test
  public void leavesASpinThatDoesNotSitOnTheFaceAlone() {
    assertEquals("x L", displayed(moves("x@50", "L@100")));
    assertEquals("x L", displayed(moves("x@98", "L@100")));
    assertEquals("L x", displayed(moves("L@100", "x@101")));
  }

  /** No gyro means no spin, so the far face stands: not the move made, but still what solves. */
  @Test
  public void leavesTheLoneFaceAloneWithoutAGyro() {
    SolveSolution solution =
        SolveSolution.from(moves("L@100", "U@400"), Arrays.asList(step("f2l", 0, 1000)));

    assertEquals("L U", solution.getSteps().get(0).getMoves());
  }

  /** The spin turns the frame, because the core really swung: what follows is named from there. */
  @Test
  public void aWideCarriesTheFrameOnTheWayASliceDoes() {
    SolveSolution solution =
        SolveSolution.from(moves("y@99", "D@100", "B@400"), Arrays.asList(step("f2l", 0, 1000)));

    // After the u the cube's B face is on the solver's right, exactly as after a bare y.
    assertEquals("u R", solution.getSteps().get(0).getMoves());
  }

  @Test
  public void aWideIsNamedInTheSolversFrame() {
    SolveSolution solution = SolveSolution.from(moves("y@0", "x@99", "L@100"),
        Arrays.asList(step("f2l", 0, 1000)));

    // After a y the cube's x axis points where the solver's z does, so its r is their f.
    assertEquals("y f", solution.getSteps().get(0).getMoves());
  }

  /** Two of the same wide in a row are one half turn, the way two of the same face are. */
  @Test
  public void foldsTwoOfTheSameWideIntoAHalfTurn() {
    SolveSolution solution = SolveSolution.from(moves("x@99", "L@100", "x@199", "L@200"),
        Arrays.asList(step("f2l", 0, 1000)));

    assertEquals("r2", solution.getSteps().get(0).getMoves());
  }

  /** A wide's spin is the slice's, so the wide and the opposite face turned with it are the slice. */
  @Test
  public void foldsAWideAndTheOppositeFaceIntoTheSlice() {
    assertEquals("M'", displayed(moves("x@99", "L@100", "R'@123")));
    assertEquals("E'", displayed(moves("y@99", "D@100", "U'@123")));
    assertEquals("S", displayed(moves("z@99", "B@100", "F'@123")));
    assertEquals(1, SolveSolution.from(moves("x@99", "L@100", "R'@123"),
        Arrays.asList(step("f2l", 0, 1000))).getMoveCount());
  }

  @Test
  public void foldsAFaceAndTheOppositeWideAfterItIntoTheSlice() {
    assertEquals("M'", displayed(moves("R'@100", "x@499", "L@500")));
  }

  /** The identity holds however long the pause, so timing plays no part. */
  @Test
  public void foldsAWideIntoTheSliceWhateverTheGap() {
    SolveSolution solution = SolveSolution.from(moves("x@99", "L@100", "R'@3000"),
        Arrays.asList(step("f2l", 0, 5000)));

    assertEquals("M'", solution.getSteps().get(0).getMoves());
  }

  /** Merged, the far half would be shown in the algorithm before its own. */
  @Test
  public void leavesAWideAndAFaceInTwoAlgorithmsApart() {
    SolveSolution solution = SolveSolution.from(moves("x@99", "L@100", "R'@1500"),
        Arrays.asList(step("edges", 0, 5000, step("UF-UB-DL", 0, 1000), step("UF-LB-BU", 0, 4000))));
    SolveSolution.Step step = solution.getSteps().get(0);

    assertEquals("r", step.getPartMoves(0));
    assertEquals("R'", step.getPartMoves(1));
  }

  /** A pair and the gyro's spin after it is the slice however slowly it was turned. */
  @Test
  public void foldsASlowPairWithItsSpin() {
    SolveSolution solution = SolveSolution.from(moves("L@100", "R'@900", "x@901"),
        Arrays.asList(step("f2l", 0, 1000)));

    assertEquals("M'", solution.getSteps().get(0).getMoves());
  }

  /** A replay turns with the solver, so it gets the wide too rather than the raw face and spin. */
  @Test
  public void keepsWidesForReplay() {
    List<SolveMovesFormat.Move> replayed = SolveSolution.timedSolution(moves("x@99", "L@100"));

    assertEquals(1, replayed.size());
    assertEquals("r", replayed.get(0).getNotation());
    assertEquals(100, replayed.get(0).getOffsetMs()); // dated at the face, not at the spin
  }

  @Test
  public void cancelsAPairTurnedAndUndone() {
    assertEquals("~R~ ~R'~", marked(moves("R@0", "R'@100")));
  }

  /** The stack needs no case for nesting: the inner pair goes first and hands over the outer one. */
  @Test
  public void cancelsANestedRunFromTheInsideOut() {
    assertEquals("~R~ ~U~ ~F~ ~F'~ ~U'~ ~R'~",
        marked(moves("R@0", "U@100", "F@200", "F'@300", "U'@400", "R'@500")));
  }

  /** Four of the same face are two half turns that undo each other, and the drill turns nothing. */
  @Test
  public void cancelsAHalfTurnAgainstAnother() {
    assertEquals("~R2~ ~R2~", marked(moves("R@0", "R@100", "R@200", "R@300")));
  }

  @Test
  public void cancelsARotationAgainstItsOwnInverse() {
    assertEquals("~y~ ~y'~", marked(moves("y@0", "y'@100")));
  }

  /**
   * The R' after a y is a different piece of plastic from the R before it, so the two are not a
   * pair however alike they read. A rotation on the stack is what keeps the faces apart.
   */
  @Test
  public void doesNotCancelAcrossARotation() {
    assertEquals("R y R' y'", marked(moves("R@0", "y@100", "B'@200", "y'@300")));
  }

  /** Half of a move is not something that can be crossed out: R R R' is shown as it folded. */
  @Test
  public void leavesAPartialCancellationStanding() {
    assertEquals("R2 R'", marked(moves("R@0", "R@100", "R'@200")));
  }

  /**
   * A pair split between two rows is left standing in both. Neither row can show it come to
   * nothing, and a lone strike at the edge of one reads as being about the moves beside it — which
   * is how a comm ends up looking cancelled by its neighbours' setups.
   */
  @Test
  public void leavesAPairSplitBetweenTwoRowsStanding() {
    SolveSolution solution = SolveSolution.from(moves("R@50", "R'@200"),
        Arrays.asList(step("cross", 0, 100), step("f2l", 0, 900)));

    assertEquals("R", MarkedMoves.of(solution.getSteps().get(0)));
    assertEquals("R'", MarkedMoves.of(solution.getSteps().get(1)));
  }

  /**
   * The same pair split between two <em>parts</em>: struck on the step's own row, which holds both
   * halves, and left standing on each part's row, which holds one.
   */
  @Test
  public void strikesAPairSplitBetweenTwoPartsOnTheirStepsRow() {
    SolveSolution solution = SolveSolution.from(moves("U@50", "U'@200"),
        Arrays.asList(step("edges", 0, 1000, step("UF-UB-DL", 0, 100), step("UF-LB-BU", 0, 900))));
    SolveSolution.Step step = solution.getSteps().get(0);

    assertEquals("~U~ ~U'~", MarkedMoves.of(step));
    assertEquals("U", MarkedMoves.ofPart(step, 0));
    assertEquals("U'", MarkedMoves.ofPart(step, 1));
  }

  /** Counting them is the point: they were turned, so they cost time like any other move. */
  @Test
  public void keepsCountingTheMovesThatCancelled() {
    SolveSolution solution =
        SolveSolution.from(moves("R@0", "R'@100"), Arrays.asList(step("f2l", 0, 1000)));

    assertEquals(2, solution.getMoveCount());
  }

  /**
   * A blind solve is spelled from the grip it was picked up in, and the grip is shown so the
   * sequence still follows from the scramble. Only blind: the grip is read at the first move
   * outside a slice pair, and nothing guards it against a first move that is wide.
   */
  @Test
  public void aBlindSolveIsSpelledFromTheGripItWasPickedUpIn() {
    assertEquals("y R", blind("[y] B@10"));
    assertEquals("B", displayed("[y] B@10"));
  }

  /** With no grip stored there is none to spell from, and the cube's own frame stands. */
  @Test
  public void aBlindSolveWithNoStoredGripReadsAsItAlwaysDid() {
    assertEquals("B", blind("B@10"));
  }

  /**
   * A blind solver never turns the cube, so a rotation token in one is the frame accounting
   * leaking rather than turning that happened, and it neither shows nor moves the frame: the B
   * that follows is still spelled through the grip alone.
   */
  @Test
  public void aBlindSolvesRotationTokensAreNotTurningTheSolverDid() {
    assertEquals("y R", blind("[y] x@10 B@20"));
    assertEquals("x D", displayed("[y] x@10 B@20"));
  }

  /**
   * The 2026-08-23 solve in miniature: two turns of the one physical axis with a stray rotation
   * between them. Read as a blind solve they are the same slice twice, which is what they were;
   * read as any other, the rotation re-letters the second and the pair comes out as two different
   * slices, which is what sent that solve's whole reading astray.
   */
  @Test
  public void theSameSliceIsSpelledTheSameWayThroughABlindSolve() {
    String stored = "[y] B'@0 F@2 z'@3 x@100 R@100 F@200 B'@202 z'@203";

    assertEquals("y M' U M'", blind(stored));
    assertEquals("S' y U M'", displayed(stored));
  }

  /** A blind replay turns no rotation past the grip, and its frames are the ones it was spelled in. */
  @Test
  public void aBlindReplayIsSpelledAsItsReconstructionIs() {
    String stored = "[y] B'@0 F@2 z'@3 x@100 R@100 F@200 B'@202 z'@203";
    List<SolveSolution.FrameAt> frames = new ArrayList<SolveSolution.FrameAt>();

    List<SolveMovesFormat.Move> moves = SolveSolution.timedBlindSolution(stored,
        Arrays.asList(step("execution", 0, 1000)), frames);

    StringBuilder spelled = new StringBuilder();
    for (SolveMovesFormat.Move move : moves) {
      spelled.append(spelled.length() == 0 ? "" : " ").append(move.getNotation());
    }
    assertEquals("y M' U M'", spelled.toString());
    assertEquals(0, moves.get(0).getOffsetMs());
    assertEquals("y", frames.get(0).getFrame().getNotation());
    assertTrue(frames.size() > 1);
  }

  private static String marked(String stored) {
    return MarkedMoves.of(
        SolveSolution.from(stored, Arrays.asList(step("f2l", 0, 1000))).getSteps().get(0));
  }

  private static String wideFrom(String spin, String face) {
    return displayed(moves(spin, face));
  }

  private static String displayed(String stored) {
    return SolveSolution.from(stored, Arrays.asList(step("f2l", 0, 1000)))
        .getSteps().get(0).getMoves();
  }

  private static String blind(String stored) {
    return SolveSolution.from(stored, Arrays.asList(step("execution", 0, 1000)), CubeMethod.BLIND)
        .getSteps().get(0).getMoves();
  }

  /** A pause over two turns long is a stop; a gap under 250 ms is no pause at all. */
  @Test
  public void countsAStopBetweenTwoTurnsOfTheCross() {
    SolveSolution.Step cross = SolveSolution.from(moves("R@0", "U@200", "F@900", "L@1100"),
        Arrays.asList(step("cross", 0, 1100))).getSteps().get(0);

    assertEquals(1, cross.getStops());
    assertEquals(550, cross.getPauseMs());
  }

  /**
   * Each turn takes its time up to its timestamp, and a rotation twice that before its turn; the
   * rest of a gap is a pause from 250 ms. The cross of the 21.55 of Oct 30 2026 turned R, L', F and
   * U 400-760 ms apart, and whole-gap stops paled all of it but the first and last turns.
   */
  @Test
  public void pausesAreTheGapsLessEachTurnsOwnTime() {
    SolveSolution.Step cross = SolveSolution.from(
        moves("F@0", "R@183", "y@738", "L'@738", "F@1496", "U@1948", "B@2359", "B@2517"),
        Arrays.asList(step("cross", 0, 2517))).getSteps().get(0);

    List<long[]> pauses = cross.getPauseSpans();
    assertEquals(3, pauses.size()); // not F R (33 ms), the y (105) nor B B (8)
    assertArrayEquals(new long[] {738, 1346}, pauses.get(0));
    assertArrayEquals(new long[] {1496, 1798}, pauses.get(1));
    assertArrayEquals(new long[] {1948, 2209}, pauses.get(2));
    assertEquals(608 + 302 + 261, cross.getPauseMs());
    assertEquals(2, cross.getStops());
    assertEquals(608 + 302, cross.getStopMs());
  }

  /** Turns closer than a turn's time overlap: U at 0 and R at 50 are 200 ms of turning. */
  @Test
  public void overlappingTurnsLeaveNoPause() {
    SolveSolution.Step pll = SolveSolution.from(moves("U@0", "R@50", "U'@100", "R'@600"),
        Arrays.asList(step("pll", 0, 600))).getSteps().get(0);

    assertEquals(350, pll.getPauseMs()); // R' started at 450
  }

  /** The wait before a step's turning is its recognition, AUF and all, and is counted there. */
  @Test
  public void doesNotCountTheRecognitionBeforeAStepAsAPause() {
    SolveSolution.Step oll = SolveSolution.from(
        moves("U@0", "R@1000", "U@1150", "R'@1300"),
        Arrays.asList(step("oll", 1000, 300))).getSteps().get(0);

    assertEquals(0, oll.getStops());
    assertEquals(0, oll.getPauseMs());
  }

  /** Each part starts over at its own recognition, so only what is inside a pair is a pause. */
  @Test
  public void readsEachPartsPausesAfterItsOwnRecognition() {
    SolveSolution.Step f2l = SolveSolution.from(
        moves("R@500", "U@700", "R'@1500", "U@2300", "R@2500", "U'@3000"),
        Arrays.asList(step("f2l", 1300, 1700, step("pair", 500, 1000), step("pair", 800, 700))))
        .getSteps().get(0);

    assertEquals(2, f2l.getStops()); // 650 ms inside the first pair, 350 inside the second
    assertEquals(650 + 350, f2l.getPauseMs());
  }

  /** A rotation is the hands working, so it takes time out of the pause around it. */
  @Test
  public void givesARotationItsOwnTime() {
    SolveSolution.Step f2l = SolveSolution.from(moves("R@0", "y@300", "U@900"),
        Arrays.asList(step("f2l", 0, 900))).getSteps().get(0);

    assertEquals(450, f2l.getPauseMs());
    assertEquals(1, f2l.getStops());
  }

  /** A gap 1 ms short of a 250 ms pause is none; the next, 250 ms, is one. */
  @Test
  public void dropsPausesShorterThanTheMinimum() {
    SolveSolution.Step pll = SolveSolution.from(moves("R@0", "U@399", "R'@799"),
        Arrays.asList(step("pll", 0, 799))).getSteps().get(0);

    assertEquals(1, pll.getPauseSpans().size());
    assertEquals(250, pll.getPauseMs());
  }

  /** Turning at a steady rhythm is not stopping, however slow the rhythm. */
  @Test
  public void countsNoStopInTurningThatNeverStops() {
    SolveSolution.Step pll = SolveSolution.from(moves("R@0", "U@400", "R'@800", "U'@1200"),
        Arrays.asList(step("pll", 0, 1200))).getSteps().get(0);

    assertEquals(0, pll.getStops());
    assertEquals(3 * 250, pll.getPauseMs());
  }

  /** A turn's time is the fastest quarter of the solve's gaps, so a stumble barely moves it. */
  @Test
  public void readsTheTurnTimeFromTheSolvesOwnRhythm() {
    List<String> turns = new ArrayList<String>();
    long at = 0;
    for (int i = 0; i < 30; i++) {
      at += i % 5 == 4 ? 2000 : 110; // a long stop every fifth gap
      turns.add((i % 2 == 0 ? "R" : "U") + "@" + at);
    }
    assertEquals(110, SolveSolution.turnMsOf(SolveMovesFormat.parse(join(turns))));
  }

  /** Too few gaps to read a rhythm from, and a slow one, both fall back to bounds. */
  @Test
  public void boundsTheTurnTime() {
    assertEquals(150, SolveSolution.turnMsOf(SolveMovesFormat.parse(moves("R@0", "U@100"))));
    List<String> slow = new ArrayList<String>();
    for (int i = 0; i < 30; i++) {
      slow.add((i % 2 == 0 ? "R" : "U") + "@" + (i * 600));
    }
    assertEquals(200, SolveSolution.turnMsOf(SolveMovesFormat.parse(join(slow))));
  }

  private static String join(List<String> moves) {
    return moves(moves.toArray(new String[0]));
  }
  private static List<SolveSolution.Token> tokens(String moves) {
    List<SolveSolution.Token> tokens = new ArrayList<SolveSolution.Token>();
    for (String notation : moves.split(" ")) {
      tokens.add(new SolveSolution.Token(notation, 0));
    }
    return tokens;
  }

  private static int count(String moves) {
    return SolveSolution.Step.countGroup(tokens(moves));
  }

  @Test
  public void aTurnTheFrameSplitCountsOnce() {
    assertEquals(1, count("R x' R"));
    assertEquals(2, count("D2 l R")); // the D2, then l R as one R2 x'
  }

  @Test
  public void aSplitTurnIsShownOnceWithItsRotationsAfter() {
    assertShown("R2 z", "R z D"); // after the z, D names the face R was
    assertShown("R2 x", "l' R'");
    assertShown("U2 y'", "U d");
    assertShown("D2 R2 x'", "D2 l R");
    assertShown("F R2 x x U", "F l' x R' U");
  }

  @Test
  public void aGroupWithNothingSplitIsShownAsRecorded() {
    for (String moves : new String[] {"R y R", "B' B", "U U2", "M x M", "R U R' U'",
        "R2 z D'", // R2 then R' back: a correction, not one turn
        "R2 x' R", // a half turn's direction is unknown, so the three quarters may not be one turn
        "B' B x' U", // the B goes with the B' it undoes, struck out together
        "R x' R R'"}) {
      List<SolveSolution.Token> group = tokens(moves);
      assertSame(moves, group, SolveSolution.joinSplitTurns(group));
    }
  }

  /** Every shown row turns what was recorded, and shows as many turns as it counts. */
  private static void assertShown(String shown, String recorded) {
    List<SolveSolution.Token> joined = SolveSolution.joinSplitTurns(tokens(recorded));
    assertEquals(shown, joinTokens(joined));
    assertEquals(AlgorithmForm.key(recorded), AlgorithmForm.key(shown));
    assertEquals(shown.split(" ").length - rotationsIn(shown), count(recorded));
  }

  private static int rotationsIn(String moves) {
    int rotations = 0;
    for (String move : moves.split(" ")) {
      rotations += SolveMovesFormat.isRotation(move) ? 1 : 0;
    }
    return rotations;
  }

  @Test
  public void turnsOfOtherLayersStillCountApart() {
    assertEquals(2, count("R y R")); // after the y, R is another face
    assertEquals(2, count("R r"));
    assertEquals(2, count("R x' L"));
    assertEquals(2, count("U U2")); // kept apart by the recording, so turned apart
    assertEquals(2, count("M x M")); // a slice is never joined
  }

  @Test
  public void aTurnUndoneStillCountsTwice() {
    assertEquals(2, count("B' B"));
    assertEquals(2, count("R x' R'"));
    assertEquals(4, count("x B' B x' R U"));
  }

  /** The 2026-11-20 T perm the frame flickered through: 14 moves and its U', its R2 split by an x'. */
  @Test
  public void aFlickeredTPermCountsAsTheTPerm() {
    String recorded = "L U y2 R' U' R' x U R x' R U' R' x B' x' R U x R' U' x' U'";
    assertEquals(15, count(recorded));
    List<SolveSolution.Token> spelled = SolveSolution.asShown(tokens(recorded), "pll_t",
        new HashSet<SolveSolution.Token>(), null);
    assertEquals("y2 R U R' U' R' F R2 U' R' U' R U R' F' U'", joinTokens(spelled));
  }

  /** A respelling would hide the fumble, and the row would show fewer turns than it counts. */
  @Test
  public void aFumbledGroupKeepsItsRecording() {
    String recorded = "L U y2 R' U' R' x U R x' R U' R' x B' B B' x' R U x R' U' x' U'";
    assertEquals(17, count(recorded));
    assertNotNull(LastLayerCaseAlgorithms
        .asListedExecution("pll_t", recorded)); // what the net holds back
    assertShown("L U y2 R' U' R' x U R2 x' U' R' x B' B B' x' R U x R' U' x' U'", recorded);
    assertEquals(joinTokens(SolveSolution.joinSplitTurns(tokens(recorded))),
        joinTokens(SolveSolution.asShown(tokens(recorded), "pll_t",
            new HashSet<SolveSolution.Token>(), null)));
  }

  private static String joinTokens(List<SolveSolution.Token> tokens) {
    StringBuilder sb = new StringBuilder();
    for (SolveSolution.Token token : tokens) {
      sb.append(sb.length() == 0 ? "" : " ").append(token.getNotation());
    }
    return sb.toString();
  }
}
