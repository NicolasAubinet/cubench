package com.cube.nanotimer;

import android.app.Application;
import android.content.Context;
import com.cube.nanotimer.cube.SmartCubeAutoConnect;
import com.cube.nanotimer.cube.SmartCubeManager;
import com.cube.nanotimer.cube.SolveReinterpreter;
import com.cube.nanotimer.gui.MainScreenActivity;
import com.cube.nanotimer.gui.widget.ReleaseNotes;
import com.cube.nanotimer.scrambler.ScramblerService;
import com.cube.nanotimer.scrambler.randomstate.RandomStateGenEvent;
import com.cube.nanotimer.scrambler.randomstate.RandomStateGenEvent.State;
import com.cube.nanotimer.scrambler.randomstate.RandomStateGenListener;
import com.cube.nanotimer.services.Service;
import com.cube.nanotimer.services.ServiceImpl;
import com.cube.nanotimer.services.db.DataCallback;
import com.cube.nanotimer.session.CaseKnowledge;
import com.cube.nanotimer.util.coach.CoachBilling;
import com.cube.nanotimer.util.coach.CoachPlanWorker;
import com.cube.nanotimer.util.coach.CoachPlans;
import com.cube.nanotimer.util.usage.UsageShares;
import com.cube.nanotimer.util.usage.UsageSharing;
import com.cube.nanotimer.util.helper.GUIUtils;
import com.cube.nanotimer.util.helper.Utils;
import com.cube.nanotimer.vo.CubeMethod;
import com.cube.nanotimer.vo.CubeType;
import com.cube.nanotimer.vo.ScrambleType;
import com.cube.nanotimer.vo.SolveTime;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public enum App {
  INSTANCE;

  private Context context;
  private Service service;
  private boolean appGUILaunched;
  private DynamicTranslations dynamicTranslations;
  private SoundManager soundManager;

  private static final int SCRAMBLE_NOTIF_ID = 1;
  /** Bumped to time the stored PLL drill reps again: 1 took their final AUF out. */
  private static final int PLL_DRILL_REPS_VERSION = 1;

  public Context getContext() {
    return context;
  }

  public void setContext(Context context) {
    init(context, false);
  }

  public void setApplicationContext(Context context) { // called from broadcast receiver
    init(context, true);
  }

  /** Synchronized: the coach's job and the first screen can both start the app, on two threads. */
  private synchronized void init(Context context, boolean fromService) {
    boolean appStarted = (this.context == null);
    if (appStarted || !fromService) {
      this.context = context;
    }

    if (appStarted) { // app started (either from GUI or from service)
      service = ServiceImpl.getInstance(context);
      Options.INSTANCE.setContext(context);
      ScramblerService.INSTANCE.init(context);
      SmartCubeManager.INSTANCE.init(context);
      SmartCubeAutoConnect.INSTANCE.init((Application) context.getApplicationContext());
      initRandomStateGenListener(context);

      refreshCaseKnowledge();
      retimePllDrillReps();
      rereadCfopSolves();
      rereadRouxSolves();

      if (dynamicTranslations == null) {
        dynamicTranslations = new DynamicTranslations();
        dynamicTranslations.init(context);
      }
      CoachPlans.refresh(null);

      if (soundManager == null) {
        soundManager = new SoundManager();
        soundManager.init();
      }
    }

    if (!appGUILaunched && !fromService) { // app GUI started
      appGUILaunched(context);
    }
  }

  /**
   * Reads every case's status back once after the rule that works them out has changed. The statuses
   * are a cache of the solves and drill reps behind them, refreshed a case at a time as that case
   * comes up again, so nothing else would ever revisit a case the solver has not met since. It is
   * one query per case over the history and happens on the service's thread, once per install of a
   * build that changed the rule.
   */
  private void refreshCaseKnowledge() {
    if (Options.INSTANCE.getCaseKnowledgeRuleVersion() == CaseKnowledge.RULE_VERSION) {
      return;
    }
    // Clears from before they were stored live only in the learned list, so they go in first.
    getService().refreshCaseKnowledge(new ArrayList<String>(Options.INSTANCE.getLearnedCases()),
        new DataCallback<Void>() {
          @Override
          public void onData(Void data) {
            // Only once it has been read back, so a run killed part way through does it again.
            Options.INSTANCE.setCaseKnowledgeRuleVersion(CaseKnowledge.RULE_VERSION);
          }
        });
  }

  /**
   * Reads the stored CFOP solves again once after the way they are read has changed, so the method
   * figures, which come from the stored rows, follow. Off the main thread and in one transaction,
   * and marked done only once written, so a run killed part way through starts over.
   */
  private void rereadCfopSolves() {
    if (Options.INSTANCE.getCfopReadingVersion() == SolveReinterpreter.CFOP_READING_VERSION) {
      return;
    }
    getService().getSmartcubeSolves(CubeMethod.CFOP, new DataCallback<List<SolveTime>>() {
      @Override
      public void onData(List<SolveTime> solves) {
        List<SolveTime> rewritten = SolveReinterpreter.refresh(solves, CubeMethod.CFOP);
        getService().saveSmartcubeBreakdowns(rewritten, new DataCallback<Void>() {
          @Override
          public void onData(Void data) {
            Options.INSTANCE.setCfopReadingVersion(SolveReinterpreter.CFOP_READING_VERSION);
          }
        });
      }
    });
  }

  /** Times the PLL drill reps stored before a case was timed without its final AUF, once. */
  private void retimePllDrillReps() {
    if (Options.INSTANCE.getPllDrillRepsVersion() == PLL_DRILL_REPS_VERSION) {
      return;
    }
    getService().refreshPllDrillReps(new DataCallback<Void>() {
      @Override
      public void onData(Void data) {
        Options.INSTANCE.setPllDrillRepsVersion(PLL_DRILL_REPS_VERSION);
      }
    });
  }

  /** As {@link #rereadCfopSolves}, for Roux. */
  private void rereadRouxSolves() {
    if (Options.INSTANCE.getRouxReadingVersion() == SolveReinterpreter.ROUX_READING_VERSION) {
      return;
    }
    getService().getSmartcubeSolves(CubeMethod.ROUX, new DataCallback<List<SolveTime>>() {
      @Override
      public void onData(List<SolveTime> solves) {
        List<SolveTime> rewritten = SolveReinterpreter.refresh(solves, CubeMethod.ROUX);
        getService().saveSmartcubeBreakdowns(rewritten, new DataCallback<Void>() {
          @Override
          public void onData(Void data) {
            Options.INSTANCE.setRouxReadingVersion(SolveReinterpreter.ROUX_READING_VERSION);
          }
        });
      }
    });
  }

  private void appGUILaunched(Context context) {
    appGUILaunched = true;
    AppLaunchStats.appLaunched(context);
    ReleaseNotes.appLaunched(context);
    fillScrambleCaches();
    CoachPlanWorker.onAppStart(context);
    CoachBilling.onAppStart(context);
    UsageSharing.schedule(context);
    final Context appContext = context.getApplicationContext();
    new Thread(new Runnable() {
      @Override
      public void run() {
        UsageShares.load(appContext);
      }
    }, "usage-shares").start();
  }

  /** Only once a screen is up: the coach's job starts the app too, and has no use for scrambles. */
  private void fillScrambleCaches() {
    getService().getAllUsedScrambleTypes(new DataCallback<Map<CubeType, List<ScrambleType>>>() {
      @Override
      public void onData(Map<CubeType, List<ScrambleType>> data) {
        for (Map.Entry<CubeType, List<ScrambleType>> locEntry : data.entrySet()) {
          CubeType cubeType = locEntry.getKey();
          for (ScrambleType scrambleType : locEntry.getValue()) {
            cubeType.addUsedScrambleType(scrambleType);
          }
        }
        ScramblerService.INSTANCE.checkScrambleCaches();
      }
    });
  }

  private void initRandomStateGenListener(final Context context) {
    RandomStateGenListener randomStateGenListener = new RandomStateGenListener() {
      @Override
      public void onStateUpdate(RandomStateGenEvent event) {
        String title = context.getString(R.string.scrambles_being_generated, event.getCubeTypeName());
        if (event.getState() == State.PREPARING) {
          GUIUtils.showNotification(context, SCRAMBLE_NOTIF_ID, title, context.getString(R.string.preparing_generation), MainScreenActivity.class);
        } else if (event.getState() == State.GENERATING) {
          String text = context.getString(R.string.generating_scramble, event.getCurScramble(), event.getTotalToGenerate());
          ScrambleType scrambleType = event.getScrambleType();
          if (scrambleType != null && !event.getScrambleType().isDefault()) {
            text += " (" + Utils.toScrambleTypeLocalizedName(context, scrambleType) + ")";
          }
          GUIUtils.showNotification(context, SCRAMBLE_NOTIF_ID, title, text, MainScreenActivity.class);
        } else if (event.getState() == State.IDLE) {
          GUIUtils.hideNotification(context, SCRAMBLE_NOTIF_ID);
        }
      }
    };
    ScramblerService.INSTANCE.addRandomStateGenListener(randomStateGenListener);
  }

  public Service getService() {
    return service;
  }

  public boolean isProEnabled() {
    return ProChecker.getProState(context) == ProChecker.ProState.ENABLED;
  }

  public DynamicTranslations getDynamicTranslations() {
    return dynamicTranslations;
  }

  public SoundManager getSoundManager() {
    return soundManager;
  }
}
