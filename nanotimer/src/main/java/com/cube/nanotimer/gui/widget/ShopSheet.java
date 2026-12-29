package com.cube.nanotimer.gui.widget;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.fragment.app.FragmentManager;
import com.cube.nanotimer.Options;
import com.cube.nanotimer.R;
import com.cube.nanotimer.util.helper.DialogUtils;

/** Affiliate shops shared by the drawer and the smart cube introduction. */
public class ShopSheet extends NanoTimerBottomSheetFragment {

  private record Shop(String name, @DrawableRes int icon, @StringRes int region, String url,
                      int discount, @StringRes int offer) {}

  private static final Shop[] SHOPS = {
      new Shop("Speed\u200BCube\u200BShop", R.drawable.shop_speedcubeshop, R.string.shop_us,
          "https://speedcubeshop.com/CUBENCH", 5, R.string.shop_regular_price),
      new Shop("Cuboss", R.drawable.shop_cuboss, R.string.shop_sweden,
          "https://cuboss.com/cubench", 5, R.string.shop_storewide)
  };

  /** Only advertise a single percentage in the drawer when it applies to every shop. */
  public static int commonDiscount() {
    int discount = SHOPS[0].discount();
    for (Shop shop : SHOPS) {
      if (shop.discount() != discount) {
        return 0;
      }
    }
    return discount;
  }

  public static boolean noCubeYet() {
    return Options.INSTANCE.getSmartCubeLastId() == null;
  }

  public static void bindForNewcomer(View view, FragmentManager manager) {
    bind(view, manager);
    view.setVisibility(noCubeYet() ? View.VISIBLE : View.GONE);
  }

  static void bind(View view, FragmentManager manager) {
    view.setOnClickListener(v -> new ShopSheet().show(manager, "shops"));
  }

  @Override
  public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle state) {
    View sheet = inflater.inflate(R.layout.shop_sheet, container, false);
    sheet.findViewById(R.id.shopClose).setOnClickListener(v -> dismiss());
    ViewGroup rows = sheet.findViewById(R.id.shopRows);
    for (Shop shop : SHOPS) {
      View row = inflater.inflate(R.layout.shop_row, rows, false);
      ((ImageView) row.findViewById(R.id.shopIcon)).setImageResource(shop.icon());
      ((TextView) row.findViewById(R.id.shopName)).setText(shop.name());
      ((TextView) row.findViewById(R.id.shopRegion)).setText(shop.region());
      ((TextView) row.findViewById(R.id.shopOffer)).setText(getString(shop.offer(), shop.discount()));
      row.setOnClickListener(v -> open(shop));
      rows.addView(row);
    }
    return sheet;
  }

  private void open(Shop shop) {
    try {
      startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(shop.url())));
    } catch (ActivityNotFoundException e) {
      DialogUtils.showInfoMessage(requireContext(), R.string.shop_no_browser);
    }
  }
}
