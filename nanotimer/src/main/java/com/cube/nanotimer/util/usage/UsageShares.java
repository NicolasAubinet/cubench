package com.cube.nanotimer.util.usage;

import android.content.Context;
import android.content.pm.PackageManager;

import com.cube.nanotimer.R;
import com.cube.nanotimer.smartcube.step.CaseAlgorithms;
import com.cube.nanotimer.smartcube.step.UsageFigures;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The usage figures the case popup and the drill's choose step order algorithms by, as the coach
 * service publishes them ({@code GET /v1/usage/shares}): kept in a file, fetched at most weekly.
 *
 * <p>Two sources, the newer wins: the last download, and a snapshot bundled in the APK at release
 * ({@value #ASSET}, optional), which a fresh install starts from. A download older than the app's
 * last update loses to the bundled one.
 *
 * <p>Fetching sends nothing but the request: no sharing id, no Coach ID.
 */
public final class UsageShares {

  static final String FILE = "usage_shares.json";
  static final String ASSET = "usage_shares.json";
  private static final String CAPABILITIES = "usage_capabilities";
  private static final String V3_REFUSED = "v3_refused";
  /** Larger than any snapshot the service can publish; a bigger answer is not read. */
  private static final int MAX_BYTES = 2 * 1024 * 1024;

  private static final Object LOCK = new Object();
  private static boolean downloaded;
  private static volatile Snapshot current;

  static final class Snapshot {
    final UsageFigures figures;
    final Map<String, Double> cfop;
    final int version;

    Snapshot(UsageFigures figures, JSONObject root) {
      this.figures = figures;
      cfop = readCfop(root.optJSONObject("cfop"));
      version = root.optInt("usage_version", 2);
    }
  }

  public static Map<String, Double> cfop() {
    Snapshot snapshot = current;
    return snapshot == null ? null : snapshot.cfop;
  }

  static boolean acceptsCfop(Context context) {
    // WorkManager may start a process without launching the GUI.
    if (current == null) {
      load(context);
    }
    synchronized (LOCK) {
      return current != null && current.version >= UsageReport.CFOP_VERSION
          && !context.getSharedPreferences(CAPABILITIES, Context.MODE_PRIVATE)
              .getBoolean(V3_REFUSED, false);
    }
  }

  static void refusedCfop(Context context) {
    synchronized (LOCK) {
      context.getSharedPreferences(CAPABILITIES, Context.MODE_PRIVATE)
          .edit().putBoolean(V3_REFUSED, true).commit();
    }
  }

  private static Map<String, Double> readCfop(JSONObject json) {
    if (json == null || !(json.opt("users") instanceof Integer)
        || json.optInt("users") < UsageFigures.CASE_FLOOR) {
      return null;
    }
    Map<String, Double> split = new LinkedHashMap<>();
    double total = 0;
    for (String code : new String[] {"cross", "f2l", "oll", "pll"}) {
      Object value = json.opt(code);
      if (!(value instanceof Number)) {
        return null;
      }
      double percent = ((Number) value).doubleValue();
      if (percent <= 0 || percent >= 100) {
        return null;
      }
      split.put(code, percent / 100);
      total += percent;
    }
    return Math.abs(total - 100) < 0.003 ? Collections.unmodifiableMap(split) : null;
  }

  private UsageShares() {
  }

  /** Reads the newest snapshot into {@link CaseAlgorithms}. Blocks: off the main thread. */
  public static void load(Context context) {
    File file = new File(context.getFilesDir(), FILE);
    boolean fresh = file.exists() && file.lastModified() >= lastUpdate(context);
    Snapshot snapshot = fresh ? snapshot(readFile(file)) : null;
    if (snapshot == null) {
      snapshot = snapshot(readAsset(context));
    }
    if (snapshot == null && !fresh) {
      snapshot = snapshot(readFile(file));
    }
    synchronized (LOCK) {
      if (snapshot != null && !downloaded) { // a download while this read is newer than it
        current = snapshot;
        CaseAlgorithms.setUsage(snapshot.figures);
      }
    }
  }

  /** A share as a row shows it: whole percent, and under one percent as such rather than as 0. */
  public static String label(Context context, float share) {
    int rounded = Math.round(share);
    return rounded < 1 ? context.getString(R.string.case_algorithm_share_small)
        : context.getString(R.string.case_algorithm_share, rounded);
  }

  /** Keeps a downloaded snapshot and shows it at once. False when it does not read. */
  static boolean store(Context context, String text) throws IOException {
    Snapshot snapshot = snapshot(text);
    if (snapshot == null) {
      return false;
    }
    File file = new File(context.getFilesDir(), FILE);
    File part = new File(context.getFilesDir(), FILE + ".part");
    try (FileOutputStream out = new FileOutputStream(part)) {
      out.write(text.getBytes(StandardCharsets.UTF_8));
    }
    if (!part.renameTo(file)) {
      part.delete();
      throw new IOException("could not keep " + FILE);
    }
    synchronized (LOCK) {
      downloaded = true;
      current = snapshot;
      context.getSharedPreferences(CAPABILITIES, Context.MODE_PRIVATE)
          .edit().remove(V3_REFUSED).commit();
      CaseAlgorithms.setUsage(snapshot.figures);
    }
    return true;
  }

  /**
   * The service's snapshot, {@code {"cases": {"pll_t": {"users": 120, "algorithms": [{"moves":
   * "...", "share": 61.5}]}}}}, or null when it does not read. A malformed case is skipped.
   */
  static UsageFigures parse(String text) {
    Snapshot snapshot = snapshot(text);
    return snapshot == null ? null : snapshot.figures;
  }

  static Snapshot snapshot(String text) {
    if (text == null) {
      return null;
    }
    try {
      JSONObject root = new JSONObject(text);
      JSONObject all = root.getJSONObject("cases");
      Map<String, UsageFigures.Case> cases = new LinkedHashMap<String, UsageFigures.Case>();
      for (Iterator<String> codes = all.keys(); codes.hasNext(); ) {
        String code = codes.next();
        JSONObject one = all.optJSONObject(code);
        JSONArray rows = one == null ? null : one.optJSONArray("algorithms");
        if (rows == null) {
          continue;
        }
        List<UsageFigures.Share> shares = new ArrayList<UsageFigures.Share>();
        for (int i = 0; i < rows.length(); i++) {
          JSONObject row = rows.optJSONObject(i);
          String moves = row == null ? null : row.optString("moves", null);
          double share = row == null ? Double.NaN : row.optDouble("share", Double.NaN);
          if (moves != null && share >= 0 && share <= 100) {
            shares.add(new UsageFigures.Share(moves, (float) share));
          }
        }
        cases.put(code, new UsageFigures.Case(one.optInt("users", 0), shares));
      }
      return new Snapshot(new UsageFigures(cases), root);
    } catch (JSONException e) {
      return null;
    }
  }

  static String read(InputStream in) throws IOException {
    try (InputStream stream = in) {
      ByteArrayOutputStream bytes = new ByteArrayOutputStream();
      byte[] buffer = new byte[8192];
      for (int read; (read = stream.read(buffer)) != -1; ) {
        bytes.write(buffer, 0, read);
        if (bytes.size() > MAX_BYTES) {
          throw new IOException("usage snapshot too large");
        }
      }
      return bytes.toString(StandardCharsets.UTF_8.name());
    }
  }

  private static String readFile(File file) {
    try {
      return read(new FileInputStream(file));
    } catch (IOException e) {
      return null;
    }
  }

  private static String readAsset(Context context) {
    try {
      return read(context.getAssets().open(ASSET));
    } catch (IOException e) {
      return null; // none bundled
    }
  }

  private static long lastUpdate(Context context) {
    try {
      return context.getPackageManager().getPackageInfo(context.getPackageName(), 0).lastUpdateTime;
    } catch (PackageManager.NameNotFoundException e) {
      return 0;
    }
  }
}
