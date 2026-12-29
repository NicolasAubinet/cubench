package com.cube.nanotimer.gui.widget;

import android.content.Context;
import android.widget.LinearLayout;

import com.cube.nanotimer.R;

/** Two, three or all four edges, shared by drill setup and scramble review. */
public final class CrossEdgePicker extends SegmentedControl {
  public interface OnTargetPicked {
    void onPicked(int edges);
  }

  public CrossEdgePicker(Context context, LinearLayout row, int edges, OnTargetPicked listener) {
    super(context, row, new String[] {context.getString(R.string.cross_edges, 2),
        context.getString(R.string.cross_edges, 3), context.getString(R.string.cross_edges, 4)},
        index -> listener.onPicked(index + 2));
    setSelection(edges - 2);
  }
}
