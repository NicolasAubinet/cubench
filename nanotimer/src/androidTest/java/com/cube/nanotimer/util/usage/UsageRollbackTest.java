package com.cube.nanotimer.util.usage;

import static org.junit.Assert.*;

import android.content.Context;
import android.content.ContextWrapper;
import android.content.SharedPreferences;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.runner.AndroidJUnit4;

import java.io.File;

import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class UsageRollbackTest {
  @Test
  public void onlyANewDownloadCanRestoreSupportAfterARollback() throws Exception {
    Context context = new ContextWrapper(InstrumentationRegistry.getInstrumentation().getTargetContext()) {
      @Override
      public File getFilesDir() {
        return getDir("rollback_test", MODE_PRIVATE);
      }

      @Override
      public SharedPreferences getSharedPreferences(String name, int mode) {
        return super.getSharedPreferences("rollback_test_" + name, mode);
      }
    };
    String supported = "{\"usage_version\":3,\"cases\":{}}";
    assertTrue(UsageShares.store(context, supported));
    assertTrue(UsageShares.acceptsCfop(context));
    UsageShares.refusedCfop(context);
    UsageShares.load(context);
    assertFalse(UsageShares.acceptsCfop(context));
    assertFalse(UsageShares.store(context, "invalid"));
    assertFalse(UsageShares.acceptsCfop(context));
    assertTrue(UsageShares.store(context, "{\"cases\":{}}"));
    assertFalse(UsageShares.acceptsCfop(context));
    assertTrue(UsageShares.store(context, supported));
    assertTrue(UsageShares.acceptsCfop(context));
  }
}
