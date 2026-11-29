package com.cube.nanotimer.util.view;

import android.content.Context;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.LayerDrawable;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ImageSpan;
import androidx.core.content.ContextCompat;
import com.cube.nanotimer.R;
import com.cube.nanotimer.util.helper.Utils;
import com.cube.nanotimer.vo.SolveStep;
import com.cube.nanotimer.vo.SolveTypeStep;

/** How a breakdown names its steps and parts, wherever a solve's steps are written out. */
public final class BreakdownLabels {

  private BreakdownLabels() {
  }

  /**
   * A step's name: the method's, or the user's own on a solve type with its steps.
   *
   * @param userSteps the names of the solve type's own steps, or null for a step read by a method
   */
  public static String stepName(Context context, SolveStep step, int index, String[] userSteps) {
    if (userSteps == null) {
      String stoppedIn = Utils.toSmartCubeStoppedInCode(step);
      if (stoppedIn != null) { // the case itself goes in the chip beside it
        return context.getString(R.string.smartcube_step_unfinished_in,
            Utils.toSmartCubeStepLocalizedName(context, stoppedIn, 0));
      }
      String name = Utils.toSmartCubeStepLocalizedName(context, step.getName(), index);
      return step.isComplete() ? name : context.getString(R.string.smartcube_step_partial, name);
    }
    if (index < userSteps.length && userSteps[index] != null) {
      return userSteps[index];
    }
    return context.getString(R.string.breakdown_step) + " " + (index + 1);
  }

  /** The names of a solve type's own steps, as {@link #stepName} takes them; null for null. */
  public static String[] namesOf(SolveTypeStep[] userSteps) {
    if (userSteps == null) {
      return null;
    }
    String[] names = new String[userSteps.length];
    for (int i = 0; i < names.length; i++) {
      names[i] = userSteps[i].getName();
    }
    return names;
  }

  /**
   * A piece of the layers is labelled by the order it was built (pair 1, corner 4), so the colours
   * of its slot are what says <em>which</em> piece it was. Solves recorded before the slot was
   * stored simply keep the label.
   */
  public static CharSequence withSlotColors(Context context, String code, CharSequence label) {
    char[] faces = Utils.getSmartCubeSlotFaces(code);
    if (faces == null) {
      return label;
    }
    SpannableStringBuilder text = new SpannableStringBuilder(" ").append(label);
    text.setSpan(new ImageSpan(slotSwatch(context, faces), ImageSpan.ALIGN_BASELINE),
        0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    return text;
  }

  /** The slot's colours as one rectangle in as many bands as the piece has faces, two for an edge
   * or a pair, three for a corner, with the gap to the label built in so it stays a fixed size. */
  private static Drawable slotSwatch(Context context, char[] faces) {
    float density = context.getResources().getDisplayMetrics().density;
    int band = (int) (9 * density);
    int gap = (int) (7 * density);
    Drawable[] bands = new Drawable[faces.length];
    for (int face = 0; face < faces.length; face++) {
      bands[face] = new ColorDrawable(
          ContextCompat.getColor(context, Utils.getFaceColorRes(faces[face])));
    }
    LayerDrawable swatch = new LayerDrawable(bands);
    int width = band * faces.length + gap;
    for (int face = 0; face < faces.length; face++) {
      swatch.setLayerInset(face, band * face, 0, width - band * (face + 1), 0);
    }
    swatch.setBounds(0, 0, width, band);
    return swatch;
  }
}
