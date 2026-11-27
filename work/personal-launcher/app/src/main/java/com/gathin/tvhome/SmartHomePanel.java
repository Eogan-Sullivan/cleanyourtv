package com.gathin.tvhome;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;

/** Opens the same Google TV Home panel as the remote's Quick Settings tile. */
final class SmartHomePanel {
    private static final String OPEN_SMART_HOME =
            "com.google.android.libraries.tv.smarthome.intent.action.OPEN_SMART_HOME";
    private static final String GOOGLE_TV_AMBIENT = "com.google.android.apps.tv.dreamx";

    private SmartHomePanel() { }

    static void show(Activity activity) {
        Intent intent = new Intent(OPEN_SMART_HOME)
                .setPackage(GOOGLE_TV_AMBIENT)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            activity.startActivity(intent);
        } catch (ActivityNotFoundException | SecurityException unavailable) {
            new AlertDialog.Builder(activity)
                    .setTitle("Google Home")
                    .setMessage("Open Quick Settings with the remote’s Settings button, then select Home.")
                    .setPositiveButton(android.R.string.ok, null)
                    .show();
        }
    }
}
