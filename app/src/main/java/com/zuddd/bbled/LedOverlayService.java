package com.zuddd.bbled;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import java.util.Random;

public class LedOverlayService extends Service {

    private static final String DEFAULT_STANDBY_HEX = "#00AA22";

    private WindowManager windowManager;
    private LedCanvasView ledView;
    private boolean isOverlayShowing = false;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private int blinkStep = 0;
    private boolean ledStateOn = false;
    private int offsetX = 0;
    private int offsetY = 0;
    private int ledPositionIndex = 0;
    private int standbyColor = Color.parseColor(DEFAULT_STANDBY_HEX);
    private final Random random = new Random();

    private final BroadcastReceiver screenReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent == null) return;
            String action = intent.getAction();
            if (Intent.ACTION_SCREEN_OFF.equals(action)) {
                reloadSettingsFromPrefs();
                showLedOverlay();
            } else if (Intent.ACTION_SCREEN_ON.equals(action) || Intent.ACTION_USER_PRESENT.equals(action)) {
                hideLedOverlay();
            }
        }
    };

    private final Runnable blinkRunnable = new Runnable() {
        @Override
        public void run() {
            if (!isOverlayShowing) return;

            boolean isMessage = LedNotificationService.hasUnreadMessage;
            long nextDelay;

            switch (blinkStep) {
                case 0:
                    ledStateOn = true;
                    offsetX = random.nextInt(16) - 8;
                    offsetY = random.nextInt(16) - 8;
                    nextDelay = isMessage ? 140L : 130L;
                    blinkStep = 1;
                    break;

                case 1:
                    ledStateOn = false;
                    nextDelay = isMessage ? 140L : 140L;
                    blinkStep = 2;
                    break;

                case 2:
                    ledStateOn = true;
                    nextDelay = isMessage ? 140L : 130L;
                    blinkStep = 3;
                    break;

                case 3:
                default:
                    ledStateOn = false;
                    nextDelay = isMessage ? 1200L : 1200L;
                    blinkStep = 0;
                    break;
            }

            if (ledView != null) {
                ledView.invalidate();
            }

            handler.postDelayed(this, nextDelay);
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        startForegroundNotification();
        reloadSettingsFromPrefs();
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);

        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_SCREEN_OFF);
        filter.addAction(Intent.ACTION_SCREEN_ON);
        filter.addAction(Intent.ACTION_USER_PRESENT);
        registerReceiver(screenReceiver, filter);
    }

    private void reloadSettingsFromPrefs() {
        SharedPreferences prefs = getSharedPreferences(MainActivity.PREFS_NAME, MODE_PRIVATE);
        ledPositionIndex = prefs.getInt(MainActivity.KEY_POS, 0);
        String hex = prefs.getString(MainActivity.KEY_COLOR_STANDBY, DEFAULT_STANDBY_HEX);
        standbyColor = parseSafeColor(hex, DEFAULT_STANDBY_HEX);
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

    private void resetBlinkCycle() {
        handler.removeCallbacks(blinkRunnable);
        blinkStep = 0;
        ledStateOn = false;
        handler.post(blinkRunnable);
    }

    private void showLedOverlay() {
        if (isOverlayShowing || windowManager == null) return;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
            return;
        }

        try {
            ledView = new LedCanvasView(this);
            int layoutFlag = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                    ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                    : WindowManager.LayoutParams.TYPE_PHONE;

            WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT,
                    layoutFlag,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                            | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                            | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                            | WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED,
                    PixelFormat.OPAQUE
            );
            params.gravity = Gravity.TOP | Gravity.START;

            windowManager.addView(ledView, params);
            isOverlayShowing = true;
            resetBlinkCycle();
        } catch (Exception e) {
            isOverlayShowing = false;
            ledView = null;
        }
    }

    private void hideLedOverlay() {
        handler.removeCallbacks(blinkRunnable);
        if (isOverlayShowing && ledView != null && windowManager != null) {
            try {
                windowManager.removeView(ledView);
            } catch (Exception ignored) {
            }
            ledView = null;
            isOverlayShowing = false;
        }
    }

    private void startForegroundNotification() {
        String channelId = "zuddd_led_channel";
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && nm != null) {
            NotificationChannel channel = new NotificationChannel(
                    channelId, "Zuddd BB LED Service", NotificationManager.IMPORTANCE_LOW);
            nm.createNotificationChannel(channel);
        }

        Notification.Builder builder = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(this, channelId)
                : new Notification.Builder(this);

        Notification notification = builder
                .setContentTitle("Zuddd BB LED Aktif")
                .setContentText("Memantau status standby & pesan masuk")
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .build();
        startForeground(101, notification);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        startForegroundNotification();
        reloadSettingsFromPrefs();
        if (intent != null) {
            String action = intent.getAction();
            if ("TEST_LED".equals(action)) {
                if (!isOverlayShowing) {
                    showLedOverlay();
                } else {
                    resetBlinkCycle();
                }
            } else if ("UPDATE_LED".equals(action) && isOverlayShowing) {
                resetBlinkCycle();
            }
        }
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        try {
            unregisterReceiver(screenReceiver);
        } catch (Exception ignored) {
        }
        hideLedOverlay();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private class LedCanvasView extends View {
        private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        public LedCanvasView(Context context) {
            super(context);
        }

        private int getActualWidth() {
            int w = getWidth();
            if (w > 0) return w;
            DisplayMetrics dm = getResources().getDisplayMetrics();
            return dm.widthPixels;
        }

        private float resolveCenterX(int width) {
            switch (ledPositionIndex) {
                case 1:
                    return 120f + offsetX;          // Kiri Atas
                case 2:
                    return (width / 2f) + offsetX;  // Tengah Atas
                case 0:
                default:
                    return width - 120f + offsetX;  // Kanan Atas
            }
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            canvas.drawColor(Color.BLACK);

            if (!ledStateOn) return;

            int color = LedNotificationService.hasUnreadMessage
                    ? LedNotificationService.activeLedColor
                    : standbyColor;

            float cx = resolveCenterX(getActualWidth());
            float cy = 120f + offsetY;

            glowPaint.setColor(color);
            glowPaint.setAlpha(70);
            canvas.drawCircle(cx, cy, 26f, glowPaint);

            dotPaint.setColor(color);
            dotPaint.setAlpha(255);
            canvas.drawCircle(cx, cy, 12f, dotPaint);
        }
    }
}
