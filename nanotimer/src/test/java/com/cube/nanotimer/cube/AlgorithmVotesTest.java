package com.cube.nanotimer.cube;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.cube.nanotimer.smartcube.step.CmllCases;
import com.cube.nanotimer.vo.CubeMethod;
import com.cube.nanotimer.vo.SolveStep;
import com.cube.nanotimer.vo.SolveTime;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.Test;

/** The per-case votes for the shared usage counts, from solves built as in {@link CaseExecutionsTest}. */
public class AlgorithmVotesTest {

  private static final String SUNE = "R U R' U R U U R'";
  private static final String TPERM = "R U R' U' R' F R R U' R' U' R U R' F'";
  /** OLL 45's algorithm, which leaves a Sune: with SUNE after it, a two-look OLL. */
  private static final String EDGES_FIRST = "F R U R' U' F'";
  private static final String PAIRS = "R U R' B U B' L U L' F U F'";

  @Test
  public void votesForWhatWasTurnedTwice() {
    Map<String, String> votes = AlgorithmVotes.readFrom(times(2, SUNE + " " + TPERM));

    assertEquals("R U R' U R U2 R'", votes.get("oll_27"));
    assertEquals("R U R' U' R' F R2 U' R' U' R U R' F'", votes.get("pll_t"));
  }

  @Test
  public void aVoteTurnedInOneGripIsClean() { // the gyro's rotations are in CaseAlgorithmsTest
    AlgorithmVotes.Votes votes = AlgorithmVotes.read(times(2, SUNE + " " + TPERM));
    assertTrue(votes.getClean().contains("oll_27"));
    assertTrue(votes.getClean().contains("pll_t"));
    assertEquals(votes.getMoves().keySet(), votes.getClean());
  }

  @Test
  public void aCaseSolvedOnceIsNoVote() {
    assertTrue(AlgorithmVotes.readFrom(times(1, SUNE + " " + TPERM)).isEmpty());
  }

  /** The popup reads the Sune ending a two-look as an OLL 27 answer; a vote must not. */
  @Test
  public void aTwoLookOllNeverVotesForAOneLookCase() {
    List<SolveTime> solves = times(3, EDGES_FIRST + " " + SUNE + " " + TPERM);
    assertTrue(CaseExecutions.readFrom(solves).containsKey("oll_27"));

    Map<String, String> votes = AlgorithmVotes.readFrom(solves);

    for (String caseCode : votes.keySet()) {
      assertFalse(caseCode, caseCode.startsWith("oll_"));
    }
    assertTrue(votes.containsKey("pll_t"));
  }

  @Test
  public void votesForAnF2lPairToo() {
    assertEquals("R U R'", AlgorithmVotes.readFrom(times(1, PAIRS + " " + SUNE)).get("pair_4"));
  }

  @Test
  public void readsNothingOutOfASolveThatIsNeitherCfopNorRoux() {
    List<SolveTime> solves = times(2, SUNE + " " + TPERM);
    for (SolveTime solve : solves) {
      solve.getSolveType().setMethod(CubeMethod.LBL);
    }

    assertTrue(AlgorithmVotes.readFrom(solves).isEmpty());
  }

  @Test
  public void aOneLookCmllInARouxSolveVotes() {
    Map<String, String> votes = AlgorithmVotes.readFrom(roux(times(2, SUNE)));

    assertEquals(1, votes.size());
    String caseCode = votes.keySet().iterator().next();
    assertTrue(caseCode, CmllCases.isCase(caseCode));
    assertTrue(votes.get(caseCode), CmllCases.solves(caseCode, votes.get(caseCode)));
  }

  /** Begun, taken back, then turned: one look in a CMLL's vote, as in an OLL's. */
  @Test
  public void aCmllBegunAgainStillVotes() {
    String caseCode = AlgorithmVotes.readFrom(roux(times(2, SUNE))).keySet().iterator().next();
    List<SolveTime> begunAgain = roux(times(2, SUNE));
    for (SolveTime solve : begunAgain) {
      StringBuilder moves = new StringBuilder();
      int offsetMs = 200;
      for (String turn : ("R U R' U' U R U' R' " + SUNE).split(" ")) {
        moves.append(moves.length() == 0 ? "" : " ").append(turn).append('@').append(offsetMs);
        offsetMs += 200;
      }
      solve.setSmartcubeMoves(moves.toString());
    }

    SolveStep step = CaseExecutions.replayAs(begunAgain.get(0), CubeMethod.ROUX).getSteps().get(0);
    assertEquals(caseCode, step.getName());
    assertEquals("cmllrestart", step.getSubSteps().get(0).getName());
    assertEquals(Collections.singleton(caseCode), AlgorithmVotes.readFrom(begunAgain).keySet());
    assertNotNull(CaseExecutions.spreadFrom(begunAgain, caseCode));
  }

  /** Orient then permute is stored as two parts, neither named for the case, so no vote. */
  @Test
  public void aTwoLookCmllNeverVotes() {
    List<SolveTime> solves = roux(times(3, SUNE + " " + TPERM));
    final List<SolveStep> cmll = new ArrayList<SolveStep>();
    CaseExecutions.readSteps(CaseExecutions.replayAs(solves.get(0), CubeMethod.ROUX),
        new CaseExecutions.StepReader() {
          @Override
          public void read(SolveStep step, SolveSolution.Step turned) {
            if (CmllCases.isCase(step.getName())) {
              cmll.add(step);
            }
          }
        });
    assertEquals(1, cmll.size());
    assertEquals(2, cmll.get(0).getSubSteps().size());

    assertTrue(AlgorithmVotes.readFrom(solves).isEmpty());
  }

  @Test
  public void sendsOnlyTheVotesThatChanged() {
    Map<String, String> reported = new HashMap<String, String>();
    reported.put("oll_27", "R U R' U R U2 R'");
    reported.put("pll_t", "R U R' U' R' F R2 U' R' U' R U R' F'");
    reported.put("pll_y", "F R U' R' U' R U R' F' R U R' U' R' F R F'");
    Map<String, String> current = new HashMap<String, String>();
    current.put("oll_27", "R U R' U R U2 R'");
    current.put("pll_t", "R U R' U' R' F R2 U' R' U R U R' F'");
    current.put("pll_aa", "x R' U R' D2 R U' R' D2 R2 x'");

    Map<String, String> changed = AlgorithmVotes.changedSince(current, reported);

    assertEquals(2, changed.size());
    assertTrue(changed.containsKey("pll_t"));
    assertTrue(changed.containsKey("pll_aa"));
    assertEquals(current, AlgorithmVotes.changedSince(current, null));
  }

  /** The same algorithm spelled another way after a regrip is not a new vote. */
  @Test
  public void aRespelledVoteIsNotSentAgain() {
    Map<String, String> reported = new HashMap<String, String>();
    reported.put("oll_27", "R U R' U R U2 R'");
    Map<String, String> current = new HashMap<String, String>();
    current.put("oll_27", "F R F R' F R F2 R'");

    assertTrue(AlgorithmVotes.changedSince(current, reported).isEmpty());
  }

  /** A vote turning the same is sent again when its one-grip flag changed, either way. */
  @Test
  public void aVoteWhoseFlagChangedIsSentAgain() {
    Map<String, String> reported = new HashMap<String, String>();
    reported.put("oll_27", "R U R' U R U2 R'");
    reported.put("pll_t", "R U R' U' R' F R2 U' R' U' R U R' F'");
    Map<String, String> current = new HashMap<String, String>(reported);
    Set<String> clean = Collections.singleton("oll_27");
    Set<String> reportedClean = Collections.singleton("pll_t");

    assertEquals(current.keySet(),
        AlgorithmVotes.changedSince(current, clean, reported, reportedClean).keySet());
    assertTrue(AlgorithmVotes.changedSince(current, clean, reported, clean).isEmpty());
  }

  /** One clean answer among flickered ones makes the vote clean, spelled from it. */
  @Test
  public void aVoteIsCleanWhenAnyOfItsRecentAnswersWas() {
    String flickered = "R U R' U y y' R U2 R'";
    String other = "F R U R' U' F'";
    assertEquals(SUNE, AlgorithmVotes.oneGripAnswer("oll_27", flickered,
        Arrays.asList(flickered, null, other, SUNE)));
    assertNull(AlgorithmVotes.oneGripAnswer("oll_27", flickered,
        Arrays.asList(flickered, null, other)));
  }

  private static List<SolveTime> roux(List<SolveTime> solves) {
    for (SolveTime solve : solves) {
      solve.getSolveType().setMethod(CubeMethod.ROUX);
      solve.setSmartcubeMethod(CubeMethod.ROUX);
    }
    return solves;
  }

  private static List<SolveTime> times(int count, String moves) {
    List<SolveTime> solves = new ArrayList<SolveTime>();
    for (int i = 0; i < count; i++) {
      SolveTime solve = CaseExecutionsTest.solves(moves).get(0);
      solve.setId(i + 1);
      solves.add(solve);
    }
    return solves;
  }
}
