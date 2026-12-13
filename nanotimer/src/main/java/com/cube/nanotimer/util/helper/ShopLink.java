package com.cube.nanotimer.util.helper;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.view.View;

/**
 * SpeedCubeShop's affiliate link: the shop recognises the path, gives the buyer 5% off and Cubench
 * a commission, with no code to type. Offered in the drawer to everyone, and beside the smart cube
 * pitch (news sheet, connect intro, the hub's example) to those who have no cube yet.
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
