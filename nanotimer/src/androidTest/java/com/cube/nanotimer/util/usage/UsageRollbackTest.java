package com.cube.nanotimer.util.usage;

import static org.junit.Assert.*;

import android.content.Context;
import android.content.ContextWrapper;
import android.content.SharedPreferences;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.runner.AndroidJUnit4;

import com.cube.nanotimer.Options;
import com.cube.nanotimer.vo.CubeMethod;

import java.io.File;

import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class UsageRollbackTest {
  private Context isolatedContext() {
    return new ContextWrapper(InstrumentationRegistry.getInstrumentation().getTargetContext()) {
      @Override
      public File getFilesDir() {
        return getDir("rollback_test", MODE_PRIVATE);
      }

      @Override
      public SharedPreferences getSharedPreferences(String name, int mode) {
        return super.getSharedPreferences("rollback_test_" + name, mode);
      }
    };
  }

  @Test
  public void methodsAdvanceIndependentlyAndOptingOutClearsThemTogether() {
    Context context = isolatedContext();
    Options options = Options.INSTANCE;
    options.setContext(context);
    try {
      options.clearUsageSharing();
      options.setUsageSharingOn(true);
      String id = options.getUsageSharingId();
      options.stepsReported(id, CubeMethod.ROUX, 42);
      assertEquals(42, options.lastStepSolve(CubeMethod.ROUX));
      assertTrue(options.lastStepSend(CubeMethod.ROUX) > 0);
      assertEquals(0, options.lastStepSend(CubeMethod.CFOP));
      options.stepsReported(id, CubeMethod.CFOP, 53);
      assertEquals(42, options.lastStepSolve(CubeMethod.ROUX));
      options.setUsageSharingOn(false);
      options.clearUsageSharing();
      options.setUsageSharingOn(true);
      assertNotEquals(id, options.getUsageSharingId());
      options.stepsReported(id, CubeMethod.ROUX, 64);
      for (CubeMethod method : CubeMethod.values()) {
        assertEquals(0, options.lastStepSend(method));
        assertEquals(0, options.lastStepSolve(method));
      }
    } finally {
      options.setContext(context.getApplicationContext());
    }
  }

  @Test
  public void onlyANewDownloadCanRestoreSupportAfterARollback() throws Exception {
    Context context = isolatedContext();
    String supported = "{\"usage_version\":3,\"cases\":{},"
        + "\"step_families\":{\"roux\":[\"fb\",\"sb\",\"cmll\",\"lse\"]}}";
    assertTrue(UsageShares.store(context, supported));
    assertFalse(UsageShares.methods(context).isEmpty());
    UsageShares.refusedSteps(context);
    UsageShares.load(context);
    assertTrue(UsageShares.methods(context).isEmpty());
    assertFalse(UsageShares.store(context, "invalid"));
    assertTrue(UsageShares.methods(context).isEmpty());
    assertTrue(UsageShares.store(context, "{\"cases\":{}}"));
    assertTrue(UsageShares.methods(context).isEmpty());
    assertTrue(UsageShares.store(context, supported));
    assertFalse(UsageShares.methods(context).isEmpty());
  }
}
