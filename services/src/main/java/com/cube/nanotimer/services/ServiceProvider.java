package com.cube.nanotimer.services;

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
import com.cube.nanotimer.vo.ProgressListener;
import com.cube.nanotimer.vo.ScrambleType;
import com.cube.nanotimer.vo.SessionDetails;
import com.cube.nanotimer.vo.SessionTimes;
import com.cube.nanotimer.vo.SolveAverages;
import com.cube.nanotimer.vo.SolveHistory;
import com.cube.nanotimer.vo.SolveTime;
import com.cube.nanotimer.vo.SolveTimeAverages;
import com.cube.nanotimer.vo.SolveType;
import com.cube.nanotimer.vo.StepStats;
import com.cube.nanotimer.vo.drill.DrillCaseAttempt;
import com.cube.nanotimer.vo.drill.DrillCaseRep;
import com.cube.nanotimer.vo.drill.DrillCaseStats;
import com.cube.nanotimer.vo.drill.DrillCrossRep;
import com.cube.nanotimer.vo.drill.DrillEnd;
import com.cube.nanotimer.vo.drill.DrillRecord;
import com.cube.nanotimer.vo.TimesSort;

import java.util.List;
import java.util.Map;

public interface ServiceProvider {
  List<CubeType> getCubeTypes(boolean getEmpty);
  List<SolveType> getSolveTypes(CubeType cubeType);
  Map<Integer, Integer> getSolvesCountPerCubeType();
  Map<Integer, Integer> getSolvesCountPerSolveType(CubeType cubeType);
  Map<Integer, Integer> getSolvesCountPerSolveType();
  SolveAverages saveTime(SolveTime solveTime);
  SolveAverages saveTimes(List<SolveTime> solveTimes, ProgressListener progressListener);
  SolveAverages getSolveAverages(SolveType solveType);
  SolveAverages deleteTime(SolveTime solveTime);
  SolveHistory getPagedHistory(SolveType solveType, TimesSort timesSort);
  SolveHistory getPagedHistory(SolveType solveType, Long from, TimesSort timesSort);
  SolveHistory getHistory(SolveType solveType, Long from);
  SolveHistory getLastSolves(SolveType solveType, int count);
  void deleteHistory();
  void deleteHistory(SolveType solveType);
  SessionTimes getSessionTimes(SolveType solveType);
  List<Long> getLastSolveTimes(SolveType solveType, int count);
  void startNewSession(SolveType solveType, long startTs);
  long getSessionStart(SolveType solveType);
  void saveSolveTypesOrder(List<SolveType> solveTypes);
  SolveTimeAverages getSolveTimeAverages(SolveTime solveTime);
  SessionDetails getSessionDetails(SolveType solveType, Long from, Long to);
  SessionDetails getAverageDetails(SolveTime solveTime, int count);
  List<Long> getSessionStarts(SolveType solveType);
  int getSolvesCount(SolveType solveType);
  List<ExportResult> getExportResults(List<Integer> solveTypeIds, int limit);
  SolveTime getSolveTime(int solveTimeId);
  String getGyroTrack(int solveTimeId);
  String getSmartcubeCube(int solveTimeId);
  List<FrequencyData> getFrequencyData(SolveType solveType, Long from);
  MethodStatistics getMethodStatistics(SolveType solveType, CubeMethod method, int lastSolves);
  List<StepStats> getOneAlgorithmCaseStatistics(SolveType solveType, CubeMethod method,
      int perCase);
  int getSmartcubeSolvesCount(SolveType solveType);

  boolean hasAnySmartcubeReading();
  List<SolveTime> getSmartcubeSolves(SolveType solveType);
  List<SolveTime> getSmartcubeSolves(CubeMethod method);
  void saveSmartcubeBreakdowns(List<SolveTime> solveTimes);

  void updateSmartcubeMoves(SolveTime solveTime);
  int getCoachSolveCount(SolveType solveType, CubeMethod method);
  PlanSchedule getPlanSchedule(SolveType solveType, CubeMethod method, long lastPlanAt, long now);
  CoachPayload getCoachPayload(SolveType solveType, CubeMethod method,
      List<PairExecution> executions, List<StepTurning> turnings);
  /** The payload a daily drill is asked with: the case figures and how each learned case holds. */
  CoachPayload getDailyPayload(SolveType solveType, CubeMethod method, long now);
  Map<Long, String> getSolveReadings(List<Long> solveIds, int version);
  void saveSolveReadings(Map<Long, String> readings, int version);
  void saveCoachPlan(SolveType solveType, StoredCoachPlan plan);
  StoredCoachPlan getCoachPlan(SolveType solveType);
  List<Integer> getPlanDrillReps(StoredCoachPlan plan);
  CoachDay getCoachDay(SolveType solveType, CubeMethod method, long dayStart,
      List<StepTurning> turnings);
  String getCoachStream(SolveType solveType);
  Map<CubeType, List<ScrambleType>> getAllUsedScrambleTypes();

  /** Opens a recorded drill and hands back the id its reps are stored against. */
  long addDrill(DrillRecord drill);
  void addDrillCaseRep(long drillId, DrillCaseRep rep);
  void addDrillCrossRep(long drillId, DrillCrossRep rep);
  void addDrillTally(long drillStartedAt, int position, String type, String caseCode);
  void setDrillTallyDeleted(long drillStartedAt, int position, boolean deleted);
  /** Fills in the shortest solution for a cross rep whose search landed after the rep had ended. */
  void setDrillCrossRepOptimalLength(long drillId, int position, int optimalLength);
  /** Throws a case rep out of every figure, or puts it back. The row stays either way. */
  void setDrillCaseRepDeleted(long drillId, int position, boolean deleted);
  /** Says how a drill stopped, once it has. A drill left without one was never ended. */
  void endDrill(long drillId, DrillEnd end);
  List<DrillRecord> getDrills(int limit);
  List<DrillCaseRep> getDrillCaseReps(long drillId);
  List<DrillCrossRep> getDrillCrossReps(long drillId);
  /** What each case has cost over the last {@code lastDrills} recorded drills. */
  List<StepStats> getDrillCaseStatistics(int lastDrills);
  /** What each case has cost over the drills done since {@code fromTimestamp}, 0 for all of them. */
  List<DrillCaseStats> getDrillCaseStats(long fromTimestamp);

  StepStats getCaseSolveStats(String caseCode, int lastTimes);
  List<CaseSolve> getCaseSolveList(String caseCode, int lastTimes);
  int getCaseOccurrenceCount(String caseCode);

  List<DrillCaseStats> getCaseSolveTable(int lastSolves);
  /** Every rep of one case since {@code fromTimestamp}, latest first, the pruned ones left out. */
  List<DrillCaseAttempt> getDrillCaseAttempts(String caseCode, long fromTimestamp);

  /** The four figures a backup is described by, counted over the whole database. */
  BackupCounts getBackupCounts();

  /** Which cases the solver does unaided, and the newest {@code solves} the moves are read from. */
  CaseHistory getCaseHistory(int solves);

  StepSummary getStepSummary(StepSummary.Request request);

  /** The newest {@code solves} one case came up in, for the moves it was answered with. */
  List<SolveTime> getCaseSolves(List<String> codes, int solves);

  /** The newest {@code lastSolves} solves a method's figures are read from, with their moves. */
  List<SolveTime> getMethodSolves(SolveType solveType, CubeMethod method, int lastSolves);

  /** The last {@code perCase} solves of each step name of a method, newest first, with moves. */
  List<SolveTime> getRecentCaseSolves(SolveType solveType, CubeMethod method, int perCase);

  /**
   * Reads every case's status again from the history behind it, first storing a clear for each of
   * {@code clearedBefore} that has none: cases a learning drill cleared before clears were stored.
   */
  void refreshCaseKnowledge(List<String> clearedBefore);

  void refreshPllDrillReps();

  /** Stores that a learning drill has just cleared the case, and reads its status again. */
  void recordCaseCleared(String caseCode, long atMs);
  boolean isCaseLearned(String caseCode);
  void recordCaseBotched(String caseCode, String verdict, String misreadAs, int solveTypeId,
      long atMs);

  int addSolveType(SolveType solveType);
  void addSolveTypeSteps(SolveType solveType);
  void updateSolveType(SolveType solveType, boolean recalculateAverages);
  void updateSolveTypeBlindMethod(SolveType solveType);
  void updateSolveTypeQuickAction(SolveType solveType);
  void deleteSolveType(SolveType solveType);
}
