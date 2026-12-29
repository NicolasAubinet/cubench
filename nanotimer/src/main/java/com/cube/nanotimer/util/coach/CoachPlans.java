package com.cube.nanotimer.util.coach;

import android.content.Context;

import com.cube.nanotimer.App;
import com.cube.nanotimer.DynamicTranslations;
import com.cube.nanotimer.Options;
import com.cube.nanotimer.cube.SolveTypeMethod;
import com.cube.nanotimer.services.db.DataCallback;
import com.cube.nanotimer.vo.CubeMethod;
import com.cube.nanotimer.vo.CubeType;
import com.cube.nanotimer.vo.ScrambleType;
import com.cube.nanotimer.vo.SolveType;

import java.util.ArrayList;
import java.util.List;

/**
 * The one solve type the weekly plans are written for. A background job has no current solve type
 * to read, so the solver's choice is kept.
 */
public final class CoachPlans {
  private static volatile SolveType active;
  private static int revision;

  private CoachPlans() {
  }

  /**
   * Whether plans can be written for the solve type: whole 3x3 solves, sighted, two-handed, read
   * as CFOP. A type with steps of its own is read through those, so it never holds a CFOP solve.
   */
  public static boolean eligible(SolveType solveType) {
    return eligible(solveType, SolveTypeMethod.of(solveType));
  }

  /** Whether plans could be written for the solve type if the preferred method were this one. */
  public static boolean eligibleUnder(SolveType solveType, CubeMethod preferred) {
    return eligible(solveType, SolveTypeMethod.of(solveType, preferred));
  }

  /** Whether the weekly plans are written for this solve type. */
  public static boolean carriedBy(SolveType solveType) {
    return Options.INSTANCE.isCoachPlansOn()
        && Options.INSTANCE.getCoachPlansSolveType() == solveType.getId();
  }

  /** Whether the weekly plans are on and written for some solve type, whichever is on screen. */
  public static boolean carriedByAny() {
    return activeType() != null;
  }

  public static SolveType activeType() {
    SolveType type = active;
    return type != null && carriedBy(type) ? type : null;
  }

  /** Keep the selection through a pause, but never count practice against an unchecked ID. */
  public static synchronized void pause() {
    revision++;
    active = null;
  }

  /** Check the stored choice on return from editing solve types or changing the method. */
  public static synchronized void refresh(Runnable changed) {
    if (!Options.INSTANCE.isCoachPlansOn() || Options.INSTANCE.getCoachPlansSolveType() == -1) {
      pause();
      return;
    }
    int requested = ++revision;
    App.INSTANCE.getService().getSolveTypes(CubeType.THREE_BY_THREE,
        new DataCallback<List<SolveType>>() {
          @Override
          public void onData(List<SolveType> types) {
            SolveType selected = flagged(types);
            int id = selected == null ? -1 : selected.getId();
            synchronized (CoachPlans.class) {
              if (revision != requested) {
                return;
              }
              int previous = active == null ? -1 : active.getId();
              active = selected;
              if (previous == id) {
                return;
              }
            }
            if (changed != null) {
              changed.run();
            }
          }
        });
  }

  /** @param method the method the solve type's solves are read as */
  static boolean eligible(SolveType solveType, CubeMethod method) {
    DynamicTranslations names = App.INSTANCE.getDynamicTranslations();
    return eligible(solveType, method, names != null && names.isOneHanded(solveType.getName()));
  }

  /** @param oneHanded the coach's bars are two-handed ones, so a one-handed type gets no plan */
  static boolean eligible(SolveType solveType, CubeMethod method, boolean oneHanded) {
    ScrambleType scrambleType = solveType.getScrambleType();
    return solveType.getCubeTypeId() == CubeType.THREE_BY_THREE.getId()
        && !solveType.isBlind()
        && !oneHanded
        && method == CubeMethod.CFOP
        && !solveType.hasSteps()
        && (scrambleType == null || scrambleType.isDefault());
  }

  /**
   * When the last plan was written, 0 when none was. A time ahead of the clock means the clock was
   * set back, so it is moved to now and kept: the week then runs from here, not from a date that
   * may be months away.
   */
  public static long lastPlanAt(long now) {
    long last = Options.INSTANCE.getCoachLastPlanAt();
    if (last > now) {
      Options.INSTANCE.setCoachLastPlanAt(now);
      return now;
    }
    return last;
  }

  /** Until when a refusal keeps the weekly job from asking the coach, 0 when it may ask. */
  public static long heldUntil(long now) {
    long askAgainAt = Options.INSTANCE.getCoachAskAgainAt();
    return CoachPlanJob.held(askAgainAt, now) ? askAgainAt : 0;
  }

  /** Writes the plans for another solve type from now on. The week since the last plan is kept. */
  public static synchronized void moveTo(SolveType solveType) {
    revision++;
    Options.INSTANCE.setCoachPlansSolveType(solveType.getId());
    active = eligible(solveType) ? solveType : null;
  }

  /**
   * Turns the weekly plans on for an install the coach has just let in: they come with the coach,
   * with nothing more to agree to. They are written for the solve type asked for when it can carry
   * them, else for the only one that can. With several to choose from and none asked for, they
   * wait for the solver to pick one.
   *
   * @param preferred null when nothing says which solve type the solver means
   * @param then run once the plans' solve type is settled, on any thread; may be null
   */
  public static void turnOn(final Context context, final SolveType preferred,
      final Runnable then) {
    if (Options.INSTANCE.isCoachPlansOn()) {
      if (then != null) {
        then.run();
      }
      return;
    }
    Options.INSTANCE.setCoachPlansOn(true);
    App.INSTANCE.getService().getSolveTypes(CubeType.THREE_BY_THREE,
        new DataCallback<List<SolveType>>() {
          @Override
          public void onData(List<SolveType> solveTypes) {
            SolveType choice = forActivation(solveTypes, preferred,
                Options.INSTANCE.getCoachPlansSolveType());
            if (choice != null) {
              moveTo(choice);
            }
            CoachPlanWorker.onAppStart(context);
            if (then != null) {
              then.run();
            }
          }
        });
  }

  /** The solve types plans can be written for, in the order given. */
  public static List<SolveType> eligible(List<SolveType> solveTypes) {
    List<SolveType> eligible = new ArrayList<SolveType>();
    for (SolveType solveType : solveTypes) {
      if (eligible(solveType)) {
        eligible.add(solveType);
      }
    }
    return eligible;
  }

  /**
   * The solve type the plans are for, or null when the solver has not agreed to them, has picked
   * none, or the one picked is gone or no longer eligible.
   *
   * @param solveTypes the 3x3 solve types as they are now
   */
  public static SolveType flagged(List<SolveType> solveTypes) {
    if (!Options.INSTANCE.isCoachPlansOn()) {
      return null;
    }
    return selected(solveTypes, Options.INSTANCE.getCoachPlansSolveType());
  }

  static SolveType forActivation(List<SolveType> types, SolveType preferred, int savedId) {
    SolveType choice = preferred == null ? null : selected(types, preferred.getId());
    if (choice == null) {
      choice = selected(types, savedId);
    }
    if (choice != null) {
      return choice;
    }
    List<SolveType> candidates = eligible(types);
    return candidates.size() == 1 ? candidates.get(0) : null;
  }

  static SolveType selected(List<SolveType> solveTypes, int id) {
    for (SolveType solveType : solveTypes) {
      if (solveType.getId() == id) {
        return eligible(solveType) ? solveType : null;
      }
    }
    return null;
  }
}
