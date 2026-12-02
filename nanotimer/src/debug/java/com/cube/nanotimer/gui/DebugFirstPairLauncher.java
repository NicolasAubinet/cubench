package com.cube.nanotimer.gui;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

import com.cube.nanotimer.App;
import com.cube.nanotimer.drill.DrillSpec;
import com.cube.nanotimer.services.db.DataCallback;
import com.cube.nanotimer.vo.CubeType;
import com.cube.nanotimer.vo.SolveType;

import java.util.List;

/**
 * Debug builds only: opens the first-pair drill without a coach plan, on the 3x3 solve type named
 * by the "solveType" extra (default "Default"). {@code adb shell am start -n
 * com.cube.nanotimer.debug/com.cube.nanotimer.gui.DebugFirstPairLauncher}
 */
public class DebugFirstPairLauncher extends Activity {

  @Override
  protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    App.INSTANCE.setContext(this);
    String wanted = getIntent().getStringExtra("solveType");
    final String name = wanted == null ? "Default" : wanted;
    App.INSTANCE.getService().getSolveTypes(CubeType.THREE_BY_THREE, new DataCallback<List<SolveType>>() {
      @Override
      public void onData(List<SolveType> types) {
        SolveType pick = null;
        for (SolveType t : types) {
          if (name.equals(t.getName())) {
            pick = t;
          }
        }
        if (pick == null && !types.isEmpty()) {
          pick = types.get(0);
        }
        final SolveType solveType = pick;
        runOnUiThread(() -> {
          if (solveType != null) {
            Intent intent = new Intent(DebugFirstPairLauncher.this, FirstPairDrillActivity.class);
            intent.putExtra(FirstPairDrillActivity.EXTRA_SPEC,
                DrillSpec.firstPair("debug-first-pair", 20, 5, null).toJson());
            intent.putExtra(FirstPairDrillActivity.EXTRA_SOLVE_TYPE, solveType);
            startActivity(intent);
          }
          finish();
        });
      }
    });
  }
}
