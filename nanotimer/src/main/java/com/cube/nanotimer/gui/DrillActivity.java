package com.cube.nanotimer.gui;

import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.SystemClock;
import android.text.SpannableString;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentResultListener;

import com.cube.nanotimer.App;
import com.cube.nanotimer.Options;
import com.cube.nanotimer.R;
import com.cube.nanotimer.cube.AlgorithmFollower;
import com.cube.nanotimer.cube.CaseFlags;
import com.cube.nanotimer.cube.CubePatternFormat;
import com.cube.nanotimer.cube.CubeStickering;
import com.cube.nanotimer.cube.RepRotations;
import com.cube.nanotimer.cube.SmartCubeManager;
import com.cube.nanotimer.cube.PairSightings;
import com.cube.nanotimer.services.db.DataCallback;
import com.cube.nanotimer.smartcube.drill.AlgorithmTimes;
import com.cube.nanotimer.smartcube.drill.CaseTally;
import com.cube.nanotimer.smartcube.drill.DailyRun;
import com.cube.nanotimer.util.coach.CoachClient;
import com.cube.nanotimer.util.coach.CoachDaily;
import com.cube.nanotimer.smartcube.drill.DrillRep;
import com.cube.nanotimer.smartcube.drill.DrillRepOrder;
import com.cube.nanotimer.smartcube.drill.DrillSession;
import com.cube.nanotimer.smartcube.drill.DrillRuns;
import com.cube.nanotimer.smartcube.drill.LayerRotation;
import com.cube.nanotimer.smartcube.drill.PairSighting;
import com.cube.nanotimer.smartcube.drill.PairWeights;
import com.cube.nanotimer.smartcube.step.CaseAlgorithms;
import com.cube.nanotimer.smartcube.step.CmllCases;
import com.cube.nanotimer.smartcube.step.LastLayerCaseNames;
import com.cube.nanotimer.smartcube.step.LastLayerDiagram;
import com.cube.nanotimer.smartcube.step.LastLayerScrambles;
import com.cube.nanotimer.vo.SolveType;
import com.cube.nanotimer.vo.StepStats;
import com.cube.nanotimer.drill.DrillSpec;
import com.cube.nanotimer.gui.widget.CoachDailyView;
import com.cube.nanotimer.gui.widget.DrillCasePips;
import com.cube.nanotimer.gui.widget.DrillOutcomeStrip;
import com.cube.nanotimer.gui.widget.DrillCaseTable;
import com.cube.nanotimer.gui.widget.DrillLiveCells;
import com.cube.nanotimer.gui.widget.DrillRunningLayout;
import com.cube.nanotimer.gui.widget.LastLayerCaseView;
import com.cube.nanotimer.gui.widget.StepCardBackground;
import com.cube.nanotimer.gui.widget.cases.CaseSheet;
import com.cube.nanotimer.smartcube.model.CubeMove;
import com.cube.nanotimer.smartcube.model.CubeOrientation;
import com.cube.nanotimer.smartcube.model.CubeRotation;
import com.cube.nanotimer.smartcube.model.CubeState;
import com.cube.nanotimer.util.FormatterService;
import com.cube.nanotimer.util.helper.DialogUtils;
import com.cube.nanotimer.util.ScrambleFormatterService;
import com.cube.nanotimer.util.helper.Utils;
import com.cube.nanotimer.util.usage.UsageShares;
import com.cube.nanotimer.gui.widget.GroupLearnedPanel;
import com.cube.nanotimer.gui.widget.SetLearnedPanel;
import com.cube.nanotimer.session.CaseKnowledge;
import com.cube.nanotimer.step.LastLayerAlgorithms;
import com.cube.nanotimer.step.OllShapes;
import com.cube.nanotimer.vo.CaseHistory;
import com.cube.nanotimer.util.view.DrillRepFlourish;
import com.cube.nanotimer.util.view.DrillRepPause;
import com.cube.nanotimer.util.view.LearningAlgorithmFade;
import com.cube.nanotimer.util.view.PracticeOfferPulse;
import com.cube.nanotimer.util.view.HalfTurnHint;
import com.cube.nanotimer.util.view.ScrambleFollowAnimator;
import com.cube.nanotimer.util.view.DrillControlLabels;
import com.cube.nanotimer.util.view.DrillRepParts;
import com.cube.nanotimer.util.view.DrillSplitBarView;
import com.cube.nanotimer.util.view.StepPalette;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Runs a case drill: the case stands on the screen's cube, the smart cube is only the input, and the
 * user's own cube ends up scrambled, which is expected and needs nothing done about it.
 *
 * <p><b>There is no control that starts or stops a rep, and none may be added.</b> The cube reports
 * both ends of one: a rep begins when the case is put up and ends the moment
 * {@code CubieCube.isSolved} comes back true. Case after case with nothing to press is most of what
 * makes this feel unlike a scramble list. Neither button is an exception: one spends the rep in
 * front of the user, the other deals it again.
 *
 * <p><b>The case on screen is never named.</b> Naming it would hand over the answer, and a
 * recognition drill would be timing reading instead. A case is named once its rep is over, beside
 * that rep's time, and goes again with the case it belongs to: left standing into the next rep it
 * reads as naming the case being worked, which is the thing this screen is careful about. It
 * belongs beside the time and nowhere else, since set under the cube at headline size it read as a
 * caption for the cube, and so again as the name of the case being looked at.
 */
public class DrillActivity extends DrillScreenActivity implements DrillCaseTable.Listener {

  /** The drill to run, as its JSON text. */
  public static final String EXTRA_SPEC = "drillSpec";

  /**
   * The face to deal the last layer onto, as its letter. Not on the spec: which colour a solver
   * finishes on is theirs, and a drill prescribed from outside has no way of knowing it.
   */
  public static final String EXTRA_LAYER_FACE = "drillLayerFace";

  /** The slots an F2L pair drill deals into, as a String[] of slot codes. Optional: all four. */
  public static final String EXTRA_PAIR_SLOTS = "drillPairSlots";

  /** The solve type whose recent solves lean an F2L pair drill's draw. Optional. */
  public static final String EXTRA_SOLVE_TYPE = "drillSolveType";

  /** The coach's daily drill as {@link DailyRun#toJson} wrote it, dealt block by block. Optional. */
  public static final String EXTRA_DAILY = "drillDaily";

  /** Runs only the spec's one case's choose step, and closes the screen when it is left. */
  private static final String EXTRA_CHOOSE_ONLY = "drillChooseOnly";

  /**
   * How long the solved cube stays up before the next case replaces it.
   *
   * <p>The length of the green beat, so the wash lands on the case it belongs to rather than over
   * its successor. The rep's line is not on this clock: it outlives its case and only stands back
   * when the next one is dealt, because one beat is not long enough to read. The timing does not
   * care either way, since recognition runs from when the next case is <em>shown</em>, so the hold
   * is charged to nobody.
   */
  private static final long REP_HOLD_MS = DrillRepFlourish.PLAY_BEAT_MS;
  /** The least a titled pause holds for, even with the pause between cases turned off. */
  private static final long TITLED_PAUSE_MS = 2000;
  /** Daily rep times believed (as the coach holds them), outside a break; each new one's weight. */
  private static final long DAILY_REP_MIN_MS = 3000;
  private static final long DAILY_REP_MAX_MS = 30_000;
  private static final double DAILY_PACE_WEIGHT = 0.2;
  /** Drills read for a case's usual drill recognition, and the reps it needs to have one. */
  private static final int DAILY_BASELINE_DRILLS = 50;
  private static final int DAILY_BASELINE_REPS = 3;
  /** Gyro readings taken either side of a back-slot rep, for the poses at its two ends. */
  private static final long ROTATION_LEAD_MS = 500;
  /** How far back the grip a back-slot case is dealt into is read, so a settling reading can't win. */
  private static final long GRIP_READ_MS = 1000;

  /** The family a case belongs to, which is the colour its name is written in everywhere. */
  private static final String FAMILY_OLL = "oll_";

  private DrillSession session;
  /** How the daily drill deals and what it has come to, or null for any other drill. */
  private DailyRun dailyRun;
  /** A coach drill's earlier runs as this one began, or null for a drill that keeps none. */
  private DrillRuns runsAtStart;
  /** The solve type the daily drill is kept for, and its reps dealt before this run. */
  private int dailySolveTypeId = -1;
  private int dailyBefore;
  private long lastDailyRepAt; // when the previous daily rep ended, to time the next one
  /** The day's progress as this run found it, for the reps a prune leaves to be read again. */
  private String dailyAtStart;
  /** What this drill is called, for the summary once the bar that named it has gone. */
  private String label;
  /** The face the user finishes on, which is the one the drawn cube has to stand on. */
  private String layerFace;
  /** The one family this drill deals, whose colour the meter and the mean cell are written in. */
  private int familyHue;
  /** A case still to clear, on a coach drill's summary: a faint wash of the drill's colour. */
  private static final int UNCLEARED_ALPHA = 0x10;

  /** The whole rep line, since the beat scales it and the hold is posted to it. */
  private View lastRepRow;
  private View repWash;
  /** The pause between cases, and the tap that ends it. */
  private DrillRepPause repPause;
  private View pauseSkip;
  /** The finished rep's split, for the pause's dial; empty for a skipped rep. */
  private List<DrillRepParts.Part> lastRepParts = new ArrayList<DrillRepParts.Part>();
  /** A coach drill's cases, its verdict on a rep, and where that rep's time went. */
  private DrillCasePips casePips;
  private TextView repVerdict;
  private DrillSplitBarView repSplit;
  /** The rep the line is about, which the case bars ring; null before one or after practice. */
  private DrillRep lastRep;
  /** The offer to practise a case just turned off its list, and the case it is for. */
  private TextView practiceOffer;
  private String offeredCase;
  /** A coach subscriber gets the offer in every drill, not only in the coach's own. */
  private boolean coachAccess;
  private TextView practiceAlgorithm;
  /** The algorithm line with its case picture, shown and faded as one. */
  private View practiceAlgorithmRow;
  private LastLayerCaseView practiceCasePicture;
  /** Brings a learning drill's faded algorithm back for the rep up, at the cost of its run. */
  private Button showAlg;
  /** Whether the rep up had its algorithm brought back. */
  private boolean shownThisRep;
  /** Whether the cube carries a grey mask the next case may have to take off. */
  private boolean stickered;
  /**
   * A learning drill's cases with no algorithm kept yet, each chosen for before the first rep. The
   * case is practised meanwhile, so whichever algorithm is tapped can be tried on the cube.
   */
  private final List<String> toChoose = new ArrayList<String>();
  private int chooseIndex;
  /** The case being chosen for, the algorithm it starts on, and the one being tried; null outside. */
  private String choosing;
  private String firstAlgorithm;
  private String tryingAlgorithm;
  /** Choosing from the drill (Alg or the offer), rather than at a learning drill's start. */
  private boolean choosingToPractise;
  /** Opened for one case's choose step alone, from outside any drill. */
  private boolean chooseOnly;
  private LinearLayout chooseList;
  /** Greys the practised algorithm's moves as they are turned; null where there is none to follow. */
  private AlgorithmFollower algorithmFollower;
  private ScrambleFollowAnimator algorithmAnimator;
  private HalfTurnHint halfTurnHint;
  /** The scramble's own face: an algorithm being followed reads like a scramble being turned. */
  private Typeface algorithmFace;
  private Button skip;
  /** For a coach learning drill: the cases the solves know, those cleared here, a group to fete. */
  private final Set<String> knownCases = new HashSet<String>();
  private final Set<String> clearedHere = new HashSet<String>();
  private String groupToCelebrate;
  private SetLearnedPanel.Family setToCelebrate;
  /** Back leaves practice for the drill rather than ending the drill. */
  private final OnBackPressedCallback practiceBack = new OnBackPressedCallback(false) {
    @Override
    public void handleOnBackPressed() {
      if (!choosingToPractise) {
        // A learning drill's choose step: back ends the drill, summed up if a rep was solved
        stopHold();
        clearChoosing();
        session.endPractice();
        setChoosing(false);
        setEnabled(false);
        getOnBackPressedDispatcher().onBackPressed();
        return;
      }
      endChoosing();
    }
  };

  /**
   * The choose step for one case on its own: its algorithms tried on the cube, the moves followed,
   * until one is kept or the screen is left. Nothing is recorded, as with any look-up.
   *
   * @param caseCode an OLL, PLL or F2L pair case, for which {@link #hasAlgorithmToTry} holds
   */
  public static Intent chooseFor(Context context, String caseCode) {
    Intent intent = new Intent(context, DrillActivity.class);
    intent.putExtra(EXTRA_LAYER_FACE, DrillSetupActivity.layerFace().name());
    intent.putExtra(EXTRA_RECORDING, false);
    intent.putExtra(EXTRA_CHOOSE_ONLY, true);
    intent.putExtra(EXTRA_SPEC, new DrillSpec("local-choose",
        CaseAlgorithms.isPair(caseCode) ? DrillSpec.Type.F2L_PAIR : DrillSpec.Type.CASE_EXECUTION,
        DrillSpec.Delivery.VIRTUAL, Collections.singletonList(caseCode),
        DrillSpec.Selection.ROUND_ROBIN, 1, 0, null).toJson());
    return intent;
  }

  /** Whether a case has an algorithm for its choose step to start on, outside a learning drill. */
  public static boolean hasAlgorithmToTry(String caseCode) {
    return Options.INSTANCE.getCaseAlgorithm(caseCode) != null
        || !CaseAlgorithms.shown(caseCode).isEmpty();
  }

  @Override
  protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    setContentView(R.layout.drill_screen);
    bindDrillScreen();
    CoachClient coachClient = CoachClient.configured(this);
    coachAccess = coachClient != null && coachClient.hasAccess();

    lastRepRow = findViewById(R.id.llDrillLastRep);
    repWash = findViewById(R.id.drillRepWash);
    repPause = new DrillRepPause(findViewById(R.id.drillPauseScrim),
        findViewById(R.id.wvDrillCube), findViewById(R.id.flDrillLastRepStage),
        findViewById(R.id.tvDrillLastRepName), findViewById(R.id.tvDrillLastRep),
        new View[] {findViewById(R.id.vDrillRepSplit), findViewById(R.id.tvDrillLastRepSplit)},
        findViewById(R.id.tvDrillPauseTitle), findViewById(R.id.vDrillPauseDial));
    pauseSkip = findViewById(R.id.drillPauseSkip);
    pauseSkip.setOnClickListener(new View.OnClickListener() {
      @Override
      public void onClick(View v) {
        endPause(false);
      }
    });
    // The practice offer shows during the pause, under the catcher: a tap on it is still the offer's
    pauseSkip.setOnTouchListener(new View.OnTouchListener() {
      @Override
      public boolean onTouch(View v, MotionEvent event) {
        if (practiceOffer.getVisibility() != View.VISIBLE || !isOn(practiceOffer, event)) {
          return false;
        }
        if (event.getActionMasked() == MotionEvent.ACTION_UP) {
          practiceOffer.performClick();
        }
        return true;
      }
    });
    casePips = findViewById(R.id.vDrillCasePips);
    repVerdict = findViewById(R.id.tvDrillLastRepVerdict);
    repSplit = findViewById(R.id.vDrillRepSplit);
    casePips.setBars(true);
    practiceOffer = findViewById(R.id.tvDrillPracticeOffer);
    practiceAlgorithm = findViewById(R.id.tvDrillPracticeAlg);
    algorithmFace = Typeface.createFromAsset(getAssets(), "fonts/JetBrainsMono-Medium.ttf");
    practiceAlgorithm.setTypeface(algorithmFace);
    practiceAlgorithm.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
    practiceAlgorithmRow = findViewById(R.id.llDrillPracticeAlg);
    practiceCasePicture = findViewById(R.id.cvDrillPracticeCase);
    showAlg = findViewById(R.id.btDrillShowAlg);
    showAlg.setOnClickListener(new View.OnClickListener() {
      @Override
      public void onClick(View v) {
        showAlgorithmAgain();
      }
    });
    chooseList = findViewById(R.id.llDrillChoose);
    findViewById(R.id.btDrillUseThis).setOnClickListener(new View.OnClickListener() {
      @Override
      public void onClick(View v) {
        useTriedAlgorithm();
      }
    });
    Button chooseReset = findViewById(R.id.btDrillChooseReset);
    chooseReset.setOnClickListener(new View.OnClickListener() {
      @Override
      public void onClick(View v) {
        resetRep();
      }
    });
    algorithmAnimator = new ScrambleFollowAnimator(practiceAlgorithm);
    halfTurnHint = new HalfTurnHint(practiceAlgorithm, this::showAlgorithmProgress);
    Drawable bulb = ContextCompat.getDrawable(this, R.drawable.ic_case_idea).mutate();
    bulb.setTint(ContextCompat.getColor(this, R.color.on_accent));
    int bulbSize = getResources().getDimensionPixelSize(R.dimen.drill_practice_offer_icon);
    bulb.setBounds(0, 0, bulbSize, bulbSize);
    practiceOffer.setCompoundDrawables(bulb, null, null, null);
    practiceOffer.setOnClickListener(new View.OnClickListener() {
      @Override
      public void onClick(View v) {
        enterPractice();
      }
    });
    getOnBackPressedDispatcher().addCallback(this, practiceBack);
    getSupportFragmentManager().setFragmentResultListener(CaseSheet.FLAGS_CHANGED,
        this, new FragmentResultListener() {
          @Override
          public void onFragmentResult(String key, Bundle result) {
            if (choosing != null) {
              // A star or a typed algorithm in the popup is the one tried next.
              String starred = Options.INSTANCE.getCaseAlgorithm(choosing);
              if (starred != null) {
                tryingAlgorithm = starred;
                session.setPracticeAlgorithm(starred);
              }
              buildChooseRows();
            }
            showPracticeAlgorithm(); // a pick in the case popup is the algorithm practised
            if (session != null && session.getSpec().isLearning()) {
              teachAll(); // and the one a learning drill teaches
            }
          }
        });
    getSupportFragmentManager().registerFragmentLifecycleCallbacks(
        new FragmentManager.FragmentLifecycleCallbacks() {
          @Override
          public void onFragmentViewDestroyed(FragmentManager fm, Fragment f) {
            if (f instanceof CaseSheet) {
              restartPractice();
            }
          }
        }, false);

    skip = findViewById(R.id.btDrillSkip);
    skip.setOnClickListener(new View.OnClickListener() {
      @Override
      public void onClick(View v) {
        DrillRep rep = session == null ? null : session.abandon();
        if (rep != null) {
          onRepFinished(rep);
        }
      }
    });
    // The three controls, each with its icon
    DrillControlLabels.apply(
        new Button[] {findViewById(R.id.btDrillAlgorithm), findViewById(R.id.btDrillReset), skip},
        new int[] {R.drawable.ic_drill_alg, R.drawable.ic_drill_reset, R.drawable.ic_drill_skip},
        new int[] {R.string.drill_case_algorithm, R.string.drill_reset, R.string.drill_skip});
    findViewById(R.id.btDrillAlgorithm).setOnClickListener(new View.OnClickListener() {
      @Override
      public void onClick(View v) {
        showAlgorithms();
      }
    });
    findViewById(R.id.btDrillReset).setOnClickListener(new View.OnClickListener() {
      @Override
      public void onClick(View v) {
        resetRep();
      }
    });
    findViewById(R.id.btDrillDone).setOnClickListener(new View.OnClickListener() {
      @Override
      public void onClick(View v) {
        finish();
      }
    });

    String json = getIntent().getStringExtra(EXTRA_SPEC);
    DrillSpec spec;
    try {
      // Refused rather than replaced: running a different drill from the one that was sent would
      // report reps against a prescription nobody made.
      spec = DrillSpec.fromJson(json);
    } catch (RuntimeException e) {
      showUnavailable(getString(R.string.drill_spec_unreadable));
      return;
    }
    // A pair's code names no step family, so F2L's colour is asked for by name.
    boolean lookAhead = spec.getType() == DrillSpec.Type.F2L_LOOKAHEAD;
    familyHue = StepPalette.cfop(this).colorFor(spec.getType() == DrillSpec.Type.F2L_PAIR
        || spec.getType() == DrillSpec.Type.F2L_BACK_SLOT || lookAhead ? "f2l"
        : spec.getCases().isEmpty() ? null : spec.getCases().get(0));
    if (lookAhead) {
      findViewById(R.id.btDrillAlgorithm).setVisibility(View.GONE); // two pairs, no one algorithm
    }
    label = spec.getLabel() == null ? getString(R.string.drill_title) : spec.getLabel();
    setTitle(label);
    layerFace = getIntent().getStringExtra(EXTRA_LAYER_FACE);
    chooseOnly = getIntent().getBooleanExtra(EXTRA_CHOOSE_ONLY, false);
    SolveType solveType = (SolveType) getIntent().getSerializableExtra(EXTRA_SOLVE_TYPE);
    if (spec.getType() == DrillSpec.Type.F2L_PAIR && solveType != null) {
      loadPairWeights(spec, solveType);
    } else {
      begin(spec, spec.getType() == DrillSpec.Type.F2L_PAIR
          ? PairWeights.of(spec, null) : null);
    }
  }

  /** The pairs' recent solves lean the draw and pick the opening, so the session waits for them. */
  private void loadPairWeights(final DrillSpec spec, SolveType solveType) {
    PairSightings.read(solveType, new DataCallback<List<PairSighting>>() {
      @Override
      public void onData(final List<PairSighting> sightings) {
        runOnUiThread(new Runnable() {
          @Override
          public void run() {
            if (!isFinishing()) {
              begin(spec, PairWeights.of(spec, sightings));
            }
          }
        });
      }
    });
  }

  private void begin(DrillSpec spec, Map<String, Long> weights) {
    session = new DrillSession(spec, Utils.getRandom(), weights, layerFace);
    session.setPairSlots(getIntent().getStringArrayExtra(EXTRA_PAIR_SLOTS));
    String daily = getIntent().getStringExtra(EXTRA_DAILY);
    if (daily != null) {
      dailyRun = new DailyRun(DailyRun.dealable(DailyRun.parse(daily), session.getCases()));
      SolveType type = (SolveType) getIntent().getSerializableExtra(EXTRA_SOLVE_TYPE);
      dailySolveTypeId = type == null ? -1 : type.getId();
      dailyAtStart = type == null ? null : CoachDaily.progress(type);
      dailyRun.restore(dailyAtStart); // a day left part way picks up there
      dailyBefore = dailyRun.getRepsDealt();
      session.setDealer(dailyRun);
      loadDailyBaselines();
    }
    if (!chooseOnly) {
      Set<String> learned = Options.INSTANCE.getLearnedCases();
      learned.addAll(Options.INSTANCE.getLearnedPairCases());
      session.keepRunCases(learned);
    }
    runsAtStart = null;
    if (daily == null && !chooseOnly && DrillRuns.applies(spec)) {
      runsAtStart = DrillRuns.of(spec,
          Options.INSTANCE.getDrillRuns(runsSolveTypeId(), spec.getId()));
      session.orderFromRuns(runsAtStart);
    }
    if (spec.getType() == DrillSpec.Type.F2L_BACK_SLOT) {
      final char layer = layerFace == null ? 'U' : layerFace.charAt(0);
      session.setRotationReader((moves, shownHostMs, skewMs) -> {
        CubeMove last = moves.get(moves.size() - 1);
        long lastMs = last.getHostTimestampMs() != null ? last.getHostTimestampMs()
            : last.getCubeTimestampMs() + skewMs;
        return RepRotations.rotated(moves, shownHostMs, skewMs,
            SmartCubeManager.INSTANCE.getOrientationsBetween(shownHostMs - ROTATION_LEAD_MS,
                lastMs + ROTATION_LEAD_MS), layer);
      });
      session.setGripReader(() -> {
        long now = System.currentTimeMillis();
        return cube.gripOver(now - GRIP_READ_MS, now);
      });
    }
    initRecording(spec);
    hidePracticeOffer();
    if (spec.isLearning()) {
      teachAll();
      if (spec.isFromCoach()) {
        loadKnownCases();
      }
      collectCasesToChoose();
    }
    if (chooseOnly) {
      toChoose.addAll(spec.getCases());
    }

    if (!session.isRunnable()) {
      showUnavailable(getString(R.string.drill_no_known_cases));
      return;
    }
    if (spec.retiresCases()) {
      useCaseProgress();
    }
    startWhenCubeConnected();
  }

  /**
   * The first case is queued before the page is up rather than waited for: the view holds it and
   * draws it as its first frame, so the drill never opens on a solved cube it then replaces.
   */
  @Override
  protected void startDrill() {
    if (!toChoose.isEmpty()) {
      chooseNext();
      return;
    }
    nextRep();
  }

  @Override
  protected void onDestroy() {
    super.onDestroy();
    stopHold();
    DrillRepFlourish.cancel(repWash, lastRepRow);
  }

  @Override
  protected boolean isDrillRunning() {
    return session != null;
  }

  /** A skipped rep or a practice one solves nothing the summary could report. */
  @Override
  protected boolean hasSolvedRep() {
    for (DrillRep rep : session.getReps()) {
      if (!rep.isAbandoned()) {
        return true;
      }
    }
    return false;
  }

  /** The case is on screen, which is where the first rep's recognition runs from. */
  @Override
  protected void onCaseVisible() {
    caseShown();
  }

  /** An untouched case is timed from now, so the pause is not read as recognition. */
  @Override
  protected void onCubeBack() {
    if (cubeReady && session.getCurrentCase() != null && session.getMovesSoFar().isEmpty()) {
      caseShown();
    }
  }

  @Override
  protected boolean standsOnMat() {
    return true;
  }

  /** The layer being drilled stays on top. */
  @Override
  protected char straightenUpFace() {
    return layerFace == null || layerFace.isEmpty() ? 'U' : layerFace.charAt(0);
  }

  /**
   * The layer stands on top, the way the user is holding their own cube.
   *
   * <p>A case is dealt in the colours' own frame, where white is up whatever colour its owner
   * finishes on, so a last layer on yellow was drawn on the underside of a cube whose top face was
   * a solved white. On a cube with a gyroscope the grip answers this and the page ignores what is
   * asked here; on one without, nothing says how it is held and this is the whole of the answer.
   */
  @Override
  protected CubeOrientation restingRotation() {
    CubeRotation rotation = CubeRotation.byNotation(LayerRotation.toTop(layerFace));
    return rotation == null ? null : rotation.quaternion();
  }

  /**
   * The state the cube says it is really in. A turn it made without reporting is recovered here,
   * and the case is drawn again from where that leaves it: a QiYi drops a state change during fast
   * slices, and the drill that missed one drew a scrambled cube for the rest of the rep and never
   * saw the case solved however well it was.
   */
  @Override
  public void onState(CubeState state) {
    if (!cubeReady || finished || session == null) {
      return;
    }
    boolean between = session.getCurrentCase() == null;
    DrillSession.Correction correction = session.onState(state);
    if (between) {
      if (session.hasCarriedTurns()) {
        showNextCaseNow(); // a turn missed between practice reps starts the next one too
      }
      return;
    }
    if (!correction.isRepaired()) {
      return;
    }
    cube.setState(CubePatternFormat.format(session.getFacelets()));
    if (algorithmFollower != null && isAlgorithmUp()) {
      algorithmFollower.onMissed(correction.getMissed()); // or it reads the next turns as slips
      showAlgorithmProgress();
    }
    if (correction.getRep() != null) {
      onRepFinished(correction.getRep());
    }
  }

  /**
   * A turn made before the case is on screen is dropped, not queued. Both cubes here miss it
   * equally, so they stay in step, and the physical cube's own state never mattered; timing a rep
   * against a case the user could not yet see would.
   *
   * <p>Not in practice: the same case comes next, so a turn during the beat is the next rep
   * started. It ends the beat and goes onto that rep's case.
   */
  @Override
  public void onMove(CubeMove move) {
    if (!cubeReady || finished || session == null) {
      return;
    }
    if (session.getCurrentCase() == null) {
      if (session.isCarrying()) {
        session.onMove(move); // kept for the next practice rep
        showNextCaseNow();
      }
      return;
    }
    if (session.isFromBeforeTheCase(move)) {
      // The previous case's turn delivered late: neither the case nor its algorithm has it
      session.onMove(move);
      return;
    }
    hidePracticeOffer(); // turning the next case is the answer to the offer
    cube.addMove(move.getNotation());
    if (algorithmFollower != null && isAlgorithmUp()) {
      algorithmFollower.onMove(move);
      showAlgorithmProgress();
    }
    DrillRep rep = session.onMove(move);
    if (rep != null) {
      onRepFinished(rep);
    }
  }

  /**
   * Holds the solved cube for a beat before the next case goes up.
   *
   * <p>Not decoration. A case that was replaced the instant it was solved read as though the user
   * had done something wrong, because the only thing they saw was the cube changing under them. The
   * beat costs them nothing: recognition runs from when the next case is <em>shown</em>, so the
   * hold is charged to nobody.
   */
  private void onRepFinished(DrillRep rep) {
    updateHeadingBetweenReps();
    recorder.record(rep);
    if (runsAtStart != null) {
      // Saved rep by rep, so a run left part way still moves the next one on.
      Options.INSTANCE.setDrillRuns(runsSolveTypeId(), session.getSpec().getId(),
          runsAtStart.after(session.getSpec(), session.getReps()).toText());
    }
    if (dailyRun != null) {
      dailyRun.record(rep);
      if (dailySolveTypeId >= 0 && !rep.isPractice()) {
        Options.INSTANCE.setCoachDailyProgress(dailySolveTypeId, dailyRun.progressJson());
        timeDailyRep();
      } else if (rep.isPractice()) {
        lastDailyRepAt = 0; // the next daily rep would carry the practice in its time
      }
    }
    if (!rep.isPractice()) {
      countAttempt(dailyRun != null && dailyRun.isDone());
    }
    noteLearned(rep);
    AlgorithmTimes.Verdict timed = noteChooseTime(rep);
    showAlg.setVisibility(View.GONE); // no case is up during the beat; the next one brings it back
    if (session.getSpec().retiresCases() && !rep.isPractice()) {
      refreshCaseProgress(); // during the beat, so the dot fills beside the rep that earned it
    }
    showLastRep(rep, timed);
    if (!session.getSpec().retiresCases() && !rep.isPractice()) {
      showRepStrip(session.getReps().size() - 1);
    }
    colourRepTime(rep);
    offerPractice(rep);
    // No wash for a rep that was skipped: nothing was solved to dwell on. The hold stays, since
    // what the user could not place is the one thing worth reading off a skipped rep, and the line
    // goes with the case.
    if (isOverTarget(rep)) {
      DrillRepFlourish.playQuietly(repWash, lastRepRow); // green would contradict the red verdict
    } else if (!rep.isAbandoned()) {
      DrillRepFlourish.play(repWash, lastRepRow);
    }
    holdThenNext();
  }

  /** Folds the time since the previous daily rep into the solver's pace, a break left out. */
  private void timeDailyRep() {
    long now = SystemClock.elapsedRealtime();
    if (lastDailyRepAt > 0) {
      long repMs = now - lastDailyRepAt;
      if (repMs >= DAILY_REP_MIN_MS && repMs <= DAILY_REP_MAX_MS) {
        long pace = Options.INSTANCE.getCoachDailyRepMs();
        Options.INSTANCE.setCoachDailyRepMs(Math.round(pace + (repMs - pace) * DAILY_PACE_WEIGHT));
      }
    }
    lastDailyRepAt = now;
  }

  /** The solve type a coach drill's runs are kept under: two plans can share a drill's id. */
  private int runsSolveTypeId() {
    SolveType type = (SolveType) getIntent().getSerializableExtra(EXTRA_SOLVE_TYPE);
    return type == null ? -1 : type.getId();
  }

  /** A counted coach-drill rep that missed its case's target. */
  private boolean isOverTarget(DrillRep rep) {
    DrillSpec spec = session.getSpec();
    return spec.retiresCases() && !spec.isLearning() && !rep.isPractice() && !rep.isAbandoned()
        && CaseTally.isClean(rep) && !session.getTally().isWin(rep);
  }

  private void holdThenNext() {
    String next = dailyRun == null || session.getPracticeCase() != null ? null : dailyRun.next();
    if (next != null && dailyRun.opensBlock(next)) {
      // Never mixed: a change of family gets a titled pause, whatever the setting.
      pauseThenNext(getString(R.string.coach_daily_next,
          Utils.toSmartCubeStepLocalizedName(this, dailyRun.blockOf(next).getFamily(), 0)));
      return;
    }
    pauseThenNext(null);
  }

  /** The reps this run will take: the spec's, or what is left of the day as dealing stands. */
  private int plannedReps() {
    return dailyRun == null ? session.getSpec().getReps() : dailyRun.repsPlanned() - dailyBefore;
  }

  /** The daily drill's block, how far into it, and why the case is here, under the title. */
  private void showDailyProgress() {
    String code = session.getCurrentCase();
    if (dailyRun == null || code == null || session.getPracticeCase() != null
        || getSupportActionBar() == null) {
      return;
    }
    DailyRun.Block block = dailyRun.blockOf(code);
    DailyRun.Entry entry = dailyRun.entry(code);
    if (block == null || entry == null) {
      return;
    }
    getSupportActionBar().setSubtitle(getString(R.string.coach_daily_progress,
        Utils.toSmartCubeStepLocalizedName(this, block.getFamily(), 0),
        dailyRun.repInBlock(block), dailyRun.repsInBlock(block))
        + " · " + CoachDailyView.reason(this, entry, " "));
  }

  /** What the day came to: cases, clean reps, and what slipped. */
  private CharSequence dailySummary() {
    StringBuilder note = new StringBuilder(getString(R.string.coach_daily_summary,
        dailyRun.getCasesDealt(), dailyRun.getCleanReps(), dailyRun.getRepsDealt()));
    if (!dailyRun.getSlipped().isEmpty()) {
      note.append(' ').append(getString(R.string.coach_daily_summary_slipped,
          caseNames(dailyRun.getSlipped())));
    }
    return note;
  }

  private String caseNames(List<String> codes) {
    List<String> names = new ArrayList<String>();
    for (String code : codes) {
      names.add(Utils.toSmartCubeCaseHeadline(this, code));
    }
    return joined(names);
  }

  /**
   * Holds the finished rep: the short beat with the pause off or in the choose step, else the pause.
   * A title forces a pause, for a change of block.
   */
  private void pauseThenNext(CharSequence title) {
    stopHold();
    long pauseMs = Options.INSTANCE.getDrillPauseMs();
    if (title == null && (pauseMs <= 0 || session.getPracticeCase() != null)) {
      lastRepRow.postDelayed(showNextCase, REP_HOLD_MS);
      return;
    }
    long holdMs = title == null ? pauseMs : Math.max(pauseMs, TITLED_PAUSE_MS);
    repPause.enter(title, holdMs, lastRepParts);
    pauseSkip.setVisibility(View.VISIBLE);
    lastRepRow.postDelayed(endPauseOnTime, holdMs);
  }

  private final Runnable endPauseOnTime = new Runnable() {
    @Override
    public void run() {
      endPause(false);
    }
  };

  private static boolean isOn(View view, MotionEvent event) {
    int[] at = new int[2];
    view.getLocationOnScreen(at);
    float x = event.getRawX() - at[0];
    float y = event.getRawY() - at[1];
    return x >= 0 && y >= 0 && x < view.getWidth() && y < view.getHeight();
  }

  /** Ends the pause: the next case is dealt once the cube is clear, or at once for a turn. */
  private void endPause(boolean now) {
    lastRepRow.removeCallbacks(endPauseOnTime);
    pauseSkip.setVisibility(View.GONE);
    repPause.leave(showNextCase, now);
  }

  /** Stops whatever holds the finished rep, without dealing the next case. */
  private void stopHold() {
    lastRepRow.removeCallbacks(showNextCase);
    lastRepRow.removeCallbacks(endPauseOnTime);
    pauseSkip.setVisibility(View.GONE);
    repPause.cancel();
  }

  /** Ends the beat or the pause early, for a practice rep the user has already started turning. */
  private void showNextCaseNow() {
    if (repPause.isActive()) {
      endPause(true);
      return;
    }
    lastRepRow.removeCallbacks(showNextCase);
    showNextCase.run();
  }

  /** With the pause on, the rep's time in its colour against the drill so far, as on the strip. */
  private void colourRepTime(DrillRep rep) {
    if (Options.INSTANCE.getDrillPauseMs() <= 0 || session.getSpec().retiresCases()
        || rep.isPractice() || rep.isAbandoned()) {
      return;
    }
    DrillOutcomeStrip strip = findViewById(R.id.vDrillRepStrip);
    ((TextView) findViewById(R.id.tvDrillLastRep))
        .setTextColor(strip.colorOfRep(session.getReps().size() - 1));
  }

  private final Runnable showNextCase = new Runnable() {
    @Override
    public void run() {
      if (setToCelebrate != null) {
        celebrateSet(setToCelebrate);
        return;
      }
      if (groupToCelebrate != null) {
        celebrate(groupToCelebrate);
        return;
      }
      nextRep();
    }
  };

  /** Every case a learning drill teaches, against the algorithm the screen shows for it. */
  private void teachAll() {
    if (!teachesAlgorithm()) {
      return;
    }
    for (String code : session.getCases()) {
      session.setTaughtAlgorithm(code, learningAlgorithm(code));
    }
  }

  /** Each case's usual recognition in drills, against which the daily drill finds a slow rep. */
  private void loadDailyBaselines() {
    App.INSTANCE.getService().getDrillCaseStatistics(DAILY_BASELINE_DRILLS,
        new DataCallback<List<StepStats>>() {
          @Override
          public void onData(List<StepStats> stats) {
            final Map<String, Long> usual = new HashMap<String, Long>();
            for (StepStats one : stats) {
              if (one.getCount() >= DAILY_BASELINE_REPS) {
                usual.put(one.getCode(), one.getMeanRecognitionMs());
              }
            }
            runOnUiThread(new Runnable() {
              @Override
              public void run() {
                if (dailyRun != null) {
                  dailyRun.setUsualRecognition(usual);
                }
              }
            });
          }
        });
  }

  /** The cases the solves say are learned, read once for a shape group's completion. */
  private void loadKnownCases() {
    App.INSTANCE.getService().getCaseHistory(0, new DataCallback<CaseHistory>() {
      @Override
      public void onData(final CaseHistory history) {
        runOnUiThread(new Runnable() {
          @Override
          public void run() {
            for (CaseKnowledge known : history.getCases()) {
              if (known.getStatus() != null && known.getStatus().isLearned()) {
                knownCases.add(known.getCode());
              }
            }
          }
        });
      }
    });
  }

  /**
   * A case a learning drill has just cleared counts as learned from now on, stored as evidence of
   * it being known. In a coach drill, a newly learned case that completes its shape group, or the
   * whole OLL or PLL set, is celebrated once the rep's beat is over.
   */
  private void noteLearned(DrillRep rep) {
    String code = rep.getCaseCode();
    if (!session.getSpec().isLearning() || rep.isPractice() || !session.isRetired(code)
        || !clearedHere.add(code)) {
      return;
    }
    boolean wasLearned = learnedCases().contains(code); // a review case completes nothing new
    // The learn order these feed is OLL and PLL only; a pair is kept apart, for the next run.
    if (CaseAlgorithms.isPair(code)) {
      Options.INSTANCE.addLearnedPairCase(code);
    } else {
      Options.INSTANCE.addLearnedCase(code);
      Options.INSTANCE.dropFromLearnPick(code);
      App.INSTANCE.getService().recordCaseCleared(code, null);
    }
    if (!session.getSpec().isFromCoach() || wasLearned) {
      return;
    }
    String group = OllShapes.groupOf(code);
    Set<String> learned = learnedCases();
    SetLearnedPanel.Family family = SetLearnedPanel.familyOf(code);
    if (family != null
        && !Options.INSTANCE.isGroupCelebrated(SetLearnedPanel.celebratedKey(family))
        && learned.containsAll(SetLearnedPanel.casesOf(family))) {
      setToCelebrate = family;
      if (group != null) {
        Options.INSTANCE.setGroupCelebrated(group); // the whole set's screen stands in for it
      }
      return;
    }
    if (group != null && !Options.INSTANCE.isGroupCelebrated(group)
        && learned.containsAll(OllShapes.casesOf(group))) {
      groupToCelebrate = group;
    }
  }

  private Set<String> learnedCases() {
    Set<String> learned = new HashSet<String>(knownCases);
    learned.addAll(Options.INSTANCE.getLearnedCases());
    return learned;
  }

  private void celebrateSet(SetLearnedPanel.Family family) {
    setToCelebrate = null;
    groupToCelebrate = null;
    Options.INSTANCE.setGroupCelebrated(SetLearnedPanel.celebratedKey(family));
    SetLearnedPanel.show(this, family, SetLearnedPanel.casesOf(family),
        SetLearnedPanel.otherSetLearned(family, learnedCases()), new Runnable() {
          @Override
          public void run() {
            if (!finished && !isFinishing()) {
              nextRep();
            }
          }
        });
  }

  private void celebrate(String group) {
    groupToCelebrate = null;
    Options.INSTANCE.setGroupCelebrated(group);
    GroupLearnedPanel.show(this, group, learnedCases(), new Runnable() {
      @Override
      public void run() {
        if (!finished && !isFinishing()) {
          nextRep();
        }
      }
    });
  }

  /**
   * Deals the same case again, for one botched by a slip rather than by not knowing it. Spends no
   * rep, and there is no hold: the user is waiting on the case they asked to have back.
   */
  private void resetRep() {
    if (session.getCurrentCase() == null) {
      return; // between reps, with the finished cube still up
    }
    session.resetRep();
    putCaseBack();
  }

  /** Green is in front now, so a slot case is dealt again for that hold rather than a guessed one. */
  @Override
  protected void onStraightened() {
    if (session != null && session.straightened()) {
      cube.setStickering(
          CubeStickering.pieces(session.getShownEdges(), session.getShownCorners()));
      putCaseBack();
    }
  }

  private void putCaseBack() {
    cube.setState(CubePatternFormat.format(session.getFacelets()));
    restartAlgorithmProgress();
    if (cubeReady) {
      caseShown();
    }
  }

  /**
   * The algorithms for the case in front of the user, which is the one thing this screen otherwise
   * refuses to say. Someone who has drawn a case they cannot place is not learning anything by
   * staring at it, and the alternative was leaving the drill to go and look it up.
   *
   * <p>They are tried on the cube in the choose step, the same one a coach's offer opens, with the
   * case popup a row away. The rep is not spent: Back or "Use this one" deals the same case again,
   * and that rep is marked looked up, so it is never read as knowing the case. A case with nothing
   * to try gets the popup, the rep going on being timed.
   */
  private void showAlgorithms() {
    String code = session == null || choosing != null ? null : session.getCurrentCase();
    if (code == null || !cubeReady) {
      return; // not yet on screen, so not yet looked at
    }
    session.markRevealed();
    String first = firstToTry(code);
    if (first == null) {
      DialogUtils.showFragment(this, CaseSheet.newInstance(code));
      return;
    }
    session.lookUp();
    hidePracticeOffer();
    choosingToPractise = true;
    beginChoosing(code, first);
  }

  /**
   * Offers to practise the case after a rep of a coach drill, or of any drill for a subscriber: one
   * turned off the case's list, as the bulb in solve details lights, so never for an algorithm the
   * user muted, picked or typed in; or in a learning drill, a rep where the algorithm did not stick.
   */
  private void offerPractice(DrillRep rep) {
    hidePracticeOffer();
    if (!offersPractice() || rep.isPractice()
        || DrillSession.isLookAheadCase(rep.getCaseCode())
        || !(isTurnedOffList(rep) || didNotStick(rep))) {
      return;
    }
    offeredCase = rep.getCaseCode();
    practiceOffer.setVisibility(View.VISIBLE);
    PracticeOfferPulse.play(practiceOffer);
  }

  private boolean isTurnedOffList(DrillRep rep) {
    String code = rep.getCaseCode();
    String turned = rep.getTurned();
    if (rep.isAbandoned() || !CaseAlgorithms.isWorthPointingOut(code, turned)
        || CaseFlags.isTheirs(code, turned)
        || session.getSpec().isTakeOut() && CaseAlgorithms.isTakeOut(code, turned)) {
      return false;
    }
    // A learning drill's own algorithm is what it asked for, even when off the usual list.
    return !teachesAlgorithm() || !CaseAlgorithms.sameTurning(code, turned, learningAlgorithm(code));
  }

  /**
   * A learning drill that holds each case to one algorithm, picked in a choose step at its start. A
   * back-slot drill takes any solve without a rotation: its point is the slot, not the algorithm.
   */
  private boolean teachesAlgorithm() {
    DrillSpec spec = session.getSpec();
    return spec.isLearning() && spec.getType() != DrillSpec.Type.F2L_BACK_SLOT;
  }

  /** A learning rep looked up, reset, skipped, turned with another algorithm or with a rotation. */
  private boolean didNotStick(DrillRep rep) {
    return session.getSpec().isLearning()
        && (!CaseTally.isClean(rep) || rep.isOffTaught() || rep.isRotated());
  }

  /**
   * The offered case, over and over until they go back: first with its algorithms to try on the
   * cube, then against the one kept.
   */
  private void enterPractice() {
    if (session == null || offeredCase == null) {
      return;
    }
    String first = firstToTry(offeredCase);
    if (first == null) {
      return;
    }
    hidePracticeOffer();
    stopHold(); // tapped during the beat
    choosingToPractise = true;
    beginChoosing(offeredCase, first);
  }

  /**
   * The cases of a learning drill whose algorithm was never kept on the cube, even with one to
   * choose from: the choose step is where the algorithm is shown and repeated. A star from the case
   * popup alone is only where it starts, since what is known is read from the solves.
   */
  private void collectCasesToChoose() {
    toChoose.clear();
    chooseIndex = 0;
    if (!teachesAlgorithm()) {
      return;
    }
    for (String code : session.getActiveCases()) {
      if (!Options.INSTANCE.isAlgorithmKept(code)) {
        toChoose.add(code);
      }
    }
  }

  /** The next case to choose for, practised meanwhile; the drill proper once none is left. */
  private void chooseNext() {
    stopHold();
    if (chooseIndex >= toChoose.size()) {
      if (chooseOnly) {
        finish();
      } else {
        endChoosing();
      }
      return;
    }
    String code = toChoose.get(chooseIndex);
    beginChoosing(code, firstToTry(code));
  }

  /**
   * The algorithm a case's choose step starts on: the starred one, else the one a learning drill
   * names, else the top of the list, most voted first. Null when there is none.
   */
  private String firstToTry(String code) {
    String starred = Options.INSTANCE.getCaseAlgorithm(code);
    if (starred != null) {
      return starred;
    }
    boolean learning = session.getSpec().isLearning();
    if (learning && session.getSpec().getCaseAlgorithm(code) != null) {
      return learningAlgorithm(code);
    }
    List<CaseAlgorithms.Listed> listed = listedFor(code);
    if (!listed.isEmpty()) {
      return listed.get(0).getMoves();
    }
    return learning ? learningAlgorithm(code) : null;
  }

  /** The case dealt at the first algorithm's angle, with its algorithms in the card's place. */
  private void beginChoosing(String code, String first) {
    choosing = code;
    firstAlgorithm = first;
    tryingAlgorithm = first;
    setTitle(getString(R.string.drill_choose_title,
        CaseAlgorithms.isPair(code) || CmllCases.isCase(code)
        ? Utils.toSmartCubeCaseHeadline(this, code)
        : getString(code.startsWith("oll_") ? R.string.case_title_oll : R.string.case_title_pll,
            LastLayerCaseNames.shortName(code))));
    session.startPractice(code, first);
    setChoosing(true);
    buildChooseRows();
    drawCase();
  }

  private void clearChoosing() {
    choosing = null;
    firstAlgorithm = null;
    tryingAlgorithm = null;
    choosingToPractise = false;
    setTitle(label);
  }

  /**
   * An algorithm as practised: the case is dealt at its own angle, so a turn of the cube it starts
   * with is dropped rather than asked for. What gets starred is the algorithm as listed.
   */
  private static String fromTheFront(String algorithm) {
    return algorithm == null ? null : LastLayerScrambles.withoutLeadingY(algorithm);
  }

  /**
   * Stars the algorithm being tried, which a learning drill then teaches. Practice goes back to the
   * drill; a learning drill's start moves on to its next case.
   */
  private void useTriedAlgorithm() {
    if (choosing == null || tryingAlgorithm == null) {
      return;
    }
    Options.INSTANCE.setCaseAlgorithm(choosing, tryingAlgorithm);
    Options.INSTANCE.addAlgorithmKept(choosing);
    if (choosingToPractise) {
      if (session.getSpec().isLearning()) {
        teachAll();
      }
      endChoosing();
      return;
    }
    session.setTaughtAlgorithm(choosing, tryingAlgorithm);
    chooseIndex++;
    chooseNext();
  }

  /** The listed algorithm the case popup marks as recommended, or null where the vote is close. */
  private String recommendedAlgorithm(String code) {
    for (CaseAlgorithms.Listed listed : listedFor(code)) {
      if (listed.isRecommended()) {
        return listed.getMoves();
      }
    }
    return null;
  }

  /**
   * The algorithms this drill offers for a case: a take-out drill's stuck pair the way its piece is
   * taken out before advanced F2L, any other case its usual list.
   */
  private List<CaseAlgorithms.Listed> listedFor(String code) {
    if (session != null && session.getSpec().isTakeOut()) {
      List<CaseAlgorithms.Listed> ways = CaseAlgorithms.takeOut(code);
      if (!ways.isEmpty()) {
        return ways;
      }
    }
    return CaseAlgorithms.shown(code);
  }

  /** Keeps a choose-step rep's execution time against the algorithm tried, if it counts. */
  private AlgorithmTimes.Verdict noteChooseTime(DrillRep rep) {
    if (choosing == null || !rep.isPractice() || tryingAlgorithm == null) {
      return null;
    }
    AlgorithmTimes.Verdict verdict = AlgorithmTimes.judge(rep, tryingAlgorithm,
        algorithmFollower != null ? algorithmFollower.hasStrayed() : null);
    if (verdict == AlgorithmTimes.Verdict.COUNTED) {
      AlgorithmTimes times = loadTimes(choosing);
      times.add(tryingAlgorithm, rep.getExecutionMs());
      Options.INSTANCE.setCaseAlgorithmTimes(choosing, times.toString());
      buildChooseRows();
    }
    return verdict;
  }

  private static AlgorithmTimes loadTimes(String code) {
    return AlgorithmTimes.parse(code, Options.INSTANCE.getCaseAlgorithmTimes(code));
  }

  private void endChoosing() {
    stopHold(); // left during a rep's beat
    clearChoosing();
    session.endPractice();
    setChoosing(false);
    nextRep();
  }

  /** Practice, with the case's algorithms and a button to keep one in place of the drill's card. */
  private void setChoosing(boolean on) {
    setPracticing(on);
    findViewById(R.id.llDrillCard).setVisibility(on ? View.GONE : View.VISIBLE);
    findViewById(R.id.llDrillButtons).setVisibility(on ? View.GONE : View.VISIBLE);
    findViewById(R.id.svDrillChoose).setVisibility(on ? View.VISIBLE : View.GONE);
    findViewById(R.id.llDrillChooseButtons).setVisibility(on ? View.VISIBLE : View.GONE);
    if (on) {
      // Sized once shown: hidden, the button has no width and its label got the smallest size
      DrillControlLabels.apply(new Button[] {findViewById(R.id.btDrillChooseReset)},
          new int[] {R.drawable.ic_drill_reset}, new int[] {R.string.drill_reset});
    }
  }

  /**
   * The case's listed ones in the case popup's order, then what is not on the list (the user's own,
   * the starred, the one it started on), and a way into the full popup for anything else, where a
   * star or a typed algorithm comes back as the one tried. Like the popup, nothing is lifted to the
   * front: the one tried is marked in place.
   */
  private void buildChooseRows() {
    chooseList.removeAllViews();
    List<String> shown = new ArrayList<String>();
    String own = Options.INSTANCE.getOwnCaseAlgorithm(choosing);
    String starred = Options.INSTANCE.getCaseAlgorithm(choosing);
    String[] spellings = {tryingAlgorithm, firstAlgorithm, own, starred};
    for (CaseAlgorithms.Listed listed : listedFor(choosing)) {
      addIfNew(shown, spelledAs(listed.getMoves(), spellings));
    }
    addIfNew(shown, own);
    addIfNew(shown, starred);
    addIfNew(shown, firstAlgorithm);
    addIfNew(shown, tryingAlgorithm);
    AlgorithmTimes times = loadTimes(choosing);
    String fastest = times.fastest(shown);
    for (String algorithm : shown) {
      addChooseRow(algorithm, times, fastest);
    }

    View moreRow = LayoutInflater.from(this).inflate(R.layout.drill_choose_row, chooseList, false);
    moreRow.findViewById(R.id.rbChooseRow).setVisibility(View.INVISIBLE);
    moreRow.findViewById(R.id.tvChooseRowTag).setVisibility(View.GONE);
    TextView more = moreRow.findViewById(R.id.tvChooseRowAlg);
    more.setText(R.string.drill_choose_more);
    more.setTextColor(ContextCompat.getColor(this, R.color.secondary_text));
    moreRow.setOnClickListener(new View.OnClickListener() {
      @Override
      public void onClick(View v) {
        DialogUtils.showFragment(DrillActivity.this, CaseSheet.newInstance(choosing));
      }
    });
    chooseList.addView(moreRow);
  }

  /** A listed algorithm in the first of these spellings that turns the same, so it keeps its check. */
  private String spelledAs(String listed, String[] spellings) {
    for (String spelling : spellings) {
      if (spelling != null && CaseAlgorithms.sameTurning(choosing, listed, spelling)) {
        return spelling;
      }
    }
    return listed;
  }

  /** Adds an algorithm to try, unless it is one already listed or none at all. */
  private void addIfNew(List<String> shown, String algorithm) {
    if (algorithm == null) {
      return;
    }
    for (String other : shown) {
      if (other.equals(algorithm) || CaseAlgorithms.sameTurning(choosing, algorithm, other)) {
        return;
      }
    }
    shown.add(algorithm);
  }

  /** The marks the case popup gives the same algorithm, joined. */
  private String chooseTag(String algorithm) {
    List<String> marks = new ArrayList<String>();
    if (CaseAlgorithms.sameTurning(choosing, algorithm,
        Options.INSTANCE.getOwnCaseAlgorithm(choosing))) {
      marks.add(getString(R.string.drill_choose_yours));
    }
    if (CaseAlgorithms.sameTurning(choosing, algorithm, recommendedAlgorithm(choosing))) {
      marks.add(getString(R.string.case_algorithm_recommended));
    }
    for (CaseAlgorithms.Listed listed : listedFor(choosing)) {
      if (listed.hasShare() && CaseAlgorithms.sameTurning(choosing, algorithm, listed.getMoves())) {
        marks.add(UsageShares.label(this, listed.getShare()));
        break;
      }
    }
    return marks.isEmpty() ? null : TextUtils.join(" · ", marks);
  }

  /** One algorithm to try, with its execution average once a rep of it has counted. */
  private void addChooseRow(final String algorithm, AlgorithmTimes times, String fastest) {
    String tag = chooseTag(algorithm);
    View row = LayoutInflater.from(this).inflate(R.layout.drill_choose_row, chooseList, false);
    ((RadioButton) row.findViewById(R.id.rbChooseRow)).setChecked(algorithm.equals(tryingAlgorithm));
    TextView moves = row.findViewById(R.id.tvChooseRowAlg);
    moves.setText(fromTheFront(algorithm));
    moves.setTypeface(algorithmFace);
    TextView tagView = row.findViewById(R.id.tvChooseRowTag);
    tagView.setText(tag);
    tagView.setVisibility(tag == null ? View.GONE : View.VISIBLE);
    int reps = times.get(algorithm).size();
    if (reps > 0) {
      TextView average = row.findViewById(R.id.tvChooseRowAverage);
      average.setText(FormatterService.INSTANCE.formatSolveTime(times.mean(algorithm)));
      // Grey until a full average, green for the fastest of those
      average.setTextColor(ContextCompat.getColor(this, reps < AlgorithmTimes.KEPT
          ? R.color.secondary_text : algorithm.equals(fastest) ? R.color.green_soft
          : R.color.white));
      average.setVisibility(View.VISIBLE);
      TextView count = row.findViewById(R.id.tvChooseRowCount);
      count.setText(getResources().getQuantityString(R.plurals.drill_choose_last, reps, reps));
      count.setVisibility(View.VISIBLE);
    }
    row.setOnClickListener(new View.OnClickListener() {
      @Override
      public void onClick(View v) {
        if (algorithm.equals(tryingAlgorithm)) {
          return;
        }
        tryingAlgorithm = algorithm;
        session.setPracticeAlgorithm(algorithm);
        buildChooseRows();
        restartPractice(); // dealt afresh, so the new one is tried from the start
      }
    });
    chooseList.addView(row);
  }

  /** The practice case dealt afresh, since turns made behind the popup were not an attempt at it. */
  private void restartPractice() {
    if (finished || isFinishing() || session == null || session.getPracticeCase() == null) {
      return; // also reached when the screen is torn down with the popup open
    }
    stopHold();
    session.dropCarriedTurns(); // dealt afresh, not next: turns before it were not an attempt
    session.nextRep();
    drawCase();
  }

  /** A drill that can offer keeps the offer's room, so the cube does not jump when it shows. */
  private void hidePracticeOffer() {
    practiceOffer.setVisibility(session != null && offersPractice() ? View.INVISIBLE : View.GONE);
  }

  private boolean offersPractice() {
    return session.getSpec().isFromCoach() || coachAccess;
  }

  /** Practice counts no case, so the drill's progress steps aside until it is over. */
  private void setPracticing(boolean on) {
    boolean retiring = session.getSpec().retiresCases();
    findViewById(R.id.llDrillPips).setVisibility(!on && retiring ? View.VISIBLE : View.GONE);
    findViewById(R.id.tvDrillProgress).setVisibility(View.VISIBLE); // the card's heading
    findViewById(R.id.vDrillRepStrip).setVisibility(!on && !retiring ? View.VISIBLE : View.GONE);
    // A learning drill's fade may still be running, and would hide the practised algorithm.
    LearningAlgorithmFade.show(practiceAlgorithmRow);
    practiceAlgorithmRow.setVisibility(on ? View.VISIBLE : View.GONE);
    showAlg.setVisibility(View.GONE);
    practiceBack.setEnabled(on);
    showPracticeAlgorithm();
  }

  /** The algorithm being tried for the case being practised, as it is dealt. */
  private void showPracticeAlgorithm() {
    String code = session == null ? null : session.getPracticeCase();
    if (code == null || !code.equals(choosing)) {
      return;
    }
    followAlgorithm(code, fromTheFront(tryingAlgorithm));
  }

  /**
   * Writes an algorithm under the cube and greys it as turned. A last layer case is drawn beside it
   * at the angle the algorithm starts from, which nothing else says.
   */
  private void followAlgorithm(String code, String algorithm) {
    LastLayerDiagram diagram = algorithm != null && code != null
        && (code.startsWith("oll_") || code.startsWith("pll_") || CmllCases.isCase(code))
        ? LastLayerDiagram.forAlgorithm(code, algorithm) : null;
    practiceCasePicture.setDiagram(diagram);
    practiceCasePicture.setVisibility(diagram != null ? View.VISIBLE : View.GONE);
    algorithmAnimator.reset();
    algorithmFollower = null;
    if (algorithm != null) {
      try {
        // Every case, not only pictured ones: without it any layer turn reads as a free AUF
        algorithmFollower = new AlgorithmFollower(algorithm, layerFace,
            session != null ? session::wouldFinish : null);
      } catch (IllegalArgumentException e) {
        algorithmFollower = null; // shown as written, just not greyed
      }
    }
    practiceAlgorithm.setText(algorithm);
    showAlgorithmProgress();
  }

  /**
   * A learning drill's case comes up with its algorithm hidden, since it was turned in the choose
   * step, and Show alg in its place. One still up from the rep before fades out first.
   */
  private void hideLearningAlgorithm() {
    if (!session.getSpec().isLearning() || session.getPracticeCase() != null) {
      return;
    }
    algorithmFollower = null;
    boolean fading = practiceAlgorithmRow.getVisibility() == View.VISIBLE;
    LearningAlgorithmFade.hide(practiceAlgorithmRow);
    LearningAlgorithmFade.appearAfter(showAlg, fading);
  }

  /**
   * The faded algorithm back for the rep up, followed from the turns already made. The rep is
   * marked as looked up, which starts the case's run over, as the Alg list does.
   */
  private void showAlgorithmAgain() {
    String code = session == null ? null : session.getCurrentCase();
    if (code == null || session.getPracticeCase() != null) {
      return;
    }
    session.markRevealed();
    shownThisRep = true;
    showAlg.setVisibility(View.GONE);
    followAlgorithm(code, learningAlgorithm(code));
    if (algorithmFollower != null) {
      for (CubeMove move : session.getMovesSoFar()) {
        algorithmFollower.onMove(move);
      }
      showAlgorithmProgress();
    }
    LearningAlgorithmFade.show(practiceAlgorithmRow);
  }

  /**
   * The user's chosen algorithm, else the one the drill names if it solves the case, else the top of
   * the case's list, most voted first.
   */
  private String learningAlgorithm(String code) {
    String chosen = Options.INSTANCE.getCaseAlgorithm(code);
    if (chosen != null) {
      return chosen;
    }
    String named = session.getSpec().getCaseAlgorithm(code);
    if (named != null && CaseAlgorithms.solves(code, named)) {
      return named;
    }
    List<CaseAlgorithms.Listed> listed = listedFor(code);
    return !listed.isEmpty() ? listed.get(0).getMoves()
        : CaseAlgorithms.isPair(code) ? null : LastLayerAlgorithms.forCaseCode(code);
  }

  /** Whether an algorithm is on screen for the case up: practice, or one shown again. */
  private boolean isAlgorithmUp() {
    return session.getPracticeCase() != null || shownThisRep;
  }

  /**
   * The practised algorithm with its turned moves greyed, as the timer greys a scramble's, or in its
   * place, as the timer does, the turns that undo a slip, said to be a wrong angle where it is one.
   */
  private void showAlgorithmProgress() {
    if (algorithmFollower == null) {
      return;
    }
    String undo = algorithmFollower.getUndoMoves();
    if (!undo.isEmpty()) {
      halfTurnHint.clear();
      algorithmAnimator.reset();
      practiceAlgorithm.setText(ScrambleFormatterService.INSTANCE.formatReverseMoves(
          getString(algorithmFollower.isWrongAngle() ? R.string.drill_wrong_angle
              : R.string.smart_cube_undo), undo));
      return;
    }
    // the written tokens set the layout; a half turn a quarter in is drawn as its quarter left
    String[] tokens = algorithmFollower.getTokens();
    String[] shown = algorithmFollower.getShownTokens();
    boolean hint = halfTurnHint.ready(
        Arrays.equals(tokens, shown) ? null : Arrays.asList(shown));
    algorithmAnimator.show(new SpannableString(TextUtils.join(" ", tokens)),
        algorithmFollower.getDoneCount(), hint ? shown : null);
  }

  /** A case dealt again starts the algorithm over. */
  private void restartAlgorithmProgress() {
    if (session.getPracticeCase() != null) {
      showPracticeAlgorithm(); // a new deal is at a new angle, so the follower is built again
      return;
    }
    if (algorithmFollower != null && isAlgorithmUp()) {
      algorithmFollower.reset();
      algorithmAnimator.reset();
      showAlgorithmProgress();
    }
  }

  private void nextRep() {
    if (!chooseOnly && session.getPracticeCase() == null && !session.isFinished()) {
      collectCasesToChoose(); // a case coming into a learning drill's set is chosen for first
      if (!toChoose.isEmpty()) {
        chooseNext();
        return;
      }
    }
    if (!session.nextRep()) {
      showSummary();
      return;
    }
    drawCase();
  }

  /** Puts the case just dealt on the screen's cube. */
  private void drawCase() {
    ((DrillRunningLayout) runningLayout).scrollToStart();
    if (session.getShownEdges() != null) {
      cube.setStickering(
          CubeStickering.pieces(session.getShownEdges(), session.getShownCorners()));
      stickered = true;
    } else if (stickered) {
      cube.setStickering(CubeStickering.allShown()); // an OLL or PLL after a CMLL in one drill
      stickered = false;
    }
    cube.setState(CubePatternFormat.format(session.getFacelets()));
    shownThisRep = false;
    restartAlgorithmProgress();
    hideLearningAlgorithm();
    // ⚠️ The case now on screen is deliberately not named anywhere. Only the cube says what it
    // is. The line naming the rep that is over stays, since one beat is not long enough to read
    // it, but it stands back so that it cannot be taken for the name of this one.
    recedeLastRep();
    if (session.getPracticeCase() == null) {
      if (session.getSpec().retiresCases()) {
        refreshCaseProgress();
      } else {
        setProgress(session.getReps().size() + 1, plannedReps());
        showRepStrip(session.getReps().size());
      }
    }
    // Only once the case is really up: before the page has drawn, the first one is not yet in
    // front of anybody, and onCubeDrawn is what says it is.
    if (cubeReady) {
      caseShown();
    }
  }

  /**
   * The case is in front of the user, which is where the rep's looking runs from and where the
   * turns that count start.
   *
   * <p>The cube's next reported state seeds what a turn it drops is measured against. Not the state
   * read now: that runs ahead of turns still queued, which would then count twice and "repair" the
   * new case by undoing them, two turns off whenever the user was already turning.
   *
   * <p>A practice rep started during the beat already has turns, which the session has put on
   * the case; the screen's cube and the algorithm's greying get them here.
   */
  private void caseShown() {
    showDailyProgress();
    DrillSession.Shown shown = session.showCase(System.currentTimeMillis());
    if (shown.getTurns().isEmpty()) {
      return;
    }
    cube.setState(CubePatternFormat.format(session.getFacelets()));
    if (algorithmFollower != null && isAlgorithmUp()) {
      for (DrillSession.CarriedTurn turn : shown.getTurns()) {
        if (turn.getMove() != null) {
          algorithmFollower.onMove(turn.getMove());
        } else {
          algorithmFollower.onMissed(turn.getMissed());
        }
      }
      showAlgorithmProgress();
    }
    if (shown.getRep() != null) {
      onRepFinished(shown.getRep());
    }
  }

  /**
   * The rep that has just ended, named and timed together. Naming it is only safe here: the case is
   * over, so it can say what was done, or for a skipped one what it was the user could not place.
   */
  private void showLastRep(DrillRep rep, AlgorithmTimes.Verdict timed) {
    findViewById(R.id.flDrillLastRepStage).setVisibility(View.VISIBLE);
    String name = Utils.toSmartCubeCaseHeadline(this, rep.getCaseCode());
    int colour = familyColour(rep.getCaseCode());
    boolean retiring = session.getSpec().retiresCases();
    repVerdict.setVisibility(View.GONE);
    lastRep = rep.isPractice() ? null : rep;
    lastRepParts = new ArrayList<DrillRepParts.Part>();
    DrillLiveCells.show(this, session.getReps(), session.getSpec().getType());
    if (retiring) {
      refreshCaseProgress(); // rings the case this line is about
    }
    if (rep.isAbandoned()) {
      setLastRep(name, colour, getString(R.string.drill_rep_skipped), true, null);
      repSplit.setVisibility(View.INVISIBLE); // keeps its room, so the cube does not move
      return;
    }
    if (timed != null) {
      showChooseRep(rep, name, colour, timed);
      return;
    }
    // A look-ahead rep is read by its pause, so the line leads with that rather than its name.
    DrillRepOrder.Key key = DrillRepOrder.readBy(session.getSpec().getType());
    boolean pause = key == DrillRepOrder.Key.PAUSE;
    List<DrillRepParts.Part> parts =
        DrillRepParts.of(this, rep, ContextCompat.getColor(this, colour));
    lastRepParts = parts;
    setLastRep(pause ? getString(R.string.drill_lookahead_pause) : name,
        pause ? R.color.drill_pause : colour,
        FormatterService.INSTANCE.formatSolveTime(DrillRepOrder.timeMs(rep, key)), false,
        DrillRepParts.words(this, parts));
    DrillRepParts.draw(repSplit, parts);
    repSplit.setVisibility(View.VISIBLE);
    if (retiring && !rep.isPractice()) {
      showVerdict(rep);
    }
  }

  /** A choose-step rep: its execution alone, which is what the algorithms are compared on. */
  private void showChooseRep(DrillRep rep, String name, int colour, AlgorithmTimes.Verdict timed) {
    setLastRep(name, colour, FormatterService.INSTANCE.formatSolveTime(rep.getExecutionMs()), false,
        getString(R.string.drill_summary_column_execution));
    repSplit.setVisibility(View.INVISIBLE);
    if (rep.isRotated()) {
      setVerdict(getString(R.string.drill_rep_rotated), R.color.danger_text);
    } else if (timed == AlgorithmTimes.Verdict.WRONG_MOVES) {
      setVerdict(getString(R.string.drill_choose_not_counted_moves), R.color.secondary_text);
    } else if (timed == AlgorithmTimes.Verdict.RESET) {
      setVerdict(getString(R.string.drill_choose_not_counted_reset), R.color.secondary_text);
    }
  }

  private static int familyColour(String code) {
    if (CaseAlgorithms.isPair(code) || DrillSession.isLookAheadCase(code)) {
      return R.color.step_f2l;
    }
    return code != null && (code.startsWith(FAMILY_OLL) || CmllCases.isCase(code))
        ? R.color.step_oll : R.color.step_pll; // a CMLL in OLL's colour, as the Cases tab draws it
  }

  /**
   * The drill as a strip: each rep coloured against the reps so far, as the history colours a time
   * against its session. A skipped rep is not scored.
   */
  private void showRepStrip(int current) {
    List<DrillRep> reps = session.getReps();
    DrillRepOrder.Key key = DrillRepOrder.readBy(session.getSpec().getType());
    long[] times = new long[reps.size()];
    for (int i = 0; i < times.length; i++) {
      DrillRep rep = reps.get(i);
      times[i] = rep.isAbandoned() ? -1 : DrillRepOrder.timeMs(rep, key);
    }
    setTimedRepStrip(times, plannedReps(), current);
  }

  /** A coach drill counts cases, not reps: a bar per case takes the rep count's meter's place. */
  private void useCaseProgress() {
    findViewById(R.id.vDrillRepStrip).setVisibility(View.GONE);
    findViewById(R.id.llDrillPips).setVisibility(View.VISIBLE);
    refreshCaseProgress();
  }

  private void refreshCaseProgress() {
    List<String> cases = shownCases();
    CaseTally tally = session.getTally();
    boolean won = lastRep != null && CaseTally.isClean(lastRep) && tally.isWin(lastRep);
    casePips.show(cases, tally, session.getSpec().getWinsToRetire(),
        lastRep == null ? null : lastRep.getCaseCode(), won);
    if (session.getPracticeCase() == null) {
      int cleared = 0;
      for (String code : cases) {
        cleared += tally.isCleared(code) ? 1 : 0;
      }
      ((TextView) findViewById(R.id.tvDrillProgress))
          .setText(getString(R.string.drill_cases_cleared, cleared, cases.size()));
    }
  }

  /** The cases to count progress over: the run's, all of them from the first rep. */
  private List<String> shownCases() {
    return session.getRunCases();
  }

  /** How the rep did against its case's target, said only once the rep is over. */
  private void showVerdict(DrillRep rep) {
    long target = session.getSpec().getTargetMs(rep.getCaseCode());
    String text;
    int colourRes;
    if (rep.isRotated()) {
      text = getString(R.string.drill_rep_rotated);
      colourRes = R.color.danger_text;
    } else if (rep.isOffTaught()) {
      text = getString(R.string.drill_rep_other_alg);
      colourRes = R.color.danger_text;
    } else if (session.getSpec().isLearning() && CaseTally.isClean(rep)) {
      text = getString(R.string.drill_rep_unaided);
      colourRes = R.color.green_soft;
    } else if (!CaseTally.isClean(rep)) {
      text = getString(R.string.drill_rep_not_counted);
      colourRes = R.color.secondary_text;
    } else if (session.getTally().isWin(rep)) {
      text = getString(R.string.drill_rep_under,
          FormatterService.INSTANCE.formatSolveTime(target - rep.getTotalMs()));
      colourRes = R.color.green_soft;
    } else {
      text = getString(R.string.drill_rep_over,
          FormatterService.INSTANCE.formatSolveTime(rep.getTotalMs() - target));
      colourRes = R.color.danger_text;
    }
    setVerdict(text, colourRes);
  }

  private void setVerdict(String text, int colourRes) {
    int colour = ContextCompat.getColor(this, colourRes);
    repVerdict.setText(text); // dark ink on a chip filled with the verdict's colour
    repVerdict.setBackgroundTintList(ColorStateList.valueOf(colour));
    repVerdict.setVisibility(View.VISIBLE);
  }

  @Override
  protected void showSummary() {
    if (finished) {
      return; // a cube unplugged on the summary screen must not re-run this over its own figures
    }
    finished = true;
    stopHold(); // a pause still up would deal a case over the summary
    practiceBack.setEnabled(false);
    practiceOffer.setVisibility(View.GONE);
    showSummaryFor(familyHue);
    if (dailyRun != null && getSupportActionBar() != null) {
      getSupportActionBar().setSubtitle(null); // the case it named is over
    }
    if (dailyRun != null) {
      findViewById(R.id.btDrillAgain).setVisibility(View.GONE); // the day's set is dealt once
    }

    // Before the figures give up: a drill where every case was skipped still has something to
    // report, which is which cases they were. It is also what prunes a rep, hence counted().
    DrillCaseTable table =
        new DrillCaseTable(this, session.getReps(), session.getSpec().getType(), this);
    showFigures(table.counted());
    if (dailyRun != null) {
      setSummaryNote(dailySummary());
    }
  }

  /**
   * A rep thrown out on the summary, or put back. It leaves the stored drill as well as the screen:
   * a rep the user rejected must not go on being averaged into the case history behind their back.
   */
  @Override
  public void onRepsPruned(int position, boolean deleted, List<DrillRep> counted) {
    recorder.setCaseRepDeleted(position, deleted);
    showFigures(counted);
    if (dailyRun != null) {
      // The pruned rep no longer counts towards Known, so it no longer counts towards the day.
      DailyRun again = dailyRun.afresh();
      again.restore(dailyAtStart);
      for (DrillRep rep : counted) {
        again.record(rep);
      }
      dailyRun = again;
      session.setDealer(again);
      if (dailySolveTypeId >= 0) {
        Options.INSTANCE.setCoachDailyProgress(dailySolveTypeId, again.progressJson());
      }
      setSummaryNote(dailySummary());
    }
  }

  /** The card over the table, from the reps that count. Redrawn whenever that stops being all. */
  private void showFigures(List<DrillRep> reps) {
    DrillSpec spec = session.getSpec();
    boolean pairs = spec.getType() == DrillSpec.Type.F2L_PAIR
        || spec.getType() == DrillSpec.Type.F2L_BACK_SLOT;
    if (spec.retiresCases()) {
      showTargets(reps);
    } else {
      setSummaryCell(0, getString(pairs ? R.string.drill_summary_pairs
              : R.string.drill_summary_cell_reps), String.valueOf(reps.size()),
          getString(R.string.drill_summary_cell_of, plannedReps()));
    }

    // Skipped reps are counted apart rather than folded into a mean, the same rule the case stats
    // follow: a case you gave up on is not a slow time.
    DrillRepOrder.Key key = DrillRepOrder.readBy(spec.getType());
    boolean pause = key == DrillRepOrder.Key.PAUSE;
    List<List<DrillRepParts.Part>> timedParts = new ArrayList<List<DrillRepParts.Part>>();
    long keyTotal = 0;
    DrillRep best = null;
    for (DrillRep rep : reps) {
      if (rep.isAbandoned()) {
        continue;
      }
      timedParts.add(DrillRepParts.of(this, rep, familyHue));
      keyTotal += DrillRepOrder.timeMs(rep, key);
      if (best == null || DrillRepOrder.timeMs(rep, key) < DrillRepOrder.timeMs(best, key)) {
        best = rep;
      }
    }
    if (timedParts.isEmpty()) {
      showSummaryEmpty(R.string.drill_summary_nothing_timed);
      return;
    }
    showSummaryFigures(); // a drill pruned to nothing and then put back has these to get back
    long mean = keyTotal / timedParts.size();
    if (spec.retiresCases()) {
      // The hero is the cases cleared, so the mean goes under the bar between its two halves.
      setSummarySplit(DrillRepParts.mean(timedParts), mean);
      return;
    }
    setSummaryHero(FormatterService.INSTANCE.formatSolveTime(mean), null,
        getString(pause ? R.string.drill_summary_mean_pause : R.string.drill_summary_cell_average));
    setSummarySplit(DrillRepParts.mean(timedParts), -1);
    // The best rep says which it was: a time with no case attached could not be acted on. A pair
    // has no picture and no name of its own, so it is named by where it fell in the drill.
    setSummaryCell(1, getString(pause ? R.string.drill_summary_cell_best_pause
            : R.string.drill_summary_cell_best),
        FormatterService.INSTANCE.formatSolveTime(DrillRepOrder.timeMs(best, key)), null);
    setSummaryCellColor(1, ContextCompat.getColor(this, R.color.session_best));
    if (pairs || pause) {
      setSummaryCellCase(null, getString(R.string.drill_summary_rep_number,
          session.getReps().indexOf(best) + 1));
    } else {
      setSummaryCellCase(best.getCaseCode(),
          Utils.toSmartCubeCaseHeadline(this, best.getCaseCode()));
    }
  }

  /**
   * A coach drill's card and its case list: how many cases cleared, what stopped it, and each case
   * against its target. Read off the reps that count, so throwing a rep out below can take a
   * clearing with it.
   */
  private void showTargets(List<DrillRep> reps) {
    DrillSpec spec = session.getSpec();
    List<String> cases = shownCases();
    CaseTally tally = CaseTally.of(spec, reps);
    List<String> over = new ArrayList<String>();
    LinearLayout rows = findViewById(R.id.llDrillTargetRows);
    rows.removeAllViews();
    LayoutInflater inflater = LayoutInflater.from(this);
    for (String code : cases) {
      String name = Utils.toSmartCubeCaseHeadline(this, code);
      if (!tally.isCleared(code)) {
        over.add(name);
      }
      rows.addView(targetRow(inflater, rows, code, name, reps, tally));
    }
    findViewById(R.id.llDrillTargets).setVisibility(View.VISIBLE);

    hideSummaryCells();
    setSummaryEyebrow(finishedAfter(reps.size()));
    setSummaryHero(String.valueOf(cases.size() - over.size()),
        getString(R.string.drill_summary_cell_of, cases.size()),
        getString(R.string.drill_summary_cases_cleared));

    StringBuilder note = new StringBuilder();
    if (session.getReps().size() >= spec.getReps()) {
      note.append(getString(R.string.drill_summary_ceiling, spec.getReps()));
    }
    // Pairs all carry the same name, so naming those still over says nothing the rows do not.
    if (!over.isEmpty() && spec.getType() != DrillSpec.Type.F2L_PAIR
        && spec.getType() != DrillSpec.Type.F2L_BACK_SLOT) {
      note.append(note.length() == 0 ? "" : " ").append(getString(spec.isLearning()
          ? R.string.drill_summary_still_learning : R.string.drill_summary_over_target,
          joined(over)));
    }
    if (spec.isFromCoach() && spec.isLearning() && allLearned(spec.getCases())) {
      note.append(note.length() == 0 ? "" : " ")
          .append(getString(R.string.drill_summary_all_learned));
    }
    setSummaryNote(note);
  }

  /** Whether nothing new is left, so every later run until the next plan only reviews. */
  private boolean allLearned(List<String> cases) {
    Set<String> learned = learnedCases();
    learned.addAll(Options.INSTANCE.getLearnedPairCases());
    return !cases.isEmpty() && learned.containsAll(cases);
  }

  /** One case: its chart, how often it was dealt, its wins, its target, and its mean against it. */
  private View targetRow(LayoutInflater inflater, LinearLayout parent, final String code,
      String name, List<DrillRep> reps, CaseTally tally) {
    int dealt = 0;
    int timed = 0;
    long total = 0;
    for (DrillRep rep : reps) {
      if (code.equals(rep.getCaseCode())) {
        dealt++;
        if (!rep.isAbandoned()) {
          timed++;
          total += rep.getTotalMs();
        }
      }
    }
    long target = session.getSpec().getTargetMs(code);
    View row = inflater.inflate(R.layout.drill_target_row, parent, false);
    row.setOnClickListener(new View.OnClickListener() {
      @Override
      public void onClick(View v) {
        DialogUtils.showFragment(DrillActivity.this, CaseSheet.newInstance(code));
      }
    });
    LastLayerCaseView chart = row.findViewById(R.id.vDrillTargetChart);
    if (CaseAlgorithms.isPair(code)) {
      chart.setVisibility(View.GONE);
      TextView algorithm = row.findViewById(R.id.tvDrillTargetAlg);
      algorithm.setText(learningAlgorithm(code));
      algorithm.setTypeface(algorithmFace);
      algorithm.setVisibility(View.VISIBLE);
      String slot = CaseAlgorithms.slotOf(code);
      if (slot != null) { // the column is narrow, and every row is an F2L pair
        name = getString(Utils.slotString(slot, false));
      }
    } else {
      chart.setDiagram(LastLayerDiagram.forCase(code));
    }
    if (!tally.isCleared(code)) {
      tintUncleared(row);
    }
    ((TextView) row.findViewById(R.id.tvDrillTargetName)).setText(name);
    ((TextView) row.findViewById(R.id.tvDrillTargetReps)).setText(String.valueOf(dealt));
    DrillCasePips wins = row.findViewById(R.id.vDrillTargetWins);
    wins.setBars(true);
    wins.show(Collections.singletonList(code), tally, session.getSpec().getWinsToRetire());
    // A learning drill has no time to beat, only reps without looking.
    boolean learning = session.getSpec().isLearning();
    ((TextView) row.findViewById(R.id.tvDrillTargetTarget)).setText(learning
        ? getString(R.string.drill_case_no_time) : FormatterService.INSTANCE.formatSolveTime(target));
    TextView tvMean = row.findViewById(R.id.tvDrillTargetMean);
    if (learning && timed > 0) {
      tvMean.setText(FormatterService.INSTANCE.formatSolveTime(total / timed));
      tvMean.setTextColor(ContextCompat.getColor(this, R.color.white));
    } else if (timed == 0) {
      tvMean.setText(R.string.drill_case_no_time);
      tvMean.setTextColor(ContextCompat.getColor(this, R.color.secondary_text));
    } else {
      long mean = total / timed;
      tvMean.setText(FormatterService.INSTANCE.formatSolveTime(mean));
      tvMean.setTextColor(ContextCompat.getColor(this,
          mean <= target ? R.color.green_soft : R.color.danger_text));
    }
    return row;
  }

  /** A case still to clear stands out in a faint wash of the drill's colour. */
  private void tintUncleared(View row) {
    float density = getResources().getDisplayMetrics().density;
    GradientDrawable wash = new GradientDrawable();
    wash.setCornerRadius(10 * density);
    wash.setColor(StepCardBackground.withAlpha(familyHue, UNCLEARED_ALPHA));
    LayerDrawable background = new LayerDrawable(new Drawable[] {row.getBackground(), wash});
    background.setLayerInset(1, 0, Math.round(3 * density), 0, Math.round(2 * density));
    row.setBackground(background);
  }

  private static String joined(List<String> names) {
    StringBuilder sb = new StringBuilder();
    for (String name : names) {
      sb.append(sb.length() == 0 ? "" : ", ").append(name);
    }
    return sb.toString();
  }
}
