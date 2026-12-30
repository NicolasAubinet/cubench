package com.cube.nanotimer.gui;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.PorterDuff;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;

import androidx.activity.OnBackPressedCallback;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.DialogFragment;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.Lifecycle;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.TouchDelegate;
import android.view.View;
import android.view.View.OnClickListener;
import android.view.ViewGroup;
import android.widget.AbsListView;
import android.widget.AbsListView.OnScrollListener;
import android.widget.AdapterView;
import android.widget.AdapterView.OnItemClickListener;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import com.cube.nanotimer.App;
import com.cube.nanotimer.Options;
import com.cube.nanotimer.R;
import com.cube.nanotimer.cube.SmartCubeChip;
import com.cube.nanotimer.cube.SmartCubeGate;
import com.cube.nanotimer.cube.SolveTypeMethod;
import com.cube.nanotimer.cube.StepPauses;
import com.cube.nanotimer.gui.widget.AboutDialog;
import com.cube.nanotimer.gui.widget.CoachPurchaseSheet;
import com.cube.nanotimer.gui.widget.ReleaseNotes;
import com.cube.nanotimer.gui.widget.SmartCubeConnectDialog;
import com.cube.nanotimer.gui.widget.HistoryDetailDialog;
import com.cube.nanotimer.gui.widget.HistoryHelpDialog;
import com.cube.nanotimer.gui.widget.MainToolbar;
import com.cube.nanotimer.gui.widget.ResultListener;
import com.cube.nanotimer.gui.widget.SelectionHandler;
import com.cube.nanotimer.gui.widget.SelectorHelpHandler;
import com.cube.nanotimer.gui.widget.SelectorFragmentDialog;
import com.cube.nanotimer.gui.widget.SelectorListDialog;
import com.cube.nanotimer.gui.widget.ShopSheet;
import com.cube.nanotimer.gui.widget.SolveNavigator;
import com.cube.nanotimer.gui.widget.TimeChangedHandler;
import com.cube.nanotimer.services.db.DataCallback;
import com.cube.nanotimer.session.MethodStatistics;
import com.cube.nanotimer.util.FormatterService;
import com.cube.nanotimer.util.YesNoListener;
import com.cube.nanotimer.util.backup.BackupRestorer;
import com.cube.nanotimer.util.coach.CoachBeta;
import com.cube.nanotimer.util.coach.CoachAccess;
import com.cube.nanotimer.util.coach.CoachBilling;
import com.cube.nanotimer.util.coach.CoachInvitation;
import com.cube.nanotimer.util.coach.CoachBetaLook;
import com.cube.nanotimer.util.coach.CoachClient;
import com.cube.nanotimer.util.coach.CoachPlans;
import com.cube.nanotimer.util.coach.CoachReminder;
import com.cube.nanotimer.util.exportimport.ErrorListener;
import com.cube.nanotimer.util.exportimport.csvimport.CSVImporter;
import com.cube.nanotimer.util.helper.DialogUtils;
import com.cube.nanotimer.util.helper.TimeColorScale;
import com.cube.nanotimer.util.helper.Utils;
import com.cube.nanotimer.util.view.EnterAnimation;
import com.cube.nanotimer.util.view.HeroStat;
import com.cube.nanotimer.util.view.PuzzleIcons;
import com.cube.nanotimer.util.view.SolveTypeIcons;
import com.cube.nanotimer.util.view.SolveStepBarView;
import com.cube.nanotimer.util.view.SolveStepBars;
import com.cube.nanotimer.util.view.SparklineView;
import com.cube.nanotimer.util.view.StepPalette;
import com.cube.nanotimer.vo.CubeMethod;
import com.cube.nanotimer.vo.CubeType;
import com.cube.nanotimer.vo.SolveAverages;
import com.cube.nanotimer.vo.SolveHistory;
import com.cube.nanotimer.vo.SolveTime;
import com.cube.nanotimer.vo.SolveTimeAverages;
import com.cube.nanotimer.vo.SolveType;
import com.cube.nanotimer.vo.StepStats;
import com.cube.nanotimer.vo.TimesSort;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

public class MainScreenActivity extends DrawerLayoutActivity implements SelectionHandler, SelectorHelpHandler, ResultListener, TimeChangedHandler, SolveNavigator {

  private ListView lvHistory;
  private TextView tvCubeType;
  private TextView tvSolveType;
  private TextView tvSolvesCount;
  private ImageView imgCubeType;
  private View heroGlyphTile;
  private ImageView imgSolveTypeKind;
  private SparklineView sparkline;
  private View sparklineBlock;
  private View heroStatsRow;
  private View stepBarBlock;
  private SolveStepBarView heroStepBar;
  /** The step pauses the bar last drew and for which type, so a refresh does not flicker. */
  private Map<String, Long> heroStepPauses = new HashMap<String, Long>();
  private long heroPauseSolveTypeId = -1;
  private View tvNoSolves;
  private Button buStart;

  private CubeType curCubeType;
  private SolveType curSolveType;
  private final List<CubeType> cubeTypes = new ArrayList<>();
  private final List<SolveType> solveTypes = new ArrayList<>();

  // Lifetime solve counts, kept fresh so a picker opens with its figures already in hand.
  private final Map<Integer, Integer> cubeTypeCounts = new HashMap<>();
  private final Map<Integer, Integer> solveTypeCounts = new HashMap<>();

  // What the cells were last drawn from, so re-picking a statistic redraws them without a query.
  private SolveAverages shownAverages;

  private int solvesCount;
  private int currentOrientation;
  private TimesSort timesSort = TimesSort.TIMESTAMP;
  private final List<TimesSort> sortOptions = new ArrayList<>(); // the rows of the open sort picker
  private boolean refreshingHistory;

  private final List<SolveTime> liHistory = new ArrayList<>();
  // Position of the first solve of each day, to its heading. Rebuilt whenever the list changes,
  // so binding a row stays a lookup.
  private final Map<Integer, String> dayHeaders = new HashMap<>();
  // The heading each row falls under, carried down from the heading above it, so the pinned bar can
  // name the group at any scroll position without walking back up the list.
  private final List<String> rowGroups = new ArrayList<>();
  private final Handler timeAgoHandler = new Handler();
  /**
   * The drawer's entries, by their place in {@code R.array.mainscreen_menu_items}. Named because the
   * rows on screen are not these: a build without the smart cube drops three of them, and the
   * section labels are rows that are no entry at all, so an index counted off the screen would mean
   * a different entry depending on both.
   */
  private static final int MENU_SETTINGS = 0;
  private static final int MENU_GRAPHS = 1;
  /** The algorithm library: outside the smart cube section, since it works without one. */
  private static final int MENU_ALGORITHMS = 2;
  private static final int MENU_IMPORT_EXPORT = 3;
  private static final int MENU_DRILLS = 4;
  private static final int MENU_ANALYSIS = 5;
  private static final int MENU_COACHING = 6;
  private static final String COACH_INVITE_TAG = "coach_invite";
  private static final int MENU_SHOP = 7;
  private static final int MENU_ABOUT = 8;
  private static final int MENU_RATE = 9;

  /** A row that names the group under it rather than leading anywhere, and cannot be tapped. */
  private static final int MENU_HEADER = -1;
  private static final float UNAVAILABLE_ROW_ALPHA = 0.4f;

  /** Which entry each row of the drawer is, in order. {@link #MENU_HEADER} for a group label. */
  private int[] menuEntries;

  private View historySortBar;
  private TextView tvHistoryGroup;
  private TextView tvHistorySort;

  private HistoryListAdapter historyListAdapter;
  private MenuListAdapter menuListAdapter;
  /** Redraws the drawer's Coaching row when a new beta status arrives. */
  private final CoachBeta.Listener betaListener = new CoachBeta.Listener() {
    @Override
    public void onBetaChanged() {
      refreshCoachMenu();
      maybeInviteToCoach();
    }
  };
  private SmartCubeChip smartCubeChip;
  private boolean coachInviteCounting;
  private CoachBilling billing;
  private final CoachBilling.Listener billingListener = this::refreshCoachMenu;
  private final Runnable codeExpiry = this::refreshCoachMenu;
  private boolean coachShown;
  private final CoachReminder coachReminder = new CoachReminder();

  private void refreshCoachMenu() {
    if (menuListAdapter != null) {
      menuListAdapter.notifyDataSetChanged();
    }
    invalidateOptionsMenu();
  }

  private int previousLastItem = 0;

  // History time color gradient (green=fast → white=median → red=slow), recomputed once
  // per data load over the last N solves (N = Options.getColorSampleSize()).
  private TimeColorScale timeColorScale;
  private int recordColor;
  private int whiteColor;
  private int[] stepColors;

  private Toast quitMessage;
  private boolean inQuitMode;
  private static final long QUIT_MODE_DELAY = 3000;

  private static final int ID_CUBETYPE = 1;
  private static final int ID_SOLVETYPE = 2;
  private static final int ID_IMPORTEXPORT = 3;
  private static final int ID_SORT = 5;
  /** One id per statistics cell, so a pick comes back knowing which cell asked. */
  private static final int ID_STAT_CELL = 10;

  private static final int[] STAT_CELL_IDS = { R.id.statCellOne, R.id.statCellTwo, R.id.statCellThree };
  private static final int[] STAT_KEY_IDS = { R.id.tvStatKeyOne, R.id.tvStatKeyTwo, R.id.tvStatKeyThree };
  private static final int[] STAT_VALUE_IDS =
    { R.id.tvStatValueOne, R.id.tvStatValueTwo, R.id.tvStatValueThree };

  private static final int IMPORT_REQUEST_CODE = 1;

  /** What the picker offers: a backup zip, or a CSV. Everything else is noise to scroll past. */
  private static final String[] IMPORTABLE_MIME_TYPES = {
    "text/*", "application/zip", "application/x-zip-compressed", "application/octet-stream" };

  /**
   * How many recent solves the sparkline draws, whatever the color sample size is set to. Shared
   * with the graph, whose last-solves period is the same window drawn in full.
   */
  static final int TREND_SIZE = 50;

  /** How often today's rows re-state how long ago they were, while the screen is just sitting there. */
  private static final long TIME_AGO_TICK_MS = 30000;

  @Override
  protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    Utils.updateContextWithPrefsLocale(this); // because ad provider somehow re-initializes the context

    setContentView(R.layout.mainscreen_screen);
    currentOrientation = getResources().getConfiguration().orientation;

    setVolumeControlStream(AudioManager.STREAM_MUSIC);

    curCubeType = Utils.getCurrentCubeType(this);
    curSolveType = new SolveType(Utils.getCurrentSolveTypeId(this), "", false, null, curCubeType.getId());

    initViews();

    getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
      @Override
      public void handleOnBackPressed() {
        if (inQuitMode) {
          if (quitMessage != null) {
            quitMessage.cancel();
          }
          setEnabled(false);
          MainScreenActivity.this.getOnBackPressedDispatcher().onBackPressed();
        } else {
          quitMessage = Toast.makeText(MainScreenActivity.this, R.string.backspace_exit, Toast.LENGTH_LONG);
          quitMessage.show();
          inQuitMode = true;
          Handler handler = new Handler();
          handler.postDelayed(new Runnable() {
            @Override
            public void run() {
              quitMessage.cancel();
              inQuitMode = false;
            }
          }, QUIT_MODE_DELAY);
        }
      }
    });
  }

  @Override
  protected void initViews() {
    super.initViews();
    timeColorScale = new TimeColorScale(this);
    recordColor = ContextCompat.getColor(this, R.color.new_record);
    whiteColor = ContextCompat.getColor(this, R.color.white);
    stepColors = SolveStepBars.stepColors(this);

    tvCubeType = (TextView) findViewById(R.id.tvCubeType);
    tvSolveType = (TextView) findViewById(R.id.tvSolveType);
    tvSolvesCount = (TextView) findViewById(R.id.tvSolvesCount);
    imgCubeType = (ImageView) findViewById(R.id.imgCubeType);
    heroGlyphTile = findViewById(R.id.heroGlyphTile);
    imgSolveTypeKind = (ImageView) findViewById(R.id.imgSolveTypeKind);
    sparkline = (SparklineView) findViewById(R.id.sparkline);
    sparklineBlock = findViewById(R.id.sparklineBlock);
    heroStatsRow = findViewById(R.id.heroStatsRow);
    stepBarBlock = findViewById(R.id.stepBarBlock);
    heroStepBar = (SolveStepBarView) findViewById(R.id.heroStepBar);
    tvNoSolves = findViewById(R.id.tvNoSolves);

    findViewById(R.id.cubeTypeRow).setOnClickListener(new OnClickListener() {
      @Override
      public void onClick(View view) {
        openCubeTypePicker();
      }
    });
    findViewById(R.id.solveTypeRow).setOnClickListener(new OnClickListener() {
      @Override
      public void onClick(View view) {
        openSolveTypePicker();
      }
    });
    sparklineBlock.setOnClickListener(new OnClickListener() {
      @Override
      public void onClick(View view) {
        // The graph opens on the same solves the line just drew: the trend, in full.
        openGraph(GraphActivity.Period.LAST_SOLVES);
      }
    });
    stepBarBlock.setOnClickListener(new OnClickListener() {
      @Override
      public void onClick(View view) {
        // The screen that owns this bar, opened on the tab that draws it full size.
        openAnalysis();
      }
    });
    for (int cell = 0; cell < STAT_CELL_IDS.length; cell++) {
      final int cellIndex = cell;
      findViewById(STAT_CELL_IDS[cell]).setOnClickListener(new OnClickListener() {
        @Override
        public void onClick(View view) {
          openStatPicker(cellIndex);
        }
      });
    }

    initHistoryList();

    ((TextView) findViewById(R.id.tvDrawerVersion)).setText("v" + Utils.getAppVersion(this));

    menuListAdapter = new MenuListAdapter(this, R.id.lvMenuItems, buildMenu());
    ListView lvMenuItems = (ListView) findViewById(R.id.lvMenuItems);
    lvMenuItems.setAdapter(menuListAdapter);
    lvMenuItems.setOnItemClickListener(new OnItemClickListener() {
      @Override
      public void onItemClick(AdapterView<?> adapterView, View view, int i, long l) {
        closeDrawer();
        onMenuItemClick(menuEntries[i]);
      }
    });

    smartCubeChip = new SmartCubeChip(this, this::openSmartCubeConnect);

    buStart = findViewById(R.id.buStart);
//    buStart.setShadowLayer(1, 3f, 3f, getResources().getColor(R.color.black));
    buStart.setOnClickListener(new OnClickListener() {
      @Override
      public void onClick(View view) {
        buStart.setEnabled(false);

        Intent i = new Intent(MainScreenActivity.this, TimerActivity.class);
        i.putExtra("cubeType", curCubeType);
        i.putExtra("solveType", curSolveType);
        i.putExtra("solvesCount", solvesCount);
        startActivity(i);
      }
    });
  }

  @Override
  public boolean onCreateOptionsMenu(Menu menu) {
    getMenuInflater().inflate(R.menu.mainscreen_menu, menu);

    int drawableIcon;
    if (App.INSTANCE.isProEnabled()) {
      drawableIcon = R.drawable.icon_pro;
    } else {
      drawableIcon = R.drawable.app_icon_cube;
    }
    menu.findItem(R.id.itAppIcon).setIcon(drawableIcon);
    CoachClient coach = SmartCubeGate.ENABLED && CoachPlans.carriedByAny()
        ? CoachClient.configured(this) : null;
    boolean coaching = coach != null && coach.hasAccess();
    coachShown = coaching;
    timeAgoHandler.removeCallbacks(codeExpiry);
    if (coaching) {
      long until = CoachAccess.of(this).getCodeUntil();
      long delay = until - System.currentTimeMillis();
      if (until != CoachAccess.NO_END && delay > 0) {
        timeAgoHandler.postDelayed(codeExpiry, delay);
      }
    }
    MenuItem coachItem = menu.findItem(R.id.itCoach).setVisible(coaching);
    coachReminder.bind(this, coachItem, coaching ? coach : null);

    // Bound to the item and not only to its view: an action view that is GONE still leaves the item
    // holding its width in the bar, and the gate has to take the whole item away.
    MenuItem smartCubeItem = menu.findItem(R.id.itSmartCube);
    View chip = smartCubeItem.getActionView();
    MainToolbar toolbar = findViewById(R.id.toolbar);
    toolbar.fitAppIcon(menu.findItem(R.id.itAppIcon), coaching, chip);
    smartCubeChip.bind(smartCubeItem, chip);
    smartCubeChip.setConnectedOnlyItem(menu.findItem(R.id.itDrills));
    return super.onCreateOptionsMenu(menu);
  }

  @Override
  public boolean onOptionsItemSelected(MenuItem item) {
    if (item.getItemId() == R.id.itCoach) {
      openCoach();
      return true;
    }
    if (item.getItemId() == R.id.itAppIcon) {
      DialogUtils.showFragment(this, AboutDialog.newInstance());
      return true;
    }
    if (item.getItemId() == R.id.itDrills) {
      startActivity(new Intent(this, DrillSetupActivity.class));
      return true;
    }
    return super.onOptionsItemSelected(item);
  }

  private void openSmartCubeConnect() {
    DialogUtils.showFragment(this, new SmartCubeConnectDialog());
  }

  private void openCubeTypePicker() {
    ArrayList<String> names = new ArrayList<>();
    ArrayList<String> counts = new ArrayList<>();
    ArrayList<Integer> icons = new ArrayList<>();
    ArrayList<Integer> colors = new ArrayList<>();
    for (CubeType cubeType : cubeTypes) {
      names.add(cubeType.getName());
      counts.add(formatCount(cubeTypeCounts.get(cubeType.getId())));
      icons.add(PuzzleIcons.forCubeType(cubeType));
      colors.add(PuzzleIcons.colorForCubeType(cubeType));
    }
    DialogUtils.showFragment(this, SelectorListDialog
      .newInstance(ID_CUBETYPE, names, counts, icons, colors, cubeTypes.indexOf(curCubeType), null, 0, this)
      .setHeader(getString(R.string.cube_type), currentPuzzleName(),
        PuzzleIcons.forCubeType(curCubeType), PuzzleIcons.colorForCubeType(curCubeType)));
  }

  private void openSolveTypePicker() {
    ArrayList<String> names = new ArrayList<>();
    ArrayList<String> counts = new ArrayList<>();
    ArrayList<Integer> icons = new ArrayList<>();
    ArrayList<Integer> colors = new ArrayList<>();
    int selectedIndex = -1;
    for (int i = 0; i < solveTypes.size(); i++) {
      SolveType solveType = solveTypes.get(i);
      names.add(Utils.toSolveTypeLocalizedName(this, solveType.getName()));
      counts.add(formatCount(solveTypeCounts.get(solveType.getId())));
      icons.add(SolveTypeIcons.forSolveType(solveType));
      colors.add(SolveTypeIcons.colorForSolveType(solveType));
      if (curSolveType != null && curSolveType.getId() == solveType.getId()) {
        selectedIndex = i;
      }
    }
    DialogUtils.showFragment(this, SelectorListDialog
      .newInstance(ID_SOLVETYPE, names, counts, icons, colors, selectedIndex,
        getString(R.string.edit_solve_types_dots), R.drawable.ic_action_edit, this)
      // Plural: the title under it is the puzzle these belong to, not the solve type in use, and
      // a singular eyebrow read as a label for it.
      .setHeader(getString(R.string.solve_types), currentPuzzleName(),
        PuzzleIcons.forCubeType(curCubeType), PuzzleIcons.colorForCubeType(curCubeType)));
  }

  private String currentPuzzleName() {
    return curCubeType == null ? "" : curCubeType.getName();
  }

  private String formatCount(Integer count) {
    return (count == null || count == 0) ? "" : String.valueOf(count);
  }

  /**
   * The rows the drawer shows, and their labels, filling in {@link #menuEntries} as it goes. An
   * entry left out here takes its row with it rather than leaving a gap, which is why the rows and
   * the entries are two different numbers everywhere below.
   */
  private String[] buildMenu() {
    String[] labels = getResources().getStringArray(R.array.mainscreen_menu_items);
    List<String> shown = new ArrayList<>();
    List<Integer> entries = new ArrayList<>();
    boolean sectionOpened = false;
    for (int entry = 0; entry < labels.length; entry++) {
      if (isSmartCubeEntry(entry)) {
        // The section shows whether or not a cube has ever been connected: it is how somebody who
        // does not own one finds out the feature exists. Only a build without it drops the rows.
        if (!SmartCubeGate.ENABLED) {
          continue;
        }
        if (!sectionOpened) {
          sectionOpened = true;
          entries.add(MENU_HEADER);
          shown.add(getString(R.string.menu_section_smartcube));
        }
      }
      if (entry == MENU_SHOP) {
        entries.add(MENU_HEADER);
        shown.add(getString(R.string.menu_section_app));
      }
      entries.add(entry);
      shown.add(labels[entry]);
    }
    menuEntries = new int[entries.size()];
    for (int row = 0; row < menuEntries.length; row++) {
      menuEntries[row] = entries.get(row);
    }
    return shown.toArray(new String[0]);
  }

  private static boolean isSmartCubeEntry(int entry) {
    return entry == MENU_ANALYSIS || entry == MENU_DRILLS || entry == MENU_COACHING;
  }

  private void openAnalysis() {
    openAnalysis(AnalysisActivity.TAB_SOLVE);
  }

  /** A hub row the current solve type cannot open: dimmed and untappable, but still listed. */
  private boolean isUnavailableHubEntry(int entry) {
    if (entry != MENU_ANALYSIS && entry != MENU_COACHING) {
      return false;
    }
    // The coach plans two-handed CFOP only; once plans are on, it opens theirs from any type.
    return entry == MENU_COACHING
        ? !CoachPlans.carriedByAny() && !CoachPlans.eligible(curSolveType)
        : !AnalysisActivity.canAnalyse(curSolveType);
  }

  /** Opens the plan of the solve type the plans are written for, whichever type is on screen. */
  private void openCoach() {
    SolveType active = CoachPlans.activeType();
    if (active != null && coachShown) {
      CoachReminder.dismiss(active);
      invalidateOptionsMenu();
    }
    if (active == null || (curSolveType != null && CoachPlans.carriedBy(curSolveType))) {
      openAnalysis(AnalysisActivity.TAB_PLAN);
      return;
    }
    App.INSTANCE.getService().getSolveTypes(CubeType.THREE_BY_THREE,
        new DataCallback<List<SolveType>>() {
          @Override
          public void onData(List<SolveType> solveTypes) {
            final SolveType flagged = CoachPlans.flagged(solveTypes);
            runOnUiThread(new Runnable() {
              @Override
              public void run() {
                openAnalysis(AnalysisActivity.TAB_PLAN, flagged != null ? flagged : curSolveType);
              }
            });
          }
        });
  }

  private void openAnalysis(int tab) {
    openAnalysis(tab, curSolveType);
  }

  private void openAnalysis(int tab, SolveType solveType) {
    Intent i = new Intent(this, AnalysisActivity.class);
    i.putExtra(AnalysisActivity.EXTRA_SOLVE_TYPE, solveType);
    i.putExtra(AnalysisActivity.EXTRA_TAB, tab);
    startActivity(i);
  }

  private void openGraph() {
    openGraph(null);
  }

  /** @param period the period to open on, or null to open on whichever was last used */
  private void openGraph(GraphActivity.Period period) {
    Intent i = new Intent(this, GraphActivity.class);
    i.putExtra("cubeType", curCubeType);
    i.putExtra("solveType", curSolveType);
    if (period != null) {
      i.putExtra("period", period);
    }
    startActivity(i);
  }

  private void initHistoryList() {
    initHistorySortBar();
    historyListAdapter = new HistoryListAdapter(this, R.id.lvHistory, liHistory);
    lvHistory = (ListView) findViewById(R.id.lvHistory);
    lvHistory.setAdapter(historyListAdapter);
    lvHistory.setOnItemClickListener(new OnItemClickListener() {
      @Override
      public void onItemClick(AdapterView<?> adapterView, View view, int i, long l) {
        DialogUtils.showFragment(MainScreenActivity.this, HistoryDetailDialog.newInstance(
          liHistory.get(i), curCubeType, MainScreenActivity.this, MainScreenActivity.this));
      }
    });
    lvHistory.setOnScrollListener(new OnScrollListener() {
      @Override
      public void onScrollStateChanged(AbsListView view, int scrollState) {
      }

      @Override
      public void onScroll(AbsListView view, int firstVisibleItem, int visibleItemCount, int totalItemCount) {
        showGroupOf(firstVisibleItem);
        if (view.getId() == R.id.lvHistory && !liHistory.isEmpty() && !refreshingHistory) {
          int lastVisibleItem = firstVisibleItem + visibleItemCount;
          if (totalItemCount == lastVisibleItem && lastVisibleItem != previousLastItem) {
            previousLastItem = lastVisibleItem;
            long from;
            if (timesSort.isAverage()) {
              from = liHistory.size(); // average sorts page by offset
            } else if (timesSort == TimesSort.TIME) {
              from = liHistory.get(liHistory.size() - 1).getTime();
            } else {
              from = liHistory.get(liHistory.size() - 1).getTimestamp();
            }
            App.INSTANCE.getService().getPagedHistory(curSolveType, from, timesSort, new DataCallback<SolveHistory>() {
              @Override
              public void onData(final SolveHistory data) {
                runOnUiThread(new Runnable() {
                  @Override
                  public void run() {
                    setSolvesCount(data.getSolvesCount());
                    liHistory.addAll(data.getSolveTimes());
                    onHistoryChanged();
                  }
                });
              }
            });
          }
        }
      }
    });
  }

  private void onMenuItemClick(int index) {
    switch (index) {
      case MENU_SETTINGS:
        startActivity(new Intent(this, OptionsActivity.class));
        break;
      case MENU_GRAPHS:
        openGraph();
        break;
      case MENU_ALGORITHMS:
        startActivity(new Intent(this, LibraryActivity.class));
        break;
      case MENU_ANALYSIS:
        openAnalysis();
        break;
      case MENU_DRILLS:
        startActivity(new Intent(this, DrillSetupActivity.class));
        break;
      case MENU_COACHING:
        // The coach has no screen of its own: what it would say is the hub's third tab.
        openCoach();
        break;
      case MENU_IMPORT_EXPORT:
        ArrayList<String> items = new ArrayList<>(Arrays.asList(getResources().getStringArray(R.array.import_export)));
        ArrayList<Integer> icons = new ArrayList<>(Arrays.asList(R.drawable.import_icon, R.drawable.export_icon));
        DialogUtils.showFragment(this, SelectorFragmentDialog.newInstance(ID_IMPORTEXPORT, items, icons, null, true, this));
        break;
      case MENU_SHOP:
        DialogUtils.showFragment(this, new ShopSheet());
        break;
      case MENU_ABOUT:
        DialogUtils.showFragment(this, AboutDialog.newInstance());
        break;
      case MENU_RATE:
        Utils.openPlayStorePage(this, getPackageName());
        break;
    }
  }

  @Override
  protected void onResume() {
    super.onResume();

    buStart.setEnabled(true);

    smartCubeChip.start();
    coachReminder.reset();
    invalidateOptionsMenu();

    refreshCubeTypes();

    startTimeAgoTicks();
    CoachBeta.addListener(betaListener);
    billing = CoachBilling.of(this);
    if (billing != null) {
      billing.addListener(billingListener);
    }
    CoachPlans.refresh(() -> runOnUiThread(this::refreshCoachMenu));
    CoachClient coach = CoachClient.configured(this);
    if (coach != null) {
      coach.checkBetaIfStale(); // a newcomer learns of the beta from the drawer's Coaching row
    }
  }

  /** Opens the coach's invitation by itself, once, when {@link CoachInvitation} says it's time. */
  private void maybeInviteToCoach() {
    runOnUiThread(new Runnable() {
      @Override
      public void run() {
        final CoachClient coach = CoachClient.configured(MainScreenActivity.this);
        final CoachBeta beta = CoachBeta.of(MainScreenActivity.this);
        final SolveType solveType = curSolveType;
        // Never in the same run as the news sheet or the release notes: one announcement per start.
        if (coachInviteCounting || coach == null || ReleaseNotes.announcedThisLaunch()
            || !CoachInvitation.mayInvite(MainScreenActivity.this, coach, beta, solveType)) {
          return;
        }
        coachInviteCounting = true;
        App.INSTANCE.getService().getCoachSolveCount(solveType, CubeMethod.CFOP,
            new DataCallback<Integer>() {
              @Override
              public void onData(final Integer count) {
                runOnUiThread(new Runnable() {
                  @Override
                  public void run() {
                    coachInviteCounting = false;
                    if (CoachInvitation.due(count) && canInviteNow()
                        && CoachInvitation.mayInvite(MainScreenActivity.this, coach, beta, curSolveType)) {
                      beta.invitationShown();
                      CoachPurchaseSheet.newInvitation(curSolveType, count)
                          .show(getSupportFragmentManager(), COACH_INVITE_TAG);
                    }
                  }
                });
              }
            });
      }
    });
  }

  /** On screen, and with no other sheet or dialog up that the invitation would land on. */
  private boolean canInviteNow() {
    if (!getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.RESUMED)) {
      return false;
    }
    for (Fragment fragment : getSupportFragmentManager().getFragments()) {
      if (fragment instanceof DialogFragment) {
        return false;
      }
    }
    return true;
  }

  @Override
  protected void onPause() {
    super.onPause();
    coachReminder.reset();
    CoachBeta.removeListener(betaListener);
    if (billing != null) {
      billing.removeListener(billingListener);
    }
    smartCubeChip.stop();
    timeAgoHandler.removeCallbacksAndMessages(null);
  }

  /**
   * Today's rows say how long ago they were, so they go stale just by being looked at. Re-stating
   * them on a beat also picks up the day rolling over, which moves the headings as well.
   */
  private void startTimeAgoTicks() {
    timeAgoHandler.removeCallbacksAndMessages(null);
    timeAgoHandler.postDelayed(new Runnable() {
      @Override
      public void run() {
        if (coachShown) {
          CoachClient client = CoachClient.configured(MainScreenActivity.this);
          if (client == null || !client.hasAccess() || !CoachPlans.carriedByAny()
              || coachReminder.stale()) {
            refreshCoachMenu();
          }
        }
        if (timesSort == TimesSort.TIMESTAMP && !liHistory.isEmpty()) {
          rebuildDayHeaders();
          historyListAdapter.notifyDataSetChanged();
        }
        timeAgoHandler.postDelayed(this, TIME_AGO_TICK_MS);
      }
    }, TIME_AGO_TICK_MS);
  }

  @Override
  public void onConfigurationChanged(Configuration newConfig) {
    super.onConfigurationChanged(newConfig);
    // Resizing a landscape window can change the card dimensions without a rotation.
    boolean cardChanged = newConfig.orientation == Configuration.ORIENTATION_LANDSCAPE
        && sparklineBlock.getLayoutParams().height != getResources().getDimensionPixelSize(R.dimen.home_land_graph_height);
    if (newConfig.orientation == currentOrientation && !cardChanged) {
      return;
    }
    currentOrientation = newConfig.orientation;
    smartCubeChip.stop();

    setContentView(R.layout.mainscreen_screen);
    initViews();
    invalidateOptionsMenu(); // the toolbar is a new one, so its items are rebuilt onto it

    smartCubeChip.start();
    refreshCubeTypes();
  }

  private void refreshCubeTypes() {
    App.INSTANCE.getService().getCubeTypes(false, new DataCallback<List<CubeType>>() {
      @Override
      public void onData(List<CubeType> data) {
        cubeTypes.clear();
        cubeTypes.addAll(data);

        if (!cubeTypes.isEmpty()) {
          CubeType defaultCubeType = null;
          CubeType newCubeType = null;

          for (CubeType ct : cubeTypes) {
            if (curCubeType != null && curCubeType.getId() == ct.getId()) {
              newCubeType = ct;
            }
            if (ct.getId() == CubeType.THREE_BY_THREE.getId()) {
              defaultCubeType = ct;
            }
          }

          setCurCubeType(newCubeType != null ? newCubeType : defaultCubeType != null ? defaultCubeType : cubeTypes.get(0));
        } else {
          setCurCubeType(null);
        }
        refreshSolveTypes();
      }
    });
    App.INSTANCE.getService().getSolvesCountPerCubeType(new DataCallback<Map<Integer, Integer>>() {
      @Override
      public void onData(Map<Integer, Integer> counts) {
        cubeTypeCounts.clear();
        cubeTypeCounts.putAll(counts);
      }
    });
  }

  private void refreshSolveTypes() {
    if (curCubeType != null) {
      App.INSTANCE.getService().getSolvesCountPerSolveType(curCubeType, new DataCallback<Map<Integer, Integer>>() {
        @Override
        public void onData(Map<Integer, Integer> counts) {
          solveTypeCounts.clear();
          solveTypeCounts.putAll(counts);
        }
      });
      App.INSTANCE.getService().getSolveTypes(curCubeType, new DataCallback<List<SolveType>>() {
        @Override
        public void onData(List<SolveType> data) {
          solveTypes.clear();
          solveTypes.addAll(data);
          SolveType newCurSolveType = null;

          if (!solveTypes.isEmpty()) {
            boolean foundType = false;
            if (curSolveType != null) {
              for (SolveType st : solveTypes) {
                if (curSolveType.getId() == st.getId()) {
                  newCurSolveType = st;
                  foundType = true;
                }
              }
            }
            if (!foundType) {
              newCurSolveType = solveTypes.get(0);
            }
          }
          setCurSolveType(newCurSolveType);
          refreshHero();
          refreshHistory();
          maybeInviteToCoach();
        }
      });
    } else {
      solveTypes.clear();
      solveTypeCounts.clear();
      setCurSolveType(null);
      refreshHero();
      refreshHistory();
    }
  }

  /** Names what is selected, then asks for the numbers that describe it. */
  private void refreshHero() {
    runOnUiThread(new Runnable() {
      @Override
      public void run() {
        tvCubeType.setText(curCubeType != null ? curCubeType.getName() : "");
        // The puzzle wears its own colour here too, so the card and its picker are the same object.
        int puzzleColor = ContextCompat.getColor(MainScreenActivity.this,
          PuzzleIcons.colorForCubeType(curCubeType));
        imgCubeType.setImageResource(PuzzleIcons.forCubeType(curCubeType));
        imgCubeType.setColorFilter(puzzleColor, PorterDuff.Mode.SRC_IN);
        heroGlyphTile.setBackground(glyphTile(puzzleColor));
        if (curSolveType != null) {
          tvSolveType.setText(Utils.toSolveTypeLocalizedName(MainScreenActivity.this, curSolveType.getName()));
          imgSolveTypeKind.setImageResource(SolveTypeIcons.forSolveType(curSolveType));
          imgSolveTypeKind.setColorFilter(ContextCompat.getColor(MainScreenActivity.this,
            SolveTypeIcons.colorForSolveType(curSolveType)), PorterDuff.Mode.SRC_IN);
          imgSolveTypeKind.setVisibility(View.VISIBLE);
        } else {
          tvSolveType.setText(R.string.NA);
          imgSolveTypeKind.setVisibility(View.GONE);
        }
      }
    });
    refreshStatCells();
    refreshStepBar();
  }

  /**
   * The average solve, split into its steps, in the same bar the Analysis screen draws full size.
   * Only for a solve type a cube has read: a type with no breakdowns has no steps to split.
   */
  private void refreshStepBar() {
    // The bar is a door into the hub, so it closes wherever the hub does.
    if (!SmartCubeGate.ENABLED || !AnalysisActivity.canAnalyse(curSolveType)) {
      runOnUiThread(new Runnable() {
        @Override
        public void run() {
          stepBarBlock.setVisibility(View.GONE);
        }
      });
      return;
    }
    final SolveType solveType = curSolveType;
    // The same window the hub reads over, so the bar and the screen it opens say the same thing.
    int solves = AnalysisWindow
        .of(Options.INSTANCE.getAnalysisWindow(AnalysisWindow.HUNDRED.ordinal())).solves();
    final CubeMethod method = SolveTypeMethod.of(solveType);
    App.INSTANCE.getService().getMethodStatistics(solveType, method, solves,
      new DataCallback<MethodStatistics>() {
        @Override
        public void onData(final MethodStatistics statistics) {
          runOnUiThread(new Runnable() {
            @Override
            public void run() {
              if (curSolveType == null || curSolveType.getId() != solveType.getId()) {
                return; // the user moved on while this was loading
              }
              if (heroPauseSolveTypeId != solveType.getId()) {
                // another type's stops say nothing about this one's
                heroStepPauses = new HashMap<String, Long>();
              }
              showStepBar(statistics);
            }
          });
          // Read after the bar is up: a solve not read before costs a replay
          StepPauses.read(solveType, method, solves, new DataCallback<Map<String, Long>>() {
            @Override
            public void onData(final Map<String, Long> pauses) {
              runOnUiThread(new Runnable() {
                @Override
                public void run() {
                  if (curSolveType == null || curSolveType.getId() != solveType.getId()) {
                    return;
                  }
                  heroPauseSolveTypeId = solveType.getId();
                  heroStepPauses = pauses;
                  showStepBar(statistics);
                }
              });
            }
          });
        }
      });
  }

  private void showStepBar(MethodStatistics statistics) {
    List<StepStats> families = statistics.getFamilies();
    stepBarBlock.setVisibility(families.isEmpty() ? View.GONE : View.VISIBLE);
    if (families.isEmpty()) {
      return;
    }
    List<String> codes = new ArrayList<>();
    for (StepStats step : families) {
      codes.add(step.getCode());
    }
    // The method's own step order, so a Roux first block is the colour a cross is.
    StepPalette palette = StepPalette.of(this, codes);
    int[] colors = new int[families.size()];
    for (int i = 0; i < families.size(); i++) {
      colors[i] = palette.colorFor(families.get(i).getCode());
    }
    heroStepBar.setSteps(SolveStepBars.averages(families, heroStepPauses), colors);
  }

  /**
   * The tile behind the puzzle mark, a wash of that puzzle's colour. Built rather than tinted: a
   * tint is composited SRC_IN, so it would multiply this alpha by the drawable's own and land at a
   * sixth of what it asks for. Mutated, since the drawable's constant state is shared.
   */
  private Drawable glyphTile(int puzzleColor) {
    GradientDrawable tile =
      (GradientDrawable) ContextCompat.getDrawable(this, R.drawable.hero_glyph).mutate();
    tile.setColor((puzzleColor & 0x00FFFFFF) | 0x2E000000);
    return tile;
  }

  /**
   * The three cells, each showing whichever statistic it was last set to. Which one that is belongs
   * to the user: the windows worth watching are not the same for a solver chasing an Ao5 and one
   * counting blind successes, and no default is right for both.
   */
  private void refreshStatCells() {
    if (curSolveType == null) {
      return;
    }
    final SolveType solveType = curSolveType;
    App.INSTANCE.getService().getSolveAverages(solveType, new DataCallback<SolveAverages>() {
      @Override
      public void onData(final SolveAverages averages) {
        runOnUiThread(new Runnable() {
          @Override
          public void run() {
            if (curSolveType == null || curSolveType.getId() != solveType.getId()) {
              return; // the user moved on while this was loading
            }
            shownAverages = averages;
            showStatCells();
            EnterAnimation.stagger(findViewById(STAT_CELL_IDS[0]),
              findViewById(STAT_CELL_IDS[1]), findViewById(STAT_CELL_IDS[2]));
          }
        });
      }
    });
  }

  /** Draws the cells from the averages already loaded, so a re-pick lands without another query. */
  private void showStatCells() {
    if (curSolveType == null) {
      return;
    }
    boolean blind = curSolveType.isBlind();
    for (int cell = 0; cell < STAT_CELL_IDS.length; cell++) {
      HeroStat stat = Options.INSTANCE.getHeroStat(cell, blind);
      ((TextView) findViewById(STAT_KEY_IDS[cell])).setText(stat.label(this));
      ((TextView) findViewById(STAT_VALUE_IDS[cell])).setText(stat.value(this, shownAverages));
    }
  }

  /**
   * The statistics this solve type has to offer, each with what it currently stands at, so the
   * picker is also the one place they can all be read at once.
   */
  @Override
  public void onSelectorHelp(int id) {
    if (id >= ID_STAT_CELL && id < ID_STAT_CELL + STAT_CELL_IDS.length) {
      DialogUtils.showFragment(this,
          HistoryHelpDialog.newInstance(curSolveType != null && curSolveType.isBlind()));
    }
  }

  private void openStatPicker(int cell) {
    if (curSolveType == null) {
      return;
    }
    boolean blind = curSolveType.isBlind();
    List<HeroStat> options = HeroStat.optionsFor(curSolveType);
    ArrayList<String> names = new ArrayList<>();
    ArrayList<String> values = new ArrayList<>();
    ArrayList<Integer> icons = new ArrayList<>();
    ArrayList<Integer> colors = new ArrayList<>();
    for (HeroStat stat : options) {
      names.add(stat.label(this));
      values.add(stat.value(this, shownAverages));
      icons.add(0);
      colors.add(SolveTypeIcons.colorForSolveType(curSolveType));
    }
    DialogUtils.showFragment(this, SelectorListDialog
      .newInstance(ID_STAT_CELL + cell, names, values, icons, colors,
        options.indexOf(Options.INSTANCE.getHeroStat(cell, blind)), null, 0, this)
      .setHeader(getString(R.string.stat_to_show),
        Utils.toSolveTypeLocalizedName(this, curSolveType.getName()),
        SolveTypeIcons.forSolveType(curSolveType), SolveTypeIcons.colorForSolveType(curSolveType))
      .setNote(blind ? getString(R.string.blind_averages_note) : null)
      .setHelp());
  }

  private void statPicked(int cell, int position) {
    if (curSolveType == null) {
      return;
    }
    List<HeroStat> options = HeroStat.optionsFor(curSolveType);
    if (position < 0 || position >= options.size()) {
      return; // dismissed without choosing
    }
    Options.INSTANCE.setHeroStat(cell, curSolveType.isBlind(), options.get(position));
    showStatCells();
  }

  public void refreshHistory() {
    previousLastItem = 0;
    refreshRecentTimes();
    if (curSolveType != null) {
      refreshingHistory = true;
      App.INSTANCE.getService().getPagedHistory(curSolveType, timesSort, new DataCallback<SolveHistory>() {
        @Override
        public void onData(final SolveHistory data) {
          runOnUiThread(new Runnable() {
            @Override
            public void run() {
              setSolvesCount(data.getSolvesCount());
              liHistory.clear();
              liHistory.addAll(data.getSolveTimes());
              onHistoryChanged();
              lvHistory.setSelection(0);
              refreshingHistory = false;
            }
          });
        }
      });
    } else {
      runOnUiThread(new Runnable() {
        @Override
        public void run() {
          setSolvesCount(0);
          liHistory.clear();
          onHistoryChanged();
        }
      });
    }
  }

  /**
   * One load of recent times feeds two things: the gradient the rows are colored on, over the
   * last getColorSampleSize() solves, and the sparkline, over the last {@link #TREND_SIZE}. The
   * scale only ever sees the sample size the user set, however many the sparkline asked for.
   */
  private void refreshRecentTimes() {
    if (curSolveType == null) {
      timeColorScale.setTimes(null);
      runOnUiThread(new Runnable() {
        @Override
        public void run() {
          sparkline.setTimes(null, false);
          refreshTrendVisibility();
        }
      });
      return;
    }
    final int sampleSize = Options.INSTANCE.getColorSampleSize();
    final SolveType solveType = curSolveType;
    App.INSTANCE.getService().getLastSolveTimes(solveType, Math.max(TREND_SIZE, sampleSize), new DataCallback<List<Long>>() {
      @Override
      public void onData(final List<Long> times) {
        runOnUiThread(new Runnable() {
          @Override
          public void run() {
            if (curSolveType == null || curSolveType.getId() != solveType.getId()) {
              return; // the user moved on while this was loading
            }
            timeColorScale.setTimes(times.subList(0, Math.min(sampleSize, times.size())));
            sparkline.setTimes(times, true);
            refreshTrendVisibility();
            if (historyListAdapter != null) {
              historyListAdapter.notifyDataSetChanged();
            }
          }
        });
      }
    });
  }

  /**
   * The list's heading, pinned over it. It carries the one choice the list offers, which order the
   * rows are in: the drawer was no place for it, since what it changes is the screen behind the
   * drawer. The bar is as tall as the heading it replaces and the rows run behind it, so at the top
   * of the list it stands exactly where the first row draws its own heading.
   */
  private void initHistorySortBar() {
    historySortBar = findViewById(R.id.historySortBar);
    tvHistoryGroup = (TextView) findViewById(R.id.tvHistoryGroup);
    tvHistorySort = (TextView) findViewById(R.id.tvHistorySort);
    final View toggle = findViewById(R.id.historySortToggle);
    toggle.setOnClickListener(new OnClickListener() {
      @Override
      public void onClick(View v) {
        openSortPicker();
      }
    });
    // The toggle takes the whole height of the bar, measured on each layout: the bar starts out hidden.
    historySortBar.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
      @Override
      public void onLayoutChange(View v, int left, int top, int right, int bottom,
                                 int oldLeft, int oldTop, int oldRight, int oldBottom) {
        Rect hit = new Rect();
        toggle.getHitRect(hit);
        hit.top = 0;
        hit.bottom = bottom - top;
        hit.right = right - left;
        historySortBar.setTouchDelegate(new TouchDelegate(hit, toggle));
      }
    });
    showGroupOf(0);
  }

  /**
   * Names the group the row at the top of the list belongs to, and the order to switch to. Called on
   * every scroll event, so it writes only when the answer has changed.
   */
  private void showGroupOf(int firstVisibleItem) {
    // Never hidden over an empty list: an average sort can empty it, and the bar is the way back.
    String group = rowGroups.isEmpty() ? ""
        : firstVisibleItem >= 0 && firstVisibleItem < rowGroups.size() ? rowGroups.get(firstVisibleItem) : null;
    if (group != null) {
      if (!group.contentEquals(tvHistoryGroup.getText())) {
        tvHistoryGroup.setText(group);
      }
    }
    String order = sortLabel(timesSort);
    if (!order.contentEquals(tvHistorySort.getText())) {
      tvHistorySort.setText(order);
    }
  }

  /** Below a handful of solves there is no trend and no average worth a cell, so both go. */
  private void refreshTrendVisibility() {
    boolean hasTrend = sparkline.hasEnoughTimes();
    sparklineBlock.setVisibility(hasTrend ? View.VISIBLE : View.GONE);
    heroStatsRow.setVisibility(hasTrend ? View.VISIBLE : View.GONE);
    ScrollView cardScroll = findViewById(R.id.homeCardScroll);
    if (cardScroll != null) {
      cardScroll.setFillViewport(hasTrend && getResources().getBoolean(R.bool.home_land_expand));
    }
  }

  private void onHistoryChanged() {
    rebuildDayHeaders();
    historyListAdapter.notifyDataSetChanged();
    tvNoSolves.setVisibility(liHistory.isEmpty() ? View.VISIBLE : View.GONE);
    showGroupOf(lvHistory.getFirstVisiblePosition());
  }

  /**
   * Marks the first row of each day with its heading, so the list carries the dates the rows no
   * longer repeat, and notes the heading every row falls under for the pinned bar above them.
   * Sorted by time there are no days to group, and the bar says so itself.
   */
  private void rebuildDayHeaders() {
    dayHeaders.clear();
    rowGroups.clear();
    if (liHistory.isEmpty()) {
      return;
    }
    if (timesSort != TimesSort.TIMESTAMP) {
      // No days to name, and the bar says which order this is. The first row keeps an empty heading
      // all the same: it is the band the bar stands over, and without it the bar covers the row.
      dayHeaders.put(0, "");
      for (int i = 0; i < liHistory.size(); i++) {
        rowGroups.add("");
      }
      return;
    }
    Calendar calendar = Calendar.getInstance();
    long today = dayStart(calendar, System.currentTimeMillis());
    calendar.add(Calendar.DAY_OF_YEAR, -1); // not today minus 24h: a day is not always that long
    long yesterday = calendar.getTimeInMillis();
    long previousDay = -1;
    String group = "";
    for (int i = 0; i < liHistory.size(); i++) {
      long day = dayStart(calendar, liHistory.get(i).getTimestamp());
      if (day != previousDay) {
        group = dayLabel(day, today, yesterday);
        dayHeaders.put(i, group);
        previousDay = day;
      }
      rowGroups.add(group);
    }
  }

  private String dayLabel(long day, long today, long yesterday) {
    if (day == today) {
      return getString(R.string.today);
    }
    if (day == yesterday) {
      return getString(R.string.yesterday);
    }
    return FormatterService.INSTANCE.formatDate(day);
  }

  private static long dayStart(Calendar calendar, long timestamp) {
    calendar.setTimeInMillis(timestamp);
    calendar.set(Calendar.HOUR_OF_DAY, 0);
    calendar.set(Calendar.MINUTE, 0);
    calendar.set(Calendar.SECOND, 0);
    calendar.set(Calendar.MILLISECOND, 0);
    return calendar.getTimeInMillis();
  }

  @Override
  public void onResult(Object... params) {
    refreshHistory();
    refreshSolveTypes();
  }

  /** Date, best times, then the best averages: every average for a normal type, only the Mo3 for a blind one. */
  private void openSortPicker() {
    if (curSolveType == null) {
      return;
    }
    boolean blind = curSolveType.isBlind();
    sortOptions.clear();
    sortOptions.addAll(Arrays.asList(TimesSort.TIMESTAMP, TimesSort.TIME, TimesSort.AVG5));
    if (!blind) {
      sortOptions.addAll(Arrays.asList(TimesSort.AVG12, TimesSort.AVG50, TimesSort.AVG100));
    }
    ArrayList<String> names = new ArrayList<>();
    ArrayList<Integer> icons = new ArrayList<>();
    ArrayList<Integer> colors = new ArrayList<>();
    ArrayList<String> tileLabels = new ArrayList<>();
    ArrayList<String> figures = new ArrayList<>();
    for (TimesSort sort : sortOptions) {
      names.add(sort == TimesSort.TIMESTAMP ? getString(R.string.sort_by_date) : sortLabel(sort));
      icons.add(sort == TimesSort.TIMESTAMP ? R.drawable.ic_sort_date
        : sort == TimesSort.TIME ? R.drawable.ic_sort_best : 0);
      colors.add(sort == TimesSort.TIMESTAMP ? R.color.lightblue
        : sort == TimesSort.TIME ? R.color.new_record : R.color.green_soft);
      tileLabels.add(sort.isAverage() ? String.valueOf(shownSize(sort)) : "");
      figures.add(sortRecord(sort));
    }
    DialogUtils.showFragment(this, SelectorListDialog
      .newInstance(ID_SORT, names, null, icons, colors, sortOptions.indexOf(timesSort), null, 0, this)
      .setTileLabels(tileLabels)
      .setFigures(figures)
      .setHeader(getString(R.string.sort_by), Utils.toSolveTypeLocalizedName(this, curSolveType.getName()),
        SolveTypeIcons.forSolveType(curSolveType), SolveTypeIcons.colorForSolveType(curSolveType)));
  }

  /** The label of a sort in the sort bar and the picker: "By date", "Best times", "Best Ao12". */
  private String sortLabel(TimesSort sort) {
    if (sort.isAverage()) {
      return getString(R.string.sort_best_average, getString(averageLabel(shownSize(sort))));
    }
    return getString(sort == TimesSort.TIMESTAMP ? R.string.sort_by_date : R.string.best_times);
  }

  /** The average size to display for a sort: the avg5 column holds the Mo3 on a blind type. */
  private int shownSize(TimesSort sort) {
    boolean blind = curSolveType != null && curSolveType.isBlind();
    return blind && sort == TimesSort.AVG5 ? 3 : sort.getAverageSize();
  }

  /** The best value for a sort, shown in the picker, or "" if there is none yet. */
  private String sortRecord(TimesSort sort) {
    if (shownAverages == null || sort == TimesSort.TIMESTAMP) {
      return "";
    }
    Long record;
    switch (sort) {
      case TIME: record = shownAverages.getBestOfLifetime(); break;
      case AVG5: record = shownSize(sort) == 3 ? shownAverages.getBestOf3() : shownAverages.getBestOf5(); break;
      case AVG12: record = shownAverages.getBestOf12(); break;
      case AVG50: record = shownAverages.getBestOf50(); break;
      default: record = shownAverages.getBestOf100(); break;
    }
    return record == null || record <= 0 ? "" : FormatterService.INSTANCE.formatSolveTime(record);
  }

  /** The average shown on a row in an average sort, null in the other sorts. */
  private Long sortedAverage(SolveTime st) {
    if (!timesSort.isAverage() || !(st instanceof SolveTimeAverages)) {
      return null;
    }
    SolveTimeAverages sta = (SolveTimeAverages) st;
    switch (timesSort) {
      case AVG5: return sta.getAvgOf5();
      case AVG12: return sta.getAvgOf12();
      case AVG50: return sta.getAvgOf50();
      default: return sta.getAvgOf100();
    }
  }

  private void setSortMode(TimesSort timesSort) {
    if (this.timesSort != timesSort) {
      this.timesSort = timesSort;
      refreshHistory();
    }
    showGroupOf(lvHistory.getFirstVisiblePosition());
  }

  @Override
  public void itemSelected(int id, int position) {
    if (position >= 0) {
      if (id == ID_CUBETYPE) {
        if (position < cubeTypes.size() && !cubeTypes.get(position).equals(curCubeType)) {
          setCurCubeType(cubeTypes.get(position));
          refreshSolveTypes();
        }
      } else if (id == ID_SOLVETYPE) {
        if (position < solveTypes.size()) {
          setCurSolveType(solveTypes.get(position));
          refreshHero();
          refreshHistory();
        } else {
          // solve types shortcut
          Intent i = new Intent(this, SolveTypesActivity.class);
          i.putExtra("cubeType", curCubeType);
          startActivity(i);
        }
      } else if (id == ID_SORT) {
        if (position < sortOptions.size()) {
          setSortMode(sortOptions.get(position));
        }
      } else if (id >= ID_STAT_CELL && id < ID_STAT_CELL + STAT_CELL_IDS.length) {
        statPicked(id - ID_STAT_CELL, position);
      } else if (id == ID_IMPORTEXPORT) {
        if (position == 0) {
          pickFileToImport();
        } else if (position == 1) {
          startActivity(new Intent(this, ExportActivity.class));
        }
      }
    }
  }

  /**
   * One way in for both files the app can read, because the user has a file rather than a category.
   * The mime types narrow the picker to the two kinds worth offering, but they do not decide
   * anything: providers are free to get a type wrong, so what the file is, is read off its content.
   */
  private void pickFileToImport() {
    Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT)
      .addCategory(Intent.CATEGORY_OPENABLE)
      .setType("*/*")
      .putExtra(Intent.EXTRA_MIME_TYPES, IMPORTABLE_MIME_TYPES);
    try {
      startActivityForResult(intent, IMPORT_REQUEST_CODE);
    } catch (ActivityNotFoundException e) {
      // no document picker on this device (stripped ROM)
      DialogUtils.showInfoMessage(this, R.string.import_no_file_picker);
    }
  }

  @Override
  protected void onActivityResult(int requestCode, int resultCode, Intent data) {
    super.onActivityResult(requestCode, resultCode, data);
    if (requestCode != IMPORT_REQUEST_CODE || resultCode != RESULT_OK
        || data == null || data.getData() == null) {
      return;
    }
    Uri uri = data.getData();
    if (BackupRestorer.looksLikeABackup(this, uri)) {
      new BackupRestorer(this).restoreFrom(uri);
    } else {
      importCSV(uri);
    }
  }

  private void importCSV(Uri uri) {
    InputStream inputStream;
    try {
      inputStream = getContentResolver().openInputStream(uri);
    } catch (IOException e) {
      inputStream = null;
    }
    if (inputStream == null) {
      DialogUtils.showOkDialog(this, getString(R.string.import_error),
        getString(R.string.no_import_data_found));
      return;
    }
    new CSVImporter(this, this, new ErrorListener() {
      @Override
      public void onError(final String message) {
        runOnUiThread(new Runnable() {
          @Override
          public void run() {
            DialogUtils.showOkDialog(MainScreenActivity.this, getString(R.string.import_error), message);
          }
        });
      }
    }).importData(inputStream);
  }

  private void setSolvesCount(int solvesCount) {
    this.solvesCount = solvesCount;
    // Nothing rather than "0 solves": the line under the card already says that.
    tvSolvesCount.setText(solvesCount == 0 ? "" : solvesCount + " " + getString(R.string.solves));
  }

  private void setCurCubeType(CubeType cubeType) {
    this.curCubeType = cubeType;
    Utils.setCurrentCubeType(this, cubeType);
  }

  private void setCurSolveType(SolveType solveType) {
    this.curSolveType = solveType;
    if (solveType != null && solveType.isBlind() && timesSort.isAverage() && timesSort != TimesSort.AVG5) {
      timesSort = TimesSort.TIMESTAMP; // a blind type is only sorted by its Mo3
    }
    Utils.setCurrentSolveType(this, solveType);
    refreshMenu(); // the hub's rows depend on which type is picked
  }

  /**
   * The drawer rebuilt around the current pick. A new adapter rather than a cleared one: this one
   * is backed by the array it was built from, which cannot be emptied. On the UI thread because the
   * pick can land on the callback's own thread, and the rows and {@link #menuEntries} are read
   * together.
   */
  private void refreshMenu() {
    if (menuListAdapter == null) {
      return;
    }
    runOnUiThread(new Runnable() {
      @Override
      public void run() {
        menuListAdapter = new MenuListAdapter(MainScreenActivity.this, R.id.lvMenuItems,
            buildMenu());
        ((ListView) findViewById(R.id.lvMenuItems)).setAdapter(menuListAdapter);
      }
    });
  }

  /** Found by id rather than by position, so a solve deleted meanwhile cannot hand back its seat. */
  @Override
  public SolveTime getNeighbourSolve(SolveTime solveTime, int direction) {
    for (int i = 0; i < liHistory.size(); i++) {
      if (liHistory.get(i).getId() == solveTime.getId()) {
        int neighbour = i + direction;
        return neighbour >= 0 && neighbour < liHistory.size() ? liHistory.get(neighbour) : null;
      }
    }
    return null;
  }

  @Override
  public void onTimeChanged(SolveTime solveTime) {
    for (SolveTime st : liHistory) {
      if (st.getId() == solveTime.getId()) {
        updateListTime(st);
        break;
      }
    }
  }

  @Override
  public void onBlindMethodChanged(SolveType changed) {
    List<SolveType> copies = new ArrayList<>(solveTypes);
    copies.add(curSolveType);
    for (SolveTime st : liHistory) {
      copies.add(st.getSolveType());
    }
    for (SolveType copy : copies) {
      if (copy != null && copy.getId() == changed.getId()) {
        copy.setBlindMethod(changed.getBlindMethodOverride());
      }
    }
  }

  @Override
  public void onTimeDeleted(final SolveTime solveTime) {
    runOnUiThread(new Runnable() {
      @Override
      public void run() {
        for (Iterator<SolveTime> it = liHistory.iterator(); it.hasNext(); ) {
          SolveTime st = it.next();
          if (st.getId() == solveTime.getId()) {
            it.remove();
            onHistoryChanged();
            setSolvesCount(solvesCount - 1);
            // The deleted solve may have been the record, or in the window the trend is drawn on.
            refreshHero();
            refreshRecentTimes();
            break;
          }
        }
      }
    });
  }

  private void updateListTime(final SolveTime solveTime) {
    App.INSTANCE.getService().getSolveTime(solveTime.getId(), new DataCallback<SolveTime>() {
      @Override
      public void onData(final SolveTime data) {
        runOnUiThread(new Runnable() {
          @Override
          public void run() {
            solveTime.setTime(data.getTime());
            solveTime.setPb(data.isPb());
            solveTime.setTimeBeforeDnf(data.getTimeBeforeDnf()); // or reopening the sheet offers to undo a DNF that is gone
            historyListAdapter.notifyDataSetChanged();
            refreshHero();
            refreshRecentTimes();
          }
        });
      }
    });
  }

  /** The Coaching row's tag as the last beta status says, PREMIUM in a build with no coach. */
  private CoachBetaLook.Drawer drawerTag() {
    CoachBetaLook look = CoachBetaLook.of(this);
    return look == null ? CoachBetaLook.Drawer.PREMIUM : look.drawer();
  }

  /** Light-blue "Beta" while the coach is free in beta, amber "Premium" otherwise. */
  private void showCoachTag(TextView pill, CoachBetaLook.Drawer tag) {
    pill.setVisibility(tag == null ? View.GONE : View.VISIBLE);
    if (tag == null) {
      return;
    }
    boolean beta = tag != CoachBetaLook.Drawer.PREMIUM;
    pill.setBackgroundResource(beta ? R.drawable.beta_tag : R.drawable.premium_tag);
    pill.setText(beta ? R.string.coach_beta_tag : R.string.menu_premium_tag);
    pill.setTextColor(ContextCompat.getColor(this, beta ? R.color.on_accent : R.color.graybg));
  }

  /** The shop row's discount, in the coach tag's place: green, a saving rather than the amber cost. */
  private void showShopTag(TextView pill) {
    int discount = ShopSheet.commonDiscount();
    pill.setVisibility(discount > 0 ? View.VISIBLE : View.GONE);
    pill.setBackgroundResource(R.drawable.discount_tag);
    pill.setText(getString(R.string.shop_discount, discount));
    pill.setTextColor(ContextCompat.getColor(this, R.color.graybg));
  }

  private class MenuListAdapter extends ArrayAdapter<String> {
    private LayoutInflater inflater;
    private String[] objects;

    public MenuListAdapter(Context context, int id, String[] objects) {
      super(context, id, objects);
      inflater = (LayoutInflater) getContext().getSystemService(Context.LAYOUT_INFLATER_SERVICE);
      this.objects = objects;
    }

    @Override
    public int getViewTypeCount() {
      return 2;
    }

    @Override
    public int getItemViewType(int position) {
      return menuEntries[position] == MENU_HEADER ? 1 : 0;
    }

    /** A group label leads nowhere, so it takes no touch and no highlight; nor does a dimmed row. */
    @Override
    public boolean isEnabled(int position) {
      return menuEntries[position] != MENU_HEADER && !isUnavailableHubEntry(menuEntries[position]);
    }

    @Override
    public boolean areAllItemsEnabled() {
      return false;
    }

    public View getView(final int position, View convertView, ViewGroup parent) {
      if (menuEntries[position] == MENU_HEADER) {
        return headerView(position, convertView, parent);
      }
      View view = convertView;
      if (view == null) {
        view = inflater.inflate(R.layout.menu_item_with_icon, parent, false);
      }

      if (position >= 0 && position < objects.length) {
        boolean coaching = menuEntries[position] == MENU_COACHING;
        CoachBetaLook.Drawer tag = coaching ? drawerTag() : null;
        showCoachTag((TextView) view.findViewById(R.id.tvMenuPremium), tag);
        ImageView icon = (ImageView) view.findViewById(R.id.imgIcon);
        Integer imageResource = null;
        switch (menuEntries[position]) {
          case MENU_SETTINGS:
            imageResource = R.drawable.menu_settings;
            break;
          case MENU_GRAPHS:
            imageResource = R.drawable.menu_graph;
            break;
          case MENU_ALGORITHMS:
            imageResource = R.drawable.menu_algorithms;
            break;
          case MENU_ANALYSIS:
            imageResource = R.drawable.menu_analysis;
            break;
          case MENU_DRILLS:
            imageResource = R.drawable.ic_menu_drill;
            break;
          case MENU_COACHING:
            imageResource = R.drawable.menu_coach;
            break;
          case MENU_IMPORT_EXPORT:
            imageResource = R.drawable.menu_import_export;
            break;
          case MENU_SHOP:
            imageResource = R.drawable.menu_shop;
            break;
          case MENU_ABOUT:
            imageResource = R.drawable.menu_about;
            break;
          case MENU_RATE:
            imageResource = R.drawable.menu_rate;
            break;
        }
        if (imageResource != null) {
          icon.setImageResource(imageResource);
        }

        boolean shop = menuEntries[position] == MENU_SHOP;
        icon.setColorFilter(ContextCompat.getColor(MainScreenActivity.this,
            shop ? R.color.green_soft : R.color.lightblue));
        view.findViewById(R.id.menuGlyphTile).setBackgroundResource(
            shop ? R.drawable.menu_glyph_shop : R.drawable.hero_glyph);
        if (shop) {
          showShopTag((TextView) view.findViewById(R.id.tvMenuPremium));
        }

        TextView tvName = (TextView) view.findViewById(R.id.tvText);
        tvName.setSingleLine(!shop);
        tvName.setTextColor(ContextCompat.getColor(MainScreenActivity.this, R.color.white));
        tvName.setText(objects[position]);

        // Dimmed rather than left out, so the section does not change shape with the solve type.
        boolean unavailable = isUnavailableHubEntry(menuEntries[position]);
        float alpha = unavailable ? UNAVAILABLE_ROW_ALPHA : 1f;
        tvName.setAlpha(alpha);
        view.findViewById(R.id.menuGlyphTile).setAlpha(alpha);
        view.findViewById(R.id.tvMenuPremium).setAlpha(alpha);
        TextView tvSubtext = (TextView) view.findViewById(R.id.tvSubtext);
        // A dimmed row says why; otherwise the beta says it is free, to a newcomer only.
        boolean free = tag == CoachBetaLook.Drawer.BETA_FREE;
        tvSubtext.setVisibility(unavailable || free || shop ? View.VISIBLE : View.GONE);
        tvSubtext.setText(shop ? R.string.shop_drawer_sub
            : unavailable ? coaching ? R.string.menu_coach_unavailable
            : R.string.menu_hub_unavailable : R.string.coach_beta_drawer_free);
      }
      return view;
    }

    /** The label naming the group of rows under it. */
    private View headerView(int position, View convertView, ViewGroup parent) {
      View view = convertView;
      if (view == null) {
        view = inflater.inflate(R.layout.menu_section_header, parent, false);
      }
      ((TextView) view.findViewById(R.id.tvMenuSection))
          .setText(position < objects.length ? objects[position] : "");
      return view;
    }
  }

  /** "Ao5 · Ao12 PB" for the averages that are new bests at a solve, or "" if there are none. */
  private String averageRecordsLabel(List<Integer> sizes) {
    StringBuilder names = new StringBuilder();
    for (int size : sizes) {
      if (names.length() > 0) {
        names.append(" · ");
      }
      names.append(getString(averageLabel(size)));
    }
    return names.length() == 0 ? "" : getString(R.string.record_label_average, names);
  }

  private static int averageLabel(int size) {
    switch (size) {
      case 3: return R.string.mo3_label;
      case 12: return R.string.ao12_label;
      case 50: return R.string.ao50_label;
      case 100: return R.string.ao100_label;
      default: return R.string.ao5_label;
    }
  }

  private class HistoryListAdapter extends ArrayAdapter<SolveTime> {
    private LayoutInflater inflater;

    public HistoryListAdapter(Context context, int textViewResourceId, List<SolveTime> objects) {
      super(context, textViewResourceId, objects);
      inflater = (LayoutInflater) getContext().getSystemService(Context.LAYOUT_INFLATER_SERVICE);
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
      View view = convertView;
      if (view == null) {
        view = inflater.inflate(R.layout.history_list_item, parent, false);
      }

      if (position >= 0 && position < liHistory.size()) {
        String dayHeader = dayHeaders.get(position);
        View header = view.findViewById(R.id.dayHeader);
        if (dayHeader != null) {
          ((TextView) view.findViewById(R.id.tvDayLabel)).setText(dayHeader);
          header.setVisibility(View.VISIBLE);
        } else {
          header.setVisibility(View.GONE);
        }
        // A heading already separates its day from the one above, and nothing sits above the first
        // row, so those two rows draw no line of their own.
        view.findViewById(R.id.rowDivider)
          .setVisibility(dayHeader != null || position == 0 ? View.INVISIBLE : View.VISIBLE);

        SolveTime st = liHistory.get(position);
        if (st != null) {
          // A day already has its date in its heading, so the row need only say when in the day it
          // was, and for a recent one how long ago. Sorted by time there are no days to group, so
          // the row states the date too, to the minute: the seconds do not fit beside a PB chip.
          ((TextView) view.findViewById(R.id.tvDate)).setText(
            timesSort != TimesSort.TIMESTAMP ? FormatterService.INSTANCE.formatDateTimeToMinute(st.getTimestamp())
              : FormatterService.INSTANCE.formatSolveMoment(st.getTimestamp(), System.currentTimeMillis()));

          TextView tvTime = (TextView) view.findViewById(R.id.tvTime);
          Long average = sortedAverage(st);
          if (average != null) {
            // Average sort: show the average ending at this solve, in the record colour if it was a PB.
            tvTime.setText(FormatterService.INSTANCE.formatSolveTime(average));
            tvTime.setTextColor(st.getAverageRecords().contains(shownSize(timesSort)) ? recordColor : whiteColor);
          } else {
            tvTime.setText(FormatterService.INSTANCE.formatRowSolveTime(st));
            // A record wears the record colour, which the gradient never produces; everything else
            // is colored green→white→red (fast→median→slow), and DNFs stay gray. Set on every bind
            // so recycled rows never keep a stale color.
            tvTime.setTextColor(st.isPb() ? recordColor : timeColorScale.colorFor(st));
          }
          view.findViewById(R.id.tvPbChip).setVisibility(st.isPb() && average == null ? View.VISIBLE : View.GONE);
          TextView tvAvgPb = (TextView) view.findViewById(R.id.tvAvgPbChip);
          tvAvgPb.setVisibility(st.getAverageRecords().isEmpty() ? View.GONE : View.VISIBLE);
          tvAvgPb.setText(averageRecordsLabel(st.getAverageRecords()));

          boolean commented = st.getComment() != null && !st.getComment().trim().isEmpty();
          view.findViewById(R.id.imgComment).setVisibility(commented ? View.VISIBLE : View.GONE);

          // A solve that was broken down draws its shape beside its time; one the cube read but
          // could not break down draws a plain block, which still marks it as the cube's.
          SolveStepBarView stepBar = (SolveStepBarView) view.findViewById(R.id.rowStepBar);
          boolean painted = SolveStepBars.paintRow(stepBar, st, stepColors);
          stepBar.setVisibility(painted ? View.VISIBLE : View.GONE);
        }
      }
      return view;
    }
  }

}
