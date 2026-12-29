package com.cube.nanotimer.gui.widget.dialog;

import android.app.AlertDialog;
import android.app.Dialog;
import android.content.DialogInterface;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.cube.nanotimer.Options;
import com.cube.nanotimer.Options.CrossNeutrality;
import com.cube.nanotimer.R;
import com.cube.nanotimer.gui.CrossDrillActivity;
import com.cube.nanotimer.gui.widget.CrossFaceSwatches;
import com.cube.nanotimer.gui.widget.CrossHelpDialog;
import com.cube.nanotimer.gui.widget.CrossSolutionPanel;
import com.cube.nanotimer.gui.widget.NanoTimerDialogFragment;
import com.cube.nanotimer.gui.widget.SegmentedControl;
import com.cube.nanotimer.scrambler.cross.CrossFace;
import com.cube.nanotimer.scrambler.cross.CrossFormatter;
import com.cube.nanotimer.scrambler.cross.CrossSolvers;
import com.cube.nanotimer.scrambler.cross.CrossSolvers.FaceSolutions;
import com.cube.nanotimer.scrambler.cross.ScrambleParser;
import com.cube.nanotimer.smartcube.drill.CrossDrillSession;
import com.cube.nanotimer.util.helper.DialogUtils;
import com.cube.nanotimer.util.helper.GUIUtils;
import com.cube.nanotimer.util.helper.Utils;

import java.util.ArrayList;
import java.util.List;

/**
 * Finds the shortest cross or cross plus first pair for each eligible face. Recorded cross turns
 * describe the full cross alone, so only that target shows a comparison with the solve.
 */
public class CrossSolverDialog extends NanoTimerDialogFragment {

  private static final String ARG_SCRAMBLE = "scramble";
  private static final String ARG_FACE = "face";
  private static final String ARG_TURNS = "turns";
  private static final String ARG_OPTIMAL = "optimal";
  private static final String STATE_PAIR = "withPair";
  private static final String STATE_MODE = "neutrality";
  private static final String STATE_FACE = "selectedFace";

  // How many optimal solutions to show per face before the "Show all" toggle (the set can be large).
  private static final int INITIAL_SOLUTIONS_SHOWN = 6;

  private String scramble;
  private final CrossSolvers solvers = new CrossSolvers();

  private View dialogBody;
  private LinearLayout llFace;
  private LinearLayout llResults;
  private CrossFaceSwatches swatches;
  private SegmentedControl modeSegments;

  // Only neutrality and face persist across openings. The drill has its own target preference.
  private CrossNeutrality neutrality;
  private CrossFace face;
  private int targetEdges = 4;

  // Ignore a search that finishes after the user picks a different target or face.
  private int requestId;

  /** The solve's own cross, when opened from it: face, turns in the cube's frame, shortest. */
  private CrossFace solveFace;
  private List<String> solveTurns;
  private int solveOptimal;
  /** The shortest face of what is shown, which the drill opens on. */
  private CrossFace shownFace;

  public static CrossSolverDialog newInstance(String scramble) {
    CrossSolverDialog frag = new CrossSolverDialog();
    Bundle args = new Bundle();
    args.putString(ARG_SCRAMBLE, scramble);
    frag.setArguments(args);
    return frag;
  }

  /** Opened on a solve's own cross: its face picked, and its turns set above the shortest. */
  public static CrossSolverDialog newInstance(String scramble, CrossFace face, List<String> turns,
      int optimal) {
    CrossSolverDialog frag = newInstance(scramble);
    frag.getArguments().putString(ARG_FACE, face.name());
    frag.getArguments().putStringArrayList(ARG_TURNS, new ArrayList<String>(turns));
    frag.getArguments().putInt(ARG_OPTIMAL, optimal);
    return frag;
  }

  @Override
  public Dialog onCreateDialog(Bundle savedInstanceState) {
    scramble = getArguments().getString(ARG_SCRAMBLE);

    LayoutInflater inflater = LayoutInflater.from(getActivity());
    View view = inflater.inflate(R.layout.crosssolver_dialog, null);
    dialogBody = view;

    llFace = view.findViewById(R.id.llCrossFace);
    llResults = view.findViewById(R.id.llCrossResults);

    neutrality = Options.INSTANCE.getCrossNeutrality();
    face = CrossFace.values()[Options.INSTANCE.getCrossFaceIndex(CrossFace.D.ordinal())];
    String solveFaceName = getArguments().getString(ARG_FACE);
    if (solveFaceName != null) {
      // The solve's own cross is the question, so its face is shown alone; the saved choice stays.
      solveFace = CrossFace.valueOf(solveFaceName);
      solveTurns = getArguments().getStringArrayList(ARG_TURNS);
      solveOptimal = getArguments().getInt(ARG_OPTIMAL);
      neutrality = CrossNeutrality.SPECIFIC;
      face = solveFace;
    }
    if (savedInstanceState != null) {
      targetEdges = savedInstanceState.getBoolean(STATE_PAIR) ? CrossDrillSession.WITH_PAIR : 4;
      neutrality = CrossNeutrality.valueOf(savedInstanceState.getString(STATE_MODE, neutrality.name()));
      face = CrossFace.valueOf(savedInstanceState.getString(STATE_FACE, face.name()));
    }
    shownFace = face;

    SegmentedControl target = new SegmentedControl(requireContext(), view.findViewById(R.id.llCrossTarget),
        new String[] {getString(R.string.drill_title_cross), getString(R.string.drill_cross_pair)},
        index -> {
          targetEdges = index == 0 ? 4 : CrossDrillSession.WITH_PAIR;
          solve();
        });
    target.setSelection(targetEdges == 4 ? 0 : 1);
    buildModeSegments(view);
    LinearLayout swatchRow = view.findViewById(R.id.llCrossSwatches);
    swatches = new CrossFaceSwatches(getActivity(), swatchRow, new CrossFaceSwatches.Listener() {
      @Override
      public void onFacePicked(CrossFace picked) {
        setFace(picked);
      }
    });
    refreshSwatchStyles();
    llFace.setVisibility(neutrality == CrossNeutrality.FULL ? View.GONE : View.VISIBLE);

    view.findViewById(R.id.buCrossHelp).setOnClickListener(new View.OnClickListener() {
      @Override
      public void onClick(View v) {
        DialogUtils.showFragment(getActivity(), new CrossHelpDialog());
      }
    });

    int theme = getResources().getConfiguration().smallestScreenWidthDp < 400
        ? R.style.SmallCrossSolverTheme : R.style.NanoTimerDialogTheme;
    AlertDialog dialog = new AlertDialog.Builder(getActivity(), theme)
        .setTitle(R.string.cross_solver)
        .setView(view)
        .setPositiveButton(R.string.close, null)
        .setNeutralButton(R.string.cross_view_on_cube, new DialogInterface.OnClickListener() {
          @Override
          public void onClick(DialogInterface d, int which) {
            openDrill();
          }
        })
        .create();

    dialog.setOnShowListener(d -> {
      if (getDialog() == d) {
        solve();
      }
    });
    return dialog;
  }

  @Override
  public void onSaveInstanceState(Bundle outState) {
    super.onSaveInstanceState(outState);
    outState.putBoolean(STATE_PAIR, targetEdges == CrossDrillSession.WITH_PAIR);
    outState.putString(STATE_MODE, neutrality.name());
    outState.putString(STATE_FACE, face.name());
  }

  // Segmented control (Specific / Dual / Full): one cell per neutrality mode.
  private void buildModeSegments(View view) {
    final CrossNeutrality[] modes = CrossNeutrality.values();
    String[] labels = { getString(R.string.cross_neutrality_specific),
        getString(R.string.cross_neutrality_dual), getString(R.string.cross_neutrality_full) };
    LinearLayout row = view.findViewById(R.id.llCrossModeSeg);
    modeSegments = new SegmentedControl(getActivity(), row, labels, new SegmentedControl.Listener() {
      @Override
      public void onSegmentPicked(int index) {
        setNeutrality(modes[index]);
      }
    });
    modeSegments.setSelection(neutrality.ordinal());
    row.addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
      if (right - left != oldRight - oldLeft) {
        fitModeLabels(row);
      }
    });
  }

  // Keep the single-word neutrality labels intact at large font scales.
  private void fitModeLabels(LinearLayout row) {
    int width = (row.getWidth() - row.getPaddingLeft() - row.getPaddingRight()) / row.getChildCount();
    boolean stack = false;
    for (int i = 0; i < row.getChildCount(); i++) {
      TextView cell = (TextView) row.getChildAt(i);
      if (cell.getPaint().measureText(cell.getText().toString()) + cell.getPaddingLeft()
          + cell.getPaddingRight() > width) {
        stack = true;
        break;
      }
    }
    int orientation = stack ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL;
    if (row.getOrientation() != orientation) {
      row.setOrientation(orientation);
      for (int i = 0; i < row.getChildCount(); i++) {
        row.getChildAt(i).setLayoutParams(new LinearLayout.LayoutParams(
            stack ? LinearLayout.LayoutParams.MATCH_PARENT : 0, LinearLayout.LayoutParams.WRAP_CONTENT,
            stack ? 0f : 1f));
      }
      row.post(() -> {
        if (row.isAttachedToWindow() && getDialog() != null) {
          fitResults();
        }
      });
    }
  }

  private void setNeutrality(CrossNeutrality m) {
    neutrality = m;
    Options.INSTANCE.setCrossNeutrality(m);
    modeSegments.setSelection(m.ordinal());
    // The face only matters for Specific/Dual.
    llFace.setVisibility(m == CrossNeutrality.FULL ? View.GONE : View.VISIBLE);
    refreshSwatchStyles();
    solve();
  }

  private void setFace(CrossFace f) {
    face = f;
    Options.INSTANCE.setCrossFaceIndex(f.ordinal());
    refreshSwatchStyles();
    solve();
  }

  // The dual mode's partner face is shown beside the picked one; the other modes have none.
  private void refreshSwatchStyles() {
    swatches.setSelection(face, neutrality == CrossNeutrality.DUAL ? face.opposite() : null);
  }

  private void solve() {
    final CrossNeutrality mode = this.neutrality;
    final CrossFace face = this.face;
    final int target = targetEdges;
    final int currentRequest = ++requestId;

    AlertDialog dialog = (AlertDialog) requireDialog();
    dialog.getButton(DialogInterface.BUTTON_NEUTRAL).setEnabled(false);
    llResults.removeAllViews();
    if (!ScrambleParser.supports(scramble)) {
      dialog.getButton(DialogInterface.BUTTON_NEUTRAL).setVisibility(View.GONE);
      llResults.addView(makeInfoLine(getString(R.string.cross_unsupported_scramble)));
      fitResults();
      return;
    }
    llResults.addView(makeInfoLine(getString(R.string.cross_solving)));
    fitResults();

    new Thread(new Runnable() {
      @Override
      public void run() {
        final List<FaceSolutions> results = solvers.solve(scramble, mode, face, target);
        llResults.post(new Runnable() {
          @Override
          public void run() {
            if (currentRequest == requestId && isAdded() && dialog == getDialog()) {
              render(mode, results);
              dialog.getButton(DialogInterface.BUTTON_NEUTRAL).setEnabled(true);
            }
          }
        });
      }
    }).start();
  }

  @Override
  public void onConfigurationChanged(Configuration newConfig) {
    super.onConfigurationChanged(newConfig);
    if (getDialog() != null && dialogBody.isAttachedToWindow()) {
      fitResults();
    }
  }

  private void fitResults() {
    DialogUtils.fitToWindow((AlertDialog) requireDialog(), dialogBody);
  }

  /** The shown face's ways, stepped through on a cube, with the solve's turns on its own face. */
  private void openDrill() {
    List<String> turns = shownFace == solveFace ? solveTurns : null;
    startActivity(CrossDrillActivity.review(getActivity(), shownFace, scramble, turns, targetEdges));
  }

  private void render(CrossNeutrality mode, List<FaceSolutions> results) {
    llResults.removeAllViews();
    shownFace = results.isEmpty() ? face : results.get(0).face;
    if (targetEdges == 4 && solveFace != null && solveTurns != null && !solveTurns.isEmpty()) {
      addYoursCard();
    }
    if (mode == CrossNeutrality.SPECIFIC) {
      // Single face: a card that is always expanded, no chevron.
      addSectionCard(results.get(0), false, false, true);
    } else {
      // Ranked comparison: collapsible cards, shortest first, with the shortest face(s) starred.
      // The top (best) card starts expanded so the easiest cross is visible at a glance.
      int bestLength = Integer.MAX_VALUE;
      for (FaceSolutions fs : results) {
        bestLength = Math.min(bestLength, fs.length);
      }
      for (int i = 0; i < results.size(); i++) {
        FaceSolutions fs = results.get(i);
        addSectionCard(fs, true, fs.length == bestLength, i == 0);
      }
    }
    // Drop the trailing card's bottom margin so it sits snug above the dialog's Close button.
    if (llResults.getChildCount() > 0) {
      View last = llResults.getChildAt(llResults.getChildCount() - 1);
      LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) last.getLayoutParams();
      lp.bottomMargin = 0;
      last.setLayoutParams(lp);
    }
    fitResults();
  }

  // A section card for one face: accent header (face + move count) with a dim solution-count subtext,
  // and a body of monospace solution lines. Collapsible cards get a chevron and a tappable header.
  private void addSectionCard(final FaceSolutions fs, boolean collapsible, boolean best, boolean startExpanded) {
    LinearLayout card = new LinearLayout(getActivity());
    card.setOrientation(LinearLayout.VERTICAL);
    card.setBackgroundResource(R.drawable.cross_section_card);
    card.setPadding(dp(12), dp(10), dp(12), dp(10));
    LinearLayout.LayoutParams cardLp =
        new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
    cardLp.bottomMargin = dp(8);
    card.setLayoutParams(cardLp);

    final boolean solved = fs.solutions.isEmpty() || fs.length == 0;

    LinearLayout header = new LinearLayout(getActivity());
    header.setOrientation(LinearLayout.HORIZONTAL);
    header.setGravity(Gravity.CENTER_VERTICAL);

    final TextView chevron = (collapsible && !solved) ? makeChevron(startExpanded) : null;
    if (chevron != null) {
      header.addView(chevron);
    }

    header.addView(makeFaceDot(fs.face));

    LinearLayout titleBlock = new LinearLayout(getActivity());
    titleBlock.setOrientation(LinearLayout.VERTICAL);
    titleBlock.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

    TextView title = new TextView(getActivity());
    String moves = fs.length == 1 ? getString(R.string.cross_one_move)
        : getString(R.string.drill_cross_rep_moves, fs.length);
    title.setText(getString(targetEdges == 4 ? R.string.cross_section_title
        : R.string.cross_pair_section_title, fs.face.name(), moves));
    title.setTextColor(color(R.color.lightblue));
    GUIUtils.setWeight(title, Typeface.BOLD);
    title.setTextSize(16);
    titleBlock.addView(title);

    TextView subtext = GUIUtils.newTextView(getActivity());
    subtext.setTextColor(color(R.color.secondary_text));
    subtext.setTextSize(13);
    subtext.setText(solved ? getString(R.string.cross_subtext_solved)
        : fs.solutions.size() == 1 ? getString(R.string.cross_one_solution)
        : getString(R.string.cross_solutions_count, fs.solutions.size()));
    titleBlock.addView(subtext);

    header.addView(titleBlock);

    if (best && !solved) {
      TextView star = new TextView(getActivity()); // left on the platform face: Roboto has no star
      star.setText("★");
      star.setTextColor(color(R.color.new_record));
      star.setTextSize(16);
      header.addView(star);
    }

    card.addView(header);

    if (!solved) {
      final LinearLayout body = new LinearLayout(getActivity());
      body.setOrientation(LinearLayout.VERTICAL);
      card.addView(body);

      if (startExpanded) {
        renderBody(body, fs, false);
        body.setVisibility(View.VISIBLE);
      } else {
        body.setVisibility(View.GONE);
      }

      if (collapsible) {
        header.setClickable(true);
        header.setOnClickListener(new View.OnClickListener() {
          @Override
          public void onClick(View v) {
            boolean expand = body.getVisibility() == View.GONE;
            if (expand && body.getChildCount() == 0) {
              renderBody(body, fs, false);
            }
            body.setVisibility(expand ? View.VISIBLE : View.GONE);
            fitResults();
            if (chevron != null) {
              chevron.setText(expand ? "▾" : "▸");
            }
          }
        });
      }
    }

    llResults.addView(card);
  }

  /** The solve's own cross, on the section cards' pattern, above the shortest ones. */
  private void addYoursCard() {
    LinearLayout card = new LinearLayout(getActivity());
    card.setOrientation(LinearLayout.VERTICAL);
    card.setBackgroundResource(R.drawable.cross_section_card);
    card.setPadding(dp(12), dp(10), dp(12), dp(10));
    LinearLayout.LayoutParams cardLp =
        new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
    cardLp.bottomMargin = dp(8);
    card.setLayoutParams(cardLp);

    LinearLayout header = new LinearLayout(getActivity());
    header.setOrientation(LinearLayout.HORIZONTAL);
    header.setGravity(Gravity.CENTER_VERTICAL);
    header.addView(makeFaceDot(solveFace));

    LinearLayout titleBlock = new LinearLayout(getActivity());
    titleBlock.setOrientation(LinearLayout.VERTICAL);
    titleBlock.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

    TextView title = new TextView(getActivity());
    title.setText(getString(R.string.cross_yours_title, solveTurns.size()));
    title.setTextColor(color(R.color.white));
    GUIUtils.setWeight(title, Typeface.BOLD);
    title.setTextSize(16);
    titleBlock.addView(title);

    int extra = solveTurns.size() - solveOptimal;
    if (solveOptimal > 0 && extra > 0) {
      TextView subtext = GUIUtils.newTextView(getActivity());
      subtext.setTextColor(color(R.color.warning));
      subtext.setTextSize(13);
      subtext.setText(getString(R.string.cross_yours_extra, extra));
      titleBlock.addView(subtext);
    }
    header.addView(titleBlock);
    card.addView(header);

    card.addView(makeDivider());
    card.addView(makeSolutionLine(CrossFormatter.toCrossOnBottom(solveFace,
        solveTurns.toArray(new String[0]))));
    llResults.addView(card);
  }

  // Fills a card body with a divider, the (capped or full) solution lines, and a "Show all/fewer"
  // toggle when there are more than INITIAL_SOLUTIONS_SHOWN. Expansion happens inline, within the
  // dialog's single scroll (no nested scrolling).
  private void renderBody(final LinearLayout body, final FaceSolutions fs, final boolean showAll) {
    body.removeAllViews();
    body.addView(makeDivider());

    List<String[]> ways = CrossSolutionPanel.byFirstFace(fs.face, fs.solutions);
    int total = ways.size();
    int shown = showAll ? total : Math.min(total, INITIAL_SOLUTIONS_SHOWN);
    for (int i = 0; i < shown; i++) {
      body.addView(makeSolutionLine(CrossFormatter.toCrossOnBottom(fs.face, ways.get(i))));
    }

    if (total > INITIAL_SOLUTIONS_SHOWN) {
      TextView toggle = GUIUtils.newTextView(getActivity());
      toggle.setTextColor(color(R.color.lightblue));
      toggle.setTextSize(14);
      toggle.setPadding(0, dp(6), 0, dp(2));
      toggle.setText(showAll ? getString(R.string.cross_show_fewer)
          : getString(R.string.cross_show_all, total));
      toggle.setClickable(true);
      toggle.setOnClickListener(new View.OnClickListener() {
        @Override
        public void onClick(View v) {
          renderBody(body, fs, !showAll);
          fitResults();
        }
      });
      body.addView(toggle);
    }
  }

  private TextView makeSolutionLine(String[] moves) {
    TextView tv = new TextView(getActivity());
    tv.setText(joinMoves(moves));
    tv.setTextColor(color(R.color.gray200));
    tv.setTextSize(14);
    tv.setTypeface(Typeface.MONOSPACE);
    tv.setPadding(dp(4), dp(3), 0, dp(3));
    return tv;
  }

  // Small color disc shown before a card title, tying the result back to the face swatch.
  private View makeFaceDot(CrossFace f) {
    View dot = new View(getActivity());
    GradientDrawable bg = new GradientDrawable();
    bg.setShape(GradientDrawable.OVAL);
    bg.setColor(color(Utils.getFaceColorRes(f.name().charAt(0))));
    bg.setStroke(dp(1), color(R.color.gray700));
    dot.setBackground(bg);
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(14), dp(14));
    lp.rightMargin = dp(8);
    dot.setLayoutParams(lp);
    return dot;
  }

  private TextView makeChevron(boolean expanded) {
    TextView tv = new TextView(getActivity()); // left on the platform face: Roboto has no chevron
    tv.setText(expanded ? "▾" : "▸");
    tv.setTextColor(color(R.color.lightblue));
    tv.setTextSize(14);
    tv.setPadding(0, 0, dp(10), 0);
    return tv;
  }

  private View makeDivider() {
    View div = new View(getActivity());
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1));
    lp.topMargin = dp(6);
    lp.bottomMargin = dp(4);
    div.setLayoutParams(lp);
    div.setBackgroundColor(color(R.color.gray700));
    return div;
  }

  private TextView makeInfoLine(String text) {
    TextView tv = GUIUtils.newTextView(getActivity());
    tv.setText(text);
    tv.setTextColor(color(R.color.secondary_text));
    tv.setTextSize(15);
    tv.setPadding(0, dp(4), 0, dp(4));
    return tv;
  }

  private static String joinMoves(String[] moves) {
    StringBuilder sb = new StringBuilder();
    for (String m : moves) {
      if (m.isEmpty()) {
        continue;
      }
      if (sb.length() > 0) {
        sb.append(' ');
      }
      sb.append(m);
    }
    return sb.toString();
  }

  private int dp(int value) {
    return (int) (value * getResources().getDisplayMetrics().density);
  }

  private int color(int colorResId) {
    return ContextCompat.getColor(getActivity(), colorResId);
  }
}
