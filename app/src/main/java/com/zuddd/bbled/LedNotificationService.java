package com.zuddd.bbled;

import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Build;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

public class LedNotificationService extends NotificationListenerService {

    public static int activeLedColor = Color.TRANSPARENT;
    public static boolean hasUnreadMessage = false;

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        if (sbn == null || sbn.isOngoing()) return;
        String pkg = sbn.getPackageName();
        if (pkg == null) return;

        SharedPreferences prefs = getSharedPreferences(MainActivity.PREFS_NAME, MODE_PRIVATE);

        int color = Color.TRANSPARENT;
        if (pkg.equals("com.whatsapp") || pkg.equals("com.whatsapp.w4b")) {
            color = parseSafeColor(prefs.getString(MainActivity.KEY_COLOR_WA, "#00FF33"), "#00FF33");
        } else if (pkg.equals("com.google.android.gm")) {
            color = parseSafeColor(prefs.getString(MainActivity.KEY_COLOR_GMAIL, "#FF1111"), "#FF1111");
        } else if (pkg.equals("org.telegram.messenger")) {
            color = parseSafeColor(prefs.getString(MainActivity.KEY_COLOR_TG, "#00BFFF"), "#00BFFF");
        } else if (pkg.equals("com.google.android.apps.messaging") || pkg.equals("com.samsung.android.messaging")) {
            color = parseSafeColor(prefs.getString(MainActivity.KEY_COLOR_SMS, "#FFCC00"), "#FFCC00");
        }

        if (color != Color.TRANSPARENT) {
            activeLedColor = color;
            hasUnreadMessage = true;
            notifyOverlayUpdate();
        }
    }

    @Override
    public void onNotificationRemoved(StatusBarNotification sbn) {
        boolean stillHasTarget = false;
        StatusBarNotification[] activeList = getActiveNotifications();
        if (activeList != null) {
            for (StatusBarNotification active : activeList) {
                if (active == null || active.isOngoing()) continue;
                String pkg = active.getPackageName();
                if (pkg != null && (pkg.equals("com.whatsapp")
                        || pkg.equals("com.whatsapp.w4b")
                        || pkg.equals("com.google.android.gm")
                        || pkg.equals("org.telegram.messenger")
                        || pkg.equals("com.google.android.apps.messaging")
                        || pkg.equals("com.samsung.android.messaging"))) {
                    stillHasTarget = true;
                    break;
                }
            }
        }
        if (!stillHasTarget) {
            hasUnreadMessage = false;
            activeLedColor = Color.TRANSPARENT;
            notifyOverlayUpdate();
        }
    }

    private int parseSafeColor(String hex, String fallbackHex) {
        try {
            String clean = (hex == null || hex.trim().isEmpty()) ? fallbackHex : hex.trim();
            if (!clean.startsWith("#")) {
                clean = "#" + clean;
            }
            return Color.parseColor(clean);
        } catch (IllegalArgumentException e) {
            return Color.parseColor(fallbackHex);
        }
    }

    private void notifyOverlayUpdate() {
        Intent intent = new Intent(this, LedOverlayService.class);
        intent.setAction("UPDATE_LED");
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent);
        } else {
            startService(intent);
        }
    }
}
