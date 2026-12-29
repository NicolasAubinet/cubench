package com.cube.nanotimer.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import com.cube.nanotimer.cube.SolveMovesFormat;
import com.cube.nanotimer.services.db.DataCallback;
import com.cube.nanotimer.smartcube.drill.CrossDrillRep;
import com.cube.nanotimer.smartcube.drill.CrossDrillSession;
import com.cube.nanotimer.smartcube.drill.DrillRep;
import com.cube.nanotimer.smartcube.drill.DrillSession;
import com.cube.nanotimer.drill.DrillSpec;
import com.cube.nanotimer.smartcube.model.CubeMove;
import com.cube.nanotimer.smartcube.model.Face;
import com.cube.nanotimer.vo.drill.DrillCaseRep;
import com.cube.nanotimer.vo.drill.DrillCrossRep;
import com.cube.nanotimer.vo.drill.DrillEnd;
import com.cube.nanotimer.vo.drill.DrillRecord;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import org.junit.Test;

/**
 * What a recorded drill leaves behind, and in what order. The row a rep hangs off is written by the
 * first rep and takes a round trip to come back with an id, so the interesting cases are all about
 * what happens to reps that finish inside that gap.
 */
public class DrillRecorderTest {

  private static final long SHOWN_AT_MS = 100000;
  private static final long GAP_MS = 40;

  @Test
  public void recordsRequestedEdgesEvenWhenAllFourFinishTogether() {
    Writer writer = new Writer();
    DrillRecorder recorder = new DrillRecorder(writer, crossSpec(), true);
    CrossDrillSession session = new CrossDrillSession(crossSpec(), 2);
    session.nextRep("D");
    session.markCaseShown(SHOWN_AT_MS);
    CrossDrillRep finish = session.onMove(new CubeMove(Face.D, true, SHOWN_AT_MS + GAP_MS));
    recorder.record(session.scoreRep(finish, 1));
    writer.openWith(2);
    assertEquals(2, writer.crossReps.get(0).getTargetEdges());
    assertEquals(1, writer.crossReps.get(0).getOptimalLength());
  }

  @Test
  public void aCasualDrillWritesNoDrillAndTalliesOnlyFinishedReps() {
    Writer writer = new Writer();
    DrillRecorder recorder = new DrillRecorder(writer, caseSpec(3), false);

    recorder.record(abandonedRep());
    recorder.record(practiceRep());
    recorder.record(solvedRep());
    recorder.end(DrillEnd.FINISHED);

    assertEquals(0, writer.drills.size());
    assertEquals(0, writer.caseReps.size());
    assertEquals(0, writer.ends.size());
    assertEquals(Arrays.asList("case_execution/pll_ga"), writer.tallies);
  }

  @Test
  public void aCasualCrossRepIsTallied() {
    Writer writer = new Writer();
    DrillRecorder recorder = new DrillRecorder(writer, crossSpec(), false);

    recorder.record(crossRep());

    assertEquals(0, writer.drills.size());
    assertEquals(Arrays.asList("cross/null"), writer.tallies);
  }

  @Test
  public void anUntouchedCasualCrossRepIsNotTallied() {
    Writer writer = new Writer();
    DrillRecorder recorder = new DrillRecorder(writer, crossSpec(), false);
    CrossDrillSession session = new CrossDrillSession(crossSpec());
    session.nextRep("R U F2 L' D");
    session.markCaseShown(SHOWN_AT_MS);

    recorder.record(session.declareFinished());

    assertEquals(0, writer.tallies.size());
  }

  @Test
  public void aRecordedDrillTalliesNothing() {
    Writer writer = new Writer();
    DrillRecorder recorder = new DrillRecorder(writer, caseSpec(3), true);

    recorder.record(solvedRep());

    assertEquals(0, writer.tallies.size());
  }

  /** A drill left before a single rep finished never happened, so there is no row saying it did. */
  @Test
  public void aDrillWithNoRepsStoresNothing() {
    Writer writer = new Writer();
    DrillRecorder recorder = new DrillRecorder(writer, caseSpec(20), true);

    recorder.end(DrillEnd.STOPPED);

    assertEquals(0, writer.drills.size());
    assertEquals(0, writer.ends.size());
  }

  @Test
  public void theFirstRepOpensTheDrillAndTheRestGoStraightIn() {
    Writer writer = new Writer();
    DrillRecorder recorder = new DrillRecorder(writer, caseSpec(3), true);

    recorder.record(abandonedRep());
    assertEquals(1, writer.drills.size());
    assertEquals(0, writer.caseReps.size()); // nothing to hang it off yet

    writer.openWith(7);
    assertEquals(1, writer.caseReps.size());

    recorder.record(abandonedRep());
    assertEquals(1, writer.drills.size()); // opened once, not once per rep
    assertEquals(2, writer.caseReps.size());
    assertEquals(7, writer.drillIds.get(1).longValue());
  }

  /** Rows are written as reps finish, so the order they were done in is stored, not implied. */
  @Test
  public void repsCarryThePositionTheyWereIn() {
    Writer writer = new Writer();
    DrillRecorder recorder = new DrillRecorder(writer, caseSpec(3), true);

    recorder.record(abandonedRep());
    recorder.record(abandonedRep());
    writer.openWith(1);
    recorder.record(abandonedRep());

    assertEquals(3, writer.caseReps.size());
    assertEquals(0, writer.caseReps.get(0).getPosition());
    assertEquals(1, writer.caseReps.get(1).getPosition());
    assertEquals(2, writer.caseReps.get(2).getPosition());
  }

  /** The end has to wait for the row it is about, which the reps ahead of it are also waiting for. */
  @Test
  public void anEndInsideTheGapLandsOnceTheRowIsThere() {
    Writer writer = new Writer();
    DrillRecorder recorder = new DrillRecorder(writer, caseSpec(20), true);

    recorder.record(abandonedRep());
    recorder.end(DrillEnd.CUBE_LOST);
    assertEquals(0, writer.ends.size());

    writer.openWith(4);
    assertEquals(1, writer.caseReps.size());
    assertEquals(1, writer.ends.size());
    assertEquals(DrillEnd.CUBE_LOST, writer.ends.get(0));
  }

  @Test
  public void whatWasTurnedIsStoredAsASolution() {
    Writer writer = new Writer();
    DrillSpec spec = caseSpec(1);
    DrillRecorder recorder = new DrillRecorder(writer, spec, true);
    DrillSession session = new DrillSession(spec, new Random(3));
    assertTrue(session.nextRep());
    session.markCaseShown(SHOWN_AT_MS);

    List<CubeMove> turns = moves(inverse(session.getCurrentScramble()));
    DrillRep rep = null;
    for (CubeMove move : turns) {
      rep = session.onMove(move);
    }
    assertNotNull(rep);

    recorder.record(rep);
    writer.openWith(1);

    List<SolveMovesFormat.Move> stored = SolveMovesFormat.parse(writer.caseReps.get(0).getMoves());
    assertEquals(turns.size(), stored.size());
    for (int i = 0; i < turns.size(); i++) {
      assertEquals(turns.get(i).getNotation(), stored.get(i).getNotation());
    }
    // Offsets run from the case going up, so the first one is the looking that preceded the turn.
    assertEquals(GAP_MS, stored.get(0).getOffsetMs());
  }

  @Test
  public void fastCrossRepsKeepTheirScoresEvenIfTheDrillEndsBeforeTheRowOpens() {
    Writer writer = new Writer();
    DrillRecorder recorder = new DrillRecorder(writer, crossSpec(), true);
    CrossDrillSession session = new CrossDrillSession(crossSpec(), CrossDrillSession.WITH_PAIR);
    session.nextRep("D");
    session.markCaseShown(SHOWN_AT_MS);
    CrossDrillRep first = session.onMove(new CubeMove(Face.D, true, SHOWN_AT_MS));
    recorder.record(session.scoreRep(first, 1));
    session.nextRep("R D");
    session.markCaseShown(SHOWN_AT_MS + 10);
    session.onMove(new CubeMove(Face.D, true, SHOWN_AT_MS + 11));
    CrossDrillRep second = session.onMove(new CubeMove(Face.R, true, SHOWN_AT_MS + 12));
    recorder.record(session.scoreRep(second, 2));
    recorder.end(DrillEnd.STOPPED);
    writer.openWith(2);

    assertEquals(2, writer.crossReps.size());
    assertEquals(1, writer.crossReps.get(0).getOptimalLength());
    assertEquals(2, writer.crossReps.get(1).getOptimalLength());
    assertEquals(DrillEnd.STOPPED, writer.ends.get(0));
  }

  @Test
  public void aCrossRepWrittenImmediatelyIncludesItsScore() {
    Writer writer = new Writer();
    DrillRecorder recorder = new DrillRecorder(writer, crossSpec(), true);

    recorder.record(crossRep());
    writer.openWith(2);
    CrossDrillSession session = new CrossDrillSession(crossSpec());
    session.nextRep("D");
    session.markCaseShown(SHOWN_AT_MS);
    CrossDrillRep finish = session.onMove(new CubeMove(Face.D, true, SHOWN_AT_MS));
    recorder.record(session.scoreRep(finish, 1));
    assertEquals(1, writer.crossReps.get(1).getOptimalLength());
    assertEquals(1, writer.crossReps.get(1).getPosition());
  }

  /** Pruning happens on the summary, which is reached by ending the drill, so it outlives the end. */
  @Test
  public void aRepIsThrownOutAfterTheDrillHasEnded() {
    Writer writer = new Writer();
    DrillRecorder recorder = new DrillRecorder(writer, caseSpec(3), true);

    recorder.record(abandonedRep());
    recorder.record(abandonedRep());
    writer.openWith(5);
    recorder.end(DrillEnd.FINISHED);

    recorder.setCaseRepDeleted(1, true);

    assertEquals(1, writer.deletions.size());
    assertEquals("5/1/true", writer.deletions.get(0));
  }

  @Test
  public void aRepPutBackIsUnflaggedRatherThanRewritten() {
    Writer writer = new Writer();
    DrillRecorder recorder = new DrillRecorder(writer, caseSpec(3), true);

    recorder.record(abandonedRep());
    writer.openWith(5);
    recorder.setCaseRepDeleted(0, true);
    recorder.setCaseRepDeleted(0, false);

    assertEquals(1, writer.caseReps.size()); // the row went in once and was updated twice
    assertEquals(Arrays.asList("5/0/true", "5/0/false"), writer.deletions);
  }

  /** Inside the gap there is no row to update, so the rep goes in already flagged. */
  @Test
  public void aRepThrownOutInsideTheGapGoesInFlagged() {
    Writer writer = new Writer();
    DrillRecorder recorder = new DrillRecorder(writer, caseSpec(3), true);

    recorder.record(abandonedRep());
    recorder.setCaseRepDeleted(0, true);
    writer.openWith(9);

    assertEquals(1, writer.caseReps.size());
    assertTrue(writer.caseReps.get(0).isDeleted());
    assertEquals(0, writer.deletions.size());
  }

  /** The summary prunes by a rep's place among the drill's own, which practice reps are not. */
  @Test
  public void aPracticeRepTakesAPositionButIsNeverPruned() {
    Writer writer = new Writer();
    DrillRecorder recorder = new DrillRecorder(writer, caseSpec(3), true);

    recorder.record(abandonedRep());
    recorder.record(practiceRep());
    recorder.record(abandonedRep());
    writer.openWith(5);
    recorder.setCaseRepDeleted(1, true);

    assertTrue(writer.caseReps.get(1).isPractice());
    assertEquals(Arrays.asList("5/2/true"), writer.deletions);
  }

  /** A casual drill stored no rep, but a pruned one leaves the coach's tally too. */
  @Test
  public void aCasualDrillPrunesItsTallyNotARep() {
    Writer writer = new Writer();
    DrillRecorder recorder = new DrillRecorder(writer, caseSpec(3), false);

    recorder.record(abandonedRep());
    recorder.record(practiceRep());
    recorder.record(solvedRep());
    recorder.setCaseRepDeleted(1, true);

    assertEquals(0, writer.deletions.size());
    assertEquals(Arrays.asList("1/true"), writer.tallyDeletions);
  }

  @Test
  public void aLookAheadRepIsStoredWithItsPairAndPause() {
    Writer writer = new Writer();
    DrillRecorder recorder = new DrillRecorder(writer, lookAheadSpec(), true);
    DrillRep rep = lookAheadRep();
    assertNotNull(rep.getPauseMs());

    recorder.record(rep);
    writer.openWith(7);

    DrillCaseRep stored = writer.caseReps.get(0);
    assertEquals(DrillSession.LOOKAHEAD_CASE, stored.getCaseCode());
    assertEquals(rep.getPairOneMs(), stored.getPairOneMs());
    assertEquals(rep.getPauseMs(), stored.getPauseMs());
    assertEquals(rep.getRecognitionMs(), stored.getRecognitionMs());
    assertEquals(rep.getExecutionMs(), stored.getExecutionMs());
  }

  @Test
  public void aCasualLookAheadRepIsTalliedUnderItsType() {
    Writer writer = new Writer();
    DrillRecorder recorder = new DrillRecorder(writer, lookAheadSpec(), false);

    recorder.record(lookAheadRep());

    assertEquals(Arrays.asList("f2l_lookahead/f2l_lookahead"), writer.tallies);
  }

  @Test
  public void anyOtherRepIsStoredWithNoPairTimes() {
    Writer writer = new Writer();
    DrillRecorder recorder = new DrillRecorder(writer, caseSpec(3), true);

    recorder.record(solvedRep());
    writer.openWith(7);

    assertEquals(null, writer.caseReps.get(0).getPairOneMs());
    assertEquals(null, writer.caseReps.get(0).getPauseMs());
  }

  private static DrillSpec lookAheadSpec() {
    return DrillSpec.lookAhead("local-lookahead", 5, null);
  }

  private static DrillRep lookAheadRep() {
    DrillSession session = new DrillSession(lookAheadSpec(), new Random(4), null, "U");
    session.nextRep();
    session.markCaseShown(SHOWN_AT_MS);
    DrillRep rep = null;
    for (CubeMove move : moves(inverse(session.getCurrentScramble()))) {
      rep = session.onMove(move);
      if (rep != null) {
        break;
      }
    }
    return rep;
  }

  private static DrillSpec caseSpec(int reps) {
    return new DrillSpec("local-pllpicked", DrillSpec.Type.CASE_EXECUTION, DrillSpec.Delivery.VIRTUAL,
        Arrays.asList("pll_ga"), DrillSpec.Selection.ROUND_ROBIN, reps, 0, "G perms");
  }

  private static DrillSpec crossSpec() {
    return DrillSpec.cross("local-cross-d", "D", 3, 0, "Cross");
  }

  private static DrillRep abandonedRep() {
    DrillSession session = new DrillSession(caseSpec(20), new Random(1));
    session.nextRep();
    session.markCaseShown(SHOWN_AT_MS);
    return session.abandon();
  }

  private static DrillRep solvedRep() {
    DrillSession session = new DrillSession(caseSpec(20), new Random(3));
    session.nextRep();
    session.markCaseShown(SHOWN_AT_MS);
    DrillRep rep = null;
    for (CubeMove move : moves(inverse(session.getCurrentScramble()))) {
      rep = session.onMove(move);
    }
    return rep;
  }

  private static DrillRep practiceRep() {
    DrillSession session = new DrillSession(caseSpec(20), new Random(1));
    session.startPractice("pll_ga", null);
    session.markCaseShown(SHOWN_AT_MS);
    return session.abandon();
  }

  private static CrossDrillRep crossRep() {
    CrossDrillSession session = new CrossDrillSession(crossSpec());
    session.nextRep("R U F2 L' D");
    session.markCaseShown(SHOWN_AT_MS);
    session.onMove(new CubeMove(Face.R, false, SHOWN_AT_MS + GAP_MS));
    return session.declareFinished();
  }

  /** The scramble read back as the cube would report it: quarter turns, one at a time. */
  private static List<CubeMove> moves(String sequence) {
    List<CubeMove> moves = new ArrayList<CubeMove>();
    long at = SHOWN_AT_MS;
    for (String token : sequence.trim().split("\\s+")) {
      Face face = Face.valueOf(token.substring(0, 1));
      boolean prime = token.endsWith("'");
      int turns = token.endsWith("2") ? 2 : 1;
      for (int i = 0; i < turns; i++) {
        at += GAP_MS;
        moves.add(new CubeMove(face, prime, at));
      }
    }
    return moves;
  }

  private static String inverse(String sequence) {
    String[] tokens = sequence.trim().split("\\s+");
    StringBuilder sb = new StringBuilder();
    for (int i = tokens.length - 1; i >= 0; i--) {
      String token = tokens[i];
      sb.append(sb.length() == 0 ? "" : " ");
      if (token.endsWith("2")) {
        sb.append(token);
      } else if (token.endsWith("'")) {
        sb.append(token.substring(0, token.length() - 1));
      } else {
        sb.append(token).append("'");
      }
    }
    return sb.toString();
  }

  /** Holds the drill row's id back until a test hands it over, which is the gap under test. */
  private static class Writer implements DrillRecorder.Writes {
    final List<DrillRecord> drills = new ArrayList<DrillRecord>();
    final List<DrillCaseRep> caseReps = new ArrayList<DrillCaseRep>();
    final List<DrillCrossRep> crossReps = new ArrayList<DrillCrossRep>();
    final List<Long> drillIds = new ArrayList<Long>();
    final List<String> deletions = new ArrayList<String>();
    final List<DrillEnd> ends = new ArrayList<DrillEnd>();
    final List<String> tallies = new ArrayList<String>();
    final List<String> tallyDeletions = new ArrayList<String>();
    private DataCallback<Long> waiting;

    @Override
    public void addDrill(DrillRecord drill, DataCallback<Long> callback) {
      drills.add(drill);
      waiting = callback;
    }

    void openWith(long id) {
      DataCallback<Long> callback = waiting;
      waiting = null;
      callback.onData(id);
    }

    @Override
    public void addCaseRep(long drillId, DrillCaseRep rep) {
      drillIds.add(drillId);
      caseReps.add(rep);
    }

    @Override
    public void addCrossRep(long drillId, DrillCrossRep rep) {
      drillIds.add(drillId);
      crossReps.add(rep);
    }

    @Override
    public void setCaseRepDeleted(long drillId, int position, boolean deleted) {
      deletions.add(drillId + "/" + position + "/" + deleted);
    }

    @Override
    public void end(long drillId, DrillEnd end) {
      ends.add(end);
    }

    @Override
    public void addTally(long drillStartedAt, int position, String type, String caseCode) {
      tallies.add(type + "/" + caseCode);
    }

    @Override
    public void setTallyDeleted(long drillStartedAt, int position, boolean deleted) {
      tallyDeletions.add(position + "/" + deleted);
    }
  }
}
