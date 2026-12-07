package com.minimal.carlauncher;

import android.content.Context;
import android.content.SharedPreferences;

public final class PrefsHelper {
    private static final String PREFS_NAME = "minimal_car_launcher_prefs";
    public static final String KEY_RADIO_PKG = "pinned_radio_pkg";
    public static final String KEY_NAV_PKG = "pinned_nav_pkg";

    private PrefsHelper() {}

    public static String getPinnedPackage(Context context, String key) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        return prefs.getString(key, null);
    }

    public static void setPinnedPackage(Context context, String key, String packageName) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        prefs.edit().putString(key, packageName).apply();
    }
}
