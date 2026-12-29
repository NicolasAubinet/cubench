package com.cube.nanotimer.services;

import com.cube.nanotimer.step.F2lPairCases;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.cube.nanotimer.coach.CoachPayload;
import com.cube.nanotimer.coach.CoachPayloadBuilder;
import com.cube.nanotimer.coach.CoachPlan;
import com.cube.nanotimer.coach.FocusArea;
import com.cube.nanotimer.coach.FocusProgress;
import com.cube.nanotimer.coach.PairExecution;
import com.cube.nanotimer.coach.PlanSchedule;
import com.cube.nanotimer.coach.PreviousPlan;
import com.cube.nanotimer.coach.StepTurning;
import com.cube.nanotimer.coach.StepSample;
import com.cube.nanotimer.coach.StepTallies;
import com.cube.nanotimer.coach.StoredCoachPlan;
import com.cube.nanotimer.drill.DrillSpec;
import com.cube.nanotimer.drill.PllFinalAuf;
import com.cube.nanotimer.services.db.AverageRecordsStore;
import com.cube.nanotimer.services.db.CaseKnowledgeStore;
import com.cube.nanotimer.services.db.SolveReadingStore;
import com.cube.nanotimer.services.db.DB;
import com.cube.nanotimer.session.AverageRecords;
import com.cube.nanotimer.session.CaseKnowledge;
import com.cube.nanotimer.session.CoachDay;
import com.cube.nanotimer.session.MethodStatistics;
import com.cube.nanotimer.session.TimesStatistics;
import com.cube.nanotimer.session.TodayVsUsual;
import com.cube.nanotimer.vo.BackupCounts;
import com.cube.nanotimer.vo.BlindMethod;
import com.cube.nanotimer.vo.CaseHistory;
import com.cube.nanotimer.vo.StepSummary;
import com.cube.nanotimer.vo.CaseSolve;
import com.cube.nanotimer.vo.CubeMethod;
import com.cube.nanotimer.vo.CubeType;
import com.cube.nanotimer.vo.ExportResult;
import com.cube.nanotimer.vo.FrequencyData;
import com.cube.nanotimer.vo.PieceMark;
import com.cube.nanotimer.vo.ProgressListener;
import com.cube.nanotimer.vo.ScrambleType;
import com.cube.nanotimer.vo.SessionDetails;
import com.cube.nanotimer.vo.SolveAverages;
import com.cube.nanotimer.vo.SolveHistory;
import com.cube.nanotimer.vo.SolveStep;
import com.cube.nanotimer.vo.SessionTimes;
import com.cube.nanotimer.vo.SolveTime;
import com.cube.nanotimer.vo.SolveTimeAverages;
import com.cube.nanotimer.vo.SolveType;
import com.cube.nanotimer.vo.SolveTypeStep;
import com.cube.nanotimer.vo.StepStats;
import com.cube.nanotimer.vo.TimerQuickAction;
import com.cube.nanotimer.vo.TimesSort;
import com.cube.nanotimer.vo.drill.DrillCaseAttempt;
import com.cube.nanotimer.vo.drill.DrillCaseRep;
import com.cube.nanotimer.vo.drill.DrillCaseStats;
import com.cube.nanotimer.vo.drill.DrillCrossRep;
import com.cube.nanotimer.vo.drill.DrillEnd;
import com.cube.nanotimer.vo.drill.DrillRecord;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Random;
import java.util.Set;
import java.util.TimeZone;
import java.util.UUID;

public class ServiceProviderImpl implements ServiceProvider {

  /** A step row's time as its case is timed, the PLL's final AUF left out. */
  private static final String CASE_TIME = "(s." + DB.COL_SMARTCUBE_SOLVESTEP_TIME
      + " - s." + DB.COL_SMARTCUBE_SOLVESTEP_FINAL_AUF + ")";

  /** Keeps look-ahead, first-pair and back-slot reps out of the per-case figures: none is a case. */
  private static String perCaseRep(String alias) {
    return "(" + alias + DB.COL_DRILL_REP_CASE + " <> '" + DB.DRILL_REP_LOOKAHEAD_CASE + "' AND "
        + alias + DB.COL_DRILL_REP_CASE + " <> '" + DB.DRILL_REP_FIRST_PAIR_CASE + "' AND "
        + alias + DB.COL_DRILL_REP_CASE + " NOT LIKE 'pair\\_%\\_b_' ESCAPE '\\')";
  }

  /** The per-case reps the coach reads: never a CMLL, which the coach does not speak of. */
  private static String coachCaseRep(String alias) {
    return "(" + perCaseRep(alias) + " AND " + alias + DB.COL_DRILL_REP_CASE
        + " NOT LIKE 'cmll\\_%' ESCAPE '\\')";
  }

  private SQLiteDatabase db;

  private SolveType currentSolveType;
  private List<CachedTime> cachedSolveTimes;
  private Map<Integer, Long> cachedBestAverages = new HashMap<Integer, Long>();
  private Long cachedLifetimeBest;

  private final Object cacheSyncHelper = new Object();

  private final int CACHE_MAX_SIZE = 1010;
  private final int CACHE_MIN_SIZE = 1000;
  private final int HISTORY_PAGE_SIZE = 20;
  private final int SESSION_TIMES_COUNT = 12;
  private final int MAX_AVERAGE_COUNT = 100;
  private final int MIN_TIMES_BEFORE_PB_FLAG = 12;

  public ServiceProviderImpl(SQLiteDatabase db) {
    this.db = db;
  }

  @Override
  public List<CubeType> getCubeTypes(boolean getEmpty) {
    List<CubeType> cubeTypes = new ArrayList<CubeType>();
    StringBuilder q = new StringBuilder();
    q.append("SELECT ").append(DB.COL_ID);
    q.append(" FROM ").append(DB.TABLE_CUBETYPE);
    if (!getEmpty) {
      q.append(" WHERE 0 < (");
      q.append("     SELECT COUNT(*) FROM ").append(DB.TABLE_SOLVETYPE);
      q.append("     WHERE ").append(DB.TABLE_SOLVETYPE).append(".").append(DB.COL_SOLVETYPE_CUBETYPE_ID);
      q.append("         = ").append(DB.TABLE_CUBETYPE).append(".").append(DB.COL_ID).append(")");
    }
    Cursor cursor = db.rawQuery(q.toString(), null);
    if (cursor != null) {
      for (cursor.moveToFirst(); !cursor.isAfterLast(); cursor.moveToNext()) {
        cubeTypes.add(CubeType.getCubeType(cursor.getInt(0)));
      }
      cursor.close();
    }
    // Sort by enum declaration order so the puzzle list follows CubeType's order
    // rather than the DB id order (lets FTO appear after Megaminx despite its higher id).
    Collections.sort(cubeTypes, new Comparator<CubeType>() {
      @Override
      public int compare(CubeType c1, CubeType c2) {
        return Integer.compare(c1.ordinal(), c2.ordinal());
      }
    });
    return cubeTypes;
  }

  @Override
  public Map<Integer, Integer> getSolvesCountPerCubeType() {
    StringBuilder q = new StringBuilder();
    q.append("SELECT ").append(DB.TABLE_SOLVETYPE).append(".").append(DB.COL_SOLVETYPE_CUBETYPE_ID);
    q.append("     , COUNT(*)");
    q.append(" FROM ").append(DB.TABLE_TIMEHISTORY);
    q.append(" JOIN ").append(DB.TABLE_SOLVETYPE);
    q.append("   ON ").append(DB.TABLE_SOLVETYPE).append(".").append(DB.COL_ID);
    q.append("    = ").append(DB.TABLE_TIMEHISTORY).append(".").append(DB.COL_TIMEHISTORY_SOLVETYPE_ID);
    q.append(" GROUP BY ").append(DB.TABLE_SOLVETYPE).append(".").append(DB.COL_SOLVETYPE_CUBETYPE_ID);
    return getCountsPerId(q.toString(), null);
  }

  @Override
  public Map<Integer, Integer> getSolvesCountPerSolveType(CubeType cubeType) {
    StringBuilder q = new StringBuilder();
    q.append("SELECT ").append(DB.TABLE_TIMEHISTORY).append(".").append(DB.COL_TIMEHISTORY_SOLVETYPE_ID);
    q.append("     , COUNT(*)");
    q.append(" FROM ").append(DB.TABLE_TIMEHISTORY);
    q.append(" JOIN ").append(DB.TABLE_SOLVETYPE);
    q.append("   ON ").append(DB.TABLE_SOLVETYPE).append(".").append(DB.COL_ID);
    q.append("    = ").append(DB.TABLE_TIMEHISTORY).append(".").append(DB.COL_TIMEHISTORY_SOLVETYPE_ID);
    if (cubeType != null) {
      q.append(" WHERE ").append(DB.TABLE_SOLVETYPE).append(".").append(DB.COL_SOLVETYPE_CUBETYPE_ID).append(" = ?");
    }
    q.append(" GROUP BY ").append(DB.TABLE_TIMEHISTORY).append(".").append(DB.COL_TIMEHISTORY_SOLVETYPE_ID);
    return getCountsPerId(q.toString(), cubeType == null ? null : getStringArray(cubeType.getId()));
  }

  @Override
  public Map<Integer, Integer> getSolvesCountPerSolveType() {
    return getSolvesCountPerSolveType(null);
  }

  /** Runs a "SELECT id, COUNT(*) ... GROUP BY id" query into a map. Ids with no rows are absent. */
  private Map<Integer, Integer> getCountsPerId(String query, String[] params) {
    Map<Integer, Integer> counts = new HashMap<Integer, Integer>();
    Cursor cursor = db.rawQuery(query, params);
    if (cursor != null) {
      for (cursor.moveToFirst(); !cursor.isAfterLast(); cursor.moveToNext()) {
        counts.put(cursor.getInt(0), cursor.getInt(1));
      }
      cursor.close();
    }
    return counts;
  }

  @Override
  public List<SolveType> getSolveTypes(CubeType cubeType) {
    List<SolveType> solveTypes = new ArrayList<SolveType>();
    StringBuilder q = new StringBuilder();
    q.append("SELECT ").append(DB.COL_ID);
    q.append(", ").append(DB.COL_SOLVETYPE_NAME);
    q.append(", ").append(DB.COL_SOLVETYPE_BLIND);
    q.append(", ").append(DB.COL_SOLVETYPE_SCRAMBLE_TYPE);
    q.append(", ").append(DB.COL_SOLVETYPE_CUBETYPE_ID);
    q.append(", ").append(DB.COL_SOLVETYPE_QUICK_ACTION);
    q.append(", ").append(DB.COL_SOLVETYPE_INSPECTION);
    q.append(", ").append(DB.COL_SOLVETYPE_METHOD);
    q.append(" FROM ").append(DB.TABLE_SOLVETYPE);
    q.append(" WHERE ").append(DB.COL_SOLVETYPE_CUBETYPE_ID).append(" = ?");
    q.append(" ORDER BY ").append(DB.COL_SOLVETYPE_POSITION);
    Cursor cursor = db.rawQuery(q.toString(), getStringArray(cubeType.getId()));
    if (cursor != null) {
      for (cursor.moveToFirst(); !cursor.isAfterLast(); cursor.moveToNext()) {
        SolveType st = new SolveType(cursor.getInt(0), cursor.getString(1), (cursor.getInt(2) == 1), toScrambleType(cubeType, cursor.getString(3)), cursor.getInt(4));
        st.setQuickAction(cursor.isNull(5) ? null : TimerQuickAction.fromId(cursor.getInt(5)));
        st.setInspection(cursor.getInt(6) == 1);
        setMethodCode(st, cursor.getString(7));
        st.setSteps(getSolveTypeSteps(st.getId()).toArray(new SolveTypeStep[0]));
        solveTypes.add(st);
      }
      cursor.close();
    }
    return solveTypes;
  }

  private List<SolveTypeStep> getSolveTypeSteps(int solveTypeId) {
    List<SolveTypeStep> solveTypeSteps = new ArrayList<SolveTypeStep>();
    StringBuilder q = new StringBuilder();
    q.append("SELECT ").append(DB.COL_ID).append(", ").append(DB.COL_SOLVETYPESTEP_NAME);
    q.append(" FROM ").append(DB.TABLE_SOLVETYPESTEP);
    q.append(" WHERE ").append(DB.COL_SOLVETYPESTEP_SOLVETYPE_ID).append(" = ?");
    q.append(" ORDER BY ").append(DB.COL_SOLVETYPESTEP_POSITION);
    Cursor cursor = db.rawQuery(q.toString(), getStringArray(solveTypeId));
    if (cursor != null) {
      for (cursor.moveToFirst(); !cursor.isAfterLast(); cursor.moveToNext()) {
        SolveTypeStep st = new SolveTypeStep();
        st.setId(cursor.getInt(0));
        st.setName(cursor.getString(1));
        solveTypeSteps.add(st);
      }
      cursor.close();
    }
    return solveTypeSteps;
  }

  @Override
  public SolveAverages saveTime(SolveTime solveTime) {
    return saveTime(solveTime, true);
  }

  public SolveAverages saveTime(SolveTime solveTime, boolean updateCachesFromDB) {
    syncCaches(solveTime.getSolveType());
    if (solveTime.getId() > 0) {
      return updateTime(solveTime);
    } else {
      return createTime(solveTime, updateCachesFromDB);
    }
  }

  @Override
  public SolveAverages saveTimes(List<SolveTime> solveTimes, ProgressListener progressListener) {
    if (solveTimes.size() == 0) {
      return null;
    }
    SolveType solveType = solveTimes.get(0).getSolveType();
    syncCaches(solveType);
    int i = 0;
    for (SolveTime solveTime : solveTimes) {
      createTime(solveTime, false);
      if (progressListener != null) {
        progressListener.onProgress(++i);
      }
    }
    long oldest = Long.MAX_VALUE;
    for (SolveTime solveTime : solveTimes) {
      oldest = Math.min(oldest, solveTime.getTimestamp());
    }
    AverageRecordsStore.update(db, solveType.getId(), oldest); // imported solves can be older than existing ones
    return updateAveragesAndPBCaches(solveType);
  }

  private SolveAverages updateTime(SolveTime solveTime) {
    ContentValues values = new ContentValues();
    values.put(DB.COL_TIMEHISTORY_TIME, solveTime.getTime());
    values.put(DB.COL_TIMEHISTORY_TIME_BEFORE_DNF, solveTime.getTimeBeforeDnf()); // written even when null: undoing a DNF clears it
    values.put(DB.COL_TIMEHISTORY_PLUSTWO, solveTime.isPlusTwo() ? 1 : 0);
    values.put(DB.COL_TIMEHISTORY_COMMENT, (solveTime.getComment() != null) ? solveTime.getComment() : "");
    long previousBestTime = getBestTimeBefore(solveTime);
    boolean recheckPBs = false;
    if (isTimeBetter(previousBestTime, solveTime.getTime())) {
      if (!solveTime.isPb() && getTimesCountBefore(solveTime) >= MIN_TIMES_BEFORE_PB_FLAG) {
        solveTime.setPb(true);
      }
      recheckPBs = true;
    } else if (solveTime.isPb() && (solveTime.isDNF() || previousBestTime <= solveTime.getTime())) {
      // this isn't the best time anymore
      solveTime.setPb(false);
      recheckPBs = true;
    }
    if (!solveTime.isDNF()) {
      previousBestTime = Math.min(previousBestTime, solveTime.getTime());
    }
    values.put(DB.COL_TIMEHISTORY_PB, solveTime.isPb() ? 1 : 0);
    db.update(DB.TABLE_TIMEHISTORY, values, DB.COL_ID + " = ?", getStringArray(solveTime.getId()));
    // A DNF has no time to read a case out of, and taking one back hands the case back.
    CaseKnowledgeStore.update(db, smartcubeStepNames(solveTime.getId()));
    synchronized (cacheSyncHelper) {
      for (CachedTime ct : cachedSolveTimes) {
        if (ct.getSolveId() == solveTime.getId()) {
          ct.setTime(solveTime.getTime());
          break;
        }
      }
    }

    recalculateAverages(solveTime.getTimestamp(), solveTime.getSolveType());

    loadBestAverages(solveTime.getSolveType().getId());
    loadLifetimeBest(solveTime.getSolveType().getId());

    if (recheckPBs) {
      checkNewerPBs(previousBestTime, solveTime);
    }

    SolveAverages solveAverages = getSolveAverages(solveTime.getSolveType());
    solveAverages.setSolveTime(solveTime);
    fillRank(solveAverages, solveTime);

    return solveAverages;
  }

  private void checkNewerPBs(long previousBestTime, SolveTime solveTime) {
    // Update PB flags of times newer than ts
    StringBuilder q = new StringBuilder();
    q.append("SELECT ").append(DB.COL_ID);
    q.append(" , ").append(DB.COL_TIMEHISTORY_TIME);
    q.append(" , ").append(DB.COL_TIMEHISTORY_TIMESTAMP);
    q.append(" , ").append(DB.COL_TIMEHISTORY_PB);
    q.append(" , ").append(DB.COL_TIMEHISTORY_SOLVETYPE_ID);
    q.append(" FROM ").append(DB.TABLE_TIMEHISTORY);
    q.append(" WHERE ").append(DB.COL_TIMEHISTORY_TIMESTAMP).append(" > ?");
    q.append("   AND ").append(DB.COL_TIMEHISTORY_SOLVETYPE_ID).append(" = ?");
    q.append(" ORDER BY ").append(DB.COL_TIMEHISTORY_TIMESTAMP);
    Cursor cursor = db.rawQuery(q.toString(), getStringArray(solveTime.getTimestamp(), solveTime.getSolveType().getId()));
    if (cursor != null) {
      long curBestTime = previousBestTime;
      boolean isMinTimesReached = false;
      for (cursor.moveToFirst(); !cursor.isAfterLast(); cursor.moveToNext()) {
        int solveTimeId = cursor.getInt(0);
        long time = cursor.getInt(1);
        long timestamp = cursor.getLong(2);
        boolean pb = (cursor.getInt(3) == 1);
        int solveTypeId = cursor.getInt(4);
        boolean isBetter = isTimeBetter(curBestTime, time);
        if (isBetter && (isMinTimesReached || getTimesCountBefore(timestamp, solveTypeId) >= MIN_TIMES_BEFORE_PB_FLAG)) {
          if (!pb) {
            ContentValues values = new ContentValues();
            values.put(DB.COL_TIMEHISTORY_PB, 1);
            db.update(DB.TABLE_TIMEHISTORY, values, DB.COL_ID + " = ?", getStringArray(solveTimeId));
          }
          isMinTimesReached = true;
        } else if (pb) {
          ContentValues values = new ContentValues();
          values.put(DB.COL_TIMEHISTORY_PB, 0);
          db.update(DB.TABLE_TIMEHISTORY, values, DB.COL_ID + " = ?", getStringArray(solveTimeId));
        }
        if (isBetter) {
          curBestTime = time;
        }
      }
      cursor.close();
    }
  }

  private int getTimesCountBefore(SolveTime solveTime) {
    return getTimesCountBefore(solveTime.getTimestamp(), solveTime.getSolveType().getId());
  }

  private int getTimesCountBefore(long timestamp, int solveTypeId) {
    StringBuilder q = new StringBuilder();
    q.append("SELECT COUNT(*)");
    q.append(" FROM ").append(DB.TABLE_TIMEHISTORY);
    q.append(" WHERE ").append(DB.COL_TIMEHISTORY_TIMESTAMP).append(" < ?");
    q.append("   AND ").append(DB.COL_TIMEHISTORY_SOLVETYPE_ID).append(" = ?");
    Cursor cursor = db.rawQuery(q.toString(), getStringArray(timestamp, solveTypeId));
    int count = 0;
    if (cursor != null) {
      if (cursor.moveToFirst()) {
        count = cursor.getInt(0);
      }
      cursor.close();
    }
    return count;
  }

  private int getBestTimeBefore(SolveTime solveTime) {
    StringBuilder q = new StringBuilder();
    q.append("SELECT MIN(").append(DB.COL_TIMEHISTORY_TIME).append(")");
    q.append(" FROM ").append(DB.TABLE_TIMEHISTORY);
    q.append(" WHERE ").append(DB.COL_TIMEHISTORY_TIME).append(" > 0");
    q.append("   AND ").append(DB.COL_TIMEHISTORY_TIMESTAMP).append(" < ?");
    q.append("   AND ").append(DB.COL_TIMEHISTORY_SOLVETYPE_ID).append(" = ?");
    Cursor cursor = db.rawQuery(q.toString(), getStringArray(solveTime.getTimestamp(), solveTime.getSolveType().getId()));
    int time = -1;
    if (cursor != null) {
      if (cursor.moveToFirst()) {
        int val = cursor.getInt(0);
        if (val > 0) { // if something was found (min returns 0 otherwise)
          time = val;
        }
      }
      cursor.close();
    }
    return time;
  }

  private SolveAverages createTime(SolveTime solveTime, boolean updateCachesFromDB) {
    CachedTime cachedTime = new CachedTime(solveTime);
    synchronized (cacheSyncHelper) {
      int i;
      for (i = 0; i < cachedSolveTimes.size(); i++) {
        if (solveTime.getTimestamp() >= cachedSolveTimes.get(i).getTimestamp()) {
          break;
        }
      }
      cachedSolveTimes.add(i, cachedTime);
      if (cachedSolveTimes.size() > CACHE_MAX_SIZE) {
        cachedSolveTimes.remove(cachedSolveTimes.size() - 1);
      }
    }
    Long avg5;
    if (currentSolveType.isBlind()) {
      avg5 = getLastMean(3);
    } else {
      avg5 = getLastAvg(5);
    }
    Long avg12 = getLastAvg(12);
    Long avg50 = getLastAvg(50);
    Long avg100 = getLastAvg(100);

    int avgPb = newAverageRecords(solveTime, avg5, avg12, avg50, avg100);
    solveTime.setAverageRecords(AverageRecordsStore.sizes(avgPb, currentSolveType.isBlind()));
    syncBestAveragesWithCurrent(avg5, avg12, avg50, avg100);
    if (isTimeBetter(cachedLifetimeBest, solveTime.getTime()) && cachedSolveTimes.size() >= MIN_TIMES_BEFORE_PB_FLAG) {
      solveTime.setPb(true);
      cachedLifetimeBest = solveTime.getTime();
    }

    ContentValues values = new ContentValues();
    values.put(DB.COL_TIMEHISTORY_TIME, solveTime.getTime());
    values.put(DB.COL_TIMEHISTORY_TIME_BEFORE_DNF, solveTime.getTimeBeforeDnf()); // an imported DNF can already carry one
    values.put(DB.COL_TIMEHISTORY_SOLVETYPE_ID, solveTime.getSolveType().getId());
    values.put(DB.COL_TIMEHISTORY_SCRAMBLE, solveTime.getScramble());
    values.put(DB.COL_TIMEHISTORY_COMMENT, solveTime.getComment());
    values.put(DB.COL_TIMEHISTORY_TIMESTAMP, solveTime.getTimestamp());
    values.put(DB.COL_TIMEHISTORY_PLUSTWO, solveTime.isPlusTwo() ? 1 : 0);
    values.put(DB.COL_TIMEHISTORY_PB, solveTime.isPb() ? 1 : 0);
    values.put(DB.COL_TIMEHISTORY_AVG_PB, avgPb);
    values.put(DB.COL_TIMEHISTORY_AVG5, avg5);
    values.put(DB.COL_TIMEHISTORY_AVG12, avg12);
    values.put(DB.COL_TIMEHISTORY_AVG50, avg50);
    values.put(DB.COL_TIMEHISTORY_AVG100, avg100);
    if (solveTime.hasSmartcubeBreakdown()) {
      values.put(DB.COL_TIMEHISTORY_SMARTCUBE_METHOD, solveTime.getSmartcubeMethod().getCode());
    }
    if (solveTime.hasSmartcubeMoves()) { // kept even when no method matched: the breakdown is optional, the solution is not
      values.put(DB.COL_TIMEHISTORY_SMARTCUBE_MOVES, solveTime.getSmartcubeMoves());
      values.put(DB.COL_TIMEHISTORY_SMARTCUBE_GYRO, solveTime.getSmartcubeGyroTrack()); // null unless the cube had a gyro
      values.put(DB.COL_TIMEHISTORY_SMARTCUBE_CUBE, solveTime.getSmartcubeCube());
    }
    // Only alongside a breakdown: on its own there are no steps for it to point into.
    if (solveTime.hasSmartcubeBreakdown() && solveTime.getSmartcubeStoppedStep() != null) {
      values.put(DB.COL_TIMEHISTORY_SMARTCUBE_STOPPED_STEP, solveTime.getSmartcubeStoppedStep());
    }
    long historyId = db.insert(DB.TABLE_TIMEHISTORY, null, values);
    if (solveTime.hasSteps()) {
      Iterator<SolveTypeStep> stsIt = getSolveTypeSteps(solveTime.getSolveType().getId()).iterator();
      for (Long stepTime : solveTime.getStepsTimes()) {
        values = new ContentValues();
        values.put(DB.COL_TIMEHISTORYSTEP_TIME, stepTime);
        values.put(DB.COL_TIMEHISTORYSTEP_SOLVETYPESTEP_ID, stsIt.next().getId());
        values.put(DB.COL_TIMEHISTORYSTEP_TIMEHISTORY_ID, historyId);
        db.insert(DB.TABLE_TIMEHISTORYSTEP, null, values);
      }
    }
    if (solveTime.hasSmartcubeBreakdown()) {
      // the solve is evidence about the cases it was dealt
      CaseKnowledgeStore.update(db,
          insertSmartcubeSteps(historyId, solveTime.getSmartcubeSteps()));
    }
    cachedTime.setSolveId((int) historyId);
    solveTime.setId((int) historyId);

    SolveAverages solveAverages = null;
    if (updateCachesFromDB) {
      solveAverages = updateAveragesAndPBCaches(solveTime.getSolveType());
      solveAverages.setSolveTime(solveTime);
      fillRank(solveAverages, solveTime);
    }
    return solveAverages;
  }

  private SolveAverages updateAveragesAndPBCaches(SolveType solveType) {
    if (solveType == null) {
      return null;
    }
    loadBestAverages(solveType.getId());
    loadLifetimeBest(solveType.getId());
    return getSolveAverages(solveType);
  }

  @Override
  public SolveAverages getSolveAverages(SolveType solveType) {
    syncCaches(solveType);
    SolveAverages solveAverages = new SolveAverages();
    if (solveType.isBlind()) {
      solveAverages.setMeanOf3(getLastMean(3));
      solveAverages.setBestOf3(cachedBestAverages.get(5)); // DB column avg5 contains the mean of 3 for blind
      Long[] averages = getSuccessAverages(new int[] { 12, 50, 100 });
      solveAverages.setAvgOf12(averages[0]);
      solveAverages.setAvgOf50(averages[1]);
      solveAverages.setAvgOf100(averages[2]);
      solveAverages.setAvgOfLifetime(getLastSuccessMean(1000, true));
      solveAverages.setBestOfLifetime(cachedLifetimeBest);
      solveAverages.setAccuracyOf12(getLastAccuracy(12, false));
      solveAverages.setAccuracyOf50(getLastAccuracy(50, false));
      solveAverages.setAccuracyOf100(getLastAccuracy(100, false));
      solveAverages.setLifetimeAccuracy(getLastAccuracy(1000, true));
    } else {
      solveAverages.setMeanOf3(getLastMean(3));
      solveAverages.setAvgOf5(getLastAvg(5));
      solveAverages.setAvgOf12(getLastAvg(12));
      solveAverages.setAvgOf50(getLastAvg(50));
      solveAverages.setAvgOf100(getLastAvg(100));
      solveAverages.setAvgOfLifetime(getLastSuccessMean(1000, true));
      solveAverages.setBestOf5(cachedBestAverages.get(5));
      solveAverages.setBestOf12(cachedBestAverages.get(12));
      solveAverages.setBestOf50(cachedBestAverages.get(50));
      solveAverages.setBestOf100(cachedBestAverages.get(100));
      solveAverages.setBestOfLifetime(cachedLifetimeBest);
    }
    // The splits are what the timer screen reads of a solve type timed in steps, but the solve
    // still has a total, and the history screen states it, so the totals above are filled either way.
    if (solveType.hasSteps()) {
      setStepsAverages(solveAverages, solveType);
    }
    return solveAverages;
  }

  void setStepsAverages(SolveAverages solveAverages, SolveType solveType) {
    if (!solveType.hasSteps()) {
      return;
    }
    List<List<Long>> stepsTimes = new ArrayList<List<Long>>();
    StringBuilder q = new StringBuilder();
    q.append("SELECT ").append(DB.TABLE_SOLVETYPESTEP).append(".").append(DB.COL_SOLVETYPESTEP_POSITION).append(",");
    q.append("       ").append(DB.TABLE_TIMEHISTORYSTEP).append(".").append(DB.COL_TIMEHISTORYSTEP_TIME);
    q.append(" FROM ").append(DB.TABLE_TIMEHISTORY);
    q.append(" JOIN ").append(DB.TABLE_TIMEHISTORYSTEP);
    q.append("   ON ").append(DB.TABLE_TIMEHISTORYSTEP).append(".").append(DB.COL_TIMEHISTORYSTEP_TIMEHISTORY_ID);
    q.append("    = ").append(DB.TABLE_TIMEHISTORY).append(".").append(DB.COL_ID);
    q.append(" JOIN ").append(DB.TABLE_SOLVETYPESTEP);
    q.append("   ON ").append(DB.TABLE_SOLVETYPESTEP).append(".").append(DB.COL_ID);
    q.append("    = ").append(DB.TABLE_TIMEHISTORYSTEP).append(".").append(DB.COL_TIMEHISTORYSTEP_SOLVETYPESTEP_ID);
    q.append(" WHERE ").append(DB.TABLE_TIMEHISTORY).append(".").append(DB.COL_TIMEHISTORY_SOLVETYPE_ID).append(" = ?");
    q.append("   AND ").append(DB.TABLE_TIMEHISTORY).append(".").append(DB.COL_TIMEHISTORY_TIME).append(" > 0");
    q.append(" ORDER BY ").append(DB.COL_SOLVETYPESTEP_POSITION).append(", ").append(DB.COL_TIMEHISTORY_TIMESTAMP).append(" DESC");
    Cursor cursor = db.rawQuery(q.toString(), getStringArray(solveType.getId()));
    if (cursor != null) {
      int curStep = -1;
      List<Long> times = new ArrayList<Long>();
      for (cursor.moveToFirst(); !cursor.isAfterLast(); cursor.moveToNext()) {
        int step = cursor.getInt(0);
        if (step != curStep) {
          if (times.size() > 0) {
            stepsTimes.add(times);
          }
          times = new ArrayList<Long>();
          curStep = step;
        }
        times.add(cursor.getLong(1));
      }
      if (times.size() > 0) {
        stepsTimes.add(times);
      }
      cursor.close();
    }

    if (stepsTimes.size() > 0) {
      Map<Integer, List<Long>> averages = new HashMap<Integer, List<Long>>();
      long[] stepsSums = new long[stepsTimes.size()];
      int timesCount = stepsTimes.get(0).size();
      int[] avgsToGet = new int[] { 5, 12, 50, 100 };
      for (int i = 0; i < stepsTimes.size(); i++) {
        List<Long> st = stepsTimes.get(i);
        TimesStatistics session = new TimesStatistics(st);
        for (int a : avgsToGet) {
          if (averages.get(a) == null) {
            averages.put(a, new ArrayList<Long>());
          }
          averages.get(a).add(session.getAverageOf(a));
        }
        for (int j = 0; j < st.size(); j++) {
          stepsSums[i] += st.get(j);
        }
      }
      for (int a : avgsToGet) {
        List<Long> avgs = averages.get(a);
        if (avgs.get(0) == -2) {
          avgs = null;
        }
        solveAverages.setStepsAvgOf(a, avgs);
      }

      List<Long> lifeAvgs = new ArrayList<Long>();
      for (long l : stepsSums) {
        lifeAvgs.add(l / timesCount);
      }
      solveAverages.setStepsAvgOfLifetime(lifeAvgs);
    }
  }

  /** The {@link AverageRecordsStore} bitmask of a new solve, computed before it is inserted. */
  private int newAverageRecords(SolveTime solveTime, Long... averages) {
    int[] cacheKeys = { 5, 12, 50, 100 }; // the avg5 column (Mo3 for blind) is cached under key 5
    for (int i = 0; i < averages.length; i++) {
      if (isTimeBetter(cachedBestAverages.get(cacheKeys[i]), averages[i])) { // query the warm-up count only when needed
        AverageRecords records = AverageRecordsStore.recordsBefore(db, solveTime.getSolveType().getId(), solveTime.getTimestamp());
        return AverageRecordsStore.mask(records.next(averages), currentSolveType.isBlind());
      }
    }
    return 0;
  }

  private void syncBestAveragesWithCurrent(Long avg5, Long avg12, Long avg50, Long avg100) {
    if (isTimeBetter(cachedBestAverages.get(5), avg5) || avg5 == null) {
      cachedBestAverages.put(5, avg5);
    }
    if (isTimeBetter(cachedBestAverages.get(12), avg12) || avg12 == null) {
      cachedBestAverages.put(12, avg12);
    }
    if (isTimeBetter(cachedBestAverages.get(50), avg50) || avg50 == null) {
      cachedBestAverages.put(50, avg50);
    }
    if (isTimeBetter(cachedBestAverages.get(100), avg100) || avg100 == null) {
      cachedBestAverages.put(100, avg100);
    }
  }

  private boolean isTimeBetter(Long oldVal, Long newVal) {
    if ((oldVal == null || oldVal == -1) && newVal != null && newVal > 0) {
      return true;
    } else if (oldVal != null && newVal != null && newVal < oldVal && newVal > 0) {
      return true;
    } else {
      return false;
    }
  }

  @Override
  public SolveAverages deleteTime(SolveTime solveTime) {
    int i = 0;
    syncCaches(solveTime.getSolveType());
    // remove from cache
    synchronized (cacheSyncHelper) {
      for (CachedTime ct : cachedSolveTimes) {
        if (ct.getSolveId() == solveTime.getId()) {
          cachedSolveTimes.remove(i);
          break;
        }
        i++;
      }
    }

    // remove from DB
    List<String> cases = smartcubeStepNames(solveTime.getId()); // read before the rows go
    db.delete(DB.TABLE_TIMEHISTORYSTEP, DB.COL_TIMEHISTORYSTEP_TIMEHISTORY_ID + " = ?", getStringArray(solveTime.getId()));
    db.delete(DB.TABLE_SMARTCUBE_SOLVESTEP, DB.COL_SMARTCUBE_SOLVESTEP_TIMEHISTORY_ID + " = ?", getStringArray(solveTime.getId()));
    SolveReadingStore.forget(db, solveTime.getId());
    db.delete(DB.TABLE_TIMEHISTORY, DB.COL_ID + " = ?", getStringArray(solveTime.getId()));
    CaseKnowledgeStore.update(db, cases); // the solve no longer says anything about its cases

    if (cachedSolveTimes.size() == CACHE_MIN_SIZE) { // re-read the cache if we reach the minimum size
      loadSolveTimes(solveTime.getSolveType().getId());
    }

    recalculateAverages(solveTime.getTimestamp(), solveTime.getSolveType());
    loadBestAverages(solveTime.getSolveType().getId());
    loadLifetimeBest(solveTime.getSolveType().getId());

    long previousBest = getBestTimeBefore(solveTime);
    if (isTimeBetter(previousBest, solveTime.getTime())) {
      checkNewerPBs(previousBest, solveTime);
    }

    return getSolveAverages(solveTime.getSolveType());
  }

  @Override
  public SolveHistory getPagedHistory(SolveType solveType, TimesSort timesSort) {
    return getPagedHistory(solveType, null, timesSort);
  }

  @Override
  public SolveHistory getPagedHistory(SolveType solveType, Long from, TimesSort timesSort) {
    SolveHistory solveHistory = new SolveHistory();
    solveHistory.setSolveTimes(getHistoryTimes(solveType, from, true, HISTORY_PAGE_SIZE, timesSort));
    solveHistory.setSolvesCount(getHistorySolvesCount(solveType));
    return solveHistory;
  }

  @Override
  public SolveHistory getHistory(SolveType solveType, Long from) {
    SolveHistory solveHistory = new SolveHistory();
    solveHistory.setSolveTimes(getHistoryTimes(solveType, from, false, null, TimesSort.TIMESTAMP));
    solveHistory.setSolvesCount(getHistorySolvesCount(solveType));
    return solveHistory;
  }

  @Override
  public SolveHistory getLastSolves(SolveType solveType, int count) {
    SolveHistory solveHistory = new SolveHistory();
    solveHistory.setSolveTimes(getHistoryTimes(solveType, null, true, count, TimesSort.TIMESTAMP));
    solveHistory.setSolvesCount(getHistorySolvesCount(solveType));
    return solveHistory;
  }

  public List<SolveTime> getHistoryTimes(SolveType solveType, Long from, boolean searchInPast, Integer pageSize, TimesSort timesSort) {
    StringBuilder q = historySelect(timesSort.isAverage());
    if (timesSort.isAverage()) {
      return readHistoryTimes(solveType, averageSortQuery(q, timesSort, from, pageSize),
          getStringArray(solveType.getId()), true);
    }
    String sortColumn = DB.COL_TIMEHISTORY_TIMESTAMP;
    if (timesSort == TimesSort.TIME) {
      sortColumn = DB.COL_TIMEHISTORY_TIME;
    }
    if (from != null) {
      String fromSymbol = " < ";
      if (timesSort == TimesSort.TIMESTAMP && !searchInPast) {
        fromSymbol = " >= ";
      } else if (timesSort == TimesSort.TIME && searchInPast) {
        fromSymbol = " > ";
      }
      q.append("   AND ").append(sortColumn).append(" ").append(fromSymbol).append(" ?");
    }
    String sortOrder = " DESC";
    if (timesSort == TimesSort.TIME) {
      sortOrder = " ASC";
      q.append("   AND ").append(DB.COL_TIMEHISTORY_TIME).append(" > 0");
    }
    q.append(" ORDER BY ").append(sortColumn).append(sortOrder);
    if (pageSize != null) {
      q.append(" LIMIT ").append(pageSize);
    }
    String[] params = (from == null) ? getStringArray(solveType.getId()) : getStringArray(solveType.getId(), from);
    return readHistoryTimes(solveType, q.toString(), params, false);
  }

  /** The history columns {@link #readHistoryTimes} reads, over one solve type's solves. */
  private StringBuilder historySelect(boolean withAverages) {
    StringBuilder q = new StringBuilder();
    q.append("SELECT ").append(DB.COL_ID);
    q.append("     , ").append(DB.COL_TIMEHISTORY_TIME);
    q.append("     , ").append(DB.COL_TIMEHISTORY_TIMESTAMP);
    q.append("     , ").append(DB.COL_TIMEHISTORY_SCRAMBLE);
    q.append("     , ").append(DB.COL_TIMEHISTORY_COMMENT);
    q.append("     , ").append(DB.COL_TIMEHISTORY_PLUSTWO);
    q.append("     , ").append(DB.COL_TIMEHISTORY_PB);
    q.append("     , ").append(DB.COL_TIMEHISTORY_SMARTCUBE_METHOD);
    q.append("     , ").append(DB.COL_TIMEHISTORY_SMARTCUBE_MOVES);
    q.append("     , ").append(DB.COL_TIMEHISTORY_SMARTCUBE_STOPPED_STEP);
    q.append("     , ").append(DB.COL_TIMEHISTORY_TIME_BEFORE_DNF);
    q.append("     , ").append(DB.COL_TIMEHISTORY_AVG_PB);
    if (withAverages) {
      for (String column : AverageRecordsStore.COLUMNS) {
        q.append("     , ").append(column);
      }
    }
    q.append(" FROM ").append(DB.TABLE_TIMEHISTORY);
    q.append(" WHERE ").append(DB.COL_TIMEHISTORY_SOLVETYPE_ID).append(" = ?");
    return q;
  }

  /**
   * Best average first. Paged by offset ({@code from} is the number of rows already loaded), since
   * paging by the last value would skip rows whose average equals it.
   */
  private String averageSortQuery(StringBuilder q, TimesSort timesSort, Long from, Integer pageSize) {
    String column = AverageRecordsStore.COLUMNS[Arrays.asList(5, 12, 50, 100).indexOf(timesSort.getAverageSize())];
    q.append("   AND ").append(column).append(" > 0");
    q.append(" ORDER BY ").append(column).append(", ").append(DB.COL_TIMEHISTORY_TIMESTAMP);
    q.append(" LIMIT ").append(pageSize == null ? -1 : pageSize);
    q.append(" OFFSET ").append(from == null ? 0 : from);
    return q.toString();
  }

  /** @param withAverages whether the query also selected the four average columns, after the others */
  private List<SolveTime> readHistoryTimes(SolveType solveType, String query, String[] params, boolean withAverages) {
    List<SolveTime> history = new ArrayList<SolveTime>();
    Cursor cursor = db.rawQuery(query, params);
    if (cursor != null) {
      for (cursor.moveToFirst(); !cursor.isAfterLast(); cursor.moveToNext()) {
        SolveTime st;
        if (withAverages) {
          SolveTimeAverages sta = new SolveTimeAverages();
          sta.setAvgOf5(getCursorLong(cursor, 12));
          sta.setAvgOf12(getCursorLong(cursor, 13));
          sta.setAvgOf50(getCursorLong(cursor, 14));
          sta.setAvgOf100(getCursorLong(cursor, 15));
          st = sta;
        } else {
          st = new SolveTime();
        }
        st.setId(cursor.getInt(0));
        st.setTime(cursor.getInt(1));
        st.setTimestamp(cursor.getLong(2));
        st.setScramble(cursor.getString(3));
        st.setComment(cursor.getString(4));
        st.setPlusTwo(cursor.getInt(5) == 1, false);
        st.setPb(cursor.getInt(6) == 1);
        st.setTimeBeforeDnf(getCursorLong(cursor, 10));
        st.setAverageRecords(AverageRecordsStore.sizes(cursor.getInt(11), solveType.isBlind()));
        st.setSolveType(solveType);
        if (solveType.hasSteps()) {
          List<Long> stepTimes = getSolveTimeSteps(st.getId());
          st.setStepsTimes(stepTimes.size() == 0 ? null : stepTimes.toArray(new Long[0]));
        }
        Integer stoppedStep = cursor.isNull(9) ? null : cursor.getInt(9);
        String method = cursor.getString(7);
        if (method != null) {
          st.setSmartcubeMethod(CubeMethod.fromCode(method));
          st.setSmartcubeSteps(getSmartcubeSteps(st.getId(), stoppedStep));
        }
        st.setSmartcubeMoves(cursor.getString(8));
        st.setSmartcubeStoppedStep(stoppedStep);
        history.add(st);
      }
      cursor.close();
    }
    return history;
  }

  private int getHistorySolvesCount(SolveType solveType) {
    int solvesCount = 0;
    StringBuilder q = new StringBuilder();
    q.append("SELECT COUNT(*)");
    q.append(" FROM ").append(DB.TABLE_TIMEHISTORY);
    q.append(" WHERE ").append(DB.COL_TIMEHISTORY_SOLVETYPE_ID).append(" = ?");
    Cursor cursor = db.rawQuery(q.toString(), getStringArray(solveType.getId()));
    if (cursor != null) {
      if (cursor.moveToFirst()) {
        solvesCount = cursor.getInt(0);
      }
      cursor.close();
    }
    return solvesCount;
  }

  private List<Long> getSolveTimeSteps(int solveTimeId) {
    List<Long> stepTimes = new ArrayList<Long>();
    StringBuilder q = new StringBuilder();
    q.append("SELECT ").append(DB.COL_TIMEHISTORYSTEP_TIME);
    q.append(" FROM ").append(DB.TABLE_TIMEHISTORYSTEP);
    q.append(" JOIN ").append(DB.TABLE_SOLVETYPESTEP);
    q.append("   ON ").append(DB.TABLE_SOLVETYPESTEP).append(".").append(DB.COL_ID);
    q.append("    = ").append(DB.TABLE_TIMEHISTORYSTEP).append(".").append(DB.COL_TIMEHISTORYSTEP_SOLVETYPESTEP_ID);
    q.append(" WHERE ").append(DB.COL_TIMEHISTORYSTEP_TIMEHISTORY_ID).append(" = ?");
    q.append(" ORDER BY ").append(DB.COL_SOLVETYPESTEP_POSITION);
    Cursor cursor = db.rawQuery(q.toString(), getStringArray(solveTimeId));
    if (cursor != null) {
      for (cursor.moveToFirst(); !cursor.isAfterLast(); cursor.moveToNext()) {
        stepTimes.add(cursor.getLong(0));
      }
      cursor.close();
    }
    return stepTimes;
  }

  /**
   * @return the step codes the breakdown was written under, which are the cases the solve is
   *     evidence about. Handed back rather than acted on here: re-reading a case costs an aggregate
   *     over the whole history of it, so one solve landing pays for it and a whole history being
   *     rewritten must not pay it once per solve.
   */
  private List<String> insertSmartcubeSteps(long historyId, List<SolveStep> steps) {
    List<String> cases = new ArrayList<String>();
    for (SolveStep step : steps) {
      insertSmartcubeStep(historyId, step.getStepIndex(), null, step);
      cases.add(step.getName());
      List<SolveStep> subSteps = step.getSubSteps();
      for (int i = 0; i < subSteps.size(); i++) {
        insertSmartcubeStep(historyId, step.getStepIndex(), i, subSteps.get(i));
      }
    }
    return cases;
  }

  /** The step codes of one solve's breakdown, its parts included. */
  private List<String> smartcubeStepNames(int solveTimeId) {
    List<String> names = new ArrayList<String>();
    Cursor cursor = db.rawQuery("SELECT " + DB.COL_SMARTCUBE_SOLVESTEP_NAME
        + " FROM " + DB.TABLE_SMARTCUBE_SOLVESTEP
        + " WHERE " + DB.COL_SMARTCUBE_SOLVESTEP_TIMEHISTORY_ID + " = ?",
        getStringArray(solveTimeId));
    if (cursor != null) {
      for (cursor.moveToFirst(); !cursor.isAfterLast(); cursor.moveToNext()) {
        names.add(cursor.getString(0));
      }
      cursor.close();
    }
    return names;
  }

  private void insertSmartcubeStep(long historyId, int stepIndex, Integer subIndex, SolveStep step) {
    ContentValues values = new ContentValues();
    values.put(DB.COL_SMARTCUBE_SOLVESTEP_STEP_INDEX, stepIndex);
    values.put(DB.COL_SMARTCUBE_SOLVESTEP_SUB_INDEX, subIndex); // null for the step itself
    values.put(DB.COL_SMARTCUBE_SOLVESTEP_NAME, step.getName());
    values.put(DB.COL_SMARTCUBE_SOLVESTEP_TIME, step.getTotalMs());
    values.put(DB.COL_SMARTCUBE_SOLVESTEP_RECOGNITION, step.getRecognitionMs());
    values.put(DB.COL_SMARTCUBE_SOLVESTEP_FINAL_AUF, step.getFinalAufMs());
    values.put(DB.COL_SMARTCUBE_SOLVESTEP_TIMEHISTORY_ID, historyId);
    db.insert(DB.TABLE_SMARTCUBE_SOLVESTEP, null, values);
  }

  /**
   * The method breakdown of one solve: a step per top-level row, its parts (the rows with a
   * sub_index) folded under it. NULL sub_index sorts first, so each step precedes its parts.
   *
   * @param stoppedStep the step the solve stopped in, null when it finished: that one step holds
   *     only the parts that were done, which is not visible in the rows themselves
   */
  private List<SolveStep> getSmartcubeSteps(int solveTimeId, Integer stoppedStep) {
    StringBuilder q = new StringBuilder();
    q.append("SELECT ").append(DB.COL_SMARTCUBE_SOLVESTEP_STEP_INDEX);
    q.append("     , ").append(DB.COL_SMARTCUBE_SOLVESTEP_SUB_INDEX);
    q.append("     , ").append(DB.COL_SMARTCUBE_SOLVESTEP_NAME);
    q.append("     , ").append(DB.COL_SMARTCUBE_SOLVESTEP_TIME);
    q.append("     , ").append(DB.COL_SMARTCUBE_SOLVESTEP_RECOGNITION);
    q.append("     , ").append(DB.COL_SMARTCUBE_SOLVESTEP_FINAL_AUF);
    q.append("  FROM ").append(DB.TABLE_SMARTCUBE_SOLVESTEP);
    q.append(" WHERE ").append(DB.COL_SMARTCUBE_SOLVESTEP_TIMEHISTORY_ID).append(" = ?");
    q.append(" ORDER BY ").append(DB.COL_SMARTCUBE_SOLVESTEP_STEP_INDEX);
    q.append("     , ").append(DB.COL_SMARTCUBE_SOLVESTEP_SUB_INDEX);

    List<SolveStep> steps = new ArrayList<SolveStep>();
    List<SolveStep> subSteps = new ArrayList<SolveStep>();
    int stepIndex = -1;
    String name = null;
    long recognitionMs = 0;
    long timeMs = 0;
    long finalAufMs = 0;
    boolean pending = false;
    Cursor cursor = db.rawQuery(q.toString(), getStringArray(solveTimeId));
    if (cursor != null) {
      for (cursor.moveToFirst(); !cursor.isAfterLast(); cursor.moveToNext()) {
        if (cursor.isNull(1)) { // a step: close the previous one, then start this one
          if (pending) {
            steps.add(new SolveStep(stepIndex, name, recognitionMs, timeMs - recognitionMs, subSteps,
                stoppedStep == null || stoppedStep != stepIndex,
                Collections.<PieceMark>emptyList(), null, finalAufMs));
          }
          stepIndex = cursor.getInt(0);
          name = cursor.getString(2);
          timeMs = cursor.getLong(3);
          recognitionMs = cursor.getLong(4);
          finalAufMs = cursor.getLong(5);
          subSteps = new ArrayList<SolveStep>();
          pending = true;
        } else { // a part of the step being read
          long partTime = cursor.getLong(3);
          long partRecognition = cursor.getLong(4);
          subSteps.add(new SolveStep(cursor.getInt(1), cursor.getString(2),
              partRecognition, partTime - partRecognition, new ArrayList<SolveStep>(), true,
              Collections.<PieceMark>emptyList(), null, cursor.getLong(5)));
        }
      }
      if (pending) {
        steps.add(new SolveStep(stepIndex, name, recognitionMs, timeMs - recognitionMs, subSteps,
            !Integer.valueOf(stepIndex).equals(stoppedStep), Collections.<PieceMark>emptyList(),
            null, finalAufMs));
      }
      cursor.close();
    }
    return steps;
  }

  @Override
  public void deleteHistory() {
    db.delete(DB.TABLE_TIMEHISTORYSTEP, null, null);
    db.delete(DB.TABLE_SMARTCUBE_SOLVESTEP, null, null);
    SolveReadingStore.forgetAll(db);
    db.delete(DB.TABLE_TIMEHISTORY, null, null);
    db.delete(DB.TABLE_COACH_PLAN, null, null); // a plan is a reading of the history, not a thing beside it
    db.delete(DB.TABLE_CASE_BOTCHED, null, null);
    CaseKnowledgeStore.rebuild(db);
    clearCaches();
  }

  @Override
  public void deleteHistory(SolveType solveType) {
    for (SolveTypeStep step : solveType.getSteps()) {
      db.delete(DB.TABLE_TIMEHISTORYSTEP, DB.COL_TIMEHISTORYSTEP_SOLVETYPESTEP_ID + " = ?", getStringArray(step.getId()));
    }
    db.delete(DB.TABLE_SMARTCUBE_SOLVESTEP,
        DB.COL_SMARTCUBE_SOLVESTEP_TIMEHISTORY_ID + " IN (SELECT " + DB.COL_ID + " FROM " + DB.TABLE_TIMEHISTORY
            + " WHERE " + DB.COL_TIMEHISTORY_SOLVETYPE_ID + " = ?)", getStringArray(solveType.getId()));
    SolveReadingStore.forgetSolveType(db, solveType.getId());
    db.delete(DB.TABLE_TIMEHISTORY, DB.COL_TIMEHISTORY_SOLVETYPE_ID + " = ?", getStringArray(solveType.getId()));
    db.delete(DB.TABLE_COACH_PLAN, DB.COL_COACH_PLAN_SOLVETYPE_ID + " = ?", getStringArray(solveType.getId()));
    db.delete(DB.TABLE_CASE_BOTCHED, DB.COL_CASE_BOTCHED_SOLVETYPE_ID + " = ?", getStringArray(solveType.getId()));
    CaseKnowledgeStore.rebuild(db);
    if (solveType.equals(currentSolveType)) {
      clearCaches();
    }
  }

  /**
   * Returns the last session solve times.
   * This returns the last n times, searching from the last session start,
   * or from the beginning if no session was created.
   * The number of returned results is limited by SESSION_TIMES_COUNT.
   * @param solveType the solve type
   * @return the list of most recent solve times
   */
  @Override
  public SessionTimes getSessionTimes(SolveType solveType) {
    return getSessionTimes(solveType, null, null, SESSION_TIMES_COUNT);
  }

  /**
   * Returns the last solve times for a solve type, across all sessions.
   * The most recent times come first; DNFs are kept (stored as negative values).
   * @param solveType the solve type
   * @param count the maximum number of times to return
   * @return the list of most recent solve times (newest first)
   */
  @Override
  public List<Long> getLastSolveTimes(SolveType solveType, int count) {
    return getSessionTimes(solveType, 0L, null, count).getTimes();
  }

  public SessionTimes getSessionTimes(SolveType solveType, Long from, Long to, Integer limit) {
    if (from == null) {
      from = getSessionStart(solveType);
    }
    List<Long> sessionTimes = new ArrayList<Long>();
    List<Long> dnfTimes = new ArrayList<Long>();
    StringBuilder q = new StringBuilder();
    q.append("SELECT ").append(DB.COL_TIMEHISTORY_TIME);
    q.append(", ").append(DB.COL_TIMEHISTORY_TIME_BEFORE_DNF);
    q.append(" FROM ").append(DB.TABLE_TIMEHISTORY);
    q.append(" WHERE ").append(DB.COL_TIMEHISTORY_SOLVETYPE_ID).append(" = ?");
    q.append("   AND ").append(DB.COL_TIMEHISTORY_TIMESTAMP).append(" >= ?");
    if (to != null) {
      q.append("   AND ").append(DB.COL_TIMEHISTORY_TIMESTAMP).append(" < ?");
    }
    q.append(" ORDER BY ").append(DB.COL_TIMEHISTORY_TIMESTAMP).append(" DESC");
    if (limit != null) {
      q.append(" LIMIT ").append(limit);
    }
    String[] params;
    if (to != null) {
      params = getStringArray(solveType.getId(), from, to);
    } else {
      params = getStringArray(solveType.getId(), from);
    }
    Cursor cursor = db.rawQuery(q.toString(), params);
    if (cursor != null) {
      for (cursor.moveToFirst(); !cursor.isAfterLast(); cursor.moveToNext()) {
        sessionTimes.add(cursor.getLong(0));
        // Null for anything that is not a DNF, and for a DNF recorded before the column existed.
        dnfTimes.add(cursor.isNull(1) ? null : cursor.getLong(1));
      }
      cursor.close();
    }
    return new SessionTimes(sessionTimes, dnfTimes);
  }

  @Override
  public void startNewSession(SolveType solveType, long startTs) {
    ContentValues values = new ContentValues();
    values.put(DB.COL_SESSION_START, startTs);
    values.put(DB.COL_SESSION_SOLVETYPE_ID, solveType.getId());
    db.insert(DB.TABLE_SESSION, null, values);
  }

  @Override
  public long getSessionStart(SolveType solveType) {
    long sessionStart = 0;
    StringBuilder q = new StringBuilder();
    q.append("SELECT MAX(").append(DB.COL_SESSION_START).append(")");
    q.append(" FROM ").append(DB.TABLE_SESSION);
    q.append(" WHERE ").append(DB.COL_SESSION_SOLVETYPE_ID).append(" = ?");
    Cursor cursor = db.rawQuery(q.toString(), getStringArray(solveType.getId()));
    if (cursor != null) {
      if (cursor.moveToFirst()) {
        sessionStart = cursor.getLong(0);
      }
      cursor.close();
    }
    return sessionStart;
  }

  /**
   * Opens a recorded drill. Written when its first rep lands rather than when the drill starts, so
   * a drill nobody did a rep of leaves nothing behind, and its reps are appended as they finish so
   * that an app killed mid-drill still keeps what was done.
   */
  @Override
  public long addDrill(DrillRecord drill) {
    ContentValues values = new ContentValues();
    values.put(DB.COL_DRILL_TIMESTAMP, drill.getTimestamp());
    values.put(DB.COL_DRILL_SPEC, drill.getSpec());
    values.put(DB.COL_DRILL_SPEC_ID, drill.getSpecId());
    values.put(DB.COL_DRILL_TYPE, drill.getType());
    values.put(DB.COL_DRILL_REPS_ASKED, drill.getRepsAsked());
    long id = db.insert(DB.TABLE_DRILL, null, values);
    drill.setId(id);
    return id;
  }

  @Override
  public void addDrillCaseRep(long drillId, DrillCaseRep rep) {
    ContentValues values = new ContentValues();
    values.put(DB.COL_DRILL_REP_DRILL_ID, drillId);
    values.put(DB.COL_DRILL_REP_POSITION, rep.getPosition());
    values.put(DB.COL_DRILL_REP_CASE, rep.getCaseCode());
    values.put(DB.COL_DRILL_REP_SCRAMBLE, rep.getScramble());
    values.put(DB.COL_DRILL_REP_MOVES, rep.getMoves());
    values.put(DB.COL_DRILL_REP_RECOGNITION, rep.getRecognitionMs());
    values.put(DB.COL_DRILL_REP_EXECUTION, rep.getExecutionMs());
    values.put(DB.COL_DRILL_REP_MOVE_COUNT, rep.getMoveCount());
    values.put(DB.COL_DRILL_REP_RESET_COUNT, rep.getResetCount());
    values.put(DB.COL_DRILL_REP_REVEALED, rep.wasRevealed() ? 1 : 0);
    values.put(DB.COL_DRILL_REP_ABANDONED, rep.isAbandoned() ? 1 : 0);
    values.put(DB.COL_DRILL_REP_PRACTICE, rep.isPractice() ? 1 : 0);
    values.put(DB.COL_DRILL_REP_DELETED, rep.isDeleted() ? 1 : 0);
    values.put(DB.COL_DRILL_REP_PAIR_ONE, rep.getPairOneMs());
    values.put(DB.COL_DRILL_REP_PAUSE, rep.getPauseMs());
    db.insert(DB.TABLE_DRILL_REP, null, values);
    CaseKnowledgeStore.update(db, Collections.singletonList(rep.getCaseCode()));
  }

  @Override
  public void addDrillCrossRep(long drillId, DrillCrossRep rep) {
    ContentValues values = new ContentValues();
    values.put(DB.COL_DRILL_CROSS_REP_DRILL_ID, drillId);
    values.put(DB.COL_DRILL_CROSS_REP_POSITION, rep.getPosition());
    values.put(DB.COL_DRILL_CROSS_REP_FACE, rep.getFace());
    values.put(DB.COL_DRILL_CROSS_REP_TARGET_EDGES, rep.getTargetEdges());
    values.put(DB.COL_DRILL_CROSS_REP_SCRAMBLE, rep.getScramble());
    values.put(DB.COL_DRILL_CROSS_REP_MOVES, rep.getMoves());
    values.put(DB.COL_DRILL_CROSS_REP_PLANNING, rep.getPlanningMs());
    values.put(DB.COL_DRILL_CROSS_REP_EXECUTION, rep.getExecutionMs());
    values.put(DB.COL_DRILL_CROSS_REP_MOVE_COUNT, rep.getMoveCount());
    values.put(DB.COL_DRILL_CROSS_REP_OPTIMAL_LENGTH, rep.getOptimalLength());
    values.put(DB.COL_DRILL_CROSS_REP_BUILT, rep.isBuilt() ? 1 : 0);
    values.put(DB.COL_DRILL_CROSS_REP_PLANNING_EXPIRED, rep.isPlanningExpired() ? 1 : 0);
    db.insert(DB.TABLE_DRILL_CROSS_REP, null, values);
  }

  @Override
  public void addDrillTally(long drillStartedAt, int position, String type, String caseCode) {
    ContentValues values = new ContentValues();
    values.put(DB.COL_DRILL_TALLY_TIMESTAMP, drillStartedAt);
    values.put(DB.COL_DRILL_TALLY_POSITION, position);
    values.put(DB.COL_DRILL_TALLY_TYPE, type);
    values.put(DB.COL_DRILL_TALLY_CASE, caseCode);
    db.insert(DB.TABLE_DRILL_TALLY, null, values);
  }

  @Override
  public void setDrillTallyDeleted(long drillStartedAt, int position, boolean deleted) {
    ContentValues values = new ContentValues();
    values.put(DB.COL_DRILL_TALLY_DELETED, deleted ? 1 : 0);
    db.update(DB.TABLE_DRILL_TALLY, values,
        DB.COL_DRILL_TALLY_TIMESTAMP + " = ? AND " + DB.COL_DRILL_TALLY_POSITION + " = ?",
        new String[] { String.valueOf(drillStartedAt), String.valueOf(position) });
  }

  @Override
  public void setDrillCrossRepOptimalLength(long drillId, int position, int optimalLength) {
    ContentValues values = new ContentValues();
    values.put(DB.COL_DRILL_CROSS_REP_OPTIMAL_LENGTH, optimalLength);
    db.update(DB.TABLE_DRILL_CROSS_REP, values,
        DB.COL_DRILL_CROSS_REP_DRILL_ID + " = ? AND " + DB.COL_DRILL_CROSS_REP_POSITION + " = ?",
        getStringArray(drillId, position));
  }

  @Override
  public void setDrillCaseRepDeleted(long drillId, int position, boolean deleted) {
    ContentValues values = new ContentValues();
    values.put(DB.COL_DRILL_REP_DELETED, deleted ? 1 : 0);
    db.update(DB.TABLE_DRILL_REP, values,
        DB.COL_DRILL_REP_DRILL_ID + " = ? AND " + DB.COL_DRILL_REP_POSITION + " = ?",
        getStringArray(drillId, position));
    CaseKnowledgeStore.update(db, Collections.singletonList(drillRepCase(drillId, position)));
  }

  /** The case one rep was dealt, so throwing it out can take back what it said about that case. */
  private String drillRepCase(long drillId, int position) {
    Cursor cursor = db.rawQuery("SELECT " + DB.COL_DRILL_REP_CASE + " FROM " + DB.TABLE_DRILL_REP
        + " WHERE " + DB.COL_DRILL_REP_DRILL_ID + " = ? AND " + DB.COL_DRILL_REP_POSITION + " = ?",
        getStringArray(drillId, position));
    String code = "";
    if (cursor != null) {
      if (cursor.moveToFirst()) {
        code = cursor.getString(0);
      }
      cursor.close();
    }
    return code;
  }

  @Override
  public void endDrill(long drillId, DrillEnd end) {
    ContentValues values = new ContentValues();
    values.put(DB.COL_DRILL_END, end == null ? null : Integer.valueOf(end.getId()));
    db.update(DB.TABLE_DRILL, values, DB.COL_ID + " = ?", getStringArray(drillId));
  }

  @Override
  public List<DrillRecord> getDrills(int limit) {
    StringBuilder q = new StringBuilder();
    q.append("SELECT d.").append(DB.COL_ID);
    q.append("     , d.").append(DB.COL_DRILL_TIMESTAMP);
    q.append("     , d.").append(DB.COL_DRILL_SPEC);
    q.append("     , d.").append(DB.COL_DRILL_SPEC_ID);
    q.append("     , d.").append(DB.COL_DRILL_TYPE);
    q.append("     , d.").append(DB.COL_DRILL_REPS_ASKED);
    q.append("     , d.").append(DB.COL_DRILL_END);
    // A drill is of one kind or the other, so one of these two counts is always zero. A rep the
    // user threw out is not one that was completed, so a drill pruned to nothing reads as zero.
    q.append("     , (SELECT COUNT(*) FROM ").append(DB.TABLE_DRILL_REP);
    q.append("         WHERE ").append(DB.COL_DRILL_REP_DRILL_ID).append(" = d.").append(DB.COL_ID);
    q.append("           AND ").append(DB.COL_DRILL_REP_DELETED).append(" = 0");
    q.append("           AND ").append(DB.COL_DRILL_REP_PRACTICE).append(" = 0)");
    q.append("     + (SELECT COUNT(*) FROM ").append(DB.TABLE_DRILL_CROSS_REP);
    q.append("         WHERE ").append(DB.COL_DRILL_CROSS_REP_DRILL_ID).append(" = d.").append(DB.COL_ID).append(")");
    q.append("  FROM ").append(DB.TABLE_DRILL).append(" d");
    q.append(" ORDER BY d.").append(DB.COL_DRILL_TIMESTAMP).append(" DESC");
    q.append(" LIMIT ").append(Math.max(0, limit)); // written in, as elsewhere: a bound LIMIT arrives as text

    List<DrillRecord> drills = new ArrayList<DrillRecord>();
    Cursor cursor = db.rawQuery(q.toString(), null);
    if (cursor != null) {
      for (cursor.moveToFirst(); !cursor.isAfterLast(); cursor.moveToNext()) {
        DrillEnd end = cursor.isNull(6) ? null : DrillEnd.fromId(cursor.getInt(6));
        drills.add(new DrillRecord(cursor.getLong(0), cursor.getLong(1), cursor.getString(2),
            cursor.getString(3), cursor.getString(4), cursor.getInt(5), end, cursor.getInt(7)));
      }
      cursor.close();
    }
    return drills;
  }

  @Override
  public List<DrillCaseRep> getDrillCaseReps(long drillId) {
    StringBuilder q = new StringBuilder();
    q.append("SELECT ").append(DB.COL_DRILL_REP_POSITION);
    q.append("     , ").append(DB.COL_DRILL_REP_CASE);
    q.append("     , ").append(DB.COL_DRILL_REP_SCRAMBLE);
    q.append("     , ").append(DB.COL_DRILL_REP_MOVES);
    q.append("     , ").append(DB.COL_DRILL_REP_RECOGNITION);
    q.append("     , ").append(DB.COL_DRILL_REP_EXECUTION);
    q.append("     , ").append(DB.COL_DRILL_REP_MOVE_COUNT);
    q.append("     , ").append(DB.COL_DRILL_REP_RESET_COUNT);
    q.append("     , ").append(DB.COL_DRILL_REP_REVEALED);
    q.append("     , ").append(DB.COL_DRILL_REP_ABANDONED);
    q.append("     , ").append(DB.COL_DRILL_REP_PRACTICE);
    // Thrown-out reps come back too, flagged. They are struck through where they are read, not
    // hidden: nine reps of which two were pruned is a different drill from seven.
    q.append("     , ").append(DB.COL_DRILL_REP_DELETED);
    q.append("     , ").append(DB.COL_DRILL_REP_PAIR_ONE);
    q.append("     , ").append(DB.COL_DRILL_REP_PAUSE);
    q.append("  FROM ").append(DB.TABLE_DRILL_REP);
    q.append(" WHERE ").append(DB.COL_DRILL_REP_DRILL_ID).append(" = ?");
    q.append(" ORDER BY ").append(DB.COL_DRILL_REP_POSITION);

    List<DrillCaseRep> reps = new ArrayList<DrillCaseRep>();
    Cursor cursor = db.rawQuery(q.toString(), getStringArray(drillId));
    if (cursor != null) {
      for (cursor.moveToFirst(); !cursor.isAfterLast(); cursor.moveToNext()) {
        reps.add(new DrillCaseRep(cursor.getInt(0), cursor.getString(1), cursor.getString(2),
            cursor.getString(3), cursor.getLong(4), cursor.getLong(5), cursor.getInt(6),
            cursor.getInt(7), cursor.getInt(8) == 1, cursor.getInt(9) == 1, cursor.getInt(10) == 1,
            cursor.getInt(11) == 1).withPairTimes(getCursorLong(cursor, 12),
            getCursorLong(cursor, 13)));
      }
      cursor.close();
    }
    return reps;
  }

  @Override
  public List<DrillCrossRep> getDrillCrossReps(long drillId) {
    StringBuilder q = new StringBuilder();
    q.append("SELECT ").append(DB.COL_DRILL_CROSS_REP_POSITION);
    q.append("     , ").append(DB.COL_DRILL_CROSS_REP_FACE);
    q.append("     , ").append(DB.COL_DRILL_CROSS_REP_SCRAMBLE);
    q.append("     , ").append(DB.COL_DRILL_CROSS_REP_MOVES);
    q.append("     , ").append(DB.COL_DRILL_CROSS_REP_PLANNING);
    q.append("     , ").append(DB.COL_DRILL_CROSS_REP_EXECUTION);
    q.append("     , ").append(DB.COL_DRILL_CROSS_REP_MOVE_COUNT);
    q.append("     , ").append(DB.COL_DRILL_CROSS_REP_OPTIMAL_LENGTH);
    q.append("     , ").append(DB.COL_DRILL_CROSS_REP_BUILT);
    q.append("     , ").append(DB.COL_DRILL_CROSS_REP_PLANNING_EXPIRED);
    q.append("     , ").append(DB.COL_DRILL_CROSS_REP_TARGET_EDGES);
    q.append("  FROM ").append(DB.TABLE_DRILL_CROSS_REP);
    q.append(" WHERE ").append(DB.COL_DRILL_CROSS_REP_DRILL_ID).append(" = ?");
    q.append(" ORDER BY ").append(DB.COL_DRILL_CROSS_REP_POSITION);

    List<DrillCrossRep> reps = new ArrayList<DrillCrossRep>();
    Cursor cursor = db.rawQuery(q.toString(), getStringArray(drillId));
    if (cursor != null) {
      for (cursor.moveToFirst(); !cursor.isAfterLast(); cursor.moveToNext()) {
        reps.add(new DrillCrossRep(cursor.getInt(0), cursor.getString(1), cursor.getString(2),
            cursor.getString(3), cursor.getLong(4), cursor.getLong(5), cursor.getInt(6),
            cursor.getInt(7), cursor.getInt(8) == 1, cursor.getInt(9) == 1, cursor.getInt(10)));
      }
      cursor.close();
    }
    return reps;
  }

  /**
   * The drill side of the case figures, in the same {@link StepStats} the solve side is read into,
   * so the two can be set beside each other: a case fast in drills and slow in solves is one that
   * is known but not recognised under pressure, and the other way round says the drill is not
   * asking what a solve asks.
   *
   * <p>Three kinds of rep are left out, all for the same reason, that they are not measurements of
   * the case: an abandoned one was never finished, a revealed one was finished with the answer in
   * front of the user, and a restarted one was recognised twice, the second time off a position the
   * user had already read and begun. That last recognition is near nothing and would otherwise be
   * counted at full weight, in the figures a coach reads and in the weighting that decides what to
   * drill next. Cross reps cannot appear here at all, being in a table of their own. Practice reps
   * are left out of every figure, being kept only for the coach to count.
   */
  @Override
  public List<StepStats> getDrillCaseStatistics(int lastDrills) {
    // Drills with no case reps are not in the window, rather than filling it: a run of cross
    // drills would otherwise quietly shrink how far back the case figures reach.
    String window = "SELECT " + DB.COL_ID + " FROM " + DB.TABLE_DRILL
        + " WHERE EXISTS (SELECT 1 FROM " + DB.TABLE_DRILL_REP
        + "                WHERE " + DB.COL_DRILL_REP_DRILL_ID
        + "                    = " + DB.TABLE_DRILL + "." + DB.COL_ID
        + "                  AND " + DB.COL_DRILL_REP_DELETED + " = 0"
        + "                  AND " + DB.COL_DRILL_REP_PRACTICE + " = 0"
        + "                  AND " + perCaseRep("") + ")"
        + " ORDER BY " + DB.COL_DRILL_TIMESTAMP + " DESC LIMIT " + Math.max(0, lastDrills);
    String total = "(r." + DB.COL_DRILL_REP_RECOGNITION + " + r." + DB.COL_DRILL_REP_EXECUTION + ")";

    StringBuilder q = new StringBuilder();
    q.append("SELECT r.").append(DB.COL_DRILL_REP_CASE);
    q.append("     , COUNT(*)");
    q.append("     , SUM(").append(total).append(")");
    q.append("     , SUM(r.").append(DB.COL_DRILL_REP_RECOGNITION).append(")");
    q.append("     , MIN(").append(total).append(")");
    q.append("     , MAX(").append(total).append(")");
    q.append("     , SUM(1.0 * ").append(total).append(" * ").append(total).append(")");
    q.append("  FROM ").append(DB.TABLE_DRILL_REP).append(" r");
    q.append("  JOIN (").append(window).append(") d");
    q.append("    ON d.").append(DB.COL_ID).append(" = r.").append(DB.COL_DRILL_REP_DRILL_ID);
    q.append(" WHERE r.").append(DB.COL_DRILL_REP_ABANDONED).append(" = 0");
    q.append("   AND r.").append(DB.COL_DRILL_REP_REVEALED).append(" = 0");
    q.append("   AND r.").append(DB.COL_DRILL_REP_RESET_COUNT).append(" = 0");
    q.append("   AND r.").append(DB.COL_DRILL_REP_DELETED).append(" = 0");
    q.append("   AND r.").append(DB.COL_DRILL_REP_PRACTICE).append(" = 0");
    q.append("   AND ").append(perCaseRep("r."));
    q.append(" GROUP BY r.").append(DB.COL_DRILL_REP_CASE);
    q.append(" ORDER BY r.").append(DB.COL_DRILL_REP_CASE);

    List<StepStats> stats = new ArrayList<StepStats>();
    Cursor cursor = db.rawQuery(q.toString(), null);
    if (cursor != null) {
      for (cursor.moveToFirst(); !cursor.isAfterLast(); cursor.moveToNext()) {
        stats.add(new StepStats(cursor.getString(0), cursor.getInt(1), cursor.getLong(2),
            cursor.getLong(3), cursor.getLong(4), cursor.getLong(5), cursor.getDouble(6)));
      }
      cursor.close();
    }
    return stats;
  }

  /**
   * The same tally as {@link #getDrillCaseStatistics}, over a stretch of time rather than a count of
   * drills, and carrying both ends and the spread as well as the mean. A reader picking a window
   * picks "this week", never "my last twenty drills", and how far a case swings around its mean is
   * what says it is known but not recognised.
   *
   * <p>Left out for the same reason as there: a rep given up on was never finished, a rep where the
   * algorithm was looked up was finished with the answer in front of the user, a restarted one was
   * recognised a second time off a position already read, and a pruned one was disowned. None of
   * the four measured the case.
   *
   * @param fromTimestamp the moment the window opens, 0 for every drill ever recorded
   */
  @Override
  public List<DrillCaseStats> getDrillCaseStats(long fromTimestamp) {
    String total = "(r." + DB.COL_DRILL_REP_RECOGNITION + " + r." + DB.COL_DRILL_REP_EXECUTION + ")";

    StringBuilder q = new StringBuilder();
    q.append("SELECT r.").append(DB.COL_DRILL_REP_CASE);
    q.append("     , COUNT(*)");
    q.append("     , SUM(").append(total).append(")");
    q.append("     , SUM(r.").append(DB.COL_DRILL_REP_RECOGNITION).append(")");
    q.append("     , MIN(").append(total).append(")");
    q.append("     , MAX(").append(total).append(")");
    q.append("     , SUM(1.0 * ").append(total).append(" * ").append(total).append(")");
    q.append("  FROM ").append(DB.TABLE_DRILL_REP).append(" r");
    q.append("  JOIN ").append(DB.TABLE_DRILL).append(" d");
    q.append("    ON d.").append(DB.COL_ID).append(" = r.").append(DB.COL_DRILL_REP_DRILL_ID);
    q.append(" WHERE d.").append(DB.COL_DRILL_TIMESTAMP).append(" >= ?");
    q.append("   AND r.").append(DB.COL_DRILL_REP_ABANDONED).append(" = 0");
    q.append("   AND r.").append(DB.COL_DRILL_REP_REVEALED).append(" = 0");
    q.append("   AND r.").append(DB.COL_DRILL_REP_RESET_COUNT).append(" = 0");
    q.append("   AND r.").append(DB.COL_DRILL_REP_DELETED).append(" = 0");
    q.append("   AND r.").append(DB.COL_DRILL_REP_PRACTICE).append(" = 0");
    q.append("   AND ").append(perCaseRep("r."));
    q.append(" GROUP BY r.").append(DB.COL_DRILL_REP_CASE);
    q.append(" ORDER BY r.").append(DB.COL_DRILL_REP_CASE);

    List<DrillCaseStats> stats = new ArrayList<DrillCaseStats>();
    Cursor cursor = db.rawQuery(q.toString(),
        new String[] {String.valueOf(Math.max(0, fromTimestamp))});
    if (cursor != null) {
      for (cursor.moveToFirst(); !cursor.isAfterLast(); cursor.moveToNext()) {
        stats.add(new DrillCaseStats(cursor.getString(0), cursor.getInt(1), cursor.getLong(2),
            cursor.getLong(3), cursor.getLong(4), cursor.getLong(5), cursor.getDouble(6)));
      }
      cursor.close();
    }
    return stats;
  }

  /**
   * Every rep of one case in a window, newest first, whichever drill each was done in.
   *
   * <p>Unlike the tally above this keeps the reps that measured nothing, since a list of attempts is
   * read to see what happened and a case given up on twice is the answer. Only the pruned ones are
   * missing: those the user has already disowned, and a list opened months later has no reason to
   * hand them back.
   */
  @Override
  public List<DrillCaseAttempt> getDrillCaseAttempts(String caseCode, long fromTimestamp) {
    StringBuilder q = new StringBuilder();
    q.append("SELECT d.").append(DB.COL_ID);
    q.append("     , d.").append(DB.COL_DRILL_TIMESTAMP);
    q.append("     , r.").append(DB.COL_DRILL_REP_POSITION);
    q.append("     , r.").append(DB.COL_DRILL_REP_SCRAMBLE);
    q.append("     , r.").append(DB.COL_DRILL_REP_MOVES);
    q.append("     , r.").append(DB.COL_DRILL_REP_RECOGNITION);
    q.append("     , r.").append(DB.COL_DRILL_REP_EXECUTION);
    q.append("     , r.").append(DB.COL_DRILL_REP_MOVE_COUNT);
    q.append("     , r.").append(DB.COL_DRILL_REP_RESET_COUNT);
    q.append("     , r.").append(DB.COL_DRILL_REP_REVEALED);
    q.append("     , r.").append(DB.COL_DRILL_REP_ABANDONED);
    q.append("  FROM ").append(DB.TABLE_DRILL_REP).append(" r");
    q.append("  JOIN ").append(DB.TABLE_DRILL).append(" d");
    q.append("    ON d.").append(DB.COL_ID).append(" = r.").append(DB.COL_DRILL_REP_DRILL_ID);
    q.append(" WHERE r.").append(DB.COL_DRILL_REP_CASE).append(" = ?");
    q.append("   AND d.").append(DB.COL_DRILL_TIMESTAMP).append(" >= ?");
    q.append("   AND r.").append(DB.COL_DRILL_REP_DELETED).append(" = 0");
    q.append("   AND r.").append(DB.COL_DRILL_REP_PRACTICE).append(" = 0");
    q.append(" ORDER BY d.").append(DB.COL_DRILL_TIMESTAMP).append(" DESC");
    q.append("        , r.").append(DB.COL_DRILL_REP_POSITION).append(" DESC");

    List<DrillCaseAttempt> attempts = new ArrayList<DrillCaseAttempt>();
    Cursor cursor = db.rawQuery(q.toString(),
        new String[] {caseCode, String.valueOf(Math.max(0, fromTimestamp))});
    if (cursor != null) {
      for (cursor.moveToFirst(); !cursor.isAfterLast(); cursor.moveToNext()) {
        DrillCaseRep rep = new DrillCaseRep(cursor.getInt(2), caseCode, cursor.getString(3),
            cursor.getString(4), cursor.getLong(5), cursor.getLong(6), cursor.getInt(7),
            cursor.getInt(8), cursor.getInt(9) == 1, cursor.getInt(10) == 1, false);
        attempts.add(new DrillCaseAttempt(cursor.getLong(0), cursor.getLong(1), rep));
      }
      cursor.close();
    }
    return attempts;
  }

  @Override
  public BackupCounts getBackupCounts() {
    return new BackupCounts(
      countRows(DB.TABLE_TIMEHISTORY),
      countRows(DB.TABLE_SOLVETYPE),
      countRows(DB.TABLE_DRILL),
      countRows(DB.TABLE_DRILL_REP) + countRows(DB.TABLE_DRILL_CROSS_REP));
  }

  private int countRows(String table) {
    Cursor cursor = db.rawQuery("SELECT COUNT(*) FROM " + table, null);
    if (cursor == null) {
      return 0;
    }
    try {
      return cursor.moveToFirst() ? cursor.getInt(0) : 0;
    } finally {
      cursor.close();
    }
  }

  @Override
  public int addSolveType(SolveType solveType) {
    int position = -1;
    // retrieve the position (add it as the last solve type)
    StringBuilder q = new StringBuilder();
    q.append("SELECT MAX(").append(DB.COL_SOLVETYPE_POSITION).append(")");
    q.append(" FROM ").append(DB.TABLE_SOLVETYPE);
    q.append(" WHERE ").append(DB.COL_SOLVETYPE_CUBETYPE_ID).append(" = ?");
    Cursor cursor = db.rawQuery(q.toString(), getStringArray(solveType.getCubeTypeId()));
    if (cursor != null) {
      if (cursor.moveToFirst()) {
        position = cursor.getInt(0);
        position++;
      }
      cursor.close();
    }
    if (position < 0) {
      position = 1;
    }

    ContentValues values = new ContentValues();
    values.put(DB.COL_SOLVETYPE_NAME, solveType.getName());
    values.put(DB.COL_SOLVETYPE_POSITION, position);
    values.put(DB.COL_SOLVETYPE_CUBETYPE_ID, solveType.getCubeTypeId());
    values.put(DB.COL_SOLVETYPE_BLIND, solveType.isBlind() ? 1 : 0);
    values.put(DB.COL_SOLVETYPE_INSPECTION, solveType.hasInspection() ? 1 : 0);
    values.put(DB.COL_SOLVETYPE_METHOD, toMethodCode(solveType));
    values.put(DB.COL_SOLVETYPE_SCRAMBLE_TYPE, (solveType.getScrambleType() != null ? solveType.getScrambleType().getName() : ""));
    values.put(DB.COL_SOLVETYPE_QUICK_ACTION, toQuickActionId(solveType.getQuickActionOverride()));
    int id = (int) db.insert(DB.TABLE_SOLVETYPE, null, values);
    solveType.setId(id);

    if (solveType.hasSteps()) {
      addSolveTypeSteps(solveType);
    }
    return id;
  }

  /** Null for a type that follows the preferred method, which the column holds as NULL. */
  private static String toMethodCode(CubeMethod method) {
    return method == null ? null : method.getCode();
  }

  /** A blind type keeps its blind method in the method column, having no sighted one to put there. */
  private static String toMethodCode(SolveType solveType) {
    if (!solveType.isBlind()) {
      return toMethodCode(solveType.getMethodOverride());
    }
    BlindMethod blindMethod = solveType.getBlindMethodOverride();
    return blindMethod == null ? null : blindMethod.getCode();
  }

  /** The method column read back: the two kinds of code never clash, so each ignores the other. */
  private static void setMethodCode(SolveType solveType, String code) {
    solveType.setMethod(CubeMethod.fromCode(code));
    solveType.setBlindMethod(BlindMethod.fromCode(code));
  }

  /** Likewise for a type that follows the default action rather than naming one. */
  private static Integer toQuickActionId(TimerQuickAction quickAction) {
    return quickAction == null ? null : quickAction.getId();
  }

  @Override
  public void addSolveTypeSteps(SolveType solveType) {
    // only add steps if it does not already have some (we can't edit the steps because it would mess up the times)
    if (solveType.getId() == 0 || getSolveTypeSteps(solveType.getId()).size() > 0) {
      return;
    }
    int i = 1;
    for (SolveTypeStep step : solveType.getSteps()) {
      ContentValues values = new ContentValues();
      values.put(DB.COL_SOLVETYPESTEP_NAME, step.getName());
      values.put(DB.COL_SOLVETYPESTEP_POSITION, i);
      values.put(DB.COL_SOLVETYPESTEP_SOLVETYPE_ID, solveType.getId());
      int stepId = (int) db.insert(DB.TABLE_SOLVETYPESTEP, null, values);
      step.setId(stepId);
      i++;
    }
  }

  @Override
  public void updateSolveTypeBlindMethod(SolveType solveType) {
    ContentValues values = new ContentValues();
    values.put(DB.COL_SOLVETYPE_METHOD, toMethodCode(solveType));
    db.update(DB.TABLE_SOLVETYPE, values, DB.COL_ID + " = ?", getStringArray(solveType.getId()));
  }

  @Override
  public void updateSolveTypeQuickAction(SolveType solveType) {
    ContentValues values = new ContentValues();
    values.put(DB.COL_SOLVETYPE_QUICK_ACTION, toQuickActionId(solveType.getQuickActionOverride()));
    db.update(DB.TABLE_SOLVETYPE, values, DB.COL_ID + " = ?", getStringArray(solveType.getId()));
  }

  @Override
  public void updateSolveType(SolveType solveType, boolean recalculateAverages) {
    ContentValues values = new ContentValues();
    values.put(DB.COL_SOLVETYPE_NAME, solveType.getName());
    values.put(DB.COL_SOLVETYPE_BLIND, solveType.isBlind() ? 1 : 0);
    values.put(DB.COL_SOLVETYPE_INSPECTION, solveType.hasInspection() ? 1 : 0);
    values.put(DB.COL_SOLVETYPE_METHOD, toMethodCode(solveType));
    values.put(DB.COL_SOLVETYPE_SCRAMBLE_TYPE, (solveType.getScrambleType() != null ? solveType.getScrambleType().getName() : ""));
    values.put(DB.COL_SOLVETYPE_QUICK_ACTION, toQuickActionId(solveType.getQuickActionOverride()));
    db.update(DB.TABLE_SOLVETYPE, values, DB.COL_ID + " = ?", getStringArray(solveType.getId()));
    if (recalculateAverages) {
      recalculateAverages(0, solveType);
      clearCaches();
    }
  }

  @Override
  public void deleteSolveType(SolveType solveType) {
    for (SolveTypeStep step : solveType.getSteps()) {
      db.delete(DB.TABLE_TIMEHISTORYSTEP, DB.COL_TIMEHISTORYSTEP_SOLVETYPESTEP_ID + " = ?", getStringArray(step.getId()));
    }
    db.delete(DB.TABLE_TIMEHISTORY, DB.COL_TIMEHISTORY_SOLVETYPE_ID + " = ?", getStringArray(solveType.getId()));
    db.delete(DB.TABLE_SOLVETYPESTEP, DB.COL_SOLVETYPESTEP_SOLVETYPE_ID + " = ?", getStringArray(solveType.getId()));
    db.delete(DB.TABLE_COACH_PLAN, DB.COL_COACH_PLAN_SOLVETYPE_ID + " = ?", getStringArray(solveType.getId()));
    db.delete(DB.TABLE_CASE_BOTCHED, DB.COL_CASE_BOTCHED_SOLVETYPE_ID + " = ?", getStringArray(solveType.getId()));
    db.delete(DB.TABLE_SOLVETYPE, DB.COL_ID + " = ?", getStringArray(solveType.getId()));
    CaseKnowledgeStore.rebuild(db); // the solves that said what the solver knows went with it
    if (solveType.equals(currentSolveType)) {
      clearCaches();
    }
  }

  @Override
  public void saveSolveTypesOrder(List<SolveType> solveTypes) {
    int i = 1;
    for (SolveType st : solveTypes) {
      ContentValues values = new ContentValues();
      values.put(DB.COL_SOLVETYPE_POSITION, i);
      db.update(DB.TABLE_SOLVETYPE, values, DB.COL_ID + " = ?", getStringArray(st.getId()));
      i++;
    }
  }

  @Override
  public SolveTimeAverages getSolveTimeAverages(SolveTime solveTime) {
    SolveTimeAverages sta = null;
    StringBuilder q = new StringBuilder();
    q.append("SELECT ").append(DB.COL_ID);
    q.append("     , ").append(DB.COL_TIMEHISTORY_TIME);
    q.append("     , ").append(DB.COL_TIMEHISTORY_TIMESTAMP);
    q.append("     , ").append(DB.COL_TIMEHISTORY_SCRAMBLE);
    q.append("     , ").append(DB.COL_TIMEHISTORY_COMMENT);
    q.append("     , ").append(DB.COL_TIMEHISTORY_PLUSTWO);
    q.append("     , ").append(DB.COL_TIMEHISTORY_PB);
    q.append("     , ").append(DB.COL_TIMEHISTORY_AVG5);
    q.append("     , ").append(DB.COL_TIMEHISTORY_AVG12);
    q.append("     , ").append(DB.COL_TIMEHISTORY_AVG50);
    q.append("     , ").append(DB.COL_TIMEHISTORY_AVG100);
    q.append("     , ").append(DB.COL_TIMEHISTORY_AVG_PB);
    q.append(" FROM ").append(DB.TABLE_TIMEHISTORY);
    q.append(" WHERE ").append(DB.COL_ID).append(" = ?");
    Cursor cursor = db.rawQuery(q.toString(), getStringArray(solveTime.getId()));
    if (cursor != null) {
      cursor.moveToFirst();
      if (!cursor.isAfterLast()) {
        sta = new SolveTimeAverages();
        sta.setId(cursor.getInt(0));
        sta.setTime(cursor.getInt(1));
        sta.setTimestamp(cursor.getLong(2));
        sta.setScramble(cursor.getString(3));
        sta.setComment(cursor.getString(4));
        sta.setPlusTwo(cursor.getInt(5) == 1, false);
        sta.setPb(cursor.getInt(6) == 1);
        Long v = getCursorLong(cursor, 7);
        sta.setAvgOf5(v == null || v == -2 ? null : v);
        v = getCursorLong(cursor, 8);
        sta.setAvgOf12(v == null || v == -2 ? null : v);
        v = getCursorLong(cursor, 9);
        sta.setAvgOf50(v == null || v == -2 ? null : v);
        v = getCursorLong(cursor, 10);
        sta.setAvgOf100(v == null || v == -2 ? null : v);
        boolean blind = solveTime.getSolveType() != null && solveTime.getSolveType().isBlind();
        sta.setAverageRecords(AverageRecordsStore.sizes(cursor.getInt(11), blind));
        sta.setSolveType(solveTime.getSolveType());
      }
      cursor.close();
    }
    if (sta != null) {
      fillRank(sta);
    }
    return sta;
  }

  /**
   * The solve's lifetime standing among its solve type's finished solves. DNFs are left out on both
   * sides: they have no standing themselves, and they are not something a time can be ranked past.
   */
  private void fillRank(SolveTimeAverages sta) {
    int[] standing = lifetimeStanding(sta);
    if (standing == null) {
      return;
    }
    sta.setRankedCount(standing[0]);
    sta.setRank(standing[1]);
    if (sta.getRank() == 1) {
      sta.setRunnerUp(getBestTimeExcluding(sta));
    }
  }

  // The same standing on the averages a save returns, so the timer names a rank as the details do.
  private void fillRank(SolveAverages averages, SolveTime solveTime) {
    int[] standing = lifetimeStanding(solveTime);
    if (standing != null) {
      averages.setRankedCount(standing[0]);
      averages.setRank(standing[1]);
    }
  }

  /** The count of ranked solves and the solve's rank among them, null when it has no standing. */
  private int[] lifetimeStanding(SolveTime solveTime) {
    if (solveTime.isDNF() || solveTime.getSolveType() == null) {
      return null;
    }
    int[] standing = null;
    StringBuilder q = new StringBuilder();
    q.append("SELECT COUNT(*)");
    q.append("     , SUM(CASE WHEN ").append(DB.COL_TIMEHISTORY_TIME).append(" < ? THEN 1 ELSE 0 END)");
    q.append(" FROM ").append(DB.TABLE_TIMEHISTORY);
    q.append(" WHERE ").append(DB.COL_TIMEHISTORY_SOLVETYPE_ID).append(" = ?");
    q.append("   AND ").append(DB.COL_TIMEHISTORY_TIME).append(" > 0");
    Cursor cursor = db.rawQuery(q.toString(),
        getStringArray(solveTime.getTime(), solveTime.getSolveType().getId()));
    if (cursor != null) {
      if (cursor.moveToFirst()) {
        // the solves that beat it, and then itself
        standing = new int[] { cursor.getInt(0), cursor.getInt(1) + 1 };
      }
      cursor.close();
    }
    return standing;
  }

  /**
   * What each step of a solve type's method has been costing over its last solves: one tally per step
   * code, so a case ("pll_gb") is counted apart and still adds up into the step it belongs to. The
   * parts a step was built in (an F2L slot) are tallied too, kept apart from the steps themselves so
   * that nothing reads an average pair as a phase of the solve.
   *
   * <p>Two kinds of row would time something other than what their code says, and are left out: a
   * DNF's, which has no time to average, and the one step a solve stopped inside, which was stored
   * short of its own milestone while the steps before it were not.
   *
   * <p>Far outliers are left out the same way the coach leaves them out ({@link StepTallies}), so
   * a cross that ran on through two pairs does not move the screens' averages either.
   *
   * @param lastSolves how many of the solve type's most recent solves to read, 0 for none
   */
  @Override
  public MethodStatistics getMethodStatistics(SolveType solveType, CubeMethod method, int lastSolves) {
    int windowSize = Math.max(0, lastSolves);
    List<StepSample> samples = getMethodStepSamples(solveType, method, lastSolves);
    // StepTallies lists codes as first met, so meet them in the order a solve goes in.
    Collections.sort(samples, new Comparator<StepSample>() {
      @Override
      public int compare(StepSample a, StepSample b) {
        int byStep = Integer.compare(a.getStepIndex(), b.getStepIndex());
        if (byStep != 0) {
          return byStep;
        }
        int byPart = Integer.compare(a.getPartIndex() == null ? -1 : a.getPartIndex(),
            b.getPartIndex() == null ? -1 : b.getPartIndex());
        return byPart != 0 ? byPart : a.getCode().compareTo(b.getCode());
      }
    });
    StepTallies tallies = new StepTallies(samples);
    StepTallies caseTallies = new StepTallies(samples, true);
    return new MethodStatistics(tallies.getSteps(), tallies.getParts(), caseTallies.getSteps(),
        caseTallies.getParts(), getMethodSolvesCount(solveType, method, windowSize));
  }

  /**
   * Each case over its own last {@code perCase} one-algorithm solves, so a rare case keeps its rows
   * however long ago it came up. One algorithm is fewer than two parts, as in
   * {@link CaseKnowledgeStore}: parts are only stored where a step took more than one. Capped here
   * rather than in SQL: a window function needs SQLite 3.25, which Android has only from API 30.
   */
  @Override
  public List<StepStats> getOneAlgorithmCaseStatistics(SolveType solveType, CubeMethod method,
      int perCase) {
    String parts = "(SELECT COUNT(*) FROM " + DB.TABLE_SMARTCUBE_SOLVESTEP + " p"
        + " WHERE p." + DB.COL_SMARTCUBE_SOLVESTEP_TIMEHISTORY_ID
        + "     = s." + DB.COL_SMARTCUBE_SOLVESTEP_TIMEHISTORY_ID
        + "   AND p." + DB.COL_SMARTCUBE_SOLVESTEP_STEP_INDEX
        + "     = s." + DB.COL_SMARTCUBE_SOLVESTEP_STEP_INDEX
        + "   AND p." + DB.COL_SMARTCUBE_SOLVESTEP_SUB_INDEX + " IS NOT NULL)";

    StringBuilder q = new StringBuilder();
    q.append("SELECT s.").append(DB.COL_SMARTCUBE_SOLVESTEP_NAME);
    q.append("     , ").append(CASE_TIME);
    q.append("     , s.").append(DB.COL_SMARTCUBE_SOLVESTEP_RECOGNITION);
    q.append("  FROM ").append(DB.TABLE_SMARTCUBE_SOLVESTEP).append(" s");
    q.append("  JOIN (").append(methodSolvesWindow(Integer.MAX_VALUE)).append(") h");
    q.append("    ON h.").append(DB.COL_ID).append(" = s.").append(DB.COL_SMARTCUBE_SOLVESTEP_TIMEHISTORY_ID);
    q.append(" WHERE s.").append(DB.COL_SMARTCUBE_SOLVESTEP_SUB_INDEX).append(" IS NULL");
    q.append("   AND (h.").append(DB.COL_TIMEHISTORY_SMARTCUBE_STOPPED_STEP).append(" IS NULL");
    q.append("     OR h.").append(DB.COL_TIMEHISTORY_SMARTCUBE_STOPPED_STEP);
    q.append("    <> s.").append(DB.COL_SMARTCUBE_SOLVESTEP_STEP_INDEX).append(")");
    q.append("   AND ").append(parts).append(" < 2");
    q.append(" ORDER BY h.").append(DB.COL_TIMEHISTORY_TIMESTAMP).append(" DESC");

    // name -> {count, total, recognition, best, worst}, squares kept apart as a double
    Map<String, long[]> sums = new LinkedHashMap<String, long[]>();
    Map<String, Double> squares = new HashMap<String, Double>();
    int cap = Math.max(0, perCase);
    Cursor cursor = db.rawQuery(q.toString(),
        new String[] { String.valueOf(solveType.getId()), method.getCode() });
    if (cursor != null) {
      for (cursor.moveToFirst(); !cursor.isAfterLast(); cursor.moveToNext()) {
        String name = cursor.getString(0);
        long[] sum = sums.get(name);
        if (sum == null) {
          sum = new long[] { 0, 0, 0, Long.MAX_VALUE, 0 };
          sums.put(name, sum);
          squares.put(name, 0.0);
        }
        if (sum[0] >= cap) {
          continue;
        }
        long time = cursor.getLong(1);
        sum[0]++;
        sum[1] += time;
        sum[2] += cursor.getLong(2);
        sum[3] = Math.min(sum[3], time);
        sum[4] = Math.max(sum[4], time);
        squares.put(name, squares.get(name) + 1.0 * time * time);
      }
      cursor.close();
    }
    List<StepStats> cases = new ArrayList<StepStats>();
    for (Map.Entry<String, long[]> entry : sums.entrySet()) {
      long[] sum = entry.getValue();
      if (sum[0] > 0) {
        cases.add(new StepStats(entry.getKey(), (int) sum[0], sum[1], sum[2], sum[3], sum[4],
            squares.get(entry.getKey())));
      }
    }
    return cases;
  }

  /** An F2L pair's step name and case code start with this ({@code pair_27_rf}, {@code pair_27}). */
  private static final String PAIR_PREFIX = "pair_";
  /** A part undone by hand, a false start rather than a look: SolveReading's suffix. */
  private static final String RESTART_PART_SUFFIX = "restart";
  /** 1 where the solve was stopped inside the row's step, 0 in another, NULL where never. */
  private static final String STOPPED_IN_STEP = "(h." + DB.COL_TIMEHISTORY_SMARTCUBE_STOPPED_STEP
      + " = s." + DB.COL_SMARTCUBE_SOLVESTEP_STEP_INDEX + ")";

  @Override
  public List<DrillCaseStats> getCaseSolveTable(int lastSolves) {
    String parts = "(SELECT COUNT(*) FROM " + DB.TABLE_SMARTCUBE_SOLVESTEP + " p"
        + " WHERE p." + DB.COL_SMARTCUBE_SOLVESTEP_TIMEHISTORY_ID
        + "     = s." + DB.COL_SMARTCUBE_SOLVESTEP_TIMEHISTORY_ID
        + "   AND p." + DB.COL_SMARTCUBE_SOLVESTEP_STEP_INDEX
        + "     = s." + DB.COL_SMARTCUBE_SOLVESTEP_STEP_INDEX
        + "   AND p." + DB.COL_SMARTCUBE_SOLVESTEP_SUB_INDEX + " IS NOT NULL)";
    String window = "SELECT " + DB.COL_ID + ", " + DB.COL_TIMEHISTORY_SMARTCUBE_STOPPED_STEP
        + " FROM " + DB.TABLE_TIMEHISTORY
        + " WHERE " + DB.COL_TIMEHISTORY_TIME + " > 0"
        + "   AND " + DB.COL_TIMEHISTORY_SMARTCUBE_METHOD + " IS NOT NULL"
        + " ORDER BY " + DB.COL_TIMEHISTORY_TIMESTAMP + " DESC LIMIT " + Math.max(0, lastSolves);
    String q = "SELECT s." + DB.COL_SMARTCUBE_SOLVESTEP_NAME
        + ", COUNT(*), SUM(" + CASE_TIME + ")"
        + ", SUM(s." + DB.COL_SMARTCUBE_SOLVESTEP_RECOGNITION + ")"
        + ", MIN(" + CASE_TIME + ")"
        + ", MAX(" + CASE_TIME + ")"
        + ", SUM(1.0 * " + CASE_TIME + " * " + CASE_TIME + ")"
        + " FROM " + DB.TABLE_SMARTCUBE_SOLVESTEP + " s"
        + " JOIN (" + window + ") h ON h." + DB.COL_ID
        + "    = s." + DB.COL_SMARTCUBE_SOLVESTEP_TIMEHISTORY_ID
        + " WHERE s." + DB.COL_SMARTCUBE_SOLVESTEP_SUB_INDEX + " IS NULL"
        + "   AND substr(s." + DB.COL_SMARTCUBE_SOLVESTEP_NAME + ", 1, 4) IN ('oll_', 'pll_')"
        + "   AND (h." + DB.COL_TIMEHISTORY_SMARTCUBE_STOPPED_STEP + " IS NULL"
        + "     OR h." + DB.COL_TIMEHISTORY_SMARTCUBE_STOPPED_STEP
        + "    <> s." + DB.COL_SMARTCUBE_SOLVESTEP_STEP_INDEX + ")"
        + "   AND " + parts + " < 2"
        + " GROUP BY s." + DB.COL_SMARTCUBE_SOLVESTEP_NAME;
    List<DrillCaseStats> cases = new ArrayList<DrillCaseStats>();
    Cursor cursor = db.rawQuery(q, null);
    if (cursor != null) {
      for (cursor.moveToFirst(); !cursor.isAfterLast(); cursor.moveToNext()) {
        cases.add(new DrillCaseStats(cursor.getString(0), cursor.getInt(1), cursor.getLong(2),
            cursor.getLong(3), cursor.getLong(4), cursor.getLong(5), cursor.getDouble(6)));
      }
      cursor.close();
    }
    cases.addAll(pairSolveTable(window));
    return cases;
  }

  /** F2L pairs, parts of the F2L step, each case's slots (pair_27_rf, pair_27_fl) read as one. */
  private List<DrillCaseStats> pairSolveTable(String window) {
    String q = "SELECT s." + DB.COL_SMARTCUBE_SOLVESTEP_NAME
        + ", COUNT(*), SUM(s." + DB.COL_SMARTCUBE_SOLVESTEP_TIME + ")"
        + ", SUM(s." + DB.COL_SMARTCUBE_SOLVESTEP_RECOGNITION + ")"
        + ", MIN(s." + DB.COL_SMARTCUBE_SOLVESTEP_TIME + ")"
        + ", MAX(s." + DB.COL_SMARTCUBE_SOLVESTEP_TIME + ")"
        + ", SUM(1.0 * s." + DB.COL_SMARTCUBE_SOLVESTEP_TIME
        + "      * s." + DB.COL_SMARTCUBE_SOLVESTEP_TIME + ")"
        + " FROM " + DB.TABLE_SMARTCUBE_SOLVESTEP + " s"
        + " JOIN (" + window + ") h ON h." + DB.COL_ID
        + "    = s." + DB.COL_SMARTCUBE_SOLVESTEP_TIMEHISTORY_ID
        + " WHERE s." + DB.COL_SMARTCUBE_SOLVESTEP_SUB_INDEX + " IS NOT NULL"
        + "   AND s." + DB.COL_SMARTCUBE_SOLVESTEP_NAME + " GLOB '" + PAIR_PREFIX + "*_*'"
        + "   AND (h." + DB.COL_TIMEHISTORY_SMARTCUBE_STOPPED_STEP + " IS NULL"
        + "     OR h." + DB.COL_TIMEHISTORY_SMARTCUBE_STOPPED_STEP
        + "    <> s." + DB.COL_SMARTCUBE_SOLVESTEP_STEP_INDEX + ")"
        + " GROUP BY s." + DB.COL_SMARTCUBE_SOLVESTEP_NAME;
    // case -> {count, total, recognition, best, worst}, squares kept apart as a double
    Map<String, long[]> sums = new LinkedHashMap<String, long[]>();
    Map<String, Double> squares = new HashMap<String, Double>();
    Cursor cursor = db.rawQuery(q, null);
    if (cursor != null) {
      for (cursor.moveToFirst(); !cursor.isAfterLast(); cursor.moveToNext()) {
        String name = cursor.getString(0);
        String code = name.substring(0, name.lastIndexOf('_'));
        long[] sum = sums.get(code);
        if (sum == null) {
          sum = new long[] { 0, 0, 0, Long.MAX_VALUE, 0 };
          sums.put(code, sum);
          squares.put(code, 0.0);
        }
        sum[0] += cursor.getInt(1);
        sum[1] += cursor.getLong(2);
        sum[2] += cursor.getLong(3);
        sum[3] = Math.min(sum[3], cursor.getLong(4));
        sum[4] = Math.max(sum[4], cursor.getLong(5));
        squares.put(code, squares.get(code) + cursor.getDouble(6));
      }
      cursor.close();
    }
    List<DrillCaseStats> cases = new ArrayList<DrillCaseStats>();
    for (Map.Entry<String, long[]> entry : sums.entrySet()) {
      long[] sum = entry.getValue();
      cases.add(new DrillCaseStats(entry.getKey(), (int) sum[0], sum[1], sum[2], sum[3], sum[4],
          squares.get(entry.getKey())));
    }
    return cases;
  }

  @Override
  public StepStats getCaseSolveStats(String caseCode, int lastTimes) {
    int count = 0;
    long total = 0;
    long recognition = 0;
    long best = Long.MAX_VALUE;
    long worst = 0;
    double squares = 0;
    Cursor cursor = db.rawQuery(caseSolvesQuery(caseCode, "", lastTimes),
        caseSolvesArgs(caseCode));
    if (cursor != null) {
      for (cursor.moveToFirst(); !cursor.isAfterLast(); cursor.moveToNext()) {
        long time = cursor.getLong(0);
        count++;
        total += time;
        recognition += cursor.getLong(1);
        best = Math.min(best, time);
        worst = Math.max(worst, time);
        squares += 1.0 * time * time;
      }
      cursor.close();
    }
    return count == 0 ? null
        : new StepStats(caseCode, count, total, recognition, best, worst, squares);
  }

  /** Every row {@link #caseOccurrencesQuery} reads, counted. */
  @Override
  public int getCaseOccurrenceCount(String caseCode) {
    int count = 0;
    Cursor cursor = db.rawQuery("SELECT COUNT(*) FROM (" + caseRowsSelect(caseCode, "") + ")",
        caseSolvesArgs(caseCode));
    if (cursor != null) {
      if (cursor.moveToFirst()) {
        count = cursor.getInt(0);
      }
      cursor.close();
    }
    return count;
  }

  /**
   * The rows {@link #getCaseSolveStats} is the mean of, unmarked, and every other time the case
   * came up since the oldest of them, marked with why it is not; each with its whole solve.
   */
  @Override
  public List<CaseSolve> getCaseSolveList(String caseCode, int lastTimes) {
    List<long[]> found = new ArrayList<long[]>(); // {solve, solve type, case time, recognition}
    List<CaseSolve.Mark> marks = new ArrayList<CaseSolve.Mark>();
    Cursor cursor = db.rawQuery(caseOccurrencesQuery(caseCode), caseSolvesArgs(caseCode));
    if (cursor != null) {
      int counted = 0;
      for (cursor.moveToFirst(); !cursor.isAfterLast() && counted < lastTimes;
          cursor.moveToNext()) {
        CaseSolve.Mark mark = caseMarkOf(cursor.getLong(4), cursor.getInt(5) != 0,
            cursor.getInt(6), cursor.getInt(7));
        if (mark == null) {
          counted++;
        }
        marks.add(mark);
        found.add(new long[] { cursor.getLong(2), cursor.getLong(3), cursor.getLong(0),
            cursor.getLong(1) });
      }
      cursor.close();
    }
    Map<Long, SolveType> types = new HashMap<Long, SolveType>();
    Map<Long, SolveTime> solves = new HashMap<Long, SolveTime>();
    List<CaseSolve> list = new ArrayList<CaseSolve>();
    for (int i = 0; i < found.size(); i++) {
      long[] row = found.get(i);
      if (!types.containsKey(row[1])) {
        types.put(row[1], getSolveType((int) row[1]));
      }
      SolveType type = types.get(row[1]);
      if (type == null) {
        continue;
      }
      if (!solves.containsKey(row[0])) {
        List<SolveTime> one = readHistoryTimes(type, historySelect(false)
            + "   AND " + DB.COL_ID + " = ?", getStringArray(type.getId(), row[0]), false);
        solves.put(row[0], one.isEmpty() ? null : one.get(0));
      }
      SolveTime solve = solves.get(row[0]);
      if (solve != null) {
        list.add(new CaseSolve(solve, row[3], row[2], marks.get(i)));
      }
    }
    return list;
  }

  /** One solve type in full, steps and method included, as the history holds the one it lists. */
  private SolveType getSolveType(int solveTypeId) {
    Cursor cursor = db.rawQuery("SELECT " + DB.COL_SOLVETYPE_CUBETYPE_ID
        + " FROM " + DB.TABLE_SOLVETYPE + " WHERE " + DB.COL_ID + " = ?",
        getStringArray(solveTypeId));
    CubeType cubeType = null;
    if (cursor != null) {
      if (cursor.moveToFirst()) {
        cubeType = CubeType.getCubeType(cursor.getInt(0));
      }
      cursor.close();
    }
    if (cubeType != null) {
      for (SolveType type : getSolveTypes(cubeType)) {
        if (type.getId() == solveTypeId) {
          return type;
        }
      }
    }
    return null;
  }

  private static String[] caseSolvesArgs(String caseCode) {
    return new String[] { caseCode.startsWith(PAIR_PREFIX) ? caseCode + "_*" : caseCode };
  }

  /**
   * A case's last {@code lastTimes} executions in solves, newest first: the case time and its
   * recognition, then {@code more}. A last layer case counts only where it went in one algorithm.
   */
  private static String caseSolvesQuery(String caseCode, String more, int lastTimes) {
    boolean pair = caseCode.startsWith(PAIR_PREFIX);
    return caseRowsSelect(caseCode, more)
        + (pair ? "" : "   AND " + partsOf("") + " < 2")
        + "   AND h." + DB.COL_TIMEHISTORY_TIME + " > 0"
        + "   AND (h." + DB.COL_TIMEHISTORY_SMARTCUBE_STOPPED_STEP + " IS NULL"
        + "     OR " + STOPPED_IN_STEP + " = 0)"
        + " ORDER BY h." + DB.COL_TIMEHISTORY_TIMESTAMP + " DESC"
        + " LIMIT " + Math.max(0, lastTimes);
  }

  /** Every time a case came up in a solve, newest first, with what {@link #caseMarkOf} reads. */
  private static String caseOccurrencesQuery(String caseCode) {
    boolean pair = caseCode.startsWith(PAIR_PREFIX);
    // A pair is a part itself, so the parts of its step are the other pairs, not looks of it.
    String parts = pair ? "0, 0" : partsOf("") + ", " + partsOf(
        " AND p." + DB.COL_SMARTCUBE_SOLVESTEP_NAME + " LIKE '%" + RESTART_PART_SUFFIX + "'");
    return caseRowsSelect(caseCode, ", h." + DB.COL_ID + ", h." + DB.COL_TIMEHISTORY_SOLVETYPE_ID
        + ", h." + DB.COL_TIMEHISTORY_TIME + ", IFNULL(" + STOPPED_IN_STEP + ", 0), " + parts)
        + " ORDER BY h." + DB.COL_TIMEHISTORY_TIMESTAMP + " DESC";
  }

  /** Why a row is left out of the case's mean, or null where caseSolvesQuery keeps it. */
  private static CaseSolve.Mark caseMarkOf(long time, boolean stopped, int parts, int restarts) {
    return time <= 0 ? CaseSolve.Mark.DNF : stopped ? CaseSolve.Mark.STOPPED
        : parts - restarts >= 2 ? CaseSolve.Mark.TWO_LOOKS
        : parts >= 2 ? CaseSolve.Mark.RESTART : null;
  }

  /** A case's rows, binding {@link #caseSolvesArgs}, for a WHERE clause to go on. */
  private static String caseRowsSelect(String caseCode, String more) {
    return "SELECT " + CASE_TIME
        + ", s." + DB.COL_SMARTCUBE_SOLVESTEP_RECOGNITION + more
        + " FROM " + DB.TABLE_SMARTCUBE_SOLVESTEP + " s"
        + " JOIN " + DB.TABLE_TIMEHISTORY + " h"
        + "   ON h." + DB.COL_ID + " = s." + DB.COL_SMARTCUBE_SOLVESTEP_TIMEHISTORY_ID
        + (caseCode.startsWith(PAIR_PREFIX)
            // A pair is a part of the F2L step, stored once per slot it went into: pair_27_rf.
            ? " WHERE s." + DB.COL_SMARTCUBE_SOLVESTEP_NAME + " GLOB ?"
            + "   AND s." + DB.COL_SMARTCUBE_SOLVESTEP_SUB_INDEX + " IS NOT NULL"
            : " WHERE s." + DB.COL_SMARTCUBE_SOLVESTEP_NAME + " = ?"
            + "   AND s." + DB.COL_SMARTCUBE_SOLVESTEP_SUB_INDEX + " IS NULL");
  }

  /** How many parts the row's step was stored with, {@code and} narrowing which. */
  private static String partsOf(String and) {
    return "(SELECT COUNT(*) FROM " + DB.TABLE_SMARTCUBE_SOLVESTEP + " p"
        + " WHERE p." + DB.COL_SMARTCUBE_SOLVESTEP_TIMEHISTORY_ID
        + "     = s." + DB.COL_SMARTCUBE_SOLVESTEP_TIMEHISTORY_ID
        + "   AND p." + DB.COL_SMARTCUBE_SOLVESTEP_STEP_INDEX
        + "     = s." + DB.COL_SMARTCUBE_SOLVESTEP_STEP_INDEX
        + "   AND p." + DB.COL_SMARTCUBE_SOLVESTEP_SUB_INDEX + " IS NOT NULL" + and + ")";
  }

  /**
   * The ids, timestamps and stopped steps of a solve type's last solves in one method, binding the
   * solve type then the method. The size is written in rather than bound: a bound value arrives as text, and
   * LIMIT has no column affinity to turn it back into a number. Clamped at 0, since a negative LIMIT
   * is SQLite for "all of them".
   */
  private static String methodSolvesWindow(int lastSolves) {
    return "SELECT " + DB.COL_ID + ", " + DB.COL_TIMEHISTORY_TIMESTAMP
        + ", " + DB.COL_TIMEHISTORY_SMARTCUBE_STOPPED_STEP
        + " FROM " + DB.TABLE_TIMEHISTORY
        + " WHERE " + DB.COL_TIMEHISTORY_SOLVETYPE_ID + " = ?"
        + "   AND " + DB.COL_TIMEHISTORY_TIME + " > 0"
        + "   AND " + DB.COL_TIMEHISTORY_SMARTCUBE_METHOD + " = ?"
        + " ORDER BY " + DB.COL_TIMEHISTORY_TIMESTAMP + " DESC LIMIT " + Math.max(0, lastSolves);
  }

  @Override
  public int getSmartcubeSolvesCount(SolveType solveType) {
    Cursor cursor = db.rawQuery("SELECT COUNT(*) FROM " + DB.TABLE_TIMEHISTORY
        + " WHERE " + DB.COL_TIMEHISTORY_SOLVETYPE_ID + " = ?"
        + "   AND " + DB.COL_TIMEHISTORY_SMARTCUBE_MOVES + " IS NOT NULL",
        getStringArray(solveType.getId()));
    int count = 0;
    if (cursor != null) {
      if (cursor.moveToFirst()) {
        count = cursor.getInt(0);
      }
      cursor.close();
    }
    return count;
  }

  @Override
  public boolean hasAnySmartcubeReading() {
    // EXISTS rather than a count: the answer is settled by the first row, however long the history.
    // Drills count too: a drill-only reader has case knowledge of their own.
    Cursor cursor = db.rawQuery("SELECT EXISTS(SELECT 1 FROM " + DB.TABLE_TIMEHISTORY
        + " WHERE " + DB.COL_TIMEHISTORY_SMARTCUBE_MOVES + " IS NOT NULL)"
        + " OR EXISTS(SELECT 1 FROM " + DB.TABLE_DRILL_REP + ")"
        + " OR EXISTS(SELECT 1 FROM " + DB.TABLE_DRILL_CROSS_REP + ")"
        + " OR EXISTS(SELECT 1 FROM " + DB.TABLE_CASE_CLEARED + ")", null);
    boolean any = false;
    if (cursor != null) {
      if (cursor.moveToFirst()) {
        any = cursor.getInt(0) == 1;
      }
      cursor.close();
    }
    return any;
  }

  @Override
  public int getCoachSolveCount(SolveType solveType, CubeMethod method) {
    return getMethodSolvesCount(solveType, method, Integer.MAX_VALUE); // uncapped: it is a total, not a window
  }

  @Override
  public PlanSchedule getPlanSchedule(SolveType solveType, CubeMethod method, long lastPlanAt,
      long now) {
    return PlanSchedule.of(lastPlanAt, getCoachSolveCount(solveType, method),
        lastPlanAt == 0 ? 0 : getMethodSolvesCountSince(solveType, method, lastPlanAt),
        getLastSolveTimestamp(solveType), now);
  }

  /** When the solve type was last solved, by any method and DNFs included, 0 when never. */
  private long getLastSolveTimestamp(SolveType solveType) {
    long last = 0;
    Cursor cursor = db.rawQuery("SELECT MAX(" + DB.COL_TIMEHISTORY_TIMESTAMP + ") FROM "
        + DB.TABLE_TIMEHISTORY + " WHERE " + DB.COL_TIMEHISTORY_SOLVETYPE_ID + " = ?",
        getStringArray(solveType.getId()));
    if (cursor != null) {
      if (cursor.moveToFirst()) {
        last = cursor.getLong(0); // 0 for the NULL of an empty history
      }
      cursor.close();
    }
    return last;
  }

  /**
   * The one thing that leaves the device, built here because it is the floors and the outlier rule
   * that decide what may be said and both need the occurrences one at a time, which SQL cannot give
   * a mean of. The figures the screens read are aggregated in the query; these are not.
   *
   * @throws IllegalArgumentException for any puzzle but a 3x3, the only one a smart cube reads
   */
  @Override
  public CoachPayload getCoachPayload(SolveType solveType, CubeMethod method,
      List<PairExecution> executions, List<StepTurning> turnings) {
    if (solveType.getCubeTypeId() != CubeType.THREE_BY_THREE.getId()) {
      throw new IllegalArgumentException("A coach reads 3x3 solves only, not cube type "
          + solveType.getCubeTypeId());
    }
    int caseSolves = getMethodSolvesCount(solveType, method, CoachPayloadBuilder.CASE_WINDOW);
    List<StepSample> drillSamples = getDrillCaseSamples(CoachPayloadBuilder.DRILL_WINDOW);
    String methodCode = method.getCode().toLowerCase(Locale.US);
    List<Long> solveTimes =
        getMethodSolveTimes(solveType, method, CoachPayloadBuilder.FAMILY_WINDOW);
    return CoachPayloadBuilder.build(THREE_BY_THREE_PUZZLE, methodCode, solveTimes,
        getMethodStepSamples(solveType, method, CoachPayloadBuilder.FAMILY_WINDOW),
        getMethodStepSamples(solveType, method, CoachPayloadBuilder.CASE_WINDOW), caseSolves,
        drillSamples, getDrilledDrillsCount(CoachPayloadBuilder.DRILL_WINDOW),
        CaseKnowledgeStore.read(db), executions,
        getMethodSolvesCount(solveType, method, CoachPayloadBuilder.F2L_MOVE_WINDOW), turnings,
        turnings.isEmpty() ? 0
            : getMethodSolvesCount(solveType, method, CoachPayloadBuilder.FAMILY_WINDOW),
        getPreviousPlan(solveType, method, methodCode, solveTimes, turnings));
  }

  @Override
  public CoachPayload getDailyPayload(SolveType solveType, CubeMethod method, long now) {
    CoachPayload payload = getCoachPayload(solveType, method,
        Collections.<PairExecution>emptyList(), Collections.<StepTurning>emptyList());
    List<CaseKnowledge> knowledge = CaseKnowledgeStore.read(db);
    List<String> codes = new ArrayList<String>();
    for (CaseKnowledge stepCase : knowledge) {
      if (stepCase.getStatus().isLearned()) {
        codes.add(stepCase.getCode());
      }
    }
    return payload.withCaseRecall(CoachPayloadBuilder.caseRecall(knowledge,
        CaseKnowledgeStore.history(db, codes),
        getMethodStepSamples(solveType, method, CoachPayloadBuilder.CASE_WINDOW), now,
        TimeZone.getDefault()));
  }

  /** The last plan and the solves since it, or null where the next plan is not to be told of it. */
  private PreviousPlan getPreviousPlan(SolveType solveType, CubeMethod method, String methodCode,
      List<Long> solveTimes, List<StepTurning> turnings) {
    StoredCoachPlan last = getCoachPlan(solveType);
    if (last == null) {
      return null;
    }
    int solvesSince = getMethodSolvesCountSince(solveType, method, last.getWrittenAt());
    if (solvesSince < CoachPayloadBuilder.SINCE_FLOOR) {
      return null;
    }
    // The solve times come newest first, so the solves since the plan are the head of the window.
    int window = Math.min(solvesSince, solveTimes.size());
    return CoachPayloadBuilder.previous(last, methodCode, solvesSince,
        solveTimes.subList(0, window), getMethodStepSamples(solveType, method, window), turnings,
        getPlanDrillReps(last));
  }

  @Override
  public List<Integer> getPlanDrillReps(StoredCoachPlan plan) {
    List<Integer> drillReps = new ArrayList<Integer>();
    for (FocusArea area : plan.getPlan().getFocus()) {
      drillReps.add(getDrillRepsSince(area.getDrill(), plan.getWrittenAt()));
    }
    return drillReps;
  }

  @Override
  public CoachDay getCoachDay(SolveType solveType, CubeMethod method, long dayStart,
      List<StepTurning> turnings) {
    List<Long> today = new ArrayList<Long>();
    Cursor cursor = db.rawQuery("SELECT " + DB.COL_TIMEHISTORY_TIME + " FROM "
        + DB.TABLE_TIMEHISTORY + " WHERE " + DB.COL_TIMEHISTORY_SOLVETYPE_ID + " = ? AND "
        + DB.COL_TIMEHISTORY_TIMESTAMP + " >= ? ORDER BY " + DB.COL_TIMEHISTORY_TIMESTAMP
        + " DESC", new String[] { String.valueOf(solveType.getId()), String.valueOf(dayStart) });
    if (cursor != null) {
      for (cursor.moveToFirst(); !cursor.isAfterLast(); cursor.moveToNext()) {
        today.add(Long.valueOf(cursor.getLong(0)));
      }
      cursor.close();
    }
    int[] drilled = getDrillsSince(dayStart);
    int drills = drilled[0];
    int drillReps = drilled[1];
    TodayVsUsual.Gain todayGain = getTodayGain(solveType, method, dayStart);
    StoredCoachPlan last = getCoachPlan(solveType);
    if (last == null) {
      return new CoachDay(today, drills, drillReps, 0, null, todayGain);
    }
    int solvesSince = getMethodSolvesCountSince(solveType, method, last.getWrittenAt());
    int window = Math.min(solvesSince, CoachPayloadBuilder.FAMILY_WINDOW);
    PreviousPlan sincePlan = CoachPayloadBuilder.sincePlan(last,
        method.getCode().toLowerCase(Locale.US), solvesSince,
        getMethodSolveTimes(solveType, method, window),
        getMethodStepSamples(solveType, method, window), turnings, getPlanDrillReps(last));
    return new CoachDay(today, drills, drillReps, solvesSince, FocusProgress.of(last, sincePlan),
        todayGain, lastPracticeSince(last.getWrittenAt()));
  }

  /** Today's method solves and their steps against the {@link TodayVsUsual#USUAL_WINDOW} before. */
  private TodayVsUsual.Gain getTodayGain(SolveType solveType, CubeMethod method, long dayStart) {
    Map<Long, Boolean> isToday = new HashMap<Long, Boolean>();
    Map<String, List<Long>> today = new HashMap<String, List<Long>>();
    Map<String, List<Long>> usual = new HashMap<String, List<Long>>();
    int todayCount = 0;
    Cursor cursor = db.rawQuery("SELECT " + DB.COL_ID + ", " + DB.COL_TIMEHISTORY_TIME + ", "
        + DB.COL_TIMEHISTORY_TIMESTAMP + " FROM " + DB.TABLE_TIMEHISTORY
        + " WHERE " + DB.COL_TIMEHISTORY_SOLVETYPE_ID + " = ?"
        + "   AND " + DB.COL_TIMEHISTORY_TIME + " > 0"
        + "   AND " + DB.COL_TIMEHISTORY_SMARTCUBE_METHOD + " = ?"
        + " ORDER BY " + DB.COL_TIMEHISTORY_TIMESTAMP + " DESC",
        new String[] { String.valueOf(solveType.getId()), method.getCode() });
    if (cursor != null) {
      for (cursor.moveToFirst(); !cursor.isAfterLast(); cursor.moveToNext()) {
        boolean ofToday = cursor.getLong(2) >= dayStart;
        if (!ofToday && isToday.size() - todayCount >= TodayVsUsual.USUAL_WINDOW) {
          break;
        }
        todayCount += ofToday ? 1 : 0;
        isToday.put(Long.valueOf(cursor.getLong(0)), Boolean.valueOf(ofToday));
        add(ofToday ? today : usual, TodayVsUsual.SOLVE, cursor.getLong(1));
      }
      cursor.close();
    }
    if (todayCount == 0) {
      return null;
    }
    for (StepSample sample : getMethodStepSamples(solveType, method, isToday.size())) {
      Boolean ofToday = isToday.get(Long.valueOf(sample.getSolveId()));
      if (ofToday != null && !sample.isPart()) {
        add(ofToday.booleanValue() ? today : usual, sample.getCode(), sample.getTimeMs());
      }
    }
    return TodayVsUsual.best(today, usual);
  }

  private static void add(Map<String, List<Long>> times, String code, long time) {
    List<Long> list = times.get(code);
    if (list == null) {
      list = new ArrayList<Long>();
      times.put(code, list);
    }
    list.add(Long.valueOf(time));
  }

  private static String recordedRepsSince() {
    String drilled = " r JOIN " + DB.TABLE_DRILL + " d ON d." + DB.COL_ID + " = r.%s WHERE d."
        + DB.COL_DRILL_TIMESTAMP + " > ?";
    String select = "SELECT d." + DB.COL_DRILL_TIMESTAMP + " AS started, d."
        + DB.COL_DRILL_SPEC_ID + " AS spec FROM ";
    return select + DB.TABLE_DRILL_REP
        + String.format(Locale.US, drilled, DB.COL_DRILL_REP_DRILL_ID)
        + " AND r." + DB.COL_DRILL_REP_ABANDONED + " = 0 AND r." + DB.COL_DRILL_REP_DELETED
        + " = 0 AND r." + DB.COL_DRILL_REP_PRACTICE + " = 0"
        + " UNION ALL " + select + DB.TABLE_DRILL_CROSS_REP
        + String.format(Locale.US, drilled, DB.COL_DRILL_CROSS_REP_DRILL_ID)
        + " AND r." + DB.COL_DRILL_CROSS_REP_MOVE_COUNT + " > 0";
  }

  // Focus buttons always record. A matching case in another drill doesn't date this button.
  private Map<String, Long> lastPracticeSince(long since) {
    Map<String, Long> dates = new HashMap<>();
    String start = String.valueOf(since);
    String sql = "SELECT spec, MAX(started) FROM (" + recordedRepsSince() + ") GROUP BY spec";
    try (Cursor cursor = db.rawQuery(sql, new String[] { start, start })) {
      while (cursor.moveToNext()) {
        dates.put(cursor.getString(0), cursor.getLong(1));
      }
    }
    return dates;
  }

  /** @return distinct drill starts, then counted reps, including unrecorded drills */
  private int[] getDrillsSince(long since) {
    String start = String.valueOf(since);
    String reps = recordedRepsSince()
        + " UNION ALL SELECT " + DB.COL_DRILL_TALLY_TIMESTAMP + ", NULL FROM " + DB.TABLE_DRILL_TALLY
        + " WHERE " + DB.COL_DRILL_TALLY_TIMESTAMP + " > ? AND " + DB.COL_DRILL_TALLY_DELETED
        + " = 0";
    int[] drilledSince = new int[2];
    Cursor cursor = db.rawQuery("SELECT COUNT(DISTINCT started), COUNT(*) FROM (" + reps + ")",
        new String[] { start, start, start });
    if (cursor != null) {
      if (cursor.moveToFirst()) {
        drilledSince[0] = cursor.getInt(0);
        drilledSince[1] = cursor.getInt(1);
      }
      cursor.close();
    }
    return drilledSince;
  }

  /** How many solves of the method were done after the given time. */
  private int getMethodSolvesCountSince(SolveType solveType, CubeMethod method, long since) {
    int count = 0;
    StringBuilder q = new StringBuilder();
    q.append("SELECT COUNT(*) FROM ").append(DB.TABLE_TIMEHISTORY);
    q.append(" WHERE ").append(DB.COL_TIMEHISTORY_SOLVETYPE_ID).append(" = ?");
    q.append("   AND ").append(DB.COL_TIMEHISTORY_TIME).append(" > 0");
    q.append("   AND ").append(DB.COL_TIMEHISTORY_SMARTCUBE_METHOD).append(" = ?");
    q.append("   AND ").append(DB.COL_TIMEHISTORY_TIMESTAMP).append(" > ?");
    Cursor cursor = db.rawQuery(q.toString(), new String[] {
        String.valueOf(solveType.getId()), method.getCode(), String.valueOf(since) });
    if (cursor != null) {
      if (cursor.moveToFirst()) {
        count = cursor.getInt(0);
      }
      cursor.close();
    }
    return count;
  }

  /**
   * The reps done after the given time on what a card's drill practises: its cases in any drill,
   * or any cross for a cross drill, recorded or not. Null for a card with no drill, or one this app
   * cannot read.
   */
  private Integer getDrillRepsSince(String drill, long since) {
    if (drill == null) {
      return null;
    }
    DrillSpec spec;
    try {
      spec = DrillSpec.fromJson(drill);
    } catch (IllegalArgumentException e) {
      return null;
    }
    boolean cross = spec.getType() == DrillSpec.Type.CROSS;
    // Every look-ahead or first-pair rep is stored, and tallied, under the one code
    List<String> cases = spec.getType() == DrillSpec.Type.F2L_LOOKAHEAD
        ? Collections.singletonList(DB.DRILL_REP_LOOKAHEAD_CASE)
        : spec.getType() == DrillSpec.Type.F2L_FIRST_PAIR
            ? Collections.singletonList(DB.DRILL_REP_FIRST_PAIR_CASE) : spec.getCases();
    if (spec.getType() == DrillSpec.Type.F2L_BACK_SLOT) {
      // Stored under each slot's code; a bare one (a payload 13 plan) means both back slots.
      List<String> slotted = new ArrayList<String>();
      for (String code : cases) {
        if (F2lPairCases.slotOf(code) != null) {
          slotted.add(code);
          continue;
        }
        for (String slot : F2lPairCases.BACK_SLOTS) {
          slotted.add(F2lPairCases.inSlot(code, slot));
        }
      }
      cases = slotted;
    }
    if (!cross && cases.isEmpty()) {
      return null;
    }
    List<String> args = new ArrayList<String>();
    args.add(String.valueOf(since));
    StringBuilder q = new StringBuilder();
    q.append("SELECT COUNT(*) FROM ");
    q.append(cross ? DB.TABLE_DRILL_CROSS_REP : DB.TABLE_DRILL_REP).append(" r");
    q.append("  JOIN ").append(DB.TABLE_DRILL).append(" d");
    q.append("    ON d.").append(DB.COL_ID).append(" = r.");
    q.append(cross ? DB.COL_DRILL_CROSS_REP_DRILL_ID : DB.COL_DRILL_REP_DRILL_ID);
    q.append(" WHERE d.").append(DB.COL_DRILL_TIMESTAMP).append(" > ?");
    if (cross) {
      // Done before a single turn is a skip, not a missed cross.
      q.append(" AND r.").append(DB.COL_DRILL_CROSS_REP_MOVE_COUNT).append(" > 0");
    } else {
      q.append(" AND r.").append(DB.COL_DRILL_REP_ABANDONED).append(" = 0");
      q.append(" AND r.").append(DB.COL_DRILL_REP_DELETED).append(" = 0");
      q.append(" AND r.").append(DB.COL_DRILL_REP_PRACTICE).append(" = 0");
      q.append(" AND r.").append(DB.COL_DRILL_REP_CASE).append(" IN (");
      appendCases(q, args, cases);
    }

    List<String> tallyArgs = new ArrayList<String>();
    tallyArgs.add(String.valueOf(since));
    StringBuilder tally = new StringBuilder();
    tally.append("SELECT COUNT(*) FROM ").append(DB.TABLE_DRILL_TALLY);
    tally.append(" WHERE ").append(DB.COL_DRILL_TALLY_TIMESTAMP).append(" > ?");
    tally.append(" AND ").append(DB.COL_DRILL_TALLY_DELETED).append(" = 0");
    if (cross) {
      tally.append(" AND ").append(DB.COL_DRILL_TALLY_TYPE).append(" = ?");
      tallyArgs.add(DrillSpec.Type.CROSS.code());
    } else {
      tally.append(" AND ").append(DB.COL_DRILL_TALLY_CASE).append(" IN (");
      appendCases(tally, tallyArgs, cases);
    }
    return Integer.valueOf(count(q.toString(), args) + count(tally.toString(), tallyArgs));
  }

  private static void appendCases(StringBuilder q, List<String> args, List<String> cases) {
    for (int i = 0; i < cases.size(); i++) {
      q.append(i == 0 ? "?" : ",?");
      args.add(cases.get(i));
    }
    q.append(")");
  }

  private int count(String query, List<String> args) {
    int count = 0;
    Cursor cursor = db.rawQuery(query, args.toArray(new String[0]));
    if (cursor != null) {
      if (cursor.moveToFirst()) {
        count = cursor.getInt(0);
      }
      cursor.close();
    }
    return count;
  }

  /**
   * What has already been read out of the given solves, so a caller replays only what is missing.
   * The reading itself belongs to the app, which alone can replay a solve; this module keeps it.
   */
  @Override
  public Map<Long, String> getSolveReadings(List<Long> solveIds, int version) {
    return SolveReadingStore.read(db, solveIds, version);
  }

  /** Keeps what a caller had to read for itself, so the next window does not read it again. */
  @Override
  public void saveSolveReadings(Map<Long, String> readings, int version) {
    SolveReadingStore.write(db, readings, version);
  }

  /**
   * The statuses and the solves behind them in one read. The moves a case was answered with are not
   * stored anywhere on their own: they are part of the solve, so the solves come up whole and the
   * caller cuts them at their steps.
   *
   * <p>A blind solve type is left out here rather than by the caller, since it can never hold one of
   * these cases and would otherwise eat into the count of solves that can.
   *
   * <p><b>The solves come without their recorded steps.</b> What is wanted from them is the moves,
   * and a caller reading those reads the breakdown again from the scramble anyway; fetching the
   * stored steps would be a query per solve for something nothing here looks at.
   */
  @Override
  public CaseHistory getCaseHistory(int solves) {
    return new CaseHistory(CaseKnowledgeStore.read(db), smartcubeSolves(null, null, solves, false));
  }

  @Override
  public StepSummary getStepSummary(StepSummary.Request request) {
    // Choose the solves before joining steps: a skipped last layer must still count as one solve.
    String window = "SELECT h." + DB.COL_ID + ", h." + DB.COL_TIMEHISTORY_TIMESTAMP
        + ", h." + DB.COL_TIMEHISTORY_TIME
        + " FROM " + DB.TABLE_TIMEHISTORY + " h JOIN " + DB.TABLE_SOLVETYPE + " t"
        + " ON h." + DB.COL_TIMEHISTORY_SOLVETYPE_ID + " = t." + DB.COL_ID
        + " WHERE t." + DB.COL_SOLVETYPE_CUBETYPE_ID + " = ?"
        + " AND coalesce(t." + DB.COL_SOLVETYPE_BLIND + ", 0) = "
        + (request.method == CubeMethod.BLIND ? 1 : 0)
        + " AND NOT EXISTS (SELECT 1 FROM " + DB.TABLE_SOLVETYPESTEP + " custom WHERE custom."
        + DB.COL_SOLVETYPESTEP_SOLVETYPE_ID + " = t." + DB.COL_ID + ")"
        + " AND coalesce(t." + DB.COL_SOLVETYPE_SCRAMBLE_TYPE + ", '') IN ('', ?)"
        + " AND h." + DB.COL_TIMEHISTORY_SMARTCUBE_METHOD + " = ?"
        + " AND h." + DB.COL_TIMEHISTORY_SMARTCUBE_MOVES + " IS NOT NULL"
        + " AND h." + DB.COL_TIMEHISTORY_SMARTCUBE_STOPPED_STEP + " IS NULL"
        + " AND h." + DB.COL_TIMEHISTORY_TIME + " > 0"
        + " ORDER BY h." + DB.COL_TIMEHISTORY_TIMESTAMP + " DESC, h." + DB.COL_ID
        + " DESC LIMIT " + StepSummary.WINDOW;
    String query = "SELECT h." + DB.COL_ID + ", h." + DB.COL_TIMEHISTORY_TIMESTAMP
        + ", h." + DB.COL_TIMEHISTORY_TIME + ", s." + DB.COL_SMARTCUBE_SOLVESTEP_NAME
        + ", s." + DB.COL_SMARTCUBE_SOLVESTEP_TIME + ", s." + DB.COL_SMARTCUBE_SOLVESTEP_RECOGNITION
        + ", s." + DB.COL_SMARTCUBE_SOLVESTEP_SUB_INDEX + ", s." + DB.COL_SMARTCUBE_SOLVESTEP_STEP_INDEX
        + " FROM (" + window + ") h JOIN " + DB.TABLE_SMARTCUBE_SOLVESTEP + " s"
        + " ON h." + DB.COL_ID + " = s." + DB.COL_SMARTCUBE_SOLVESTEP_TIMEHISTORY_ID
        + " ORDER BY h." + DB.COL_TIMEHISTORY_TIMESTAMP + " DESC, h." + DB.COL_ID + " DESC";
    List<StepSample> solves = new ArrayList<>();
    List<StepSample> steps = new ArrayList<>();
    long newest = 0;
    long lastId = -1;
    int fresh = 0;
    String[] args = {String.valueOf(CubeType.THREE_BY_THREE.getId()), ScrambleType.DEFAULT_NAME,
        request.method.getCode()};
    try (Cursor c = db.rawQuery(query, args)) {
      while (c.moveToNext()) {
        long id = c.getLong(0);
        if (id != lastId) {
          lastId = id;
          newest = Math.max(newest, c.getLong(1));
          if (c.getLong(1) > request.since) {
            fresh++;
          }
          solves.add(new StepSample(CoachPayloadBuilder.SOLVE, c.getLong(2), 0, false, id));
        }
        Integer part = c.isNull(6) ? null : c.getInt(6);
        steps.add(new StepSample(c.getString(3), c.getLong(4), c.getLong(5), part != null, id,
            part, c.getInt(7)));
      }
    }
    return StepSummary.of(request, newest, fresh, solves, steps);
  }

  /**
   * The solves one case came up in, newest first, for a screen that wants the moves of that case
   * alone. A case turns up once in sixty solves, so asking for the whole history and throwing away
   * everything else would be sixty replays to answer one question.
   *
   * @param codes what the case is recorded under: the step that was handed it and the part naming
   *     the algorithm that answers it, since a two-look records the second under the part alone
   */
  @Override
  public List<SolveTime> getCaseSolves(List<String> codes, int solves) {
    if (codes.isEmpty()) {
      return new ArrayList<SolveTime>();
    }
    StringBuilder where = new StringBuilder(" AND EXISTS (SELECT 1 FROM ");
    where.append(DB.TABLE_SMARTCUBE_SOLVESTEP).append(" s WHERE s.")
        .append(DB.COL_SMARTCUBE_SOLVESTEP_TIMEHISTORY_ID).append(" = h.").append(DB.COL_ID)
        .append(" AND s.").append(DB.COL_SMARTCUBE_SOLVESTEP_NAME).append(" IN (");
    for (int i = 0; i < codes.size(); i++) {
      where.append(i == 0 ? "?" : ",?");
    }
    where.append("))");
    return smartcubeSolves(where.toString(), codes.toArray(new String[0]), solves, false);
  }

  /** With their gyro tracks: a solve's reading counts its F2L rotations from the track. */
  @Override
  public List<SolveTime> getMethodSolves(SolveType solveType, CubeMethod method, int lastSolves) {
    String and = " AND h." + DB.COL_TIMEHISTORY_SOLVETYPE_ID + " = ?"
        + " AND h." + DB.COL_TIMEHISTORY_SMARTCUBE_METHOD + " = ?";
    return smartcubeSolves(and, new String[] { String.valueOf(solveType.getId()), method.getCode() },
        Math.max(0, lastSolves), true);
  }

  /** Each step name's last few solves: a case's last says, without the solves in between. */
  @Override
  public List<SolveTime> getRecentCaseSolves(SolveType solveType, CubeMethod method, int perCase) {
    String q = "SELECT s." + DB.COL_SMARTCUBE_SOLVESTEP_NAME + ", h." + DB.COL_ID
        + "  FROM " + DB.TABLE_SMARTCUBE_SOLVESTEP + " s"
        + "  JOIN " + DB.TABLE_TIMEHISTORY + " h"
        + "    ON h." + DB.COL_ID + " = s." + DB.COL_SMARTCUBE_SOLVESTEP_TIMEHISTORY_ID
        + " WHERE h." + DB.COL_TIMEHISTORY_SOLVETYPE_ID + " = ?"
        + "   AND h." + DB.COL_TIMEHISTORY_SMARTCUBE_METHOD + " = ?"
        + "   AND h." + DB.COL_TIMEHISTORY_SMARTCUBE_MOVES + " IS NOT NULL"
        + "   AND h." + DB.COL_TIMEHISTORY_TIME + " > 0"
        + " ORDER BY h." + DB.COL_TIMEHISTORY_TIMESTAMP + " DESC";
    Map<String, Set<Long>> byName = new HashMap<String, Set<Long>>();
    Set<Long> ids = new LinkedHashSet<Long>();
    Cursor cursor = db.rawQuery(q,
        new String[] { String.valueOf(solveType.getId()), method.getCode() });
    if (cursor != null) {
      for (cursor.moveToFirst(); !cursor.isAfterLast(); cursor.moveToNext()) {
        Set<Long> solves = byName.get(cursor.getString(0));
        if (solves == null) {
          solves = new HashSet<Long>();
          byName.put(cursor.getString(0), solves);
        }
        long id = cursor.getLong(1);
        if (solves.size() < perCase && solves.add(id)) {
          ids.add(id);
        }
      }
      cursor.close();
    }
    if (ids.isEmpty()) {
      return new ArrayList<SolveTime>();
    }
    StringBuilder in = new StringBuilder();
    for (Long id : ids) {
      in.append(in.length() == 0 ? "" : ",").append(id);
    }
    String and = " AND h." + DB.COL_ID + " IN (" + in + ")";
    return smartcubeSolves(and, new String[0], Integer.MAX_VALUE, true);
  }

  @Override
  public void refreshCaseKnowledge(List<String> clearedBefore) {
    CaseKnowledgeStore.backfillCleared(db, clearedBefore);
    CaseKnowledgeStore.rebuild(db);
  }

  /** In one transaction, so a run killed part way leaves every rep as it was, to be done again. */
  @Override
  public void refreshPllDrillReps() {
    String q = "SELECT " + DB.COL_DRILL_REP_DRILL_ID + ", " + DB.COL_DRILL_REP_POSITION
        + ", " + DB.COL_DRILL_REP_SCRAMBLE
        + ", " + DB.COL_DRILL_REP_MOVES + ", " + DB.COL_DRILL_REP_RECOGNITION
        + ", " + DB.COL_DRILL_REP_EXECUTION
        + " FROM " + DB.TABLE_DRILL_REP
        + " WHERE substr(" + DB.COL_DRILL_REP_CASE + ", 1, 4) = 'pll_'"
        + "   AND " + DB.COL_DRILL_REP_ABANDONED + " = 0";
    List<long[]> executions = new ArrayList<long[]>(); // {drill, position, execution}
    Cursor cursor = db.rawQuery(q, null);
    if (cursor != null) {
      for (cursor.moveToFirst(); !cursor.isAfterLast(); cursor.moveToNext()) {
        Long execution = PllFinalAuf.executionMs(cursor.getString(2), cursor.getString(3),
            cursor.getLong(4));
        if (execution != null && execution.longValue() < cursor.getLong(5)) {
          executions.add(new long[] { cursor.getLong(0), cursor.getLong(1), execution });
        }
      }
      cursor.close();
    }
    db.beginTransaction();
    try {
      for (long[] rep : executions) {
        ContentValues values = new ContentValues();
        values.put(DB.COL_DRILL_REP_EXECUTION, rep[2]);
        db.update(DB.TABLE_DRILL_REP, values, DB.COL_DRILL_REP_DRILL_ID + " = ? AND "
            + DB.COL_DRILL_REP_POSITION + " = ?",
            new String[] { String.valueOf(rep[0]), String.valueOf(rep[1]) });
      }
      db.setTransactionSuccessful();
    } finally {
      db.endTransaction();
    }
  }

  @Override
  public void recordCaseCleared(String caseCode, long atMs) {
    CaseKnowledgeStore.recordCleared(db, caseCode, atMs);
  }

  @Override
  public boolean isCaseLearned(String caseCode) {
    for (CaseKnowledge stepCase : CaseKnowledgeStore.read(db)) {
      if (stepCase.getCode().equals(caseCode)) {
        return stepCase.getStatus().isLearned();
      }
    }
    return false;
  }

  @Override
  public void recordCaseBotched(String caseCode, String verdict, String misreadAs,
      int solveTypeId, long atMs) {
    CaseKnowledgeStore.recordBotched(db, caseCode, verdict, misreadAs, solveTypeId, atMs);
  }

  /**
   * The most recent solves a cube recorded the moves of, optionally narrowed by {@code and}. The
   * moves a case was answered with are not stored anywhere on their own: they are part of the solve,
   * so the solves come up whole and the caller cuts them at their steps.
   *
   * <p>A blind solve type is left out here rather than by the caller, since it can never hold one of
   * these cases and would otherwise eat into the count of solves that can.
   *
   * <p><b>They come without their recorded steps.</b> What is wanted from them is the moves, and a
   * caller reading those reads the breakdown again from the scramble anyway; fetching the stored
   * steps would be a query per solve for something nothing here looks at.
   *
   * @param withGyro whether to load each solve's gyro track too, about 5 KB a solve
   */
  private List<SolveTime> smartcubeSolves(String and, String[] args, int solves,
      boolean withGyro) {
    StringBuilder q = new StringBuilder();
    q.append("SELECT h.").append(DB.COL_ID);
    q.append("     , h.").append(DB.COL_TIMEHISTORY_TIME);
    q.append("     , h.").append(DB.COL_TIMEHISTORY_TIMESTAMP);
    q.append("     , h.").append(DB.COL_TIMEHISTORY_SCRAMBLE);
    q.append("     , h.").append(DB.COL_TIMEHISTORY_PLUSTWO);
    q.append("     , h.").append(DB.COL_TIMEHISTORY_SMARTCUBE_MOVES);
    q.append("     , h.").append(DB.COL_TIMEHISTORY_SMARTCUBE_METHOD);
    q.append("     , h.").append(DB.COL_TIMEHISTORY_SMARTCUBE_STOPPED_STEP);
    q.append("     , t.").append(DB.COL_ID);
    q.append("     , t.").append(DB.COL_SOLVETYPE_NAME);
    q.append("     , t.").append(DB.COL_SOLVETYPE_BLIND);
    q.append("     , t.").append(DB.COL_SOLVETYPE_SCRAMBLE_TYPE);
    q.append("     , t.").append(DB.COL_SOLVETYPE_CUBETYPE_ID);
    q.append("     , t.").append(DB.COL_SOLVETYPE_METHOD);
    if (withGyro) {
      q.append("     , h.").append(DB.COL_TIMEHISTORY_SMARTCUBE_GYRO);
    }
    q.append("  FROM ").append(DB.TABLE_TIMEHISTORY).append(" h");
    q.append("  JOIN ").append(DB.TABLE_SOLVETYPE).append(" t");
    q.append("    ON t.").append(DB.COL_ID).append(" = h.").append(DB.COL_TIMEHISTORY_SOLVETYPE_ID);
    q.append(" WHERE h.").append(DB.COL_TIMEHISTORY_SMARTCUBE_MOVES).append(" IS NOT NULL");
    q.append("   AND h.").append(DB.COL_TIMEHISTORY_TIME).append(" > 0");
    q.append("   AND t.").append(DB.COL_SOLVETYPE_BLIND).append(" = 0");
    if (and != null) {
      q.append(and);
    }
    q.append(" ORDER BY h.").append(DB.COL_TIMEHISTORY_TIMESTAMP).append(" DESC");
    q.append(" LIMIT ").append(solves);

    List<SolveTime> history = new ArrayList<SolveTime>();
    Cursor cursor = db.rawQuery(q.toString(), args);
    if (cursor != null) {
      for (cursor.moveToFirst(); !cursor.isAfterLast(); cursor.moveToNext()) {
        SolveTime st = new SolveTime();
        st.setId(cursor.getInt(0));
        st.setTime(cursor.getInt(1));
        st.setTimestamp(cursor.getLong(2));
        st.setScramble(cursor.getString(3));
        st.setPlusTwo(cursor.getInt(4) == 1, false);
        st.setSmartcubeMoves(cursor.getString(5));
        st.setSmartcubeMethod(CubeMethod.fromCode(cursor.getString(6)));
        st.setSmartcubeStoppedStep(cursor.isNull(7) ? null : Integer.valueOf(cursor.getInt(7)));
        int cubeTypeId = cursor.getInt(12);
        SolveType solveType = new SolveType(cursor.getInt(8), cursor.getString(9),
            cursor.getInt(10) == 1, toScrambleType(CubeType.getCubeType(cubeTypeId),
            cursor.getString(11)), cubeTypeId);
        setMethodCode(solveType, cursor.getString(13));
        st.setSolveType(solveType);
        if (withGyro && !cursor.isNull(14)) {
          st.setSmartcubeGyroTrack(cursor.getString(14));
        }
        history.add(st);
      }
      cursor.close();
    }
    return history;
  }

  @Override
  public void saveCoachPlan(SolveType solveType, StoredCoachPlan plan) {
    ContentValues values = new ContentValues();
    values.put(DB.COL_COACH_PLAN_SOLVETYPE_ID, solveType.getId());
    values.put(DB.COL_COACH_PLAN_SOURCE, plan.getPlan().getSource().code());
    values.put(DB.COL_COACH_PLAN_TIMESTAMP, plan.getWrittenAt());
    values.put(DB.COL_COACH_PLAN_PLAN, plan.getPlan().toJson());
    values.put(DB.COL_COACH_PLAN_PAYLOAD, plan.getPayload().toJson());
    // A writer keeps one plan per solve type, so the new one replaces what it supersedes rather
    // than piling up beside it. The unique index is what makes that a replacement.
    db.insertWithOnConflict(DB.TABLE_COACH_PLAN, null, values, SQLiteDatabase.CONFLICT_REPLACE);
  }

  @Override
  public StoredCoachPlan getCoachPlan(SolveType solveType) {
    StringBuilder q = new StringBuilder();
    q.append("SELECT ").append(DB.COL_COACH_PLAN_PLAN);
    q.append("     , ").append(DB.COL_COACH_PLAN_PAYLOAD);
    q.append("     , ").append(DB.COL_COACH_PLAN_TIMESTAMP);
    q.append("  FROM ").append(DB.TABLE_COACH_PLAN);
    q.append(" WHERE ").append(DB.COL_COACH_PLAN_SOLVETYPE_ID).append(" = ?");
    // The server names its writer, heuristic or model, so the newest plan is the one to show.
    q.append(" ORDER BY ").append(DB.COL_COACH_PLAN_TIMESTAMP).append(" DESC LIMIT 1");
    Cursor cursor = db.rawQuery(q.toString(), new String[] { String.valueOf(solveType.getId()) });
    StoredCoachPlan stored = null;
    if (cursor != null) {
      if (cursor.moveToFirst()) {
        stored = parseCoachPlan(cursor.getString(0), cursor.getString(1), cursor.getLong(2));
      }
      cursor.close();
    }
    return stored;
  }

  @Override
  public String getCoachStream(SolveType solveType) {
    // Written only where none is, so two first reads racing still agree on one id.
    ContentValues values = new ContentValues();
    values.put(DB.COL_SOLVETYPE_COACH_STREAM, UUID.randomUUID().toString());
    String[] id = new String[] { String.valueOf(solveType.getId()) };
    db.update(DB.TABLE_SOLVETYPE, values,
        DB.COL_ID + " = ? AND " + DB.COL_SOLVETYPE_COACH_STREAM + " IS NULL", id);
    Cursor cursor = db.rawQuery("SELECT " + DB.COL_SOLVETYPE_COACH_STREAM
        + " FROM " + DB.TABLE_SOLVETYPE + " WHERE " + DB.COL_ID + " = ?", id);
    String stream = null;
    if (cursor != null) {
      if (cursor.moveToFirst()) {
        stream = cursor.getString(0);
      }
      cursor.close();
    }
    return stream;
  }

  /**
   * A stored plan this version is too old to read is no plan, not a crash: an app downgraded past
   * the version that wrote it would otherwise fail on the way into the screen.
   */
  private static StoredCoachPlan parseCoachPlan(String plan, String payload, long writtenAt) {
    try {
      return new StoredCoachPlan(CoachPlan.parse(plan), CoachPayload.parse(payload), writtenAt);
    } catch (IllegalArgumentException e) {
      return null;
    }
  }

  /** The puzzle in the vocabulary a drill spec speaks, never a name the user could have edited. */
  private static final String THREE_BY_THREE_PUZZLE = "3x3";

  /** The whole times of the window, one row each, so a junk solve can be told from a slow one. */
  private List<Long> getMethodSolveTimes(SolveType solveType, CubeMethod method, int lastSolves) {
    List<Long> times = new ArrayList<Long>();
    StringBuilder q = new StringBuilder();
    q.append("SELECT ").append(DB.COL_TIMEHISTORY_TIME);
    q.append("  FROM ").append(DB.TABLE_TIMEHISTORY);
    q.append(" WHERE ").append(DB.COL_TIMEHISTORY_SOLVETYPE_ID).append(" = ?");
    q.append("   AND ").append(DB.COL_TIMEHISTORY_TIME).append(" > 0");
    q.append("   AND ").append(DB.COL_TIMEHISTORY_SMARTCUBE_METHOD).append(" = ?");
    q.append(" ORDER BY ").append(DB.COL_TIMEHISTORY_TIMESTAMP).append(" DESC");
    q.append(" LIMIT ").append(Math.max(0, lastSolves));
    Cursor cursor = db.rawQuery(q.toString(),
        new String[] { String.valueOf(solveType.getId()), method.getCode() });
    if (cursor != null) {
      for (cursor.moveToFirst(); !cursor.isAfterLast(); cursor.moveToNext()) {
        times.add(Long.valueOf(cursor.getLong(0)));
      }
      cursor.close();
    }
    return times;
  }

  /**
   * Every step of the window's solves, unaggregated, filtered exactly as {@link #getMethodStatistics},
   * newest solve first.
   */
  private List<StepSample> getMethodStepSamples(SolveType solveType, CubeMethod method,
      int lastSolves) {
    String window = methodSolvesWindow(lastSolves);

    StringBuilder q = new StringBuilder();
    q.append("SELECT s.").append(DB.COL_SMARTCUBE_SOLVESTEP_NAME);
    q.append("     , s.").append(DB.COL_SMARTCUBE_SOLVESTEP_TIME);
    q.append("     , s.").append(DB.COL_SMARTCUBE_SOLVESTEP_RECOGNITION);
    q.append("     , s.").append(DB.COL_SMARTCUBE_SOLVESTEP_SUB_INDEX);
    q.append("     , s.").append(DB.COL_SMARTCUBE_SOLVESTEP_TIMEHISTORY_ID);
    q.append("     , s.").append(DB.COL_SMARTCUBE_SOLVESTEP_STEP_INDEX);
    q.append("     , s.").append(DB.COL_SMARTCUBE_SOLVESTEP_FINAL_AUF);
    q.append("  FROM ").append(DB.TABLE_SMARTCUBE_SOLVESTEP).append(" s");
    q.append("  JOIN (").append(window).append(") h");
    q.append("    ON h.").append(DB.COL_ID).append(" = s.").append(DB.COL_SMARTCUBE_SOLVESTEP_TIMEHISTORY_ID);
    q.append(" WHERE s.").append(DB.COL_SMARTCUBE_SOLVESTEP_SUB_INDEX).append(" IS NOT NULL");
    q.append("    OR h.").append(DB.COL_TIMEHISTORY_SMARTCUBE_STOPPED_STEP).append(" IS NULL");
    q.append("    OR h.").append(DB.COL_TIMEHISTORY_SMARTCUBE_STOPPED_STEP);
    q.append("    <> s.").append(DB.COL_SMARTCUBE_SOLVESTEP_STEP_INDEX);
    q.append(" ORDER BY h.").append(DB.COL_TIMEHISTORY_TIMESTAMP).append(" DESC");

    List<StepSample> samples = new ArrayList<StepSample>();
    Cursor cursor = db.rawQuery(q.toString(),
        new String[] { String.valueOf(solveType.getId()), method.getCode() });
    if (cursor != null) {
      for (cursor.moveToFirst(); !cursor.isAfterLast(); cursor.moveToNext()) {
        boolean part = !cursor.isNull(3); // its sub_index is where it came in its step
        samples.add(new StepSample(cursor.getString(0), cursor.getLong(1), cursor.getLong(2),
            part, cursor.getLong(4), part ? Integer.valueOf(cursor.getInt(3)) : null,
            Integer.valueOf(cursor.getInt(5)), cursor.getLong(6)));
      }
      cursor.close();
    }
    return samples;
  }

  /** Every rep of the drill window that measured its case, unaggregated, same exclusions as {@link #getDrillCaseStatistics}. */
  private List<StepSample> getDrillCaseSamples(int lastDrills) {
    String total = "(r." + DB.COL_DRILL_REP_RECOGNITION + " + r." + DB.COL_DRILL_REP_EXECUTION + ")";
    StringBuilder q = new StringBuilder();
    q.append("SELECT r.").append(DB.COL_DRILL_REP_CASE);
    q.append("     , ").append(total);
    q.append("     , r.").append(DB.COL_DRILL_REP_RECOGNITION);
    q.append("  FROM ").append(DB.TABLE_DRILL_REP).append(" r");
    q.append("  JOIN (").append(drilledDrillsWindow(lastDrills)).append(") d");
    q.append("    ON d.").append(DB.COL_ID).append(" = r.").append(DB.COL_DRILL_REP_DRILL_ID);
    q.append(" WHERE r.").append(DB.COL_DRILL_REP_ABANDONED).append(" = 0");
    q.append("   AND r.").append(DB.COL_DRILL_REP_REVEALED).append(" = 0");
    q.append("   AND r.").append(DB.COL_DRILL_REP_RESET_COUNT).append(" = 0");
    q.append("   AND r.").append(DB.COL_DRILL_REP_DELETED).append(" = 0");
    q.append("   AND r.").append(DB.COL_DRILL_REP_PRACTICE).append(" = 0");
    q.append("   AND ").append(coachCaseRep("r."));

    List<StepSample> samples = new ArrayList<StepSample>();
    Cursor cursor = db.rawQuery(q.toString(), null);
    if (cursor != null) {
      for (cursor.moveToFirst(); !cursor.isAfterLast(); cursor.moveToNext()) {
        samples.add(new StepSample(cursor.getString(0), cursor.getLong(1), cursor.getLong(2),
            false, 0)); // a rep stands on its own: there is no solve for its parts to belong to
      }
      cursor.close();
    }
    return samples;
  }

  /** How many drills the drill figures were read from, which is the window or all there is of it. */
  private int getDrilledDrillsCount(int lastDrills) {
    int count = 0;
    Cursor cursor = db.rawQuery("SELECT COUNT(*) FROM (" + drilledDrillsWindow(lastDrills) + ")",
        null);
    if (cursor != null) {
      if (cursor.moveToFirst()) {
        count = cursor.getInt(0);
      }
      cursor.close();
    }
    return count;
  }

  @Override
  public List<SolveTime> getSmartcubeSolves(SolveType solveType) {
    List<SolveTime> solveTimes = readSmartcubeSolves(DB.COL_TIMEHISTORY_SOLVETYPE_ID,
        String.valueOf(solveType.getId()));
    for (SolveTime st : solveTimes) {
      st.setSolveType(solveType);
    }
    return solveTimes;
  }

  @Override
  public List<SolveTime> getSmartcubeSolves(CubeMethod method) {
    List<SolveTime> solveTimes = readSmartcubeSolves(DB.COL_TIMEHISTORY_SMARTCUBE_METHOD,
        toMethodCode(method));
    for (SolveTime st : solveTimes) {
      st.setSmartcubeMethod(method);
    }
    return solveTimes;
  }

  /** The replayable solves whose given column holds the value, oldest first. */
  private List<SolveTime> readSmartcubeSolves(String column, String value) {
    StringBuilder q = new StringBuilder();
    q.append("SELECT ").append(DB.COL_ID);
    q.append("     , ").append(DB.COL_TIMEHISTORY_SCRAMBLE);
    q.append("     , ").append(DB.COL_TIMEHISTORY_SMARTCUBE_MOVES);
    q.append("  FROM ").append(DB.TABLE_TIMEHISTORY);
    q.append(" WHERE ").append(column).append(" = ?");
    q.append("   AND ").append(DB.COL_TIMEHISTORY_SMARTCUBE_MOVES).append(" IS NOT NULL");
    q.append(" ORDER BY ").append(DB.COL_TIMEHISTORY_TIMESTAMP);

    List<SolveTime> solveTimes = new ArrayList<SolveTime>();
    Cursor cursor = db.rawQuery(q.toString(), new String[] { value });
    if (cursor != null) {
      for (cursor.moveToFirst(); !cursor.isAfterLast(); cursor.moveToNext()) {
        SolveTime st = new SolveTime();
        st.setId(cursor.getInt(0));
        st.setScramble(cursor.getString(1));
        st.setSmartcubeMoves(cursor.getString(2));
        solveTimes.add(st);
      }
      cursor.close();
    }
    return solveTimes;
  }

  /**
   * All of them or none: the whole rewrite is one transaction, so a solve type's history is never
   * left half under one method and half under another, whatever interrupts it. A crash or a kill
   * part way through rolls the journal back and leaves what was there.
   *
   * <p><b>What the solver knows is read back once at the end rather than per solve.</b> Re-reading
   * one case is an aggregate over every occurrence of it, so doing it inside the loop is that
   * aggregate times every solve of the history, with the exclusive lock held and the progress
   * dialog already finished; and each status would be read from a history half rewritten, so a case
   * whose code the re-read changes would keep a stale row under the old one. After the commit it is
   * one pass over a settled history. The table is a cache, so a kill in the gap costs statuses that
   * the next occurrence of each case rewrites anyway.
   */
  @Override
  public void saveSmartcubeBreakdowns(List<SolveTime> solveTimes) {
    db.beginTransaction();
    try {
      for (SolveTime solveTime : solveTimes) {
        ContentValues values = new ContentValues();
        values.put(DB.COL_TIMEHISTORY_SMARTCUBE_METHOD, toMethodCode(solveTime.getSmartcubeMethod()));
        values.put(DB.COL_TIMEHISTORY_SMARTCUBE_STOPPED_STEP, solveTime.getSmartcubeStoppedStep());
        db.update(DB.TABLE_TIMEHISTORY, values, DB.COL_ID + " = ?",
            getStringArray(solveTime.getId()));
        db.delete(DB.TABLE_SMARTCUBE_SOLVESTEP, DB.COL_SMARTCUBE_SOLVESTEP_TIMEHISTORY_ID + " = ?",
            getStringArray(solveTime.getId()));
        // A solve read again is a solve whose cases may be read differently: the old reading goes.
        SolveReadingStore.forget(db, solveTime.getId());
        if (solveTime.getSmartcubeSteps() != null) {
          insertSmartcubeSteps(solveTime.getId(), solveTime.getSmartcubeSteps());
        }
      }
      db.setTransactionSuccessful();
    } finally {
      db.endTransaction();
    }
    CaseKnowledgeStore.rebuild(db);
  }

  public void updateSmartcubeMoves(SolveTime solveTime) {
    ContentValues values = new ContentValues();
    values.put(DB.COL_TIMEHISTORY_SMARTCUBE_MOVES, solveTime.getSmartcubeMoves());
    db.update(DB.TABLE_TIMEHISTORY, values, DB.COL_ID + " = ?",
        getStringArray(solveTime.getId()));
  }

  /** The last drills that hold a rep, so a run of cross drills does not shrink how far back the figures reach. */
  private static String drilledDrillsWindow(int lastDrills) {
    return "SELECT " + DB.COL_ID + " FROM " + DB.TABLE_DRILL
        + " WHERE EXISTS (SELECT 1 FROM " + DB.TABLE_DRILL_REP
        + "                WHERE " + DB.COL_DRILL_REP_DRILL_ID
        + "                    = " + DB.TABLE_DRILL + "." + DB.COL_ID
        + "                  AND " + DB.COL_DRILL_REP_DELETED + " = 0"
        + "                  AND " + DB.COL_DRILL_REP_PRACTICE + " = 0"
        + "                  AND " + coachCaseRep("") + ")"
        + " ORDER BY " + DB.COL_DRILL_TIMESTAMP + " DESC LIMIT " + Math.max(0, lastDrills);
  }

  /** How many solves the step tallies were read from, which is the window or all there is of it. */
  private int getMethodSolvesCount(SolveType solveType, CubeMethod method, int lastSolves) {
    int count = 0;
    StringBuilder q = new StringBuilder();
    q.append("SELECT COUNT(*) FROM ").append(DB.TABLE_TIMEHISTORY);
    q.append(" WHERE ").append(DB.COL_TIMEHISTORY_SOLVETYPE_ID).append(" = ?");
    q.append("   AND ").append(DB.COL_TIMEHISTORY_TIME).append(" > 0");
    q.append("   AND ").append(DB.COL_TIMEHISTORY_SMARTCUBE_METHOD).append(" = ?");
    Cursor cursor = db.rawQuery(q.toString(),
        new String[] { String.valueOf(solveType.getId()), method.getCode() });
    if (cursor != null) {
      if (cursor.moveToFirst()) {
        count = cursor.getInt(0);
      }
      cursor.close();
    }
    return Math.min(count, lastSolves);
  }

  /** The best time of a solve type other than the given solve's, null when it has no rival. */
  private Long getBestTimeExcluding(SolveTimeAverages sta) {
    Long best = null;
    StringBuilder q = new StringBuilder();
    q.append("SELECT MIN(").append(DB.COL_TIMEHISTORY_TIME).append(")");
    q.append(" FROM ").append(DB.TABLE_TIMEHISTORY);
    q.append(" WHERE ").append(DB.COL_TIMEHISTORY_SOLVETYPE_ID).append(" = ?");
    q.append("   AND ").append(DB.COL_TIMEHISTORY_TIME).append(" > 0");
    q.append("   AND ").append(DB.COL_ID).append(" <> ?");
    Cursor cursor = db.rawQuery(q.toString(),
        getStringArray(sta.getSolveType().getId(), sta.getId()));
    if (cursor != null) {
      if (cursor.moveToFirst()) {
        best = getCursorLong(cursor, 0);
      }
      cursor.close();
    }
    return best;
  }

  /**
   * Returns the detailed list of session times, and the total solves count.
   * The list of times will only be set if a new session was created for this solve type.
   * It will be null if no session was ever created for this solve type.
   * @param solveType the solve type
   * @param from from when to get the session details (inclusive)
   * @param to to when to get the session details (exclusive)
   * @return the session details
   */
  @Override
  public SessionDetails getSessionDetails(SolveType solveType, Long from, Long to) {
    SessionDetails sessionDetails = new SessionDetails();
    sessionDetails.setTotalSolvesCount(getHistorySolvesCount(solveType));
    long sessionStart = getSessionStart(solveType);
    sessionDetails.setSessionStart(sessionStart);
    if (sessionStart > 0) { // if a new session was created
      StringBuilder q = historySelect(false);
      q.append("   AND ").append(DB.COL_TIMEHISTORY_TIMESTAMP).append(" >= ?");
      if (to != null) {
        q.append("   AND ").append(DB.COL_TIMEHISTORY_TIMESTAMP).append(" < ?");
      }
      q.append(" ORDER BY ").append(DB.COL_TIMEHISTORY_TIMESTAMP).append(" DESC, ").append(DB.COL_ID).append(" DESC");
      long start = (from == null) ? sessionStart : from;
      String[] params = (to == null) ? getStringArray(solveType.getId(), start) : getStringArray(solveType.getId(), start, to);
      sessionDetails.setSolves(readHistoryTimes(solveType, q.toString(), params, false));
    }
    return sessionDetails;
  }

  /**
   * Returns the solves an average recorded on a solve was taken over: that solve and the ones before
   * it in its solve type, newest first, across sessions.
   * @param solveTime the solve the average is recorded on
   * @param count the size of the average
   * @return the details of those solves
   */
  @Override
  public SessionDetails getAverageDetails(SolveTime solveTime, int count) {
    SolveType solveType = solveTime.getSolveType();
    // Solves sharing a timestamp were averaged in the order they were saved, which is their id's.
    StringBuilder q = historySelect(false);
    q.append("   AND (").append(DB.COL_TIMEHISTORY_TIMESTAMP).append(" < ?");
    q.append("     OR (").append(DB.COL_TIMEHISTORY_TIMESTAMP).append(" = ? AND ").append(DB.COL_ID).append(" <= ?))");
    q.append(" ORDER BY ").append(DB.COL_TIMEHISTORY_TIMESTAMP).append(" DESC, ").append(DB.COL_ID).append(" DESC");
    q.append(" LIMIT ").append(count);
    SessionDetails details = new SessionDetails();
    details.setTotalSolvesCount(getHistorySolvesCount(solveType));
    details.setSolves(readHistoryTimes(solveType, q.toString(), getStringArray(solveType.getId(),
        solveTime.getTimestamp(), solveTime.getTimestamp(), solveTime.getId()), false));
    return details;
  }

  @Override
  public List<Long> getSessionStarts(SolveType solveType) {
    List<Long> sessionStarts = new ArrayList<Long>();
    StringBuilder q = new StringBuilder();
    q.append("SELECT ").append(DB.COL_SESSION_START);
    q.append(" FROM ").append(DB.TABLE_SESSION);
    q.append(" WHERE ").append(DB.COL_SESSION_SOLVETYPE_ID).append(" = ?");
    q.append(" ORDER BY ").append(DB.COL_SESSION_START).append(" DESC");
    Cursor cursor = db.rawQuery(q.toString(), getStringArray(solveType.getId()));
    if (cursor != null) {
      for (cursor.moveToFirst(); !cursor.isAfterLast(); cursor.moveToNext()) {
        sessionStarts.add(cursor.getLong(0));
      }
      cursor.close();
    }
    return sessionStarts;
  }

  /**
   * Returns the solves count, starting from session start if a session was created, or from start if no session exists
   * @param solveType the solve type
   * @return the solves count
   */
  @Override
  public int getSolvesCount(SolveType solveType) {
    int solvesCount = 0;
    long sessionStart = getSessionStart(solveType);
    StringBuilder q = new StringBuilder();
    q.append("SELECT COUNT(*)");
    q.append(" FROM ").append(DB.TABLE_TIMEHISTORY);
    q.append(" WHERE ").append(DB.COL_TIMEHISTORY_SOLVETYPE_ID).append(" = ?");
    q.append("   AND ").append(DB.COL_TIMEHISTORY_TIMESTAMP).append(" >= ?");
    Cursor cursor = db.rawQuery(q.toString(), getStringArray(solveType.getId(), sessionStart));
    if (cursor != null) {
      if (cursor.moveToFirst()) {
        solvesCount = cursor.getInt(0);
      }
      cursor.close();
    }
    return solvesCount;
  }

  @Override
  public List<ExportResult> getExportResults(List<Integer> solveTypeIds, int limit) {
    List<ExportResult> results = new ArrayList<ExportResult>();
    for (Integer id : solveTypeIds) {
      StringBuilder q = new StringBuilder();
      q.append("SELECT ").append(DB.TABLE_TIMEHISTORY).append(".").append(DB.COL_ID);
      q.append("     , ").append(DB.TABLE_CUBETYPE).append(".").append(DB.COL_ID);
      q.append("     , ").append(DB.TABLE_CUBETYPE).append(".").append(DB.COL_CUBETYPE_NAME);
      q.append("     , ").append(DB.TABLE_SOLVETYPE).append(".").append(DB.COL_ID);
      q.append("     , ").append(DB.TABLE_SOLVETYPE).append(".").append(DB.COL_SOLVETYPE_NAME);
      q.append("     , ").append(DB.TABLE_TIMEHISTORY).append(".").append(DB.COL_TIMEHISTORY_TIME);
      q.append("     , ").append(DB.TABLE_TIMEHISTORY).append(".").append(DB.COL_TIMEHISTORY_TIMESTAMP);
      q.append("     , ").append(DB.TABLE_TIMEHISTORY).append(".").append(DB.COL_TIMEHISTORY_PLUSTWO);
      q.append("     , ").append(DB.TABLE_SOLVETYPE).append(".").append(DB.COL_SOLVETYPE_BLIND);
      q.append("     , ").append(DB.TABLE_SOLVETYPE).append(".").append(DB.COL_SOLVETYPE_SCRAMBLE_TYPE);
      q.append("     , ").append(DB.TABLE_TIMEHISTORY).append(".").append(DB.COL_TIMEHISTORY_SCRAMBLE);
      q.append("     , ").append(DB.TABLE_TIMEHISTORY).append(".").append(DB.COL_TIMEHISTORY_COMMENT);
      // No smart-cube column is selected: the CSV stopped carrying them, and the moves and the gyro
      // track are kilobytes a row over the whole history.
      q.append("     , ").append(DB.TABLE_TIMEHISTORY).append(".").append(DB.COL_TIMEHISTORY_TIME_BEFORE_DNF);
      q.append(" FROM ").append(DB.TABLE_TIMEHISTORY);
      q.append(" JOIN ").append(DB.TABLE_SOLVETYPE);
      q.append("   ON ").append(DB.COL_TIMEHISTORY_SOLVETYPE_ID);
      q.append("    = ").append(DB.TABLE_SOLVETYPE).append(".").append(DB.COL_ID);
      q.append(" JOIN ").append(DB.TABLE_CUBETYPE);
      q.append("   ON ").append(DB.COL_SOLVETYPE_CUBETYPE_ID);
      q.append("    = ").append(DB.TABLE_CUBETYPE).append(".").append(DB.COL_ID);
      q.append(" WHERE ").append(DB.COL_TIMEHISTORY_SOLVETYPE_ID).append(" = ?");
      q.append(" ORDER BY ").append(DB.COL_TIMEHISTORY_TIMESTAMP).append(" DESC");
      String[] params = getStringArray(id);
      if (limit > 0) {
        q.append(" LIMIT ?");
        params = getStringArray(id, limit);
      }
      List<ExportResult> curResults = new ArrayList<ExportResult>();
      Cursor cursor = db.rawQuery(q.toString(), params);
      if (cursor != null) {
        for (cursor.moveToFirst(); !cursor.isAfterLast(); cursor.moveToNext()) {
          int cubeTypeId = cursor.getInt(1);
          ExportResult result = new ExportResult(cursor.getInt(0), cubeTypeId, cursor.getString(2), cursor.getInt(3),
              cursor.getString(4), cursor.getLong(5), cursor.getLong(6), (cursor.getInt(7) == 1), (cursor.getInt(8) == 1),
              cursor.getString(9), cursor.getString(10), cursor.getString(11));
          result.setTimeBeforeDnf(getCursorLong(cursor, 12));
          curResults.add(result);
        }
        cursor.close();
      }
      List<SolveTypeStep> steps = getSolveTypeSteps(id);
      if (steps.size() > 0) { // if solve type has steps
        String[] stepsNames = new String[steps.size()];
        for (int i = 0; i < steps.size(); i++) {
          stepsNames[i] = steps.get(i).getName();
        }
        for (ExportResult r : curResults) {
          r.setStepsNames(stepsNames);
          r.setStepsTimes(getSolveTimeSteps(r.getSolveTimeId()).toArray(new Long[0]));
        }
      }
      results.addAll(curResults);
    }

    return results;
  }

  /**
   * The solve's gyro track, or null where it has none — every solve recorded before the track was
   * kept, every cube with no gyro, and every solve no cube drove. Fetched on its own rather than
   * with the solve: it is about a kilobyte, and only the solve being looked at ever wants it.
   */
  public String getGyroTrack(int solveTimeId) {
    Cursor cursor = db.rawQuery("SELECT " + DB.COL_TIMEHISTORY_SMARTCUBE_GYRO
        + " FROM " + DB.TABLE_TIMEHISTORY
        + " WHERE " + DB.COL_ID + " = ?", getStringArray(solveTimeId));
    String track = null;
    if (cursor != null) {
      if (cursor.moveToFirst()) {
        track = cursor.getString(0);
      }
      cursor.close();
    }
    return track;
  }

  /** The cube that recorded the solve, or null where it is not known. Only a report asks for it. */
  public String getSmartcubeCube(int solveTimeId) {
    Cursor cursor = db.rawQuery("SELECT " + DB.COL_TIMEHISTORY_SMARTCUBE_CUBE
        + " FROM " + DB.TABLE_TIMEHISTORY
        + " WHERE " + DB.COL_ID + " = ?", getStringArray(solveTimeId));
    String cube = null;
    if (cursor != null) {
      if (cursor.moveToFirst()) {
        cube = cursor.getString(0);
      }
      cursor.close();
    }
    return cube;
  }

  public SolveTime getSolveTime(int solveTimeId) {
    StringBuilder q = new StringBuilder();
    q.append("SELECT ").append(DB.TABLE_TIMEHISTORY).append(".").append(DB.COL_ID);
    q.append("     , ").append(DB.TABLE_TIMEHISTORY).append(".").append(DB.COL_TIMEHISTORY_TIME);
    q.append("     , ").append(DB.TABLE_TIMEHISTORY).append(".").append(DB.COL_TIMEHISTORY_TIMESTAMP);
    q.append("     , ").append(DB.TABLE_TIMEHISTORY).append(".").append(DB.COL_TIMEHISTORY_SCRAMBLE);
    q.append("     , ").append(DB.TABLE_TIMEHISTORY).append(".").append(DB.COL_TIMEHISTORY_COMMENT);
    q.append("     , ").append(DB.TABLE_TIMEHISTORY).append(".").append(DB.COL_TIMEHISTORY_PLUSTWO);
    q.append("     , ").append(DB.TABLE_TIMEHISTORY).append(".").append(DB.COL_TIMEHISTORY_PB);
    q.append("     , ").append(DB.TABLE_SOLVETYPE).append(".").append(DB.COL_ID);
    q.append("     , ").append(DB.TABLE_SOLVETYPE).append(".").append(DB.COL_SOLVETYPE_NAME);
    q.append("     , ").append(DB.TABLE_SOLVETYPE).append(".").append(DB.COL_SOLVETYPE_BLIND);
    q.append("     , ").append(DB.TABLE_SOLVETYPE).append(".").append(DB.COL_SOLVETYPE_SCRAMBLE_TYPE);
    q.append("     , ").append(DB.TABLE_SOLVETYPE).append(".").append(DB.COL_SOLVETYPE_CUBETYPE_ID);
    q.append("     , ").append(DB.TABLE_TIMEHISTORY).append(".").append(DB.COL_TIMEHISTORY_TIME_BEFORE_DNF);
    q.append(" FROM ").append(DB.TABLE_TIMEHISTORY);
    q.append(" JOIN ").append(DB.TABLE_SOLVETYPE);
    q.append("   ON ").append(DB.TABLE_TIMEHISTORY).append(".").append(DB.COL_TIMEHISTORY_SOLVETYPE_ID);
    q.append("    = ").append(DB.TABLE_SOLVETYPE).append(".").append(DB.COL_ID);
    q.append(" WHERE ").append(DB.TABLE_TIMEHISTORY).append(".").append(DB.COL_ID).append(" = ?");
    Cursor cursor = db.rawQuery(q.toString(), getStringArray(solveTimeId));
    SolveTime st = null;
    if (cursor != null) {
      if (cursor.moveToFirst()) {
        st = new SolveTime();
        st.setId(cursor.getInt(0));
        st.setTime(cursor.getInt(1));
        st.setTimestamp(cursor.getLong(2));
        st.setScramble(cursor.getString(3));
        st.setComment(cursor.getString(4));
        st.setPlusTwo(cursor.getInt(5) == 1, false);
        st.setPb(cursor.getInt(6) == 1);
        st.setTimeBeforeDnf(getCursorLong(cursor, 12));

        int cubeTypeId = cursor.getInt(11);
        CubeType cubeType = CubeType.getCubeType(cubeTypeId);
        st.setSolveType(new SolveType(cursor.getInt(7), cursor.getString(8), (cursor.getInt(9) == 1), toScrambleType(cubeType, cursor.getString(10)), cubeTypeId));
      }
      cursor.close();
    }
    return st;
  }

  public List<FrequencyData> getFrequencyData(SolveType solveType, Long from) {
    List<FrequencyData> frequencyData = new ArrayList<FrequencyData>();
    List<SolveTime> solveTimes = getHistory(solveType, from).getSolveTimes();
    if (solveTimes.isEmpty()) {
      return frequencyData;
    }
    long dayDuration = 24 * 60 * 60 * 1000;
    long dayStart = getDayStart((from == null || from == 0) ? solveTimes.get(solveTimes.size() - 1).getTimestamp() : from);
    long nextDayStart = dayStart + dayDuration;
    long currentTime = System.currentTimeMillis();
    while (dayStart < currentTime) {
      int solvesCount = 0;
      for (SolveTime solveTime : solveTimes) {
        long ts = solveTime.getTimestamp();
        if (ts >= dayStart && ts < nextDayStart) {
          solvesCount++;
        }
      }
      frequencyData.add(new FrequencyData(solvesCount, dayStart));

      dayStart = nextDayStart;
      nextDayStart = dayStart + dayDuration;
    }
    return frequencyData;
  }

  public Map<CubeType, List<ScrambleType>> getAllUsedScrambleTypes() {
    StringBuilder q = new StringBuilder();
    q.append("SELECT ").append(DB.TABLE_SOLVETYPE).append(".").append(DB.COL_ID);
    q.append("     , ").append(DB.TABLE_SOLVETYPE).append(".").append(DB.COL_SOLVETYPE_SCRAMBLE_TYPE);
    q.append("     , ").append(DB.TABLE_SOLVETYPE).append(".").append(DB.COL_SOLVETYPE_CUBETYPE_ID);
    q.append(" FROM ").append(DB.TABLE_SOLVETYPE);
    Cursor cursor = db.rawQuery(q.toString(), null);
    Map<CubeType, List<ScrambleType>> scrambleTypes = new HashMap<>();
    if (cursor != null) {
      for (cursor.moveToFirst(); !cursor.isAfterLast(); cursor.moveToNext()) {
        String scrambleTypeStr = cursor.getString(1);
        CubeType cubeType = CubeType.getCubeType(cursor.getInt(2));
        ScrambleType scrambleType = toScrambleType(cubeType, scrambleTypeStr);
        if (scrambleType != null && !scrambleType.isDefault()) {
          List<ScrambleType> cubeScrambleTypes = scrambleTypes.get(cubeType);
          if (cubeScrambleTypes == null) {
            cubeScrambleTypes = new ArrayList<>();
            scrambleTypes.put(cubeType, cubeScrambleTypes);
          }
          cubeScrambleTypes.add(scrambleType);
        }
      }
      cursor.close();
    }
    return scrambleTypes;
  }

  private long getDayStart(long ts) {
    Calendar cal = Calendar.getInstance(TimeZone.getDefault());
    cal.setTimeInMillis(ts);
    cal.set(Calendar.HOUR_OF_DAY, 0);
    cal.set(Calendar.MINUTE, 0);
    cal.set(Calendar.SECOND, 0);
    cal.set(Calendar.MILLISECOND, 0);
    return cal.getTimeInMillis();
  }

  private void recalculateAverages(long timestamp, SolveType solveType) { // TODO see if can improve (very slow, makes updating 100 times take from 1.2s (when method disabled) to 36s!) (see ServiceProviderTest.testDBPerfs())
    List<CachedTime> timesBefore = getTimesAroundTs(timestamp, solveType, true);
    List<CachedTime> timesAfter = getTimesAroundTs(timestamp, solveType, false);

    for (int i = timesAfter.size() - 1; i >= 0; i--) { // newest time is in pos 0
      CachedTime ct = timesAfter.get(i);
      List<Long> times = new ArrayList<Long>();
      for (int j = i; j < timesAfter.size() && times.size() < MAX_AVERAGE_COUNT; j++) {
        times.add(timesAfter.get(j).getTime());
      }
      for (int j = 0; j < timesBefore.size() && times.size() < MAX_AVERAGE_COUNT; j++) {
        times.add(timesBefore.get(j).getTime());
      }
      TimesStatistics session = new TimesStatistics(times);

      ContentValues values = new ContentValues();
      if (solveType.isBlind()) {
        values.put(DB.COL_TIMEHISTORY_AVG5, session.getMeanOf(3));
      } else {
        values.put(DB.COL_TIMEHISTORY_AVG5, session.getAverageOf(5));
      }
      values.put(DB.COL_TIMEHISTORY_AVG12, session.getAverageOf(12));
      values.put(DB.COL_TIMEHISTORY_AVG50, session.getAverageOf(50));
      values.put(DB.COL_TIMEHISTORY_AVG100, session.getAverageOf(100));

      db.update(DB.TABLE_TIMEHISTORY, values, DB.COL_ID + " = ?", getStringArray(ct.getSolveId()));
    }
    AverageRecordsStore.update(db, solveType.getId(), timestamp);
  }

  private List<CachedTime> getTimesAroundTs(long timestamp, SolveType solveType, boolean before) {
    List<CachedTime> times = new ArrayList<CachedTime>();
    StringBuilder q = new StringBuilder();
    q.append("SELECT ").append(DB.COL_ID);
    q.append("     , ").append(DB.COL_TIMEHISTORY_TIME);
    q.append("     , ").append(DB.COL_TIMEHISTORY_TIMESTAMP);
    q.append(" FROM ").append(DB.TABLE_TIMEHISTORY);
    q.append(" WHERE ").append(DB.COL_TIMEHISTORY_SOLVETYPE_ID).append(" = ?");
    if (before) {
      q.append("   AND ").append(DB.COL_TIMEHISTORY_TIMESTAMP).append(" < ?");
    } else {
      q.append("   AND ").append(DB.COL_TIMEHISTORY_TIMESTAMP).append(" >= ?");
    }
    q.append(" ORDER BY ").append(DB.COL_TIMEHISTORY_TIMESTAMP).append(" DESC");
    if (before) { // only limit if searching before ts (otherwise it would not return the times right after ts if there are more times than MAX)
      q.append(" LIMIT ").append(MAX_AVERAGE_COUNT);
    }
    Cursor cursor = db.rawQuery(q.toString(), getStringArray(solveType.getId(), timestamp));
    if (cursor != null) {
      for (cursor.moveToFirst(); !cursor.isAfterLast(); cursor.moveToNext()) {
        times.add(new CachedTime(cursor.getInt(0), cursor.getLong(1), cursor.getLong(2)));
      }
      cursor.close();
    }
    return times;
  }

  private void syncCaches(SolveType solveType) {
    if (solveType == null) {
      return;
    }
    if (cachedSolveTimes == null || currentSolveType == null || solveType.getId() != currentSolveType.getId()) {
      currentSolveType = solveType;
      loadSolveTimes(solveType.getId());
      loadBestAverages(solveType.getId());
      loadLifetimeBest(solveType.getId());
    }
  }

  private List<CachedTime> loadSolveTimes(int solveTypeId) {
    synchronized (cacheSyncHelper) {
      cachedSolveTimes = new ArrayList<CachedTime>();
      StringBuilder q = new StringBuilder();
      q.append("SELECT ").append(DB.COL_ID).append(", ").append(DB.COL_TIMEHISTORY_TIME).append(", ").append(DB.COL_TIMEHISTORY_TIMESTAMP);
      q.append(" FROM ").append(DB.TABLE_TIMEHISTORY);
      q.append(" WHERE ").append(DB.COL_TIMEHISTORY_SOLVETYPE_ID).append(" = ?");
      q.append(" ORDER BY ").append(DB.COL_TIMEHISTORY_TIMESTAMP).append(" DESC");
      q.append(" LIMIT ").append(CACHE_MAX_SIZE);
      Cursor cursor = db.rawQuery(q.toString(), getStringArray(solveTypeId));
      if (cursor != null) {
        for (cursor.moveToFirst(); !cursor.isAfterLast(); cursor.moveToNext()) {
          cachedSolveTimes.add(new CachedTime(cursor.getInt(0), cursor.getLong(1), cursor.getLong(2)));
        }
        cursor.close();
      }
      return cachedSolveTimes;
    }
  }

  private Map<Integer, Long> loadBestAverages(int solveTypeId) {
    cachedBestAverages = new HashMap<Integer, Long>();
    Map<String, Integer> colToAvgMapping = new HashMap<String, Integer>();
    colToAvgMapping.put(DB.COL_TIMEHISTORY_AVG5, 5);
    colToAvgMapping.put(DB.COL_TIMEHISTORY_AVG12, 12);
    colToAvgMapping.put(DB.COL_TIMEHISTORY_AVG50, 50);
    colToAvgMapping.put(DB.COL_TIMEHISTORY_AVG100, 100);

    for (Entry<String, Integer> p : colToAvgMapping.entrySet()) {
      String colName = p.getKey();
      StringBuilder q = new StringBuilder();
      q.append("SELECT MIN(").append(colName).append(")");
      q.append(" FROM ").append(DB.TABLE_TIMEHISTORY);
      q.append(" WHERE ").append(DB.COL_TIMEHISTORY_SOLVETYPE_ID).append(" = ?");
      q.append("   AND ").append(colName).append(" > 0");
      Cursor cursor = db.rawQuery(q.toString(), getStringArray(solveTypeId));
      if (cursor != null) {
        if (cursor.moveToFirst()) {
          cachedBestAverages.put(p.getValue(), getCursorLong(cursor, 0));
        }
        cursor.close();
      }
    }
    return cachedBestAverages;
  }

  private Long loadLifetimeBest(int solveTypeId) {
    cachedLifetimeBest = -2l; // N/A
    StringBuilder q = new StringBuilder();
    q.append("SELECT MIN(").append(DB.COL_TIMEHISTORY_TIME).append(")");
    q.append(" FROM ").append(DB.TABLE_TIMEHISTORY);
    q.append(" WHERE ").append(DB.COL_TIMEHISTORY_SOLVETYPE_ID).append(" = ?");
    q.append("   AND ").append(DB.COL_TIMEHISTORY_TIME).append(" > 0");
    Cursor cursor = db.rawQuery(q.toString(), getStringArray(solveTypeId));
    if (cursor != null) {
      if (cursor.moveToFirst()) {
        cachedLifetimeBest = getCursorLong(cursor, 0);
      }
      cursor.close();
    }
    return cachedLifetimeBest;
  }

  /**
   * Returns the last averages of successes (non-DNF) for the current solve type.
   * Averages are returned in an array sorted in the same order than the parameters.
   * @param avgsToGet the averages to retrieve, sorted from small to big
   * @return the averages
   */
  private Long[] getSuccessAverages(int[] avgsToGet) {
    if (avgsToGet.length == 0) {
      return new Long[0];
    }
    int maxAvg = avgsToGet[avgsToGet.length - 1];
    Long[] averages = new Long[avgsToGet.length];
    List<Long> times = new ArrayList<Long>(maxAvg);
    StringBuilder q = new StringBuilder();
    q.append("SELECT ").append(DB.COL_TIMEHISTORY_TIME);
    q.append(" FROM ").append(DB.TABLE_TIMEHISTORY);
    q.append(" WHERE ").append(DB.COL_TIMEHISTORY_SOLVETYPE_ID).append(" = ?");
    q.append("   AND ").append(DB.COL_TIMEHISTORY_TIME).append(" > 0");
    q.append(" ORDER BY ").append(DB.COL_TIMEHISTORY_TIMESTAMP).append(" DESC");
    q.append(" LIMIT ?");
    Cursor cursor = db.rawQuery(q.toString(), getStringArray(currentSolveType.getId(), maxAvg));
    if (cursor != null) {
      for (cursor.moveToFirst(); !cursor.isAfterLast(); cursor.moveToNext()) {
        times.add(cursor.getLong(0));
      }
      cursor.close();
    }
    TimesStatistics session = new TimesStatistics(times);
    for (int i = 0; i < avgsToGet.length; i++) {
      long avg = session.getAverageOf(avgsToGet[i]);
      averages[i] = (avg < 0) ? null : avg; // so that N/A (-2) is null
    }
    return averages;
  }

  private void clearCaches() {
    cachedSolveTimes = null;
    cachedBestAverages = new HashMap<Integer, Long>();
    cachedLifetimeBest = -2l;
  }

  /**
   * Calculate the last average based on the cached time.
   * The last average is the average of solve times, starting from the most recent time.
   * @param n number of solve times for which to retrieve the average
   * @return the last average
   */
  private Long getLastAvg(int n) {
    long avg = new TimesStatistics(getCachedTimes(n)).getAverageOf(n);
    return (avg == -2) ? null : avg;
  }

  /**
   * Calculates the last mean (not rolling average) based on the cached times.
   * @param n number of solve times for which to retrieve the mean
   * @return the mean of n
   */
  private Long getLastMean(int n) {
    long mean = new TimesStatistics(getCachedTimes(n)).getMeanOf(n);
    return (mean == -2) ? null : mean;
  }

  /**
   * Calculates the last mean (not rolling average) based on the cached times, only counting non DNF times.
   * @param n number of solve times for which to retrieve the mean
   * @param calculateAll if true, returns the mean even if the number of solves did not reach n
   * @return the mean of n
   */
  private Long getLastSuccessMean(int n, boolean calculateAll) {
    long mean = new TimesStatistics(getCachedTimes(n)).getSuccessMeanOf(n, calculateAll);
    return (mean == -2) ? null : mean;
  }

  /**
   * Calculate the accuracy (success rate) based on the cached times (used for blind mode).
   * @param n number of solve times for which to retrieve the accuracy
   * @param calculateAll if true, returns the accuracy even if the number of solves did not reach n
   * @return the last accuracy, from 0 to 100
   */
  private Integer getLastAccuracy(int n, boolean calculateAll) {
    int accuracy = new TimesStatistics(getCachedTimes(n)).getAccuracy(n, calculateAll);
    return (accuracy == -2) ? null : accuracy;
  }

  protected Long getCursorLong(Cursor cursor, int ind) {
    if (cursor == null) {
      return null;
    }
    if (cursor.isNull(ind)) {
      return null;
    } else {
      return cursor.getLong(ind);
    }
  }

  private String[] getStringArray(long... values) {
    String[] ret = new String[values.length];
    for (int i = 0; i < values.length; i++) {
      ret[i] = String.valueOf(values[i]);
    }
    return ret;
  }

  private List<Long> getCachedTimes(int max) {
    List<Long> times = new ArrayList<Long>();
    synchronized (cacheSyncHelper) {
      for (int i = 0; i < cachedSolveTimes.size() && i < max; i++) {
        times.add(cachedSolveTimes.get(i).getTime());
      }
    }
    return times;
  }

  private ScrambleType toScrambleType(CubeType cubeType, String scrambleTypeStr) {
    return cubeType.getScrambleTypeFromString(scrambleTypeStr);
  }

  boolean fakeTimesInserted = false;
  // Method used to insert times quickly (to make screenshots with times without creating them manually)
  private void insertTestTimes(int count, int min, int max, SolveType solveType) {
    if (!fakeTimesInserted) {
      long tsStart = System.currentTimeMillis() - 30000 * count;
      Random r = new Random();
      for (int i = 0; i < count; i++) {
        long time = min + r.nextInt(max - min);
//        int dnfPct = (i < 50 ? 35 : i < 100 ? 30 : i < 140 ? 26 : 22);
//        if (r.nextInt(100) < dnfPct) {
//          time = -1;
//        }
        SolveTime solveTime = new SolveTime();
        solveTime.setSolveType(solveType);
        solveTime.setScramble("U2 R2 L2");
        solveTime.setTime(time);
        solveTime.setTimestamp(tsStart + (i * 30000));
        saveTime(solveTime);
      }
      fakeTimesInserted = true;
    }
  }

  class CachedTime {
    private int solveId;
    private long time;
    private long timestamp;

    public CachedTime(SolveTime solveTime) {
      this.solveId = solveTime.getId();
      this.time = solveTime.getTime();
      this.timestamp = solveTime.getTimestamp();
    }

    public CachedTime(int solveId, long time, long timestamp) {
      this.solveId = solveId;
      this.time = time;
      this.timestamp = timestamp;
    }

    public int getSolveId() {
      return solveId;
    }

    public void setSolveId(int solveId) {
      this.solveId = solveId;
    }

    public long getTime() {
      return time;
    }

    public void setTime(long time) {
      this.time = time;
    }

    public long getTimestamp() {
      return timestamp;
    }
  }

}
