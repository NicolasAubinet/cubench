package com.cube.nanotimer.util.usage;

import android.content.Context;

import androidx.work.BackoffPolicy;
import androidx.work.Constraints;
import androidx.work.Data;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.ExistingWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.Operation;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;

import com.cube.nanotimer.Options;
import com.cube.nanotimer.cube.SmartCubeGate;

import java.util.concurrent.TimeUnit;

/**
 * Community statistics sharing, as the rest of the app sees it: when the daily send runs, and what
 * turning it off does.
 *
 * <p>Smart-cube users only: nothing is scheduled, and so nothing is ever sent, until a cube has
 * connected. On by default; the smart-cube settings turn it off.
 */
public final class UsageSharing {

  private static final String DAILY = "usage_daily";
  private static final String WEEKLY = "usage_shares_weekly";
  private static final String FORGET_PREFIX = "usage_forget_";
  static final String SHARING_ID = "sharing_id";
  static final String FOLLOW_UP = "follow_up";
  private static final long BACKOFF_MINUTES = 30;

  private UsageSharing() {
  }

  /** Whether this install shares: a smart-cube user, sharing on, in a build that has the coach. */
  public static boolean isActive(Context context) {
    return isOffered(context) && Options.INSTANCE.isUsageSharingOn()
        && Options.INSTANCE.getSmartCubeLastId() != null;
  }

  /** Whether this build can share at all, which is when the settings show the switch. */
  public static boolean isOffered(Context context) {
    return SmartCubeGate.ENABLED && UsageClient.configured(context) != null;
  }

  /**
   * Keeps the daily send in place while sharing is active, and the weekly download of the figures
   * for any smart-cube user, sharing or not. At app start and on a connection.
   */
  public static void schedule(Context context) {
    if (isOffered(context) && Options.INSTANCE.getSmartCubeLastId() != null) {
      WorkManager.getInstance(context.getApplicationContext()).enqueueUniquePeriodicWork(WEEKLY,
          ExistingPeriodicWorkPolicy.KEEP,
          new PeriodicWorkRequest.Builder(UsageSharesWorker.class, 7, TimeUnit.DAYS)
              .setConstraints(online())
              .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, BACKOFF_MINUTES, TimeUnit.MINUTES)
              .build());
    }
    if (!isActive(context)) {
      return;
    }
    WorkManager.getInstance(context.getApplicationContext()).enqueueUniquePeriodicWork(DAILY,
        ExistingPeriodicWorkPolicy.KEEP,
        new PeriodicWorkRequest.Builder(UsageWorker.class, 1, TimeUnit.DAYS)
            .setConstraints(online())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, BACKOFF_MINUTES, TimeUnit.MINUTES)
            .build());
  }

  /** The switch was turned on again: a new sharing id starts with the next send. */
  public static void turnedOn(Context context) {
    schedule(context);
  }

  /**
   * The switch was turned off: the daily send stops, the service is asked to delete what it holds
   * under this install's sharing id (tried until it goes through), and the id is forgotten here.
   */
  public static void turnedOff(Context context) {
    WorkManager manager = WorkManager.getInstance(context.getApplicationContext());
    manager.cancelUniqueWork(DAILY);
    String sharingId = Options.INSTANCE.peekUsageSharingId();
    Options.INSTANCE.clearUsageSharing();
    if (sharingId != null) { // otherwise nothing was ever sent under one
      forget(context, sharingId);
    }
  }

  /** Asks the service to delete what it holds under an id, tried until it goes through. */
  static void forget(Context context, String sharingId) {
    enqueueForget(context, sharingId, false);
  }

  static Operation enqueueForget(Context context, String sharingId, boolean followUp) {
    OneTimeWorkRequest.Builder request = new OneTimeWorkRequest.Builder(UsageForgetWorker.class)
        .setConstraints(online())
        .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, BACKOFF_MINUTES, TimeUnit.MINUTES)
        .setInputData(new Data.Builder().putString(SHARING_ID, sharingId)
            .putBoolean(FOLLOW_UP, followUp).build());
    if (followUp) {
      // An old server can delete zero rows while the very first upload is still buffered for 48h.
      request.setInitialDelay(49, TimeUnit.HOURS);
    }
    // Keep an immediate repeat after an in-flight upload independent of any delayed cleanup.
    return WorkManager.getInstance(context.getApplicationContext()).enqueueUniqueWork(
        FORGET_PREFIX + (followUp ? "legacy_" : "") + sharingId,
        followUp ? ExistingWorkPolicy.KEEP : ExistingWorkPolicy.APPEND_OR_REPLACE, request.build());
  }

  private static Constraints online() {
    return new Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build();
  }
}
