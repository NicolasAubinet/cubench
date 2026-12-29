package com.cube.nanotimer.services;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.After;
import org.junit.Before;
import com.cube.nanotimer.coach.CoachPayload;
import com.cube.nanotimer.coach.CoachPayloadBuilder;
import com.cube.nanotimer.coach.CoachPlan;
import com.cube.nanotimer.coach.Evidence;
import com.cube.nanotimer.coach.FocusArea;
import com.cube.nanotimer.coach.PairExecution;
import com.cube.nanotimer.coach.PlanSchedule;
import com.cube.nanotimer.coach.StepTurning;
import com.cube.nanotimer.coach.StoredCoachPlan;
import com.cube.nanotimer.drill.DrillSpec;
import com.cube.nanotimer.session.CaseKnowledge;
import com.cube.nanotimer.session.CoachDay;
import com.cube.nanotimer.session.MethodStatistics;
import com.cube.nanotimer.vo.StepSummary;
import com.cube.nanotimer.vo.CubeMethod;
import com.cube.nanotimer.vo.CubeType;
import com.cube.nanotimer.vo.FrequencyData;
import com.cube.nanotimer.vo.SolveStep;
import com.cube.nanotimer.vo.SolveAverages;
import com.cube.nanotimer.vo.SolveHistory;
import com.cube.nanotimer.vo.SolveTime;
import com.cube.nanotimer.vo.SolveTimeAverages;
import com.cube.nanotimer.vo.SolveType;
import com.cube.nanotimer.vo.StepStats;
import com.cube.nanotimer.vo.TimesSort;
import com.cube.nanotimer.services.db.CaseKnowledgeStore;
import com.cube.nanotimer.services.db.DB;
import com.cube.nanotimer.services.db.DBUpgradeScripts;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.cube.nanotimer.vo.drill.DrillCaseAttempt;
import com.cube.nanotimer.vo.drill.DrillCaseRep;
import com.cube.nanotimer.vo.drill.DrillCaseStats;
import com.cube.nanotimer.vo.drill.DrillCrossRep;
import com.cube.nanotimer.vo.drill.DrillEnd;
import com.cube.nanotimer.vo.drill.DrillRecord;
import junit.framework.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.TimeZone;

@RunWith(AndroidJUnit4.class)
public class ServiceProviderTest {

  private ServiceProviderImpl provider;
  private ServiceImpl service;

  private static final String SCRAMBLE = "F B R L U D";
  private CubeType cubeType1;
  private SolveType solveType1;
  private SolveType solveType2;
  private SolveType solveTypeSteps;
  private SolveType solveTypeBlind;
  private int timeCpt = 0;

  @Before
  public void setUp() throws Exception {
    service = ServiceImpl.getInstance(ApplicationProvider.getApplicationContext(), "testDB");
    provider = new ServiceProviderImpl(service.getWritableDatabase());

    List<CubeType> cubeTypes = provider.getCubeTypes(true);
    for (CubeType ct : cubeTypes) {
      if ("3x3x3".equals(ct.getName())) {
        cubeType1 = ct;
        List<SolveType> solveTypes = provider.getSolveTypes(ct);
        solveType1 = solveTypes.get(0);
        solveType2 = solveTypes.get(1);
        for (SolveType st : solveTypes) {
          if ("CFOP steps".equals(st.getName())) {
            solveTypeSteps = st;
          } else if ("BLD".equals(st.getName())) {
            solveTypeBlind = st;
          }
        }
      }
    }
    if (solveTypeBlind == null) {
      provider.addSolveType(new SolveType("BLD", true, null, cubeType1.getId()));
      for (SolveType st : provider.getSolveTypes(cubeType1)) {
        if ("BLD".equals(st.getName())) {
          solveTypeBlind = st;
        }
      }
    }
  }

  @After
  public void tearDown() throws Exception {
    provider.deleteHistory();
    deleteDrills();
  }

  @Test
  public void testBasicAverage() {
    provider.deleteHistory();
    SolveAverages averages = provider.getSolveAverages(solveType1);
    assertAvgEquals(null, null, null, null, null, null, null, null, null, null, averages);
    saveTime(600);
    saveTime(3000);
    saveTime(2000);
    averages = saveTime(2000);
    assertAvgEquals(null, null, null, null, 1900, null, null, null, null, 600, averages);
    averages = saveTime(2000);
    assertAvgEquals(2000, null, null, null, 1920, 2000, null, null, null, 600, averages);
    averages = saveTime(21000);
    assertAvgEquals(2333, null, null, null, 5100, 2000, null, null, null, 600, averages);
    saveTimes(2000, 11);
    averages = saveTime(14);
    assertAvgEquals(2000, 2000, null, null, 2923 /*52614/18*/, 2000, 2000, null, null, 14, averages);
    averages = saveTime(3000);
    assertAvgEquals(2000, 2000, null, null, 2927 /*55614/19*/, 2000, 2000, null, null, 14, averages);
    averages = saveTime(-1); // DNF
    assertAvgEquals(2333, 2100, null, null, 2927 /*55614/19*/, 2000, 2000, null, null, 14, averages);
    averages = saveTime(1000, solveType2);
    assertAvgEquals(null, null, null, null, 1000, null, null, null, null, 1000, averages);
    averages = saveTime(2000);
    assertAvgEquals(2333, 2100, null, null, 2880 /*57614/20*/, 2000, 2000, null, null, 14, averages);
    averages = saveTime(10);
    assertAvgEquals(1671, 1901, null, null, 2744 /*57624/21*/, 1671, 1901, null, null, 10, averages);

    averages = provider.getSolveAverages(solveType1);
    assertAvgEquals(1671, 1901, null, null, 2744 /*57624/21*/, 1671, 1901, null, null, 10, averages);

    averages = saveTime(10, solveType2);
    assertAvgEquals(null, null, null, null, 505, null, null, null, null, 10, averages);
    averages = saveTime(-1); // DNF
    assertAvgEquals(-1, -1, null, null, 2744 /*57624/21*/, 1671, 1901, null, null, 10, averages);

    averages = provider.getSolveAverages(solveType2);
    assertAvgEquals(null, null, null, null, 505, null, null, null, null, 10, averages);
  }

  @Test
  public void testTimeDeletion() {
    provider.deleteHistory();
    SolveAverages averages = saveTimes(1000, 4);
    assertAvgEquals(null, null, null, null, 1000, null, null, null, null, 1000, averages); // 1000(x4)
    averages = saveTime(1000);
    assertAvgEquals(1000, null, null, null, 1000, 1000, null, null, null, 1000, averages); // 1000(x5)
    averages = provider.deleteTime(getFirstTime());
    assertAvgEquals(null, null, null, null, 1000, null, null, null, null, 1000, averages); // 1000(x4)
    saveTime(1000);
    averages = saveTime(500);
    assertAvgEquals(1000, null, null, null, 916, 1000, null, null, null, 500, averages); // 1000(x5), 500(x1)
    averages = provider.deleteTime(getLastTime());
    assertAvgEquals(1000, null, null, null, 1000, 1000, null, null, null, 1000, averages); // 1000(x5)
    averages = provider.deleteTime(getLastTime());
    assertAvgEquals(null, null, null, null, 1000, null, null, null, null, 1000, averages); // 1000(x4)
    averages = saveTime(1000);
    assertAvgEquals(1000, null, null, null, 1000, 1000, null, null, null, 1000, averages); // 1000(x5)
    averages = saveTimes(300, 6);
    assertAvgEquals(300, null, null, null, 618, 300, null, null, null, 300, averages); // 1000(x5), 300(x6)
    averages = saveTime(300);
    assertAvgEquals(300, 580, null, null, 591, 300, 580, null, null, 300, averages); // 1000(x5), 300(x7)
    averages = saveTime(200);
    assertAvgEquals(300, 510, null, null, 561, 300, 510, null, null, 200, averages); // 1000(x5), 300(x7), 200(x1)

    List<SolveTime> times = getPagedHistory(solveType1).getSolveTimes();
    averages = provider.deleteTime(times.get(1)); // remove 300
    assertAvgEquals(300, 580, null, null, 583, 300, 580, null, null, 200, averages); // 1000(x5), 300(x6), 200(x1)

    times = getPagedHistory(solveType1).getSolveTimes();
    averages = provider.deleteTime(times.get(times.size() - 4)); // remove 1000
    assertAvgEquals(300, null, null, null, 545, 300, null, null, null, 200, averages); // 1000(x4), 300(x6), 200(x1)
    averages = saveTime(150);
    assertAvgEquals(266, 500, null, null, 512, 266, 500, null, null, 150, averages); // 1000(x4), 300(x6), 200(x1), 150(x1)

    times = getPagedHistory(solveType1).getSolveTimes();
    averages = provider.deleteTime(times.get(1)); // remove 200
    assertAvgEquals(300, null, null, null, 540, 300, null, null, null, 150, averages); // 1000(x4), 300(x6), 150(x1)

    times = getPagedHistory(solveType1).getSolveTimes();
    for (int i = 4; i < 10; i++) {
      provider.deleteTime(times.get(i));
    }
    averages = provider.getSolveAverages(solveType1);
    assertAvgEquals(300, null, null, null, 410, 300, null, null, null, 150, averages); // 1000(x1) 300(x3), 150(x1)
    provider.deleteTime(getLastTime());
    averages = provider.getSolveAverages(solveType1);
    assertAvgEquals(null, null, null, null, 475, null, null, null, null, 300, averages); // 1000(x1) 300(x3)

    times = getPagedHistory(solveType1).getSolveTimes();
    for (int i = 0; i < 3; i++) {
      provider.deleteTime(times.get(i));
    }
    averages = provider.getSolveAverages(solveType1);
    assertAvgEquals(null, null, null, null, 1000, null, null, null, null, 1000, averages); // 1000(x1)
    averages = provider.deleteTime(getFirstTime());
    assertAvgEquals(null, null, null, null, null, null, null, null, null, null, averages);

    saveTime(150);
    saveTime(250);
    saveTime(350);
    saveTime(450);
    averages = saveTime(550);
    assertAvgEquals(350, null, null, null, 350, 350, null, null, null, 150, averages); // 150, 250, 350, 450, 550
    averages = provider.deleteTime(getLastTime());
    assertAvgEquals(null, null, null, null, 300, null, null, null, null, 150, averages); // 150, 250, 350, 450
    averages = saveTime(700);
    assertAvgEquals(350, null, null, null, 380, 350, null, null, null, 150, averages); // 150, 250, 350, 450, 700
    averages = saveTime(800);
    assertAvgEquals(500, null, null, null, 450, 350, null, null, null, 150, averages); // 150, 250, 350, 450, 700, 800
    averages = saveTime(600);
    assertAvgEquals(583, null, null, null, 471, 350, null, null, null, 150, averages); // 150, 250, 350, 450, 700, 800, 600
    times = getPagedHistory(solveType1).getSolveTimes();
    averages = provider.deleteTime(times.get(2)); // remove 700
    assertAvgEquals(466, null, null, null, 433, 350, null, null, null, 150, averages); // 150, 250, 350, 450, 800, 600
    times = getPagedHistory(solveType1).getSolveTimes();
    averages = provider.deleteTime(times.get(3)); // remove 350
    assertAvgEquals(433, null, null, null, 450, 433, null, null, null, 150, averages); // 150, 250, 450, 800, 600
  }

  @Test
  public void testTimeModification() {
    provider.deleteHistory();
    SolveAverages averages = saveTimes(1000, 5);
    assertAvgEquals(1000, null, null, null, 1000, 1000, null, null, null, 1000, averages); // 1000(x5)

    SolveTime st = getFirstTime();
    st.setTime(3000);
    averages = provider.saveTime(st);
    assertAvgEquals(1000, null, null, null, 1400, 1000, null, null, null, 1000, averages); // 3000, 1000(x4)
    averages = saveTimes(500, 2);
    assertAvgEquals(833, null, null, null, 1142, 833, null, null, null, 500, averages); // 3000, 1000(x4), 500(x2)

    List<SolveTime> times = getPagedHistory(solveType1).getSolveTimes();
    times.get(3).setTime(-1);
    averages = provider.saveTime(times.get(3));
    assertAvgEquals(833, null, null, null, 1166, 833, null, null, null, 500, averages); // 3000, 1000(x2), -1, 1000, 500(x2)
    times.get(4).setTime(3000);
    averages = provider.saveTime(times.get(4));
    assertAvgEquals(1500, null, null, null, 1500, 1500, null, null, null, 500, averages); // 3000, 1000, 3000, -1, 1000, 500(x2)
    times.get(2).setTime(3000);
    averages = provider.saveTime(times.get(2));
    assertAvgEquals(2166, null, null, null, 1833, 2166, null, null, null, 500, averages); // 3000, 1000, 3000, -1, 3000, 500(x2)

    saveTime(4000);
    times = getPagedHistory(solveType1).getSolveTimes();
    times.get(7).setTime(1000);
    provider.saveTime(times.get(7));
    times.get(5).setTime(1000);
    averages = provider.saveTime(times.get(5));
    assertAvgEquals(2500, null, null, null, 1571, 1500, null, null, null, 500, averages); // 1000(x3), -1, 3000, 500(x2), 4000
    times.get(1).setTime(-1);
    averages = provider.saveTime(times.get(1));
    assertAvgEquals(-1, null, null, null, 1750, 1666, null, null, null, 500, averages); // 1000(x3), -1, 3000, 500, -1, 4000
    times.get(2).setTime(2500);
    averages = provider.saveTime(times.get(2));
    assertAvgEquals(-1, null, null, null, 2083, 1666, null, null, null, 1000, averages); // 1000(x3), -1, 3000, 2500, -1, 4000
    times.get(7).setTime(4000);
    averages = provider.saveTime(times.get(7));
    assertAvgEquals(-1, null, null, null, 2583, 2166, null, null, null, 1000, averages); // 4000, 1000(x2), -1, 3000, 2500, -1, 4000
  }

  @Test
  public void testDNF() {
    provider.deleteHistory();
    SolveAverages averages = saveTimes(1000, 5);
    assertAvgEquals(1000, null, null, null, 1000, 1000, null, null, null, 1000, averages); // 1000(x5)

    SolveTime time = getLastTime();
    time.setTime(-1);
    averages = provider.saveTime(time);
    assertAvgEquals(1000, null, null, null, 1000, 1000, null, null, null, 1000, averages); // 1000(x4), -1

    averages = saveTime(6000);
    assertAvgEquals(2666, null, null, null, 2000, 1000, null, null, null, 1000, averages); // 1000(x4), -1, 6000

    averages = saveTime(2000);
    assertAvgEquals(3000, null, null, null, 2000, 1000, null, null, null, 1000, averages); // 1000(x4), -1, 6000, 2000

    List<SolveTime> times = getPagedHistory(solveType1).getSolveTimes();
    times.get(3).setTime(-1);
    averages = provider.saveTime(times.get(3));
    assertAvgEquals(-1, null, null, null, 2200, null, null, null, null, 1000, averages); // 1000(x3), -1(x2), 6000, 2000

    time = getFirstTime();
    time.setTime(-1);
    averages = provider.saveTime(time);
    assertAvgEquals(-1, null, null, null, 2500, null, null, null, null, 1000, averages); // -1, 1000(x2), -1(x2), 6000, 2000

    averages = saveTime(500);
    assertAvgEquals(-1, null, null, null, 2100, null, null, null, null, 500, averages); // -1, 1000(x2), -1(x2), 6000, 2000, 500

    time = getLastTime();
    time.setTime(-1);
    averages = provider.saveTime(time);
    assertAvgEquals(-1, null, null, null, 2500, null, null, null, null, 1000, averages); // -1, 1000(x2), -1(x2), 6000, 2000, -1

    time = getPagedHistory(solveType1).getSolveTimes().get(6);
    time.setTime(-1);
    averages = provider.saveTime(time);
    assertAvgEquals(-1, null, null, null, 3000, null, null, null, null, 1000, averages); // -1(x2), 1000, -1(x2), 6000, 2000, -1

    time = getPagedHistory(solveType1).getSolveTimes().get(5);
    time.setTime(-1);
    averages = provider.saveTime(time);
    assertAvgEquals(-1, null, null, null, 4000, null, null, null, null, 2000, averages); // -1(x5), 6000, 2000, -1

    time = getPagedHistory(solveType1).getSolveTimes().get(1);
    time.setTime(-1);
    averages = provider.saveTime(time);
    assertAvgEquals(-1, null, null, null, 6000, null, null, null, null, 6000, averages); // -1(x5), 6000, -1(x2)

    time = getPagedHistory(solveType1).getSolveTimes().get(2);
    time.setTime(-1);
    averages = provider.saveTime(time);
    assertAvgEquals(-1, null, null, null, null, null, null, null, null, null, averages); // -1(x8)

    averages = saveTime(10);
    assertAvgEquals(-1, null, null, null, 10, null, null, null, null, 10, averages); // -1(x8), 10
    averages = saveTime(30);
    assertAvgEquals(-1, null, null, null, 20, null, null, null, null, 10, averages); // -1(x8), 10, 30
    averages = saveTime(50);
    assertAvgEquals(-1, null, null, null, 30, null, null, null, null, 10, averages); // -1(x8), 10, 30, 50
    averages = saveTime(70);
    assertAvgEquals(50, -1, null, null, 40, 50, null, null, null, 10, averages); // -1(x8), 10, 30, 50, 70
    provider.deleteTime(getLastTime());

    time = getLastTime();
    time.setTime(-1);
    averages = provider.saveTime(time);
    assertAvgEquals(-1, null, null, null, 20, null, null, null, null, 10, averages);  // -1(x8), 10, 30, -1

    time = getPagedHistory(solveType1).getSolveTimes().get(2);
    time.setTime(-1);
    averages = provider.saveTime(time);
    assertAvgEquals(-1, null, null, null, 30, null, null, null, null, 30, averages);  // -1(x9), 30, -1

    saveTime(50);
    averages = saveTime(100);
    assertAvgEquals(-1, -1, null, null, 60, null, null, null, null, 30, averages);  // -1(x9), 30, -1, 50, 100

    time = getLastTime();
    time.setTime(70);
    averages = provider.saveTime(time);
    assertAvgEquals(-1, -1, null, null, 50, null, null, null, null, 30, averages);  // -1(x9), 30, -1, 50, 70

    time = getPagedHistory(solveType1).getSolveTimes().get(3);
    time.setTime(60);
    averages = provider.saveTime(time);
    assertAvgEquals(-1, -1, null, null, 60, null, null, null, null, 50, averages);  // -1(x9), 60, -1, 50, 70
    averages = saveTime(80);
    assertAvgEquals(70, -1, null, null, 65, 70, null, null, null, 50, averages);  // -1(x9), 60, -1, 50, 70, 80

    provider.deleteHistory();
    averages = saveTimes(1000, 102);
    assertAvgEquals(1000, 1000, 1000, 1000, 1000, 1000, 1000, 1000, 1000, 1000, averages);
    times = getWholeHistory();
    time = times.get(10);
    time.setTime(-1);
    averages = provider.saveTime(time);
    assertAvgEquals(1000, 1000, 1000, 1000, 1000, 1000, 1000, 1000, 1000, 1000, averages);
    time = times.get(101);
    time.setTime(-1);
    averages = provider.saveTime(time);
    assertAvgEquals(1000, 1000, 1000, 1000, 1000, 1000, 1000, 1000, 1000, 1000, averages);
    time = times.get(98);
    time.setTime(-1);
    averages = provider.saveTime(time);
    assertAvgEquals(1000, 1000, 1000, -1, 1000, 1000, 1000, 1000, null, 1000, averages);

    // Test cache clearing
    provider.deleteHistory(solveType1);
    averages = saveTimes(1000, 102);
    assertAvgEquals(1000, 1000, 1000, 1000, 1000, 1000, 1000, 1000, 1000, 1000, averages);
    times = getWholeHistory();
    time = times.get(10);
    time.setTime(-1);
    averages = provider.saveTime(time);
    assertAvgEquals(1000, 1000, 1000, 1000, 1000, 1000, 1000, 1000, 1000, 1000, averages);
    time = times.get(101);
    time.setTime(-1);
    averages = provider.saveTime(time);
    assertAvgEquals(1000, 1000, 1000, 1000, 1000, 1000, 1000, 1000, 1000, 1000, averages);
  }

  @Test
  public void testLifetimeAverage() {
    provider.deleteHistory();
    saveTime(1000);
    saveTime(1000);
    SolveAverages averages = saveTimes(5000, 999);
    assertAvgEquals(5000, 5000, 5000, 5000, 4996, 3666, 4600, 4916, 4959, 1000, averages); // 1000(x2), 5000(x999)

    averages = saveTime(5000);
    assertAvgEquals(5000, 5000, 5000, 5000, 5000, 3666, 4600, 4916, 4959, 1000, averages); // 1000(x2), 5000(x1000)

    averages = saveTime(5000);
    assertAvgEquals(5000, 5000, 5000, 5000, 5000, 3666, 4600, 4916, 4959, 1000, averages); // 1000(x2), 5000(x1001)

    provider.deleteTime(getLastTime());
    averages = provider.deleteTime(getLastTime());
    assertAvgEquals(5000, 5000, 5000, 5000, 4996, 3666, 4600, 4916, 4959, 1000, averages); // 1000(x2), 5000(x999)
  }

  @Test
  public void testAvg50AndRecalculation() {
    provider.deleteHistory();
    SolveAverages averages = saveTimes(5000, 25);
    assertAvgEquals(5000, 5000, null, null, 5000, 5000, 5000, null, null, 5000, averages); // 5000(x25)
    averages = saveTimes(10000, 24);
    assertAvgEquals(10000, 10000, null, null, 7448, 5000, 5000, null, null, 5000, averages); // 5000(x25), 10000(x24)
    averages = saveTime(10000);
    assertAvgEquals(10000, 10000, 7500, null, 7500, 5000, 5000, 7500, null, 5000, averages); // 5000(x25), 10000(x25)
    averages = saveTime(10000);
    assertAvgEquals(10000, 10000, 7604, null, 7549, 5000, 5000, 7500, null, 5000, averages); // 5000(x25), 10000(x26)

    SolveTime time = getLastTime();
    time.setTime(-1);
    averages = provider.saveTime(time);
    assertAvgEquals(10000, 10000, 7604, null, 7500, 5000, 5000, 7500, null, 5000, averages); // 5000(x25), 10000(x25), DNF

    time = getPagedHistory(solveType1).getSolveTimes().get(5);
    time.setTime(12000);
    averages = provider.saveTime(time);
    assertAvgEquals(10000, 10200, 7645, null, 7540, 5000, 5000, 7500, null, 5000, averages); // 5000(x25), 10000(x20), 12000, 10000(x4), DNF

    List<SolveTime> times = getWholeHistory();
    time = times.get(times.size() - 5);
    time.setTime(10000);
    provider.saveTime(time);
    time = times.get(times.size() - 10);
    time.setTime(10000);
    provider.saveTime(time);
    time = times.get(times.size() - 15);
    time.setTime(10000);
    provider.saveTime(time);
    time = times.get(times.size() - 20);
    time.setTime(10000);
    provider.saveTime(time);
    time = times.get(times.size() - 25);
    time.setTime(10000);
    averages = provider.saveTime(time);
    assertAvgEquals(10000, 10200, 8166, null, 8040, 5000, 5500, 8020, null, 5000, averages); // (5000(x4), 10000)(x5), 10000(x20), 12000, 10000(x4), DNF
  }

  @Test
  public void testSolveTimeAveragesAndRecalculation() {
    provider.deleteHistory();
    saveTimes(1000, 5);
    List<SolveTime> times = getPagedHistory(solveType1).getSolveTimes();
    SolveTime time = times.get(0);
    time.setTime(3000);
    SolveAverages averages = provider.saveTime(time);
    assertAvgEquals(1000, null, null, null, 1400, 1000, null, null, null, 1000, averages); // 1000(x4), 3000
    assertSolveTimeAveragesEquals(1000, null, null, null, provider.getSolveTimeAverages(time));

    times = getPagedHistory(solveType1).getSolveTimes();
    time = times.get(3);
    time.setTime(800);
    averages = provider.saveTime(time);
    assertAvgEquals(1000, null, null, null, 1360, 1000, null, null, null, 800, averages); // 1000, 800, 1000(x2), 3000
    assertSolveTimeAveragesEquals(null, null, null, null, provider.getSolveTimeAverages(time));

    times = getPagedHistory(solveType1).getSolveTimes();
    time = times.get(0);
    time.setTime(-1);
    averages = provider.saveTime(time);
    assertAvgEquals(1000, null, null, null, 950, 1000, null, null, null, 800, averages); // 1000, 800, 1000(x2), -1
    assertSolveTimeAveragesEquals(1000, null, null, null, provider.getSolveTimeAverages(time));

    saveTimes(1000, 11);

    times = getPagedHistory(solveType1).getSolveTimes();
    time = times.get(0);
    time.setTime(-1);
    averages = provider.saveTime(time);
    assertAvgEquals(1000, -1, null, null, 985, 1000, 1000, null, null, 800, averages); // 1000, 800, 1000(x2), -1, 1000(x10), -1
    assertSolveTimeAveragesEquals(1000, -1, null, null, provider.getSolveTimeAverages(times.get(0)));
    assertSolveTimeAveragesEquals(1000, 1000, null, null, provider.getSolveTimeAverages(times.get(1)));
    assertSolveTimeAveragesEquals(1000, 1000, null, null, provider.getSolveTimeAverages(times.get(2)));
    assertSolveTimeAveragesEquals(1000, 1000, null, null, provider.getSolveTimeAverages(times.get(3)));
    assertSolveTimeAveragesEquals(1000, 1000, null, null, provider.getSolveTimeAverages(times.get(4)));
    assertSolveTimeAveragesEquals(1000, null, null, null, provider.getSolveTimeAverages(times.get(5)));

    provider.deleteTime(times.get(0)); // 1000, 800, 1000(x2), -1, 1000(x10)

    times = getPagedHistory(solveType1).getSolveTimes();
    time = times.get(2);
    time.setTime(-1);
    averages = provider.saveTime(time);
    assertAvgEquals(1000, -1, null, null, 984, 1000, 1000, null, null, 800, averages); // 1000, 800, 1000(x2), -1, 1000(x7), -1, 1000(x2)
    assertSolveTimeAveragesEquals(1000, -1, null, null, provider.getSolveTimeAverages(times.get(0)));
    assertSolveTimeAveragesEquals(1000, -1, null, null, provider.getSolveTimeAverages(times.get(1)));
    assertSolveTimeAveragesEquals(1000, -1, null, null, provider.getSolveTimeAverages(times.get(2)));
    assertSolveTimeAveragesEquals(1000, 1000, null, null, provider.getSolveTimeAverages(times.get(3)));
    assertSolveTimeAveragesEquals(1000, null, null, null, provider.getSolveTimeAverages(times.get(4)));

    provider.deleteHistory();

    averages = saveTimes(1000, 205);
    assertAvgEquals(1000, 1000, 1000, 1000, 1000, 1000, 1000, 1000, 1000, 1000, averages);
    times = getWholeHistory();
    assertSolveTimeAveragesEquals(1000, 1000, 1000, 1000, provider.getSolveTimeAverages(times.get(0)));
    assertSolveTimeAveragesEquals(1000, 1000, 1000, 1000, provider.getSolveTimeAverages(times.get(50)));
    assertSolveTimeAveragesEquals(1000, 1000, 1000, 1000, provider.getSolveTimeAverages(times.get(95)));
    assertSolveTimeAveragesEquals(1000, 1000, 1000, 1000, provider.getSolveTimeAverages(times.get(99)));
    assertSolveTimeAveragesEquals(1000, 1000, 1000, 1000, provider.getSolveTimeAverages(times.get(104)));
    assertSolveTimeAveragesEquals(1000, 1000, 1000, 1000, provider.getSolveTimeAverages(times.get(105)));
    assertSolveTimeAveragesEquals(1000, 1000, 1000, null, provider.getSolveTimeAverages(times.get(106)));
    assertSolveTimeAveragesEquals(1000, 1000, 1000, null, provider.getSolveTimeAverages(times.get(107)));

    time = times.get(110);
    time.setTime(-1);
    averages = provider.saveTime(time);
    assertAvgEquals(1000, 1000, 1000, 1000, 1000, 1000, 1000, 1000, 1000, 1000, averages);
    times = getWholeHistory();
    assertSolveTimeAveragesEquals(1000, 1000, 1000, 1000, provider.getSolveTimeAverages(times.get(0)));
    assertSolveTimeAveragesEquals(1000, 1000, 1000, 1000, provider.getSolveTimeAverages(times.get(50)));
    assertSolveTimeAveragesEquals(1000, 1000, 1000, 1000, provider.getSolveTimeAverages(times.get(95)));
    assertSolveTimeAveragesEquals(1000, 1000, 1000, 1000, provider.getSolveTimeAverages(times.get(99)));
    assertSolveTimeAveragesEquals(1000, 1000, 1000, 1000, provider.getSolveTimeAverages(times.get(103)));
    assertSolveTimeAveragesEquals(1000, 1000, 1000, 1000, provider.getSolveTimeAverages(times.get(104)));
    assertSolveTimeAveragesEquals(1000, 1000, 1000, 1000, provider.getSolveTimeAverages(times.get(105)));
    assertSolveTimeAveragesEquals(1000, 1000, 1000, null, provider.getSolveTimeAverages(times.get(106)));
    assertSolveTimeAveragesEquals(1000, 1000, 1000, null, provider.getSolveTimeAverages(times.get(107)));
    assertSolveTimeAveragesEquals(1000, 1000, 1000, null, provider.getSolveTimeAverages(times.get(108)));
    assertSolveTimeAveragesEquals(1000, 1000, 1000, 1000, provider.getSolveTimeAverages(times.get(90)));

    time = times.get(109);
    time.setTime(-1);
    averages = provider.saveTime(time);
    assertAvgEquals(1000, 1000, 1000, 1000, 1000, 1000, 1000, 1000, 1000, 1000, averages);
    times = getWholeHistory();
    assertSolveTimeAveragesEquals(1000, 1000, 1000, -1, provider.getSolveTimeAverages(times.get(59)));
    assertSolveTimeAveragesEquals(1000, 1000, 1000, -1, provider.getSolveTimeAverages(times.get(60)));
    assertSolveTimeAveragesEquals(1000, 1000, -1, -1, provider.getSolveTimeAverages(times.get(61)));
    assertSolveTimeAveragesEquals(1000, 1000, -1, -1, provider.getSolveTimeAverages(times.get(90)));
    assertSolveTimeAveragesEquals(1000, 1000, -1, -1, provider.getSolveTimeAverages(times.get(98)));
    assertSolveTimeAveragesEquals(1000, -1, -1, -1, provider.getSolveTimeAverages(times.get(99)));
    assertSolveTimeAveragesEquals(1000, -1, -1, -1, provider.getSolveTimeAverages(times.get(103)));
    assertSolveTimeAveragesEquals(1000, -1, -1, -1, provider.getSolveTimeAverages(times.get(104)));
    assertSolveTimeAveragesEquals(1000, -1, -1, -1, provider.getSolveTimeAverages(times.get(105)));
    assertSolveTimeAveragesEquals(-1, -1, -1, null, provider.getSolveTimeAverages(times.get(106)));
    assertSolveTimeAveragesEquals(-1, -1, -1, null, provider.getSolveTimeAverages(times.get(107)));
    assertSolveTimeAveragesEquals(-1, -1, -1, null, provider.getSolveTimeAverages(times.get(108)));
    assertSolveTimeAveragesEquals(-1, -1, -1, null, provider.getSolveTimeAverages(times.get(109)));
    assertSolveTimeAveragesEquals(1000, 1000, 1000, null, provider.getSolveTimeAverages(times.get(110)));

    time = times.get(204);
    time.setTime(-1);
    averages = provider.saveTime(time);
    assertAvgEquals(1000, 1000, 1000, 1000, 1000, 1000, 1000, 1000, 1000, 1000, averages);
    times = getWholeHistory();
    assertSolveTimeAveragesEquals(1000, 1000, -1, -1, provider.getSolveTimeAverages(times.get(90)));
    assertSolveTimeAveragesEquals(1000, -1, -1, -1, provider.getSolveTimeAverages(times.get(102)));
    assertSolveTimeAveragesEquals(1000, -1, -1, -1, provider.getSolveTimeAverages(times.get(103)));
    assertSolveTimeAveragesEquals(1000, -1, -1, -1, provider.getSolveTimeAverages(times.get(104)));
    assertSolveTimeAveragesEquals(1000, -1, -1, -1, provider.getSolveTimeAverages(times.get(105)));
    assertSolveTimeAveragesEquals(-1, -1, -1, null, provider.getSolveTimeAverages(times.get(106)));
    assertSolveTimeAveragesEquals(null, null, null, null, provider.getSolveTimeAverages(times.get(204))); // oldest one, now DNF
    assertSolveTimeAveragesEquals(null, null, null, null, provider.getSolveTimeAverages(times.get(203)));
    assertSolveTimeAveragesEquals(null, null, null, null, provider.getSolveTimeAverages(times.get(201)));
    assertSolveTimeAveragesEquals(1000, null, null, null, provider.getSolveTimeAverages(times.get(200)));
    assertSolveTimeAveragesEquals(1000, null, null, null, provider.getSolveTimeAverages(times.get(199)));
    assertSolveTimeAveragesEquals(1000, 1000, null, null, provider.getSolveTimeAverages(times.get(193)));
    assertSolveTimeAveragesEquals(1000, 1000, null, null, provider.getSolveTimeAverages(times.get(192)));
    assertSolveTimeAveragesEquals(1000, 1000, null, null, provider.getSolveTimeAverages(times.get(191)));
    assertSolveTimeAveragesEquals(1000, 1000, null, null, provider.getSolveTimeAverages(times.get(156)));
    assertSolveTimeAveragesEquals(1000, 1000, 1000, null, provider.getSolveTimeAverages(times.get(155)));
    assertSolveTimeAveragesEquals(1000, 1000, 1000, null, provider.getSolveTimeAverages(times.get(154)));
    assertSolveTimeAveragesEquals(1000, 1000, 1000, null, provider.getSolveTimeAverages(times.get(153)));

    time = times.get(101);
    time.setTime(3000); // +2
    averages = provider.saveTime(time);
    assertAvgEquals(1000, 1000, 1000, 1000, 1009, 1000, 1000, 1000, 1000, 1000, averages);
    times = getWholeHistory();
    assertSolveTimeAveragesEquals(1000, 1000, 1000, 1000, provider.getSolveTimeAverages(times.get(0)));
    assertSolveTimeAveragesEquals(1000, 1000, 1000, 1000, provider.getSolveTimeAverages(times.get(1)));
    assertSolveTimeAveragesEquals(1000, 1000, 1000, 1000, provider.getSolveTimeAverages(times.get(2)));
    assertSolveTimeAveragesEquals(1000, 1000, 1000, 1020, provider.getSolveTimeAverages(times.get(10)));
    assertSolveTimeAveragesEquals(1000, -1, -1, -1, provider.getSolveTimeAverages(times.get(100)));
    assertSolveTimeAveragesEquals(1000, -1, -1, -1, provider.getSolveTimeAverages(times.get(101)));
    assertSolveTimeAveragesEquals(1000, -1, -1, -1, provider.getSolveTimeAverages(times.get(102)));
  }

  @Test
  public void testStepsAverages() {
    provider.deleteHistory();
    SolveAverages averages = saveStepTimes(10, 20, 30, 40);
    assertNull(averages.getStepsAvgOf5());
    assertNull(averages.getStepsAvgOf12());
    assertNull(averages.getStepsAvgOf50());
    assertNull(averages.getStepsAvgOf100());
    assertStepsEquals(averages.getStepsAvgOfLifetime(), 10, 20, 30, 40);

    averages = saveStepTimes(12, 22, 28, 42);
    assertStepsEquals(averages.getStepsAvgOfLifetime(), 11, 21, 29, 41);

    averages = saveStepTimes(8, 18, 32, 38);
    assertStepsEquals(averages.getStepsAvgOfLifetime(), 10, 20, 30, 40);

    averages = saveStepTimes(-1, -1, -1, -1); // to simulate a DNF (not taken into account)
    assertStepsEquals(averages.getStepsAvgOfLifetime(), 10, 20, 30, 40);
    assertNull(averages.getStepsAvgOf5());

    averages = saveStepTimes(30, 40, 50, 60);
    assertStepsEquals(averages.getStepsAvgOfLifetime(), 15, 25, 35, 45);
    assertNull(averages.getStepsAvgOf5());

    averages = saveStepTimes(10, 20, 30, 40);
    assertStepsEquals(averages.getStepsAvgOfLifetime(), 14, 24, 34, 44);
    assertStepsEquals(averages.getStepsAvgOf5(), 10, 20, 30, 40);

    averages = saveStepTimes(50, 30, 10, 20);
    assertStepsEquals(averages.getStepsAvgOfLifetime(), 20, 25, 30, 40);
    assertStepsEquals(averages.getStepsAvgOf5(), 17, 24, 30, 40);

    averages = saveStepTimes(60, 40, 20, 30);
    assertStepsEquals(averages.getStepsAvgOfLifetime(), 25, 27, 28, 38);
    assertStepsEquals(averages.getStepsAvgOf5(), 30, 30, 27, 36);

    for (int i = 0; i < 96; i++) {
      averages = saveStepTimes(40, 45, 35, 50);
    }
    assertStepsEquals(averages.getStepsAvgOfLifetime(), 39, 43, 34, 49);
    assertStepsEquals(averages.getStepsAvgOf5(), 40, 45, 35, 50);
    assertStepsEquals(averages.getStepsAvgOf12(), 40, 45, 35, 50);
    assertStepsEquals(averages.getStepsAvgOf50(), 40, 45, 35, 50);
    assertStepsEquals(averages.getStepsAvgOf100(), 40, 44, 34, 49);
  }

  @Test
  public void testBlindMeanOf3() {
    provider.deleteHistory();

    saveTime(1000, solveTypeBlind);
    SolveAverages averages = saveTime(2000, solveTypeBlind);
    assertEquals(null, averages.getMeanOf3());
    averages = saveTime(2500, solveTypeBlind);
    assertEquals(Long.valueOf(1833), averages.getMeanOf3());
    averages = saveTime(2700, solveTypeBlind);
    assertEquals(Long.valueOf(2400), averages.getMeanOf3());
    averages = saveTime(1200, solveTypeBlind);
    assertEquals(Long.valueOf(2133), averages.getMeanOf3());
    averages = saveTime(-1, solveTypeBlind);
    assertEquals(Long.valueOf(-1), averages.getMeanOf3());
    averages = saveTime(1400, solveTypeBlind);
    assertEquals(Long.valueOf(-1), averages.getMeanOf3());
    averages = saveTime(1500, solveTypeBlind);
    assertEquals(Long.valueOf(-1), averages.getMeanOf3());
    averages = saveTime(1300, solveTypeBlind);
    assertEquals(Long.valueOf(1400), averages.getMeanOf3());
    averages = saveTime(1200, solveTypeBlind);
    assertEquals(Long.valueOf(1333), averages.getMeanOf3());
    averages = saveTime(2200, solveTypeBlind);
    assertEquals(Long.valueOf(1566), averages.getMeanOf3());
    averages = saveTime(2600, solveTypeBlind);
    assertEquals(Long.valueOf(2000), averages.getMeanOf3());
  }

  @Test
  public void testHistory() {
    provider.deleteHistory();
    for (int i = 65; i >= 1; i--) {
      saveTime(100 * i);
    }
    // Paged history
    SolveHistory solveHistory = getPagedHistory(solveType1);
    assertEquals(solveHistory.getSolvesCount(), 65);
    List<SolveTime> solveTimes = solveHistory.getSolveTimes();
    assertEquals(solveTimes.size(), 20);
    assertEquals(solveTimes.get(0).getTime(), 100);
    assertEquals(solveTimes.get(19).getTime(), 2000);

    solveHistory = getPagedHistory(solveType1, solveTimes.get(solveTimes.size() - 1).getTimestamp());
    assertEquals(solveHistory.getSolvesCount(), 65);
    solveTimes = solveHistory.getSolveTimes();
    assertEquals(solveTimes.size(), 20);
    assertEquals(solveTimes.get(0).getTime(), 2100);
    assertEquals(solveTimes.get(19).getTime(), 4000);

    solveHistory = getPagedHistory(solveType1, solveTimes.get(solveTimes.size() - 1).getTimestamp());
    assertEquals(solveHistory.getSolvesCount(), 65);
    solveTimes = solveHistory.getSolveTimes();
    assertEquals(solveTimes.size(), 20);
    assertEquals(solveTimes.get(0).getTime(), 4100);
    assertEquals(solveTimes.get(19).getTime(), 6000);

    solveHistory = getPagedHistory(solveType1, solveTimes.get(solveTimes.size() - 1).getTimestamp());
    assertEquals(solveHistory.getSolvesCount(), 65);
    solveTimes = solveHistory.getSolveTimes();
    assertEquals(solveTimes.size(), 5);
    assertEquals(solveTimes.get(0).getTime(), 6100);
    assertEquals(solveTimes.get(4).getTime(), 6500);

    // History
    solveHistory = provider.getHistory(solveType1, (long) 1000000000);
    assertEquals(solveHistory.getSolvesCount(), 65);
    solveTimes = solveHistory.getSolveTimes();
    assertEquals(solveTimes.size(), 0);

    solveHistory = provider.getHistory(solveType1, (long) 0);
    assertEquals(solveHistory.getSolvesCount(), 65);
    solveTimes = solveHistory.getSolveTimes();
    assertEquals(solveTimes.size(), 65);
    assertEquals(solveTimes.get(0).getTime(), 100);
    assertEquals(solveTimes.get(64).getTime(), 6500);

    solveHistory = provider.getHistory(solveType1, solveTimes.get(29).getTimestamp());
    assertEquals(solveHistory.getSolvesCount(), 65);
    solveTimes = solveHistory.getSolveTimes();
    assertEquals(solveTimes.size(), 30);
    assertEquals(solveTimes.get(0).getTime(), 100);
    assertEquals(solveTimes.get(29).getTime(), 3000);
  }

  @Test
  public void testPb() {
    provider.deleteHistory();
    saveTime(100);
    saveTime(200);
    saveTime(300);
    SolveTime st = saveTime(98).getSolveTime();
    assertFalse(st.isPb()); // not a pb because not enough times
    saveTime(150);
    saveTime(250);
    saveTime(350);
    SolveTime testTime = saveTime(450).getSolveTime();
    saveTime(550);
    saveTime(650);
    st = saveTime(97).getSolveTime();
    assertFalse(st.isPb()); // not a pb because not enough times
    st = saveTime(96).getSolveTime();
    assertTrue(st.isPb()); // not a pb because not enough times
    SolveTime testTime2 = saveTime(95).getSolveTime();
    assertTrue(testTime2.isPb());
    st = saveTime(96).getSolveTime();
    assertFalse(st.isPb());
    st = saveTime(-1).getSolveTime();
    assertFalse(st.isPb());
    SolveTime testTime3 = saveTime(800).getSolveTime();
    assertFalse(testTime3.isPb());
    st = saveTime(94).getSolveTime();
    assertTrue(st.isPb());
    // 100 200 300 98 150 250 350 450 550 650 97 96(b) 95(b) 96 -1 800 94(b)

    saveTime(150);
    st.setTime(95);
    st = provider.saveTime(st).getSolveTime();
    assertFalse(st.isPb());
    st.setTime(94);
    st = provider.saveTime(st).getSolveTime();
    assertTrue(st.isPb());
    st.setTime(93);
    st = provider.saveTime(st).getSolveTime();
    assertTrue(st.isPb());
    // 100 200 300 98 150 250 350 450 550 650 97 96(b) 95(b) 96 -1 800 93(b) 150
    assertPBsInIndices(11, 12, 16);

    testTime.setTime(94); // not a pb because not enough times
    testTime = provider.saveTime(testTime).getSolveTime();
    assertFalse(testTime.isPb());
    // 100 200 300 98 150 250 350 94 550 650 97 96 95 96 -1 800 93(b) 150
    assertPBsInIndices(16);

    testTime2.setTime(85);
    testTime2 = provider.saveTime(testTime2).getSolveTime();
    assertTrue(testTime2.isPb());
    st = provider.getSolveTime(st.getId());
    assertFalse(st.isPb());
    // 100 200 300 98 150 250 350 94 550 650 97 96 85(b) 96 -1 800 93 150
    assertPBsInIndices(12);

    testTime2.setTime(-1);
    testTime2 = provider.saveTime(testTime2).getSolveTime();
    assertFalse(testTime2.isPb());
    // 100 200 300 98 150 250 350 94 550 650 97 96 -1 96 -1 800 93(b) 150
    assertPBsInIndices(16);

    testTime3.setTime(80);
    testTime3 = provider.saveTime(testTime3).getSolveTime();
    assertTrue(testTime3.isPb());
    // 100 200 300 98 150 250 350 94 550 650 97 96 -1 96 -1 80(b) 93 150
    saveTime(100);
    // 100 200 300 98 150 250 350 94 550 650 97 96 -1 96 -1 80(b) 93 150 100
    assertPBsInIndices(15);
    provider.deleteTime(testTime);
    provider.deleteTime(testTime3);
    saveTime(90);
    // 100 200 300 98 150 250 350 550 650 97 96 -1 96 -1 93(b) 150 100 90(b)
    assertPBsInIndices(14, 17);
  }

  @Test
  public void testPbUpdateAndDelete() {
    provider.deleteHistory();
    for (int i = 1; i <= 15; i++) {
      saveTime(i * 50);
    }
    assertPBsInIndices(); // no PBs

    SolveTime st = saveTime(100).getSolveTime();
    assertFalse(st.isPb());
    st = saveTime(45).getSolveTime();
    assertTrue(st.isPb());
    st = saveTime(75).getSolveTime();
    assertFalse(st.isPb());
    assertPBsInIndices(16); // 50 100 150 200 250 300 350 400 450 500 550 600 650 700 750 100 45(b) 75

    List<SolveTime> times = getPagedHistory(solveType1).getSolveTimes();
    Collections.reverse(times);
    st = times.get(0);
    st.setTime(-1);
    provider.saveTime(st);
    assertPBsInIndices(16); // -1 100 150 200 250 300 350 400 450 500 550 600 650 700 750 100 45(b) 75

    st = times.get(1);
    provider.deleteTime(st);
    assertPBsInIndices(14, 15); // -1 150 200 250 300 350 400 450 500 550 600 650 700 750 100(b) 45(b) 75

    times = getPagedHistory(solveType1).getSolveTimes();
    Collections.reverse(times);
    st = times.get(2);
    st.setTime(40);
    provider.saveTime(st);
    assertPBsInIndices(); // -1 150 40 250 300 350 400 450 500 550 600 650 700 750 100 45 75

    st.setTime(70);
    provider.saveTime(st);
    assertPBsInIndices(15); // -1 150 70 250 300 350 400 450 500 550 600 650 700 750 100 45(b) 75

    provider.deleteTime(st);
    assertPBsInIndices(13, 14); // -1 150 250 300 350 400 450 500 550 600 650 700 750 100(b) 45(b) 75

    times = getPagedHistory(solveType1).getSolveTimes();
    Collections.reverse(times);
    st = times.get(13);
    st.setTime(30);
    provider.saveTime(st);
    assertPBsInIndices(13); // -1 150 250 300 350 400 450 500 550 600 650 700 750 30(b) 45 75

    provider.deleteTime(st);
    assertPBsInIndices(13); // -1 150 250 300 350 400 450 500 550 600 650 700 750 45(b) 75

    st = times.get(3);
    st.setTime(20);
    provider.saveTime(st);
    assertPBsInIndices(); // -1 150 250 20 350 400 450 500 550 600 650 700 750 30 45 75

    provider.deleteTime(st);
    assertPBsInIndices(12); // -1 150 250 350 400 450 500 550 600 650 700 750 30(b) 45 75

    saveTime(25);
    times = getPagedHistory(solveType1).getSolveTimes();
    Collections.reverse(times);
    provider.deleteTime(times.get(12));
    assertPBsInIndices(12, 13); // -1 150 250 350 400 450 500 550 600 650 700 750 45(b) 25(b)
    provider.deleteTime(times.get(11));
    assertPBsInIndices(11, 12); // -1 150 250 350 400 450 500 550 600 650 700 45(b) 25(b)
  }

  @Test
  public void testHistorySort() {
    provider.deleteHistory();
    // Initialize arrays
    long[] times = new long[] {
            100, 300, 200, 600, 1200, 50, 30, 400, 500, 250
    };
    Long[] invertedTimes = new Long[times.length];
    for (int i = 0; i < times.length; i++) {
      invertedTimes[i] = times[i];
    }
    List<Long> invertedList = Arrays.asList(invertedTimes);
    Collections.reverse(invertedList);
    invertedTimes = invertedList.toArray(new Long[0]);

    long[] sortedTimes = new long[times.length];
    System.arraycopy(times, 0, sortedTimes, 0, sortedTimes.length);
    Arrays.sort(sortedTimes);

    for (long time : times) {
      saveTime(time);
    }

    // Test paged history
    SolveHistory solveHistory = getPagedHistory(solveType1, TimesSort.TIMESTAMP);
    assertEquals(solveHistory.getSolvesCount(), times.length);
    List<SolveTime> solveTimes = solveHistory.getSolveTimes();
    for (int i = 0; i < solveHistory.getSolvesCount(); i++) {
      assertEquals(solveTimes.get(i).getTime(), (long) invertedTimes[i]);
    }

    solveHistory = getPagedHistory(solveType1, TimesSort.TIME);
    assertEquals(solveHistory.getSolvesCount(), times.length);
    solveTimes = solveHistory.getSolveTimes();
    for (int i = 0; i < solveHistory.getSolvesCount(); i++) {
      assertEquals(solveTimes.get(i).getTime(), sortedTimes[i]);
    }

    long bestTime = 10000;
    saveTime(bestTime);

    solveHistory = getPagedHistory(solveType1, TimesSort.TIMESTAMP);
    assertEquals(solveHistory.getSolvesCount(), times.length + 1);
    solveTimes = solveHistory.getSolveTimes();
    for (int i = 1; i < solveHistory.getSolvesCount(); i++) {
      assertEquals(solveTimes.get(i).getTime(), (long) invertedTimes[i-1]);
    }
    assertEquals(solveTimes.get(0).getTime(), bestTime);

    solveHistory = getPagedHistory(solveType1, TimesSort.TIME);
    assertEquals(solveHistory.getSolvesCount(), times.length + 1);
    solveTimes = solveHistory.getSolveTimes();
    for (int i = 0; i < times.length; i++) {
      assertEquals(solveTimes.get(i).getTime(), sortedTimes[i]);
    }
    assertEquals(solveTimes.get(times.length).getTime(), bestTime);
  }

  @Test
  public void testFrequencyData() {
    provider.deleteHistory();
    saveTime(50, 1440057600000L); // 20/08 10:00
    saveTime(60, 1440059400000L); // 20/08 10:30
    saveTime(60, 1440075600000L); // 20/08 15:00
    saveTime(30, 1440248400000L); // 22/08 15:00
    saveTime(20, 1440252000000L); // 22/08 16:00
    saveTime(60, 1440576000000L); // 26/08 10:00
    saveTime(50, 1440928800000L); // 30/08 12:00
    saveTime(40, 1440932400000L); // 30/08 13:00
    saveTime(10, 1440936000000L); // 30/08 14:00
    saveTime(20, 1440939600000L); // 30/08 15:00

    List<FrequencyData> frequencyData = provider.getFrequencyData(solveType1, 1439625600000L); // 15/08 10:00
    assertFrequencyDataEquals(frequencyData.get(0), 1439589600000L, 0); // 15/08
    assertFrequencyDataEquals(frequencyData.get(1), 1439676000000L, 0); // 16/08
    assertFrequencyDataEquals(frequencyData.get(4), 1439935200000L, 0); // 19/08
    assertFrequencyDataEquals(frequencyData.get(5), 1440021600000L, 3); // 20/08
    assertFrequencyDataEquals(frequencyData.get(6), 1440108000000L, 0); // 21/08
    assertFrequencyDataEquals(frequencyData.get(7), 1440194400000L, 2); // 22/08
    assertFrequencyDataEquals(frequencyData.get(8), 1440280800000L, 0); // 23/08
    assertFrequencyDataEquals(frequencyData.get(11), 1440540000000L, 1); // 26/08
    assertFrequencyDataEquals(frequencyData.get(12), 1440626400000L, 0); // 27/08
    assertFrequencyDataEquals(frequencyData.get(14), 1440799200000L, 0); // 29/08
    assertFrequencyDataEquals(frequencyData.get(15), 1440885600000L, 4); // 30/08
  }

  @Test
  public void testImportOldTimesAveragesBug() {
    provider.deleteHistory();
    long ts = 1440057600000L; // 20/08 10:00
    for (int i = 0; i < 120; i++) {
      saveTime(30, ts + (i*60000));
    }

    ts = 1439193000000L; // 10/08 09:50;
    List<SolveTime> solveTimes = new ArrayList<>();
    for (int i = 0; i < 100; i++) {
      solveTimes.add(new SolveTime(ts + (i*60000), 60 + i, false, "", solveType1));
    }

    SolveAverages solveAverages = provider.saveTimes(solveTimes, null);
    assertEquals((long) solveAverages.getAvgOf5(), 30l);
    assertEquals((long) solveAverages.getAvgOf12(), 30l);
    assertEquals((long) solveAverages.getAvgOf50(), 30l);
    assertEquals((long) solveAverages.getAvgOf100(), 30l);
    assertEquals((long) solveAverages.getMeanOf3(), 30l);
  }

  /*@Test
  public void testPBPerfs() {
    provider.deleteHistory();
    int size = 100;
    int[] times = new int[size];
    int[] newTimes = new int[size];
    Log.i("NanoTimer", "Saving times...");
    for (int i = 0; i < times.length; i++) {
      times[i] = new Random().nextInt(1000) + 1;
      saveTime(times[i]);
      newTimes[i] = new Random().nextInt(1000) + 1;
    }
    Log.i("NanoTimer", "Times saved! Now updating...");

    List<SolveTime> history = getWholeHistory();
    int i = 0;
    long ms = System.currentTimeMillis();
    for (SolveTime st : history) {
      st.setTime(newTimes[i]);
      provider.saveTime(st);
      i++;
    }
    Log.i("NanoTimer", "Time to update: " + (System.currentTimeMillis() - ms));

    ms = System.currentTimeMillis();
    for (SolveTime st : history) {
      provider.deleteTime(st);
    }
    Log.i("NanoTimer", "Time to delete: " + (System.currentTimeMillis() - ms));
  }*/

  private void assertPBsInIndices(int... pbIndices) {
    List<SolveTime> solveTimes = getWholeHistory();
    Collections.reverse(solveTimes);
    for (int i = 0; i < solveTimes.size(); i++) {
      boolean found = false;
      for (int ind : pbIndices) { // -1 150 200 250 300 350 400 450 500 550 600 650 700 750 100(b) 45(b) 75
        if (i == ind) {
          found = true;
          break;
        }
      }
      if (found) {
        assertTrue(solveTimes.get(i).isPb());
      } else {
        assertFalse(solveTimes.get(i).isPb());
      }
    }
  }

  // The time a DNF replaced must survive the write and come back on every read path, or the
  // undo silently stops working after the history is reloaded.
  @Test
  public void testUndoADnfThroughThePersistenceLayer() {
    provider.deleteHistory();
    SolveTime st = saveTime(12345).getSolveTime();

    st.setDNF();
    st = provider.saveTime(st).getSolveTime();
    assertTrue(st.isDNF());

    // Re-read rather than trust the object we just handed in.
    SolveTime reloaded = provider.getSolveTime(st.getId());
    assertTrue(reloaded.isDNF());
    assertTrue(reloaded.canUndoDNF());
    assertEquals(Long.valueOf(12345), reloaded.getTimeBeforeDnf());
    assertEquals(Long.valueOf(12345), getFirstTime().getTimeBeforeDnf()); // and through the history

    reloaded.undoDNF();
    provider.saveTime(reloaded);
    SolveTime restored = provider.getSolveTime(reloaded.getId());
    assertFalse(restored.isDNF());
    assertEquals(12345, restored.getTime());
    assertNull(restored.getTimeBeforeDnf()); // cleared, so a second undo has nothing to work from
    assertFalse(restored.canUndoDNF());
  }

  // A DNF that never had a time — entered by hand, or migrated from a DB that overwrote it —
  // stays a DNF: there is nothing to put back.
  @Test
  public void testADnfWithNoRecordedTimeStaysADnf() {
    provider.deleteHistory();
    SolveTime st = saveTime(-1).getSolveTime();

    SolveTime reloaded = provider.getSolveTime(st.getId());
    assertTrue(reloaded.isDNF());
    assertFalse(reloaded.canUndoDNF());
    assertNull(reloaded.getTimeBeforeDnf());

    reloaded.undoDNF();
    provider.saveTime(reloaded);
    assertTrue(provider.getSolveTime(reloaded.getId()).isDNF());
  }

  // The averages must follow the time both ways: a DNF drops out of the mean, and undoing it
  // puts the solve back in. This is what makes the negative sentinel worth keeping in the column.
  @Test
  public void testUndoingADnfPutsTheSolveBackIntoTheAverages() {
    provider.deleteHistory();
    saveTime(1000);
    saveTime(2000);
    SolveTime st = saveTime(3000).getSolveTime();
    Long meanWithTheSolve = provider.getSolveAverages(solveType1).getMeanOf3();
    assertEquals(Long.valueOf(2000), meanWithTheSolve);

    st.setDNF();
    st = provider.saveTime(st).getSolveTime();
    assertEquals(Long.valueOf(-1), provider.getSolveAverages(solveType1).getMeanOf3()); // a DNF mean

    st = provider.getSolveTime(st.getId());
    st.undoDNF();
    provider.saveTime(st);
    assertEquals(meanWithTheSolve, provider.getSolveAverages(solveType1).getMeanOf3());
  }

  @Test
  public void testStepSummariesUseTheLastHundredCompleteSolvesPerMethod() {
    provider.deleteHistory();
    SolveStep[] steps = {step("cross", 2600, 0), step("f2l", 10400, 2000),
        step("oll_27", 3000, 900), step("pll_t", 4000, 1000)};
    long first = 100 + timeCpt;
    List<String> families = Arrays.asList("cross", "f2l", "oll", "pll");
    for (int i = 0; i < 100; i++) {
      if (i == 99) {
        assertNull(provider.getStepSummary(new StepSummary.Request(CubeMethod.CFOP, families, 0)));
      }
      SolveTime solve = new SolveTime();
      solve.setSolveType(solveType1);
      solve.setScramble(SCRAMBLE);
      solve.setTimestamp(100 + timeCpt++);
      solve.setTime(20_437);
      solve.setSmartcubeMoves("R@0 U@100");
      solve.setSmartcubeMethod(CubeMethod.CFOP);
      solve.setSmartcubeSteps(Arrays.asList(steps));
      provider.saveTime(solve);
    }
    saveDnfCubeSolve(CubeMethod.CFOP, steps);
    saveCubeSolve(CubeMethod.ROUX, null, steps);
    saveCubeSolve(CubeMethod.CFOP, 1, steps);
    saveCubeSolve(CubeMethod.CFOP, null, steps); // no recording
    checkMethod(CubeMethod.ROUX, solveType1, "fb", "sb", "cmll", "lse");
    checkMethod(CubeMethod.LBL, solveType1, "cross", "layer1", "layer2", "ll");
    checkMethod(CubeMethod.BLIND, solveTypeBlind, "memo", "edges", "corners");
    StepSummary summary = provider.getStepSummary(new StepSummary.Request(CubeMethod.CFOP,
        families, first + 74));
    assertNotNull(summary);
    assertEquals(first + 99, summary.newest);
    assertEquals(20_437, summary.meanMs);
    assertEquals(52.0, summary.percentages.get("f2l"), 1e-8);
    assertNull(provider.getStepSummary(new StepSummary.Request(CubeMethod.CFOP, families, first + 75)));
  }

  private void checkMethod(CubeMethod method, SolveType type, String... names) {
    List<SolveStep> steps = new ArrayList<>();
    for (String name : names) {
      steps.add(step(name, 5000, 0));
    }
    for (int i = 0; i < 100; i++) {
      SolveTime solve = new SolveTime();
      solve.setSolveType(type);
      solve.setScramble(SCRAMBLE);
      solve.setTimestamp(100 + timeCpt++);
      solve.setTime(5000L * names.length);
      solve.setSmartcubeMoves("R@0 U@100");
      solve.setSmartcubeMethod(method);
      solve.setSmartcubeSteps(steps);
      provider.saveTime(solve);
    }
    StepSummary summary = provider.getStepSummary(new StepSummary.Request(method, Arrays.asList(names), 0));
    assertNotNull(method.getCode(), summary);
    assertEquals(method, summary.method);
    assertEquals(names.length, summary.percentages.size());
    assertEquals(100.0 / names.length, summary.percentages.get(names[0]), 0.001);
  }

  @Test
  public void testMethodStatisticsGroupsStepsByTheirCase() {
    provider.deleteHistory();
    saveCubeSolve(CubeMethod.CFOP, null, step("cross", 1000, 400), step("pll_gb", 3000, 1000));
    saveCubeSolve(CubeMethod.CFOP, null, step("cross", 2000, 600), step("pll_t", 1000, 400));
    saveCubeSolve(CubeMethod.CFOP, null, step("cross", 3000, 800), step("pll_t", 2000, 600));

    MethodStatistics stats = provider.getMethodStatistics(solveType1, CubeMethod.CFOP, 50);
    assertEquals(3, stats.getSolveCount());
    assertEquals(3, stats.getFamily("cross").getCount());
    assertEquals(2000, stats.getFamily("cross").getMeanMs());
    assertEquals(600, stats.getFamily("cross").getMeanRecognitionMs());
    assertEquals(2000, stats.getFamily("pll").getMeanMs());
    assertEquals(2, stats.getCases("pll").size());
    assertEquals("pll_gb", stats.getCases("pll").get(0).getCode()); // the slowest of them
    assertEquals(1000, stats.getFamily("cross").getBestMs());
  }

  // Another method's solves are not this method's steps, and a DNF has no time to average.
  @Test
  public void testMethodStatisticsLeavesOutWhatItCannotAverage() {
    provider.deleteHistory();
    saveCubeSolve(CubeMethod.CFOP, null, step("cross", 2000, 500));
    saveCubeSolve(CubeMethod.ROUX, null, step("cross", 9000, 500));
    saveDnfCubeSolve(CubeMethod.CFOP, step("cross", 9000, 500));

    MethodStatistics stats = provider.getMethodStatistics(solveType1, CubeMethod.CFOP, 50);
    assertEquals(1, stats.getFamily("cross").getCount());
    assertEquals(2000, stats.getFamily("cross").getMeanMs());
  }

  // A stopped solve keeps its finished steps: only the one it was inside was cut short.
  @Test
  public void testMethodStatisticsDropsOnlyTheStepASolveStoppedIn() {
    provider.deleteHistory();
    saveCubeSolve(CubeMethod.CFOP, null, step("cross", 2000, 500), step("oll_21", 2000, 500));
    saveCubeSolve(CubeMethod.CFOP, 2, step("cross", 2000, 500), step("oll_21", 200, 100));

    MethodStatistics stats = provider.getMethodStatistics(solveType1, CubeMethod.CFOP, 50);
    assertEquals(2, stats.getFamily("cross").getCount()); // the finished step of the stopped solve
    assertEquals(1, stats.getFamily("oll").getCount());   // but not the one it stopped in
    assertEquals(2000, stats.getFamily("oll").getMeanMs());
  }

  @Test
  public void testMethodStatisticsReadsOnlyTheLastSolvesOfTheWindow() {
    provider.deleteHistory();
    saveCubeSolve(CubeMethod.CFOP, null, step("cross", 5000, 500));
    saveCubeSolve(CubeMethod.CFOP, null, step("cross", 1000, 500));
    saveCubeSolve(CubeMethod.CFOP, null, step("cross", 3000, 500));

    MethodStatistics stats = provider.getMethodStatistics(solveType1, CubeMethod.CFOP, 2);
    assertEquals(2, stats.getSolveCount());
    assertEquals(2, stats.getFamily("cross").getCount());
    assertEquals(2000, stats.getFamily("cross").getMeanMs()); // the two most recent, not the 5000
  }

  @Test
  public void testMethodStatisticsCountsThePartsOfAStepToo() {
    provider.deleteHistory();
    SolveStep f2l = new SolveStep(1, "f2l", 1000, 7000,
        Arrays.asList(subStep(0, "pair_27_rf", 2000, 500), subStep(1, "pair_27_lb", 3000, 500),
            subStep(2, "pair_5_fl", 7000, 500)));
    saveCubeSolve(CubeMethod.CFOP, null, step("cross", 2000, 500), f2l);

    MethodStatistics stats = provider.getMethodStatistics(solveType1, CubeMethod.CFOP, 50);
    assertEquals(8000, stats.getFamily("f2l").getMeanMs());
    assertEquals(3, stats.getFamily("pair").getCount());
    assertEquals(4000, stats.getFamily("pair").getMeanMs());
    assertEquals(2, stats.getCases("pair").size()); // one case, whichever slot it went into
    assertEquals("pair_5", stats.getCases("pair").get(0).getCode());

    // the slots are parts of the F2L step, not steps sitting beside it
    assertEquals(2, stats.getFamilies().size());
    assertEquals("cross", stats.getFamilies().get(0).getCode());
    assertEquals("f2l", stats.getFamilies().get(1).getCode());
    assertEquals(1, stats.getParts().size());
    assertEquals("pair", stats.getParts().get(0).getCode());
  }

  // Only the type's own timed solves of the method count toward a plan, and any solve on it at
  // all is a session still running.
  @Test
  public void testThePlanScheduleCountsTheTypesOwnSolves() {
    provider.deleteHistory();
    long now = 1000L * PlanSchedule.PERIOD_MS;
    for (int i = 0; i < CoachPayloadBuilder.PLAN_FLOOR - 1; i++) {
      saveCfopSolve(); // stamped 100 to 198
    }
    saveCubeSolve(CubeMethod.ROUX, null, step("cross", 2000, 500)); // 199
    saveDnfCubeSolve(CubeMethod.CFOP, step("cross", 2000, 500)); // 200
    SolveTime elsewhere = new SolveTime();
    elsewhere.setScramble(SCRAMBLE);
    elsewhere.setTimestamp(5000);
    elsewhere.setSolveType(solveType2);
    elsewhere.setTime(9000);
    elsewhere.setSmartcubeMethod(CubeMethod.CFOP);
    provider.saveTime(elsewhere);

    PlanSchedule first = provider.getPlanSchedule(solveType1, CubeMethod.CFOP, 0, now);
    assertEquals(PlanSchedule.State.NEEDS_SOLVES, first.getState());
    assertEquals(1, first.getSolvesNeeded());
    assertEquals(200 + PlanSchedule.QUIET_MS, first.getQuietUntil()); // the DNF, not the other type

    saveCfopSolve(); // 201
    first = provider.getPlanSchedule(solveType1, CubeMethod.CFOP, 0, now);
    assertTrue(first.isFirst());
    assertEquals(PlanSchedule.State.READY, first.getState());
    assertEquals(PlanSchedule.State.QUIET,
        provider.getPlanSchedule(solveType1, CubeMethod.CFOP, 0, 300).getState());

    // After a plan at 190: the solves at 191 to 198 and 201, not the Roux one or the DNF.
    PlanSchedule next = provider.getPlanSchedule(solveType1, CubeMethod.CFOP, 190, now);
    assertEquals(PlanSchedule.State.NEEDS_SOLVES, next.getState());
    assertEquals(CoachPayloadBuilder.SINCE_FLOOR - 9, next.getSolvesNeeded());

    PlanSchedule empty = provider.getPlanSchedule(solveTypeBlind, CubeMethod.CFOP, 0, now);
    assertEquals(CoachPayloadBuilder.PLAN_FLOOR, empty.getSolvesNeeded());
    assertEquals(0, empty.getQuietUntil());
  }

  @Test
  public void focusPracticeDatesRequireAValidRepFromThisPlan() {
    deleteDrills();
    deleteCoachPlans();
    long start = 86400000L;
    String spec = DrillSpec.cross("focus-cross", "D", 10, 15000, null).toJson();
    CoachPlan plan = new CoachPlan(CoachPlan.VERSION, CoachPlan.Source.COACH, "Headline",
        Collections.singletonList(new FocusArea(FocusArea.Reason.STALLING,
            Collections.singletonList("cross"), Collections.emptyList(), "Cross.", spec)));
    CoachPayload payload = provider.getCoachPayload(solveType1, CubeMethod.CFOP,
        Collections.emptyList(), Collections.emptyList());
    provider.saveCoachPlan(solveType1, new StoredCoachPlan(plan, payload, start));
    long earlier = provider.addDrill(drill("case_execution", 10, start - 1));
    provider.addDrillCaseRep(earlier, caseRep(0, "pll_t", 500, 1500, 13, 0, false, false));
    long partial = provider.addDrill(new DrillRecord(start + 1, spec, "focus-cross", "cross", 10));
    provider.addDrillCrossRep(partial, crossRep(0, 7, 6, true));
    long now = start * 3;
    long skip = provider.addDrill(new DrillRecord(now, spec, "focus-cross", "cross", 10));
    provider.addDrillCrossRep(skip, crossRep(0, 0, 6, false));
    long cases = provider.addDrill(drill("case_execution", 10, now));
    provider.addDrillCaseRep(cases, caseRep(0, "pll_t", 500, 1500, 13, 0, false, true));
    provider.addDrillCaseRep(cases, caseRep(1, "pll_t", 500, 1500, 13, 0, false, false));
    TimeZone zone = TimeZone.getTimeZone("UTC");
    CoachDay day = provider.getCoachDay(solveType1, CubeMethod.CFOP, start, Collections.emptyList());
    assertEquals(2, day.getDrillReps());
    assertEquals(2, day.practiceAge("focus-cross", now, zone));
    assertEquals(0, day.practiceAge("local-test", now, zone));
    provider.setDrillCaseRepDeleted(cases, 1, true);
    day = provider.getCoachDay(solveType1, CubeMethod.CFOP, start, Collections.emptyList());
    assertEquals(1, day.getDrillReps());
    assertEquals(-1, day.practiceAge("local-test", now, zone));
  }

  // The next plan is told of the last one only after enough solves, with the reps drilled since.
  @Test
  public void testThePreviousPlanCountsTheSolvesAndDrillRepsSinceIt() {
    provider.deleteHistory();
    deleteDrills();
    deleteCoachPlans();
    List<PairExecution> noPairs = Collections.<PairExecution>emptyList();
    List<StepTurning> noTurnings = Collections.<StepTurning>emptyList();
    for (int i = 0; i < CoachPayloadBuilder.PLAN_FLOOR; i++) {
      saveCfopSolve(); // stamped 100 to 199
    }
    CoachPayload first = provider.getCoachPayload(solveType1, CubeMethod.CFOP, noPairs, noTurnings);
    assertNull(first.getPrevious());

    String crossDrill = DrillSpec.cross("coach-stalling-cross", "D", 10, 15000, null).toJson();
    String caseDrill = new DrillSpec("coach-slow_case-pll", DrillSpec.Type.CASE_RECOGNITION,
        DrillSpec.Delivery.VIRTUAL, Arrays.asList("pll_rb", "pll_t"),
        DrillSpec.Selection.WEIGHTED, 40, 0, null).toJson();
    CoachPlan plan = new CoachPlan(CoachPlan.VERSION, CoachPlan.Source.COACH, "Headline",
        Arrays.asList(
            new FocusArea(FocusArea.Reason.STALLING, Arrays.asList("cross"),
                Collections.<Evidence>emptyList(), "Cross.", crossDrill),
            new FocusArea(FocusArea.Reason.SLOW_CASE, Arrays.asList("pll_rb"),
                Collections.<Evidence>emptyList(), "Rb.", caseDrill),
            new FocusArea(FocusArea.Reason.STUCK_PIECES, Arrays.asList("f2l_stuck"),
                Collections.<Evidence>emptyList(), "Stuck.", null)));
    long writtenAt = 199;
    provider.saveCoachPlan(solveType1, new StoredCoachPlan(plan, first, writtenAt));

    // Drilled before the plan: none of it counts.
    long crossBefore = provider.addDrill(drill("cross", 1, writtenAt - 50));
    provider.addDrillCrossRep(crossBefore, crossRep(0, 8, 6, true));
    long casesBefore = provider.addDrill(drill("case_execution", 1, writtenAt - 50));
    provider.addDrillCaseRep(casesBefore, caseRep(0, "pll_rb", 500, 1500, 13, 0, false, false));
    // Drilled since: both cross reps, and the two reps that measured one of the card's cases.
    long crossSince = provider.addDrill(drill("cross", 2, writtenAt + 50));
    provider.addDrillCrossRep(crossSince, crossRep(0, 9, 6, true));
    provider.addDrillCrossRep(crossSince, crossRep(1, 7, 7, true));
    long casesSince = provider.addDrill(drill("case_execution", 5, writtenAt + 50));
    provider.addDrillCaseRep(casesSince, caseRep(0, "pll_rb", 500, 1500, 13, 0, false, false));
    provider.addDrillCaseRep(casesSince, caseRep(1, "pll_t", 500, 1500, 13, 0, false, false));
    provider.addDrillCaseRep(casesSince, caseRep(2, "pll_ga", 500, 1500, 13, 0, false, false));
    provider.addDrillCaseRep(casesSince, caseRep(3, "pll_rb", 500, 1500, 13, 0, false, true));
    provider.addDrillCaseRep(casesSince, caseRep(4, "pll_rb", 500, 1500, 13, 0, false, false));
    provider.setDrillCaseRepDeleted(casesSince, 4, true);

    saveDnfCubeSolve(CubeMethod.CFOP, step("cross", 2000, 500));
    for (int i = 0; i < CoachPayloadBuilder.SINCE_FLOOR - 1; i++) {
      saveCfopSolve();
    }
    assertNull(provider.getCoachPayload(solveType1, CubeMethod.CFOP, noPairs, noTurnings)
        .getPrevious());

    saveCfopSolve();
    CoachPayload next = provider.getCoachPayload(solveType1, CubeMethod.CFOP, noPairs, noTurnings);
    assertNotNull(next.getPrevious());
    assertEquals(CoachPayloadBuilder.SINCE_FLOOR, next.value("previous.solves_since"), 1e-9);
    assertEquals(2, next.value("previous.cards.1.drill_reps"), 1e-9);
    assertEquals(2, next.value("previous.cards.2.drill_reps"), 1e-9);
    assertNull(next.value("previous.cards.3.drill_reps")); // no drill, not no reps
    deleteCoachPlans();
  }

  private SolveTime saveCfopSolve() {
    return saveCubeSolve(CubeMethod.CFOP, null, step("cross", 2000, 500), step("f2l", 8000, 1000));
  }

  /** Plans outlive a test otherwise, like drills. */
  private void deleteCoachPlans() {
    service.getWritableDatabase().delete(DB.TABLE_COACH_PLAN, null, null);
  }

  /** @param stoppedStep the step the timer was stopped inside, null when the solve ran to the end */
  private SolveTime saveCubeSolve(CubeMethod method, Integer stoppedStep, SolveStep... steps) {
    long time = 0;
    for (SolveStep step : steps) {
      time += step.getTotalMs();
    }
    return saveCubeSolve(method, stoppedStep, time, steps);
  }

  private SolveTime saveDnfCubeSolve(CubeMethod method, SolveStep... steps) {
    return saveCubeSolve(method, null, -1, steps);
  }

  private SolveTime saveCubeSolve(CubeMethod method, Integer stoppedStep, long time,
      SolveStep... steps) {
    SolveTime st = new SolveTime();
    st.setScramble(SCRAMBLE);
    st.setTimestamp(100 + (timeCpt++));
    st.setSolveType(solveType1);
    st.setTime(time);
    st.setSmartcubeMethod(method);
    st.setSmartcubeSteps(Arrays.asList(steps));
    st.setSmartcubeStoppedStep(stoppedStep);
    return provider.saveTime(st).getSolveTime();
  }

  /** One solve is the whole of it: a rare case should not wait for a second to be believed. */
  @Test
  public void testOneSolveGoingInOneAlgorithmIsKnown() {
    deleteDrills();
    provider.deleteHistory();
    saveCubeSolve(CubeMethod.CFOP, null, step("cross", 2000, 500), lastLayer("oll_21", 1));

    assertEquals(CaseKnowledge.Status.KNOWN, knowledgeOf("oll_21"));
  }

  @Test
  public void testOneSolveTakingTwoAlgorithmsIsStillToLearn() {
    deleteDrills();
    provider.deleteHistory();
    saveCubeSolve(CubeMethod.CFOP, null, step("cross", 2000, 500), lastLayer("oll_21", 2));

    assertEquals(CaseKnowledge.Status.TO_LEARN, knowledgeOf("oll_21"));
  }

  /** One two-look against a clean record is a slip and is forgiven; the second one demotes. */
  @Test
  public void testTwoLapsesInARowAreWhatStopsASolveReadingAsKnown() {
    deleteDrills();
    provider.deleteHistory();
    for (int i = 0; i < 5; i++) {
      saveCubeSolve(CubeMethod.CFOP, null, lastLayer("oll_21", 1));
    }
    assertEquals(CaseKnowledge.Status.KNOWN, knowledgeOf("oll_21"));

    saveCubeSolve(CubeMethod.CFOP, null, lastLayer("oll_21", 2));
    assertEquals(CaseKnowledge.Status.KNOWN, knowledgeOf("oll_21"));

    saveCubeSolve(CubeMethod.CFOP, null, lastLayer("oll_21", 2));

    assertEquals(CaseKnowledge.Status.NEEDS_REVIEW, knowledgeOf("oll_21"));
  }

  // Nothing behind it is no status, and a skipped step was never a case that was executed.
  @Test
  public void testACaseWithNothingBehindItHasNoStatus() {
    deleteDrills();
    provider.deleteHistory();
    for (int i = 0; i < 5; i++) {
      saveCubeSolve(CubeMethod.CFOP, null, lastLayer("oll_skip", 1));
    }

    assertNull(knowledgeOf("oll_21"));
    assertNull(knowledgeOf("oll_skip"));
  }

  // The step a solve stopped inside holds only the parts that were done: it is not one clean run.
  @Test
  public void testTheStepASolveStoppedInIsNotEvidence() {
    deleteDrills();
    provider.deleteHistory();
    for (int i = 0; i < 5; i++) {
      saveCubeSolve(CubeMethod.CFOP, 2, step("cross", 2000, 500), lastLayer("oll_21", 1));
    }

    assertNull(knowledgeOf("oll_21"));
  }

  /** The panel is opened to compare algorithms too, so a lookup alone moves nothing down. */
  @Test
  public void testADrillRepShownItsAlgorithmMovesNothing() {
    deleteDrills();
    provider.deleteHistory();
    long drillId = provider.addDrill(drill("case_execution", 3));
    for (int i = 0; i < 3; i++) {
      provider.addDrillCaseRep(drillId, caseRep(i, "pll_ga", 900, 1400, 13, 0, true, false));
    }

    assertNull(knowledgeOf("pll_ga"));
  }

  @Test
  public void testCleanDrillRepsShortOfARunSayNothing() {
    deleteDrills();
    provider.deleteHistory();
    long drillId = provider.addDrill(drill("case_execution", 3));
    for (int i = 0; i < 3; i++) {
      provider.addDrillCaseRep(drillId, caseRep(i, "pll_ga", 900, 1400, 13, 0, false, false));
    }

    assertNull(knowledgeOf("pll_ga"));
  }

  @Test
  public void testFiveCleanDrillRepsInARowMakeACaseKnown() {
    deleteDrills();
    provider.deleteHistory();
    long drillId = provider.addDrill(drill("case_execution", 5));
    for (int i = 0; i < 5; i++) {
      provider.addDrillCaseRep(drillId, caseRep(i, "pll_ga", 900, 1400, 13, 0, false, false));
    }

    assertEquals(CaseKnowledge.Status.KNOWN, knowledgeOf("pll_ga"));
  }

  /** The pool is read off the drill's stored spec: ten cases dealt from is large, nine is not. */
  @Test
  public void testThreeCleanRepsFromALargePoolMakeACaseKnown() {
    deleteDrills();
    provider.deleteHistory();
    long large = provider.addDrill(drillOfCases(10));
    long small = provider.addDrill(drillOfCases(9));
    for (int i = 0; i < 3; i++) {
      provider.addDrillCaseRep(large, caseRep(i, "oll_21", 900, 1400, 13, 0, false, false));
      provider.addDrillCaseRep(small, caseRep(i, "oll_22", 900, 1400, 13, 0, false, false));
    }

    assertEquals(CaseKnowledge.Status.KNOWN, knowledgeOf("oll_21"));
    assertNull(knowledgeOf("oll_22"));
  }

  /** And it cannot take back a solve either: what promotes is the only thing that demotes. */
  @Test
  public void testACleanDrillRepDoesNotUnsayASolve() {
    deleteDrills();
    provider.deleteHistory();
    saveCubeSolve(CubeMethod.CFOP, null, lastLayer("pll_ga", 1));
    long drillId = provider.addDrill(drill("case_execution", 1));
    provider.addDrillCaseRep(drillId, caseRep(0, "pll_ga", 900, 1400, 13, 0, false, false));

    assertEquals(CaseKnowledge.Status.KNOWN, knowledgeOf("pll_ga"));
  }

  // A rep fumbled or given up on says the rep went badly, not that the algorithm is not known.
  @Test
  public void testARepRestartedOrAbandonedIsNotEvidenceEitherWay() {
    deleteDrills();
    provider.deleteHistory();
    long drillId = provider.addDrill(drill("case_execution", 4));
    provider.addDrillCaseRep(drillId, caseRep(0, "pll_ga", 900, 1400, 13, 2, false, false));
    provider.addDrillCaseRep(drillId, caseRep(1, "pll_ga", 900, 1400, 13, 0, false, true));
    provider.addDrillCaseRep(drillId, caseRep(2, "pll_ga", 900, 1400, 13, 0, false, false));

    assertNull(knowledgeOf("pll_ga")); // and the one usable rep of the three is a clean drill
  }

  /** The table is a cache: thrown away and read back, it says exactly what it said before. */
  @Test
  public void testARebuildSaysWhatTheRunningTotalSaid() {
    deleteDrills();
    provider.deleteHistory();
    for (int i = 0; i < 3; i++) {
      saveCubeSolve(CubeMethod.CFOP, null, lastLayer("oll_21", 1));
      saveCubeSolve(CubeMethod.CFOP, null, lastLayer("pll_t", 2));
    }
    long drillId = provider.addDrill(drillOfCases(10));
    for (int i = 0; i < 3; i++) {
      provider.addDrillCaseRep(drillId, caseRep(i, "pll_ga", 900, 1400, 13, 0, false, false));
    }
    List<String> running = knowledgeCodes();

    CaseKnowledgeStore.rebuild(service.getWritableDatabase());

    assertEquals(running, knowledgeCodes());
    assertEquals(CaseKnowledge.Status.KNOWN, knowledgeOf("oll_21"));
    assertEquals(CaseKnowledge.Status.TO_LEARN, knowledgeOf("pll_t"));
    assertEquals(CaseKnowledge.Status.KNOWN, knowledgeOf("pll_ga"));
  }

  /** Deleting the solves takes back what they said, rather than leaving a status behind them. */
  @Test
  public void testAStatusGoesWhenItsEvidenceDoes() {
    deleteDrills();
    provider.deleteHistory();
    List<SolveTime> solves = new ArrayList<SolveTime>();
    for (int i = 0; i < 2; i++) {
      solves.add(saveCubeSolve(CubeMethod.CFOP, null, lastLayer("oll_21", 1)));
    }
    assertEquals(CaseKnowledge.Status.KNOWN, knowledgeOf("oll_21"));

    provider.deleteTime(solves.get(0));
    provider.deleteTime(solves.get(1));

    assertNull(knowledgeOf("oll_21")); // nothing left that says anything either way
  }

  @Test
  public void testDrillCaseRepsReadBackWholeAndInOrder() {
    deleteDrills();
    long drillId = provider.addDrill(drill("case_execution", 3));
    provider.addDrillCaseRep(drillId, caseRep(0, "pll_ga", 900, 1400, 13, 0, false, false));
    provider.addDrillCaseRep(drillId, caseRep(1, "pll_gb", 700, 1200, 12, 2, true, false));

    List<DrillCaseRep> reps = provider.getDrillCaseReps(drillId);
    assertEquals(2, reps.size());
    assertEquals("pll_ga", reps.get(0).getCaseCode());
    assertEquals(SCRAMBLE, reps.get(0).getScramble());
    assertEquals("R@0 U'@200", reps.get(0).getMoves());
    assertEquals(900, reps.get(0).getRecognitionMs());
    assertEquals(1400, reps.get(0).getExecutionMs());
    assertEquals(2300, reps.get(0).getTotalMs());
    assertEquals(13, reps.get(0).getMoveCount());
    assertEquals(2, reps.get(1).getResetCount());
    assertTrue(reps.get(1).wasRevealed());
    assertFalse(reps.get(1).isAbandoned());
  }

  @Test
  public void testALookAheadRepReadsBackItsPairAndPause() {
    deleteDrills();
    long drillId = provider.addDrill(drill("f2l_lookahead", 2));
    provider.addDrillCaseRep(drillId, lookAheadRep(0, 600, 3100, 1300L, 900L));
    provider.addDrillCaseRep(drillId, lookAheadRep(1, 700, 800, null, null));

    List<DrillCaseRep> reps = provider.getDrillCaseReps(drillId);
    assertEquals(DB.DRILL_REP_LOOKAHEAD_CASE, reps.get(0).getCaseCode());
    assertEquals(Long.valueOf(1300), reps.get(0).getPairOneMs());
    assertEquals(Long.valueOf(900), reps.get(0).getPauseMs());
    assertEquals(600, reps.get(0).getRecognitionMs());
    assertNull(reps.get(1).getPairOneMs());
    assertNull(reps.get(1).getPauseMs());
    long caseDrill = provider.addDrill(drill("case_execution", 1));
    provider.addDrillCaseRep(caseDrill, caseRep(0, "pll_ga", 900, 1400, 13, 0, false, false));
    assertNull(provider.getDrillCaseReps(caseDrill).get(0).getPauseMs());
  }

  // Its code reads as family f2l, case lookahead; it must not become an F2L case anywhere.
  @Test
  public void testLookAheadRepsStayOutOfEveryCaseFigure() {
    deleteDrills();
    long caseDrill = provider.addDrill(drill("case_execution", 1, 1000));
    provider.addDrillCaseRep(caseDrill, caseRep(0, "pll_ga", 1000, 2000, 13, 0, false, false));
    long lookAhead = provider.addDrill(drill("f2l_lookahead", 3, 2000));
    for (int i = 0; i < 3; i++) {
      provider.addDrillCaseRep(lookAhead, lookAheadRep(i, 600, 3100, 1300L, 900L));
    }

    List<StepStats> stats = provider.getDrillCaseStatistics(50);
    assertEquals(1, stats.size());
    assertEquals("pll_ga", stats.get(0).getCode());
    assertEquals("the look-ahead drill takes no place in the window", "pll_ga",
        provider.getDrillCaseStatistics(1).get(0).getCode());
    List<DrillCaseStats> window = provider.getDrillCaseStats(0);
    assertEquals(1, window.size());
    CaseKnowledgeStore.rebuild(service.getWritableDatabase());
    for (String code : knowledgeCodes()) {
      assertFalse(code, code.contains("lookahead"));
    }
  }

  // An install at 37 gets the two columns, null on the reps it already had.
  @Test
  public void testTheUpgradeAddsThePairTimesToOldReps() {
    SQLiteDatabase old = SQLiteDatabase.create(null);
    try {
      old.execSQL("CREATE TABLE " + DB.TABLE_DRILL_REP + "(" + DB.COL_DRILL_REP_DRILL_ID
          + " INTEGER NOT NULL, " + DB.COL_DRILL_REP_CASE + " TEXT NOT NULL)");
      old.execSQL("INSERT INTO " + DB.TABLE_DRILL_REP + " VALUES (1, 'pll_ga')");

      DBUpgradeScripts.addDrillRepPairTimes(old);

      Cursor cursor = old.rawQuery("SELECT " + DB.COL_DRILL_REP_PAIR_ONE + ", "
          + DB.COL_DRILL_REP_PAUSE + " FROM " + DB.TABLE_DRILL_REP, null);
      assertTrue(cursor.moveToFirst());
      assertTrue(cursor.isNull(0));
      assertTrue(cursor.isNull(1));
      cursor.close();
    } finally {
      old.close();
    }
  }

  // The two kinds of rep are in tables of their own, and neither answers for the other.
  @Test
  public void testDrillCrossRepsAreKeptApartFromCaseReps() {
    deleteDrills();
    long crossDrill = provider.addDrill(drill("cross", 2));
    provider.addDrillCrossRep(crossDrill, crossRep(0, 9, 6, true));
    provider.addDrillCrossRep(crossDrill, crossRep(1, 7, 7, true));

    assertEquals(0, provider.getDrillCaseReps(crossDrill).size());
    List<DrillCrossRep> reps = provider.getDrillCrossReps(crossDrill);
    assertEquals(2, reps.size());
    assertEquals("D", reps.get(0).getFace());
    assertEquals(4, reps.get(0).getTargetEdges());
    assertEquals(9, reps.get(0).getMoveCount());
    assertEquals(6, reps.get(0).getOptimalLength());
    assertEquals(3, reps.get(0).getExtraMoves());
    assertEquals(0, reps.get(1).getExtraMoves());
    assertEquals(0, provider.getDrillCaseStatistics(50).size()); // and in no case tally either
  }

  @Test
  public void testOldCrossRepsMigrateToFourEdges() {
    try (SQLiteDatabase db = SQLiteDatabase.create(null)) {
      db.execSQL("CREATE TABLE drill_cross_rep (move_count INTEGER)");
      db.execSQL("INSERT INTO drill_cross_rep VALUES (7)");
      DBUpgradeScripts.addCrossTargetEdges(db);
      try (Cursor row = db.rawQuery("SELECT move_count, target_edges FROM drill_cross_rep", null)) {
        assertTrue(row.moveToFirst());
        assertEquals(7, row.getInt(0));
        assertEquals(4, row.getInt(1));
      }
    }
  }

  @Test
  public void testPartialCrossRetainsTargetAndScore() {
    deleteDrills();
    for (int edges = 2; edges <= 3; edges++) {
      long id = provider.addDrill(drill("cross", 1));
      provider.addDrillCrossRep(id, new DrillCrossRep(0, "F", SCRAMBLE, "R@0", 1200, 0, 1,
          0, true, false, edges));
      provider.setDrillCrossRepOptimalLength(id, 0, 1);
      DrillCrossRep saved = provider.getDrillCrossReps(id).get(0);
      assertEquals(edges, saved.getTargetEdges());
      assertEquals(1, saved.getOptimalLength());
      assertTrue(saved.isBuilt());
    }
  }

  // A search that lands after its rep fills the length in rather than leaving the row unwritten.
  @Test
  public void testACrossRepTakesItsOptimalLengthLate() {
    deleteDrills();
    long drillId = provider.addDrill(drill("cross", 1));
    provider.addDrillCrossRep(drillId, crossRep(0, 8, 0, true));
    assertEquals(0, provider.getDrillCrossReps(drillId).get(0).getOptimalLength());

    provider.setDrillCrossRepOptimalLength(drillId, 0, 5);
    assertEquals(5, provider.getDrillCrossReps(drillId).get(0).getOptimalLength());
    assertEquals(3, provider.getDrillCrossReps(drillId).get(0).getExtraMoves());
  }

  // A drill stopped at rep 1 of 20 is a result, and how it stopped is part of it.
  @Test
  public void testADrillReportsRepsDoneAgainstRepsAskedAndHowItEnded() {
    deleteDrills();
    long stopped = provider.addDrill(drill("case_execution", 20));
    provider.addDrillCaseRep(stopped, caseRep(0, "pll_ga", 900, 1400, 13, 0, false, false));
    provider.endDrill(stopped, DrillEnd.STOPPED);

    List<DrillRecord> drills = provider.getDrills(10);
    assertEquals(1, drills.size());
    assertEquals(20, drills.get(0).getRepsAsked());
    assertEquals(1, drills.get(0).getRepsCompleted());
    assertEquals(DrillEnd.STOPPED, drills.get(0).getEnd());
    assertEquals("local-test", drills.get(0).getSpecId());
    assertTrue(drills.get(0).getSpec().contains("spec_version"));
  }

  // An app killed mid-drill never writes an ending, which is not the same as being walked out of.
  @Test
  public void testADrillNeverEndedHasNoEnding() {
    deleteDrills();
    long drillId = provider.addDrill(drill("case_execution", 20));
    provider.addDrillCaseRep(drillId, caseRep(0, "pll_ga", 900, 1400, 13, 0, false, false));

    assertNull(provider.getDrills(10).get(0).getEnd());
  }

  @Test
  public void testDrillCaseStatisticsTallyPerCase() {
    deleteDrills();
    long drillId = provider.addDrill(drill("case_execution", 3));
    provider.addDrillCaseRep(drillId, caseRep(0, "pll_ga", 1000, 2000, 13, 0, false, false));
    provider.addDrillCaseRep(drillId, caseRep(1, "pll_ga", 500, 1500, 13, 0, false, false));
    provider.addDrillCaseRep(drillId, caseRep(2, "pll_t", 400, 1100, 11, 0, false, false));

    List<StepStats> stats = provider.getDrillCaseStatistics(50);
    assertEquals(2, stats.size());
    assertEquals("pll_ga", stats.get(0).getCode());
    assertEquals(2, stats.get(0).getCount());
    assertEquals(2500, stats.get(0).getMeanMs());
    assertEquals(750, stats.get(0).getMeanRecognitionMs());
    assertEquals(2000, stats.get(0).getBestMs());
    assertEquals("pll_t", stats.get(1).getCode());
    assertEquals(1, stats.get(1).getCount());
  }

  // None is a measurement of the case: one was never finished, one was finished with the answer on
  // screen, and one was recognised a second time off a position the user had already read.
  @Test
  public void testDrillCaseStatisticsLeaveOutAbandonedRevealedAndRestartedReps() {
    deleteDrills();
    long drillId = provider.addDrill(drill("case_execution", 4));
    provider.addDrillCaseRep(drillId, caseRep(0, "pll_ga", 1000, 2000, 13, 0, false, false));
    provider.addDrillCaseRep(drillId, caseRep(1, "pll_ga", 9000, 9000, 40, 0, false, true));
    provider.addDrillCaseRep(drillId, caseRep(2, "pll_ga", 8000, 8000, 30, 0, true, false));
    // A restarted one, and the shape it comes in: a recognition of nothing, since the position was
    // read on the attempt before, next to an execution that says nothing is wrong with the case.
    provider.addDrillCaseRep(drillId, caseRep(3, "pll_ga", 50, 2000, 13, 1, false, false));

    List<StepStats> stats = provider.getDrillCaseStatistics(50);
    assertEquals(1, stats.size());
    assertEquals(1, stats.get(0).getCount());
    assertEquals(3000, stats.get(0).getMeanMs());
    assertEquals(1000, stats.get(0).getMeanRecognitionMs()); // and not the 525 the restart makes it
  }

  @Test
  public void testDrillCaseStatisticsReadOnlyTheLastDrillsOfTheWindow() {
    deleteDrills();
    long older = provider.addDrill(drill("case_execution", 1, 1000));
    provider.addDrillCaseRep(older, caseRep(0, "pll_ga", 4000, 4000, 13, 0, false, false));
    long newer = provider.addDrill(drill("case_execution", 1, 2000));
    provider.addDrillCaseRep(newer, caseRep(0, "pll_ga", 500, 1500, 13, 0, false, false));

    assertEquals(2, provider.getDrillCaseStatistics(50).get(0).getCount());
    List<StepStats> window = provider.getDrillCaseStatistics(1);
    assertEquals(1, window.get(0).getCount());
    assertEquals(2000, window.get(0).getMeanMs()); // the recent one, not the 8000
  }

  // A cross drill has no case reps, so it must not eat a place in the window either.
  @Test
  public void testDrillCaseStatisticsWindowSkipsDrillsWithNoCaseReps() {
    deleteDrills();
    long older = provider.addDrill(drill("case_execution", 1, 1000));
    provider.addDrillCaseRep(older, caseRep(0, "pll_ga", 1000, 2000, 13, 0, false, false));
    long between = provider.addDrill(drill("cross", 1, 2000));
    provider.addDrillCrossRep(between, crossRep(0, 8, 6, true));

    List<StepStats> window = provider.getDrillCaseStatistics(1);
    assertEquals(1, window.size());
    assertEquals(1, window.get(0).getCount()); // the case drill, not the cross drill's empty place
  }

  /**
   * The constraint the whole shape rests on. Twenty G perms would drag the PLL family mean toward
   * G, and that mean is the baseline every case in the solve statistics is measured against, so a
   * drill that improved the numbers by polluting them would be worse than no drill.
   */
  @Test
  public void testDrillRepsNeverReachTheSolveHistoryOrItsStatistics() {
    provider.deleteHistory();
    deleteDrills();
    saveCubeSolve(CubeMethod.CFOP, null, step("cross", 2000, 500), step("pll_ga", 3000, 1000));
    SolveAverages before = provider.getSolveAverages(solveType1);
    int solvesBefore = provider.getSolvesCount(solveType1);

    long drillId = provider.addDrill(drill("case_execution", 20));
    for (int i = 0; i < 20; i++) {
      provider.addDrillCaseRep(drillId, caseRep(i, "pll_ga", 200, 400, 13, 0, false, false));
    }

    assertEquals(solvesBefore, provider.getSolvesCount(solveType1));
    assertEquals(before.getAvgOfLifetime(),
        provider.getSolveAverages(solveType1).getAvgOfLifetime());
    assertEquals(1, provider.getHistory(solveType1, null).getSolveTimes().size());

    MethodStatistics stats = provider.getMethodStatistics(solveType1, CubeMethod.CFOP, 50);
    assertEquals(1, stats.getSolveCount());
    assertEquals(1, stats.getFamily("pll").getCount());
    assertEquals(3000, stats.getFamily("pll").getMeanMs()); // untouched by the twenty at 600
  }

  // A rep the user threw out for being junk stays on the row, and leaves every figure. Flagged
  // rather than deleted so it can be put back, and so a coach can still see what was pruned.
  @Test
  public void testAThrownOutRepIsReadBackFlaggedAndLeavesTheTally() {
    deleteDrills();
    long drillId = provider.addDrill(drill("case_execution", 2));
    provider.addDrillCaseRep(drillId, caseRep(0, "pll_ga", 1000, 2000, 13, 0, false, false));
    provider.addDrillCaseRep(drillId, caseRep(1, "pll_ga", 9000, 9000, 40, 0, false, false));

    provider.setDrillCaseRepDeleted(drillId, 1, true);

    List<DrillCaseRep> reps = provider.getDrillCaseReps(drillId);
    assertEquals(2, reps.size()); // still there, so it can be shown struck out and put back
    assertFalse(reps.get(0).isDeleted());
    assertTrue(reps.get(1).isDeleted());

    List<StepStats> stats = provider.getDrillCaseStatistics(50);
    assertEquals(1, stats.get(0).getCount());
    assertEquals(3000, stats.get(0).getMeanMs()); // the 18000 is gone from the mean
    assertEquals(1, provider.getDrills(10).get(0).getRepsCompleted());
  }

  @Test
  public void testARepPutBackCountsAgain() {
    deleteDrills();
    long drillId = provider.addDrill(drill("case_execution", 1));
    provider.addDrillCaseRep(drillId, caseRep(0, "pll_ga", 1000, 2000, 13, 0, false, false));

    provider.setDrillCaseRepDeleted(drillId, 0, true);
    assertEquals(0, provider.getDrillCaseStatistics(50).size());

    provider.setDrillCaseRepDeleted(drillId, 0, false);
    assertEquals(1, provider.getDrillCaseStatistics(50).get(0).getCount());
  }

  // A drill pruned to nothing keeps its row and reads as zero done, and must not eat a place in
  // the window either: it has no rep left to say anything about a case.
  @Test
  public void testADrillPrunedToNothingLeavesTheWindow() {
    deleteDrills();
    long older = provider.addDrill(drill("case_execution", 1, 1000));
    provider.addDrillCaseRep(older, caseRep(0, "pll_ga", 1000, 2000, 13, 0, false, false));
    long newer = provider.addDrill(drill("case_execution", 1, 2000));
    provider.addDrillCaseRep(newer, caseRep(0, "pll_ga", 9000, 9000, 40, 0, false, false));
    provider.setDrillCaseRepDeleted(newer, 0, true);

    List<DrillRecord> drills = provider.getDrills(10);
    assertEquals(2, drills.size());
    assertEquals(0, drills.get(0).getRepsCompleted()); // the newer one, emptied but still a row

    List<StepStats> window = provider.getDrillCaseStatistics(1);
    assertEquals(1, window.size());
    assertEquals(3000, window.get(0).getMeanMs()); // the older drill, not the emptied one's place
  }

  // The tally the drill stats screen is drawn from, over a stretch of time rather than a count of
  // drills, and carrying the slowest rep as well as the quickest.
  @Test
  public void testDrillCaseStatsTallyBothEndsOfEachCase() {
    deleteDrills();
    long drillId = provider.addDrill(drill("case_execution", 3));
    provider.addDrillCaseRep(drillId, caseRep(0, "pll_ga", 1000, 2000, 13, 0, false, false));
    provider.addDrillCaseRep(drillId, caseRep(1, "pll_ga", 500, 1500, 13, 0, false, false));
    provider.addDrillCaseRep(drillId, caseRep(2, "oll_21", 400, 1100, 11, 0, false, false));

    List<DrillCaseStats> stats = provider.getDrillCaseStats(0);
    assertEquals(2, stats.size());
    assertEquals("oll_21", stats.get(0).getCaseCode()); // ordered by code, families and all
    assertEquals("pll_ga", stats.get(1).getCaseCode());
    assertEquals(2, stats.get(1).getCount());
    assertEquals(2500, stats.get(1).getMeanMs());
    assertEquals(750, stats.get(1).getMeanRecognitionMs());
    assertEquals(1750, stats.get(1).getMeanExecutionMs());
    assertEquals(2000, stats.get(1).getBestMs());
    assertEquals(3000, stats.get(1).getWorstMs());
    assertEquals(500, stats.get(1).getStdDevMs()); // 2000 and 3000, each 500 off the mean
  }

  @Test
  public void testDrillCaseStatsReadOnlyTheDrillsInTheWindow() {
    deleteDrills();
    long older = provider.addDrill(drill("case_execution", 1, 1000));
    provider.addDrillCaseRep(older, caseRep(0, "pll_ga", 4000, 4000, 13, 0, false, false));
    long newer = provider.addDrill(drill("case_execution", 1, 2000));
    provider.addDrillCaseRep(newer, caseRep(0, "pll_ga", 500, 1500, 13, 0, false, false));

    assertEquals(2, provider.getDrillCaseStats(0).get(0).getCount());
    List<DrillCaseStats> window = provider.getDrillCaseStats(1500);
    assertEquals(1, window.size());
    assertEquals(2000, window.get(0).getMeanMs()); // the recent one, not the 8000
  }

  // The same four the older tally leaves out, for the same reason: none measured the case.
  @Test
  public void testDrillCaseStatsLeaveOutTheRepsThatMeasuredNothing() {
    deleteDrills();
    long drillId = provider.addDrill(drill("case_execution", 5));
    provider.addDrillCaseRep(drillId, caseRep(0, "pll_ga", 1000, 2000, 13, 0, false, false));
    provider.addDrillCaseRep(drillId, caseRep(1, "pll_ga", 9000, 9000, 40, 0, false, true));
    provider.addDrillCaseRep(drillId, caseRep(2, "pll_ga", 8000, 8000, 30, 0, true, false));
    provider.addDrillCaseRep(drillId, caseRep(3, "pll_ga", 7000, 7000, 30, 0, false, false));
    provider.addDrillCaseRep(drillId, caseRep(4, "pll_ga", 50, 9000, 30, 2, false, false));
    provider.setDrillCaseRepDeleted(drillId, 3, true);

    List<DrillCaseStats> stats = provider.getDrillCaseStats(0);
    assertEquals(1, stats.size());
    assertEquals(1, stats.get(0).getCount());
    assertEquals(3000, stats.get(0).getWorstMs()); // the three wild ones are in no end of it
  }

  // Every attempt at one case, whichever drill it was done in, newest first. The pruned ones are
  // missing and the ones that measured nothing are not: a case given up on twice is an answer.
  @Test
  public void testDrillCaseAttemptsGatherOneCaseAcrossDrills() {
    deleteDrills();
    long older = provider.addDrill(drill("case_execution", 2, 1000));
    provider.addDrillCaseRep(older, caseRep(0, "pll_ga", 1000, 2000, 13, 0, false, false));
    provider.addDrillCaseRep(older, caseRep(1, "pll_t", 400, 1100, 11, 0, false, false));
    long newer = provider.addDrill(drill("case_execution", 2, 2000));
    provider.addDrillCaseRep(newer, caseRep(0, "pll_ga", 500, 1500, 13, 2, false, true));
    provider.addDrillCaseRep(newer, caseRep(1, "pll_ga", 800, 900, 13, 0, false, false));
    provider.setDrillCaseRepDeleted(newer, 1, true);

    List<DrillCaseAttempt> attempts = provider.getDrillCaseAttempts("pll_ga", 0);
    assertEquals(2, attempts.size()); // the thrown-out one is gone, the abandoned one is not
    assertEquals(newer, attempts.get(0).getDrillId());
    assertEquals(2000, attempts.get(0).getTimestamp());
    assertTrue(attempts.get(0).getRep().isAbandoned());
    assertEquals(2, attempts.get(0).getRep().getResetCount());
    assertFalse(attempts.get(0).isCounted());
    assertEquals(older, attempts.get(1).getDrillId());
    assertEquals(3000, attempts.get(1).getRep().getTotalMs());
    assertTrue(attempts.get(1).isCounted());
  }

  @Test
  public void testDrillCaseAttemptsReadOnlyTheirOwnCaseAndWindow() {
    deleteDrills();
    long older = provider.addDrill(drill("case_execution", 1, 1000));
    provider.addDrillCaseRep(older, caseRep(0, "pll_ga", 1000, 2000, 13, 0, false, false));
    long newer = provider.addDrill(drill("case_execution", 1, 2000));
    provider.addDrillCaseRep(newer, caseRep(0, "pll_ga", 500, 1500, 13, 0, false, false));

    assertEquals(1, provider.getDrillCaseAttempts("pll_ga", 1500).size());
    assertEquals(0, provider.getDrillCaseAttempts("oll_21", 0).size());
  }

  private DrillRecord drill(String type, int repsAsked) {
    return drill(type, repsAsked, 5000);
  }

  private DrillRecord drill(String type, int repsAsked, long timestamp) {
    String spec = "{\"spec_version\":2,\"id\":\"local-test\",\"type\":\"" + type + "\",\"reps\":"
        + repsAsked + ",\"unknown_later_field\":\"kept\"}";
    return new DrillRecord(timestamp, spec, "local-test", type, repsAsked);
  }

  /** A case drill dealing from the first {@code pool} OLLs. */
  private DrillRecord drillOfCases(int pool) {
    StringBuilder cases = new StringBuilder();
    for (int i = 1; i <= pool; i++) {
      cases.append(i > 1 ? "," : "").append("\"oll_").append(i).append('"');
    }
    String spec = "{\"spec_version\":2,\"id\":\"local-test\",\"type\":\"case_execution\","
        + "\"delivery\":\"virtual\",\"cases\":[" + cases + "],\"reps\":30}";
    return new DrillRecord(5000, spec, "local-test", "case_execution", 30);
  }

  private DrillCaseRep caseRep(int position, String caseCode, long recognitionMs, long executionMs,
      int moveCount, int resetCount, boolean revealed, boolean abandoned) {
    return new DrillCaseRep(position, caseCode, SCRAMBLE, "R@0 U'@200", recognitionMs, executionMs,
        moveCount, resetCount, revealed, abandoned, false);
  }

  private DrillCaseRep lookAheadRep(int position, long beforeMs, long executionMs, Long pairOneMs,
      Long pauseMs) {
    return new DrillCaseRep(position, DB.DRILL_REP_LOOKAHEAD_CASE, SCRAMBLE, "R@0 U'@200",
        beforeMs, executionMs, 20, 0, false, false, false).withPairTimes(pairOneMs, pauseMs);
  }

  private DrillCrossRep crossRep(int position, int moveCount, int optimalLength, boolean built) {
    return new DrillCrossRep(position, "D", SCRAMBLE, "R@0 U'@200", 2500, 1800, moveCount,
        optimalLength, built, false);
  }

  private List<String> knowledgeCodes() {
    List<String> codes = new ArrayList<String>();
    for (CaseKnowledge stepCase : CaseKnowledgeStore.read(service.getWritableDatabase())) {
      codes.add(stepCase.getCode() + ":" + stepCase.getStatus().code());
    }
    return codes;
  }

  private CaseKnowledge.Status knowledgeOf(String code) {
    for (CaseKnowledge stepCase : CaseKnowledgeStore.read(service.getWritableDatabase())) {
      if (stepCase.getCode().equals(code)) {
        return stepCase.getStatus();
      }
    }
    return null;
  }

  /** A case solved in the given number of algorithms, which is what says whether it is known. A
   * step is only recorded in parts where it took more than one, so one algorithm carries none. */
  private SolveStep lastLayer(String name, int algorithms) {
    List<SolveStep> parts = new ArrayList<SolveStep>();
    for (int i = 0; algorithms > 1 && i < algorithms; i++) {
      parts.add(subStep(i, name.startsWith("oll") ? "ollalg_45" : "alg_ub", 1000, 300));
    }
    return new SolveStep(stepIndexOf(name), name, 500, 1500, parts);
  }

  /** Drills outlive a test otherwise: their tables are nobody's history and deleteHistory misses them. */
  private void deleteDrills() {
    service.getWritableDatabase().delete(DB.TABLE_DRILL_REP, null, null);
    service.getWritableDatabase().delete(DB.TABLE_DRILL_CROSS_REP, null, null);
    service.getWritableDatabase().delete(DB.TABLE_DRILL, null, null);
  }

  private SolveStep step(String name, long totalMs, long recognitionMs) {
    return new SolveStep(stepIndexOf(name), name, recognitionMs, totalMs - recognitionMs,
        new ArrayList<SolveStep>());
  }

  private SolveStep subStep(int index, String name, long totalMs, long recognitionMs) {
    return new SolveStep(index, name, recognitionMs, totalMs - recognitionMs,
        new ArrayList<SolveStep>());
  }

  /** Where CFOP's steps sit, so a step reads back under the index the detector would have given it. */
  private int stepIndexOf(String name) {
    if (name.startsWith("f2l")) {
      return 1;
    } else if (name.startsWith("oll")) {
      return 2;
    } else if (name.startsWith("pll")) {
      return 3;
    }
    return 0;
  }

  private SolveAverages saveTimes(long time, int count) {
    SolveAverages averages = null;
    for (int i = 0; i < count; i++) {
      averages = saveTime(time);
    }
    return averages;
  }

  private SolveAverages saveTime(long time) {
    return saveTime(time, solveType1);
  }

  private SolveAverages saveTime(long time, SolveType solveType) {
    SolveTime st = new SolveTime();
    st.setScramble(SCRAMBLE);
    st.setTimestamp(100 + (timeCpt++));
    st.setSolveType(solveType);
    st.setTime(time);
    return provider.saveTime(st);
  }

  private SolveAverages saveTime(long time, long timestamp) {
    SolveTime st = new SolveTime();
    st.setScramble(SCRAMBLE);
    st.setTimestamp(timestamp);
    st.setSolveType(solveType1);
    st.setTime(time);
    return provider.saveTime(st);
  }

  private SolveAverages saveStepTimes(long... times) {
    SolveTime st = new SolveTime();
    st.setScramble(SCRAMBLE);
    st.setTimestamp(100 + (timeCpt++));
    st.setSolveType(solveTypeSteps);
    long sum = 0;
    Long[] t = new Long[times.length];
    for (int i = 0; i < times.length; i++) {
      t[i] = times[i];
      sum += t[i];
    }
    st.setTime(sum);
    st.setStepsTimes(t);
    return provider.saveTime(st);
  }

  private SolveTime getFirstTime() {
    List<SolveTime> times = getPagedHistory(solveType1).getSolveTimes();
    Assert.assertTrue(times != null && times.size() > 0);
    return times.get(times.size() - 1);
  }

  private SolveTime getLastTime() {
    List<SolveTime> times = getPagedHistory(solveType1).getSolveTimes();
    Assert.assertTrue(times != null && times.size() > 0);
    return times.get(0);
  }

  private List<SolveTime> getWholeHistory() {
    return provider.getHistoryTimes(solveType1, System.currentTimeMillis(), true, null, TimesSort.TIMESTAMP);
  }

  private SolveHistory getPagedHistory(SolveType solveType) {
    return provider.getPagedHistory(solveType, TimesSort.TIMESTAMP);
  }

  private SolveHistory getPagedHistory(SolveType solveType, TimesSort timesSort) {
    return provider.getPagedHistory(solveType, timesSort);
  }

  private SolveHistory getPagedHistory(SolveType solveType, long from) {
    return provider.getPagedHistory(solveType, from, TimesSort.TIMESTAMP);
  }

  private SolveHistory getPagedHistory(SolveType solveType, TimesSort timesSort, long from) {
    return provider.getPagedHistory(solveType, from, timesSort);
  }

  private void assertAvgEquals(Integer avg5, Integer avg12, Integer avg50, Integer avg100, Integer avgLifetime,
                               Integer best5, Integer best12, Integer best50, Integer best100, Integer bestLifetime, SolveAverages averages) {
    Long lavg5 = (avg5 == null) ? null : Long.valueOf(avg5);
    Long lavg12 = (avg12 == null) ? null : Long.valueOf(avg12);
    Long lavg50 = (avg50 == null) ? null : Long.valueOf(avg50);
    Long lavg100 = (avg100 == null) ? null : Long.valueOf(avg100);
    Long lavgLifetime = (avgLifetime == null) ? null : Long.valueOf(avgLifetime);
    Long lbest5 = (best5 == null) ? null : Long.valueOf(best5);
    Long lbest12 = (best12 == null) ? null : Long.valueOf(best12);
    Long lbest50 = (best50 == null) ? null : Long.valueOf(best50);
    Long lbest100 = (best100 == null) ? null : Long.valueOf(best100);
    Long lbestLifetime = (bestLifetime == null) ? null : Long.valueOf(bestLifetime);
    Assert.assertEquals(new SolveAverages(lavg5, lavg12, lavg50, lavg100, lavgLifetime, lbest5, lbest12, lbest50, lbest100, lbestLifetime), averages);
  }

  private void assertFrequencyDataEquals(FrequencyData frequencyData, long day, int solvesCount) {
    assertEquals(day, frequencyData.getDay());
    assertEquals(solvesCount, frequencyData.getSolvesCount());
  }

  private void assertSolveTimeAveragesEquals(Integer avg5, Integer avg12, Integer avg50, Integer avg100, SolveTimeAverages sta) {
    Assert.assertNotNull(sta);
    Assert.assertEquals((avg5 == null) ? null : Long.valueOf(avg5), sta.getAvgOf5());
    Assert.assertEquals((avg12 == null) ? null : Long.valueOf(avg12), sta.getAvgOf12());
    Assert.assertEquals((avg50 == null) ? null : Long.valueOf(avg50), sta.getAvgOf50());
    Assert.assertEquals((avg100 == null) ? null : Long.valueOf(avg100), sta.getAvgOf100());
  }

  private void assertStepsEquals(List<Long> averages, long... values) {
    assertNotNull(averages);
    assertEquals(values.length, averages.size());
    for (int i = 0; i < averages.size(); i++) {
      assertEquals(values[i], averages.get(i).longValue());
    }
  }

}
