package com.cube.nanotimer.services;

import com.cube.nanotimer.services.db.DataCallback;
import com.cube.nanotimer.coach.CoachPayload;
import com.cube.nanotimer.coach.PairExecution;
import com.cube.nanotimer.coach.PlanSchedule;
import com.cube.nanotimer.coach.StepTurning;
import com.cube.nanotimer.coach.StoredCoachPlan;
import com.cube.nanotimer.session.CoachDay;
import com.cube.nanotimer.session.MethodStatistics;
import com.cube.nanotimer.vo.BackupCounts;
import com.cube.nanotimer.vo.CaseHistory;
import com.cube.nanotimer.vo.StepSummary;
import com.cube.nanotimer.vo.CaseSolve;
import com.cube.nanotimer.vo.CubeMethod;
import com.cube.nanotimer.vo.CubeType;
import com.cube.nanotimer.vo.ExportResult;
import com.cube.nanotimer.vo.FrequencyData;
import com.cube.nanotimer.vo.ScrambleType;
import com.cube.nanotimer.vo.SessionDetails;
import com.cube.nanotimer.vo.SessionTimes;
import com.cube.nanotimer.vo.SolveAverages;
import com.cube.nanotimer.vo.SolveHistory;
import com.cube.nanotimer.vo.SolveTime;
import com.cube.nanotimer.vo.SolveTimeAverages;
import com.cube.nanotimer.vo.SolveType;
import com.cube.nanotimer.vo.StepStats;
import com.cube.nanotimer.vo.TimesSort;
import com.cube.nanotimer.vo.drill.DrillCaseAttempt;
import com.cube.nanotimer.vo.drill.DrillCaseRep;
import com.cube.nanotimer.vo.drill.DrillCaseStats;
import com.cube.nanotimer.vo.drill.DrillCrossRep;
import com.cube.nanotimer.vo.drill.DrillEnd;
import com.cube.nanotimer.vo.drill.DrillRecord;

import java.util.List;
import java.util.Map;

public interface Service {
  void getCubeTypes(boolean getEmpty, DataCallback<List<CubeType>> callback);
  void getSolveTypes(CubeType cubeType, DataCallback<List<SolveType>> callback);
  /** Lifetime solve count per cube type id, for the puzzle picker. Absent means none. */
  void getSolvesCountPerCubeType(DataCallback<Map<Integer, Integer>> callback);
  /** Lifetime solve count per solve type id of one cube type, for the solve type picker. */
  void getSolvesCountPerSolveType(CubeType cubeType, DataCallback<Map<Integer, Integer>> callback);
  /** The same, for every solve type at once, for screens that show them all. */
  void getSolvesCountPerSolveType(DataCallback<Map<Integer, Integer>> callback);
  void saveTime(SolveTime solveTime, DataCallback<SolveAverages> callback);
  void deleteTime(SolveTime solveTime, DataCallback<SolveAverages> callback);
  void getSolveAverages(SolveType solveType, DataCallback<SolveAverages> callback);
  void getPagedHistory(SolveType solveType, TimesSort timesSort, DataCallback<SolveHistory> callback);
  void getPagedHistory(SolveType solveType, long from, TimesSort timesSort, DataCallback<SolveHistory> callback);
  void getHistory(SolveType solveType, long from, DataCallback<SolveHistory> callback);
  void getLastSolves(SolveType solveType, int count, DataCallback<SolveHistory> callback);
  void deleteHistory(DataCallback<Void> callback);
  void deleteHistory(SolveType solveType, DataCallback<Void> callback);
  void getSessionTimes(SolveType solveType, DataCallback<SessionTimes> callback);
  void getLastSolveTimes(SolveType solveType, int count, DataCallback<List<Long>> callback);
  void startNewSession(SolveType solveType, long startTs, DataCallback<Void> callback);
  void getSessionStart(SolveType solveType, DataCallback<Long> callback);
  void saveSolveTypesOrder(List<SolveType> solveTypes, DataCallback<Void> callback);
  void getSolveTimeAverages(SolveTime solveTime, DataCallback<SolveTimeAverages> callback);
  void getSessionDetails(SolveType solveType, DataCallback<SessionDetails> callback);
  void getSessionDetails(SolveType solveType, long from, long to, DataCallback<SessionDetails> callback);
  void getAverageDetails(SolveTime solveTime, int count, DataCallback<SessionDetails> callback);
  void getSessionStarts(SolveType solveType, DataCallback<List<Long>> callback);
  void getSolvesCount(SolveType solveType, DataCallback<Integer> callback);
  void getExportFile(List<Integer> solveTypeIds, int limit, DataCallback<List<ExportResult>> callback);
  void getSolveTime(int solveTimeId, DataCallback<SolveTime> callback);
  void getGyroTrack(int solveTimeId, DataCallback<String> callback);
  void getSmartcubeCube(int solveTimeId, DataCallback<String> callback);
  void getFrequencyData(SolveType solveType, long from, DataCallback<List<FrequencyData>> callback);
  /** What each step and case of a solve type's method has cost over its last {@code lastSolves} solves. */
  void getMethodStatistics(SolveType solveType, CubeMethod method, int lastSolves,
      DataCallback<MethodStatistics> callback);

  /**
   * Each case of the solve type's method over its own last {@code perCase} solves where it went in
   * one algorithm (not two-looked), so a rare case is read over as many times as a common one.
   */
  void getOneAlgorithmCaseStatistics(SolveType solveType, CubeMethod method, int perCase,
      DataCallback<List<StepStats>> callback);

  /**
   * One case over the last {@code lastTimes} solves it came up in, of any solve type: a last layer
   * case counting only the times it went in one algorithm, an F2L pair ({@code pair_27}) from any
   * slot; null for a case never met in a solve.
   */
  void getCaseSolveStats(String caseCode, int lastTimes, DataCallback<StepStats> callback);

  /**
   * The executions {@link #getCaseSolveStats} is the mean of, and every other time the case came up
   * since the oldest of them, marked with why it is left out; newest first, each with its whole
   * solve loaded the way the history loads one, ready to be opened.
   */
  void getCaseSolveList(String caseCode, int lastTimes, DataCallback<List<CaseSolve>> callback);

  /** How many times a case came up in a solve, of any solve type, however it was turned. */
  void getCaseOccurrenceCount(String caseCode, DataCallback<Integer> callback);

  /**
   * Every last layer case over the last {@code lastSolves} solves of any solve type, counting the
   * times it went in one algorithm, and every F2L pair's case from any slot ({@code pair_27}), in
   * the shape a drill's case table reads.
   */
  void getCaseSolveTable(int lastSolves, DataCallback<List<DrillCaseStats>> callback);

  /** How many of a solve type's solves a smart cube drove, and so could be read again. */
  void getSmartcubeSolvesCount(SolveType solveType, DataCallback<Integer> callback);

  /**
   * Whether a smart cube has ever read anything of theirs: a solve of any type, a drill rep or a
   * learning-drill clear, every source case knowledge is built from. Asked by a screen deciding
   * whether the reader has figures of their own anywhere, which is not the same question as whether
   * the one it is showing has any.
   */
  void hasAnySmartcubeReading(DataCallback<Boolean> callback);

  /**
   * A solve type's cube-driven solves, carrying what it takes to read them again: the scramble and
   * the move stream. Their stored breakdowns are left out, being the very thing a re-reading
   * replaces.
   */
  void getSmartcubeSolves(SolveType solveType, DataCallback<List<SolveTime>> callback);

  /** The same, across every solve type, for the solves stored as read under the given method. */
  void getSmartcubeSolves(CubeMethod method, DataCallback<List<SolveTime>> callback);

  /**
   * Writes the breakdowns of solves read again, all of them or none of them. A solve carrying no
   * method has its breakdown removed rather than replaced, which is what a solve that no longer
   * fits its type's method deserves.
   */
  void saveSmartcubeBreakdowns(List<SolveTime> solveTimes, DataCallback<Void> callback);

  /**
   * The moves of one solve, for a reading corrected where it was shown: a blind solve carries the
   * grip it was named through in front of its moves, and a solver who says they held the cube
   * another way is correcting that solve and no other.
   */
  void updateSmartcubeMoves(SolveTime solveTime, DataCallback<Void> callback);

  /**
   * How many solves the coach has to read on this solve type, which is what says whether it can say
   * anything at all. Asked before a payload is built, so a history too young to speak from is told
   * so rather than made to press for an empty plan.
   */
  void getCoachSolveCount(SolveType solveType, CubeMethod method, DataCallback<Integer> callback);
  /**
   * When the next plan may be asked for on this solve type, off its solves and the device's last
   * plan, which may have been written for another solve type.
   *
   * @param lastPlanAt when the last plan was written, 0 when there is none
   */
  void getPlanSchedule(SolveType solveType, CubeMethod method, long lastPlanAt, long now,
      DataCallback<PlanSchedule> callback);
  /**
   * The solver's history as a coach may see it: aggregated figures, vocabulary codes, and nothing a
   * user ever typed. What is too thin to stand is left out here rather than caveated later.
   *
   * @param pairs the F2L pairs of the case window's solves, replayed by the caller, since only the
   *     app can replay a solve; empty to send no F2L moves
   */
  /**
   * What has already been read out of the given solves, by solve id, so a caller replays only the
   * solves that are missing. A solve read by another version of the reading is not in the answer.
   */
  void getSolveReadings(List<Long> solveIds, int version, DataCallback<Map<Long, String>> callback);

  /** Keeps readings the caller had to make for itself, so the next window does not make them again. */
  void saveSolveReadings(Map<Long, String> readings, int version, DataCallback<Void> callback);

  void getCoachPayload(SolveType solveType, CubeMethod method, List<PairExecution> executions,
      List<StepTurning> turnings, DataCallback<CoachPayload> callback);
  /** {@link ServiceProvider#getDailyPayload}, read now. */
  void getDailyPayload(SolveType solveType, CubeMethod method, DataCallback<CoachPayload> callback);
  /**
   * Keeps the last plan written for a solve type, and the payload it was written from, replacing
   * whatever that writer left before. A plan is stored so it reads without the network and without
   * being paid for twice.
   */
  void saveCoachPlan(SolveType solveType, StoredCoachPlan plan, DataCallback<Void> callback);
  /** The newest plan kept for the solve type, whoever wrote it, or null where none has been. */
  void getCoachPlan(SolveType solveType, DataCallback<StoredCoachPlan> callback);
  /**
   * The reps done on each focus's drill since the plan was written, in the plan's order: its cases
   * in any drill, or any cross for a cross drill, recorded or not. Null where a focus has no drill.
   */
  void getPlanDrillReps(StoredCoachPlan plan, DataCallback<List<Integer>> callback);
  /**
   * Today for a coach subscriber: the solve type's solves since {@code dayStart}, any drill's reps
   * since then, and how each focus of the solve type's plan has moved since it was written.
   *
   * @param turnings the turnings of the solves since the plan, read by the app; empty skips them
   */
  void getCoachDay(SolveType solveType, CubeMethod method, long dayStart,
      List<StepTurning> turnings, DataCallback<CoachDay> callback);
  /**
   * The opaque id the coach service counts this solve type by, made the first time it is asked for.
   * A random UUID, never the solve type's id or name, so it says nothing about the user.
   */
  void getCoachStream(SolveType solveType, DataCallback<String> callback);
  void getAllUsedScrambleTypes(DataCallback<Map<CubeType, List<ScrambleType>>> callback);

  /**
   * Opens a recorded drill and hands back the id its reps are stored against. Drills are kept
   * wholly apart from solves: nothing recorded here reaches the solve history, the session averages
   * or {@link #getMethodStatistics}, whose figures are the baseline a drill is measured against.
   */
  void addDrill(DrillRecord drill, DataCallback<Long> callback);
  void addDrillCaseRep(long drillId, DrillCaseRep rep, DataCallback<Void> callback);
  void addDrillCrossRep(long drillId, DrillCrossRep rep, DataCallback<Void> callback);
  /** Counts a finished rep of a drill that is not recorded, for the coach alone. */
  void addDrillTally(long drillStartedAt, int position, String type, String caseCode,
      DataCallback<Void> callback);
  void setDrillTallyDeleted(long drillStartedAt, int position, boolean deleted,
      DataCallback<Void> callback);
  /** Fills in the shortest solution for a cross rep whose search landed after the rep had ended. */
  void setDrillCrossRepOptimalLength(long drillId, int position, int optimalLength,
      DataCallback<Void> callback);
  /**
   * Throws a case rep out of every figure, or puts it back. The row stays either way, so the rep
   * can be restored and so a coach can still see that it was pruned.
   */
  void setDrillCaseRepDeleted(long drillId, int position, boolean deleted,
      DataCallback<Void> callback);
  /** Says how a drill stopped, once it has. One left without an end was never ended. */
  void endDrill(long drillId, DrillEnd end, DataCallback<Void> callback);
  void getDrills(int limit, DataCallback<List<DrillRecord>> callback);
  void getDrillCaseReps(long drillId, DataCallback<List<DrillCaseRep>> callback);
  void getDrillCrossReps(long drillId, DataCallback<List<DrillCrossRep>> callback);
  /** What each case has cost over the last {@code lastDrills} recorded drills. */
  void getDrillCaseStatistics(int lastDrills, DataCallback<List<StepStats>> callback);
  /** What each case has cost over the drills done since {@code fromTimestamp}, 0 for all of them. */
  void getDrillCaseStats(long fromTimestamp, DataCallback<List<DrillCaseStats>> callback);
  /** Every rep of one case since {@code fromTimestamp}, latest first, the pruned ones left out. */
  void getDrillCaseAttempts(String caseCode, long fromTimestamp,
      DataCallback<List<DrillCaseAttempt>> callback);

  /** The four figures a backup is described by, counted over the whole database. */
  void getBackupCounts(DataCallback<BackupCounts> callback);

  /**
   * Which cases the solver does unaided, and the solves the moves they turn are read out of.
   *
   * @param solves how many of the most recent smart-cube solves to bring back. Reading them is what
   *     costs, since each is replayed, so a screen asks for as many as it needs and no more.
   */
  void getCaseHistory(int solves, DataCallback<CaseHistory> callback);

  /** Latest eligible 3x3 window per requested method, across solve types. */
  void getStepSummaries(List<StepSummary.Request> requests, DataCallback<List<StepSummary>> callback);

  /**
   * The newest solves one case came up in, for the moves it was answered with. Far cheaper than the
   * whole history: a case turns up once in sixty solves and every solve read is one replayed.
   *
   * @param codes what the case is recorded under: the step handed it, and the part naming the
   *     algorithm that answers it, since a two-look records the second under the part alone
   */
  void getCaseSolves(List<String> codes, int solves, DataCallback<List<SolveTime>> callback);

  /**
   * The solves {@link #getMethodStatistics} reads over the same window, newest first, with the moves
   * to read them again by.
   */
  void getMethodSolves(SolveType solveType, CubeMethod method, int lastSolves,
      DataCallback<List<SolveTime>> callback);

  /**
   * The last {@code perCase} solves each case of the method came up in, by the step names stored
   * with the solves, newest first and with the moves to read them again by. Reading these newest
   * first gives every case its last says without reading the solves in between.
   */
  void getRecentCaseSolves(SolveType solveType, CubeMethod method, int perCase,
      DataCallback<List<SolveTime>> callback);

  /**
   * Works out every case's status again from the solves and drill reps behind it. The statuses are
   * a cache, so this only ever has to be asked for when the rule that reads them has changed.
   */
  void refreshCaseKnowledge(List<String> clearedBefore, DataCallback<Void> callback);

  /** Times the PLL drill reps stored before a case was timed without its final AUF the same way. */
  void refreshPllDrillReps(DataCallback<Void> callback);

  /** A learning drill has just cleared the case: stored as evidence of it being known. */
  void recordCaseCleared(String caseCode, DataCallback<Void> callback);

  /** Whether the case has been done in one look: known now, or known and needing review. */
  void isCaseLearned(String caseCode, DataCallback<Boolean> callback);

  /**
   * A case whose algorithm went wrong in a solve thrown away (discarded or deleted), or the one a
   * solve kept though it stopped short stopped inside. Stored once per case and solve time, however
   * often it is told.
   *
   * @param verdict how it went wrong: "botched", "misread" or "two_looked"
   * @param misreadAs the case whose algorithm was turned instead, for a misread
   * @param atMs when the solve was turned, not when it was thrown away
   */
  void recordCaseBotched(String caseCode, String verdict, String misreadAs, int solveTypeId,
      long atMs, DataCallback<Void> callback);

  void addSolveType(SolveType solveType, DataCallback<Integer> callback);
  void addSolveTypeSteps(SolveType solveType, DataCallback<Void> callback);
  void updateSolveType(SolveType solveType, boolean recalculateAverages, DataCallback<Void> callback);
  /** Stores a blind type's method alone, for a caller holding only part of the type. */
  void updateSolveTypeBlindMethod(SolveType solveType, DataCallback<Void> callback);
  /** Stores a type's quick action alone, for a caller holding only part of the type. */
  void updateSolveTypeQuickAction(SolveType solveType, DataCallback<Void> callback);
  void deleteSolveType(SolveType solveType, DataCallback<Void> callback);

  ServiceProvider getProviderAccess();
}
