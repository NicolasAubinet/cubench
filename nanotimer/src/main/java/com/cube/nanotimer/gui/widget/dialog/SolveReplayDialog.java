package com.cube.nanotimer.gui.widget.dialog;

import android.app.AlertDialog;
import android.app.Dialog;
import android.content.pm.ApplicationInfo;
import android.content.res.Configuration;
import android.graphics.Color;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.util.Log;
import android.view.ViewGroup;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.content.res.TypedArray;
import android.widget.ImageButton;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.core.content.ContextCompat;
import androidx.webkit.WebViewAssetLoader;
import androidx.webkit.WebViewClientCompat;

import com.cube.nanotimer.App;
import com.cube.nanotimer.Options;
import com.cube.nanotimer.R;
import com.cube.nanotimer.cube.GyroTrackFormat;
import com.cube.nanotimer.cube.SolveMovesFormat;
import com.cube.nanotimer.cube.SolveSolution;
import com.cube.nanotimer.cube.SolveTranscript;
import com.cube.nanotimer.gui.widget.NanoTimerDialogFragment;
import com.cube.nanotimer.services.db.DataCallback;
import com.cube.nanotimer.smartcube.model.CubeOrientation;
import com.cube.nanotimer.smartcube.model.CubeRotation;
import com.cube.nanotimer.util.FormatterService;
import com.cube.nanotimer.util.helper.Utils;
import com.cube.nanotimer.util.view.BreakdownLabels;
import com.cube.nanotimer.util.view.ReplayMovesStrip;
import com.cube.nanotimer.util.view.SolveStepBarView;
import com.cube.nanotimer.util.view.SolveStepBars;
import com.cube.nanotimer.util.view.ViewSegments;
import com.cube.nanotimer.vo.CubeMethod;
import com.cube.nanotimer.vo.SolveStep;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

/**
 * Plays a recorded smart-cube solve back on a 3D cube: the scramble as the starting state, then the
 * solve's own moves at the millisecond offsets they were made at.
 *
 * <p>Hosts a transparent WebView rendering through the vendored cubing.js bundle (see
 * {@code assets/scramble/replay.html}), served through {@link WebViewAssetLoader} from the secure
 * {@code https://appassets.androidplatform.net/} origin — the same arrangement as
 * {@link ScrambleViewDialog}, sharing the same {@code bundle.js}.</p>
 *
 * <p>The moves are the solver-frame stream ({@link SolveSolution#timedSolution}), so slices read as
 * {@code M/E/S} and the solver's own rotations turn the cube on screen. Playback is timed from the
 * stored offsets rather than a constant tempo: the pauses in a solve are the part worth watching.</p>
 *
 * <p>A blind solve is the exception: it plays {@link SolveSolution#timedBlindSolution}, held in its
 * grip from the first frame and never rotated. Only the gyro track, when shown, moves it.</p>
 *
 * <p>With the gyro track shown, any solve plays {@link #rawMoves} instead: the faces the cube
 * reported, in its own frame, under the physical pose. Taking the reconstruction's frame back out
 * of the pose was right on a paused frame but shook in playback, since the player draws its pieces
 * a few frames after the pose is set and every rotation came out of step.</p>
 *
 * <p>The reconstruction is followed move by move ({@link ReplayMovesStrip}), read
 * the way the solve sheet's breakdown reads it ({@link Transcript}). It goes by the solve's clock
 * rather than by counting moves, so it keeps step whichever stream the cube is playing.</p>
 */
public class SolveReplayDialog extends NanoTimerDialogFragment {

  private static final String ARG_PUZZLE = "puzzle";
  private static final String ARG_SCRAMBLE = "scramble";
  private static final String ARG_MOVES = "moves";
  private static final String ARG_TIMED_MS = "timedMs";
  private static final String ARG_STEPS = "steps";
  private static final String ARG_SOLVE_ID = "solveId";
  private static final String ARG_BLIND = "blind";
  private static final String ARG_PAUSES = "pauses";
  private static final String ARG_TRANSCRIPT = "transcript";

  private static final String BASE_URL =
      "https://appassets.androidplatform.net/assets/scramble/replay.html";

  // Drop the spinner anyway if the JS "ready" signal never arrives, so it can't spin forever.
  private static final long READY_TIMEOUT_MS = 6000;

  // A beat on the scrambled cube before it starts turning: opening straight into the first moves
  // gives no chance to take in the state they are being made from.
  private static final long LEAD_IN_MS = 800;

  // Shown side by side, slowest first, so any of them is one tap away. These double as JS number
  // literals, so the segment and ntReplaySpeed() can never disagree.
  private static final String[] SPEEDS = {"0.25", "0.5", "1", "2"};
  private static final int[] SPEED_IDS = {
      R.id.buReplaySpeed0, R.id.buReplaySpeed1, R.id.buReplaySpeed2, R.id.buReplaySpeed3};
  // A replay opens at the speed it happened.
  private static final int DEFAULT_SPEED = 2;

  private WebView webView;
  private ProgressBar progressBar;
  private ImageButton playButton;
  private TextView positionLabel;
  private TextView heroTime;
  private final TextView[] speedSegments = new TextView[SPEEDS.length];
  private TextView gyroChip;
  private ReplayMovesStrip strip;
  private View controlsRow;
  private TextView fallbackView;
  private String fallbackText;

  private SolveStepBarView bar;
  private long solveMs;     // what the replay must read as, floors or not
  private long startOffsetMs; // where the first turn sits in the solve: the bar draws the whole of
                              // it, but a replay starts here (on a blind solve, past the memo)
  private long barTotalMs;
  private String totalText; // invariant for the dialog: formatted once, not on every state update
  private boolean playing;
  private boolean transportPainted;
  private int speedIndex = DEFAULT_SPEED;
  private boolean gyroShown; // remembered across replays, see Options.isReplayShowGyro
  private boolean pageReady;  // the page has defined its functions; before that, evaluate() is lost
  private String pendingGyroJs; // the track, waiting for the page if it got here first
  private CubeRotation openingGrip; // stands in for a track's missing reference

  private final Runnable hideProgressRunnable = new Runnable() {
    @Override
    public void run() {
      hideProgress();
    }
  };

  private final Runnable autoPlayRunnable = new Runnable() {
    @Override
    public void run() {
      evaluate("window.ntReplayPlay();");
    }
  };

  /**
   * @param puzzleId the cubing.js puzzle id for the player ({@code ScrambleViewNotation.getPuzzleId}),
   *                 which is NOT the {@code getRenderKey} diagram id.
   * @param scramble  the solve's scramble, in cubing.js notation, or {@code null} if it cannot be
   *                  rendered (then only the text fallback is shown).
   * @param moves     the solve's stored move stream ({@code SolveTime.getSmartcubeMoves()}).
   * @param timedMs   what the clock actually measured, penalties removed — the replay reads as
   *                  this so it agrees with the time above it. 0 when there is none (a DNF), and
   *                  then the moves' own span stands in.
   * @param steps     the solve's steps, drawn as the scrubber; null or empty for no scrubber.
   * @param pauses    the stops inside the first step, paled on the scrubber; null for none.
   * @param solveId   the solve's id, which the gyro track is fetched by. The track is not carried
   *                  in with the solve: it is kilobytes, and only a replay ever wants it.
   * @param blind     whether the solve type is blind, which plays the cube without any rotation.
   * @param transcript what the breakdown was read with, for the moves strip; null for none.
   */
  public static SolveReplayDialog newInstance(String puzzleId, String scramble, String moves,
      long timedMs, ArrayList<SolveStep> steps, ArrayList<long[]> pauses, int solveId,
      boolean blind, Transcript transcript) {
    SolveReplayDialog frag = new SolveReplayDialog();
    Bundle args = new Bundle();
    args.putString(ARG_PUZZLE, puzzleId);
    args.putString(ARG_SCRAMBLE, scramble);
    args.putString(ARG_MOVES, moves);
    args.putLong(ARG_TIMED_MS, timedMs);
    args.putSerializable(ARG_STEPS, steps);
    args.putSerializable(ARG_PAUSES, pauses);
    args.putInt(ARG_SOLVE_ID, solveId);
    args.putBoolean(ARG_BLIND, blind);
    args.putSerializable(ARG_TRANSCRIPT, transcript);
    frag.setArguments(args);
    return frag;
  }

  @Override
  @SuppressWarnings("unchecked")
  public Dialog onCreateDialog(Bundle savedInstanceState) {
    String scramble = getArguments().getString(ARG_SCRAMBLE);
    final String puzzleId = getArguments().getString(ARG_PUZZLE);

    View view = LayoutInflater.from(getActivity()).inflate(R.layout.solvereplay_dialog, null);
    view.findViewById(R.id.buReplayClose).setOnClickListener(v -> dismiss());
    webView = view.findViewById(R.id.wvReplay);
    progressBar = view.findViewById(R.id.pbReplay);
    playButton = view.findViewById(R.id.buReplayPlay);
    positionLabel = view.findViewById(R.id.tvReplayPosition);
    heroTime = view.findViewById(R.id.tvReplayHeroTime);
    for (int i = 0; i < SPEEDS.length; i++) {
      speedSegments[i] = view.findViewById(SPEED_IDS[i]);
    }
    gyroChip = view.findViewById(R.id.tvDrillGyro);
    strip = view.findViewById(R.id.replayStrip);
    controlsRow = view.findViewById(R.id.replayControls);
    fallbackView = view.findViewById(R.id.tvReplayFallback);
    bar = view.findViewById(R.id.replayBar);
    fallbackText = getString(R.string.solve_replay_unavailable);

    String stored = getArguments().getString(ARG_MOVES);
    String rawScramble = scramble; // the raw moves start from it as it is, grip and all
    List<SolveMovesFormat.Move> moves;
    List<SolveSolution.FrameAt> frames;
    if (getArguments().getBoolean(ARG_BLIND)) {
      frames = new ArrayList<SolveSolution.FrameAt>();
      moves = SolveSolution.timedBlindSolution(stored,
          (ArrayList<SolveStep>) getArguments().getSerializable(ARG_STEPS), frames);
      // The grip leads at 0: part of the starting state, not a turn to animate.
      if (!moves.isEmpty() && SolveMovesFormat.isRotation(moves.get(0).getNotation())) {
        String grip = moves.remove(0).getNotation();
        scramble = scramble == null || scramble.isEmpty() ? scramble : scramble + " " + grip;
      }
    } else {
      moves = SolveSolution.timedSolution(stored);
      frames = SolveSolution.framesOf(stored);
    }
    openingGrip = openingGrip(moves, frames);
    // Seeded here so the label reads sensibly even if the page never signals ready; the page owns
    // the timeline and overrides it in onReady. Measured from the first turn, as the page does —
    // a blind solve's memorisation is not part of what gets replayed.
    startOffsetMs = moves.isEmpty() ? 0 : moves.get(0).getOffsetMs();
    solveMs = coveredMs(moves, getArguments().getLong(ARG_TIMED_MS));
    totalText = FormatterService.INSTANCE.formatSolveTime(solveMs);
    heroTime.setText(totalText); // the header, and it stands whether or not the cube can be drawn
    // Reserve the widest reading so the controls stay put as the timer ticks.
    positionLabel.setMinWidth((int) Math.ceil(positionLabel.getPaint().measureText(totalText)));

    if (scramble == null || scramble.isEmpty() || moves.isEmpty()
        || !setupWebView(puzzleId, scramble, moves, rawScramble, rawMoves(stored))) {
      showFallback();
    } else {
      setUpControls();
    }

    return new AlertDialog.Builder(getActivity(), R.style.NanoTimerDialogTheme)
        .setView(view)
        .create();
  }

  /**
   * How long the replay covers. The timer runs a little wider than the turning — it stops when the
   * cube reads solved, not on the last turn — so the moves' own span comes up short of the time on
   * screen, which reads as the wrong solve. The measured time is used where it is credible, less
   * whatever ran before the first turn: nothing before that is replayed, which on a blind solve is
   * the whole memorisation.
   */
  static long coveredMs(List<SolveMovesFormat.Move> moves, long timedMs) {
    if (moves.isEmpty()) {
      return 0;
    }
    long first = moves.get(0).getOffsetMs();
    long last = moves.get(moves.size() - 1).getOffsetMs();
    return timedMs > last ? timedMs - first : last - first;
  }

  /** The bar draws the whole solve; the replay only covers what follows the first turn. */
  @SuppressWarnings("unchecked")
  private void setUpBar() {
    ArrayList<SolveStep> steps = (ArrayList<SolveStep>) getArguments().getSerializable(ARG_STEPS);
    if (steps == null || steps.isEmpty()) {
      return;
    }
    barTotalMs = 0;
    for (SolveStep step : steps) {
      barTotalMs += step.getTotalMs();
    }
    if (barTotalMs <= 0) {
      return;
    }
    TypedArray palette = getResources().obtainTypedArray(R.array.solve_step_colors);
    int[] colors = new int[palette.length()];
    for (int i = 0; i < colors.length; i++) {
      colors[i] = palette.getColor(i, 0);
    }
    palette.recycle();

    bar.setSteps(steps, colors);
    ArrayList<long[]> pauses = (ArrayList<long[]>) getArguments().getSerializable(ARG_PAUSES);
    if (pauses != null) {
      bar.setPaledPauses(pauses);
    }
    bar.setVisibility(View.VISIBLE);
    bar.setOnSeekListener(new SolveStepBarView.OnSeekListener() {
      @Override
      public void onSeek(float fraction) {
        if (webView == null) {
          return;
        }
        // The bar is in the solve's own time; the replay clock starts at the first turn.
        long into = Math.max(0, Math.round(fraction * barTotalMs) - startOffsetMs);
        webView.removeCallbacks(autoPlayRunnable); // a deliberate jump beats the pending auto-start
        evaluate("window.ntReplaySeek(" + Math.min(into, solveMs) + ");");
      }
    });
    updateBar(0);
  }

  /**
   * The reconstruction, line by line as the breakdown has it: each part of a step
   * that has parts, each step otherwise, named and coloured the same way.
   */
  @SuppressWarnings("unchecked")
  private void setUpStrip() {
    ArrayList<SolveStep> steps = (ArrayList<SolveStep>) getArguments().getSerializable(ARG_STEPS);
    Transcript transcript = (Transcript) getArguments().getSerializable(ARG_TRANSCRIPT);
    if (steps == null || steps.isEmpty() || transcript == null) {
      return;
    }
    List<SolveTranscript.Line> lines = SolveTranscript.of(
        SolveSolution.from(transcript.moves, steps, transcript.method), steps, transcript.usual);
    if (lines.isEmpty()) {
      return;
    }
    TypedArray palette = getResources().obtainTypedArray(R.array.solve_step_colors);
    int[] colors = new int[palette.length()];
    for (int i = 0; i < colors.length; i++) {
      colors[i] = palette.getColor(i, 0);
    }
    palette.recycle();
    int[] slots = SolveStepBars.colorSlots(steps);
    int[][] positions = Utils.getSmartCubeSubStepPositions(steps);
    int tailColor = ContextCompat.getColor(getActivity(), R.color.gray600);
    List<CharSequence> labels = new ArrayList<CharSequence>();
    int[] dots = new int[lines.size()];
    for (int i = 0; i < lines.size(); i++) {
      SolveTranscript.Line line = lines.get(i);
      int index = line.getStepIndex();
      SolveStep step = steps.get(index);
      labels.add(lineLabel(step, index, line.getPartIndex(), positions, transcript.userSteps));
      dots[i] = Utils.isTailSegment(step.getName()) ? tailColor : colors[slots[index] % colors.length];
    }
    strip.setLines(lines, labels, dots);
    strip.setVisibility(View.VISIBLE);
    updateStrip(0);
  }

  /** A part by its own name and slot colours; a whole step by its name, and its case if it has one. */
  private CharSequence lineLabel(SolveStep step, int index, int part, int[][] positions,
      String[] userSteps) {
    if (part >= 0) {
      String code = step.getSubSteps().get(part).getName();
      return BreakdownLabels.withSlotColors(getActivity(), code,
          Utils.toSmartCubeStepLocalizedName(getActivity(), code, positions[index][part]));
    }
    String name = BreakdownLabels.stepName(getActivity(), step, index, userSteps);
    if (userSteps != null || !step.getSubSteps().isEmpty()) {
      return name;
    }
    String stoppedIn = Utils.toSmartCubeStoppedInCode(step);
    String caseName = Utils.toSmartCubeShortCaseName(getActivity(),
        stoppedIn != null ? stoppedIn : step.getName());
    return caseName == null ? name : name + " " + caseName;
  }

  private void updateStrip(long positionMs) {
    if (strip != null && strip.getVisibility() == View.VISIBLE) {
      // The page's clock starts at the first turn, and reads 0 until that turn has landed.
      strip.setPosition(positionMs > 0 ? startOffsetMs + positionMs : startOffsetMs - 1);
    }
  }

  private void updateBar(long positionMs) {
    if (bar != null && barTotalMs > 0) {
      bar.setPlayhead((startOffsetMs + positionMs) / (float) barTotalMs);
    }
  }

  private void setUpControls() {
    setUpBar();
    setUpStrip();
    gyroShown = Options.INSTANCE.isReplayShowGyro();
    updateTransport(false);
    updateSpeed();
    playButton.setOnClickListener(new View.OnClickListener() {
      @Override
      public void onClick(View v) {
        webView.removeCallbacks(autoPlayRunnable); // the user's choice beats the pending auto-start
        evaluate(playing ? "window.ntReplayPause();" : "window.ntReplayPlay();");
      }
    });
    for (int i = 0; i < speedSegments.length; i++) {
      final int index = i;
      speedSegments[i].setOnClickListener(new View.OnClickListener() {
        @Override
        public void onClick(View v) {
          if (index == speedIndex) {
            return;
          }
          speedIndex = index;
          evaluate("window.ntReplaySpeed(" + SPEEDS[speedIndex] + ");");
          updateSpeed();
        }
      });
    }
    gyroChip.setContentDescription(getString(R.string.replay_gyro_summary));
    gyroChip.setOnClickListener(new View.OnClickListener() {
      @Override
      public void onClick(View v) {
        gyroShown = !gyroShown;
        Options.INSTANCE.setReplayShowGyro(gyroShown); // the next replay opens the way this one left it
        evaluate("window.ntReplayGyroShow(" + gyroShown + ");");
        updateGyro();
      }
    });
    loadGyroTrack();
  }

  /**
   * Fetches the solve's gyro track and hands it over, revealing the toggle if there is one. Async
   * and entirely optional: a solve without a track (recorded before it was kept, or on a cube with
   * no gyro) simply never shows the control, and everything else about the replay is unaffected.
   */
  private void loadGyroTrack() {
    final int solveId = getArguments().getInt(ARG_SOLVE_ID);
    if (solveId <= 0) {
      return;
    }
    App.INSTANCE.getService().getGyroTrack(solveId, new DataCallback<String>() {
      @Override
      public void onData(final String track) {
        final WebView view = webView; // read once: this is the DB thread, onDestroyView nulls it
        if (view == null) {
          return;
        }
        view.post(new Runnable() {
          @Override
          public void run() {
            showGyroTrack(track);
          }
        });
      }
    });
  }

  private void showGyroTrack(String track) {
    if (webView == null || gyroChip == null) {
      return; // the dialog went away while the track was being read
    }
    // The physical pose: shown, it goes with the raw moves, which make no rotation of their own.
    List<GyroTrackFormat.Keyframe> poses = GyroTrackFormat.replayPosesOf(track, openingGrip);
    if (poses.isEmpty()) {
      return;
    }
    JSONArray arr = new JSONArray();
    try {
      for (GyroTrackFormat.Keyframe pose : poses) {
        CubeOrientation q = pose.getOrientation();
        JSONObject o = new JSONObject();
        o.put("t", pose.getOffsetMs() - startOffsetMs); // the page dates everything from the first turn
        o.put("q", new JSONArray(new double[] {q.getW(), q.getX(), q.getY(), q.getZ()}));
        arr.put(o);
      }
    } catch (JSONException e) {
      return; // the replay stands without it
    }
    // The database beats the page: a track read in a few milliseconds would otherwise be handed to
    // a page that has not defined ntReplayGyro yet, and evaluate() drops it without a word. Held
    // until onReady, which is the only moment the page is known to be listening.
    pendingGyroJs = "window.ntReplayGyro(" + arr + ");";
    sendGyroTrack();
  }

  private void sendGyroTrack() {
    if (!pageReady || pendingGyroJs == null || gyroChip == null) {
      return;
    }
    evaluate(pendingGyroJs);
    pendingGyroJs = null;
    evaluate("window.ntReplayGyroShow(" + gyroShown + ");"); // the page starts square; keep it in step
    gyroChip.setVisibility(View.VISIBLE);
    updateGyro();
  }

  private boolean setupWebView(final String puzzleId, final String scramble,
      final List<SolveMovesFormat.Move> moves, final String rawScramble,
      final List<SolveMovesFormat.Move> rawMoves) {
    try {
      final WebViewAssetLoader assetLoader = new WebViewAssetLoader.Builder()
          .addPathHandler("/assets/", new WebViewAssetLoader.AssetsPathHandler(getActivity()))
          .build();

      WebSettings settings = webView.getSettings();
      settings.setJavaScriptEnabled(true);
      webView.setBackgroundColor(Color.TRANSPARENT);

      webView.addJavascriptInterface(new Bridge(), "NTBridge");
      if (isDebuggable()) {
        // The page's own console, in logcat. The replay is the one screen whose faults are all on
        // the JS side, and it has no other way of saying so.
        WebView.setWebContentsDebuggingEnabled(true);
        webView.setWebChromeClient(new WebChromeClient() {
          @Override
          public boolean onConsoleMessage(android.webkit.ConsoleMessage message) {
            Log.d("SolveReplay", message.message() + " (line " + message.lineNumber() + ")");
            return true;
          }
        });
      }

      webView.setWebViewClient(new WebViewClientCompat() {
        @Override
        public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest request) {
          return assetLoader.shouldInterceptRequest(request.getUrl());
        }

        @Override
        public void onPageFinished(WebView v, String url) {
          load(puzzleId, scramble, moves, rawScramble, rawMoves);
          v.postDelayed(hideProgressRunnable, READY_TIMEOUT_MS);
        }

        @Override
        public void onReceivedError(WebView v, WebResourceRequest request,
            androidx.webkit.WebResourceErrorCompat error) {
          if (request.isForMainFrame()) {
            showFallback();
          }
        }
      });

      webView.loadUrl(BASE_URL);
      return true;
    } catch (Throwable t) {
      return false; // e.g. no WebView implementation installed on this device
    }
  }

  /** The frame the reconstruction has the cube in at the first turn: the grip it was picked up in. */
  public static CubeRotation openingGrip(List<SolveMovesFormat.Move> moves,
      List<SolveSolution.FrameAt> frames) {
    long firstMs = moves.isEmpty() ? 0 : moves.get(0).getOffsetMs();
    CubeRotation grip = CubeRotation.byNotation("");
    for (SolveSolution.FrameAt frame : frames) {
      if (frame.getOffsetMs() > firstMs) {
        break;
      }
      grip = frame.getFrame();
    }
    return grip;
  }

  /**
   * The solve as the cube reported it: its own frame, every rotation left out. Played while the
   * gyro track is shown, which then carries all of the turning in hand, so nothing has to be taken
   * back out of the pose.
   */
  public static List<SolveMovesFormat.Move> rawMoves(String stored) {
    List<SolveMovesFormat.Move> raw = new ArrayList<SolveMovesFormat.Move>();
    for (SolveMovesFormat.Move move : SolveMovesFormat.parse(stored)) {
      if (!SolveMovesFormat.isRotation(move.getNotation())) {
        raw.add(move);
      }
    }
    return raw;
  }

  /** The whole Java-&gt;JS handover: the starting state, then the moves with their offsets. */
  private void load(String puzzleId, String scramble, List<SolveMovesFormat.Move> moves,
      String rawScramble, List<SolveMovesFormat.Move> rawMoves) {
    JSONArray arr;
    JSONArray raw;
    try {
      arr = toJson(moves);
      raw = toJson(rawMoves);
    } catch (JSONException e) {
      return; // nothing sane to play; the spinner times out and the cube stays at the scramble
    }
    // The turn time the step bar draws with, so the cube turns where the bar is solid.
    evaluate("window.ntReplayLoad(" + JSONObject.quote(puzzleId) + "," + JSONObject.quote(scramble)
        + "," + arr + "," + solveMs + "," + SolveSolution.turnMsOf(moves) + ","
        + JSONObject.quote(rawScramble) + "," + raw + ");");
  }

  private static JSONArray toJson(List<SolveMovesFormat.Move> moves) throws JSONException {
    JSONArray arr = new JSONArray();
    for (SolveMovesFormat.Move move : moves) {
      JSONObject o = new JSONObject();
      o.put("m", move.getNotation());
      o.put("t", move.getOffsetMs());
      arr.put(o);
    }
    return arr;
  }

  /** BuildConfig is not generated for this module, and the manifest flag says the same thing. */
  private boolean isDebuggable() {
    return (getActivity().getApplicationInfo().flags & ApplicationInfo.FLAG_DEBUGGABLE) != 0;
  }

  private void evaluate(String js) {
    if (webView != null) {
      webView.evaluateJavascript(js, null);
    }
  }

  private void updatePosition(long ms) {
    if (positionLabel != null) {
      positionLabel.setText(FormatterService.INSTANCE.formatSolveTime(ms));
    }
  }

  /** Only on a change: {@code setImageResource} reloads the drawable even when the id is the same. */
  private void updateTransport(boolean isPlaying) {
    if (playButton == null || (transportPainted && playing == isPlaying)) {
      return;
    }
    transportPainted = true;
    playing = isPlaying;
    playButton.setImageResource(playing ? R.drawable.ic_replay_pause : R.drawable.ic_replay_play);
    playButton.setContentDescription(getString(playing ? R.string.replay_pause : R.string.replay_play));
  }

  /** The chosen speed is filled in the accent wash; the rest are left as bare container. */
  private void updateSpeed() {
    for (int i = 0; i < speedSegments.length; i++) {
      speedSegments[i].setText(getString(R.string.replay_speed, SPEEDS[i]));
      ViewSegments.style(speedSegments[i], i == speedIndex);
    }
  }

  private void updateGyro() {
    if (gyroChip != null) {
      gyroChip.setSelected(gyroShown);
    }
  }

  /**
   * What the solve sheet read its breakdown with: the stream, the method and the names of the solve
   * type's own steps (null for a method's), and each last layer case's usual spelling.
   */
  public static final class Transcript implements Serializable {

    private final String moves;
    private final CubeMethod method;
    private final String[] userSteps;
    private final HashMap<String, String> usual;

    public Transcript(String moves, CubeMethod method, String[] userSteps,
        HashMap<String, String> usual) {
      this.moves = moves;
      this.method = method;
      this.userSteps = userSteps;
      this.usual = usual;
    }
  }

  /** Called from the page thread; every method hops to the UI thread before touching a view. */
  private final class Bridge {

    @JavascriptInterface
    public void onReady() {
      post(new Runnable() {
        @Override
        public void run() {
          if (webView == null) {
            return; // the dialog went away between the page signalling and this running
          }
          webView.removeCallbacks(hideProgressRunnable);
          hideProgress();
          updatePosition(0);
          pageReady = true;
          sendGyroTrack(); // held here if the track was read before the page was up
          // A replay opened is a replay meant to be watched, but not from the very first frame.
          webView.postDelayed(autoPlayRunnable, LEAD_IN_MS);
        }
      });
    }

    @JavascriptInterface
    public void onState(final int ms, final boolean isPlaying) {
      post(new Runnable() {
        @Override
        public void run() {
          updatePosition(ms);
          updateBar(ms);
          updateStrip(ms);
          updateTransport(isPlaying);
        }
      });
    }

    private void post(Runnable r) {
      WebView view = webView; // read once: this is the JS thread, onDestroyView nulls it
      if (view != null) {
        view.post(r);
      }
    }
  }

  private void showFallback() {
    hideProgress();
    if (webView != null) {
      webView.setVisibility(View.GONE);
    }
    if (controlsRow != null) {
      controlsRow.setVisibility(View.GONE);
    }
    if (bar != null) {
      bar.setVisibility(View.GONE); // a late error leaves it seekable over a dead page otherwise
    }
    if (strip != null) {
      strip.setVisibility(View.GONE);
    }
    if (fallbackView == null) {
      return; // a load error arriving after the dialog was torn down
    }
    fallbackView.setText(fallbackText);
    fallbackView.setVisibility(View.VISIBLE);
  }

  private void hideProgress() {
    if (progressBar != null) {
      progressBar.setVisibility(View.GONE);
    }
  }

  @Override
  public void onStart() {
    super.onStart();
    sizeWindow(getResources().getConfiguration());
  }

  @Override
  public void onConfigurationChanged(Configuration config) {
    super.onConfigurationChanged(config);
    if (getDialog() != null) {
      sizeWindow(config);
    }
  }

  private void sizeWindow(Configuration config) {
    // Let Android subtract the cutout and navigation bar before the two columns divide the width.
    boolean fillWidth = config.orientation == Configuration.ORIENTATION_LANDSCAPE
        && config.screenWidthDp < 760;
    requireDialog().getWindow().setLayout(fillWidth ? ViewGroup.LayoutParams.MATCH_PARENT
        : ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
  }

  @Override
  public void onResume() {
    super.onResume();
    if (webView != null) {
      webView.onResume();
    }
  }

  @Override
  public void onPause() {
    // Stop the transport *and* the renderer: twisty-player keeps a WebGL context drawing otherwise.
    evaluate("window.ntReplayPause();");
    if (webView != null) {
      webView.onPause();
    }
    super.onPause();
  }

  @Override
  public void onDestroyView() {
    if (webView != null) {
      webView.removeCallbacks(hideProgressRunnable);
      webView.removeCallbacks(autoPlayRunnable);
      // Detach before destroying: destroying in place can strand the native renderer.
      ViewGroup parent = (ViewGroup) webView.getParent();
      if (parent != null) {
        parent.removeView(webView);
      }
      webView.destroy();
      webView = null;
    }
    progressBar = null;
    playButton = null;
    positionLabel = null;
    heroTime = null;
    gyroChip = null;
    strip = null;
    controlsRow = null;
    fallbackView = null;
    bar = null;
    super.onDestroyView();
  }
}
