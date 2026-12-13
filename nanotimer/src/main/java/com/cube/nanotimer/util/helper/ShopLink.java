package com.cube.nanotimer.util.helper;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.view.View;

import com.cube.nanotimer.Options;

/**
 * SpeedCubeShop's affiliate link: the shop recognises the path, gives the buyer 5% off and Cubench
 * a commission, with no code to type (items already on sale don't take it). Offered in the drawer
 * to everyone; beside the smart cube pitch (news sheet, connect intro and scan, the hub's example)
 * only until a cube has ever been connected, which the saved last cube id records.
 */
public final class ShopLink {

  public static final String URL = "https://speedcubeshop.com/CUBENCH";

  private ShopLink() {
  }

  public static void open(Context context) {
    try {
      context.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(URL)));
    } catch (ActivityNotFoundException e) {
      // No browser on the device: nothing to open it in.
    }
  }

  /** Whether no smart cube was ever connected to the app: the pitch's shop line is for them. */
  public static boolean noCubeYet() {
    return Options.INSTANCE.getSmartCubeLastId() == null;
  }

  /** Binds the pitch's shop line, shown only while {@link #noCubeYet()}. */
  public static void bindForNewcomer(View view) {
    bind(view);
    view.setVisibility(noCubeYet() ? View.VISIBLE : View.GONE);
  }

  /** Makes a view open the shop when tapped. */
  public static void bind(View view) {
    view.setOnClickListener(new View.OnClickListener() {
      @Override
      public void onClick(View v) {
        open(v.getContext());
      }
    });
  }
}
