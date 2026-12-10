package com.zuddd.bbled;

import android.content.Intent;
import android.graphics.Color;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

public class LedNotificationService extends NotificationListenerService {

    public static int activeLedColor = Color.TRANSPARENT;
    public static boolean hasUnreadMessage = false;

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        if (sbn.isOngoing()) return;
        String pkg = sbn.getPackageName();

        int color = Color.TRANSPARENT;
        if (pkg.equals("com.whatsapp") || pkg.equals("com.whatsapp.w4b")) {
            color = Color.parseColor("#00FF33");
        } else if (pkg.equals("com.google.android.gm")) {
            color = Color.parseColor("#FF1111");
        } else if (pkg.equals("org.telegram.messenger")) {
            color = Color.parseColor("#00BFFF");
        } else if (pkg.equals("com.google.android.apps.messaging") || pkg.equals("com.samsung.android.messaging")) {
            color = Color.parseColor("#FFCC00");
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
                String pkg = active.getPackageName();
                if (!active.isOngoing() && (pkg.contains("whatsapp") || pkg.contains("gm") || pkg.contains("telegram") || pkg.contains("messaging"))) {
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

    private void notifyOverlayUpdate() {
        Intent intent = new Intent(this, LedOverlayService.class);
        intent.setAction("UPDATE_LED");
        startService(intent);
    }
}
