package com.oneui.camellia.island;

import android.app.Activity;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.BatteryManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class AodActivity extends Activity {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable autoClose = new Runnable() {
        @Override public void run() { finish(); }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setShowWhenLocked(true);
        setTurnScreenOn(true);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setBackgroundColor(Color.BLACK);
        root.setPadding(dp(24), dp(64), dp(24), dp(48));

        Date now = new Date();
        root.addView(makeTv(new SimpleDateFormat("HH", Locale.getDefault()).format(now), Color.WHITE, 76, true, 0));
        root.addView(makeTv(new SimpleDateFormat("mm", Locale.getDefault()).format(now), Color.parseColor("#3E91FF"), 76, true, dp(16)));
        root.addView(makeTv(new SimpleDateFormat("EEE, d MMM", Locale.getDefault()).format(now), Color.parseColor("#D0D7DE"), 19, false, dp(24)));
        root.addView(makeTv(readBatteryText(), Color.parseColor("#1CC66D"), 15, false, dp(44)));
        root.addView(makeTv("Tap anywhere to close • Auto-off in 8s (LCD Safe)", Color.parseColor("#5F6368"), 12, false, 0));

        root.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        setContentView(root);
        handler.postDelayed(autoClose, 8000);
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(autoClose);
        super.onDestroy();
    }

    private TextView makeTv(String txt, int color, int sp, boolean bold, int padBottom) {
        TextView tv = new TextView(this);
        tv.setText(txt);
        tv.setTextColor(color);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        if (bold) tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(0, 0, 0, padBottom);
        return tv;
    }

    private String readBatteryText() {
        Intent bi = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (bi == null) return "";
        int level = bi.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = bi.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
        int plugged = bi.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0);
        int pct = (level >= 0 && scale > 0) ? (level * 100) / scale : 0;
        return (plugged > 0 ? "Charging • " : "Battery • ") + pct + "%";
    }

    private int dp(int v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }
}
