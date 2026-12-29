package com.cube.nanotimer.gui.widget;

import android.content.Context;
import android.content.SharedPreferences;
import android.preference.PreferenceManager;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.ListPopupWindow;
import android.widget.TextView;

import androidx.appcompat.widget.AppCompatTextView;
import androidx.core.content.ContextCompat;

import com.cube.nanotimer.Options;
import com.cube.nanotimer.R;
import com.cube.nanotimer.smartcube.drill.CrossDrillSession;

/** The cross drill target shared by Drill Setup and every cross card in a Coach plan. */
public class CrossTargetSelector extends AppCompatTextView
    implements SharedPreferences.OnSharedPreferenceChangeListener {
  private static final String KEY = "cross_edges";
  private final String[] targets;
  private ListPopupWindow menu;
  private Runnable onChanged;

  public CrossTargetSelector(Context context, AttributeSet attrs) {
    super(context, attrs);
    targets = new String[] {context.getString(R.string.cross_any_edges, 2),
        context.getString(R.string.cross_any_edges, 3), context.getString(R.string.drill_title_cross),
        context.getString(R.string.drill_cross_pair)};
    setOnClickListener(v -> showMenu());
  }

  public static int target() {
    int edges = Options.INSTANCE.getDrillChoice(KEY, 4);
    return edges >= 2 && edges <= CrossDrillSession.WITH_PAIR ? edges : 4;
  }

  public void setOnTargetChanged(Runnable onChanged) {
    this.onChanged = onChanged;
  }

  @Override
  protected void onAttachedToWindow() {
    super.onAttachedToWindow();
    setText(targets[target() - 2]);
    PreferenceManager.getDefaultSharedPreferences(getContext())
        .registerOnSharedPreferenceChangeListener(this);
  }

  @Override
  protected void onDetachedFromWindow() {
    PreferenceManager.getDefaultSharedPreferences(getContext())
        .unregisterOnSharedPreferenceChangeListener(this);
    dismissMenu();
    super.onDetachedFromWindow();
  }

  @Override
  public void onSharedPreferenceChanged(SharedPreferences preferences, String key) {
    if ((Options.DRILL_CHOICE_KEY_PREFIX + KEY).equals(key)) {
      setText(targets[target() - 2]);
      if (onChanged != null) {
        onChanged.run();
      }
    }
  }

  public void dismissMenu() {
    if (menu != null) {
      menu.dismiss();
    }
  }

  private void showMenu() {
    menu = new ListPopupWindow(getContext());
    menu.setAnchorView(this);
    menu.setModal(true);
    int width = getWidth();
    for (String label : targets) {
      int textWidth = (int) Math.ceil(getPaint().measureText(label));
      width = Math.max(width, textWidth + getPaddingLeft() + getPaddingRight());
    }
    menu.setDropDownGravity(Gravity.END);
    menu.setWidth(Math.min(width, getRootView().getWidth()));
    menu.setBackgroundDrawable(ContextCompat.getDrawable(getContext(), R.drawable.dropdown_popup));
    menu.setAdapter(new ArrayAdapter<String>(getContext(), R.layout.drill_cross_target,
        android.R.id.text1, targets) {
      @Override
      public View getView(int position, View convertView, ViewGroup parent) {
        View row = super.getView(position, convertView, parent);
        TextView label = row.findViewById(android.R.id.text1);
        label.setTextColor(ContextCompat.getColor(getContext(),
            position + 2 == target() ? R.color.lightblue : R.color.white));
        return row;
      }
    });
    menu.setOnItemClickListener((parent, view, position, id) -> {
      menu.dismiss();
      Options.INSTANCE.setDrillChoice(KEY, position + 2);
    });
    menu.show();
  }
}
