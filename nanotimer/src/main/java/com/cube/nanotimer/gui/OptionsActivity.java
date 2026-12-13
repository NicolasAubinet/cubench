package com.cube.nanotimer.gui;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.preference.ListPreference;
import android.preference.Preference;
import android.preference.PreferenceCategory;
import android.view.Menu;
import android.view.MenuItem;
import com.cube.nanotimer.App;
import com.cube.nanotimer.Options;
import com.cube.nanotimer.R;
import com.cube.nanotimer.cube.SmartCubeGate;
import com.cube.nanotimer.gui.widget.CoachPlansForDialog;
import com.cube.nanotimer.gui.widget.CoachPlansGuard;
import com.cube.nanotimer.gui.widget.LanguagePicker;
import com.cube.nanotimer.gui.widget.ReleaseNotes;
import com.cube.nanotimer.gui.widget.SelectionHandler;
import com.cube.nanotimer.gui.widget.dialog.CoachCodeDialog;
import com.cube.nanotimer.services.db.DataCallback;
import com.cube.nanotimer.util.YesNoListener;
import com.cube.nanotimer.util.coach.CoachAccess;
import com.cube.nanotimer.util.coach.CoachBeta;
import com.cube.nanotimer.util.coach.CoachBilling;
import com.cube.nanotimer.util.coach.CoachClient;
import com.cube.nanotimer.util.coach.CoachPlans;
import com.cube.nanotimer.util.helper.DialogUtils;
import com.cube.nanotimer.util.helper.Utils;
import com.cube.nanotimer.util.usage.UsageSharing;
import com.cube.nanotimer.vo.CubeMethod;
import com.cube.nanotimer.vo.CubeType;
import com.cube.nanotimer.vo.SolveType;

import java.text.DateFormat;
import java.util.Date;
import java.util.List;

public class OptionsActivity extends NanoTimerActivity implements SelectionHandler {

  private static final int ID_LANGUAGE = 1;

  @Override
  protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    setContentView(R.layout.empty_screen);
    setTitle(R.string.settings);

    getSupportFragmentManager().beginTransaction().replace(R.id.containerLayout, new OptionsFragment()).commit();
  }

  @Override
  public boolean onCreateOptionsMenu(Menu menu) {
    getMenuInflater().inflate(R.menu.options_menu, menu);
    return true;
  }

  @Override
  public boolean onOptionsItemSelected(MenuItem item) {
    switch (item.getItemId()) {
      case R.id.itReleaseNotes:
        ReleaseNotes.showReleaseNotesDialog(this);
        break;
    }
    return super.onOptionsItemSelected(item);
  }

  @Override
  public void itemSelected(int id, int position) {
    if (id == ID_LANGUAGE) {
      LanguagePicker.picked(this, position);
    }
  }

  public static class OptionsFragment extends PreferenceFragment {

    @Override
    public void onCreate(Bundle savedInstanceState) {
      super.onCreate(savedInstanceState);
      addPreferencesFromResource(R.xml.preferences);

      Preference smartCube = findPreference("smart_cube_category");
      if (smartCube != null && !SmartCubeGate.ENABLED) {
        getPreferenceScreen().removePreference(smartCube);
      }

      showCoach();
      guardPreferredMethod();
      showUsageSharing();
      showLanguage();

      // Null when the reflection-based PreferenceFragment could not build its manager, which it
      // swallows rather than crashing on.
      Preference editSolveTypes = findPreference("edit_solve_types");
      if (editSolveTypes != null) {
        editSolveTypes.setOnPreferenceClickListener(new Preference.OnPreferenceClickListener() {
          @Override
          public boolean onPreferenceClick(Preference preference) {
            startActivity(new Intent(getActivity(), SolveTypesActivity.class));
            return true;
          }
        });
      }
    }

    /** The language row, naming the one in use; a new pick restarts the app in it. */
    private void showLanguage() {
      Preference language = findPreference("language");
      if (language == null) {
        return;
      }
      language.setSummary(LanguagePicker.currentName(getActivity()));
      language.setOnPreferenceClickListener(new Preference.OnPreferenceClickListener() {
        @Override
        public boolean onPreferenceClick(Preference preference) {
          OptionsActivity activity = (OptionsActivity) getActivity();
          LanguagePicker.show(activity, ID_LANGUAGE, activity);
          return true;
        }
      });
    }

    /**
     * The coach's section: this install's id, and for a solver who has weekly plans, which solve
     * type they are for and its notifications.
     */
    private void showCoach() {
      PreferenceCategory coach = (PreferenceCategory) findPreference("coach_category");
      Preference coachId = findPreference("coach_id");
      final Preference plansFor = findPreference("coach_plans_for");
      final Preference notifications = findPreference("coach_notifications");
      if (coach == null || coachId == null || plansFor == null || notifications == null) {
        return;
      }
      if (!SmartCubeGate.ENABLED || CoachClient.configured(getActivity()) == null) {
        getPreferenceScreen().removePreference(coach);
        return;
      }
      final String id = Options.INSTANCE.getCoachId();
      coachId.setSummary(id);
      coachId.setOnPreferenceClickListener(new Preference.OnPreferenceClickListener() {
        @Override
        public boolean onPreferenceClick(Preference preference) {
          DialogUtils.copyToClipboard(getActivity(), "coach id", id, R.string.coach_id_copied);
          return true;
        }
      });
      showCoachCode(findPreference("coach_code"));
      showCoachManage(coach, findPreference("coach_manage"));
      showBetaDebug(coach, findPreference("coach_beta_debug"));
      Preference privacy = findPreference("coach_privacy");
      if (privacy != null) {
        privacy.setOnPreferenceClickListener(new Preference.OnPreferenceClickListener() {
          @Override
          public boolean onPreferenceClick(Preference preference) {
            Utils.openPrivacyPolicy(getActivity());
            return true;
          }
        });
      }
      if (!Options.INSTANCE.isCoachPlansOn()) {
        coach.removePreference(plansFor);
        coach.removePreference(notifications);
        return;
      }
      notifications.setOnPreferenceClickListener(preference -> {
        startActivity(new Intent(getActivity(), CoachNotificationsActivity.class));
        return true;
      });
      showPlansFor(plansFor);
      plansFor.setOnPreferenceClickListener(new Preference.OnPreferenceClickListener() {
        @Override
        public boolean onPreferenceClick(Preference preference) {
          CoachPlansForDialog.show(getActivity(), new Runnable() {
            @Override
            public void run() {
              showPlansFor(plansFor);
            }
          });
          return true;
        }
      });
    }

    /**
     * Debug builds only: draws the coach as if the service said one of these, so the beta and paid
     * screens can both be checked on one install.
     */
    private void showBetaDebug(PreferenceCategory coach, final Preference row) {
      if (row == null) {
        return;
      }
      final CoachBeta beta = CoachBeta.of(getActivity());
      if (!beta.isDebuggable()) {
        coach.removePreference(row);
        return;
      }
      String forced = beta.describeDebug();
      row.setSummary(forced == null ? "Server (no override)" : forced);
      row.setOnPreferenceClickListener(new Preference.OnPreferenceClickListener() {
        @Override
        public boolean onPreferenceClick(Preference preference) {
          final String[] names = {"Server (no override)", "Open, newcomer", "Open, full",
              "Closed, newcomer", "Open, member (required)", "Open, optional", "Open, hidden",
              "Ended, member", "Ended, newcomer"};
          new AlertDialog.Builder(getActivity(), R.style.NanoTimerDialogTheme)
              .setTitle("Coach beta (debug)")
              .setItems(names, (dialog, which) -> {
                CoachBeta.Phase open = CoachBeta.Phase.OPEN;
                CoachBeta.Phase ended = CoachBeta.Phase.ENDED;
                CoachBeta.FeedbackMode hidden = CoachBeta.FeedbackMode.HIDDEN;
                switch (which) {
                  case 1: beta.forceForDebug(open, false, hidden, 40); break;
                  case 2: beta.forceForDebug(open, false, hidden, 0); break;
                  case 3: beta.forceForDebug(CoachBeta.Phase.CLOSED, false, hidden, 0); break;
                  case 4: beta.forceForDebug(open, true, CoachBeta.FeedbackMode.REQUIRED, 40); break;
                  case 5: beta.forceForDebug(open, false, CoachBeta.FeedbackMode.OPTIONAL, 40); break;
                  case 6: beta.forceForDebug(open, false, hidden, 40); break;
                  case 7: beta.forceForDebug(ended, true, hidden, 0); break;
                  case 8: beta.forceForDebug(ended, false, hidden, 0); break;
                  default: beta.forceForDebug(null, null, null, null); break;
                }
                String now = beta.describeDebug();
                row.setSummary(now == null ? names[0] : now);
              })
              .show();
          return true;
        }
      });
    }

    /** The way to the subscription in Google Play, for an install Play has shown a purchase. */
    private void showCoachManage(PreferenceCategory coach, Preference manage) {
      if (manage == null) {
        return;
      }
      if (CoachAccess.of(getActivity()).getPurchaseToken() == null) {
        coach.removePreference(manage);
        return;
      }
      manage.setOnPreferenceClickListener(new Preference.OnPreferenceClickListener() {
        @Override
        public boolean onPreferenceClick(Preference preference) {
          try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(
                "https://play.google.com/store/account/subscriptions?sku=" + CoachBilling.PRODUCT
                    + "&package=" + getActivity().getPackageName())));
          } catch (ActivityNotFoundException e) {
            // Nothing on the device opens a link, and then nothing sold the subscription either.
          }
          return true;
        }
      });
    }

    /** The access code row: where one is entered, and until when the last one taken lasts. */
    private void showCoachCode(final Preference code) {
      if (code == null) {
        return;
      }
      long until = CoachAccess.of(getActivity()).getCodeUntil();
      code.setSummary(until == 0 ? null
          : until == CoachAccess.NO_END ? getString(R.string.coach_code_on)
          : getString(R.string.coach_code_until,
              DateFormat.getDateInstance(DateFormat.MEDIUM).format(new Date(until))));
      code.setOnPreferenceClickListener(new Preference.OnPreferenceClickListener() {
        @Override
        public boolean onPreferenceClick(Preference preference) {
          DialogUtils.showFragment(getActivity(), CoachCodeDialog.newInstance(new Runnable() {
            @Override
            public void run() {
              showCoachCode(code);
            }
          }));
          return true;
        }
      });
    }

    /** The usage sharing switch, in a build that can share; turning it off forgets what was sent. */
    private void showUsageSharing() {
      PreferenceCategory smartCube = (PreferenceCategory) findPreference("smart_cube_category");
      Preference sharing = findPreference(Options.USAGE_SHARING_ON_KEY);
      if (smartCube == null || sharing == null) {
        return;
      }
      if (!UsageSharing.isOffered(getActivity())) {
        smartCube.removePreference(sharing);
        return;
      }
      sharing.setOnPreferenceChangeListener(new Preference.OnPreferenceChangeListener() {
        @Override
        public boolean onPreferenceChange(Preference preference, Object value) {
          boolean on = (Boolean) value;
          Options.INSTANCE.setUsageSharingOn(on); // read by what follows, before the switch saves it
          if (on) {
            UsageSharing.turnedOn(getActivity());
          } else {
            UsageSharing.turnedOff(getActivity());
          }
          return true;
        }
      });
    }

    /**
     * A preferred method other than CFOP stops every solve type that follows it from carrying the
     * weekly plans. When that is the type they are written for, the change asks first.
     */
    private void guardPreferredMethod() {
      Preference method = findPreference(Options.SMART_CUBE_METHOD_KEY);
      if (method == null) {
        return;
      }
      method.setOnPreferenceChangeListener(new Preference.OnPreferenceChangeListener() {
        @Override
        public boolean onPreferenceChange(Preference preference, Object value) {
          final ListPreference list = (ListPreference) preference;
          final CubeMethod picked = CubeMethod.fromCode((String) value);
          if (picked == null || !Options.INSTANCE.isCoachPlansOn()) {
            return true;
          }
          // Whether the plans are touched takes a read, so the value is set once that is known.
          App.INSTANCE.getService().getSolveTypes(CubeType.THREE_BY_THREE,
              new DataCallback<List<SolveType>>() {
                @Override
                public void onData(final List<SolveType> solveTypes) {
                  final Activity activity = getActivity();
                  if (activity == null) {
                    return;
                  }
                  activity.runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                      setPreferredMethod(list, picked, solveTypes);
                    }
                  });
                }
              });
          return false;
        }
      });
    }

    private void setPreferredMethod(final ListPreference list, final CubeMethod picked,
        List<SolveType> solveTypes) {
      final SolveType flagged = CoachPlans.flagged(solveTypes);
      if (flagged == null || CoachPlans.eligibleUnder(flagged, picked)) {
        list.setValue(picked.getCode());
        return;
      }
      boolean canMove = false;
      for (SolveType solveType : solveTypes) {
        canMove |= CoachPlans.eligibleUnder(solveType, picked);
      }
      final boolean another = canMove;
      final Activity activity = getActivity();
      String name = Utils.toSolveTypeLocalizedName(activity, flagged.getName());
      DialogUtils.showConfirmCancelDialog(activity, R.string.coach_guard_method_title,
          getString(another ? R.string.coach_guard_method_move : R.string.coach_guard_method_pause,
              name),
          CoachPlansGuard.changeConfirm(another), R.string.cancel, new YesNoListener() {
            @Override
            public void onYes() {
              list.setValue(picked.getCode());
              final Preference plansFor = findPreference("coach_plans_for");
              showPlansFor(plansFor);
              CoachPlansGuard.movePlans(activity, another, new Runnable() {
                @Override
                public void run() {
                  showPlansFor(plansFor);
                }
              });
            }
          });
    }

    /** @param plansFor null in a build with no coach, where the row is not shown */
    private void showPlansFor(final Preference plansFor) {
      if (plansFor == null) {
        return;
      }
      App.INSTANCE.getService().getSolveTypes(CubeType.THREE_BY_THREE,
          new DataCallback<List<SolveType>>() {
            @Override
            public void onData(List<SolveType> solveTypes) {
              final SolveType flagged = CoachPlans.flagged(solveTypes);
              final Activity activity = getActivity();
              if (activity == null) {
                return;
              }
              activity.runOnUiThread(new Runnable() {
                @Override
                public void run() {
                  plansFor.setSummary(flagged == null
                      ? activity.getString(R.string.coach_plans_setting_paused)
                      : activity.getString(R.string.coach_plans_setting_summary,
                          Utils.toSolveTypeLocalizedName(activity, flagged.getName())));
                }
              });
            }
          });
    }
  }

}
