package com.cube.nanotimer.gui.widget;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.fragment.app.FragmentActivity;

import com.cube.nanotimer.R;
import com.cube.nanotimer.util.helper.DialogUtils;
import com.cube.nanotimer.util.helper.Utils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Locale;

/** The app's language: the flagged list Settings opens, and the restart a new pick needs. */
public final class LanguagePicker {

  private LanguagePicker() {
  }

  /** Opens the list on the language in use; the pick comes back to {@code handler} under {@code id}. */
  public static void show(FragmentActivity activity, int id, SelectionHandler handler) {
    ArrayList<String> items = new ArrayList<>(
        Arrays.asList(activity.getResources().getStringArray(R.array.languages)));
    ArrayList<Integer> flags = new ArrayList<>();
    for (int flag : Utils.languageFlags()) {
      flags.add(flag);
    }
    DialogUtils.showFragment(activity, SelectorFragmentDialog
        .newInstance(id, items, flags, null, true, handler)
        .setSelection(currentIndex(activity)));
  }

  /** The name of the language in use, in that language's own list, or null if it is none of them. */
  public static String currentName(Context context) {
    int index = currentIndex(context);
    return index < 0 ? null : context.getResources().getStringArray(R.array.languages)[index];
  }

  /** Saves the pick and restarts the app in it; the language already in use, or a cancel, does nothing. */
  public static void picked(Context context, int position) {
    String[] codes = context.getResources().getStringArray(R.array.language_codes);
    if (position < 0 || position >= codes.length) {
      return;
    }
    String localeCode = codes[position].isEmpty() ? null : codes[position];
    SharedPreferences prefs = context.getApplicationContext()
        .getSharedPreferences(Utils.LANGUAGE_PREFS_NAME, 0);
    if (!prefs.getString(Utils.LANGUAGE_PREF_KEY, "").equals(localeCode)) {
      // commit, not apply: the restart must read the new value
      prefs.edit().putString(Utils.LANGUAGE_PREF_KEY, localeCode).commit();
      Utils.restartApp(context.getApplicationContext());
    }
  }

  private static int currentIndex(Context context) {
    String current = context.getApplicationContext()
        .getSharedPreferences(Utils.LANGUAGE_PREFS_NAME, 0).getString(Utils.LANGUAGE_PREF_KEY, null);
    if (current == null) {
      current = Locale.getDefault().getLanguage();
    }
    String[] codes = context.getResources().getStringArray(R.array.language_codes);
    int exact = Arrays.asList(codes).indexOf(current);
    if (exact >= 0) {
      return exact;
    }
    String bare = current.replace('_', '-').split("-")[0];
    for (int i = 0; i < codes.length; i++) {
      if (codes[i].replace('_', '-').split("-")[0].equalsIgnoreCase(bare)) {
        return i;
      }
    }
    return -1;
  }
}
