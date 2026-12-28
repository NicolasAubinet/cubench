package com.cube.nanotimer.gui;

import android.os.Bundle;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.cube.nanotimer.App;
import com.cube.nanotimer.Options;
import com.cube.nanotimer.R;
import com.cube.nanotimer.cube.CubePath;
import com.cube.nanotimer.cube.FirstPairHesitation;
import com.cube.nanotimer.cube.FirstPairRep;
import com.cube.nanotimer.cube.SmartCubeManager;
import com.cube.nanotimer.cube.TargetScrambleFollower;
import com.cube.nanotimer.drill.DrillSpec;
import com.cube.nanotimer.gui.widget.DrillCasePips;
import com.cube.nanotimer.gui.widget.SolveStepBar;
import com.cube.nanotimer.scrambler.ScramblerService;
import com.cube.nanotimer.services.db.DataCallback;
import com.cube.nanotimer.smartcube.cube.CubieCube;
import com.cube.nanotimer.smartcube.model.CubeMove;
import com.cube.nanotimer.smartcube.model.CubeState;
import com.cube.nanotimer.smartcube.model.Face;
import com.cube.nanotimer.util.ScaleUtils;
import com.cube.nanotimer.util.view.DrillControlLabels;
import com.cube.nanotimer.util.view.FollowedScramble;
import com.cube.nanotimer.util.view.ScrambleStatePreview;
import com.cube.nanotimer.util.view.SolveStepBars;
import com.cube.nanotimer.util.view.TimerFont;
import com.cube.nanotimer.vo.CubeType;
import com.cube.nanotimer.vo.SolveStep;
import com.cube.nanotimer.vo.SolveTime;
import com.cube.nanotimer.vo.SolveType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * The coach's first-pair drill: a random-state scramble the real cube follows from wherever it is,
 * inspection for as long as the solver likes, then the cross and the first pair, scored on the time
 * not turning ({@link FirstPairHesitation}) against the solver's own solves.
 *
 * <p>Nothing here is the drill's own where the timer already has it: the scramble is the timer's
 * {@link FollowedScramble}, the cube its live mirror, and the result its step bar, with the time not
 * turning in the step's paler shade as the timer draws a pause.
 */
public class FirstPairDrillActivity extends DrillScreenActivity {

  public static final String EXTRA_SPEC = "drillSpec";
  public static final String EXTRA_SOLVE_TYPE = "drillSolveType";

  /** How many of the solver's latest smart cube solves the baseline is read from. */
  private static final int BASELINE_SOLVES = 100;
  /** Scrambles refused for already holding a first pair before one is taken anyway. */
  private static final int MAX_DEAL_ATTEMPTS = 5;

  private enum Phase { LOADING, SCRAMBLING, INSPECTING, TURNING }

  /** A rep's figures, for the card and the summary. */
  private static final class Result {
    final long hesitationMs; // -1 for a skipped rep
    final boolean clean;

    Result(long hesitationMs, boolean clean) {
      this.hesitationMs = hesitationMs;
      this.clean = clean;
    }

    boolean skipped() {
      return hesitationMs < 0;
    }
  }

  private DrillSpec spec;
  private SolveType solveType;
  private FirstPairHesitation.Baseline baseline;
  private Phase phase = Phase.LOADING;
  private TargetScrambleFollower follower;
  private String scramble; // the random-state scramble the target was drawn from
  private FirstPairRep rep;
  private long inspectionFromMs;
  private long inspectionMs;
  private final List<Result> results = new ArrayList<Result>();
  private int cleanCount;
  /** Which deal a background scramble or path belongs to, so a late one is dropped. */
  private int dealSeq;
  /** The start the running path search is for, so one search runs per ask. */
  private CubieCube pathAskedFrom;

  private FollowedScramble followedScramble;
  private TextView tvScramble;
  private TextView tvScrambleLabel;
  private View resultBlock;
  private TextView tvHero;
  private TextView tvVerdict;
  private TextView tvTurns;
  private TextView tvHint;
  private Button btSkip;
  private SolveStepBar stepBar;
  private DrillCasePips pips;
  private int[] stepColors;

  @Override
  protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    setContentView(R.layout.firstpair_drill_screen);
    bindDrillScreen();
    findViewById(R.id.btDrillDone).setOnClickListener(v -> finish());
    View cubeCell = findViewById(R.id.flFirstPairCube);
    cubeCell.getLayoutParams().height =
        Math.round(ScrambleStatePreview.PICTURE_PX * ScaleUtils.getScale(this));

    tvScramble = findViewById(R.id.tvScramble);
    tvScrambleLabel = findViewById(R.id.tvFirstPairScrambleLabel);
    followedScramble = new FollowedScramble(tvScramble, this::render);
    resultBlock = findViewById(R.id.llFirstPairResult);
    tvHero = findViewById(R.id.tvFirstPairHero);
    TimerFont font = Options.INSTANCE.getTimerFont(); // the timer's own digits
    font.applyTo(tvHero);
    tvHero.setTextSize(TypedValue.COMPLEX_UNIT_PX, tvHero.getTextSize() * font.getSizeScale());
    tvVerdict = findViewById(R.id.tvFirstPairVerdict);
    tvTurns = findViewById(R.id.tvFirstPairTurns);
    tvHint = findViewById(R.id.tvFirstPairHint);
    btSkip = findViewById(R.id.btFirstPairSkip);
    DrillControlLabels.apply(new Button[] {btSkip}, new int[] {R.drawable.ic_drill_skip},
        new int[] {R.string.drill_skip});
    btSkip.setOnClickListener(v -> skipRep());
    stepBar = findViewById(R.id.solveStepBar);
    stepColors = SolveStepBars.stepColors(this);
    setTitle(R.string.drill_first_pair);

    try {
      spec = DrillSpec.fromJson(getIntent().getStringExtra(EXTRA_SPEC));
    } catch (RuntimeException e) {
      spec = null;
    }
    solveType = (SolveType) getIntent().getSerializableExtra(EXTRA_SOLVE_TYPE);
    if (spec == null || spec.getType() != DrillSpec.Type.F2L_FIRST_PAIR || solveType == null) {
      showUnavailable(getString(R.string.drill_spec_unreadable));
      return;
    }
    initRecording(spec);
    bindCard();
    loadBaseline();
  }

  @Override
  protected boolean mirrorsCube() {
    return true;
  }

  /** The drill card: one group of clean reps, and best, usual and target in its three cells. */
  private void bindCard() {
    findViewById(R.id.vDrillRepStrip).setVisibility(View.GONE);
    pips = findViewById(R.id.vDrillCasePips);
    findViewById(R.id.llDrillPips).setVisibility(View.VISIBLE);
    ViewGroup.LayoutParams params = pips.getLayoutParams();
    params.width = ViewGroup.LayoutParams.WRAP_CONTENT;
    pips.setLayoutParams(params);
    TextView caption = findViewById(R.id.tvDrillPipsCaption);
    caption.setVisibility(View.VISIBLE);
    caption.setText(getString(R.string.drill_first_pair_done_after, cleanReps(), spec.getReps()));
    ((TextView) findViewById(R.id.tvDrillLiveMeanKey)).setText(R.string.drill_summary_cell_best);
    ((TextView) findViewById(R.id.tvDrillLiveRecognitionKey))
        .setText(R.string.drill_first_pair_usual);
    ((TextView) findViewById(R.id.tvDrillLiveBestKey))
        .setText(R.string.drill_targets_column_target);
    refreshCard(false);
  }

  private int cleanReps() {
    return Math.max(1, spec.getCleanReps());
  }

  /** Reads the solver's pace and usual hesitation from their latest solves, then starts. */
  private void loadBaseline() {
    App.INSTANCE.getService().getSmartcubeSolves(solveType, new DataCallback<List<SolveTime>>() {
      @Override
      public void onData(List<SolveTime> solves) {
        List<SolveTime> latest = solves == null ? Collections.<SolveTime>emptyList()
            : solves.subList(Math.max(0, solves.size() - BASELINE_SOLVES), solves.size());
        final FirstPairHesitation.Baseline read = FirstPairHesitation.fromSolves(latest);
        runOnUiThread(() -> {
          if (isFinishing()) {
            return;
          }
          if (read == null) {
            showUnavailable(getString(R.string.drill_first_pair_no_solves,
                FirstPairHesitation.MIN_SOLVES));
            return;
          }
          baseline = read;
          refreshCard(false);
          startWhenCubeConnected();
        });
      }
    });
  }

  @Override
  protected void startDrill() {
    deal(0);
  }

  @Override
  protected void onCaseVisible() {
  }

  @Override
  protected boolean isDrillRunning() {
    return spec != null && !finished;
  }

  @Override
  protected boolean hasSolvedRep() {
    return !results.isEmpty();
  }

  /**
   * Draws a random-state target off the UI thread, then aims a follower at it from where the cube
   * is when it lands. A target already holding a first pair is a rep of nothing, so it is redrawn.
   */
  private void deal(final int attempt) {
    phase = Phase.SCRAMBLING;
    follower = null;
    final int seq = ++dealSeq;
    render();
    new Thread(() -> {
      final String[] drawn = ScramblerService.INSTANCE.getScramble(CubeType.THREE_BY_THREE, null);
      runOnUiThread(() -> {
        if (seq != dealSeq || finished || isFinishing()) {
          return;
        }
        CubeState state = SmartCubeManager.INSTANCE.getCurrentState();
        CubieCube target = drawn == null ? null : scrambled(drawn);
        if (target == null) {
          showSummary(); // nothing to deal ends the drill where it stands
          return;
        }
        if (state == null) { // the cube has not reported yet, or is away: try again shortly
          tvScramble.postDelayed(() -> {
            if (seq == dealSeq && !finished) {
              deal(attempt);
            }
          }, 500);
          return;
        }
        if (FirstPairHesitation.firstPairIn(target.toFaceCube()) && attempt < MAX_DEAL_ATTEMPTS) {
          deal(attempt + 1);
          return;
        }
        scramble = String.join(" ", drawn);
        follower = new TargetScrambleFollower(state.getFacelets(), target);
        afterFollow(true);
      });
    }).start();
  }

  /** Finds the follower a path on a background thread whenever it wants one. */
  private void askPath() {
    final TargetScrambleFollower asking = follower;
    final CubieCube from = asking.getPathFrom();
    if (from == pathAskedFrom) {
      return;
    }
    pathAskedFrom = from;
    final int seq = dealSeq;
    new Thread(() -> {
      final String[] path = CubePath.between(from, asking.getTarget());
      runOnUiThread(() -> {
        if (seq != dealSeq || asking != follower || finished) {
          return;
        }
        if (asking.setPath(from, path)) {
          afterFollow(true);
        }
      });
    }).start();
  }

  /** What a move or a state did to the follow: a path wanted, the scramble done, or a redraw. */
  private void afterFollow(boolean changed) {
    if (follower.isComplete()) {
      startInspection();
      return;
    }
    if (follower.needsPath()) {
      askPath();
    }
    if (changed) {
      render();
    }
  }

  private void startInspection() {
    phase = Phase.INSPECTING;
    inspectionFromMs = System.currentTimeMillis();
    rep = new FirstPairRep(follower.getFacelets());
    render();
  }

  @Override
  public void onMove(CubeMove move) {
    if (!cubeReady || finished || spec == null) {
      return;
    }
    switch (phase) {
      case SCRAMBLING:
        if (follower != null) {
          afterFollow(follower.onMove(move));
        }
        break;
      case INSPECTING:
        inspectionMs = System.currentTimeMillis() - inspectionFromMs;
        phase = Phase.TURNING;
        render();
        // fall through: the first turn is the rep's first move
      case TURNING:
        if (rep.onMove(move)) {
          endRep();
        }
        break;
      default:
        break;
    }
  }

  /** Turns made while the cube was away are lost, so the rep under way is void: deal again. */
  @Override
  protected void onCubeBack() {
    if (phase == Phase.INSPECTING || phase == Phase.TURNING) {
      deal(0);
    }
  }

  @Override
  public void onState(CubeState state) {
    if (phase == Phase.SCRAMBLING && follower != null && !finished) {
      afterFollow(follower.onState(state));
    }
  }

  private void endRep() {
    updateHeadingBetweenReps();
    long pace = baseline.getTurnMs();
    long hesitation = rep.hesitationMs(pace);
    boolean clean = hesitation < baseline.getTargetMs();
    if (recorder != null) {
      recorder.recordFirstPair(scramble, rep.getMoves(), rep.getStartMs(), inspectionMs,
          rep.getDurationMs(), rep.getCrossMs(), hesitation);
    }
    results.add(new Result(hesitation, clean));
    countAttempt(false);
    if (clean) {
      cleanCount++;
    }
    showResult(rep, hesitation, clean);
    refreshCard(true);
    if (cleanCount >= cleanReps() || results.size() >= spec.getReps()) {
      showSummary();
      return;
    }
    deal(0); // the next scramble goes up under the result, from where the cube now is
  }

  /** A botched rep given up: it spends the rep, unscored, and the next scramble goes up. */
  private void skipRep() {
    if (phase != Phase.TURNING || finished) {
      return;
    }
    updateHeadingBetweenReps();
    if (recorder != null) {
      recorder.recordFirstPairSkipped(scramble, rep.getMoves(), rep.getStartMs(), inspectionMs);
    }
    results.add(new Result(-1, false));
    countAttempt(false);
    showSkipped();
    refreshCard(true);
    if (results.size() >= spec.getReps()) {
      showSummary();
      return;
    }
    deal(0);
  }

  private void showSkipped() {
    tvHero.setText(getText(R.string.drill_rep_skipped));
    tvHero.setTextColor(ContextCompat.getColor(this, R.color.gray600));
    tvVerdict.setText("");
    stepBar.setSteps(steps(1, 1), stepNames(), 0);
    tvTurns.setVisibility(View.INVISIBLE);
  }

  /** The scramble while it is followed, nothing while the rep is inspected and turned. */
  private void render() {
    if (finished) {
      return;
    }
    boolean scrambling = phase == Phase.SCRAMBLING || phase == Phase.LOADING;
    tvScramble.setVisibility(scrambling ? View.VISIBLE : View.GONE);
    tvScrambleLabel.setVisibility(scrambling ? View.VISIBLE : View.GONE);
    tvScrambleLabel.setText(results.isEmpty() ? R.string.drill_first_pair_scramble
        : R.string.drill_first_pair_next_scramble);
    if (scrambling) {
      if (follower == null || follower.needsPath()) {
        followedScramble.showText(R.string.drill_first_pair_finding);
      } else {
        followedScramble.show(follower.getScramble(), follower, CubeType.THREE_BY_THREE,
            getResources().getConfiguration().orientation);
      }
    }
    if (phase == Phase.INSPECTING || phase == Phase.TURNING) {
      showInspection();
    }
    resultBlock.setVisibility(!scrambling || !results.isEmpty() ? View.VISIBLE : View.GONE);
    if (phase == Phase.INSPECTING) {
      tvHint.setText(getString(R.string.drill_first_pair_take_time,
          secondsText(baseline.getTargetMs())));
    } else {
      tvHint.setText(scrambling && results.isEmpty() ? getText(R.string.drill_first_pair_anywhere)
          : "");
    }
    btSkip.setVisibility(phase == Phase.TURNING ? View.VISIBLE : View.GONE);
    setRepNumber(Math.min(results.size() + 1, spec.getReps()));
  }

  /** Nothing timed yet: a grey nought and the two steps still to come. */
  private void showInspection() {
    tvHero.setText(seconds(0, false));
    tvHero.setTextColor(ContextCompat.getColor(this, R.color.gray600));
    tvVerdict.setText(getText(R.string.drill_first_pair_plan));
    stepBar.setSteps(steps(1, 1), stepNames(), 0);
    tvTurns.setVisibility(View.INVISIBLE);
  }

  private void showResult(FirstPairRep done, long hesitation, boolean clean) {
    // against the target, not the usual: a negative figure is always a clean rep
    long delta = hesitation - baseline.getTargetMs();
    int colour = ContextCompat.getColor(this, clean ? R.color.green_soft : R.color.warning);
    tvHero.setText(seconds(clean ? Math.min(delta, -100) : Math.max(delta, 100), true));
    tvHero.setTextColor(colour);

    SpannableStringBuilder verdict = new SpannableStringBuilder(getString(clean
        ? R.string.drill_first_pair_under : R.string.drill_first_pair_over));
    verdict.setSpan(new ForegroundColorSpan(colour), 0, verdict.length(),
        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    verdict.append(" · ").append(getString(R.string.drill_first_pair_not_turning,
        secondsText(hesitation)));
    tvVerdict.setText(verdict);

    long crossMs = done.getCrossMs();
    List<long[]> pauses = done.pauses(baseline.getTurnMs());
    stepBar.setSteps(steps(crossMs, done.getDurationMs() - crossMs), stepNames(), 2, pauses);

    int crossMoves = done.getCrossMoves();
    tvTurns.setVisibility(View.VISIBLE);
    tvTurns.setText(getString(R.string.drill_first_pair_turns, done.getMoveCount(), crossMoves,
        done.getMoveCount() - crossMoves));
  }

  private List<SolveStep> steps(long crossMs, long pairMs) {
    List<SolveStep> steps = new ArrayList<SolveStep>();
    steps.add(new SolveStep(0, "cross", 0, Math.max(1, crossMs),
        Collections.<SolveStep>emptyList()));
    steps.add(new SolveStep(1, "f2l", 0, Math.max(1, pairMs), Collections.<SolveStep>emptyList()));
    return steps;
  }

  private String[] stepNames() {
    return new String[] {getString(R.string.drill_first_pair_cross),
        getString(R.string.drill_first_pair)};
  }

  /** Best, usual and target, and the group of clean reps ringed for the rep just finished. */
  private void refreshCard(boolean ringLast) {
    long best = best();
    ((TextView) findViewById(R.id.tvDrillLiveMean)).setText(best < 0
        ? getString(R.string.drill_case_no_time) : plainSeconds(best));
    ((TextView) findViewById(R.id.tvDrillLiveRecognition)).setText(baseline == null
        ? getString(R.string.drill_case_no_time) : plainSeconds(baseline.getHesitationMs()));
    ((TextView) findViewById(R.id.tvDrillLiveBest)).setText(baseline == null
        ? getString(R.string.drill_case_no_time) : plainSeconds(baseline.getTargetMs()));
    boolean won = !results.isEmpty() && results.get(results.size() - 1).clean;
    pips.showOne(cleanCount, cleanReps(), ringLast && !results.isEmpty(), won);
    setRepNumber(Math.min(results.size() + 1, spec.getReps()));
  }

  @Override
  protected void showSummary() {
    if (finished) {
      return;
    }
    finished = true;
    showSummaryFor(stepColors[1]);
    setSummaryEyebrow(finishedAfter(results.size()));
    setSummaryHero(String.valueOf(cleanCount), getString(R.string.drill_summary_cell_of,
        results.size()), getString(R.string.drill_first_pair_clean_unit));
    if (baseline != null) {
      setSummaryNote(getString(R.string.drill_first_pair_summary_note,
          secondsText(baseline.getHesitationMs())));
    }
    findViewById(R.id.llDrillSummarySplit).setVisibility(View.GONE);
    long best = best();
    setSummaryCell(0, getString(R.string.drill_summary_cell_best),
        best < 0 ? getString(R.string.drill_case_no_time) : secondsText(best), null);
    setSummaryCell(1, getString(R.string.drill_targets_column_target),
        baseline == null ? getString(R.string.drill_case_no_time)
            : secondsText(baseline.getTargetMs()), null);
  }

  private long best() {
    long best = -1;
    for (Result result : results) {
      if (!result.skipped() && (best < 0 || result.hesitationMs < best)) {
        best = result.hesitationMs;
      }
    }
    return best;
  }

  /** The hero's figure, signed for a result, with a small "s". */
  private CharSequence seconds(long ms, boolean signed) {
    String figure = String.format(Locale.getDefault(), signed ? "%+.1f" : "%.1f", ms / 1000.0)
        .replace('-', '−');
    SpannableStringBuilder text = new SpannableStringBuilder(figure);
    int at = text.length();
    text.append("s");
    text.setSpan(new RelativeSizeSpan(0.45f), at, text.length(),
        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    return text;
  }

  private static String secondsText(long ms) {
    return String.format(Locale.getDefault(), "%.1f s", ms / 1000.0);
  }

  private static String plainSeconds(long ms) {
    return String.format(Locale.getDefault(), "%.1f", ms / 1000.0);
  }

  /** The state a scramble of face turns leaves a solved cube in. */
  private static CubieCube scrambled(String[] moves) {
    CubieCube cube = new CubieCube();
    for (String move : moves) {
      if (move.isEmpty() || "URFDLB".indexOf(move.charAt(0)) < 0) {
        return null;
      }
      Face face = Face.valueOf(move.substring(0, 1));
      boolean half = move.length() > 1 && move.charAt(1) == '2';
      for (int i = 0; i < (half ? 2 : 1); i++) {
        cube.applyMove(face, !half && move.endsWith("'"));
      }
    }
    return cube;
  }
}
