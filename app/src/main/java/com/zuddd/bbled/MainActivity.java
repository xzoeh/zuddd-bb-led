package com.zuddd.bbled;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.Toast;

public class MainActivity extends Activity {

    public static final String PREFS_NAME = "zuddd_bb_prefs";
    public static final String KEY_POS = "led_position";
    public static final String KEY_CUSTOM_X_PCT = "custom_x_pct";
    public static final String KEY_CUSTOM_Y_PCT = "custom_y_pct";
    public static final String KEY_COLOR_STANDBY = "color_standby";
    public static final String KEY_COLOR_WA = "color_wa";
    public static final String KEY_COLOR_GMAIL = "color_gmail";
    public static final String KEY_COLOR_TG = "color_tg";
    public static final String KEY_COLOR_SMS = "color_sms";

    private static final String[] POSITIONS = {
            "Kanan Atas",
            "Kiri Atas",
            "Tengah Atas",
            "Kustom (Bebas X/Y)"
    };

    private static final String[] COLOR_NAMES = {
            "Hijau (BB Classic)",
            "Hijau Redup",
            "Merah",
            "Biru Muda",
            "Biru Tua",
            "Kuning / Amber",
            "Ungu",
            "Putih"
    };

    private static final String[] COLOR_HEX_VALUES = {
            "#00FF33",
            "#00AA22",
            "#FF1111",
            "#00BFFF",
            "#1E6CFF",
            "#FFCC00",
            "#C84BFF",
            "#FFFFFF"
    };

    private Spinner spPosition;
    private EditText etCustomX, etCustomY;
    private Spinner spColorStandby, spColorWa, spColorGmail, spColorTg, spColorSms;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        Button btnOverlay = findViewById(R.id.btnOverlay);
        Button btnNotif = findViewById(R.id.btnNotif);
        Button btnStart = findViewById(R.id.btnStart);
        Button btnSave = findViewById(R.id.btnSave);
        Button btnTestMsg = findViewById(R.id.btnTestMsg);
        Button btnResetStandby = findViewById(R.id.btnResetStandby);

        spPosition = findViewById(R.id.spPosition);
        etCustomX = findViewById(R.id.etCustomX);
        etCustomY = findViewById(R.id.etCustomY);

        spColorStandby = findViewById(R.id.spColorStandby);
        spColorWa = findViewById(R.id.spColorWa);
        spColorGmail = findViewById(R.id.spColorGmail);
        spColorTg = findViewById(R.id.spColorTg);
        spColorSms = findViewById(R.id.spColorSms);

        ArrayAdapter<String> posAdapter = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_dropdown_item, POSITIONS);
        spPosition.setAdapter(posAdapter);

        ArrayAdapter<String> colorAdapter = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_dropdown_item, COLOR_NAMES);
        spColorStandby.setAdapter(colorAdapter);
        spColorWa.setAdapter(colorAdapter);
        spColorGmail.setAdapter(colorAdapter);
        spColorTg.setAdapter(colorAdapter);
        spColorSms.setAdapter(colorAdapter);

        loadSavedSettings();

        btnOverlay.setOnClickListener(v -> {
            if (!Settings.canDrawOverlays(this)) {
                Intent intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + getPackageName()));
                startActivity(intent);
            } else {
                Toast.makeText(this, "Izin Overlay sudah aktif", Toast.LENGTH_SHORT).show();
            }
        });

        btnNotif.setOnClickListener(v ->
                startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));

        btnStart.setOnClickListener(v -> {
            if (!Settings.canDrawOverlays(this)) {
                Toast.makeText(this, "Aktifkan Izin Tampil di Atas Aplikasi dulu!", Toast.LENGTH_SHORT).show();
                return;
            }
            Intent serviceIntent = new Intent(this, LedOverlayService.class);
            serviceIntent.setAction("UPDATE_LED");
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(serviceIntent);
            } else {
                startService(serviceIntent);
            }
            Toast.makeText(this, "Zuddd BB LED Berjalan!", Toast.LENGTH_SHORT).show();
        });

        btnSave.setOnClickListener(v -> saveSettings());

        btnTestMsg.setOnClickListener(v -> {
            if (!Settings.canDrawOverlays(this)) {
                Toast.makeText(this, "Aktifkan Izin Tampil di Atas Aplikasi dulu!", Toast.LENGTH_SHORT).show();
                return;
            }

            String waHex = getHexAtIndex(spColorWa.getSelectedItemPosition(), "#00FF33");
            int testColor;
            try {
                testColor = Color.parseColor(waHex);
            } catch (IllegalArgumentException e) {
                testColor = Color.parseColor("#00FF33");
            }

            LedNotificationService.activeLedColor = testColor;
            LedNotificationService.hasUnreadMessage = true;

            Intent intent = new Intent(this, LedOverlayService.class);
            intent.setAction("TEST_LED");
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(intent);
            } else {
                startService(intent);
            }
            Toast.makeText(this, "Mode tes pesan aktif. Kunci layar untuk melihat LED.", Toast.LENGTH_SHORT).show();
        });

        btnResetStandby.setOnClickListener(v -> {
            LedNotificationService.hasUnreadMessage = false;
            LedNotificationService.activeLedColor = Color.TRANSPARENT;

            Intent intent = new Intent(this, LedOverlayService.class);
            intent.setAction("UPDATE_LED");
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(intent);
            } else {
                startService(intent);
            }
            Toast.makeText(this, "Dikembalikan ke mode Standby.", Toast.LENGTH_SHORT).show();
        });
    }

    private void loadSavedSettings() {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        int posIndex = prefs.getInt(KEY_POS, 0);
        if (posIndex >= 0 && posIndex < POSITIONS.length) {
            spPosition.setSelection(posIndex);
        }

        int savedX = clampPercent(prefs.getInt(KEY_CUSTOM_X_PCT, 15));
        int savedY = clampPercent(prefs.getInt(KEY_CUSTOM_Y_PCT, 3));
        etCustomX.setText(String.valueOf(savedX));
        etCustomY.setText(String.valueOf(savedY));

        spColorStandby.setSelection(findColorIndex(prefs.getString(KEY_COLOR_STANDBY, "#00AA22"), 1));
        spColorWa.setSelection(findColorIndex(prefs.getString(KEY_COLOR_WA, "#00FF33"), 0));
        spColorGmail.setSelection(findColorIndex(prefs.getString(KEY_COLOR_GMAIL, "#FF1111"), 2));
        spColorTg.setSelection(findColorIndex(prefs.getString(KEY_COLOR_TG, "#00BFFF"), 3));
        spColorSms.setSelection(findColorIndex(prefs.getString(KEY_COLOR_SMS, "#FFCC00"), 5));
    }

    private void saveSettings() {
        int customX = parsePercentInput(etCustomX.getText().toString().trim(), 15);
        int customY = parsePercentInput(etCustomY.getText().toString().trim(), 3);

        String standbyHex = getHexAtIndex(spColorStandby.getSelectedItemPosition(), "#00AA22");
        String waHex = getHexAtIndex(spColorWa.getSelectedItemPosition(), "#00FF33");
        String gmailHex = getHexAtIndex(spColorGmail.getSelectedItemPosition(), "#FF1111");
        String tgHex = getHexAtIndex(spColorTg.getSelectedItemPosition(), "#00BFFF");
        String smsHex = getHexAtIndex(spColorSms.getSelectedItemPosition(), "#FFCC00");

        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        prefs.edit()
                .putInt(KEY_POS, spPosition.getSelectedItemPosition())
                .putInt(KEY_CUSTOM_X_PCT, customX)
                .putInt(KEY_CUSTOM_Y_PCT, customY)
                .putString(KEY_COLOR_STANDBY, standbyHex)
                .putString(KEY_COLOR_WA, waHex)
                .putString(KEY_COLOR_GMAIL, gmailHex)
                .putString(KEY_COLOR_TG, tgHex)
                .putString(KEY_COLOR_SMS, smsHex)
                .apply();

        etCustomX.setText(String.valueOf(customX));
        etCustomY.setText(String.valueOf(customY));

        Intent intent = new Intent(this, LedOverlayService.class);
        intent.setAction("UPDATE_LED");
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent);
        } else {
            startService(intent);
        }

        Toast.makeText(this, "Pengaturan posisi & warna tersimpan", Toast.LENGTH_SHORT).show();
    }

    private int parsePercentInput(String raw, int fallback) {
        if (raw.isEmpty()) return fallback;
        try {
            return clampPercent(Integer.parseInt(raw));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private int clampPercent(int value) {
        return Math.max(0, Math.min(100, value));
    }

    private int findColorIndex(String hex, int defaultIndex) {
        if (hex == null) return defaultIndex;
        String clean = hex.trim().toUpperCase();
        if (!clean.startsWith("#")) clean = "#" + clean;
        for (int i = 0; i < COLOR_HEX_VALUES.length; i++) {
            if (COLOR_HEX_VALUES[i].equalsIgnoreCase(clean)) {
                return i;
            }
        }
        return defaultIndex;
    }

    private String getHexAtIndex(int index, String fallback) {
        if (index >= 0 && index < COLOR_HEX_VALUES.length) {
            return COLOR_HEX_VALUES[index];
        }
        return fallback;
    }
}
