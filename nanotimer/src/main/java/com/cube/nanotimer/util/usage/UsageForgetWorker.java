package com.cube.nanotimer.util.usage;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import java.io.IOException;
import java.util.concurrent.ExecutionException;

/** Asks the service to delete what it holds under a sharing id, until it has said yes. */
public final class UsageForgetWorker extends Worker {

  public UsageForgetWorker(@NonNull Context context, @NonNull WorkerParameters parameters) {
    super(context, parameters);
  }

  @NonNull
  @Override
  public Result doWork() {
    String sharingId = getInputData().getString(UsageSharing.SHARING_ID);
    UsageClient client = UsageClient.configured(getApplicationContext());
    if (sharingId == null || client == null) {
      return Result.success();
    }
    try {
      boolean followUp = getInputData().getBoolean(UsageSharing.FOLLOW_UP, false);
      UsageReport.Forget answer = client.forget(sharingId, followUp);
      if (answer == UsageReport.Forget.FOLLOW_UP) {
        UsageSharing.enqueueForget(getApplicationContext(), sharingId, true).getResult().get();
      }
      return answer == UsageReport.Forget.RETRY ? Result.retry() : Result.success();
    } catch (IOException | ExecutionException e) {
      return Result.retry();
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      return Result.retry();
    }
  }
}
