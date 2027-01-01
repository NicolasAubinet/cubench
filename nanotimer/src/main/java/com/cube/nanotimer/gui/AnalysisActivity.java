package com.cube.nanotimer.gui;

import android.content.DialogInterface;
import android.content.pm.ApplicationInfo;
import android.os.Bundle;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;

import com.cube.nanotimer.App;
import com.cube.nanotimer.Options;
import com.cube.nanotimer.R;
import com.cube.nanotimer.coach.CoachGlossary;
import com.cube.nanotimer.coach.CoachPayloadBuilder;
import com.cube.nanotimer.coach.StepBaseline;
import com.cube.nanotimer.coach.StoredCoachPlan;
import com.cube.nanotimer.cube.AlgorithmFiguresReader;
import com.cube.nanotimer.cube.SolveReading;
import com.cube.nanotimer.cube.SolveReadings;
import com.cube.nanotimer.cube.SolveTypeMethod;
import com.cube.nanotimer.cube.StepPauses;
import com.cube.nanotimer.cube.TurningFigures;
import com.cube.nanotimer.cases.CaseSet;
import com.cube.nanotimer.cases.CaseSets;
import com.cube.nanotimer.gui.widget.AnalysisCases;
import com.cube.nanotimer.gui.widget.AnalysisHelpDialog;
import com.cube.nanotimer.gui.widget.CaseRow;
import com.cube.nanotimer.gui.widget.CaseTableHeadings;
import com.cube.nanotimer.gui.widget.CoachPlanFeedbackView;
import com.cube.nanotimer.gui.widget.CoachPlanReportDialog;
import com.cube.nanotimer.gui.widget.CoachPlanStatus;
import com.cube.nanotimer.gui.widget.CoachPlanView;
import com.cube.nanotimer.gui.widget.CoachTodayView;
import com.cube.nanotimer.gui.widget.CoachDailyView;
import com.cube.nanotimer.gui.widget.cases.CaseSheet;
import com.cube.nanotimer.gui.widget.SegmentedControl;
import com.cube.nanotimer.gui.widget.ShopSheet;
import com.cube.nanotimer.gui.widget.SmartCubeConnectDialog;
import com.cube.nanotimer.gui.widget.SelectionHandler;
import com.cube.nanotimer.gui.widget.SelectorFragmentDialog;
import com.cube.nanotimer.services.db.DataCallback;
import com.cube.nanotimer.session.AlgorithmFigures;
import com.cube.nanotimer.session.CaseKnowledge;
import com.cube.nanotimer.session.MethodStatistics;
import com.cube.nanotimer.util.FormatterService;
import com.cube.nanotimer.util.YesNoListener;
import com.cube.nanotimer.util.helper.DialogUtils;
import com.cube.nanotimer.util.coach.CoachAccess;
import com.cube.nanotimer.util.coach.CoachBeta;
import com.cube.nanotimer.util.coach.CoachBetaLook;
import com.cube.nanotimer.util.coach.CoachBilling;
import com.cube.nanotimer.util.coach.CoachClient;
import com.cube.nanotimer.util.coach.CoachPlanWorker;
import com.cube.nanotimer.util.coach.CoachPlans;
import com.cube.nanotimer.util.coach.CoachDaily;
import com.cube.nanotimer.util.coach.CoachReminder;
import com.cube.nanotimer.util.coach.CoachPractice;
import com.cube.nanotimer.smartcube.drill.DailyRun;
import com.cube.nanotimer.util.coach.CoachRead;
import com.cube.nanotimer.util.coach.CoachReply;
import com.cube.nanotimer.util.helper.Utils;
import com.cube.nanotimer.util.usage.UsageShares;
import com.cube.nanotimer.util.view.AlgorithmFiguresBarView;
import com.cube.nanotimer.util.view.DeltaBarView;
import com.cube.nanotimer.util.view.KnowledgeRingView;
import com.cube.nanotimer.util.view.SolveStepBarView;
import com.cube.nanotimer.util.view.SolveStepBars;
import com.cube.nanotimer.util.view.StepPalette;
import com.cube.nanotimer.vo.CaseHistory;
import com.cube.nanotimer.vo.CubeType;
import com.cube.nanotimer.vo.CubeMethod;
import com.cube.nanotimer.vo.SolveStep;
import com.cube.nanotimer.vo.SolveTime;
import com.cube.nanotimer.vo.SolveType;
import com.cube.nanotimer.vo.StepStats;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Where the time goes: one solve type's last so many cube-read solves, read three ways.
 *
 * <p>Everything here is a number the app measured, or a sort or a subtraction of one. Nothing on
 * this screen is a judgement about what those numbers mean.
 *
 * <p>The step table's third column is the spread and not the worst. A maximum is owned by one
 * observation and never improves, so inside a window it only falls when the bad solve ages out and
 * over every solve it can never fall at all; a best has the same fragility and keeps its column
 * because a best is read as a record, where a worst is read as a description of how bad the step
 * routinely gets, which is not what a maximum measures.
 *
 * <p><b>Where this solve type has no cube-read solve, the Solve tab reads {@link AnalysisSample}
 * instead</b>, under a banner saying so. Its figures are about the solve type, and an empty one has
 * nothing real for the example to stand beside.
 *
 * <p><b>The Cases tab follows the reader, not the solve type.</b> Which cases they know is read over
 * every solve and drill, so for anyone a cube has ever read it shows their own standings, even
 * where the Solve tab is the example; only a reader with no cube-read solve anywhere gets the
 * example there too. The Plan tab is theirs alike.
 *
 * <p>The example cannot be swapped for the reader's own: on a solve type with no read solve that
 * would be an empty screen, and their first read solve replaces the example anyway.
 */
public class AnalysisActivity extends NanoTimerActivity implements SelectionHandler {

  private static final int ID_PLAN_LANGUAGE = 1;
  private static final String[] COACH_LANGUAGE_CODES = {"en", "fr", "es", "pt"};

  public static final String EXTRA_SOLVE_TYPE = "analysisSolveType";
  /** Which tab to open on, by ordinal, for a door that knows what it is pointing at. */
  public static final String EXTRA_TAB = "analysisTab";
  /** Opens the coach's join or purchase sheet over the Plan tab, for a door that already pitched it. */
  public static final String EXTRA_OPEN_OFFER = "analysisOpenOffer";
  /** The family the Cases tab opens narrowed to, for a door that knows which step it came from. */
  public static final String EXTRA_FAMILY = "analysisFamily";

  public static final int TAB_SOLVE = 0;
  private static final int TAB_CASES = 1;
  public static final int TAB_PLAN = 2;

  /** Room left above a card scrolled to, so it does not sit flush on the tab strip. */
  private static final int PRACTICE_SCROLL_GAP_DP = 16;


  /** How the shares are written, which is a whole number of points either way. */
  private static final String PERCENT_FORMAT = "%d%%";

  /** The narrowest the delta scale ever gets, so a solver in proportion does not read as wild. */
  private static final double MIN_DELTA_SCALE = 1.5;

  /** Of the half track: how far the widest delta reaches, leaving room before the edge. */
  private static final double WIDEST_DELTA_REACH = 0.92;

  // No count column: a step is reached in nearly every solve, so its count is the solve count and
  // ranking by it would rank nothing. The rows leave it out too.
  private static final int[] HEADING_LABELS = {0, R.string.drill_summary_cell_mean,
      R.string.drill_summary_cell_best, R.string.drill_stats_column_spread};
  private static final boolean[] OPENS_DESCENDING = {true, true, true, true};

  private SolveType solveType;
  private CubeMethod method;
  private AnalysisWindow window;
  /** The Cases tab's own window: each case's last solves, not the hub's last solves. */
  private AnalysisCaseWindow caseWindow;
  private SegmentedControl tabs;
  private CaseTableHeadings headings;
  private StepPalette palette;
  private MenuItem windowItem;
  private MenuItem feedbackItem;
  private MenuItem languageItem;
  private MenuItem askNowItem;
  private MenuItem reportItem;
  private boolean planShown;
  /** Shows the plan spinner, posted with a delay so a quick read never flashes it. */
  private final Runnable showPlanLoading = new Runnable() {
    @Override
    public void run() {
      findViewById(R.id.pbAnalysisPlanLoading).setVisibility(View.VISIBLE);
    }
  };
  private long shownPlanWrittenAt;
  private static final String FEATURED_PLAN = "featuredPlan";
  private long featuredPlan;
  private boolean resumed;
  private int dailyRequest;
  private boolean planLoaded;
  private boolean dailyPending;
  private int tab = TAB_SOLVE;
  private boolean loaded;
  private View solveRoot;
  private AnalysisCases cases;
  private CoachPlanView planView;
  private CoachPlanFeedbackView feedbackView;
  private CoachTodayView todayView;
  private CoachDailyView dailyView;
  /** The plan on the Plan tab, read again into the Today card on every resume. */
  private StoredCoachPlan shownPlan;
  /** The plan last kept for this solve type, hidden while the status card stands alone. */
  private StoredCoachPlan keptPlan;
  /** Whether the blank plan last drawn carries padlocks. */
  private boolean previewLocked;
  /** Whether the practice section holds blank sets rather than the coach's. */
  private boolean practiceTeaser;
  /** Null in a build made without a coach to ask. */
  private CoachClient coachClient;
  private CoachRead.Listener readListener;
  private CoachPractice.Inputs practiceAsked;
  /** The practice sets on show, drawn again when the user changes the cases to learn. */
  private List<CoachPractice.Set> practiceSets = Collections.emptyList();
  private CoachPlanStatus planStatus;
  private CoachBilling billing;
  private CoachBilling.Listener billingListener;
  private CoachBeta.Listener betaListener;
  private MethodStatistics statistics;
  private List<StepStats> oneAlgorithmCases = Collections.emptyList();
  private List<CaseKnowledge> known = Collections.emptyList();

  /** What the query returned, kept apart from what is drawn: the sample stands in front of it. */
  private MethodStatistics read;
  private List<StepStats> readOneAlgorithm = Collections.emptyList();
  private List<CaseKnowledge> readKnown = Collections.emptyList();
  private boolean knownRead;
  /** The standard-algorithms card's figures over the whole history, null until read. */
  private Map<String, AlgorithmFigures> algorithmFigures;
  /** The mean pauses of the steps planned without recognition, by step code; empty until read. */
  private Map<String, Long> stepPauses = Collections.emptyMap();
  /** Whether that read is on its way, which is what the card shows in place of its rows. */
  private boolean algorithmsReading;
  /** Moves and TPS over the window, null until its solves have been read. */
  private TurningFigures turningFigures;
  private boolean turningReading;
  /**
   * Whether a cube has ever read anything of theirs, a solve of any type or a drill. Null until that
   * read lands. It decides whether the example also stands in on the Cases and Plan tabs.
   */
  private Boolean hasOwnSolves;
  /** Whether this solve type's scrambles make a whole solve, which is what a breakdown reads. */
  private boolean wholeSolve;
  /** Whether a smart cube can read this puzzle at all, which only a 3x3 can. */
  private boolean readablePuzzle;
  private boolean ctaDismissed;
  private int[] chipPadding = {0, 0, 0, 0};

  /** The steps as the query returned them, in solving order, and what the table is ranked on. */
  private final List<StepStats> steps = new ArrayList<StepStats>();
  private final Map<StepStats, CaseRow> lines = new LinkedHashMap<StepStats, CaseRow>();

  @Override
  protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    setContentView(R.layout.analysis_screen);
    setTitle(R.string.analysis_title);

    solveType = (SolveType) getIntent().getSerializableExtra(EXTRA_SOLVE_TYPE);
    method = SolveTypeMethod.of(solveType);
    // A trainer's scramble sets up one step rather than a solve, so a solve of it has no cross to
    // measure and no PLL to reach: read as a whole solve it would print a breakdown of nothing.
    wholeSolve = solveType.getScrambleType() == null || solveType.getScrambleType().isDefault();
    readablePuzzle = solveType.getCubeTypeId() == CubeType.THREE_BY_THREE.getId();
    window = AnalysisWindow.of(Options.INSTANCE.getAnalysisWindow(
        AnalysisWindow.HUNDRED.ordinal()));
    caseWindow = AnalysisCaseWindow.of(Options.INSTANCE.getAnalysisCaseWindow(
        AnalysisCaseWindow.FIFTY.ordinal()));
    palette = StepPalette.cfop(this);

    showContext();

    tabs = new SegmentedControl(this, (LinearLayout) findViewById(R.id.llAnalysisTabs),
        new String[] {getString(R.string.analysis_tab_solve), getString(R.string.analysis_tab_cases),
            getString(R.string.analysis_tab_plan)},
        new SegmentedControl.Listener() {
          @Override
          public void onSegmentPicked(int index) {
            showTab(index);
          }
        });
    showCoachTag();
    solveRoot = findViewById(R.id.llAnalysisSolve);
    headings = new CaseTableHeadings(solveRoot, HEADING_LABELS,
        OPENS_DESCENDING, CaseTableHeadings.LABEL_COLUMN, new CaseTableHeadings.Listener() {
          @Override
          public void onRanked(int column, boolean descending) {
            rankSteps();
          }
        });
    headings.setLabel(R.string.analysis_column_step);
    headings.rankableLabel(false); // by step is solving order, cross first, as the delta card reads
    cases = new AnalysisCases(this, findViewById(R.id.llAnalysisCases), casesListener());
    cases.setFamily(getIntent().getStringExtra(EXTRA_FAMILY));
    planView = new CoachPlanView(this, (LinearLayout) findViewById(R.id.llAnalysisPlanAreas),
        solveType);
    feedbackView = new CoachPlanFeedbackView(this, solveType);
    todayView = new CoachTodayView(this, findViewById(R.id.llCoachToday));
    dailyView = new CoachDailyView(this, findViewById(R.id.llCoachTodayDaily));
    wireRead();
    wireSample();

    showTabStrip();
    int asked = savedInstanceState == null ? getIntent().getIntExtra(EXTRA_TAB, TAB_SOLVE)
        : savedInstanceState.getInt(EXTRA_TAB, TAB_SOLVE);
    if (savedInstanceState != null) {
      featuredPlan = savedInstanceState.getLong(FEATURED_PLAN);
    }
    tabs.setSelection(onlySolve() || (asked == TAB_PLAN && coachClient == null) ? TAB_SOLVE : asked);
    showTab(tabs.getSelection());
    if (savedInstanceState == null && getIntent().getBooleanExtra(EXTRA_OPEN_OFFER, false)) {
      planStatus.openOfferWhenShown();
    }
    loadKnowledge();
    loadOwnSolves();
    findViewById(R.id.pbAnalysisPlanLoading).postDelayed(showPlanLoading, 200);
    loadPlan();
    loadAlgorithmFigures();
    load();
  }

  @Override
  protected void onResume() {
    super.onResume();
    resumed = true;
    planStatus.refresh(); // days pass, and the solve types may have changed behind this screen
    if (coachClient != null) {
      coachClient.checkBetaIfStale();
    }
    showToday(); // solves and drills done since the tab was last drawn
    showPracticeForPlan();
    redrawPractice();
    if (knownRead) {
      loadKnowledge(); // a drill run from here may have learned cases since
    }
  }

  @Override
  protected void onPause() {
    resumed = false;
    super.onPause();
  }

  @Override
  protected void onSaveInstanceState(Bundle outState) {
    super.onSaveInstanceState(outState);
    outState.putInt(EXTRA_TAB, tab);
    outState.putLong(FEATURED_PLAN, featuredPlan);
  }

  @Override
  protected void onDestroy() {
    super.onDestroy();
    if (isFinishing() && planStatus != null) {
      planStatus.leave();
    }
    CoachRead.of(solveType).removeListener(readListener);
    CoachBeta.removeListener(betaListener);
    if (billing != null) {
      billing.removeListener(billingListener);
    }
  }

  @Override
  public boolean onCreateOptionsMenu(Menu menu) {
    getMenuInflater().inflate(R.menu.analysis_menu, menu);
    windowItem = menu.findItem(R.id.itAnalysisWindow);
    TextView chip = (TextView) windowItem.getActionView();
    // A background carries its own padding, and a shape has none, so the chip's is kept by hand.
    chipPadding = new int[] {chip.getPaddingLeft(), chip.getPaddingTop(), chip.getPaddingRight(),
        chip.getPaddingBottom()};
    chip.setOnClickListener(new View.OnClickListener() {
      @Override
      public void onClick(View v) {
        if (exampleOnTab()) {
          return; // the example is a label, not a window to pick
        }
        if (tab == TAB_CASES) {
          askForCaseWindow();
        } else {
          askForWindow();
        }
      }
    });
    feedbackItem = menu.findItem(R.id.itAnalysisPlanFeedback);
    languageItem = menu.findItem(R.id.itAnalysisPlanLanguage);
    askNowItem = menu.findItem(R.id.itAnalysisPlanAskNow);
    reportItem = menu.findItem(R.id.itAnalysisPlanReport);
    showPlanMenu();
    showWindow();
    return super.onCreateOptionsMenu(menu);
  }

  @Override
  public boolean onOptionsItemSelected(MenuItem item) {
    if (item.getItemId() == R.id.itAnalysisHelp) {
      DialogUtils.showFragment(this, AnalysisHelpDialog.newInstance(tab, exampleOnTab()));
      return true;
    }
    if (item.getItemId() == R.id.itAnalysisPlanFeedback) {
      CoachBetaLook look = CoachBetaLook.of(this);
      if (look != null) {
        Options.INSTANCE.setCoachFeedbackChoice(!look.asksFeedback());
        loadPlan();
      }
      return true;
    }
    if (item.getItemId() == R.id.itAnalysisPlanLanguage) {
      askForPlanLanguage();
      return true;
    }
    if (item.getItemId() == R.id.itAnalysisPlanAskNow) {
      confirmAskNow();
      return true;
    }
    if (item.getItemId() == R.id.itAnalysisPlanReport) {
      String planId = reportablePlanId();
      if (planId != null) {
        CoachPlanReportDialog.show(this, coachClient, planId);
      }
      return true;
    }
    return super.onOptionsItemSelected(item);
  }

  /**
   * Which slice of history the figures are read from, on the same line as what they are about.
   *
   * <p>Over the sample it is whose figures they are instead. There is nothing to window: the sample
   * is one hundred-solve tally rather than a hundred solves, so a control offering to read fifty of
   * them would be promising a filter it cannot run.
   */
  private void showWindow() {
    if (windowItem == null) {
      return;
    }
    // A trainer has no window worth offering: no slice of it will ever hold a step. Plan reads none.
    boolean offered = readAsSolve() && tab != TAB_PLAN;
    windowItem.setVisible(offered);
    if (!offered) {
      return;
    }
    boolean sampling = exampleOnTab();
    TextView chip = (TextView) windowItem.getActionView();
    if (sampling) {
      chip.setText(R.string.analysis_sample_chip); // no arrow: there is nothing to pick
    } else {
      int label = tab == TAB_CASES ? caseWindow.getLabelId() : window.getLabelId();
      chip.setText(getString(R.string.analysis_window_chip, getString(label)));
    }
    chip.setBackgroundResource(sampling ? R.drawable.analysis_sample_chip : R.drawable.row_chip);
    chip.setPadding(chipPadding[0], chipPadding[1], chipPadding[2], chipPadding[3]);
    chip.setTextColor(ContextCompat.getColor(this,
        sampling ? R.color.sample_ink : R.color.secondary_text));
  }

  /** What the screen is about, which over the sample is whose solves rather than which of theirs. */
  private void showContext() {
    ActionBar bar = getSupportActionBar();
    if (bar == null) {
      return;
    }
    // The context is what the screen is about rather than a control, so it rides on the app bar.
    String name = Utils.toSolveTypeLocalizedName(this, solveType.getName());
    if (exampleOnTab()) {
      bar.setSubtitle(getString(R.string.analysis_sample_subtitle));
    } else if (readAsSolve()) {
      // Their own method: off the example's tab, the example's method is not what is shown.
      bar.setSubtitle(getString(R.string.analysis_context, name,
          getString(SolveTypeMethod.nameOf(ownMethod()))));
    } else {
      // Naming a method here would claim these solves are read as one, which is the whole point of
      // what this screen is refusing to do for a trainer.
      bar.setSubtitle(name);
    }
  }

  private void askForWindow() {
    AnalysisWindow[] windows = AnalysisWindow.values();
    String[] labels = new String[windows.length];
    for (int i = 0; i < labels.length; i++) {
      labels[i] = getString(windows[i].getLabelId());
    }
    new AlertDialog.Builder(this, R.style.NanoTimerDialogTheme)
        .setTitle(R.string.analysis_window_title)
        .setSingleChoiceItems(labels, window.ordinal(), new DialogInterface.OnClickListener() {
          @Override
          public void onClick(DialogInterface dialog, int which) {
            dialog.dismiss();
            window = AnalysisWindow.values()[which];
            Options.INSTANCE.setAnalysisWindow(window.ordinal());
            showWindow();
            load();
          }
        })
        .show();
  }

  private void askForCaseWindow() {
    AnalysisCaseWindow[] windows = AnalysisCaseWindow.values();
    String[] labels = new String[windows.length];
    for (int i = 0; i < labels.length; i++) {
      labels[i] = getString(windows[i].getLabelId());
    }
    new AlertDialog.Builder(this, R.style.NanoTimerDialogTheme)
        .setTitle(R.string.analysis_case_window_title)
        .setSingleChoiceItems(labels, caseWindow.ordinal(), (dialog, which) -> {
          dialog.dismiss();
          caseWindow = windows[which];
          Options.INSTANCE.setAnalysisCaseWindow(caseWindow.ordinal());
          showWindow();
          loadCases();
        })
        .show();
  }

  /** Reads the Cases tab's table again alone, dropping an answer that lands after another pick. */
  private void loadCases() {
    final AnalysisCaseWindow asked = caseWindow;
    App.INSTANCE.getService().getOneAlgorithmCaseStatistics(solveType, ownMethod(),
        asked.perCase(),
        new DataCallback<List<StepStats>>() {
          @Override
          public void onData(final List<StepStats> oneAlgorithm) {
            runOnUiThread(() -> {
              if (asked == caseWindow && !isFinishing() && read != null) {
                show(read, oneAlgorithm);
              }
            });
          }
        });
  }

  /**
   * The Plan tab's overflow: plan feedback for whoever isn't required to give it, language, a
   * report on the plan shown, and a plan on demand where {@link #askNowOffered} allows it.
   */
  private void showPlanMenu() {
    if (feedbackItem == null) {
      return;
    }
    askNowItem.setVisible(tab == TAB_PLAN && askNowOffered());
    boolean coach = tab == TAB_PLAN && CoachClient.configured(this) != null;
    CoachBetaLook look = coach ? CoachBetaLook.of(this) : null;
    boolean choice = look != null && planShown && look.offersFeedbackChoice();
    feedbackItem.setVisible(choice);
    if (choice) {
      feedbackItem.setTitle(look.asksFeedback() ? R.string.coach_menu_feedback_hide
          : R.string.coach_menu_feedback_show);
    }
    languageItem.setVisible(coach);
    reportItem.setVisible(coach && reportablePlanId() != null);
  }

  /** The service's id for the plan on screen, null when it has none to report. */
  private String reportablePlanId() {
    if (!planShown || coachClient == null) {
      return null;
    }
    CoachBeta beta = CoachBeta.of(this);
    return beta.isLastPlan(solveType.getId(), shownPlanWrittenAt) ? beta.getPlanId() : null;
  }

  /** Which language the next plans are written in, the app's own first. */
  private void askForPlanLanguage() {
    String[] allCodes = getResources().getStringArray(R.array.language_codes);
    String[] names = getResources().getStringArray(R.array.languages);
    int[] flags = Utils.languageFlags();
    String appCode = CoachGlossary.Language.of(Utils.appLanguage(this)).code();
    String appSelected = COACH_LANGUAGE_CODES[
        Math.max(0, Arrays.asList(COACH_LANGUAGE_CODES).indexOf(appCode))];
    int appAll = Math.max(0, Arrays.asList(allCodes).indexOf(appSelected));
    ArrayList<String> labels = new ArrayList<>();
    ArrayList<Integer> icons = new ArrayList<>();
    labels.add(getString(R.string.coach_plan_language_app, names[appAll]));
    icons.add(flags[appAll]);
    for (String code : COACH_LANGUAGE_CODES) {
      int i = Arrays.asList(allCodes).indexOf(code);
      labels.add(names[i]);
      icons.add(flags[i]);
    }
    int picked = Arrays.asList(COACH_LANGUAGE_CODES)
        .indexOf(Options.INSTANCE.getCoachPlanLanguage());
    DialogUtils.showFragment(this, SelectorFragmentDialog
        .newInstance(ID_PLAN_LANGUAGE, labels, icons, getString(R.string.coach_menu_plan_language),
            true, this)
        .setSelection(picked + 1));
  }

  @Override
  public void itemSelected(int id, int position) {
    if (id != ID_PLAN_LANGUAGE || position < 0) {
      return;
    }
    Options.INSTANCE.setCoachPlanLanguage(
        position == 0 ? null : COACH_LANGUAGE_CODES[position - 1]);
    Toast.makeText(this, R.string.coach_plan_language_next, Toast.LENGTH_SHORT).show();
  }

  private void showCoachTag() {
    CoachBetaLook look = CoachBetaLook.of(this);
    boolean beta = look != null && look.planTag();
    tabs.setSegmentMarked(TAB_PLAN, !beta);
    tabs.setSegmentTag(TAB_PLAN, getString(R.string.analysis_tab_plan),
        beta ? getString(R.string.coach_beta_tag) : null);
  }

  private void showTab(int tab) {
    boolean moved = this.tab != tab;
    this.tab = tab;
    if (tab != TAB_PLAN) {
      featuredPlan = 0;
    } else if (moved && resumed) {
      showToday();
      showPracticeForPlan();
    }
    if (moved && tab == TAB_CASES && knownRead) {
      loadKnowledge();
    }
    showWhatIsReadable();
    showPlanMenu();
    showWindow(); // each tab has its own window, and Plan none
    showContext();
    showSample();
    if (moved) {
      // A tab is a different question, so it starts at its own first answer rather than at
      // whatever depth the last one was left scrolled to.
      final ScrollView scroll = findViewById(R.id.svAnalysis);
      scroll.post(new Runnable() {
        @Override
        public void run() {
          scroll.scrollTo(0, 0);
        }
      });
    }
  }

  /**
   * What the picked tab can show, or the line saying why it cannot. Both are decided here rather
   * than where they are caused, because the read is asynchronous and a window changed on one tab
   * lands while another is picked.
   */
  private void showWhatIsReadable() {
    // Plan reads no window: it shows the plan kept for the solve type, or what a plan is.
    boolean measured = tab == TAB_SOLVE || tab == TAB_CASES;
    boolean readable = loaded && !steps.isEmpty();
    solveRoot.setVisibility(tab == TAB_SOLVE && readable ? View.VISIBLE : View.GONE);
    findViewById(R.id.llAnalysisCases)
        .setVisibility(tab == TAB_CASES && readable ? View.VISIBLE : View.GONE);
    findViewById(R.id.llAnalysisPlan).setVisibility(tab == TAB_PLAN ? View.VISIBLE : View.GONE);
    // Nothing at all until the first read lands, rather than a moment of "you have no solves".
    TextView empty = (TextView) findViewById(R.id.tvAnalysisEmpty);
    // Nor while it is unknown whether the reader gets the example.
    boolean deciding = readAsSolve() && loaded && hasOwnSolves == null;
    empty.setVisibility(measured && loaded && !readable && !deciding ? View.VISIBLE : View.GONE);
    empty.setText(emptyLine());
  }

  /**
   * Whether a solve of this type is something a cube reads end to end, which is what every figure
   * on the Solve tab is a share of. A puzzle no cube turns and a scramble that sets up one step
   * both fail it, and the screen says which rather than sending the reader off to solve more.
   */
  private boolean readAsSolve() {
    return canAnalyse(solveType);
  }

  /**
   * Whether this solve type has a breakdown to offer at all, asked before the screen is opened:
   * the drawer dims its rows for a type that fails it rather than opening a hub whose whole content
   * is the reason it is empty.
   *
   * <p>Three ways to fail, and none of them is a matter of solving more. A cube only turns a 3x3.
   * A trainer's scramble sets up one step, so there is no whole solve to take shares of. And a type
   * that times its own steps already has a breakdown, the solver's own: reading a second one off
   * the cube would put two different answers to one question in the same app.
   */
  public static boolean canAnalyse(SolveType solveType) {
    return solveType != null
        && solveType.getCubeTypeId() == CubeType.THREE_BY_THREE.getId()
        && (solveType.getScrambleType() == null || solveType.getScrambleType().isDefault())
        && !solveType.hasSteps();
  }

  /** The strip goes away entirely where there is only one tab to pick. */
  private void showTabStrip() {
    boolean only = onlySolve();
    findViewById(R.id.llAnalysisTabs).setVisibility(only ? View.GONE : View.VISIBLE);
    if (only && tab != TAB_SOLVE) {
      tabs.setSelection(TAB_SOLVE); // the control is hidden, not forgotten: it can come back
      showTab(TAB_SOLVE);
    }
    // A build with no coach has no plan to show, nor any to sell.
    tabs.setSegmentVisible(TAB_PLAN, coachClient != null);
    if (coachClient == null && tab == TAB_PLAN) {
      tabs.setSelection(TAB_SOLVE);
      showTab(TAB_SOLVE);
    }
  }

  /**
   * Whether the hub is this solve type's Solve tab and nothing else. A blind solve is read as a
   * memo and the pieces it solved: there is no set to deal a case from, so the Cases tab can only
   * ever say so, and a plan is written out of cases. One tab is not a choice, so the strip goes.
   */
  private boolean onlySolve() {
    return ownMethod() == CubeMethod.BLIND && !sampleEverywhere();
  }

  /**
   * Why there is nothing to show, in the order the reasons rule each other out. Every reason
   * {@link #canAnalyse} refuses a type for has a line here, so a hub opened for one anyway says
   * which rather than telling the reader to go and solve more, which could never help.
   */
  private int emptyLine() {
    if (!readablePuzzle) {
      return R.string.analysis_empty_puzzle;
    }
    if (!wholeSolve) {
      return R.string.analysis_empty_scramble;
    }
    return solveType.hasSteps() ? R.string.analysis_empty_steps : R.string.analysis_empty;
  }

  /**
   * What the solver knows, read on opening and again on coming back or onto the Cases tab, since a
   * drill learns cases behind this screen. It does not depend on the window the figures are read
   * over: whether a case goes in unaided is a fact about the solver.
   *
   * <p>No solves asked for. What the Cases tab wants from the history is the statuses, and the
   * solves come along only for a screen that reads the moves back out of them.
   */
  private void loadKnowledge() {
    App.INSTANCE.getService().getCaseHistory(0, new DataCallback<CaseHistory>() {
      @Override
      public void onData(final CaseHistory history) {
        runOnUiThread(new Runnable() {
          @Override
          public void run() {
            readKnown = history.getCases();
            knownRead = true;
            // Which read lands first is not fixed, and the sample owns both halves or neither.
            if (!sampleEverywhere()) {
              known = readKnown;
              showCases();
            }
            if (findViewById(R.id.llAnalysisPractice).getVisibility() == View.VISIBLE
                && practiceTeaser) {
              planView.setPracticeTeaser((LinearLayout) findViewById(R.id.llAnalysisPracticeSets),
                  learnNextOffered());
            }
          }
        });
      }
    });
  }

  /** Asked once for the life of the screen: owning a cube is not a fact about the window. */
  private void loadOwnSolves() {
    App.INSTANCE.getService().hasAnySmartcubeReading(new DataCallback<Boolean>() {
      @Override
      public void onData(final Boolean any) {
        runOnUiThread(new Runnable() {
          @Override
          public void run() {
            hasOwnSolves = any;
            // Which read lands first is not fixed, and this one can turn the example off.
            if (loaded) {
              draw();
            }
          }
        });
      }
    });
  }

  private void load() {
    loadTurning();
    App.INSTANCE.getService().getMethodStatistics(solveType, ownMethod(), window.solves(),
        new DataCallback<MethodStatistics>() {
          @Override
          public void onData(final MethodStatistics statistics) {
            App.INSTANCE.getService().getOneAlgorithmCaseStatistics(solveType, ownMethod(),
                caseWindow.perCase(), new DataCallback<List<StepStats>>() {
                  @Override
                  public void onData(final List<StepStats> oneAlgorithm) {
                    runOnUiThread(new Runnable() {
                      @Override
                      public void run() {
                        show(statistics, oneAlgorithm);
                      }
                    });
                  }
                });
          }
        });
  }

  /**
   * Reads every solve in the window that has not been read before, off the service's own thread,
   * and drops an answer that lands after the window has changed again. What it had to read is
   * handed back to be kept, so opening this tab again reads nothing.
   */
  private void loadTurning() {
    stepPauses = Collections.emptyMap();
    turningFigures = null;
    final AnalysisWindow asked = window;
    final CubeMethod solved = SolveTypeMethod.of(solveType);
    turningReading = readAsSolve() && solved != CubeMethod.BLIND; // the method solves query skips blind
    showTurning();
    if (!turningReading) {
      return;
    }
    App.INSTANCE.getService().getMethodSolves(solveType, solved, window.solves(),
        new DataCallback<List<SolveTime>>() {
          @Override
          public void onData(final List<SolveTime> solves) {
            if (!StepPauses.pales(solved)) { // nothing kept to read through: read them here
              showTurningRead(asked, TurningFigures.readFrom(solves, SolveReadings.none(), solved),
                  Collections.<String, Long>emptyMap());
              return;
            }
            App.INSTANCE.getService().getSolveReadings(SolveReadings.idsOf(solves),
                SolveReading.VERSION, new DataCallback<Map<Long, String>>() {
                  @Override
                  public void onData(Map<Long, String> kept) { // off the main thread already
                    SolveReadings readings = new SolveReadings(kept);
                    Map<String, Long> pauses = StepPauses.fromReadings(solves, readings, solved);
                    TurningFigures turning = TurningFigures.readFrom(solves, readings, solved);
                    App.INSTANCE.getService().saveSolveReadings(readings.unkept(),
                        SolveReading.VERSION, null);
                    showTurningRead(asked, turning, pauses);
                  }
                });
          }
        });
  }

  /** Whole history, not the window: a rare case's last say can be hundreds of solves back. */
  private void loadAlgorithmFigures() {
    algorithmFigures = null;
    final CubeMethod solved = SolveTypeMethod.of(solveType);
    algorithmsReading = (solved == CubeMethod.CFOP || solved == CubeMethod.ROUX) && readAsSolve();
    showAlgorithmFigures();
    if (!algorithmsReading) {
      return;
    }
    App.INSTANCE.getService().getRecentCaseSolves(solveType, solved, AlgorithmFigures.RECENT,
        new DataCallback<List<SolveTime>>() {
          @Override
          public void onData(final List<SolveTime> solves) {
            App.INSTANCE.getService().getSolveReadings(SolveReadings.idsOf(solves),
                SolveReading.VERSION, new DataCallback<Map<Long, String>>() {
                  @Override
                  public void onData(Map<Long, String> kept) { // off the main thread already
                    SolveReadings readings = new SolveReadings(kept);
                    Map<String, AlgorithmFigures> figures =
                        AlgorithmFiguresReader.readFrom(solves, readings, solved);
                    App.INSTANCE.getService().saveSolveReadings(readings.unkept(),
                        SolveReading.VERSION, null);
                    showAlgorithmsRead(figures);
                  }
                });
          }
        });
  }

  /** Hands the algorithm figures read off the main thread to their card. */
  private void showAlgorithmsRead(final Map<String, AlgorithmFigures> figures) {
    runOnUiThread(new Runnable() {
      @Override
      public void run() {
        if (!isFinishing()) {
          algorithmFigures = figures;
          algorithmsReading = false;
          showAlgorithmFigures();
        }
      }
    });
  }

  /** Hands figures read off the main thread to the strip and the bar, unless the window changed. */
  private void showTurningRead(final AnalysisWindow asked, final TurningFigures figures,
      final Map<String, Long> pauses) {
    runOnUiThread(new Runnable() {
      @Override
      public void run() {
        if (asked == window && !isFinishing()) {
          turningFigures = figures;
          turningReading = false;
          stepPauses = pauses;
          showComposition();
          if (!steps.isEmpty()) {
            showSteps(); // its meters split as the bar does
          }
          showTurning();
        }
      }
    });
  }

  /** Moves, TPS and time paused per solve, under the mean; a placeholder while they are read. */
  private void showTurning() {
    View strip = findViewById(R.id.llAnalysisTurning);
    TurningFigures figures = sampling() ? AnalysisSample.turning(method) : turningFigures;
    boolean reading = turningReading && !sampling();
    if (!reading && (figures == null || figures.getSolves() == 0)) {
      strip.setVisibility(View.GONE);
      return;
    }
    strip.setVisibility(View.VISIBLE);
    String wait = getString(R.string.analysis_turning_wait);
    FormatterService format = FormatterService.INSTANCE;
    // A dot in every language, as the time beside them has: one row, one decimal mark.
    showTurningCell(R.id.llAnalysisTurningMoves, R.string.analysis_turning_moves, reading ? wait
        : String.format(Locale.US, "%.1f", figures.getMeanMoves()));
    showTurningCell(R.id.llAnalysisTurningTps, R.string.analysis_turning_tps,
        reading ? wait : String.format(Locale.US, "%.2f", figures.getTps()));
    showTurningCell(R.id.llAnalysisTurningPaused, R.string.analysis_turning_paused,
        reading ? wait : format.formatSolveTime(pausedMs()));
  }

  /** The pale part of the composition bar, off the same segments, so the two always agree. */
  private long pausedMs() {
    long paused = 0;
    for (SolveStep segment : SolveStepBars.averages(steps, shownPauses())) {
      paused += segment.getRecognitionMs();
    }
    return paused;
  }

  /** Never over the example: its steps are invented, and the pauses would be the reader's own. */
  private Map<String, Long> shownPauses() {
    return sampling() ? Collections.<String, Long>emptyMap() : stepPauses;
  }

  private void showTurningCell(int id, int label, String value) {
    View cell = findViewById(id);
    ((TextView) cell.findViewById(R.id.tvAnalysisTurningValue)).setText(value);
    ((TextView) cell.findViewById(R.id.tvAnalysisTurningLabel)).setText(
        getString(label).toUpperCase(getResources().getConfiguration().locale));
  }

  private void showAlgorithmFigures() {
    View card = findViewById(R.id.llAnalysisAlgorithmsCard);
    boolean sampling = sampling();
    // The example's own figures, never the reader's under its invented steps.
    Map<String, AlgorithmFigures> shownFigures =
        sampling ? AnalysisSample.algorithms(method) : algorithmFigures;
    boolean reading = algorithmsReading && !sampling;
    boolean any = false;
    if (shownFigures != null) {
      for (AlgorithmFigures figures : shownFigures.values()) {
        any |= figures.getNotSeen() < figures.getSetSize();
      }
    }
    boolean shown = any || reading;
    card.setVisibility(shown ? View.VISIBLE : View.GONE);
    LinearLayout rows = findViewById(R.id.llAnalysisAlgorithmsRows);
    ViewGroup key = findViewById(R.id.llAnalysisAlgorithmsKey);
    // The replay takes a moment, so the card waits in place rather than arriving under a table the
    // reader has already scrolled past.
    findViewById(R.id.llAnalysisAlgorithmsReading)
        .setVisibility(reading ? View.VISIBLE : View.GONE);
    rows.setVisibility(reading ? View.GONE : View.VISIBLE);
    key.setVisibility(reading ? View.GONE : View.VISIBLE);
    if (!shown || reading) {
      return;
    }
    rows.removeAllViews();
    LayoutInflater inflater = LayoutInflater.from(this);
    for (Map.Entry<String, AlgorithmFigures> family : shownFigures.entrySet()) {
      AlgorithmFigures figures = family.getValue();
      View row = inflater.inflate(R.layout.analysis_algorithms_row, rows, false);
      ((TextView) row.findViewById(R.id.tvAnalysisAlgorithmsName))
          .setText(Utils.toSmartCubeStepLocalizedName(this, family.getKey(), 0));
      ((AlgorithmFiguresBarView) row.findViewById(R.id.vAnalysisAlgorithmsBar)).setCounts(
          figures.getStandard(), figures.getNotStandard(), figures.getSetSize());
      ((TextView) row.findViewById(R.id.tvAnalysisAlgorithmsCount)).setText(getString(
          R.string.analysis_algorithms_count, figures.getStandard(), figures.getSetSize()));
      ((TextView) row.findViewById(R.id.tvAnalysisAlgorithmsExtra))
          .setText(String.valueOf(figures.getExtraMoves()));
      final Set<String> notStandard = figures.getNotStandardCases();
      final CaseSet set = notStandard.isEmpty() ? null
          : CaseSets.ofCase(notStandard.iterator().next());
      // The example's cases are invented: nothing of the reader's to open.
      if (!sampling && set != null) {
        row.findViewById(R.id.ivAnalysisAlgorithmsChevron).setVisibility(View.VISIBLE);
        TypedValue ripple = new TypedValue();
        getTheme().resolveAttribute(android.R.attr.selectableItemBackground, ripple, true);
        row.setBackgroundResource(ripple.resourceId);
        row.setOnClickListener(v -> startActivity(
            CaseSetActivity.notStandard(this, set.id(), notStandard)));
      }
      rows.addView(row);
    }

    key.removeAllViews();
    int hue = ContextCompat.getColor(this, R.color.lightblue);
    addAlgorithmsKey(key, inflater, hue, R.string.analysis_algorithms_standard);
    addAlgorithmsKey(key, inflater, hue & 0x00FFFFFF | KnowledgeRingView.SEEN_ALPHA << 24,
        R.string.analysis_algorithms_not_standard);
    addAlgorithmsKey(key, inflater, ContextCompat.getColor(this, R.color.hero_inset),
        R.string.analysis_algorithms_not_seen);
  }

  private void addAlgorithmsKey(ViewGroup key, LayoutInflater inflater, int color, int name) {
    View entry = inflater.inflate(R.layout.analysis_algorithms_key, key, false);
    entry.findViewById(R.id.vAnalysisAlgorithmsKeySwatch).setBackgroundColor(color);
    ((TextView) entry.findViewById(R.id.tvAnalysisAlgorithmsKeyName)).setText(name);
    key.addView(entry);
  }

  private void show(MethodStatistics statistics, List<StepStats> oneAlgorithm) {
    read = statistics;
    readOneAlgorithm = oneAlgorithm;
    loaded = true;
    draw();
  }

  /**
   * Whether the example stands in for the reader's figures: this solve type makes whole solves,
   * its window holds none of them, and it is known whether a cube ever read one of theirs.
   */
  private boolean sampling() {
    return readAsSolve() && loaded && read != null && read.getFamilies().isEmpty()
        && hasOwnSolves != null;
  }

  /** Whether no cube has ever read a solve of the reader's, so the example stands in on every tab. */
  private boolean sampleEverywhere() {
    return sampling() && Boolean.FALSE.equals(hasOwnSolves);
  }

  /** Whether the tab being shown reads the example. */
  private boolean exampleOnTab() {
    return tab == TAB_SOLVE ? sampling() : sampleEverywhere();
  }

  private CubeMethod ownMethod() {
    return SolveTypeMethod.of(solveType);
  }

  /** Everything the figures decide, off whichever set of them is being read. */
  private void draw() {
    boolean sampling = sampling();
    // The example solves Roux for a Roux type and CFOP for any other, and a figure keyed on the
    // method has to name the solve being drawn rather than the one that is not there.
    CubeMethod own = ownMethod();
    method = sampling ? AnalysisSample.methodFor(own) : own;
    statistics = sampling ? AnalysisSample.statistics(method) : read;
    boolean everywhere = sampleEverywhere();
    oneAlgorithmCases = everywhere ? AnalysisSample.oneAlgorithmCases(method) : readOneAlgorithm;
    known = everywhere ? AnalysisSample.knowledge(method) : readKnown;
    showTabStrip();
    showContext();
    showWindow();
    showSample();
    showRead();
    showDeltaLabel();

    steps.clear();
    steps.addAll(statistics.getFamilies());
    // The palette is the method's own step order, so a Roux first block is the colour a cross is.
    palette = StepPalette.of(this, familyCodes());

    showWhatIsReadable();
    if (steps.isEmpty()) {
      return;
    }
    showHero(statistics);
    showDeltas();
    showAlgorithmFigures();
    // Before the step table: which families have cases is what decides a step row's chevron, and
    // it is known from the statistics alone, so it does not wait on the case history.
    showCases();
    showSteps();
  }

  private void wireSample() {
    findViewById(R.id.buAnalysisSampleConnect).setOnClickListener(new View.OnClickListener() {
      @Override
      public void onClick(View v) {
        DialogUtils.showFragment(AnalysisActivity.this, new SmartCubeConnectDialog());
      }
    });
    ShopSheet.bindForNewcomer(findViewById(R.id.shopLinkLine), getSupportFragmentManager());
    findViewById(R.id.buAnalysisSampleBrowse).setOnClickListener(new View.OnClickListener() {
      @Override
      public void onClick(View v) {
        ctaDismissed = true;
        showSample();
      }
    });
  }

  /**
   * The badge and the one thing there is to do about it. The badge sits above the tabs and outside
   * the scroll, because it is a caveat on every figure under it rather than a card among them.
   */
  private void showSample() {
    boolean shown = exampleOnTab();
    boolean everywhere = sampleEverywhere();
    findViewById(R.id.llAnalysisSampleBanner).setVisibility(shown ? View.VISIBLE : View.GONE);
    if (shown) {
      ((TextView) findViewById(R.id.tvAnalysisSampleBanner)).setText(getString(everywhere
          ? R.string.analysis_sample_banner : R.string.analysis_sample_banner_owner,
          AnalysisSample.SOLVES));
    }
    // At the foot of Solve, so the whole reading is walked before anything is asked for. A reader
    // with a cube has nothing to connect.
    findViewById(R.id.llAnalysisSampleCta)
        .setVisibility(everywhere && !ctaDismissed ? View.VISIBLE : View.GONE);
  }

  private void wireRead() {
    coachClient = CoachClient.configured(this);
    billing = CoachBilling.of(this);
    planStatus = new CoachPlanStatus(this, (ViewGroup) findViewById(R.id.llAnalysisPlan), solveType,
        coachClient, billing);
    planStatus.setRateNow(new Runnable() {
      @Override
      public void run() {
        feedbackView.scrollToRate();
      }
    });
    planStatus.setLookListener(new CoachPlanStatus.LookListener() {
      @Override
      public void onLookChanged(CoachPlanStatus.Look look) {
        // Posted: it is told from inside a refresh, which redrawing the plan would start again.
        findViewById(R.id.llAnalysisPlan).post(new Runnable() {
          @Override
          public void run() {
            if (!isFinishing()) {
              showPlan(keptPlan);
            }
          }
        });
      }
    });
    final CoachRead read = CoachRead.of(solveType);
    readListener = new CoachRead.Listener() {
      @Override
      public void onReadChanged(CoachRead changed) {
        showRead();
        if (changed.getState() == CoachRead.State.IDLE) {
          loadPlan(); // idle after reading means a plan was saved
        }
      }
    };
    read.setListener(readListener);
    // The beta's pitch, questions and tags are drawn from the last status, so a new one redraws.
    betaListener = new CoachBeta.Listener() {
      @Override
      public void onBetaChanged() {
        if (!isFinishing()) {
          showCoachTag();
          loadPlan();
        }
      }
    };
    CoachBeta.addListener(betaListener);
    wireBilling();
  }

  private void wireBilling() {
    if (billing == null) {
      return;
    }
    billingListener = new CoachBilling.Listener() {
      @Override
      public void onBillingChanged() {
        showRead(); // a purchase changes what the tab offers, and Play's prices what it says
      }
    };
    billing.addListener(billingListener);
    findViewById(R.id.buAnalysisPlanCopyPurchase).setOnClickListener(new View.OnClickListener() {
      @Override
      public void onClick(View v) {
        String token = CoachAccess.of(AnalysisActivity.this).getPurchaseToken();
        if (token != null) {
          DialogUtils.copyToClipboard(AnalysisActivity.this, "purchase token", token,
              R.string.coach_id_copied);
        }
      }
    });
  }

  private boolean debuggable() {
    return (getApplicationInfo().flags & ApplicationInfo.FLAG_DEBUGGABLE) != 0;
  }

  /**
   * Whether the tab says what Play last answered. A release does only when built for it, since a
   * debug build is not a package Play sells to.
   */
  private boolean purchaseDebugOffered() {
    return billing != null
        && (debuggable() || getResources().getBoolean(R.bool.coach_purchase_debug));
  }

  /**
   * What an ask changes on the tab: the status row, and the practice where there is a coach and
   * something of theirs to read. The coach reads CFOP only, and never the example: a plan written
   * off somebody else's figures would be kept as theirs. The blank silhouette asks nothing, so a
   * reader without the coach still gets it over the example.
   */
  private void showRead() {
    planStatus.refresh();
    showPracticeForPlan();
    showAskNow();
  }

  private void showPracticeForPlan() {
    // A cube owner's Plan is their own, so it follows their method, not the Solve tab's example.
    CubeMethod planned = sampleEverywhere() ? method : ownMethod();
    showPractice(coachClient != null && readAsSolve() && loaded && planned == CubeMethod.CFOP
        && planStatus.getLook() != CoachPlanStatus.Look.ALONE, sampleEverywhere());
  }

  /**
   * Whether the menu offers a plan now, whatever the schedule says: debug builds, and releases
   * carrying the owner's token, which bundleRelease refuses to build. The service still caps the
   * plans a device gets each week.
   */
  private boolean askNowOffered() {
    return coachClient != null && CoachPlans.eligible(solveType)
        && (debuggable() || !getString(R.string.coach_token).isEmpty());
  }

  private void confirmAskNow() {
    DialogUtils.showYesNoConfirmation(this,
        "Request a new plan now? It replaces the plan you are following.", new YesNoListener() {
          @Override
          public void onYes() {
            CoachPlanWorker.askNow(AnalysisActivity.this, solveType);
          }
        });
  }

  /** How the last plan on demand ended, then what Play last answered. */
  private void showAskNow() {
    boolean offered = askNowOffered();
    showPlanMenu();
    CoachRead read = CoachRead.of(solveType);
    boolean failed = offered && read.getState() == CoachRead.State.FAILED;
    findViewById(R.id.llAnalysisPlanDebug)
        .setVisibility(failed || purchaseDebugOffered() ? View.VISIBLE : View.GONE);
    TextView status = findViewById(R.id.tvAnalysisPlanDebugStatus);
    status.setVisibility(failed ? View.VISIBLE : View.GONE);
    if (failed) {
      status.setText(failureLine(read));
    }
    showPurchaseDebug();
  }

  /** What Play last said and what the coach is being sent, for whoever is testing a purchase. */
  private void showPurchaseDebug() {
    boolean offered = purchaseDebugOffered();
    findViewById(R.id.llAnalysisPlanPurchaseDebug).setVisibility(offered ? View.VISIBLE : View.GONE);
    if (!offered) {
      return;
    }
    String token = CoachAccess.of(this).getPurchaseToken();
    String sent = token == null ? "No purchase to send"
        : coachClient.accessEnded() ? "Purchase kept, and the coach says it has ended"
        : "Purchase sent with every request";
    String said = billing.getStatus();
    ((TextView) findViewById(R.id.tvAnalysisPlanPurchaseStatus))
        .setText(said.isEmpty() ? sent : sent + "\n" + said);
    findViewById(R.id.buAnalysisPlanCopyPurchase)
        .setVisibility(token != null ? View.VISIBLE : View.GONE);
  }

  /**
   * The standing practice under the plan: the sets last kept at once, then asked for afresh when
   * {@link CoachPractice#refresh} finds them due, once a day or when a learning drill clears cases.
   */
  private void showPractice(boolean offered, boolean sampling) {
    View preview = findViewById(R.id.llAnalysisPlanPreview);
    if (!offered || (sampling && coachClient.hasAccess())) {
      preview.setVisibility(View.GONE);
      findViewById(R.id.llAnalysisPractice).setVisibility(View.GONE);
      return;
    }
    // A plan is never drawn as an example: what the install would get is drawn blank instead.
    boolean locked = !coachClient.hasAccess();
    // A member waiting on a first plan sees the same blank plan, as what is coming.
    boolean first = !locked && waitingOnFirstPlan();
    boolean blank = locked || first;
    if (blank && (preview.getVisibility() != View.VISIBLE || previewLocked != locked)) {
      planView.setPreview(preview, locked);
      previewLocked = locked;
    }
    preview.setVisibility(blank ? View.VISIBLE : View.GONE);
    ((TextView) preview.findViewById(R.id.tvCoachPreviewTitle))
        .setText(first ? R.string.coach_preview_first_title : R.string.coach_preview_title);
    if (locked) {
      practiceAsked = null;
      practiceTeaser = true;
      findViewById(R.id.llAnalysisPractice).setVisibility(View.VISIBLE);
      planView.setPracticeTeaser((LinearLayout) findViewById(R.id.llAnalysisPracticeSets),
          learnNextOffered());
      return;
    }
    // The sets exclude today's cases. Keep the saved sets while the plan and daily drill load.
    if (!planLoaded || dailyPending) {
      drawPractice(CoachPractice.kept(solveType));
      return;
    }
    CoachPractice.Inputs inputs = CoachPractice.inputs(solveType);
    if (inputs.matches(practiceAsked)) {
      if (practiceSets.isEmpty()) {
        drawPractice(practiceSets); // blank sets come and go with the first plan's wait
        return;
      }
      LinearLayout sets = findViewById(R.id.llAnalysisPracticeSets);
      findViewById(R.id.llAnalysisPractice).setVisibility(
          sets.getChildCount() == 0 ? View.GONE : View.VISIBLE);
      return;
    }
    practiceAsked = inputs;
    drawPractice(CoachPractice.kept(solveType));
    CoachPractice.refresh(coachClient, solveType, ownMethod(), inputs, new CoachPractice.Listener() {
      @Override
      public void onPractice(List<CoachPractice.Set> sets) {
        if (!isFinishing() && !isDestroyed() && practiceAsked == inputs) {
          drawPractice(sets);
        }
      }

      @Override
      public void onAccessEnded() {
        if (!isFinishing() && !isDestroyed()) {
          showRead();
        }
      }
    });
  }

  /** Whether this is the plans' own type with no plan written yet, for a member. */
  private boolean waitingOnFirstPlan() {
    return !planShown && planStatus.getLook() == CoachPlanStatus.Look.FIRST;
  }

  /** Back from the learn-next picker, which writes the pick through as it goes. */
  private void redrawPractice() {
    if (!isFinishing() && !practiceSets.isEmpty()) {
      drawPractice(practiceSets);
    }
  }

  private void drawPractice(List<CoachPractice.Set> sets) {
    practiceSets = sets;
    LinearLayout into = findViewById(R.id.llAnalysisPracticeSets);
    // Before a first plan there are no sets yet: the blank ones go with the blank plan.
    practiceTeaser = sets.isEmpty() && waitingOnFirstPlan();
    if (practiceTeaser) {
      planView.setPracticeTeaser(into, learnNextOffered());
    } else {
      planView.setPractice(into, sets);
    }
    findViewById(R.id.llAnalysisPractice)
        .setVisibility(into.getChildCount() == 0 ? View.GONE : View.VISIBLE);
  }

  /**
   * The step whose cases the teaser shows to learn next, or null: PLL while one has been seen never
   * done in one algorithm, as the service puts PLL first; otherwise OLL while one has, or none has
   * been seen known at all.
   */
  private String learnNextOffered() {
    if (!knownRead) {
      return null; // drawn again once read, rather than shown and then taken away
    }
    int knownOlls = 0;
    boolean ollToLearn = false;
    for (CaseKnowledge stepCase : readKnown) {
      boolean toLearn = stepCase.getStatus() == CaseKnowledge.Status.TO_LEARN;
      if (toLearn && "pll".equals(stepCase.getCaseSet())) {
        return "pll";
      }
      if ("oll".equals(stepCase.getCaseSet())) {
        ollToLearn |= toLearn;
        if (stepCase.getStatus() == CaseKnowledge.Status.KNOWN) {
          knownOlls++;
        }
      }
    }
    return ollToLearn || knownOlls == 0 ? "oll" : null;
  }

  /** What went wrong, grouped by what the reader can do about it rather than by what broke. */
  private String failureLine(CoachRead read) {
    CoachReply failure = read.getFailure();
    switch (failure.getKind()) {
      case UNREACHABLE:
        return getString(R.string.coach_refused_unreachable);
      case UNREADABLE:
        return getString(R.string.coach_refused_update);
      default:
        break;
    }
    switch (failure.getRefusal()) {
      case INSUFFICIENT_DATA:
        int more = CoachPayloadBuilder.PLAN_FLOOR - read.getSolveCount();
        // Unknown, or refused with enough solves anyway: no count to give that would be true.
        if (read.getSolveCount() < 0 || more <= 0) {
          return getString(R.string.coach_refused_thin);
        }
        return getResources().getQuantityString(R.plurals.coach_refused_too_few, more,
            CoachPayloadBuilder.PLAN_FLOOR, read.getSolveCount(), more);
      case WEEKLY_CAP_REACHED:
        return read.getAskAgainAt() == 0 ? getString(R.string.coach_refused_cap_undated)
            : getString(R.string.coach_refused_cap,
                DateFormat.getDateInstance(DateFormat.MEDIUM).format(new Date(read.getAskAgainAt())));
      case RATE_LIMITED:
        return getString(R.string.coach_refused_busy);
      case PLAN_REJECTED:
        return getString(R.string.coach_refused_rejected);
      case UNAUTHORIZED:
        return getString(R.string.coach_refused_device);
      case NO_ACCESS:
        return getString(R.string.coach_subscription_ended);
      case PAYLOAD_INVALID:
      case PAYLOAD_TOO_LARGE:
        return getString(R.string.coach_refused_update);
      case PAYLOAD_TOO_NEW:
        // The service is the older of the two, so updating the app would only widen the gap.
        return getString(R.string.coach_refused_unavailable);
      default:
        // The service's own trouble, and any code added after this app was built.
        return getString(R.string.coach_refused_unavailable);
    }
  }

  /** The plan last written for this solve type. */
  private void loadPlan() {
    App.INSTANCE.getService().getCoachPlan(solveType, new DataCallback<StoredCoachPlan>() {
      @Override
      public void onData(final StoredCoachPlan stored) {
        runOnUiThread(new Runnable() {
          @Override
          public void run() {
            if (isFinishing() || isDestroyed()) {
              return;
            }
            planLoaded = true;
            showPlan(stored);
          }
        });
      }
    });
  }

  /** The Today card, for a coach subscriber with a plan on this solve type. */
  private void showToday() {
    if (todayView == null) {
      return;
    }
    if (coachClient != null && coachClient.hasAccess()) {
      visitCoach();
      if (shownPlan != null) {
        todayView.load(solveType, shownPlan, planView);
        showDaily();
        return;
      }
    }
    dailyRequest++;
    dailyPending = false;
    todayView.hide();
  }

  // Loading Analysis also builds the hidden tabs. Only opening Coach counts as a visit.
  private void visitCoach() {
    if (!resumed || tab != TAB_PLAN || !CoachPlans.carriedBy(solveType)) {
      return;
    }
    CoachReminder.dismiss(solveType);
    if (shownPlan == null) {
      return;
    }
    int id = solveType.getId();
    long written = shownPlan.getWrittenAt();
    if (Options.INSTANCE.getCoachSeenPlan(id) != written) {
      featuredPlan = written;
      Options.INSTANCE.setCoachSeenPlan(id, written);
    }
    todayView.place(findViewById(R.id.llAnalysisPlanWritten), featuredPlan != written);
  }

  /** Today's drill in the Today card: the kept answer at once, asked for once a day. */
  private void showDaily() {
    int request = ++dailyRequest;
    dailyPending = !CoachDaily.answeredToday(solveType);
    if (!dailyPending) {
      dailyView.show(solveType, CoachDaily.kept(solveType));
      return;
    }
    dailyView.show(solveType, null);
    List<String> focus = CoachDaily.focusCases(shownPlan);
    CoachDaily.refresh(coachClient, solveType, ownMethod(), focus, new CoachDaily.Listener() {
      @Override
      public void onDaily(List<DailyRun.Block> blocks) {
        if (request != dailyRequest || isFinishing() || isDestroyed() || shownPlan == null) {
          return;
        }
        dailyPending = false;
        if (!coachClient.hasAccess()) {
          showRead();
          return;
        }
        dailyView.show(solveType, blocks);
        showPracticeForPlan();
      }
    });
  }

  /**
   * A kept plan in place of the explainer. It is shown even where the history has since changed:
   * it was a true reading when written, and its date says as of when.
   */
  private void showPlan(StoredCoachPlan kept) {
    View loading = findViewById(R.id.pbAnalysisPlanLoading);
    loading.removeCallbacks(showPlanLoading);
    loading.setVisibility(View.GONE);
    keptPlan = kept;
    // Plans moved away leave this type's last one behind, out of date: the status card stands alone.
    CoachPlanStatus.Look look = planStatus.getLook();
    boolean alone = look == CoachPlanStatus.Look.ALONE;
    StoredCoachPlan stored = alone ? null : kept;
    planShown = stored != null;
    shownPlan = stored;
    shownPlanWrittenAt = stored == null ? -1 : stored.getWrittenAt();
    showToday();
    showPlanMenu();
    // A written plan's card takes the countdown to the next one.
    planStatus.dockIn(stored == null ? null : (ViewGroup) findViewById(R.id.llAnalysisPlanDock));
    // The plan goes in first: whether the F2L practice set shows depends on its cards.
    planView.setPlan(stored);
    showRead();
    if (practiceAsked != null && !practiceTeaser) {
      redrawPractice();
    }
    int written = stored == null ? View.GONE : View.VISIBLE;
    findViewById(R.id.llAnalysisPlanWritten).setVisibility(written);
    findViewById(R.id.llAnalysisPlanAreas).setVisibility(written);
    findViewById(R.id.llAnalysisPlanAbout)
        .setVisibility(stored == null && !alone ? View.VISIBLE : View.GONE);
    // The pitch is for an install that could take the coach here; a member reads the countdown.
    int pitch = look == CoachPlanStatus.Look.PITCH ? View.VISIBLE : View.GONE;
    findViewById(R.id.llAnalysisPlanPitch).setVisibility(pitch);
    findViewById(R.id.tvAnalysisPlanNotYet).setVisibility(pitch);
    if (stored == null) {
      feedbackView.show(null, (LinearLayout) findViewById(R.id.llAnalysisPlanAreas),
          findViewById(R.id.llAnalysisPlanWritten));
      findViewById(R.id.tvAnalysisPlanUncited).setVisibility(View.GONE);
      return;
    }
    planView.setHero(findViewById(R.id.llAnalysisPlanWritten), stored);
    feedbackView.show(stored, (LinearLayout) findViewById(R.id.llAnalysisPlanAreas),
        findViewById(R.id.llAnalysisPlanWritten));
    // A figure nobody sent and a case nobody has are the same complaint to a reader, so one line.
    int invented = stored.uncited().size() + stored.unknownCodes().size();
    TextView tvUncited = findViewById(R.id.tvAnalysisPlanUncited);
    tvUncited.setVisibility(invented == 0 ? View.GONE : View.VISIBLE);
    tvUncited.setText(getString(R.string.coach_uncited, invented));
  }

  /** The Cases tab, which waits on two reads and is drawn by whichever of them lands second. */
  private void showCases() {
    if (statistics == null) {
      return;
    }
    if (sampling() && !sampleEverywhere()) {
      cases.show(read, readOneAlgorithm, readKnown, palette, ownMethod());
    } else {
      cases.show(statistics, oneAlgorithmCases, known, palette, method);
    }
  }

  private AnalysisCases.Listener casesListener() {
    return new AnalysisCases.Listener() {
      @Override
      public void onCasePicked(String caseCode) {
        CaseSheet.newInstance(caseCode).show(getSupportFragmentManager(), "case");
      }

      @Override
      public void onRecommendedDrills(String family) {
        if (coachClient == null) {
          return;
        }
        tabs.setSelection(TAB_PLAN);
        showTab(TAB_PLAN);
        // Without the coach the tab's top is the answer: it says what a plan does.
        if (coachClient.hasAccess()) {
          scrollToPractice(family);
        }
      }
    };
  }

  /**
   * Brings the step's costliest-cases card into view once the Plan tab is laid out. Stays at the
   * top when there is no such card, as before a first plan.
   */
  private void scrollToPractice(String family) {
    final ScrollView scroll = findViewById(R.id.svAnalysis);
    ViewGroup sets = findViewById(R.id.llAnalysisPracticeSets);
    View found = sets.findViewWithTag(CoachPlanView.practiceTag(family));
    if (found == null) {
      return;
    }
    // The first card takes the section's heading with it, which says what these cards are.
    final View card = sets.indexOfChild(found) == 0 ? findViewById(R.id.llAnalysisPractice) : found;
    scroll.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
      @Override
      public boolean onPreDraw() {
        scroll.getViewTreeObserver().removeOnPreDrawListener(this);
        int top = 0;
        for (View v = card; v != null && v != scroll; v = (View) v.getParent()) {
          top += v.getTop();
        }
        scroll.smoothScrollTo(0, Math.max(0, top - (int) (PRACTICE_SCROLL_GAP_DP
            * getResources().getDisplayMetrics().density)));
        return true;
      }
    });
  }

  /** The mean of the whole solve, and what it was made of. */
  private void showHero(MethodStatistics statistics) {
    long total = 0;
    for (StepStats step : steps) {
      total += step.getMeanMs();
    }
    // Of the steps rather than of the solve: a solve is timed from its first move and its steps do
    // not have to add up to it, so calling this the solve's own mean would be a different figure.
    ((TextView) findViewById(R.id.tvAnalysisMean))
        .setText(FormatterService.INSTANCE.formatSolveTime(total));
    // No best beside it: a sum of each step's best reads as a real solve, and none was ever that fast.
    ((TextView) findViewById(R.id.tvAnalysisMeanOf)).setText(getResources().getQuantityString(
        R.plurals.analysis_hero_caption, statistics.getSolveCount(), statistics.getSolveCount()));

    showTurning();
    showComposition();
    showLegend(total);
  }

  /** The bar of the steps' means, the cross's stops paled once its solves have been read. */
  private void showComposition() {
    if (steps.isEmpty()) {
      return;
    }
    int[] colors = new int[steps.size()];
    for (int i = 0; i < steps.size(); i++) {
      colors[i] = palette.colorFor(steps.get(i).getCode());
    }
    // Never over the example: its steps are invented, and the stops would be the reader's own.
    ((SolveStepBarView) findViewById(R.id.vAnalysisComposition)).setSteps(
        SolveStepBars.averages(steps, shownPauses()), colors);
  }

  /** Every segment named on the legend, which is part of what pays for the bright palette. */
  private void showLegend(long total) {
    LinearLayout legend = findViewById(R.id.llAnalysisLegend);
    legend.removeAllViews();
    LayoutInflater inflater = LayoutInflater.from(this);
    for (StepStats step : steps) {
      View cell = inflater.inflate(R.layout.analysis_legend_cell, legend, false);
      TextView name = cell.findViewById(R.id.tvAnalysisLegendName);
      name.setText(nameOf(step));
      name.setTextColor(palette.colorFor(step.getCode()));
      ((TextView) cell.findViewById(R.id.tvAnalysisLegendShare))
          .setText(percent(total == 0 ? 0 : (double) step.getMeanMs() / total));
      ((TextView) cell.findViewById(R.id.tvAnalysisLegendTime))
          .setText(FormatterService.INSTANCE.formatSolveTime(step.getMeanMs()));
      legend.addView(cell);
    }
  }

  /** The card's caps label, with a smaller, fainter note that the deltas cancel out. */
  private void showDeltaLabel() {
    String label = getString(R.string.analysis_delta_label, getString(SolveTypeMethod.nameOf(method)))
        .toUpperCase(getResources().getConfiguration().locale);
    SpannableStringBuilder text = new SpannableStringBuilder(label).append("  ");
    int start = text.length();
    text.append(getString(R.string.analysis_delta_zero_sum));
    int faded = ColorUtils.setAlphaComponent(ContextCompat.getColor(this, R.color.secondary_text), 0x99);
    text.setSpan(new RelativeSizeSpan(0.9f), start, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    text.setSpan(new ForegroundColorSpan(faded), start, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    ((TextView) findViewById(R.id.tvAnalysisDeltaLabel)).setText(text);
  }

  private void showDeltas() {
    Map<String, Double> expected =
        StepBaseline.typicalShares(method.usageCode(), familyCodes(), UsageShares.baselines());
    View card = findViewById(R.id.llAnalysisDeltaCard);
    card.setVisibility(expected.isEmpty() ? View.GONE : View.VISIBLE);
    if (expected.isEmpty()) {
      return;
    }

    // Over the steps the table knows, so a step it has no figure for cannot flatter the rest.
    long measured = 0;
    for (StepStats step : steps) {
      if (expected.containsKey(step.getCode())) {
        measured += step.getMeanMs();
      }
    }
    Map<String, Double> deltas = new LinkedHashMap<String, Double>();
    double widest = 0;
    for (StepStats step : steps) {
      Double share = expected.get(step.getCode());
      if (share == null) {
        continue;
      }
      double actual = measured == 0 ? 0 : (double) step.getMeanMs() / measured;
      double delta = (actual - share.doubleValue()) * 100;
      deltas.put(step.getCode(), Double.valueOf(delta));
      widest = Math.max(widest, Math.abs(delta));
    }
    double scale = Math.max(MIN_DELTA_SCALE, widest / WIDEST_DELTA_REACH);

    LinearLayout rows = findViewById(R.id.llAnalysisDeltaRows);
    rows.removeAllViews();
    LayoutInflater inflater = LayoutInflater.from(this);
    for (StepStats step : steps) {
      Double delta = deltas.get(step.getCode());
      if (delta == null) {
        continue;
      }
      View row = inflater.inflate(R.layout.analysis_delta_row, rows, false);
      TextView name = row.findViewById(R.id.tvAnalysisDeltaName);
      name.setText(nameOf(step));
      name.setTextColor(palette.colorFor(step.getCode()));
      ((DeltaBarView) row.findViewById(R.id.vAnalysisDeltaBar))
          .setDelta((float) (delta.doubleValue() / scale), palette.colorFor(step.getCode()));
      TextView value = row.findViewById(R.id.tvAnalysisDeltaValue);
      value.setText(signed(delta.doubleValue()));
      // Under is not good news and over is not bad, so both read alike: the side of the rule says it.
      value.setTextColor(ContextCompat.getColor(this, R.color.white));
      rows.addView(row);
    }
  }

  private void showSteps() {
    LinearLayout rows = solveRoot.findViewById(R.id.llCaseTableRows);
    rows.removeAllViews();
    lines.clear();
    LayoutInflater inflater = LayoutInflater.from(this);
    // Whether any step opens its cases at all: where none does, no row keeps room for a chevron.
    boolean anyOpens = false;
    for (StepStats step : steps) {
      anyOpens |= cases.holds(step.getCode());
    }
    headings.reserveChevron(anyOpens);
    // The bar's split, so a cross or block's pauses read as thinking here too.
    List<SolveStep> segments = SolveStepBars.averages(steps, shownPauses());
    for (int i = 0; i < steps.size(); i++) {
      StepStats step = steps.get(i);
      CaseRow row = new CaseRow(CaseRow.inflate(inflater, rows));
      int hue = palette.colorFor(step.getCode());
      row.noCount()
          .dot(hue)
          .name(nameOf(step))
          .meter(segments.get(i).getRecognitionMs(), segments.get(i).getExecutionMs(), hue)
          .value(0, FormatterService.INSTANCE.formatSolveTime(step.getMeanMs()),
              ContextCompat.getColor(this, R.color.white))
          .lead(0)
          .value(1, FormatterService.INSTANCE.formatSolveTime(step.getBestMs()),
              ContextCompat.getColor(this, R.color.secondary_text))
          .value(2, quotable(step, 3) ? FormatterService.INSTANCE.formatSolveTime(step.getStdDevMs())
                  : getString(R.string.NA),
              ContextCompat.getColor(this, R.color.secondary_text));
      // The chevron is a promise, so only a step whose cases the next tab can list carries one.
      // The others keep its room, or the figures would not line up down the table.
      boolean opens = cases.holds(step.getCode());
      if (anyOpens) {
        row.chevron(opens);
      }
      if (opens) {
        final String family = step.getCode();
        row.view().setOnClickListener(new View.OnClickListener() {
          @Override
          public void onClick(View v) {
            cases.setFamily(family);
            tabs.setSelection(TAB_CASES);
            showTab(TAB_CASES);
            showCases();
          }
        });
      }
      lines.put(step, row);
    }
    rankSteps();
  }

  /** Ranks the step table by whichever heading was last asked for. */
  private void rankSteps() {
    final int column = headings.column();
    final boolean descending = headings.descending();
    List<StepStats> ranked = new ArrayList<StepStats>(steps);
    Collections.sort(ranked, new java.util.Comparator<StepStats>() {
      @Override
      public int compare(StepStats a, StepStats b) {
        // A step that cannot quote the ranked column sits under the ones that can, whichever way
        // round the column is turned, as it does on the Cases tab.
        boolean quotableA = quotable(a, column);
        boolean quotableB = quotable(b, column);
        if (quotableA != quotableB) {
          return quotableA ? -1 : 1;
        }
        int order = Long.compare(value(a, column), value(b, column));
        return descending ? -order : order;
      }
    });
    LinearLayout rows = solveRoot.findViewById(R.id.llCaseTableRows);
    rows.removeAllViews();
    for (StepStats step : ranked) {
      CaseRow row = lines.get(step);
      row.rank(column);
      rows.addView(row.view());
    }
    headings.refresh();
  }

  /** A spread needs two solves to exist: off one, 0.00 would read as the steadiest step there is. */
  private static boolean quotable(StepStats step, int column) {
    return column != 3 || step.getCount() >= 2;
  }

  private long value(StepStats step, int column) {
    if (column == CaseTableHeadings.LABEL_COLUMN) {
      return steps.indexOf(step); // the query returns the steps in solving order
    }
    switch (column) {
      case 1:
        return step.getMeanMs();
      case 2:
        return step.getBestMs();
      case 3:
        return step.getStdDevMs();
      default:
        return step.getCount();
    }
  }

  /** The step codes in solving order, which is what both the palette and the baseline key on. */
  private List<String> familyCodes() {
    List<String> codes = new ArrayList<String>();
    for (StepStats step : steps) {
      codes.add(step.getCode());
    }
    return codes;
  }

  private String nameOf(StepStats step) {
    return Utils.toSmartCubeStepLocalizedName(this, step.getCode(), steps.indexOf(step));
  }

  private String percent(double share) {
    return String.format(Locale.getDefault(), PERCENT_FORMAT,
        Integer.valueOf((int) Math.round(share * 100)));
  }

  private String signed(double points) {
    return getString(points >= 0 ? R.string.analysis_delta_over : R.string.analysis_delta_under,
        FormatterService.INSTANCE.formatFloat(Math.abs(points), 1));
  }
}
