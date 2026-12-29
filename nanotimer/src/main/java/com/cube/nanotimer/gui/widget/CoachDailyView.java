package com.cube.nanotimer.gui.widget;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.cube.nanotimer.Options;
import com.cube.nanotimer.R;
import com.cube.nanotimer.gui.DrillActivity;
import com.cube.nanotimer.gui.DrillScreenActivity;
import com.cube.nanotimer.gui.DrillSetupActivity;
import com.cube.nanotimer.smartcube.drill.DailyRun;
import com.cube.nanotimer.util.coach.CoachDaily;
import com.cube.nanotimer.vo.SolveType;

import java.util.List;
import java.util.Locale;

/**
 * The daily drill's part of the Today card: how long it runs and the button that starts it. Its
 * cases stay unsaid until they are dealt (owner, 2026-11-13). Drawn from {@code CoachDaily}'s kept
 * answer.
 */
public final class CoachDailyView {

  private final Activity activity;
  private final View section;

  /** About how many minutes the given reps take at the solver's measured pace, never under one. */
  public static int minutes(int reps) {
    return Math.max(1, Math.round(reps * Options.INSTANCE.getCoachDailyRepMs() / 60_000f));
  }

  public CoachDailyView(Activity activity, View section) {
    this.activity = activity;
    this.section = section;
    Configuration config = section.getResources().getConfiguration();
    if (config.fontScale > 1.2f || config.screenWidthDp < 360) {
      Button start = section.findViewById(R.id.buCoachDailyStart);
      ((ViewGroup) start.getParent()).removeView(start);
      LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
          ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
      params.topMargin = section.getResources().getDimensionPixelSize(R.dimen.space_s);
      ((LinearLayout) section).addView(start, 1, params);
    }
  }

  /** Today's blocks, with how far they were run; empty says nothing is due, null hides it. */
  public void show(final SolveType solveType, final List<DailyRun.Block> blocks) {
    if (blocks == null) {
      section.setVisibility(View.GONE);
      return;
    }
    section.setVisibility(View.VISIBLE);
    Button start = section.findViewById(R.id.buCoachDailyStart);
    TextView reps = section.findViewById(R.id.tvCoachDailyReps);
    ImageView status = section.findViewById(R.id.ivCoachDailyStatus);
    status.setImageResource(blocks.isEmpty() ? R.drawable.ic_coach_point_daily
        : R.drawable.ic_coach_daily_ready);
    section.findViewById(R.id.tvCoachDailyNone)
        .setVisibility(blocks.isEmpty() ? View.VISIBLE : View.GONE);
    start.setVisibility(blocks.isEmpty() ? View.GONE : View.VISIBLE);
    reps.setVisibility(blocks.isEmpty() ? View.GONE : View.VISIBLE);
    if (blocks.isEmpty()) {
      return;
    }
    String progress = CoachDaily.progress(solveType);
    DailyRun run = new DailyRun(blocks);
    run.restore(progress);
    if (DailyRun.isDone(progress) || run.isDone()) {
      status.setImageResource(R.drawable.ic_coach_daily_done);
      reps.setTextColor(ContextCompat.getColor(activity, R.color.green_soft));
      reps.setText(activity.getString(R.string.coach_daily_done, run.getCleanReps(),
          run.getRepsDealt()));
      start.setVisibility(View.GONE);
      return;
    }
    int left = run.repsPlanned() - run.getRepsDealt();
    reps.setTextColor(ContextCompat.getColor(activity, R.color.secondary_text));
    reps.setText(activity.getString(run.getRepsDealt() > 0 ? R.string.coach_daily_reps_left
        : R.string.coach_daily_reps, left, minutes(left)));
    start.setText(run.getRepsDealt() > 0 ? R.string.coach_daily_resume
        : R.string.coach_daily_start);
    start.setOnClickListener(new View.OnClickListener() {
      @Override
      public void onClick(View v) {
        Intent intent = new Intent(activity, DrillActivity.class);
        intent.putExtra(DrillActivity.EXTRA_SPEC,
            DailyRun.spec(blocks, activity.getString(R.string.coach_daily_title)).toJson());
        intent.putExtra(DrillActivity.EXTRA_DAILY, DailyRun.toJson(blocks));
        intent.putExtra(DrillActivity.EXTRA_LAYER_FACE, DrillSetupActivity.layerFace().name());
        intent.putExtra(DrillActivity.EXTRA_SOLVE_TYPE, solveType);
        intent.putExtra(DrillScreenActivity.EXTRA_RECORDING, true);
        activity.startActivity(intent);
      }
    });
  }

  /** Why a case is in today's drill and the figure saying so, joined by {@code between}. */
  public static String reason(Context context, DailyRun.Entry entry, String between) {
    String word;
    String figure = null;
    String reason = entry.getReason();
    if (DailyRun.REVIEW.equals(reason) || DailyRun.SLIP.equals(reason)) {
      word = context.getString(DailyRun.REVIEW.equals(reason)
          ? R.string.known_algorithms_status_review : R.string.coach_daily_slip);
      figure = entry.getDays() == null ? null : daysAgo(context, entry.getDays().intValue());
    } else if (DailyRun.PAUSE.equals(reason)) {
      word = context.getString(R.string.coach_daily_pause);
      figure = entry.getRecognitionMs() == null ? null
          : String.format(Locale.getDefault(), "%.1f s", entry.getRecognitionMs() / 1000.0);
    } else if (DailyRun.DUE.equals(reason)) {
      word = context.getString(R.string.coach_daily_due);
      figure = entry.getDays() == null ? null
          : context.getString(R.string.coach_daily_days, entry.getDays());
    } else if (DailyRun.FOCUS.equals(reason)) {
      word = context.getString(R.string.coach_daily_focus);
    } else {
      word = context.getString(R.string.coach_daily_cost);
    }
    return figure == null ? word : word + between + figure;
  }

  private static String daysAgo(Context context, int days) {
    return days <= 0 ? context.getString(R.string.coach_daily_today)
        : days == 1 ? context.getString(R.string.coach_daily_yesterday)
        : context.getString(R.string.coach_daily_days_ago, days);
  }
}
