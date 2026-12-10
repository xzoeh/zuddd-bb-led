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
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import java.util.Random;

public class LedOverlayService extends Service {

    private WindowManager windowManager;
    private LedCanvasView ledView;
    private boolean isOverlayShowing = false;

    private final Handler handler = new Handler(Looper.getMainLooper());
    // 0: nyala blink 1, 1: mati jeda pendek, 2: nyala blink 2, 3: mati jeda panjang
    private int blinkStep = 0;
    private boolean ledStateOn = false;
    private int offsetX = 0;
    private int offsetY = 0;
    private int ledPositionIndex = 0;
    private final Random random = new Random();

    private final BroadcastReceiver screenReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent == null) return;
            String action = intent.getAction();
            if (Intent.ACTION_SCREEN_OFF.equals(action)) {
                reloadPositionFromPrefs();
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
                    // Kedipan pertama nyala
                    ledStateOn = true;
                    offsetX = random.nextInt(16) - 8;
                    offsetY = random.nextInt(16) - 8;
                    nextDelay = isMessage ? 140L : 110L;
                    blinkStep = 1;
                    break;

                case 1:
                    // Jeda mati singkat sebelum kedipan kedua
                    ledStateOn = false;
                    nextDelay = isMessage ? 140L : 130L;
                    blinkStep = 2;
                    break;

                case 2:
                    // Kedipan kedua nyala (pakai offset yang sama agar pasangan double-blink rapi)
                    ledStateOn = true;
                    nextDelay = isMessage ? 140L : 110L;
                    blinkStep = 3;
                    break;

                case 3:
                default:
                    // Jeda mati panjang sebelum siklus double-blink berikutnya
                    ledStateOn = false;
                    nextDelay = isMessage ? 1200L : 4500L;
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
        reloadPositionFromPrefs();
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);

        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_SCREEN_OFF);
        filter.addAction(Intent.ACTION_SCREEN_ON);
        filter.addAction(Intent.ACTION_USER_PRESENT);
        registerReceiver(screenReceiver, filter);
    }

    private void reloadPositionFromPrefs() {
        SharedPreferences prefs = getSharedPreferences(MainActivity.PREFS_NAME, MODE_PRIVATE);
        ledPositionIndex = prefs.getInt(MainActivity.KEY_POS, 0);
    }

    private void resetBlinkCycle() {
        handler.removeCallbacks(blinkRunnable);
        blinkStep = 0;
        ledStateOn = false;
        handler.post(blinkRunnable);
    }

    private void showLedOverlay() {
        if (isOverlayShowing) return;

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
    }

    private void hideLedOverlay() {
        handler.removeCallbacks(blinkRunnable);
        if (isOverlayShowing && ledView != null) {
            windowManager.removeView(ledView);
            ledView = null;
            isOverlayShowing = false;
        }
    }

    private void startForegroundNotification() {
        String channelId = "zuddd_led_channel";
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    channelId, "Zuddd BB LED Service", NotificationManager.IMPORTANCE_MIN);
            getSystemService(NotificationManager.class).createNotificationChannel(channel);
        }
        Notification notification = new Notification.Builder(this, channelId)
                .setContentTitle("Zuddd BB LED Aktif")
                .setContentText("Memantau status standby & pesan masuk")
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .build();
        startForeground(101, notification);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        reloadPositionFromPrefs();
        if (intent != null && "UPDATE_LED".equals(intent.getAction()) && isOverlayShowing) {
            resetBlinkCycle();
        }
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        unregisterReceiver(screenReceiver);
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

        private float resolveCenterX(int width) {
            switch (ledPositionIndex) {
                case 1:
                    return 140f + offsetX;          // Kiri Atas
                case 2:
                    return (width / 2f) + offsetX;  // Tengah Atas
                case 0:
                default:
                    return width - 140f + offsetX;  // Kanan Atas
            }
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            canvas.drawColor(Color.BLACK);

            if (!ledStateOn) return;

            int color = LedNotificationService.hasUnreadMessage
                    ? LedNotificationService.activeLedColor
                    : Color.parseColor("#005511");

            float cx = resolveCenterX(getWidth());
            float cy = 130f + offsetY;

            glowPaint.setColor(color);
            glowPaint.setAlpha(70);
            canvas.drawCircle(cx, cy, 22f, glowPaint);

            dotPaint.setColor(color);
            dotPaint.setAlpha(255);
            canvas.drawCircle(cx, cy, 10f, dotPaint);
        }
    }
}
