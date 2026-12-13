package com.cube.nanotimer.gui;

import android.app.AlertDialog;
import android.app.ProgressDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.AdapterView.OnItemClickListener;
import android.widget.ArrayAdapter;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.core.content.ContextCompat;
import com.cube.nanotimer.App;
import com.cube.nanotimer.R;
import com.cube.nanotimer.cube.SolveReinterpreter;
import com.cube.nanotimer.cube.SolveTypeMethod;
import com.cube.nanotimer.gui.widget.AddStepsDialog;
import com.cube.nanotimer.gui.widget.CoachPlansGuard;
import com.cube.nanotimer.gui.widget.SelectionHandler;
import com.cube.nanotimer.gui.widget.SelectorFragmentDialog;
import com.cube.nanotimer.gui.widget.SolveTypesHelpDialog;
import com.cube.nanotimer.gui.widget.StepsCreator;
import com.cube.nanotimer.gui.widget.dialog.FieldCreator;
import com.cube.nanotimer.gui.widget.dialog.FieldEditor;
import com.cube.nanotimer.gui.widget.dialog.SolveTypeAddDialog;
import com.cube.nanotimer.scrambler.ScramblerService;
import com.cube.nanotimer.services.db.DataCallback;
import com.cube.nanotimer.util.YesNoListener;
import com.cube.nanotimer.util.coach.CoachPlans;
import com.cube.nanotimer.util.helper.DialogUtils;
import com.cube.nanotimer.util.helper.Utils;
import com.cube.nanotimer.util.view.SolveTypeIcons;
import com.cube.nanotimer.vo.BlindMethod;
import com.cube.nanotimer.vo.CubeMethod;
import com.cube.nanotimer.vo.CubeType;
import com.cube.nanotimer.vo.ScrambleType;
import com.cube.nanotimer.vo.SolveHistory;
import com.cube.nanotimer.vo.SolveTime;
import com.cube.nanotimer.vo.SolveType;
import com.cube.nanotimer.vo.SolveTypeStep;
import com.cube.nanotimer.vo.TimerQuickAction;
import com.cube.nanotimer.vo.TimesSort;
import com.mobeta.android.dslv.DragSortController;
import com.mobeta.android.dslv.DragSortListView;
import com.mobeta.android.dslv.DragSortListView.DropListener;

import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.atomic.AtomicBoolean;

public class SolveTypesActivity extends NanoTimerActivity implements SelectionHandler, FieldEditor, FieldCreator, StepsCreator {

  private DragSortListView lvSolveTypes;
  private View emptyView;
  private SolveTypeListAdapter adapter;
  private List<SolveType> liSolveTypes = new ArrayList<SolveType>();
  private boolean solveTypesLoaded;
  private boolean rereading; // a history is being read again: one run at a time

  private List<CubeType> cubeTypes;
  private CubeType curCubeType;

  private static final int ACTION_EDIT = 0;
  private static final int ACTION_DELETE = 1;
  private static final int ACTION_CREATESTEPS = 2;
  private static final int ACTION_CLEAR_HISTORY = 3;

  /**
   * How much of a kind's colour the tile behind its mark, and the chip that names it, carry. Higher
   * than the picker's, because a row here is a raised card rather than a dark sheet: the same wash
   * on the lighter surface all but disappears.
   */
  private static final int TILE_ALPHA = 0x45;
  private static final int CHIP_ALPHA = 0x38;

  @Override
  protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    setContentView(R.layout.solvetypes_screen);
    initViews();

    CubeType cubeType = (CubeType) getIntent().getSerializableExtra("cubeType");
    if (cubeType != null) {
      setCubeType(cubeType);
    } else {
      App.INSTANCE.getService().getCubeTypes(true, new DataCallback<List<CubeType>>() {
        @Override
        public void onData(List<CubeType> data) {
          cubeTypes = data;
          if (cubeTypes != null) {
            ArrayList<String> types = new ArrayList<String>();
            for (CubeType t : cubeTypes) {
              types.add(t.getName());
            }
            DialogUtils.showFragment(SolveTypesActivity.this,
              SelectorFragmentDialog.newInstance(0, types, getString(R.string.choose_cube_type), false, SolveTypesActivity.this));
          } else {
            finish();
          }
        }
      });
    }
  }

  private void initViews() {
    lvSolveTypes = (DragSortListView) findViewById(R.id.lvSolveTypes);
    emptyView = findViewById(R.id.emptyView);
    adapter = new SolveTypeListAdapter(this, R.id.lvSolveTypes, liSolveTypes);
    lvSolveTypes.setDropListener(new DropListener() {
      @Override
      public void drop(int from, int to) {
        if (from != to) {
          SolveType item = adapter.getItem(from);
          liSolveTypes.remove(item);
          liSolveTypes.add(to, item);
          App.INSTANCE.getService().saveSolveTypesOrder(liSolveTypes, null);
          refreshList();
        }
      }
    });
    lvSolveTypes.setAdapter(adapter);

    DragSortController controller = new DragSortController(lvSolveTypes);
    controller.setDragHandleId(R.id.imgMove);
    // The dragged row is a rounded card, so its float view must not sit on the default black slab.
    controller.setBackgroundColor(Color.TRANSPARENT);
    lvSolveTypes.setFloatViewManager(controller);
    lvSolveTypes.setOnTouchListener(controller);

    lvSolveTypes.setOnItemClickListener(new OnItemClickListener() {
      @Override
      public void onItemClick(AdapterView<?> adapterView, View view, int i, long l) {
        showActionsDialog(i);
      }
    });

    setTitles();
    refreshList();
  }

  // The screen is one puzzle's list, so the puzzle names the bar and the screen explains itself under it.
  private void setTitles() {
    getSupportActionBar().setTitle(curCubeType != null ? curCubeType.getName() : "");
    getSupportActionBar().setSubtitle(curCubeType != null ? getString(R.string.solve_types) : null);
  }

  @Override
  public void onConfigurationChanged(Configuration newConfig) {
    super.onConfigurationChanged(newConfig);

    setContentView(R.layout.solvetypes_screen);
    initViews();
  }

  private void showAddDialog() {
    SolveTypeAddDialog dialog = SolveTypeAddDialog.newInstance(curCubeType);
    DialogUtils.showFragment(this, dialog);
  }

  // A row's actions, headed by the solve type they act on so the list says what is about to change.
  private void showActionsDialog(final int position) {
    if (position < 0 || position >= liSolveTypes.size()) {
      return;
    }
    SolveType solveType = liSolveTypes.get(position);
    final List<SolveTypeAction> actions = new ArrayList<SolveTypeAction>();
    actions.add(new SolveTypeAction(ACTION_EDIT, R.string.edit, R.drawable.ic_action_edit, false));
    if (!solveType.hasSteps()) {
      actions.add(new SolveTypeAction(ACTION_CREATESTEPS, R.string.add_steps, R.drawable.ic_solvetype_steps, false));
    }
    actions.add(new SolveTypeAction(ACTION_CLEAR_HISTORY, R.string.clear_history,
        R.drawable.ic_menu_clear_history, true));
    actions.add(new SolveTypeAction(ACTION_DELETE, R.string.delete, R.drawable.ic_menu_delete, true));

    new AlertDialog.Builder(this, R.style.NanoTimerDialogTheme)
        .setCustomTitle(buildActionsHeader(solveType))
        .setAdapter(new ActionListAdapter(this, actions), new DialogInterface.OnClickListener() {
          @Override
          public void onClick(DialogInterface dialog, int which) {
            actionSelected(actions.get(which).id, position);
          }
        })
        .show();
  }

  /**
   * The head of the actions dialog: the puzzle they are under, then the solve type they act on,
   * wearing the mark and the colour its row wears. It is the picker's own header, so the two
   * dialogs this screen opens read as the same kind of thing.
   */
  private View buildActionsHeader(SolveType solveType) {
    View header = getLayoutInflater().inflate(R.layout.selector_list_header, null);
    int color = ContextCompat.getColor(this, SolveTypeIcons.colorForSolveType(solveType));

    TextView tvEyebrow = (TextView) header.findViewById(R.id.tvHeaderEyebrow);
    tvEyebrow.setText(curCubeType != null ? curCubeType.getName() : "");
    tvEyebrow.setTextColor(ContextCompat.getColor(this, R.color.lightblue));
    ((TextView) header.findViewById(R.id.tvHeaderTitle))
        .setText(Utils.toSolveTypeLocalizedName(this, solveType.getName()));

    ImageView icon = (ImageView) header.findViewById(R.id.imgHeaderIcon);
    icon.setImageResource(SolveTypeIcons.forSolveType(solveType));
    icon.setColorFilter(color, PorterDuff.Mode.SRC_IN);
    header.findViewById(R.id.headerTile).setBackground(wash(R.drawable.hero_glyph, color, TILE_ALPHA));
    return header;
  }

  /**
   * A wash of the kind's colour, built rather than tinted: a tint is composited SRC_IN, so it
   * would multiply this alpha by the drawable's own and land at a fraction of what it asks for.
   * Mutated, since the drawable's constant state is shared with every other row and screen.
   */
  private Drawable wash(int drawableId, int color, int alpha) {
    GradientDrawable shape = (GradientDrawable) ContextCompat.getDrawable(this, drawableId).mutate();
    shape.setColor(withAlpha(color, alpha));
    return shape;
  }

  private int withAlpha(int color, int alpha) {
    return (color & 0x00FFFFFF) | (alpha << 24);
  }

  private void actionSelected(int action, final int position) {
    if (action == ACTION_EDIT) {
      SolveType solveType = liSolveTypes.get(position);
      String solveTypeName = Utils.toSolveTypeLocalizedName(this, solveType.getName());
      String scrambleTypeName = (solveType.getScrambleType() != null) ? solveType.getScrambleType().getName() : null;
      SolveTypeAddDialog editDialog = SolveTypeAddDialog.newInstanceForEdit(curCubeType, position,
          solveTypeName, solveType.isBlind(), solveType.hasInspection(), scrambleTypeName,
          solveType.getQuickAction(), solveType.getMethodOverride(),
          solveType.getBlindMethodOverride());
      DialogUtils.showFragment(this, editDialog);
    } else if (action == ACTION_DELETE) {
      final SolveType solveType = liSolveTypes.get(position);
      String message = getString(R.string.delete_solve_type_confirmation,
          Utils.toSolveTypeLocalizedName(this, solveType.getName()));
      // The weekly plans go with their solve type, so the confirm says where that leaves them.
      final boolean carriesPlans = CoachPlans.carriedBy(solveType);
      final boolean another = CoachPlansGuard.anotherCanCarry(liSolveTypes, solveType);
      if (carriesPlans) {
        message += "\n\n" + getString(CoachPlansGuard.deleteWarning(another));
      }
      DialogUtils.showDestructiveConfirmDialog(this, R.string.delete_solve_type_title, message,
          carriesPlans ? CoachPlansGuard.deleteConfirm(another) : R.string.delete, R.string.cancel,
          new YesNoListener() {
            @Override
            public void onYes() {
              App.INSTANCE.getService().deleteSolveType(solveType, new DataCallback<Void>() {
                @Override
                public void onData(Void data) {
                  liSolveTypes.remove(solveType);
                  refreshList();
                  if (carriesPlans) {
                    CoachPlansGuard.movePlans(SolveTypesActivity.this, another);
                  }
                }
              });
            }
          });
    } else if (action == ACTION_CLEAR_HISTORY) {
      final SolveType solveType = liSolveTypes.get(position);
      String message = getString(R.string.clear_history_named_confirmation,
          Utils.toSolveTypeLocalizedName(this, solveType.getName()));
      DialogUtils.showDestructiveConfirmDialog(this, R.string.clear_history_title, message,
          R.string.delete, R.string.cancel, new YesNoListener() {
            @Override
            public void onYes() {
              App.INSTANCE.getService().deleteHistory(solveType, new DataCallback<Void>() {
                @Override
                public void onData(Void data) {
                }
              });
            }
          });
    } else if (action == ACTION_CREATESTEPS) {
      final SolveType solveType = liSolveTypes.get(position);
      // Steps of its own stop a solve type being read as CFOP, which the weekly plans need.
      if (CoachPlans.carriedBy(solveType) && CoachPlans.eligible(solveType)) {
        confirmPlansChange(solveType, new Runnable() {
          @Override
          public void run() {
            askForSteps(position);
          }
        });
      } else {
        askForSteps(position);
      }
    }
  }

  private void askForSteps(final int position) {
    App.INSTANCE.getService().getPagedHistory(liSolveTypes.get(position), TimesSort.TIMESTAMP, new DataCallback<SolveHistory>() {
      @Override
      public void onData(final SolveHistory data) {
        runOnUiThread(new Runnable() {
          @Override
          public void run() {
            if (data.getSolveTimes().isEmpty()) {
              DialogUtils.showFragment(SolveTypesActivity.this, AddStepsDialog.newInstance(position));
            } else {
              DialogUtils.showYesNoConfirmation(SolveTypesActivity.this, R.string.solvetype_has_times_addsteps, new YesNoListener() {
                @Override
                public void onYes() {
                  DialogUtils.showFragment(SolveTypesActivity.this, AddStepsDialog.newInstance(position));
                }
              });
            }
          }
        });
      }
    });
  }

  /**
   * Asks before a change that leaves the weekly plans' solve type unable to carry them: they move
   * or pause, and the confirm says which.
   */
  private void confirmPlansChange(SolveType solveType, final Runnable change) {
    boolean another = CoachPlansGuard.anotherCanCarry(liSolveTypes, solveType);
    DialogUtils.showConfirmCancelDialog(this, R.string.coach_guard_change_title,
        getString(CoachPlansGuard.changeWarning(another)), CoachPlansGuard.changeConfirm(another),
        R.string.cancel, new YesNoListener() {
          @Override
          public void onYes() {
            change.run();
          }
        });
  }

  @Override
  public boolean onCreateOptionsMenu(Menu menu) {
    getMenuInflater().inflate(R.menu.solvetypes_menu, menu);
    return true;
  }

  @Override
  public boolean onOptionsItemSelected(MenuItem item) {
    switch (item.getItemId()) {
      case R.id.itAdd:
        showAddDialog();
        break;
      case R.id.itSolveTypesHelp:
        DialogUtils.showFragment(this, new SolveTypesHelpDialog());
        break;
    }
    return super.onOptionsItemSelected(item);
  }

  @Override
  public void itemSelected(int id, int position) {
    if (position < 0 || position >= cubeTypes.size()) {
      finish();
      return;
    }
    setCubeType(cubeTypes.get(position));
  }

  private void setCubeType(CubeType cubeType) {
    curCubeType = cubeType;
    App.INSTANCE.getService().getSolveTypes(curCubeType, new DataCallback<List<SolveType>>() {
      @Override
      public void onData(List<SolveType> data) {
        liSolveTypes.clear();
        liSolveTypes.addAll(data);
        solveTypesLoaded = true;
        refreshList();
      }
    });
    setTitles();
  }

  @Override
  public boolean editField(int index, String name, Properties props) {
    name = name.trim();
    if (!checkSolveTypeName(name, index)) {
      return false;
    }
    final SolveType oldSolveType = liSolveTypes.get(index);
    boolean blindMode = Boolean.valueOf(props.getProperty(SolveTypeAddDialog.KEY_BLD, String.valueOf(false)));
    ScrambleType scrambleType = parseScrambleType(props);

    final SolveType updatedSolveType = new SolveType(oldSolveType.getId(), name, blindMode, scrambleType, oldSolveType.getCubeTypeId());
    updatedSolveType.setSteps(oldSolveType.getSteps());
    updatedSolveType.setInspection(parseInspection(props));
    updatedSolveType.setMethod(parseMethod(props));
    updatedSolveType.setBlindMethod(parseBlindMethod(props));
    updatedSolveType.setQuickAction(parseQuickAction(props));

    // An edit after which no weekly plan can be written for the type that carries them asks first.
    if (CoachPlans.carriedBy(oldSolveType) && CoachPlans.eligible(oldSolveType)
        && !CoachPlans.eligible(updatedSolveType)) {
      final boolean another = CoachPlansGuard.anotherCanCarry(liSolveTypes, oldSolveType);
      confirmPlansChange(oldSolveType, new Runnable() {
        @Override
        public void run() {
          update(index, oldSolveType, updatedSolveType, new Runnable() {
            @Override
            public void run() {
              CoachPlansGuard.movePlans(SolveTypesActivity.this, another);
            }
          });
        }
      });
    } else {
      update(index, oldSolveType, updatedSolveType, null);
    }
    return true;
  }

  /** @param then run once the edit is stored, off the main thread, or null */
  private void update(int index, SolveType oldSolveType, final SolveType updatedSolveType,
      final Runnable then) {
    // Toggling blind changes what the cached avg columns mean, so the service must recompute them.
    boolean blindChanged = oldSolveType.isBlind() != updatedSolveType.isBlind();
    liSolveTypes.set(index, updatedSolveType);

    // The method a type is read as, which the override may follow rather than name: changing the
    // override to what was already being followed is not a change and asks nothing.
    final int readBefore = readingName(oldSolveType);
    final int readAfter = readingName(updatedSolveType);

    App.INSTANCE.getService().updateSolveType(updatedSolveType, blindChanged, new DataCallback<Void>() {
      @Override
      public void onData(Void data) {
        refreshList();
        if (readBefore != readAfter) {
          offerToRereadSolves(updatedSolveType, readBefore, readAfter);
        }
        if (then != null) {
          then.run();
        }
      }
    });
  }

  /**
   * A solve type whose method changed has a history read under the old one. The sheet reads a solve
   * again whenever it opens, so it needs no help; the list's bars and the method figures are drawn
   * from what is stored, and only this brings those up to date.
   */
  private void offerToRereadSolves(final SolveType solveType, final int before, final int after) {
    App.INSTANCE.getService().getSmartcubeSolvesCount(solveType, new DataCallback<Integer>() {
      @Override
      public void onData(final Integer count) {
        if (count == null || count == 0) {
          return; // nothing a cube drove: there is nothing to read again
        }
        runOnUiThread(new Runnable() {
          @Override
          public void run() {
            if (!alive()) {
              return;
            }
            String message = getString(R.string.reread_solves_message, count, getString(before),
                getString(after));
            DialogUtils.showConfirmCancelDialog(SolveTypesActivity.this,
                R.string.reread_solves_title, message, R.string.reread_solves_confirm,
                R.string.reread_solves_cancel, new YesNoListener() {
                  @Override
                  public void onYes() {
                    rereadSolves(solveType);
                  }

                  @Override
                  public void onNo() {
                  }
                });
          }
        });
      }
    });
  }

  /**
   * Reads the whole history again and writes it in one go. Cancelable, because reading a long
   * history takes a while and a dialog that swallows back reads as the press having been missed —
   * and safe to cancel, since nothing is written until every solve has been read.
   */
  private void rereadSolves(final SolveType solveType) {
    if (rereading) {
      // One at a time: two runs would write the same history twice over. Said rather than simply
      // refused, since the run this stands aside for may have had its dialog dismissed long ago.
      DialogUtils.showInfoMessage(this, R.string.reread_solves_running);
      return;
    }
    rereading = true;
    final AtomicBoolean cancelled = new AtomicBoolean(false);
    final ProgressDialog progressDialog = new ProgressDialog(this);
    progressDialog.setMessage(getString(R.string.reread_solves_progress));
    // Counted rather than spun: the reading knows how many solves it has and how far along it is,
    // and a long history is long enough that a spinner reads as a screen that has stopped.
    progressDialog.setIndeterminate(false);
    progressDialog.setProgressStyle(ProgressDialog.STYLE_HORIZONTAL);
    progressDialog.setOnCancelListener(new DialogInterface.OnCancelListener() {
      @Override
      public void onCancel(DialogInterface dialog) {
        cancelled.set(true);
      }
    });
    progressDialog.show();

    App.INSTANCE.getService().getSmartcubeSolves(solveType, new DataCallback<List<SolveTime>>() {
      @Override
      public void onData(List<SolveTime> solves) {
        final List<SolveTime> rewritten = SolveReinterpreter.reread(solves,
            SolveTypeMethod.of(solveType), SolveTypeMethod.blindMethodOf(solveType),
            new SolveReinterpreter.Progress() {
              @Override
              public boolean onRead(int done, int total) {
                showProgress(progressDialog, done, total);
                return !cancelled.get();
              }
            });
        if (rewritten == null) {
          done(progressDialog);
          return; // stopped part way: the store is untouched, so there is nothing to undo
        }
        App.INSTANCE.getService().saveSmartcubeBreakdowns(rewritten, new DataCallback<Void>() {
          @Override
          public void onData(Void data) {
            done(progressDialog);
            runOnUiThread(new Runnable() {
              @Override
              public void run() {
                if (alive()) {
                  DialogUtils.showInfoMessage(SolveTypesActivity.this,
                      getString(R.string.reread_solves_done, rewritten.size()));
                }
              }
            });
          }
        });
      }
    });
  }

  /** The solves are read off the UI thread, so the bar counting them is reached from on it. */
  private void showProgress(final ProgressDialog progressDialog, final int done, final int total) {
    runOnUiThread(new Runnable() {
      @Override
      public void run() {
        if (progressDialog.isShowing()) {
          progressDialog.setMax(total);
          progressDialog.setProgress(done);
        }
      }
    });
  }

  /** The reading outlives the screen it was started from, so its dialog may already be gone. */
  private void done(final ProgressDialog progressDialog) {
    runOnUiThread(new Runnable() {
      @Override
      public void run() {
        rereading = false;
        if (progressDialog.isShowing() && alive()) {
          progressDialog.dismiss();
        }
      }
    });
  }

  private boolean alive() {
    return !isFinishing() && !isDestroyed();
  }

  // Resolves the dialog's chosen scramble type (KEY_SCRAMBLE_TYPE is a spinner position; 0 = none),
  // warming the random-state cache when a non-default type is first used.
  private ScrambleType parseScrambleType(Properties props) {
    int scrambleTypeIndex = Integer.parseInt(props.getProperty(SolveTypeAddDialog.KEY_SCRAMBLE_TYPE, String.valueOf(-1)));
    if (scrambleTypeIndex > 0) {
      ScrambleType scrambleType = curCubeType.getAvailableScrambleTypes()[scrambleTypeIndex];
      if (!scrambleType.isDefault()) {
        if (curCubeType.addUsedScrambleType(scrambleType)) {
          ScramblerService.INSTANCE.checkScrambleCaches();
        }
      }
      return scrambleType;
    }
    return null;
  }

  // Whether the timer inspects before this solve type's solves (a blind one never does, whatever is stored).
  private boolean parseInspection(Properties props) {
    return Boolean.valueOf(props.getProperty(SolveTypeAddDialog.KEY_INSPECTION, String.valueOf(true)));
  }

  // The method this solve type overrides the preferred one with (null to follow it).
  private CubeMethod parseMethod(Properties props) {
    return CubeMethod.fromCode(props.getProperty(SolveTypeAddDialog.KEY_METHOD, ""));
  }

  private BlindMethod parseBlindMethod(Properties props) {
    return BlindMethod.fromCode(props.getProperty(SolveTypeAddDialog.KEY_BLIND_METHOD, ""));
  }

  /** What a type's solves are read as, by name: a blind one's by how it shoots. */
  private static int readingName(SolveType solveType) {
    return solveType.isBlind() ? SolveTypeMethod.nameOf(SolveTypeMethod.blindMethodOf(solveType))
        : Utils.getMethodLabel(SolveTypeMethod.of(solveType));
  }

  // Which timer menu action the solve type overrides the default one with (null to follow it).
  private TimerQuickAction parseQuickAction(Properties props) {
    String id = props.getProperty(SolveTypeAddDialog.KEY_QUICK_ACTION, "");
    return id.isEmpty() ? null : TimerQuickAction.fromId(Integer.parseInt(id));
  }

  @Override
  public boolean createField(String name, Properties props) {
    name = name.trim();
    if (!checkSolveTypeName(name, null)) {
      return false;
    }
    boolean blindMode = Boolean.valueOf(props.getProperty(SolveTypeAddDialog.KEY_BLD, String.valueOf(false)));
    ScrambleType scrambleType = parseScrambleType(props);
    SolveType st = new SolveType(name, blindMode, scrambleType, curCubeType.getId());
    st.setInspection(parseInspection(props));
    st.setMethod(parseMethod(props));
    st.setBlindMethod(parseBlindMethod(props));
    st.setQuickAction(parseQuickAction(props));

    liSolveTypes.add(st);
    App.INSTANCE.getService().addSolveType(st, new DataCallback<Integer>() {
      @Override
      public void onData(Integer data) {
        refreshList();
      }
    });
    return true;
  }

  private boolean checkSolveTypeName(String name, Integer index) {
    if ("".equals(name)) {
      return false;
    }

    Character forbiddenChar = Utils.checkForForbiddenCharacters(name);
    if (forbiddenChar != null) {
      DialogUtils.showInfoMessage(this, getString(R.string.name_contains_forbidden_char, forbiddenChar));
      return false;
    }

//    if (Utils.isDefaultSolveTypeName(name)) {
//      DialogUtils.showInfoMessage(this, R.string.solve_type_name_reserved);
//      return false;
//    }

    for (int i = 0; i < liSolveTypes.size(); i++) {
      String solveTypeName = liSolveTypes.get(i).getName();
      for (String solveTypeNameVariant : App.INSTANCE.getDynamicTranslations().getSolveTypeNameVariants(solveTypeName)) {
        if (solveTypeNameVariant.equals(name)) {
          if (index == null || i != index) {
            DialogUtils.showInfoMessage(this, R.string.solve_type_already_exists);
            return false;
          } else {
            // The name was not changed, do nothing
            return true;
          }
        }
      }
    }
    return true;
  }

  @Override
  public void addSteps(final List<String> stepNames, final int pos) {
    // delete existing times (if there are some) before adding the steps
    App.INSTANCE.getService().deleteHistory(liSolveTypes.get(pos), new DataCallback<Void>() {
      @Override
      public void onData(Void data) {
        SolveTypeStep[] steps = new SolveTypeStep[stepNames.size()];
        for (int i = 0; i < stepNames.size(); i++) {
          SolveTypeStep step = new SolveTypeStep();
          step.setName(stepNames.get(i));
          steps[i] = step;
        }
        final SolveType solveType = liSolveTypes.get(pos);
        solveType.setSteps(steps);
        App.INSTANCE.getService().addSolveTypeSteps(solveType, new DataCallback<Void>() {
          @Override
          public void onData(Void data) {
            refreshList();
            if (CoachPlans.carriedBy(solveType)) {
              CoachPlansGuard.movePlans(SolveTypesActivity.this,
                  CoachPlansGuard.anotherCanCarry(liSolveTypes, solveType));
            }
          }
        });
      }
    });
  }

  private void refreshList() {
    runOnUiThread(new Runnable() {
      @Override
      public void run() {
        adapter.notifyDataSetChanged();
        if (!solveTypesLoaded) {
          return; // an empty list before the first load is "not read yet", not "none"
        }
        boolean empty = liSolveTypes.isEmpty();
        emptyView.setVisibility(empty ? View.VISIBLE : View.GONE);
        lvSolveTypes.setVisibility(empty ? View.GONE : View.VISIBLE);
      }
    });
  }

  private static class SolveTypeAction {
    private final int id;
    private final int labelId;
    private final int iconId;
    private final boolean danger;

    private SolveTypeAction(int id, int labelId, int iconId, boolean danger) {
      this.id = id;
      this.labelId = labelId;
      this.iconId = iconId;
      this.danger = danger;
    }
  }

  private static class ActionListAdapter extends ArrayAdapter<SolveTypeAction> {

    private ActionListAdapter(Context context, List<SolveTypeAction> actions) {
      super(context, R.layout.solvetype_action_item, actions);
    }

    public View getView(int position, View convertView, ViewGroup parent) {
      View view = convertView;
      if (view == null) {
        LayoutInflater inflater = (LayoutInflater) getContext().getSystemService(Context.LAYOUT_INFLATER_SERVICE);
        view = inflater.inflate(R.layout.solvetype_action_item, parent, false);
      }

      SolveTypeAction action = getItem(position);
      int color = ContextCompat.getColor(getContext(), action.danger ? R.color.danger_text : R.color.white);
      ImageView icon = (ImageView) view.findViewById(R.id.imgIcon);
      icon.setImageResource(action.iconId);
      icon.setColorFilter(color);
      TextView label = (TextView) view.findViewById(R.id.tvText);
      label.setText(action.labelId);
      label.setTextColor(color);
      return view;
    }
  }

  private class SolveTypeListAdapter extends ArrayAdapter<SolveType> {

    public SolveTypeListAdapter(Context context, int id, List<SolveType> list) {
      super(context, id, list);
    }

    public View getView(final int position, View convertView, ViewGroup parent) {
      View view = convertView;
      if (view == null) {
        LayoutInflater inflater = (LayoutInflater) getContext().getSystemService(Context.LAYOUT_INFLATER_SERVICE);
        view = inflater.inflate(R.layout.solvetypes_list_item, parent, false);
      }

      if (position >= 0 && position < liSolveTypes.size()) {
        SolveType solveType = liSolveTypes.get(position);
        if (solveType != null) {
          TextView tvName = (TextView) view.findViewById(R.id.tvSolveType);
          String solveTypeName = Utils.toSolveTypeLocalizedName(getContext(), solveType.getName());
          tvName.setText(solveTypeName);

          int color = ContextCompat.getColor(getContext(), SolveTypeIcons.colorForSolveType(solveType));
          ImageView icon = (ImageView) view.findViewById(R.id.imgSolveType);
          icon.setImageResource(SolveTypeIcons.forSolveType(solveType));
          icon.setColorFilter(color, PorterDuff.Mode.SRC_IN);
          view.findViewById(R.id.solveTypeTile)
              .setBackground(wash(R.drawable.hero_glyph, color, TILE_ALPHA));

          // The chip that names the kind wears the kind's colour; the rest stay neutral, since what
          // they say is not what the mark beside them is about.
          boolean anyChip = setChip(view, R.id.tvChipBlind, solveType.isBlind() ? getString(R.string.blind) : null);
          anyChip |= setChip(view, R.id.tvChipSteps,
              solveType.hasSteps() ? getString(R.string.solvetypes_steps_count, solveType.getSteps().length) : null);
          tintChip(view, R.id.tvChipBlind, color);
          tintChip(view, R.id.tvChipSteps, color);
          anyChip |= setChip(view, R.id.tvChipScramble, getScrambleTypeChip(solveType, solveTypeName));
          // Blind types never inspect, and the blind chip already says so.
          anyChip |= setChip(view, R.id.tvChipInspection,
              (!solveType.isBlind() && !solveType.hasInspection()) ? getString(R.string.solvetypes_no_inspection) : null);
          view.findViewById(R.id.chipRow).setVisibility(anyChip ? View.VISIBLE : View.GONE);
        }
      }
      return view;
    }

    // The add dialog names a new type after its scramble type, so skip the chip when it would just
    // repeat the name.
    private String getScrambleTypeChip(SolveType solveType, String solveTypeName) {
      ScrambleType scrambleType = solveType.getScrambleType();
      if (scrambleType == null || scrambleType.isDefault()) {
        return null;
      }
      String name = Utils.toScrambleTypeLocalizedName(getContext(), scrambleType);
      return name.equals(solveTypeName) ? null : name;
    }

    private boolean setChip(View row, int chipId, String text) {
      TextView chip = (TextView) row.findViewById(chipId);
      chip.setText(text);
      chip.setVisibility(text != null ? View.VISIBLE : View.GONE);
      return text != null;
    }

    private void tintChip(View row, int chipId, int color) {
      TextView chip = (TextView) row.findViewById(chipId);
      chip.setBackground(wash(R.drawable.row_chip, color, CHIP_ALPHA));
      chip.setTextColor(color);
    }
  }

}
