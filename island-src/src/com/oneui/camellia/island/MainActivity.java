package com.oneui.camellia.island;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

public class MainActivity extends Activity {
    private SharedPreferences prefs;
    private TextView statusView;
    private TextView dimsView;
    private Button aodToggleBtn;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences("island_prefs", MODE_PRIVATE);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.BLACK);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(48), dp(20), dp(36));
        scroll.addView(root);

        TextView header = new TextView(this);
        header.setText("One UI Island v1.3");
        header.setTextColor(Color.WHITE);
        header.setTextSize(TypedValue.COMPLEX_UNIT_SP, 29);
        header.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(header);

        TextView sub = new TextView(this);
        sub.setText("Media Pill, Notifications & LCD-Safe Smart AOD");
        sub.setTextColor(Color.parseColor("#9AA0A6"));
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        sub.setPadding(0, dp(4), 0, dp(20));
        root.addView(sub);

        LinearLayout statusCard = makeCard();
        statusView = new TextView(this);
        statusView.setTextColor(Color.WHITE);
        statusView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        statusCard.addView(statusView);
        root.addView(statusCard);

        root.addView(makeSpacer(12));

        root.addView(makeButton("1. Grant Overlay Permission", "#0381FE", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent i = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + getPackageName()));
                startActivity(i);
            }
        }));
        root.addView(makeSpacer(10));

        root.addView(makeButton("2. Enable Notification Access", "#1C1C1E", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
            }
        }));
        root.addView(makeSpacer(10));

        root.addView(makeButton("Test Pill Preview", "#1CC66D", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sendInternal(IslandListenerService.ACTION_TEST);
            }
        }));
        root.addView(makeSpacer(10));

        root.addView(makeButton("Preview Smart AOD (8s LCD Safe)", "#2C2C2E", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, AodActivity.class));
            }
        }));
        root.addView(makeSpacer(10));

        aodToggleBtn = makeButton("Smart AOD on Charging: OFF", "#1C1C1E", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                boolean next = !prefs.getBoolean("aod_on_charge", false);
                prefs.edit().putBoolean("aod_on_charge", next).apply();
                refreshUi();
            }
        });
        root.addView(aodToggleBtn);
        root.addView(makeSpacer(18));

        LinearLayout tuningCard = makeCard();
        dimsView = new TextView(this);
        dimsView.setTextColor(Color.parseColor("#80BFFF"));
        dimsView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        dimsView.setTypeface(Typeface.DEFAULT_BOLD);
        dimsView.setPadding(0, 0, 0, dp(12));
        tuningCard.addView(dimsView);

        tuningCard.addView(makeAdjustRow("Top Offset", "top_px", 12, 2, 0, 120, "px"));
        tuningCard.addView(makeSpacer(8));
        tuningCard.addView(makeAdjustRow("Pill Width", "width_dp", 116, 6, 70, 220, "dp"));
        tuningCard.addView(makeSpacer(8));
        tuningCard.addView(makeAdjustRow("Pill Height", "height_dp", 30, 2, 20, 52, "dp"));

        root.addView(tuningCard);
        setContentView(scroll);
        refreshUi();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshUi();
    }

    private void refreshUi() {
        boolean ov = Settings.canDrawOverlays(this);
        String flat = Settings.Secure.getString(getContentResolver(), "enabled_notification_listeners");
        boolean nl = flat != null && flat.contains(getPackageName());
        boolean aodCharge = prefs.getBoolean("aod_on_charge", false);

        statusView.setText(
                "Overlay Permission: " + (ov ? "ON" : "OFF") +
                "\nNotification Access: " + (nl ? "ON" : "OFF") +
                "\nMusic Pill: " + (nl ? "Active" : "Needs Notification Access")
        );

        aodToggleBtn.setText("Smart AOD on Charging: " + (aodCharge ? "ON" : "OFF"));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor(aodCharge ? "#0381FE" : "#1C1C1E"));
        bg.setCornerRadius(dp(22));
        aodToggleBtn.setBackground(bg);

        int top = prefs.getInt("top_px", 12);
        int w = prefs.getInt("width_dp", 116);
        int h = prefs.getInt("height_dp", 30);
        dimsView.setText("Position: Top " + top + "px  |  " + w + "x" + h + "dp");
    }

    private void sendInternal(String action) {
        Intent i = new Intent(action);
        i.setPackage(getPackageName());
        sendBroadcast(i);
    }

    private LinearLayout makeCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(18), dp(16), dp(18), dp(16));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#1C1C1E"));
        bg.setCornerRadius(dp(24));
        card.setBackground(bg);
        return card;
    }

    private Button makeButton(String text, String colorHex, View.OnClickListener listener) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        b.setPadding(dp(16), dp(14), dp(16), dp(14));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor(colorHex));
        bg.setCornerRadius(dp(22));
        b.setBackground(bg);
        b.setOnClickListener(listener);
        return b;
    }

    private LinearLayout makeAdjustRow(String label, final String key, final int defVal,
                                       final int step, final int minVal, final int maxVal, String unit) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        TextView tv = new TextView(this);
        tv.setText(label + " (" + unit + ")");
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        row.addView(tv, lp);

        Button minus = makeButton("-", "#2C2C2E", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                int cur = prefs.getInt(key, defVal);
                prefs.edit().putInt(key, Math.max(minVal, cur - step)).apply();
                refreshUi();
                sendInternal(IslandListenerService.ACTION_UPDATE);
            }
        });
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(dp(56), dp(42));
        bp.setMargins(dp(6), 0, 0, 0);
        row.addView(minus, bp);

        Button plus = makeButton("+", "#0381FE", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                int cur = prefs.getInt(key, defVal);
                prefs.edit().putInt(key, Math.min(maxVal, cur + step)).apply();
                refreshUi();
                sendInternal(IslandListenerService.ACTION_UPDATE);
            }
        });
        row.addView(plus, bp);
        return row;
    }

    private View makeSpacer(int dpVal) {
        View v = new View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(dpVal)));
        return v;
    }

    private int dp(int v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }
}
