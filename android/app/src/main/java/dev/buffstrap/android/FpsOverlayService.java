package dev.buffstrap.android;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.ComponentName;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Point;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.WindowManager;
import android.widget.TextView;
import org.json.JSONObject;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import rikka.shizuku.Shizuku;

/** Explicitly started floating HUD. Shows only sampled Roblox layer FPS, never a guess. */
public class FpsOverlayService extends Service {
    static final String STOP = "dev.buffstrap.android.STOP_FPS";
    private static final int NOTICE = 381;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final AtomicBoolean busy = new AtomicBoolean();
    private WindowManager wm;
    private WindowManager.LayoutParams params;
    private TextView overlay;
    private volatile IFpsService sampler;
    private Shizuku.UserServiceArgs serviceArgs;
    private boolean bound, active;
    private long lastFrame, changedAt;
    private float downX, downY; private int startX, startY;
    private SharedPreferences prefs;
    private final ServiceConnection connection = new ServiceConnection() {
        @Override public void onServiceConnected(ComponentName name, IBinder binder) { sampler = IFpsService.Stub.asInterface(binder); }
        @Override public void onServiceDisconnected(ComponentName name) { sampler = null; }
    };
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (!active) return;
            IFpsService current = sampler;
            if (current == null || !Shizuku.pingBinder()) { if (overlay != null) overlay.setText("FPS --"); }
            else if (busy.compareAndSet(false, true)) {
                worker.execute(() -> {
                    String result; try { result = current.sample(); } catch (Exception e) { result = "{}"; }
                    final String snapshot = result;
                    handler.post(() -> { busy.set(false); if (active) update(snapshot); });
                });
            }
            handler.postDelayed(this, 1500);
        }
    };
    @Override public void onCreate() { super.onCreate(); prefs = getSharedPreferences("buffstrap", MODE_PRIVATE); wm = (WindowManager) getSystemService(WINDOW_SERVICE); }
    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && STOP.equals(intent.getAction())) { stopSelf(); return START_NOT_STICKY; }
        if (active) return START_NOT_STICKY;
        startForeground(NOTICE, notification());
        try {
            if (!android.provider.Settings.canDrawOverlays(this) || !Shizuku.pingBinder() || Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) { stopSelf(); return START_NOT_STICKY; }
            createOverlay();
            serviceArgs = new Shizuku.UserServiceArgs(new ComponentName(getPackageName(), ShizukuFpsService.class.getName())).processNameSuffix("fpsservice").daemon(false).version(1);
            Shizuku.bindUserService(serviceArgs, connection); bound = true; active = true; handler.post(tick);
        } catch (Exception e) { stopSelf(); }
        return START_NOT_STICKY;
    }
    private Notification notification() {
        NotificationManager manager = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        manager.createNotificationChannel(new NotificationChannel("fps-monitor", "FPS counter", NotificationManager.IMPORTANCE_LOW));
        Intent open = new Intent(this, MainActivity.class);
        Intent stop = new Intent(this, FpsOverlayService.class).setAction(STOP);
        PendingIntent content = PendingIntent.getActivity(this, 0, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        PendingIntent stopIntent = PendingIntent.getService(this, 1, stop, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, "fps-monitor").setSmallIcon(dev.buffstrap.android.R.drawable.buffstrap_logo)
            .setContentTitle("BuffStrap FPS counter").setContentText("Experimental Roblox frame monitor is running")
            .setContentIntent(content).setOngoing(true).addAction(new Notification.Action.Builder(null, "Stop", stopIntent).build()).build();
    }
    private void createOverlay() {
        overlay = new TextView(this); overlay.setText("FPS --"); overlay.setTextColor(Color.WHITE); overlay.setTextSize(13); overlay.setTypeface(null, Typeface.BOLD);
        int padding = dp(7); overlay.setPadding(padding, dp(4), padding, dp(4));
        GradientDrawable bg = new GradientDrawable(); bg.setColor(0xcc101014); bg.setCornerRadius(dp(6)); overlay.setBackground(bg);
        params = new WindowManager.LayoutParams(-2, -2, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.TOP | Gravity.LEFT; restorePosition();
        overlay.setOnTouchListener((v, e) -> {
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN) { downX = e.getRawX(); downY = e.getRawY(); startX = params.x; startY = params.y; return true; }
            if (e.getActionMasked() == MotionEvent.ACTION_MOVE) { params.x = startX + Math.round(e.getRawX() - downX); params.y = startY + Math.round(e.getRawY() - downY); clamp(); wm.updateViewLayout(overlay, params); return true; }
            if (e.getActionMasked() == MotionEvent.ACTION_UP || e.getActionMasked() == MotionEvent.ACTION_CANCEL) { savePosition(); v.performClick(); return true; }
            return false;
        });
        wm.addView(overlay, params);
    }
    private int dp(int v) { return (int)(v * getResources().getDisplayMetrics().density + .5f); }
    private Point screenSize() { Point size = new Point(); wm.getDefaultDisplay().getRealSize(size); return size; }
    private void clamp() { Point p = screenSize(); params.x = Math.max(0, Math.min(params.x, Math.max(0, p.x - dp(72)))); params.y = Math.max(0, Math.min(params.y, Math.max(0, p.y - dp(32)))); }
    private void restorePosition() { Point p = screenSize(); params.x = Math.round(prefs.getFloat("fps_x", .04f) * p.x); params.y = Math.round(prefs.getFloat("fps_y", .15f) * p.y); clamp(); }
    private void savePosition() { Point p = screenSize(); if (p.x > 0 && p.y > 0) prefs.edit().putFloat("fps_x", (float)params.x / p.x).putFloat("fps_y", (float)params.y / p.y).apply(); }
    @Override public void onConfigurationChanged(Configuration newConfig) { super.onConfigurationChanged(newConfig); if (overlay != null) handler.post(() -> { if (overlay != null) { restorePosition(); wm.updateViewLayout(overlay, params); } }); }
    private void update(String snapshot) {
        try {
            JSONObject json = new JSONObject(snapshot); long frame = json.getLong("newest"); double fps = json.getDouble("fps");
            long now = SystemClock.elapsedRealtime();
            if (frame != lastFrame) { lastFrame = frame; changedAt = now; }
            if (changedAt == 0 || now - changedAt > 4000 || fps < 1 || fps > 360) overlay.setText("FPS --");
            else overlay.setText(String.format(Locale.ROOT, "FPS %.0f", fps));
        } catch (Exception e) { overlay.setText("FPS --"); }
    }
    @Override public void onDestroy() {
        active = false; handler.removeCallbacks(tick); worker.shutdownNow();
        if (bound) { try { Shizuku.unbindUserService(serviceArgs, connection, true); } catch (Exception ignored) {} bound = false; }
        sampler = null; if (overlay != null) { try { wm.removeView(overlay); } catch (Exception ignored) {} overlay = null; }
        super.onDestroy();
    }
    @Override public IBinder onBind(Intent intent) { return null; }
}
