package com.cube.nanotimer.util.coach;

import android.app.Activity;
import android.view.MenuItem;

import com.cube.nanotimer.App;
import com.cube.nanotimer.Options;
import com.cube.nanotimer.R;
import com.cube.nanotimer.coach.StoredCoachPlan;
import com.cube.nanotimer.services.db.DataCallback;
import com.cube.nanotimer.vo.SolveType;

/** One toolbar reminder per local day. Opening the active plan dismisses it through any route. */
public final class CoachReminder {
  enum Reason { NONE, PLAN, DRILL }

  private int typeId = -1;
  private int day;
  private long lastPlan;
  private long dailyAt;
  private int revision;
  private Reason reason = Reason.NONE;

  static Reason reason(long plan, long seen, boolean visited, boolean waiting) {
    if (visited || plan <= 0) {
      return Reason.NONE;
    }
    return plan != seen ? Reason.PLAN : waiting ? Reason.DRILL : Reason.NONE;
  }

  /** Opening Coach dismisses the dot even if the user leaves before the plan loads. */
  public static void dismiss(SolveType type) {
    int today = CoachDays.dayKey(System.currentTimeMillis());
    if (Options.INSTANCE.getCoachVisitDay(type.getId()) != today) {
      Options.INSTANCE.setCoachVisitDay(type.getId(), today);
    }
  }

  public void reset() {
    revision++;
    typeId = -1;
    reason = Reason.NONE;
  }

  public boolean stale() {
    // The evening recap can populate the cache after a failed toolbar request.
    return typeId != -1 && (dayOrPlanChanged() || dailyAt != Options.INSTANCE.getCoachDailyAt(typeId));
  }

  private boolean dayOrPlanChanged() {
    return day != CoachDays.dayKey(System.currentTimeMillis())
        || lastPlan != Options.INSTANCE.getCoachLastPlanAt();
  }

  public void bind(Activity activity, MenuItem item, CoachClient client) {
    SolveType type = CoachPlans.activeType();
    Options options = Options.INSTANCE;
    if (client == null || type == null || !options.isCoachDotOn()) {
      reset();
      return;
    }
    int today = CoachDays.dayKey(System.currentTimeMillis());
    boolean visited = options.getCoachVisitDay(type.getId()) == today;
    if (visited || typeId != type.getId() || stale()) {
      reset();
      typeId = type.getId();
      day = today;
      lastPlan = options.getCoachLastPlanAt();
      dailyAt = options.getCoachDailyAt(typeId);
      if (visited) {
        return;
      }
      int request = revision;
      App.INSTANCE.getService().getCoachPlan(type, new DataCallback<StoredCoachPlan>() {
        @Override
        public void onData(StoredCoachPlan plan) {
          if (plan != null) {
            activity.runOnUiThread(() -> check(activity, client, type, plan, request));
          }
        }
      });
    }
    if (reason != Reason.NONE) {
      item.setIcon(R.drawable.menu_coach_ready);
      item.setTitle(reason == Reason.PLAN ? R.string.coach_dot_plan : R.string.coach_dot_drill);
    }
  }

  private void check(Activity activity, CoachClient client, SolveType type, StoredCoachPlan plan,
      int request) {
    Options options = Options.INSTANCE;
    if (request != revision || !CoachPlans.carriedBy(type) || !options.isCoachDotOn()
        || !client.hasAccess() || activity.isFinishing() || activity.isDestroyed() || dayOrPlanChanged()) {
      return;
    }
    dailyAt = options.getCoachDailyAt(typeId);
    boolean answered = CoachDaily.answeredToday(type);
    Reason next = reason(plan.getWrittenAt(), options.getCoachSeenPlan(typeId),
        options.getCoachVisitDay(typeId) == day,
        answered && CoachDaily.waiting(type, CoachDaily.kept(type)) != null);
    if (next != reason) {
      reason = next;
      activity.invalidateOptionsMenu();
    }
    if (!answered && options.getCoachVisitDay(typeId) != day) {
      CoachDaily.prefetch(client, type, plan, blocks -> {
        if (blocks != null) {
          check(activity, client, type, plan, request);
        }
      });
    }
  }
}
