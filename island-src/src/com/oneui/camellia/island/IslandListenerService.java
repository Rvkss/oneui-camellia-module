package com.oneui.camellia.island;

import android.app.KeyguardManager;
import android.app.Notification;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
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
import java.util.List;

public class IslandListenerService extends NotificationListenerService {
    public static final String ACTION_UPDATE = "com.oneui.camellia.island.UPDATE";
    public static final String ACTION_TEST = "com.oneui.camellia.island.TEST";

    private WindowManager wm;
    private WindowManager.LayoutParams params;
    private LinearLayout root, textBox, controlsBox;
    private View dotView;
    private TextView titleView, subView, musicNoteView, playPauseBtn, nextBtn;
    private GradientDrawable pillBg, dotBg;
    private SharedPreferences prefs;
    private Handler handler;
    private PendingIntent activeIntent;
    private MediaSessionManager mediaSessionManager;
    private MediaController activeController;
    private boolean receiversRegistered, wasCharging, isExpanded, inMediaMode;

    private final Runnable collapseRunnable = new Runnable() {
        @Override public void run() { collapse(); }
    };

    private final MediaController.Callback mediaCallback = new MediaController.Callback() {
        @Override public void onPlaybackStateChanged(PlaybackState state) {
            handler.post(new Runnable() { @Override public void run() { updateMediaVisuals(); } });
        }
        @Override public void onMetadataChanged(MediaMetadata metadata) {
            handler.post(new Runnable() { @Override public void run() { updateMediaVisuals(); } });
        }
    };

    private final MediaSessionManager.OnActiveSessionsChangedListener sessionsListener =
            new MediaSessionManager.OnActiveSessionsChangedListener() {
                @Override public void onActiveSessionsChanged(final List<MediaController> controllers) {
                    handler.post(new Runnable() { @Override public void run() { attachMediaController(controllers); } });
                }
            };

    private final BroadcastReceiver updateReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            if (intent == null || intent.getAction() == null) return;
            ensureOverlay();
            if (ACTION_UPDATE.equals(intent.getAction())) collapse();
            else if (ACTION_TEST.equals(intent.getAction())) showExpanded("One UI Island v1.3", "Music Pill & Smart AOD Ready", "#0381FE", null);
        }
    };

    private final BroadcastReceiver batteryReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            if (intent == null) return;
            int plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0);
            int level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
            int pct = (level >= 0 && scale > 0) ? (level * 100) / scale : 0;
            boolean charging = plugged > 0;
            if (charging && !wasCharging) {
                ensureOverlay();
                showExpanded("Charging", pct + "% • Connected", "#1CC66D", null);
                maybeLaunchSmartAod();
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
        initMediaSessions();
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        if (sbn == null || sbn.isOngoing() || getPackageName().equals(sbn.getPackageName())) return;
        Notification n = sbn.getNotification();
        if (n == null || n.extras == null) return;
        Bundle extras = n.extras;
        CharSequence tc = extras.getCharSequence(Notification.EXTRA_TITLE);
        CharSequence xc = extras.getCharSequence(Notification.EXTRA_TEXT);
        String title = tc != null ? tc.toString().trim() : "";
        String text = xc != null ? xc.toString().trim() : "";
        if (title.isEmpty() && text.isEmpty()) return;
        if (title.isEmpty()) title = "Notification";
        final String fTitle = title, fText = text;
        final PendingIntent pi = n.contentIntent;
        handler.post(new Runnable() {
            @Override public void run() { ensureOverlay(); showExpanded(fTitle, fText, "#0381FE", pi); }
        });
    }

    @Override
    public void onDestroy() {
        detachMediaSessions();
        unregisterAll();
        removeOverlay();
        super.onDestroy();
    }

    private void maybeLaunchSmartAod() {
        if (prefs == null || !prefs.getBoolean("aod_on_charge", false)) return;
        KeyguardManager km = (KeyguardManager) getSystemService(KEYGUARD_SERVICE);
        if (km != null && km.isKeyguardLocked()) {
            try {
                Intent i = new Intent(this, AodActivity.class);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                startActivity(i);
            } catch (Exception ignored) {}
        }
    }

    private void initMediaSessions() {
        try {
            mediaSessionManager = (MediaSessionManager) getSystemService(Context.MEDIA_SESSION_SERVICE);
            if (mediaSessionManager == null) return;
            ComponentName cn = new ComponentName(this, IslandListenerService.class);
            mediaSessionManager.addOnActiveSessionsChangedListener(sessionsListener, cn);
            attachMediaController(mediaSessionManager.getActiveSessions(cn));
        } catch (Exception ignored) {}
    }

    private void detachMediaSessions() {
        if (activeController != null) {
            try { activeController.unregisterCallback(mediaCallback); } catch (Exception ignored) {}
            activeController = null;
        }
        if (mediaSessionManager != null) {
            try { mediaSessionManager.removeOnActiveSessionsChangedListener(sessionsListener); } catch (Exception ignored) {}
        }
    }

    private void attachMediaController(List<MediaController> controllers) {
        if (activeController != null) {
            try { activeController.unregisterCallback(mediaCallback); } catch (Exception ignored) {}
            activeController = null;
        }
        if (controllers != null && !controllers.isEmpty()) {
            MediaController chosen = controllers.get(0);
            for (MediaController mc : controllers) {
                PlaybackState st = mc.getPlaybackState();
                if (st != null && st.getState() == PlaybackState.STATE_PLAYING) { chosen = mc; break; }
            }
            activeController = chosen;
            try { activeController.registerCallback(mediaCallback); } catch (Exception ignored) {}
        }
        updateMediaVisuals();
    }

    private boolean hasActiveMedia() {
        if (activeController == null) return false;
        PlaybackState st = activeController.getPlaybackState();
        return st != null && (st.getState() == PlaybackState.STATE_PLAYING || st.getState() == PlaybackState.STATE_BUFFERING);
    }

    private void updateMediaVisuals() {
        if (root == null) return;
        if (isExpanded && inMediaMode) {
            if (activeController == null) collapse(); else showMediaExpanded();
        } else if (!isExpanded) collapse();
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
        root.setPadding(dp(12), dp(4), dp(12), dp(4));

        pillBg = new GradientDrawable();
        pillBg.setColor(Color.BLACK);
        pillBg.setCornerRadius(dp(26));
        root.setBackground(pillBg);

        dotView = new View(this);
        dotBg = new GradientDrawable();
        dotBg.setShape(GradientDrawable.OVAL);
        dotBg.setColor(Color.parseColor("#0381FE"));
        dotView.setBackground(dotBg);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(dp(9), dp(9));
        dlp.setMargins(dp(2), 0, dp(10), 0);
        dotView.setVisibility(View.GONE);
        root.addView(dotView, dlp);

        textBox = new LinearLayout(this);
        textBox.setOrientation(LinearLayout.VERTICAL);
        textBox.setVisibility(View.GONE);
        titleView = makeLine(Color.WHITE, 14, true);
        subView = makeLine(Color.parseColor("#B0B3B8"), 12, false);
        textBox.addView(titleView);
        textBox.addView(subView);
        root.addView(textBox, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        musicNoteView = makeLine(Color.parseColor("#3E91FF"), 14, true);
        musicNoteView.setText("♪");
        musicNoteView.setVisibility(View.GONE);
        root.addView(musicNoteView);

        controlsBox = new LinearLayout(this);
        controlsBox.setOrientation(LinearLayout.HORIZONTAL);
        controlsBox.setGravity(Gravity.CENTER_VERTICAL);
        controlsBox.setVisibility(View.GONE);

        playPauseBtn = makeMediaChip("II");
        playPauseBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (activeController == null) return;
                if (hasActiveMedia()) activeController.getTransportControls().pause();
                else activeController.getTransportControls().play();
                handler.removeCallbacks(collapseRunnable);
                handler.postDelayed(collapseRunnable, 5000);
            }
        });
        controlsBox.addView(playPauseBtn);

        nextBtn = makeMediaChip(">>");
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(dp(34), dp(34));
        nlp.setMargins(dp(6), 0, 0, 0);
        nextBtn.setLayoutParams(nlp);
        nextBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (activeController == null) return;
                activeController.getTransportControls().skipToNext();
                handler.removeCallbacks(collapseRunnable);
                handler.postDelayed(collapseRunnable, 5000);
            }
        });
        controlsBox.addView(nextBtn);
        root.addView(controlsBox);

        root.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (isExpanded) {
                    if (activeIntent != null) { try { activeIntent.send(); } catch (Exception ignored) {} }
                    collapse();
                } else if (activeController != null && hasActiveMedia()) {
                    showMediaExpanded();
                }
            }
        });

        params = new WindowManager.LayoutParams(
                dp(prefs.getInt("width_dp", 116)), dp(prefs.getInt("height_dp", 30)),
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        params.y = prefs.getInt("top_px", 12);
        params.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        try { wm.addView(root, params); } catch (Exception e) { root = null; }
    }

    private TextView makeLine(int color, int sp, boolean bold) {
        TextView tv = new TextView(this);
        tv.setTextColor(color);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        if (bold) tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setSingleLine(true);
        tv.setEllipsize(TextUtils.TruncateAt.END);
        return tv;
    }

    private TextView makeMediaChip(String label) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setGravity(Gravity.CENTER);
        tv.setLayoutParams(new LinearLayout.LayoutParams(dp(34), dp(34)));
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.OVAL);
        bg.setColor(Color.parseColor("#2C2C2E"));
        tv.setBackground(bg);
        return tv;
    }

    private void showExpanded(String title, String sub, String dotColor, PendingIntent pi) {
        if (root == null || params == null) return;
        handler.removeCallbacks(collapseRunnable);
        isExpanded = true; inMediaMode = false; activeIntent = pi;
        dotBg.setColor(Color.parseColor(dotColor));
        titleView.setText(title); subView.setText(sub);
        dotView.setVisibility(View.VISIBLE); textBox.setVisibility(View.VISIBLE);
        musicNoteView.setVisibility(View.GONE); controlsBox.setVisibility(View.GONE);
        pillBg.setColor(Color.parseColor("#F0101012")); pillBg.setCornerRadius(dp(28));
        params.y = prefs.getInt("top_px", 12); params.width = dp(312); params.height = dp(66);
        try { wm.updateViewLayout(root, params); } catch (Exception ignored) {}
        handler.postDelayed(collapseRunnable, 4200);
    }

    private void showMediaExpanded() {
        if (root == null || params == null || activeController == null) return;
        handler.removeCallbacks(collapseRunnable);
        isExpanded = true; inMediaMode = true; activeIntent = activeController.getSessionActivity();
        MediaMetadata md = activeController.getMetadata();
        String title = md != null ? md.getString(MediaMetadata.METADATA_KEY_TITLE) : null;
        String artist = md != null ? md.getString(MediaMetadata.METADATA_KEY_ARTIST) : null;
        if (title == null || title.trim().isEmpty()) title = "Now Playing";
        if (artist == null || artist.trim().isEmpty()) artist = "Tap controls to play/skip";
        dotBg.setColor(Color.parseColor("#1CC66D"));
        titleView.setText(title); subView.setText(artist);
        playPauseBtn.setText(hasActiveMedia() ? "II" : "▶");
        dotView.setVisibility(View.VISIBLE); textBox.setVisibility(View.VISIBLE);
        musicNoteView.setVisibility(View.GONE); controlsBox.setVisibility(View.VISIBLE);
        pillBg.setColor(Color.parseColor("#F2121216")); pillBg.setCornerRadius(dp(30));
        params.y = prefs.getInt("top_px", 12); params.width = dp(324); params.height = dp(72);
        try { wm.updateViewLayout(root, params); } catch (Exception ignored) {}
        handler.postDelayed(collapseRunnable, 5000);
    }

    private void collapse() {
        if (root == null || params == null) return;
        handler.removeCallbacks(collapseRunnable);
        isExpanded = false; inMediaMode = false; activeIntent = null;
        textBox.setVisibility(View.GONE); controlsBox.setVisibility(View.GONE);
        if (hasActiveMedia()) {
            dotBg.setColor(Color.parseColor("#1CC66D"));
            dotView.setVisibility(View.VISIBLE); musicNoteView.setVisibility(View.VISIBLE);
            params.width = dp(prefs.getInt("width_dp", 116) + 46);
        } else {
            dotView.setVisibility(View.GONE); musicNoteView.setVisibility(View.GONE);
            params.width = dp(prefs.getInt("width_dp", 116));
        }
        pillBg.setColor(Color.BLACK); pillBg.setCornerRadius(dp(26));
        params.y = prefs.getInt("top_px", 12); params.height = dp(prefs.getInt("height_dp", 30));
        try { wm.updateViewLayout(root, params); } catch (Exception ignored) {}
    }

    private void removeOverlay() {
        if (root != null && wm != null) { try { wm.removeView(root); } catch (Exception ignored) {} }
        root = null;
    }

    private int dp(int v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }
}
