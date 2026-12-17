package com.oneui.camellia.island;

import android.app.Notification;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

public class IslandListenerService extends NotificationListenerService {
    public static final String ACTION_UPDATE = "com.oneui.camellia.island.UPDATE";
    public static final String ACTION_TEST = "com.oneui.camellia.island.TEST";

    private WindowManager wm;
    private WindowManager.LayoutParams params;
    private LinearLayout root;
    private View dotView;
    private LinearLayout textBox;
    private TextView titleView;
    private TextView subView;
    private GradientDrawable pillBg;
    private GradientDrawable dotBg;
    private SharedPreferences prefs;
    private Handler handler;
    private PendingIntent activeIntent;
    private boolean receiversRegistered = false;
    private boolean wasCharging = false;

    private final Runnable collapseRunnable = new Runnable() {
        @Override
        public void run() {
            collapse();
        }
    };

    private final BroadcastReceiver updateReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent == null || intent.getAction() == null) return;
            ensureOverlay();
            if (ACTION_UPDATE.equals(intent.getAction())) {
                collapse();
            } else if (ACTION_TEST.equals(intent.getAction())) {
                showExpanded("One UI Island", "Ready on Camellia punch-hole", "#0381FE", null);
            }
        }
    };

    private final BroadcastReceiver batteryReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent == null) return;
            int plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0);
            int level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
            int pct = (level >= 0 && scale > 0) ? (level * 100) / scale : 0;
            boolean charging = plugged > 0;
            if (charging && !wasCharging) {
                ensureOverlay();
                showExpanded("Charging", pct + "% • Connected", "#1CC66D", null);
            }
            wasCharging = charging;
        }
    };

    @Override
    public void onListenerConnected() {
        super.onListenerConnected();
        prefs = getSharedPreferences("island_prefs", MODE_PRIVATE);
        handler = new Handler(Looper.getMainLooper());
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        registerAll();
        ensureOverlay();
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        if (sbn == null || sbn.isOngoing()) return;
        if (getPackageName().equals(sbn.getPackageName())) return;
        Notification n = sbn.getNotification();
        if (n == null || n.extras == null) return;
        Bundle extras = n.extras;
        CharSequence tc = extras.getCharSequence(Notification.EXTRA_TITLE);
        CharSequence xc = extras.getCharSequence(Notification.EXTRA_TEXT);
        String title = tc != null ? tc.toString().trim() : "";
        String text = xc != null ? xc.toString().trim() : "";
        if (title.isEmpty() && text.isEmpty()) return;
        if (title.isEmpty()) title = "Notification";

        final String fTitle = title;
        final String fText = text;
        final PendingIntent pi = n.contentIntent;
        handler.post(new Runnable() {
            @Override
            public void run() {
                ensureOverlay();
                showExpanded(fTitle, fText, "#0381FE", pi);
            }
        });
    }

    @Override
    public void onDestroy() {
        unregisterAll();
        removeOverlay();
        super.onDestroy();
    }

    private void registerAll() {
        if (receiversRegistered) return;
        IntentFilter uf = new IntentFilter();
        uf.addAction(ACTION_UPDATE);
        uf.addAction(ACTION_TEST);
        IntentFilter bf = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);

        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(updateReceiver, uf, Context.RECEIVER_NOT_EXPORTED);
            registerReceiver(batteryReceiver, bf, Context.RECEIVER_EXPORTED);
        } else {
            registerReceiver(updateReceiver, uf);
            registerReceiver(batteryReceiver, bf);
        }
        receiversRegistered = true;
    }

    private void unregisterAll() {
        if (!receiversRegistered) return;
        try { unregisterReceiver(updateReceiver); } catch (Exception ignored) {}
        try { unregisterReceiver(batteryReceiver); } catch (Exception ignored) {}
        receiversRegistered = false;
    }

    private void ensureOverlay() {
        if (root != null || wm == null || !Settings.canDrawOverlays(this)) return;

        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.HORIZONTAL);
        root.setGravity(Gravity.CENTER_VERTICAL);
        root.setPadding(dp(10), dp(4), dp(14), dp(4));

        pillBg = new GradientDrawable();
        pillBg.setColor(Color.BLACK);
        pillBg.setCornerRadius(dp(26));
        root.setBackground(pillBg);

        dotView = new View(this);
        dotBg = new GradientDrawable();
        dotBg.setShape(GradientDrawable.OVAL);
        dotBg.setColor(Color.parseColor("#0381FE"));
        dotView.setBackground(dotBg);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(dp(10), dp(10));
        dlp.setMargins(dp(4), 0, dp(10), 0);
        dotView.setVisibility(View.GONE);
        root.addView(dotView, dlp);

        textBox = new LinearLayout(this);
        textBox.setOrientation(LinearLayout.VERTICAL);
        textBox.setVisibility(View.GONE);

        titleView = new TextView(this);
        titleView.setTextColor(Color.WHITE);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        titleView.setTypeface(Typeface.DEFAULT_BOLD);
        titleView.setSingleLine(true);
        titleView.setEllipsize(TextUtils.TruncateAt.END);
        textBox.addView(titleView);

        subView = new TextView(this);
        subView.setTextColor(Color.parseColor("#B0B3B8"));
        subView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        subView.setSingleLine(true);
        subView.setEllipsize(TextUtils.TruncateAt.END);
        textBox.addView(subView);

        root.addView(textBox, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        root.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (activeIntent != null) {
                    try {
                        activeIntent.send();
                    } catch (Exception ignored) {}
                }
                collapse();
            }
        });

        int topPx = prefs.getInt("top_px", 12);
        int wDp = prefs.getInt("width_dp", 116);
        int hDp = prefs.getInt("height_dp", 30);

        params = new WindowManager.LayoutParams(
                dp(wDp),
                dp(hDp),
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT
        );
        params.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        params.y = topPx;
        params.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;

        try {
            wm.addView(root, params);
        } catch (Exception e) {
            root = null;
        }
    }

    private void showExpanded(String title, String sub, String dotColor, PendingIntent pi) {
        if (root == null || params == null) return;
        handler.removeCallbacks(collapseRunnable);
        activeIntent = pi;
        dotBg.setColor(Color.parseColor(dotColor));
        titleView.setText(title);
        subView.setText(sub);
        dotView.setVisibility(View.VISIBLE);
        textBox.setVisibility(View.VISIBLE);

        pillBg.setColor(Color.parseColor("#F0101012"));
        pillBg.setCornerRadius(dp(28));
        params.y = prefs.getInt("top_px", 12);
        params.width = dp(312);
        params.height = dp(66);
        try { wm.updateViewLayout(root, params); } catch (Exception ignored) {}
        handler.postDelayed(collapseRunnable, 4200);
    }

    private void collapse() {
        if (root == null || params == null) return;
        handler.removeCallbacks(collapseRunnable);
        activeIntent = null;
        dotView.setVisibility(View.GONE);
        textBox.setVisibility(View.GONE);
        pillBg.setColor(Color.BLACK);
        pillBg.setCornerRadius(dp(26));
        params.y = prefs.getInt("top_px", 12);
        params.width = dp(prefs.getInt("width_dp", 116));
        params.height = dp(prefs.getInt("height_dp", 30));
        try { wm.updateViewLayout(root, params); } catch (Exception ignored) {}
    }

    private void removeOverlay() {
        if (root != null && wm != null) {
            try { wm.removeView(root); } catch (Exception ignored) {}
        }
        root = null;
    }

    private int dp(int v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }
}
