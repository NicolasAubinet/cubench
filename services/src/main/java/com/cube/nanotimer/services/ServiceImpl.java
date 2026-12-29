package com.cube.nanotimer.services;

import android.content.Context;
import com.cube.nanotimer.services.db.DBHelper;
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

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class ServiceImpl extends DBHelper implements Service {

  private static ServiceImpl instance;

  private ServiceProvider provider;

  private ServiceImpl(Context context) {
    super(context);
    provider = new ServiceProviderImpl(db);
  }

  private ServiceImpl(Context context, String dbName) {
    super(context, dbName);
    provider = new ServiceProviderImpl(db);
  }

  public static ServiceImpl getInstance(Context context) {
    if (instance == null) {
      instance = new ServiceImpl(context);
    }
    return instance;
  }

  public static ServiceImpl getInstance(Context context, String dbName) {
    if (instance == null) {
      instance = new ServiceImpl(context, dbName);
    }
    return instance;
  }

  @Override
  public void getCubeTypes(final boolean getEmpty, final DataCallback<List<CubeType>> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        callback.onData(provider.getCubeTypes(getEmpty));
      }
    });
  }

  @Override
  public void getSolvesCountPerCubeType(final DataCallback<Map<Integer, Integer>> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        callback.onData(provider.getSolvesCountPerCubeType());
      }
    });
  }

  @Override
  public void getSolvesCountPerSolveType(final CubeType cubeType, final DataCallback<Map<Integer, Integer>> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        callback.onData(provider.getSolvesCountPerSolveType(cubeType));
      }
    });
  }

  @Override
  public void getSolvesCountPerSolveType(final DataCallback<Map<Integer, Integer>> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        callback.onData(provider.getSolvesCountPerSolveType());
      }
    });
  }

  @Override
  public void getSolveTypes(final CubeType cubeType, final DataCallback<List<SolveType>> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        callback.onData(provider.getSolveTypes(cubeType));
      }
    });
  }

  @Override
  public void saveTime(final SolveTime solveTime, final DataCallback<SolveAverages> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        callback.onData(provider.saveTime(solveTime));
      }
    });
  }

  @Override
  public void getSolveAverages(final SolveType solveType, final DataCallback<SolveAverages> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        callback.onData(provider.getSolveAverages(solveType));
      }
    });
  }

  @Override
  public void deleteTime(final SolveTime solveTime, final DataCallback<SolveAverages> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        callback.onData(provider.deleteTime(solveTime));
      }
    });
  }

  @Override
  public void getPagedHistory(final SolveType solveType, final TimesSort timesSort, final DataCallback<SolveHistory> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        callback.onData(provider.getPagedHistory(solveType, timesSort));
      }
    });
  }

  @Override
  public void getPagedHistory(final SolveType solveType, final long from, final TimesSort timesSort, final DataCallback<SolveHistory> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        callback.onData(provider.getPagedHistory(solveType, from, timesSort));
      }
    });
  }

  @Override
  public void getHistory(final SolveType solveType, final long from, final DataCallback<SolveHistory> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        callback.onData(provider.getHistory(solveType, from));
      }
    });
  }

  @Override
  public void getLastSolves(final SolveType solveType, final int count,
      final DataCallback<SolveHistory> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        callback.onData(provider.getLastSolves(solveType, count));
      }
    });
  }

  @Override
  public void deleteHistory(final DataCallback<Void> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        provider.deleteHistory();
        if (callback != null) {
          callback.onData(null);
        }
      }
    });
  }

  @Override
  public void deleteHistory(final SolveType solveType, final DataCallback<Void> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        provider.deleteHistory(solveType);
        if (callback != null) {
          callback.onData(null);
        }
      }
    });
  }

  @Override
  public void getSessionTimes(final SolveType solveType, final DataCallback<SessionTimes> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        callback.onData(provider.getSessionTimes(solveType));
      }
    });
  }

  @Override
  public void getLastSolveTimes(final SolveType solveType, final int count, final DataCallback<List<Long>> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        callback.onData(provider.getLastSolveTimes(solveType, count));
      }
    });
  }

  @Override
  public void startNewSession(final SolveType solveType, final long startTs, final DataCallback<Void> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        provider.startNewSession(solveType, startTs);
        if (callback != null) {
          callback.onData(null);
        }
      }
    });
  }

  @Override
  public void getSessionStart(final SolveType solveType, final DataCallback<Long> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        callback.onData(provider.getSessionStart(solveType));
      }
    });
  }

  @Override
  public void getBackupCounts(final DataCallback<BackupCounts> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        callback.onData(provider.getBackupCounts());
      }
    });
  }

  @Override
  public void addSolveType(final SolveType solveType, final DataCallback<Integer> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        callback.onData(provider.addSolveType(solveType));
      }
    });
  }

  @Override
  public void addSolveTypeSteps(final SolveType solveType, final DataCallback<Void> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        provider.addSolveTypeSteps(solveType);
        if (callback != null) {
          callback.onData(null);
        }
      }
    });
  }

  @Override
  public void updateSolveType(final SolveType solveType, final boolean recalculateAverages, final DataCallback<Void> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        provider.updateSolveType(solveType, recalculateAverages);
        if (callback != null) {
          callback.onData(null);
        }
      }
    });
  }

  @Override
  public void updateSolveTypeBlindMethod(final SolveType solveType,
      final DataCallback<Void> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        provider.updateSolveTypeBlindMethod(solveType);
        if (callback != null) {
          callback.onData(null);
        }
      }
    });
  }

  @Override
  public void updateSolveTypeQuickAction(final SolveType solveType, final DataCallback<Void> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        provider.updateSolveTypeQuickAction(solveType);
        if (callback != null) {
          callback.onData(null);
        }
      }
    });
  }

  @Override
  public void deleteSolveType(final SolveType solveType, final DataCallback<Void> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        provider.deleteSolveType(solveType);
        if (callback != null) {
          callback.onData(null);
        }
      }
    });
  }

  @Override
  public void saveSolveTypesOrder(final List<SolveType> solveTypes, final DataCallback<Void> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        provider.saveSolveTypesOrder(solveTypes);
        if (callback != null) {
          callback.onData(null);
        }
      }
    });
  }

  @Override
  public void getSolveTimeAverages(final SolveTime solveTime, final DataCallback<SolveTimeAverages> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        SolveTimeAverages sta = provider.getSolveTimeAverages(solveTime);
        if (callback != null) {
          callback.onData(sta);
        }
      }
    });
  }

  @Override
  public void getSessionDetails(final SolveType solveType, final DataCallback<SessionDetails> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        callback.onData(provider.getSessionDetails(solveType, null, null));
      }
    });
  }

  @Override
  public void getSessionDetails(final SolveType solveType, final long from, final long to, final DataCallback<SessionDetails> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        callback.onData(provider.getSessionDetails(solveType, from, to));
      }
    });
  }

  @Override
  public void getAverageDetails(final SolveTime solveTime, final int count, final DataCallback<SessionDetails> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        callback.onData(provider.getAverageDetails(solveTime, count));
      }
    });
  }

  @Override
  public void getSessionStarts(final SolveType solveType, final DataCallback<List<Long>> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        callback.onData(provider.getSessionStarts(solveType));
      }
    });
  }

  @Override
  public void getSolvesCount(final SolveType solveType, final DataCallback<Integer> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        callback.onData(provider.getSolvesCount(solveType));
      }
    });
  }

  @Override
  public void getExportFile(final List<Integer> solveTypeIds, final int limit, final DataCallback<List<ExportResult>> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        callback.onData(provider.getExportResults(solveTypeIds, limit));
      }
    });
  }

  @Override
  public void getSolveTime(final int solveTimeId, final DataCallback<SolveTime> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        callback.onData(provider.getSolveTime(solveTimeId));
      }
    });
  }

  @Override
  public void getGyroTrack(final int solveTimeId, final DataCallback<String> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        callback.onData(provider.getGyroTrack(solveTimeId));
      }
    });
  }

  @Override
  public void getSmartcubeCube(final int solveTimeId, final DataCallback<String> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        callback.onData(provider.getSmartcubeCube(solveTimeId));
      }
    });
  }

  @Override
  public void getFrequencyData(final SolveType solveType, final long from, final DataCallback<List<FrequencyData>> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        callback.onData(provider.getFrequencyData(solveType, from));
      }
    });
  }

  @Override
  public void getMethodStatistics(final SolveType solveType, final CubeMethod method,
      final int lastSolves, final DataCallback<MethodStatistics> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        callback.onData(provider.getMethodStatistics(solveType, method, lastSolves));
      }
    });
  }

  @Override
  public void getOneAlgorithmCaseStatistics(final SolveType solveType, final CubeMethod method,
      final int perCase, final DataCallback<List<StepStats>> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        callback.onData(provider.getOneAlgorithmCaseStatistics(solveType, method, perCase));
      }
    });
  }

  @Override
  public void getSmartcubeSolvesCount(final SolveType solveType,
      final DataCallback<Integer> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        callback.onData(provider.getSmartcubeSolvesCount(solveType));
      }
    });
  }

  @Override
  public void hasAnySmartcubeReading(final DataCallback<Boolean> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        callback.onData(provider.hasAnySmartcubeReading());
      }
    });
  }

  @Override
  public void getSmartcubeSolves(final SolveType solveType,
      final DataCallback<List<SolveTime>> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        callback.onData(provider.getSmartcubeSolves(solveType));
      }
    });
  }

  @Override
  public void getSmartcubeSolves(final CubeMethod method,
      final DataCallback<List<SolveTime>> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        callback.onData(provider.getSmartcubeSolves(method));
      }
    });
  }

  @Override
  public void saveSmartcubeBreakdowns(final List<SolveTime> solveTimes,
      final DataCallback<Void> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        provider.saveSmartcubeBreakdowns(solveTimes);
        callback.onData(null);
      }
    });
  }

  @Override
  public void updateSmartcubeMoves(final SolveTime solveTime, final DataCallback<Void> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        provider.updateSmartcubeMoves(solveTime);
        callback.onData(null);
      }
    });
  }

  @Override
  public void getCoachSolveCount(final SolveType solveType, final CubeMethod method,
      final DataCallback<Integer> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        callback.onData(Integer.valueOf(provider.getCoachSolveCount(solveType, method)));
      }
    });
  }

  @Override
  public void getPlanSchedule(final SolveType solveType, final CubeMethod method,
      final long lastPlanAt, final long now, final DataCallback<PlanSchedule> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        callback.onData(provider.getPlanSchedule(solveType, method, lastPlanAt, now));
      }
    });
  }

  @Override
  public void getSolveReadings(final List<Long> solveIds, final int version,
      final DataCallback<Map<Long, String>> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        callback.onData(provider.getSolveReadings(solveIds, version));
      }
    });
  }

  @Override
  public void saveSolveReadings(final Map<Long, String> readings, final int version,
      final DataCallback<Void> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        provider.saveSolveReadings(readings, version);
        if (callback != null) {
          callback.onData(null);
        }
      }
    });
  }

  @Override
  public void getCoachPayload(final SolveType solveType, final CubeMethod method,
      final List<PairExecution> executions, final List<StepTurning> turnings,
      final DataCallback<CoachPayload> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        callback.onData(provider.getCoachPayload(solveType, method, executions, turnings));
      }
    });
  }

  @Override
  public void getDailyPayload(final SolveType solveType, final CubeMethod method,
      final DataCallback<CoachPayload> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        callback.onData(provider.getDailyPayload(solveType, method, System.currentTimeMillis()));
      }
    });
  }

  @Override
  public void saveCoachPlan(final SolveType solveType, final StoredCoachPlan plan,
      final DataCallback<Void> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        provider.saveCoachPlan(solveType, plan);
        callback.onData(null);
      }
    });
  }

  @Override
  public void getPlanDrillReps(final StoredCoachPlan plan,
      final DataCallback<List<Integer>> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        callback.onData(provider.getPlanDrillReps(plan));
      }
    });
  }

  @Override
  public void getCoachDay(final SolveType solveType, final CubeMethod method, final long dayStart,
      final List<StepTurning> turnings, final DataCallback<CoachDay> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        callback.onData(provider.getCoachDay(solveType, method, dayStart, turnings));
      }
    });
  }

  @Override
  public void getCoachPlan(final SolveType solveType, final DataCallback<StoredCoachPlan> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        callback.onData(provider.getCoachPlan(solveType));
      }
    });
  }

  @Override
  public void getCoachStream(final SolveType solveType, final DataCallback<String> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        callback.onData(provider.getCoachStream(solveType));
      }
    });
  }

  @Override
  public void getAllUsedScrambleTypes(final DataCallback<Map<CubeType, List<ScrambleType>>> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        callback.onData(provider.getAllUsedScrambleTypes());
      }
    });
  }

  @Override
  public void addDrill(final DrillRecord drill, final DataCallback<Long> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        callback.onData(provider.addDrill(drill));
      }
    });
  }

  @Override
  public void addDrillCaseRep(final long drillId, final DrillCaseRep rep,
      final DataCallback<Void> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        provider.addDrillCaseRep(drillId, rep);
        callback.onData(null);
      }
    });
  }

  @Override
  public void addDrillCrossRep(final long drillId, final DrillCrossRep rep,
      final DataCallback<Void> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        provider.addDrillCrossRep(drillId, rep);
        callback.onData(null);
      }
    });
  }

  @Override
  public void addDrillTally(final long drillStartedAt, final int position, final String type,
      final String caseCode, final DataCallback<Void> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        provider.addDrillTally(drillStartedAt, position, type, caseCode);
        callback.onData(null);
      }
    });
  }

  @Override
  public void setDrillTallyDeleted(final long drillStartedAt, final int position,
      final boolean deleted, final DataCallback<Void> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        provider.setDrillTallyDeleted(drillStartedAt, position, deleted);
        callback.onData(null);
      }
    });
  }

  @Override
  public void setDrillCaseRepDeleted(final long drillId, final int position, final boolean deleted,
      final DataCallback<Void> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        provider.setDrillCaseRepDeleted(drillId, position, deleted);
        callback.onData(null);
      }
    });
  }

  @Override
  public void setDrillCrossRepOptimalLength(final long drillId, final int position,
      final int optimalLength, final DataCallback<Void> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        provider.setDrillCrossRepOptimalLength(drillId, position, optimalLength);
        callback.onData(null);
      }
    });
  }

  @Override
  public void endDrill(final long drillId, final DrillEnd end, final DataCallback<Void> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        provider.endDrill(drillId, end);
        callback.onData(null);
      }
    });
  }

  @Override
  public void getDrills(final int limit, final DataCallback<List<DrillRecord>> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        callback.onData(provider.getDrills(limit));
      }
    });
  }

  @Override
  public void getDrillCaseReps(final long drillId,
      final DataCallback<List<DrillCaseRep>> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        callback.onData(provider.getDrillCaseReps(drillId));
      }
    });
  }

  @Override
  public void getDrillCrossReps(final long drillId,
      final DataCallback<List<DrillCrossRep>> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        callback.onData(provider.getDrillCrossReps(drillId));
      }
    });
  }

  @Override
  public void getDrillCaseStatistics(final int lastDrills,
      final DataCallback<List<StepStats>> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        callback.onData(provider.getDrillCaseStatistics(lastDrills));
      }
    });
  }

  @Override
  public void getCaseHistory(final int solves, final DataCallback<CaseHistory> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        callback.onData(provider.getCaseHistory(solves));
      }
    });
  }

  @Override
  public void getStepSummaries(List<StepSummary.Request> requests,
      DataCallback<List<StepSummary>> callback) {
    run(() -> {
      List<StepSummary> results = new ArrayList<>();
      for (StepSummary.Request request : requests) {
        StepSummary summary = provider.getStepSummary(request);
        if (summary != null) {
          results.add(summary);
        }
      }
      callback.onData(results);
    });
  }

  @Override
  public void getCaseSolves(final List<String> codes, final int solves,
      final DataCallback<List<SolveTime>> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        callback.onData(provider.getCaseSolves(codes, solves));
      }
    });
  }

  @Override
  public void getMethodSolves(final SolveType solveType, final CubeMethod method,
      final int lastSolves, final DataCallback<List<SolveTime>> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        callback.onData(provider.getMethodSolves(solveType, method, lastSolves));
      }
    });
  }

  @Override
  public void getRecentCaseSolves(final SolveType solveType, final CubeMethod method,
      final int perCase, final DataCallback<List<SolveTime>> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        callback.onData(provider.getRecentCaseSolves(solveType, method, perCase));
      }
    });
  }

  @Override
  public void refreshCaseKnowledge(final List<String> clearedBefore,
      final DataCallback<Void> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        provider.refreshCaseKnowledge(clearedBefore);
        if (callback != null) {
          callback.onData(null);
        }
      }
    });
  }

  @Override
  public void refreshPllDrillReps(final DataCallback<Void> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        provider.refreshPllDrillReps();
        if (callback != null) {
          callback.onData(null);
        }
      }
    });
  }

  @Override
  public void recordCaseCleared(final String caseCode, final DataCallback<Void> callback) {
    final long atMs = System.currentTimeMillis();
    run(new Runnable() {
      @Override
      public void run() {
        provider.recordCaseCleared(caseCode, atMs);
        if (callback != null) {
          callback.onData(null);
        }
      }
    });
  }

  @Override
  public void isCaseLearned(final String caseCode, final DataCallback<Boolean> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        callback.onData(provider.isCaseLearned(caseCode));
      }
    });
  }

  @Override
  public void recordCaseBotched(final String caseCode, final String verdict,
      final String misreadAs, final int solveTypeId, final long atMs,
      final DataCallback<Void> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        provider.recordCaseBotched(caseCode, verdict, misreadAs, solveTypeId, atMs);
        if (callback != null) {
          callback.onData(null);
        }
      }
    });
  }

  @Override
  public void getDrillCaseStats(final long fromTimestamp,
      final DataCallback<List<DrillCaseStats>> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        callback.onData(provider.getDrillCaseStats(fromTimestamp));
      }
    });
  }

  @Override
  public void getCaseSolveStats(final String caseCode, final int lastTimes,
      final DataCallback<StepStats> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        callback.onData(provider.getCaseSolveStats(caseCode, lastTimes));
      }
    });
  }

  @Override
  public void getCaseOccurrenceCount(final String caseCode,
      final DataCallback<Integer> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        callback.onData(provider.getCaseOccurrenceCount(caseCode));
      }
    });
  }

  @Override
  public void getCaseSolveList(final String caseCode, final int lastTimes,
      final DataCallback<List<CaseSolve>> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        callback.onData(provider.getCaseSolveList(caseCode, lastTimes));
      }
    });
  }

  @Override
  public void getCaseSolveTable(final int lastSolves,
      final DataCallback<List<DrillCaseStats>> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        callback.onData(provider.getCaseSolveTable(lastSolves));
      }
    });
  }

  @Override
  public void getDrillCaseAttempts(final String caseCode, final long fromTimestamp,
      final DataCallback<List<DrillCaseAttempt>> callback) {
    run(new Runnable() {
      @Override
      public void run() {
        callback.onData(provider.getDrillCaseAttempts(caseCode, fromTimestamp));
      }
    });
  }

  private void run(Runnable runnable) {
    new Thread(runnable).start();
  }

  public ServiceProvider getProviderAccess() {
    return provider;
  }

}
