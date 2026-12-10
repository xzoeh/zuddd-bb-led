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
    public static final String KEY_COLOR_WA = "color_wa";
    public static final String KEY_COLOR_GMAIL = "color_gmail";
    public static final String KEY_COLOR_TG = "color_tg";
    public static final String KEY_COLOR_SMS = "color_sms";

    private static final String[] POSITIONS = {
            "Kanan Atas",
            "Kiri Atas",
            "Tengah Atas"
    };

    private Spinner spPosition;
    private EditText etColorWa, etColorGmail, etColorTg, etColorSms;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        Button btnOverlay = findViewById(R.id.btnOverlay);
        Button btnNotif = findViewById(R.id.btnNotif);
        Button btnStart = findViewById(R.id.btnStart);
        Button btnSave = findViewById(R.id.btnSave);

        spPosition = findViewById(R.id.spPosition);
        etColorWa = findViewById(R.id.etColorWa);
        etColorGmail = findViewById(R.id.etColorGmail);
        etColorTg = findViewById(R.id.etColorTg);
        etColorSms = findViewById(R.id.etColorSms);

        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_dropdown_item, POSITIONS);
        spPosition.setAdapter(adapter);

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
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(serviceIntent);
            } else {
                startService(serviceIntent);
            }
            Toast.makeText(this, "Zuddd BB LED Berjalan!", Toast.LENGTH_SHORT).show();
        });

        btnSave.setOnClickListener(v -> saveSettings());
    }

    private void loadSavedSettings() {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        int posIndex = prefs.getInt(KEY_POS, 0);
        if (posIndex >= 0 && posIndex < POSITIONS.length) {
            spPosition.setSelection(posIndex);
        }
        etColorWa.setText(prefs.getString(KEY_COLOR_WA, "#00FF33"));
        etColorGmail.setText(prefs.getString(KEY_COLOR_GMAIL, "#FF1111"));
        etColorTg.setText(prefs.getString(KEY_COLOR_TG, "#00BFFF"));
        etColorSms.setText(prefs.getString(KEY_COLOR_SMS, "#FFCC00"));
    }

    private void saveSettings() {
        String waHex = normalizeHex(etColorWa.getText().toString().trim(), "#00FF33");
        String gmailHex = normalizeHex(etColorGmail.getText().toString().trim(), "#FF1111");
        String tgHex = normalizeHex(etColorTg.getText().toString().trim(), "#00BFFF");
        String smsHex = normalizeHex(etColorSms.getText().toString().trim(), "#FFCC00");

        try {
            Color.parseColor(waHex);
            Color.parseColor(gmailHex);
            Color.parseColor(tgHex);
            Color.parseColor(smsHex);
        } catch (IllegalArgumentException e) {
            Toast.makeText(this, "Format HEX tidak valid (contoh: #00FF33)", Toast.LENGTH_SHORT).show();
            return;
        }

        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        prefs.edit()
                .putInt(KEY_POS, spPosition.getSelectedItemPosition())
                .putString(KEY_COLOR_WA, waHex)
                .putString(KEY_COLOR_GMAIL, gmailHex)
                .putString(KEY_COLOR_TG, tgHex)
                .putString(KEY_COLOR_SMS, smsHex)
                .apply();

        etColorWa.setText(waHex);
        etColorGmail.setText(gmailHex);
        etColorTg.setText(tgHex);
        etColorSms.setText(smsHex);

        Intent intent = new Intent(this, LedOverlayService.class);
        intent.setAction("UPDATE_LED");
        startService(intent);

        Toast.makeText(this, "Pengaturan posisi & warna tersimpan", Toast.LENGTH_SHORT).show();
    }

    private String normalizeHex(String input, String fallback) {
        if (input.isEmpty()) return fallback;
        return input.startsWith("#") ? input : "#" + input;
    }
}
