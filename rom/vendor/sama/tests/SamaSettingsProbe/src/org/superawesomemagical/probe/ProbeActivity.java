/*
 * Copyright (C) 2026 SuperAwesomeMagicalMobile
 * SPDX-License-Identifier: Apache-2.0
 */

package org.superawesomemagical.probe;

import android.app.Activity;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.util.Log;

/** Tries to read sama_* settings the ways an app could, and logs what it got. */
public class ProbeActivity extends Activity {
    private static final String TAG = "SamaProbe";
    private static final String[] GLOBAL = {"sama_auto_reboot_hours", "sama_hide_debug_packages"};
    private static final String[] SECURE = {"sama_wifi_custom_macs"};

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        for (String name : GLOBAL) {
            report("global get " + name, () -> Settings.Global.getString(getContentResolver(), name));
        }
        for (String name : SECURE) {
            report("secure get " + name, () -> Settings.Secure.getString(getContentResolver(), name));
        }
        report("global list", () -> listSama(Settings.Global.CONTENT_URI));
        report("secure list", () -> listSama(Settings.Secure.CONTENT_URI));
        report("control: global airplane_mode_on",
                () -> Settings.Global.getString(getContentResolver(), Settings.Global.AIRPLANE_MODE_ON));
        finish();
    }

    private String listSama(Uri uri) {
        StringBuilder found = new StringBuilder();
        try (Cursor c = getContentResolver().query(uri, new String[] {"name"}, null, null, null)) {
            if (c == null) return "null cursor";
            while (c.moveToNext()) {
                String n = c.getString(0);
                if (n != null && n.startsWith("sama_")) found.append(n).append(' ');
            }
        }
        return found.length() == 0 ? "no sama_ rows" : found.toString().trim();
    }

    private interface Read { String get() throws Exception; }

    private void report(String what, Read read) {
        try {
            Log.i(TAG, what + " -> READ: " + read.get());
        } catch (SecurityException e) {
            Log.i(TAG, what + " -> DENIED");
        } catch (Exception e) {
            Log.i(TAG, what + " -> ERROR " + e);
        }
    }
}
