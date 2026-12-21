package com.cube.nanotimer.gui.widget;

import android.content.Intent;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.core.content.ContextCompat;
import androidx.fragment.app.FragmentActivity;

import com.cube.nanotimer.App;
import com.cube.nanotimer.Options;
import com.cube.nanotimer.R;
import com.cube.nanotimer.coach.CoachPayloadBuilder;
import com.cube.nanotimer.coach.PlanSchedule;
import com.cube.nanotimer.cube.SolveTypeMethod;
import com.cube.nanotimer.gui.AnalysisActivity;
import com.cube.nanotimer.gui.SolveTypesActivity;
import com.cube.nanotimer.services.db.DataCallback;
import com.cube.nanotimer.util.coach.CoachAccess;
import com.cube.nanotimer.util.coach.CoachBeta;
import com.cube.nanotimer.util.coach.CoachBetaLook;
import com.cube.nanotimer.util.coach.CoachBilling;
import com.cube.nanotimer.util.coach.CoachClient;
import com.cube.nanotimer.util.coach.CoachOffers;
import com.cube.nanotimer.util.coach.CoachPlanWorker;
import com.cube.nanotimer.util.coach.CoachPlans;
import com.cube.nanotimer.util.coach.CoachRead;
import com.cube.nanotimer.util.coach.CoachReply;
import com.cube.nanotimer.util.helper.Utils;
import com.cube.nanotimer.vo.CubeMethod;
import com.cube.nanotimer.vo.CubeType;
import com.cube.nanotimer.vo.ScrambleType;
import com.cube.nanotimer.vo.SolveType;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * Where the coach stands for this install, said on the Plan tab.
 *
 * <p>An install that has the coach reads a card above everything else: when the next plan comes
 * on the plans' own solve type, where the plans go on another one, and that they are paused with
 * no solve type to carry them. The countdown moves into the plan's own card once there is a plan.
 * One whose access has ended reads there that it has, with the way back to the purchase.
 *
 * <p>An install that never had the coach reads the offer inside the card that explains a plan:
 * how far it is from the solves a first plan needs, then the button that opens the purchase. An
 * open beta offers Join from the first smart cube solve on the type on screen, meter still shown.
 */
public class CoachPlanStatus {

  private static final String SHEET_TAG = "coach_purchase";

  private final FragmentActivity activity;
  private final ViewGroup tab;
  private final View status;
  private final SolveType solveType;
  /** Null in a build with no coach to ask: without one there is nothing to say or to sell. */
  private final CoachClient client;
  /** Null in a build with no coach. */
  private final CoachBilling billing;
  /** Once per screen: a check that ends without a plan must not start the next one. */
  private boolean checked;
  /** Where the card sits on its own, and where it moves while a written plan is on screen. */
  private final int homeIndex;
  private ViewGroup dock;
  private Runnable rateNow;
  /** The end-of-beta thanks, once drawn. */
  private View endCard;
  private Look look = Look.PITCH;
  private LookListener lookListener;
  /** Opens the offer's sheet the first time the offer is drawn, for a visit from the invitation. */
  private boolean openOffer;

  /** What the rest of the tab shows around the card while this type has no plan of its own. */
  public enum Look {
    /** The explainer and the blank previews: an install that could still take the coach here. */
    PITCH,
    /** The card alone: the plans are on another type or paused, or no plan is written for it. */
    ALONE,
    /** The plans' own type, waiting on its first plan: the countdown and the blank plan. */
    FIRST,
    /** The plans' own type between plans: the countdown alone. */
    OWN
  }

  /** Told when the tab's look changes. */
  public interface LookListener {
    void onLookChanged(Look look);
  }

  /**
   * @param tab the Plan tab's own layout
   * @param solveType the solve type the screen is showing
   */
  public CoachPlanStatus(FragmentActivity activity, ViewGroup tab, SolveType solveType,
      CoachClient client, CoachBilling billing) {
    this.activity = activity;
    this.tab = tab;
    this.status = tab.findViewById(R.id.llCoachPlanStatus);
    this.homeIndex = tab.indexOfChild(status);
    this.solveType = solveType;
    this.client = client;
    this.billing = billing;
  }

  /**
   * Where the countdown to the next plan goes while a written plan is on screen: into that plan's
   * card. Everything else the card says stays on top of the tab.
   *
   * @param dock the plan card's slot, or null when no plan is shown
   */
  public void dockIn(ViewGroup dock) {
    if (this.dock != null && dock == null) {
      place(false);
    }
    this.dock = dock;
  }

  /** Opens the sheet by itself once the offer is drawn, saving the tap on its button. */
  public void openOfferWhenShown() {
    openOffer = true;
  }

  /** Reads the access and the schedule again and redraws. Main thread only. */
  public void refresh() {
    showMethodLine();
    showBetaEnd();
    if (client == null) {
      setLook(Look.PITCH); // the screen hides the tab instead
      hide();
      showNoOffer();
      return;
    }
    boolean sighted = solveType.getCubeTypeId() == CubeType.THREE_BY_THREE.getId()
        && !solveType.isBlind();
    boolean cfop = sighted && SolveTypeMethod.of(solveType) == CubeMethod.CFOP;
    if (client.hasAccess() || client.accessEnded() || Options.INSTANCE.isCoachPlansOn()
        || !CoachPlans.eligible(solveType)) {
      openOffer = false; // no offer to open, and none must open by itself on a later visit
    }
    if (client.hasAccess()) {
      showNoOffer();
      if (Options.INSTANCE.isCoachPlansOn() && sighted) {
        loadSchedule(); // the look waits on which type carries the plans
        return;
      }
      setLook(Look.PITCH);
      if (!Options.INSTANCE.isCoachPlansOn()) {
        // A build token asks for nothing, so its weekly plans turn on where they are looked for.
        CoachPlans.turnOn(activity, solveType, new Runnable() {
          @Override
          public void run() {
            show(new Runnable() {
              @Override
              public void run() {
                refresh();
              }
            });
          }
        });
      } else {
        hide();
      }
    } else if (client.accessEnded() || Options.INSTANCE.isCoachPlansOn()) {
      // Weekly plans that are on with nothing to let the install in: it was let in before.
      setLook(Look.PITCH);
      showNoOffer();
      if (cfop && endCard == null) { // a member reads the thanks card instead
        showEnded();
      } else {
        hide();
      }
    } else if (CoachPlans.eligible(solveType)) {
      setLook(Look.PITCH);
      hide();
      loadOffer();
    } else {
      showNoOffer();
      if (sighted) {
        loadNoneHere();
      } else {
        setLook(Look.PITCH);
        hide();
      }
    }
  }

  /** A sighted 3x3 type no plan is written for, on an install that could take the coach. */
  private void loadNoneHere() {
    App.INSTANCE.getService().getSolveTypes(CubeType.THREE_BY_THREE,
        new DataCallback<List<SolveType>>() {
          @Override
          public void onData(List<SolveType> solveTypes) {
            List<SolveType> eligible = CoachPlans.eligible(solveTypes);
            final SolveType other = eligible.isEmpty() ? null : eligible.get(0);
            show(new Runnable() {
              @Override
              public void run() {
                showNoneHere(other);
              }
            });
          }
        });
  }

  /** @param other a type the coach does read, whose tab holds the pitch; null when none does */
  private void showNoneHere(final SolveType other) {
    setLook(Look.ALONE);
    showCard(false);
    showTitle(activity.getString(R.string.coach_plans_none_here));
    TextView body = status.findViewById(R.id.tvCoachPlanStatusBody);
    body.setText(whyNoPlan());
    body.setVisibility(View.VISIBLE);
    if (other == null) {
      return;
    }
    TextView button = status.findViewById(R.id.buCoachPlanStatus);
    button.setText(activity.getString(R.string.coach_plans_see_on,
        Utils.toSolveTypeLocalizedName(activity, other.getName())));
    button.setBackgroundResource(R.drawable.dialog_action_button_ghost);
    button.setVisibility(View.VISIBLE);
    button.setOnClickListener(new View.OnClickListener() {
      @Override
      public void onClick(View v) {
        openPlanOf(other.getId());
      }
    });
  }

  private void loadSchedule() {
    App.INSTANCE.getService().getSolveTypes(CubeType.THREE_BY_THREE,
        new DataCallback<List<SolveType>>() {
          @Override
          public void onData(List<SolveType> solveTypes) {
            final boolean none = CoachPlans.eligible(solveTypes).isEmpty();
            final SolveType flagged = CoachPlans.flagged(solveTypes);
            if (flagged == null || flagged.getId() != solveType.getId()) {
              show(new Runnable() {
                @Override
                public void run() {
                  showElsewhere(flagged, none);
                }
              });
              return;
            }
            long now = System.currentTimeMillis();
            App.INSTANCE.getService().getPlanSchedule(flagged, CubeMethod.CFOP,
                CoachPlans.lastPlanAt(now), now, new DataCallback<PlanSchedule>() {
                  @Override
                  public void onData(final PlanSchedule schedule) {
                    show(new Runnable() {
                      @Override
                      public void run() {
                        setLook(schedule.isFirst() ? Look.FIRST : Look.OWN);
                        showNext(schedule);
                      }
                    });
                  }
                });
          }
        });
  }

  /**
   * The purchase is offered once a solve type has the solves a first plan needs, so the free weeks
   * are not spent waiting for one. Until then the card counts the solves of the type on screen; an
   * open beta still offers Join under that count from the type's first smart cube solve.
   */
  private void loadOffer() {
    App.INSTANCE.getService().getSolveTypes(CubeType.THREE_BY_THREE,
        new DataCallback<List<SolveType>>() {
          @Override
          public void onData(List<SolveType> solveTypes) {
            count(CoachPlans.eligible(solveTypes), new ArrayList<Integer>());
          }
        });
  }

  /** Counts one solve type after the other, the service answering each on a thread of its own. */
  private void count(final List<SolveType> eligible, final List<Integer> counts) {
    if (counts.size() < eligible.size()) {
      App.INSTANCE.getService().getCoachSolveCount(eligible.get(counts.size()), CubeMethod.CFOP,
          new DataCallback<Integer>() {
            @Override
            public void onData(Integer count) {
              counts.add(count);
              count(eligible, counts);
            }
          });
      return;
    }
    int here = 0;
    SolveType ready = null;
    SolveType started = null;
    for (int i = 0; i < eligible.size(); i++) {
      boolean shown = eligible.get(i).getId() == solveType.getId();
      if (shown) {
        here = counts.get(i);
      }
      if (counts.get(i) >= CoachPayloadBuilder.PLAN_FLOOR && (ready == null || shown)) {
        ready = eligible.get(i);
      }
      if (shown && counts.get(i) > 0) {
        started = eligible.get(i); // the meter counts this type, so Join must be for it too
      }
    }
    final int solves = here;
    final SolveType offered = ready;
    final SolveType early = started;
    show(new Runnable() {
      @Override
      public void run() {
        // The purchase may have been made while the solves were counted.
        if (client.hasAccess()) {
          return;
        }
        if (offered != null) {
          tab.findViewById(R.id.llCoachGate).setVisibility(View.GONE);
          showOffer(offered);
        } else if (early != null && joinsEarly()) {
          showGate(solves, true);
          showOffer(early);
        } else {
          openOffer = false;
          showGate(solves, false);
        }
      }
    });
  }

  private void show(final Runnable draw) {
    activity.runOnUiThread(new Runnable() {
      @Override
      public void run() {
        if (!activity.isFinishing()) {
          draw.run();
        }
      }
    });
  }

  /** The strip on the plans' own solve type: when the next plan comes. */
  private void showNext(PlanSchedule schedule) {
    boolean writing = CoachRead.of(solveType).getState() == CoachRead.State.READING;
    long heldUntil = CoachPlans.heldUntil(System.currentTimeMillis());
    boolean waiting = writing;
    // A count of days or solves sits beside the label. A sentence takes the row for itself.
    CharSequence value = null;
    String sentence = null;
    if (writing) {
      sentence = activity.getString(R.string.coach_writing);
    } else {
      switch (schedule.getState()) {
        case NOT_DUE:
          String days = lastDay(schedule)
              ? quantity(R.plurals.coach_hours, schedule.getHoursUntilDue())
              : quantity(R.plurals.coach_days, schedule.getDaysUntilDue());
          value = withSolves(days, schedule);
          break;
        case NEEDS_SOLVES:
          value = lit(quantity(R.plurals.coach_more_solves, schedule.getSolvesNeeded()));
          break;
        case QUIET:
          value = activity.getString(R.string.coach_strip_session);
          waiting = true;
          break;
        default:
          if (heldUntil != 0) {
            sentence = activity.getString(R.string.coach_next_retry,
                DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                    .format(new Date(heldUntil)));
          } else if (CoachRead.of(solveType).getState() == CoachRead.State.FAILED) {
            // Retried on its own, so the line says why it waits rather than spinning forever.
            boolean offline = CoachRead.of(solveType).getFailure().getKind()
                == CoachReply.Kind.UNREACHABLE;
            sentence = activity.getString(offline ? R.string.coach_retry_unreachable
                : R.string.coach_retry_unavailable);
          } else {
            value = activity.getString(R.string.coach_strip_waiting);
            waiting = true;
          }
          break;
      }
    }
    // Required mode, last plan unrated: the next one waits on the stars, and the row says so.
    CoachBetaLook look = CoachBetaLook.of(activity);
    boolean held = !writing && look != null && look.holds() && client.owesRating();
    boolean due = held && schedule.getState() != PlanSchedule.State.NOT_DUE
        && schedule.getState() != PlanSchedule.State.NEEDS_SOLVES;
    if (held && schedule.getState() == PlanSchedule.State.NOT_DUE) {
      value = withSolves(lastDay(schedule)
          ? quantity(R.plurals.coach_fb_next_in_hours, schedule.getHoursUntilDue())
          : quantity(R.plurals.coach_fb_next_in, schedule.getDaysUntilDue()), schedule);
    } else if (held && schedule.getState() == PlanSchedule.State.NEEDS_SOLVES) {
      value = colored(quantity(R.plurals.coach_fb_solves_and_rating, schedule.getSolvesNeeded()),
          R.color.warning);
    } else if (due) {
      value = colored(activity.getString(R.string.coach_fb_due_held), R.color.warning);
      sentence = null;
      waiting = false;
    }
    showCard(false);
    place(true);
    showRateNow(held, due);
    TextView label = status.findViewById(R.id.tvCoachPlanStatusLabel);
    label.setVisibility(value == null ? View.GONE : View.VISIBLE);
    label.setText(schedule.isFirst() ? R.string.coach_strip_first : R.string.coach_strip_next);
    TextView text = status.findViewById(R.id.tvCoachPlanStatus);
    text.setText(value == null ? sentence : value);
    text.setGravity(value == null ? Gravity.START : Gravity.END);
    text.setTextColor(ContextCompat.getColor(activity, R.color.secondary_text));
    text.setTextSize(13.5f);
    text.setCompoundDrawablesWithIntrinsicBounds(0, 0, 0, 0);
    status.findViewById(R.id.pbCoachPlanStatus).setVisibility(waiting ? View.VISIBLE : View.GONE);
    showMeter(schedule, value != null);
    // Waiting on a first plan, the solves still needed are the whole tab's news.
    if (this.look == Look.FIRST && dock == null && value != null && schedule.getSolvesNeeded() > 0) {
      text.setTextSize(20);
      TextView body = status.findViewById(R.id.tvCoachPlanStatusBody);
      body.setText(activity.getString(R.string.coach_first_plan_body,
          Utils.toSolveTypeLocalizedName(activity, solveType.getName()),
          CoachPayloadBuilder.PLAN_FLOOR));
      body.setVisibility(View.VISIBLE);
    }

    // A first plan does not wait for the session to end while the solver is looking at the tab.
    if (!checked && !writing && heldUntil == 0 && schedule.mayAsk(true)) {
      checked = true;
      CoachPlanWorker.checkFromScreen(activity);
    }
  }

  /**
   * The thanks at the end of the beta, for a member, once: it counts as seen when the screen that
   * drew it closes ({@link #leave}), so a rotation keeps it. Its button opens the purchase.
   */
  private void showBetaEnd() {
    CoachBetaLook look = client == null ? null : CoachBetaLook.of(activity);
    if (endCard == null && look != null && look.endCard()) {
      endCard = LayoutInflater.from(activity).inflate(R.layout.coach_beta_end, tab, false);
      endCard.findViewById(R.id.buCoachBetaEnd).setOnClickListener(new View.OnClickListener() {
        @Override
        public void onClick(View v) {
          openPurchase(solveType, CoachBilling.MONTHLY); // the members' offer is on it
        }
      });
      tab.addView(endCard, 0);
    }
  }

  /** The screen is closing for good. */
  public void leave() {
    if (endCard != null) {
      CoachBeta.of(activity).endSeen();
    }
  }

  /** Where "Rate now" scrolls to: the stars' card at the end of the tab. */
  public void setRateNow(Runnable rateNow) {
    this.rateNow = rateNow;
  }

  /**
   * The line under the docked row, only while the next plan waits on a rating: that it does, and a
   * "Rate now" that scrolls to the stars.
   */
  private void showRateNow(boolean held, boolean due) {
    TextView loop = status.findViewById(R.id.tvCoachPlanStatusLoop);
    if (!held) {
      loop.setVisibility(View.GONE);
      loop.setOnClickListener(null);
      loop.setClickable(false);
      return;
    }
    String said = activity.getString(due ? R.string.coach_fb_due_held_body
        : R.string.coach_fb_needs_rating);
    String link = activity.getString(R.string.coach_fb_rate_now);
    SpannableString text = new SpannableString(said + " " + link);
    text.setSpan(new ForegroundColorSpan(ContextCompat.getColor(activity, R.color.lightblue)),
        said.length() + 1, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    loop.setText(text);
    loop.setOnClickListener(new View.OnClickListener() {
      @Override
      public void onClick(View v) {
        int planType = CoachBeta.of(activity).getPlanSolveTypeId();
        if (planType != -1 && planType != solveType.getId()) {
          openPlanOf(planType); // the plans moved since: the rating is on the other type's tab
        } else if (rateNow != null) {
          rateNow.run();
        }
      }
    });
  }

  private void openPlanOf(final int solveTypeId) {
    App.INSTANCE.getService().getSolveTypes(CubeType.THREE_BY_THREE,
        new DataCallback<List<SolveType>>() {
          @Override
          public void onData(final List<SolveType> types) {
            activity.runOnUiThread(new Runnable() {
              @Override
              public void run() {
                for (SolveType type : types) {
                  if (type.getId() == solveTypeId && !activity.isFinishing()) {
                    activity.startActivity(new Intent(activity, AnalysisActivity.class)
                        .putExtra(AnalysisActivity.EXTRA_SOLVE_TYPE, type)
                        .putExtra(AnalysisActivity.EXTRA_TAB, AnalysisActivity.TAB_PLAN));
                  }
                }
              }
            });
          }
        });
  }

  /** How many of the solves the next plan waits for are done, while it waits for any. */
  private void showMeter(PlanSchedule schedule, boolean counting) {
    ProgressBar meter = status.findViewById(R.id.pbCoachPlanMeter);
    int needed = schedule.getSolvesNeeded();
    meter.setVisibility(counting && needed > 0 ? View.VISIBLE : View.GONE);
    int of = schedule.isFirst() ? CoachPayloadBuilder.PLAN_FLOOR : CoachPayloadBuilder.SINCE_FLOOR;
    meter.setMax(of);
    meter.setProgress(Math.max(of - needed, 0));
  }

  /**
   * On a solve type the plans are not written for: where they go, or that they go nowhere.
   *
   * @param none whether no solve type at all can carry the plans
   */
  private void showElsewhere(SolveType flagged, boolean none) {
    setLook(Look.ALONE);
    showCard(false);
    if (flagged != null) {
      showOnOther(flagged);
      return;
    }
    TextView text = showTitle(activity.getString(R.string.coach_plans_paused));
    text.setCompoundDrawablesWithIntrinsicBounds(R.drawable.ic_plans_paused, 0, 0, 0);
    text.setCompoundDrawablePadding(
        Math.round(6 * activity.getResources().getDisplayMetrics().density));
    String why = activity.getString(R.string.coach_plans_paused_body);
    TextView body = status.findViewById(R.id.tvCoachPlanStatusBody);
    body.setText(none ? why + " " + activity.getString(R.string.coach_plans_paused_none) : why);
    body.setVisibility(View.VISIBLE);
    final boolean here = CoachPlans.eligible(solveType);
    TextView button = status.findViewById(R.id.buCoachPlanStatus);
    button.setText(here
        ? activity.getString(R.string.coach_plans_resume_here,
            Utils.toSolveTypeLocalizedName(activity, solveType.getName()))
        : activity.getString(R.string.solve_types));
    button.setVisibility(View.VISIBLE);
    button.setBackgroundResource(here ? R.drawable.dialog_action_button
        : R.drawable.dialog_action_button_ghost);
    button.setOnClickListener(new View.OnClickListener() {
      @Override
      public void onClick(View v) {
        if (here) {
          moveTo(solveType);
        } else {
          activity.startActivity(new Intent(activity, SolveTypesActivity.class)
              .putExtra("cubeType", CubeType.THREE_BY_THREE));
        }
      }
    });
  }

  /**
   * The plan is on another solve type: this screen's other tabs read this one, so the card says
   * which, opens the plan's own screen, and offers to move the plans here.
   */
  private void showOnOther(final SolveType flagged) {
    String here = Utils.toSolveTypeLocalizedName(activity, solveType.getName());
    showTitle(activity.getString(R.string.coach_plans_elsewhere,
        Utils.toSolveTypeLocalizedName(activity, flagged.getName())));
    final boolean movable = CoachPlans.eligible(solveType);
    String body = activity.getString(R.string.coach_plans_elsewhere_body, here);
    TextView bodyView = status.findViewById(R.id.tvCoachPlanStatusBody);
    bodyView.setText(movable ? body : body + " " + whyNoPlan());
    bodyView.setVisibility(View.VISIBLE);
    TextView open = status.findViewById(R.id.buCoachPlanStatus);
    open.setText(R.string.coach_plans_open);
    open.setBackgroundResource(R.drawable.dialog_action_button);
    open.setVisibility(View.VISIBLE);
    open.setOnClickListener(new View.OnClickListener() {
      @Override
      public void onClick(View v) {
        openPlanOf(flagged.getId());
      }
    });
    TextView move = status.findViewById(R.id.buCoachPlanStatusAlt);
    move.setText(activity.getString(R.string.coach_plans_move_here, here));
    move.setVisibility(movable ? View.VISIBLE : View.GONE);
    move.setOnClickListener(new View.OnClickListener() {
      @Override
      public void onClick(View v) {
        CoachPlansForDialog.moveHere(activity, flagged, solveType, new Runnable() {
          @Override
          public void run() {
            checked = false;
            refresh();
          }
        });
      }
    });
  }

  /** Who redraws the rest of the tab when its look changes. */
  public void setLookListener(LookListener listener) {
    lookListener = listener;
  }

  public Look getLook() {
    return look;
  }

  private void setLook(Look now) {
    if (look != now) {
      look = now;
      if (lookListener != null) {
        lookListener.onLookChanged(now);
      }
    }
  }

  /** Why no plan is written for this sighted 3x3 type, in one sentence. */
  private String whyNoPlan() {
    CubeMethod method = SolveTypeMethod.of(solveType);
    if (method != CubeMethod.CFOP) {
      return activity.getString(R.string.analysis_plan_cfop_only);
    }
    ScrambleType scrambleType = solveType.getScrambleType();
    boolean plain = !solveType.hasSteps()
        && (scrambleType == null || scrambleType.isDefault());
    // CFOP with plain scrambles leaves only the hands as the reason.
    return activity.getString(plain ? R.string.analysis_plan_two_handed_only
        : R.string.coach_plans_paused_body);
  }

  /**
   * The access has ended: no plan is written any more, and the purchase is one tap away. It is
   * called a subscription only when one was bought, a code's access having an end of its own.
   */
  private void showEnded() {
    showCard(true);
    showTitle(activity.getString(CoachAccess.of(activity).getPurchaseToken() == null
        ? R.string.coach_ended_title_access : R.string.coach_ended_title));
    TextView body = status.findViewById(R.id.tvCoachPlanStatusBody);
    body.setText(R.string.coach_ended_body);
    body.setVisibility(View.VISIBLE);
    TextView button = status.findViewById(R.id.buCoachPlanStatus);
    button.setText(R.string.coach_ended_button);
    button.setVisibility(View.VISIBLE);
    button.setBackgroundResource(R.drawable.dialog_action_button_ghost);
    button.setOnClickListener(new View.OnClickListener() {
      @Override
      public void onClick(View v) {
        openPurchase(solveType);
      }
    });
    billing.readPlans(false); // asked now, so the sheet opens on its prices
  }

  /** The card with nothing in it but its first line, which the caller fills the rest of. */
  private void showCard(boolean ended) {
    place(false);
    status.setVisibility(View.VISIBLE);
    status.setBackgroundResource(ended ? R.drawable.coach_card_ended : R.drawable.analysis_card);
    status.findViewById(R.id.pbCoachPlanStatus).setVisibility(View.GONE);
    status.findViewById(R.id.tvCoachPlanStatusLabel).setVisibility(View.GONE);
    status.findViewById(R.id.pbCoachPlanMeter).setVisibility(View.GONE);
    status.findViewById(R.id.tvCoachPlanStatusBody).setVisibility(View.GONE);
    status.findViewById(R.id.buCoachPlanStatus).setVisibility(View.GONE);
    status.findViewById(R.id.buCoachPlanStatusAlt).setVisibility(View.GONE);
  }

  private void hide() {
    place(false);
    status.setVisibility(View.GONE);
  }

  /**
   * Moves the card into the plan's card, where it loses its own ground, or back to the top of the
   * tab.
   */
  private void place(boolean docked) {
    ViewGroup target = docked && dock != null ? dock : tab;
    if (status.getParent() != target) {
      ((ViewGroup) status.getParent()).removeView(status);
      if (target == tab) {
        tab.addView(status, homeIndex + (endCard != null ? 1 : 0)); // under the end card
      } else {
        target.addView(status);
      }
    }
    boolean inDock = target != tab;
    if (dock != null) {
      dock.setVisibility(inDock ? View.VISIBLE : View.GONE);
    }
    status.findViewById(R.id.tvCoachPlanStatusLoop)
        .setVisibility(inDock ? View.VISIBLE : View.GONE);
    ViewGroup.MarginLayoutParams margins = (ViewGroup.MarginLayoutParams) status.getLayoutParams();
    margins.bottomMargin =
        inDock ? 0 : activity.getResources().getDimensionPixelSize(R.dimen.space_m);
    status.setLayoutParams(margins);
    if (inDock) {
      status.setBackground(null);
      status.setPadding(0, dp(12), 0, 0);
    } else {
      status.setPadding(dp(16), dp(12), dp(16), dp(14));
    }
  }

  private int dp(int value) {
    return Math.round(value * activity.getResources().getDisplayMetrics().density);
  }

  private TextView showTitle(String title) {
    TextView text = status.findViewById(R.id.tvCoachPlanStatus);
    text.setText(title);
    text.setGravity(Gravity.START);
    text.setTextColor(ContextCompat.getColor(activity, R.color.white));
    text.setTextSize(16);
    text.setCompoundDrawablesWithIntrinsicBounds(0, 0, 0, 0);
    return text;
  }

  /**
   * The beta takes a smart cube owner before the first plan's solves, so the seat waits for them.
   * The purchase still waits: its free weeks would run out before the first plan.
   */
  private boolean joinsEarly() {
    CoachBetaLook look = CoachBetaLook.of(activity);
    return look != null && look.sheet() == CoachBetaLook.Sheet.JOIN;
  }

  /**
   * @param solves how many smart cube solves the solve type on screen has
   * @param early whether the offer is drawn under it, so the count is to a first plan
   */
  private void showGate(int solves, boolean early) {
    int floor = CoachPayloadBuilder.PLAN_FLOOR;
    tab.findViewById(R.id.tvAnalysisPlanCites).setVisibility(View.GONE);
    showPoints(true);
    tab.findViewById(R.id.llCoachOffer).setVisibility(View.GONE);
    tab.findViewById(R.id.llCoachGate).setVisibility(View.VISIBLE);
    ((TextView) tab.findViewById(R.id.tvCoachGateTitle)).setText(activity.getString(
        early ? R.string.coach_gate_first : R.string.coach_gate_title, floor));
    ((TextView) tab.findViewById(R.id.tvCoachGateCount))
        .setText(activity.getString(R.string.coach_gate_count, solves, floor));
    ProgressBar meter = tab.findViewById(R.id.pbCoachGate);
    meter.setMax(floor);
    meter.setProgress(solves);
  }

  /** @param offered the solve type with enough solves, which the purchase offers the plans for */
  private void showOffer(final SolveType offered) {
    tab.findViewById(R.id.tvAnalysisPlanCites).setVisibility(View.GONE);
    showPoints(true);
    tab.findViewById(R.id.llCoachOffer).setVisibility(View.VISIBLE);
    // During the beta the same card offers it, free: no price may show before a sheet that says so.
    CoachBetaLook look = CoachBetaLook.of(activity);
    boolean beta = look != null && look.pitchIsBeta();
    // Without Play's prices the button still opens the sheet, which says they could not be read.
    List<CoachOffers.Offer> plans = billing.getPlans();
    CoachPriceText text = new CoachPriceText(activity.getResources());
    TextView button = tab.findViewById(R.id.buCoachOffer);
    button.setText(beta ? activity.getString(R.string.coach_beta_offer_join)
        : plans == null ? activity.getString(R.string.coach_offer_try) : text.offerButton(plans));
    button.setOnClickListener(new View.OnClickListener() {
      @Override
      public void onClick(View v) {
        openPurchase(offered);
      }
    });
    String note = beta ? activity.getString(R.string.coach_beta_offer_note)
        : plans == null ? null : text.offerNote(plans);
    TextView noteView = tab.findViewById(R.id.tvCoachOfferNote);
    noteView.setText(note);
    noteView.setVisibility(note == null ? View.GONE : View.VISIBLE);
    billing.readPlans(false);
    // Drawn from a callback, not a tap: a screen already stopped keeps it for its next refresh.
    if (openOffer && !activity.getSupportFragmentManager().isStateSaved()) {
      openOffer = false;
      openPurchase(offered);
    }
  }

  /** Says why a 3x3 type gets no plan when its method or hands are the reason. */
  private void showMethodLine() {
    TextView line = tab.findViewById(R.id.tvAnalysisPlanCfopOnly);
    CubeMethod method = SolveTypeMethod.of(solveType);
    String text = null;
    if (solveType.getCubeTypeId() == CubeType.THREE_BY_THREE.getId() && !solveType.isBlind()
        && method != CubeMethod.CFOP && method != CubeMethod.BLIND) {
      text = activity.getString(R.string.analysis_plan_cfop_only);
    } else if (AnalysisActivity.canAnalyse(solveType) && !solveType.isBlind()
        && !CoachPlans.eligible(solveType)) {
      text = activity.getString(R.string.analysis_plan_two_handed_only); // CFOP, but one-handed
    }
    line.setText(text);
    line.setVisibility(text == null ? View.GONE : View.VISIBLE);
  }

  /** For an install with the coach, or with no coach to have. */
  private void showNoOffer() {
    tab.findViewById(R.id.tvAnalysisPlanCites).setVisibility(View.VISIBLE);
    showPoints(false);
    tab.findViewById(R.id.llCoachGate).setVisibility(View.GONE);
    tab.findViewById(R.id.llCoachOffer).setVisibility(View.GONE);
  }

  /** What the coach gives, for an install that could still buy it; the sentence once it has. */
  private void showPoints(boolean points) {
    tab.findViewById(R.id.llAnalysisPlanPoints).setVisibility(points ? View.VISIBLE : View.GONE);
    tab.findViewById(R.id.tvAnalysisPlanPrivate).setVisibility(points ? View.VISIBLE : View.GONE);
    tab.findViewById(R.id.tvAnalysisPlanBody).setVisibility(points ? View.GONE : View.VISIBLE);
    // The beta pitch or the paid one, as the last status says: tag, last point and privacy line.
    CoachBetaLook look = CoachBetaLook.of(activity);
    boolean beta = points && look != null && look.pitchIsBeta();
    tab.findViewById(R.id.tvAnalysisPlanBetaTag).setVisibility(beta ? View.VISIBLE : View.GONE);
    TextView support = tab.findViewById(R.id.tvAnalysisPlanPointSupport);
    int icon = beta ? look.pitchPointIcon() : R.drawable.ic_coach_point_support;
    support.setCompoundDrawablesRelativeWithIntrinsicBounds(icon, 0, 0, 0);
    support.setText(beta ? look.pitchPointText() : R.string.analysis_plan_point_support);
    ((TextView) tab.findViewById(R.id.tvAnalysisPlanPrivate))
        .setText(beta ? look.pitchPrivateText() : R.string.analysis_plan_private);
  }

  private void openPurchase(SolveType offered) {
    openPurchase(offered, CoachBilling.YEARLY);
  }

  private void openPurchase(SolveType offered, String basePlan) {
    if (activity.getSupportFragmentManager().findFragmentByTag(SHEET_TAG) == null) {
      CoachPurchaseSheet.newInstance(offered, basePlan)
          .show(activity.getSupportFragmentManager(), SHEET_TAG);
    }
  }

  /** Only from a pause, where the plans are written for nothing and none can be lost. */
  private void moveTo(SolveType to) {
    CoachPlans.moveTo(to);
    checked = false;
    refresh();
  }

  /** Under a day left, "1 day" says nothing about when: the strip counts hours instead. */
  private static boolean lastDay(PlanSchedule schedule) {
    return schedule.getHoursUntilDue() < 24;
  }

  private String quantity(int plural, int count) {
    return activity.getResources().getQuantityString(plural, count, count);
  }

  /** The wait, then the solves still needed if any. A narrow row breaks between the two only. */
  private CharSequence withSolves(String wait, PlanSchedule schedule) {
    int needed = schedule.getSolvesNeeded();
    return needed == 0 ? lit(wait) : TextUtils.concat(lit(wait.replace(' ', '\u00A0')), "\u00A0· ",
        lit(quantity(R.plurals.coach_more_solves, needed).replace(' ', '\u00A0')));
  }

  /** A figure in white, which is what the eye is after on the strip. */
  private CharSequence lit(String figure) {
    return colored(figure, R.color.white);
  }

  private CharSequence colored(String said, int color) {
    SpannableString text = new SpannableString(said);
    text.setSpan(new ForegroundColorSpan(ContextCompat.getColor(activity, color)), 0,
        said.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    return text;
  }
}
