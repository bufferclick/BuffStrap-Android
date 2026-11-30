package dev.buffstrap.android;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.ComponentName;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.os.IBinder;
import android.os.Handler;
import android.os.Looper;
import java.util.concurrent.atomic.AtomicBoolean;
import rikka.shizuku.Shizuku;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/** Android companion: never modifies or impersonates the separately installed Roblox app. */
public class MainActivity extends Activity {
    private static final String ROBLOX = "com.roblox.client";
    private static final int IMPORT_FLAGS = 1, EXPORT_FLAGS = 2, MAX_IMPORT = 1024 * 1024;
    private static final int BG = Color.rgb(32, 32, 32), CARD = Color.rgb(45, 45, 45), TEXT = Color.rgb(246, 246, 246), MUTED = Color.rgb(178, 178, 178), ACCENT = Color.rgb(144, 180, 255);
    private SharedPreferences prefs;
    private RobloxInstaller robloxInstaller;
    private LinearLayout page;
    private String screen = "home";
    private Runnable pendingShizuku;
    private final Shizuku.OnRequestPermissionResultListener permissionListener = (code, result) -> {
        if (code != 101) return;
        Runnable operation = pendingShizuku; pendingShizuku = null;
        if (result == PackageManager.PERMISSION_GRANTED && operation != null) operation.run();
        else message("Shizuku permission denied", "Allow BuffStrap in Shizuku to use this method, or select No access to launch Roblox normally.");
    };

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("buffstrap", MODE_PRIVATE);
        robloxInstaller = new RobloxInstaller(this, this::launchRoblox);
        RobloxInstaller.clearOldFiles(this);
        // Older builds only had a root switch. Do not keep requesting root on non-root phones.
        if (!prefs.contains("access_method_v2")) prefs.edit().putString("access_method_v2", "none").apply();
        Shizuku.addRequestPermissionResultListener(permissionListener);
        showHome();
    }
    @Override protected void onDestroy() { Shizuku.removeRequestPermissionResultListener(permissionListener); super.onDestroy(); }
    private int dp(float n) { return (int)(n * getResources().getDisplayMetrics().density + .5f); }
    private GradientDrawable shape(int color, int stroke) {
        GradientDrawable d = new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(8));
        if (stroke != 0) d.setStroke(dp(1), stroke); return d;
    }
    private TextView text(String value, int size, int color) {
        TextView t = new TextView(this); t.setText(value); t.setTextSize(size); t.setTextColor(color); return t;
    }
    private void root(String title, String subtitle) {
        screen = title;
        ScrollView scroll = new ScrollView(this); scroll.setFillViewport(true); scroll.setBackgroundColor(BG);
        page = new LinearLayout(this); page.setOrientation(LinearLayout.VERTICAL); page.setPadding(dp(24), dp(20), dp(24), dp(28));
        scroll.addView(page);
        // Android 15 enforces edge-to-edge for target 35; keep content out of system bars.
        scroll.setOnApplyWindowInsetsListener((view, insets) -> {
            page.setPadding(dp(24) + insets.getSystemWindowInsetLeft(), dp(20) + insets.getSystemWindowInsetTop(), dp(24) + insets.getSystemWindowInsetRight(), dp(28) + insets.getSystemWindowInsetBottom());
            return insets;
        });
        setContentView(scroll);
        if (!title.equals("home")) {
            TextView back = text("‹   BuffStrap", 16, TEXT); back.setPadding(0, dp(4), 0, dp(24)); back.setOnClickListener(v -> showHome()); page.addView(back);
            TextView heading = text(title, 28, TEXT); heading.setTypeface(null, Typeface.BOLD); page.addView(heading);
            if (subtitle != null) { TextView sub = text(subtitle, 14, MUTED); sub.setPadding(0, dp(8), 0, dp(18)); page.addView(sub); }
        }
    }
    private void gap(int height) { View v = new View(this); page.addView(v, new LinearLayout.LayoutParams(1, dp(height))); }
    private void note(String value) { TextView t = text(value, 14, MUTED); t.setLineSpacing(dp(3), 1); t.setPadding(dp(4), dp(8), dp(4), dp(8)); page.addView(t); }
    private void action(String title, String detail, String symbol, Runnable click) {
        LinearLayout card = new LinearLayout(this); card.setGravity(Gravity.CENTER_VERTICAL); card.setPadding(dp(16), dp(15), dp(16), dp(15)); card.setBackground(shape(CARD, Color.rgb(62,62,62)));
        TextView icon = text(symbol, 22, ACCENT); icon.setGravity(Gravity.CENTER); card.addView(icon, new LinearLayout.LayoutParams(dp(38), -2));
        LinearLayout body = new LinearLayout(this); body.setOrientation(LinearLayout.VERTICAL); body.setPadding(dp(12), 0, dp(8), 0);
        TextView label = text(title, 16, TEXT); body.addView(label);
        if (detail != null) { TextView desc = text(detail, 13, MUTED); desc.setPadding(0, dp(4), 0, 0); body.addView(desc); }
        card.addView(body, new LinearLayout.LayoutParams(0, -2, 1)); card.addView(text("›", 25, MUTED));
        card.setOnClickListener(v -> click.run()); card.setFocusable(true); page.addView(card); gap(8);
    }
    private void showHome() {
        root("home", null);
        TextView top = text("BuffStrap", 14, MUTED); page.addView(top); gap(36);
        ImageView wordmark = new ImageView(this); wordmark.setImageResource(dev.buffstrap.android.R.drawable.buffstrap_wordmark); wordmark.setAdjustViewBounds(true); wordmark.setScaleType(ImageView.ScaleType.FIT_CENTER);
        LinearLayout.LayoutParams wp = new LinearLayout.LayoutParams(-1, dp(72)); wp.gravity = Gravity.CENTER; page.addView(wordmark, wp);
        TextView version = text("Android  ·  " + getVersion() + "  ·  build " + getVersionCode(), 12, MUTED); version.setGravity(Gravity.CENTER); page.addView(version); gap(36);
        action("Launch Roblox", "Open Roblox or install it from a mirror", "➜", this::launchRoblox);
        action("Download / update Roblox", "Unofficial mirror · Android installation required", "↓", () -> robloxInstaller.begin());
        action("FPS Counter", "Start or stop a small movable FPS overlay", "◉", this::fpsMenu);
        action("Configure settings", "FastFlags and Android information", "⚙", this::showSettings);
        action("Favorites", "Save and open Roblox experiences", "☆", this::showFavorites);
        note("Presets are experimental. Choose an access method in settings; writing flags does not prove Roblox accepts them.");
        TextView presets = text("Graphics presets", 20, TEXT); presets.setTypeface(null, Typeface.BOLD); page.addView(presets); gap(8);
        presetSlider("Mesh detail", "Same four LOD distances as Windows BuffStrap", 0, 3, 3, "mesh");
        presetSlider("Texture quality", "0 = lowest, 3 = highest; this does not remove all textures", 0, 3, 1, "texture");
        presetSlider("Rendering quality", "Experimental FRM override, 1–21", 1, 21, 21, "quality");
    }
    private void fpsMenu() {
        new AlertDialog.Builder(this).setTitle("FPS Counter")
            .setMessage("Experimental: samples Roblox's displayed frames through Shizuku. Drag the small overlay to move it; its position is saved. It may show -- if Android does not expose Roblox frame timings. It stays visible over other apps until stopped.")
            .setNegativeButton("Cancel", null)
            .setNeutralButton("Stop counter", (d,w) -> { stopService(new Intent(this, FpsOverlayService.class)); Toast.makeText(this, "FPS counter stopped", Toast.LENGTH_SHORT).show(); })
            .setPositiveButton("Start counter", (d,w) -> startFps()).show();
    }
    private void startFps() {
        if (!android.provider.Settings.canDrawOverlays(this)) {
            new AlertDialog.Builder(this).setTitle("Allow display over apps")
                .setMessage("Android requires this permission to show the counter above Roblox. After allowing it, return here and tap Start counter again.")
                .setNegativeButton("Cancel", null).setPositiveButton("Open settings", (d,w) -> {
                    try { startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()))); }
                    catch (Exception e) { message("Settings unavailable", "Allow BuffStrap to display over other apps in Android settings."); }
                }).show(); return;
        }
        try {
            if (!Shizuku.pingBinder()) { message("Start Shizuku", "Start Shizuku first; the FPS counter needs its read-only frame data access."); return; }
            if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) { pendingShizuku = this::startFps; Shizuku.requestPermission(101); return; }
            if (android.os.Build.VERSION.SDK_INT >= 33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED && !prefs.getBoolean("fps_notification_asked", false)) {
                prefs.edit().putBoolean("fps_notification_asked", true).apply();
                requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 102); return;
            }
            startForegroundService(new Intent(this, FpsOverlayService.class));
            Toast.makeText(this, "FPS counter starting. Drag it to move; stop it here or from its notification.", Toast.LENGTH_LONG).show();
        } catch (Exception e) { message("FPS counter unavailable", "Check Shizuku and overlay permission, then try again."); }
    }
    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        if (requestCode == 102) startFps(); // Notification denial does not block starting; the home menu can stop it.
    }
    private void launchRoblox() {
        Intent launch = getPackageManager().getLaunchIntentForPackage(ROBLOX);
        if (launch == null) {
            new AlertDialog.Builder(this).setTitle("Roblox is not installed").setMessage("Download a Roblox APK from an unofficial mirror and install it with Android? Roblox will appear in your installed apps.").setNegativeButton("Cancel", null).setPositiveButton("Download APK", (d,w) -> robloxInstaller.begin()).show(); return;
        }
        beforeLaunch(() -> { try { startActivity(launch); } catch (ActivityNotFoundException | SecurityException e) { message("Unable to open Roblox", "Please open or install the official Roblox app and try again."); } });
    }
    private void openUri(Uri uri) {
        try { startActivity(new Intent(Intent.ACTION_VIEW, uri)); } catch (ActivityNotFoundException | SecurityException e) { message("Unable to open link", "No app is available to open this link."); }
    }
    private void openPlace(String id) {
        Uri uri = Uri.parse("https://www.roblox.com/games/" + id);
        Intent intent = new Intent(Intent.ACTION_VIEW, uri).setPackage(ROBLOX);
        beforeLaunch(() -> { try { startActivity(intent); } catch (ActivityNotFoundException | SecurityException e) { openUri(uri); } });
    }
    private void showSettings() {
        root("Settings", "Configure your Android companion");
        action("FastFlag editor", "Manage and export a local JSON list", "⚑", this::showFlags);
        action("FastFlag access", "Choose a test method and restore", "⚿", this::showAccess);
        action("About", "Version and Android compatibility", "ⓘ", this::showAbout);
        note("Android package installation is handled by Android. Windows-only mods, account sessions, Discord integration and Roblox settings are not supported.");
    }
    private void showAbout() {
        root("About", "BuffStrap for Android · " + getVersion());
        note("Made by Buffer. BuffStrap is based on Fishstrap and Bloxstrap and is not affiliated with Roblox Corporation.");
        note("Android isolates each app's data. Optional Shizuku or root access can try writing ClientAppSettings.json, but whether Roblox reads it or honors any flag is not verified. Roblox controls sign-in and updates.");
        action("Project on GitHub", "Source, releases and issues", "↗", () -> openUri(Uri.parse("https://github.com/bufferclick/BuffStrap-Android")));
    }
    private JSONObject flags() {
        try { return new JSONObject(prefs.getString("flags", "{}")); } catch (Exception e) { return new JSONObject(); }
    }
    private void saveFlags(JSONObject flags) { prefs.edit().putString("flags", flags.toString()).apply(); }
    private void showFlags() {
        root("FastFlag editor", "Stored locally in BuffStrap");
        note("The editor saves locally. Select an experimental method in FastFlag access to attempt writing these flags when launching. Roblox may ignore the file or flags."); gap(6);
        action("Add FastFlag", "Enter a name and value", "+", () -> editFlag(null));
        action("Paste JSON", "Paste a FastFlag JSON object", "▤", this::pasteFlags);
        action("Import JSON file", "Choose a .json file", "↓", this::importFlags);
        action("Export JSON", "Save the current list to a file", "↑", this::exportFlags);
        JSONObject data = flags(); JSONArray names = data.names();
        if (names == null) { note("No FastFlags yet."); return; }
        for (int i = 0; i < names.length(); i++) {
            String key = names.optString(i); String value = String.valueOf(data.opt(key));
            action(key, value, "⚑", () -> editFlag(key));
        }
    }
    private static final String[] LOD = {"DFIntCSGLevelOfDetailSwitchingDistance", "DFIntCSGLevelOfDetailSwitchingDistanceL12", "DFIntCSGLevelOfDetailSwitchingDistanceL23", "DFIntCSGLevelOfDetailSwitchingDistanceL34"};
    private void presetSlider(String title, String description, int min, int max, int defaultValue, String kind) {
        JSONObject f = flags(); String key = kind.equals("mesh") ? LOD[0] : kind.equals("texture") ? "DFIntTextureQualityOverride" : "DFIntDebugFRMQualityLevelOverride";
        boolean enabled = f.has(key); int initial = defaultValue;
        if (enabled) {
            if (kind.equals("mesh")) { int v = f.optInt(key, 1000); initial = Math.max(0, Math.min(3, v / 250 - 1)); }
            else initial = Math.max(min, Math.min(max, f.optInt(key, defaultValue)));
        }
        LinearLayout card = new LinearLayout(this); card.setOrientation(LinearLayout.VERTICAL); card.setPadding(dp(16), dp(12), dp(16), dp(12)); card.setBackground(shape(CARD, Color.rgb(62,62,62))); page.addView(card); gap(8);
        Switch toggle = new Switch(this); toggle.setText(title); toggle.setTextColor(TEXT); toggle.setTextSize(16); toggle.setChecked(enabled); card.addView(toggle);
        TextView desc = text(description, 13, MUTED); card.addView(desc);
        TextView value = text("Level " + initial, 13, MUTED); card.addView(value);
        SeekBar slider = new SeekBar(this); slider.setMax(max-min); slider.setProgress(initial-min); slider.setEnabled(enabled); card.addView(slider);
        toggle.setOnCheckedChangeListener((button, checked) -> { slider.setEnabled(checked); updatePreset(kind, checked, slider.getProgress()+min); });
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) { value.setText("Level " + (progress+min)); }
            public void onStartTrackingTouch(SeekBar bar) {}
            public void onStopTrackingTouch(SeekBar bar) { if (toggle.isChecked()) updatePreset(kind, true, bar.getProgress()+min); }
        });
    }
    private void updatePreset(String kind, boolean enabled, int level) {
        JSONObject f = flags();
        try {
            if (kind.equals("mesh")) { for (int i=0; i<LOD.length; i++) { if (enabled) f.put(LOD[i], (Math.max(0, Math.min(3, level-i))+1)*250); else f.remove(LOD[i]); } }
            else if (kind.equals("texture")) { if (enabled) { f.put("DFFlagTextureQualityOverrideEnabled", "True"); f.put("DFIntTextureQualityOverride", level); } else { f.remove("DFFlagTextureQualityOverrideEnabled"); f.remove("DFIntTextureQualityOverride"); } }
            else { if (enabled) f.put("DFIntDebugFRMQualityLevelOverride", level); else f.remove("DFIntDebugFRMQualityLevelOverride"); }
            saveFlags(f);
        } catch (Exception e) { message("Could not save preset", e.getMessage()); }
    }
    private String accessMethod() { return prefs.getString("access_method_v2", "none"); }
    private String methodName(String method) {
        if (method.equals("shizuku")) return "Shizuku shared file";
        if (method.equals("root")) return "Root private file";
        return "No access / normal launch";
    }
    private void showAccess() {
        root("FastFlag access", "Experimental methods and diagnostics");
        note("Your previous version required root. For phones without root, install and start Shizuku with wireless debugging, then select Shizuku shared file. No root is needed. Roblox may still ignore the file or flags.");
        action("Access method: " + methodName(accessMethod()), "Choose one method; never applied silently", "⚿", this::chooseAccess);
        action("Shizuku setup guide", "Install, pair and start on Android 11+", "↗", () -> openUri(Uri.parse("https://shizuku.rikka.app/guide/setup/")));
        action("JSON test format: " + prefs.getString("flag_format", "preserve"), "Preserve types, all strings or native booleans/integers", "⚑", this::chooseFormat);
        action("Gray sky test flag", "Add or remove FFlagDebugSkyGray for a visible test", "☁", this::graySkyTest);
        action("Test write without launching", "Attempts selected method and reports read-back", "✓", () -> applyMethod(null));
        action("Restore / remove test file", "Undo changes made by selected method", "↶", this::confirmRestore);
        note("Shizuku uses the shared /data/local/tmp file; other tools can use it too. A backup is kept before the first write. Root uses Roblox's private file. The three JSON formats are different payload tests, not three different file paths. Nothing here bypasses Roblox's allowlist.");
    }
    private void chooseAccess() {
        String[] names = {"No access / normal launch", "Shizuku shared file (no root)", "Root private file"};
        new AlertDialog.Builder(this).setTitle("Choose access method").setItems(names, (d, which) -> {
            if (which == 0) { prefs.edit().putString("access_method_v2", "none").apply(); showAccess(); return; }
            String method = which == 1 ? "shizuku" : "root";
            String details = which == 1 ? "Requires Shizuku running via wireless debugging. BuffStrap will back up and replace /data/local/tmp/ClientAppSettings.json, a shared file that other apps may also use, and force-stop Roblox. Roblox may not read it. Restore it before uninstalling BuffStrap." : "Requires an actually rooted phone with a root manager. BuffStrap will back up and replace Roblox's private ClientAppSettings.json and force-stop Roblox. Roblox may not read it.";
            new AlertDialog.Builder(this).setTitle("Enable experimental method?").setMessage(details).setNegativeButton("Cancel", null).setPositiveButton("Enable", (dd,w) -> { prefs.edit().putString("access_method_v2", method).apply(); showAccess(); }).show();
        }).show();
    }
    private void chooseFormat() {
        String[] names = {"Preserve imported JSON types", "All values as strings", "Native booleans and integers by flag prefix"};
        String[] values = {"preserve", "strings", "native"};
        new AlertDialog.Builder(this).setTitle("JSON format (same destination)").setItems(names, (d, which) -> { prefs.edit().putString("flag_format", values[which]).apply(); showAccess(); }).show();
    }
    private void graySkyTest() {
        JSONObject f = flags(); boolean active = f.has("FFlagDebugSkyGray");
        new AlertDialog.Builder(this).setTitle("Gray sky test").setMessage(active ? "Remove FFlagDebugSkyGray from your saved list?" : "Add FFlagDebugSkyGray=True to your saved list? Roblox may ignore it or it may not visibly affect your chosen experience.").setNegativeButton("Cancel", null).setPositiveButton(active ? "Remove" : "Add", (d,w) -> {
            try { if (active) f.remove("FFlagDebugSkyGray"); else f.put("FFlagDebugSkyGray", "True"); saveFlags(f); showAccess(); } catch (Exception e) { message("Could not save", e.getMessage()); }
        }).show();
    }
    private void confirmRestore() {
        String method = accessMethod();
        if (method.equals("none")) { message("Choose a method", "Select the method you previously used, then choose Restore. Disabling a method does not undo its file changes."); return; }
        new AlertDialog.Builder(this).setTitle("Restore original file?").setMessage("Roblox may be force-stopped. The " + methodName(method) + " backup will be restored, or the file BuffStrap created removed. Changes made by another tool may prevent automatic restore.").setNegativeButton("Cancel", null).setPositiveButton("Restore", (d,w) -> { if (method.equals("root")) rootTask(true, null); else shizukuTask(true, null); }).show();
    }
    private void beforeLaunch(Runnable launch) { if (accessMethod().equals("none")) launch.run(); else applyMethod(launch); }
    private void applyMethod(Runnable launch) {
        if (accessMethod().equals("root")) rootTask(false, launch);
        else if (accessMethod().equals("shizuku")) shizukuTask(false, launch);
        else message("Choose an access method", "Select Shizuku or root first. No access mode only saves flags inside BuffStrap.");
    }
    private void shizukuTask(boolean restore, Runnable launch) {
        try {
            if (!Shizuku.pingBinder()) { message("Start Shizuku first", "Install Shizuku and start it via wireless debugging. Then return here and try again. Open the setup guide for instructions. You can select No access to launch Roblox normally."); return; }
            if (Shizuku.isPreV11()) { message("Shizuku is too old", "Please update Shizuku and start it again."); return; }
            if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                if (Shizuku.shouldShowRequestPermissionRationale()) { message("Shizuku permission denied", "Open Shizuku and grant BuffStrap permission, then try again."); return; }
                pendingShizuku = () -> shizukuTask(restore, launch); Shizuku.requestPermission(101); return;
            }
            String json = FlagFormats.encode(flags(), prefs.getString("flag_format", "preserve"));
            if (json.getBytes(StandardCharsets.UTF_8).length > 65536) { message("Too many flags", "Shizuku tests support at most 64 KB of JSON."); return; }
            AlertDialog progress = new AlertDialog.Builder(this).setTitle("Shizuku").setMessage("Connecting to the Shizuku service…").setCancelable(false).create(); progress.show();
            Handler handler = new Handler(Looper.getMainLooper()); AtomicBoolean done = new AtomicBoolean(false);
            Shizuku.UserServiceArgs args = new Shizuku.UserServiceArgs(new ComponentName(getPackageName(), ShizukuFlagService.class.getName())).processNameSuffix("flagservice").daemon(false).version(1);
            ServiceConnection connection = new ServiceConnection() {
                @Override public void onServiceConnected(ComponentName name, IBinder binder) {
                    if (done.get()) return;
                    new Thread(() -> {
                        String response;
                        try { IFlagService service = IFlagService.Stub.asInterface(binder); response = restore ? service.restore(android.os.Process.myUid()/100000) : service.apply(json, android.os.Process.myUid()/100000); }
                        catch (Exception e) { response = "ERROR: " + e.getMessage(); }
                        String result = response;
                        handler.post(() -> {
                            if (!done.compareAndSet(false, true)) return;
                            try { Shizuku.unbindUserService(args, this, true); } catch (Exception ignored) {}
                            progress.dismiss();
                            if (result == null || result.startsWith("ERROR:")) message("Shizuku operation failed", (result == null ? "No response from Shizuku." : result) + "\n\nRoblox was not launched. Select No access to launch normally.");
                            else if (restore) message("Restore", result);
                            else if (launch != null) { Toast.makeText(MainActivity.this, "File written; Roblox may ignore it.", Toast.LENGTH_LONG).show(); launch.run(); }
                            else message("Write test result", result);
                        });
                    }).start();
                }
                @Override public void onServiceDisconnected(ComponentName name) {}
            };
            try { Shizuku.bindUserService(args, connection); }
            catch (Exception e) { progress.dismiss(); message("Shizuku connection failed", String.valueOf(e.getMessage())); return; }
            handler.postDelayed(() -> { if (done.compareAndSet(false, true)) { try { Shizuku.unbindUserService(args, connection, true); } catch (Exception ignored) {} progress.dismiss(); message("Shizuku timed out", "Check that Shizuku is running and BuffStrap is allowed. Roblox was not launched."); } }, 45000);
        } catch (Exception e) { message("Shizuku unavailable", String.valueOf(e.getMessage())); }
    }
    private void rootTask(boolean restore, Runnable launch) {
        AlertDialog progress = new AlertDialog.Builder(this).setTitle(restore ? "Restoring" : "Writing FastFlags").setMessage("Waiting for root access. Check your root manager for a permission prompt.").setCancelable(false).create(); progress.show();
        String json;
        try { json = FlagFormats.encode(flags(), prefs.getString("flag_format", "preserve")); }
        catch (Exception e) { progress.dismiss(); message("Invalid flags", String.valueOf(e.getMessage())); return; }
        new Thread(() -> {
            try { String result = restore ? RootFlags.restore() : RootFlags.apply(json); runOnUiThread(() -> { progress.dismiss(); if (restore) { prefs.edit().putString("access_method_v2", "none").apply(); message("Restore", result); showAccess(); } else if (launch != null) { Toast.makeText(this, result, Toast.LENGTH_LONG).show(); launch.run(); } else message("Write test result", result); }); }
            catch (Exception e) { runOnUiThread(() -> { progress.dismiss(); message("Root operation failed", (e.getMessage() == null ? "Could not access root." : e.getMessage()) + "\n\nRoblox was not launched. Select No access to launch without it."); }); }
        }).start();
    }
    private EditText input(String hint, String value) { EditText e = new EditText(this); e.setSingleLine(true); e.setTextColor(TEXT); e.setHintTextColor(MUTED); e.setHint(hint); e.setText(value); return e; }
    private void editFlag(String original) {
        JSONObject data = flags(); LinearLayout form = new LinearLayout(this); form.setOrientation(LinearLayout.VERTICAL); form.setPadding(dp(24), 0, dp(24), 0);
        EditText name = input("Flag name", original == null ? "" : original); EditText value = input("Value", original == null ? "" : String.valueOf(data.opt(original))); form.addView(name); form.addView(value);
        AlertDialog.Builder b = new AlertDialog.Builder(this).setTitle(original == null ? "Add FastFlag" : "Edit FastFlag").setView(form).setNegativeButton("Cancel", null).setPositiveButton("Save", null);
        if (original != null) b.setNeutralButton("Delete", (d,w) -> { data.remove(original); saveFlags(data); showFlags(); });
        AlertDialog dialog = b.create(); dialog.setOnShowListener(x -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String n = name.getText().toString().trim(); String val = value.getText().toString();
            if (n.isEmpty() || n.length() > 200 || val.length() > 10000) { name.setError("Enter a name (up to 200 characters) and a value up to 10,000 characters."); return; }
            if (!n.equals(original) && data.has(n)) { name.setError("A flag with this name already exists."); return; }
            try { if (original != null) data.remove(original); data.put(n, val); saveFlags(data); dialog.dismiss(); showFlags(); } catch (Exception e) { message("Could not save", e.getMessage()); }
        })); dialog.show();
    }
    private void pasteFlags() {
        EditText input = new EditText(this);
        input.setTextColor(TEXT); input.setHintTextColor(MUTED); input.setHint("Paste a JSON object here");
        input.setSingleLine(false); input.setMinLines(8); input.setMaxLines(16);
        input.setGravity(Gravity.TOP | Gravity.START);
        input.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        LinearLayout form = new LinearLayout(this); form.setPadding(dp(20), 0, dp(20), 0); form.addView(input, new LinearLayout.LayoutParams(-1, -2));
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle("Paste FastFlag JSON").setView(form).setNegativeButton("Cancel", null).setPositiveButton("Continue", null).create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            try { JSONObject incoming = FlagImport.parse(input.getText().toString()); dialog.dismiss(); confirmImport(incoming); }
            catch (Exception e) { input.setError(e.getMessage() == null ? "Invalid JSON" : e.getMessage()); }
        }));
        dialog.show();
    }
    private void confirmImport(JSONObject incoming) {
        new AlertDialog.Builder(this).setTitle("Import " + incoming.length() + " flags?")
            .setMessage("Merge adds these flags and replaces matching names. Replace removes your current list first. Roblox may ignore unsupported flags.")
            .setNegativeButton("Cancel", null)
            .setNeutralButton("Replace", (d,w) -> { saveFlags(incoming); showFlags(); })
            .setPositiveButton("Merge", (d,w) -> { try { saveFlags(FlagImport.merge(flags(), incoming)); showFlags(); } catch (Exception e) { message("Import failed", String.valueOf(e.getMessage())); } }).show();
    }
    private void importFlags() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("application/json").addCategory(Intent.CATEGORY_OPENABLE);
        try { startActivityForResult(i, IMPORT_FLAGS); } catch (ActivityNotFoundException e) { message("Unavailable", "No document picker is available."); }
    }
    private void exportFlags() {
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/json").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE, "ClientAppSettings.json");
        try { startActivityForResult(i, EXPORT_FLAGS); } catch (ActivityNotFoundException e) { message("Unavailable", "No document picker is available."); }
    }
    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (robloxInstaller.onResult(request, result)) return;
        if (result != RESULT_OK || data == null || data.getData() == null) return;
        try {
            if (request == EXPORT_FLAGS) {
                try (OutputStream out = getContentResolver().openOutputStream(data.getData(), "wt")) { if (out == null) throw new Exception("Cannot open the selected file."); out.write(flags().toString(2).getBytes(StandardCharsets.UTF_8)); }
                Toast.makeText(this, "FastFlags exported", Toast.LENGTH_SHORT).show();
            } else if (request == IMPORT_FLAGS) {
                ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                try (InputStream in = getContentResolver().openInputStream(data.getData())) {
                    if (in == null) throw new Exception("Cannot open the selected file."); byte[] buffer = new byte[4096]; int n;
                    while ((n = in.read(buffer)) != -1) { if (bytes.size() + n > MAX_IMPORT) throw new Exception("File exceeds 1 MB."); bytes.write(buffer, 0, n); }
                }
                confirmImport(FlagImport.parse(bytes.toString("UTF-8")));
            }
        } catch (Exception e) { message("File error", e.getMessage() == null ? "Could not read or write the file." : e.getMessage()); }
    }
    private JSONArray favorites() { try { return new JSONArray(prefs.getString("favorites", "[]")); } catch (Exception e) { return new JSONArray(); } }
    private void saveFavorites(JSONArray a) { prefs.edit().putString("favorites", a.toString()).apply(); }
    private void showFavorites() {
        root("Favorites", "Your saved Roblox experiences"); action("Add a favorite", "Save an experience by place ID", "+", () -> editFavorite(-1));
        JSONArray items = favorites(); if (items.length() == 0) note("No favorites yet. Add a place ID to get started.");
        for (int i = 0; i < items.length(); i++) {
            JSONObject item = items.optJSONObject(i); if (item == null) continue; final int index = i; String id = item.optString("id");
            action(item.optString("name"), "Place " + id, "☆", () -> new AlertDialog.Builder(this).setTitle(item.optString("name")).setItems(new String[]{"Play", "Edit", "Delete"}, (d,which) -> {
                if (which == 0) openPlace(id); else if (which == 1) editFavorite(index); else new AlertDialog.Builder(this).setTitle("Delete favorite?").setMessage(item.optString("name")).setNegativeButton("Cancel", null).setPositiveButton("Delete", (dd,w) -> { JSONArray list = favorites(); JSONArray updated = new JSONArray(); for (int j=0;j<list.length();j++) if (j != index) updated.put(list.opt(j)); saveFavorites(updated); showFavorites(); }).show();
            }).show());
        }
    }
    private void editFavorite(int index) {
        JSONArray list = favorites(); JSONObject old = index < 0 ? null : list.optJSONObject(index);
        LinearLayout form = new LinearLayout(this); form.setOrientation(LinearLayout.VERTICAL); form.setPadding(dp(24), 0, dp(24), 0);
        EditText name = input("Name", old == null ? "" : old.optString("name")); EditText id = input("Place ID (numbers only)", old == null ? "" : old.optString("id")); id.setInputType(android.text.InputType.TYPE_CLASS_NUMBER); form.addView(name); form.addView(id);
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle(index < 0 ? "Add favorite" : "Edit favorite").setView(form).setNegativeButton("Cancel", null).setPositiveButton("Save", null).create();
        dialog.setOnShowListener(x -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String n = name.getText().toString().trim(), p = id.getText().toString().trim();
            if (n.isEmpty() || n.length() > 100) { name.setError("Enter a name of up to 100 characters."); return; }
            if (!p.matches("[1-9][0-9]{0,19}")) { id.setError("Enter a valid numeric place ID."); return; }
            try { JSONObject item = new JSONObject().put("name", n).put("id", p); if (index < 0) list.put(item); else list.put(index, item); saveFavorites(list); dialog.dismiss(); showFavorites(); } catch (Exception e) { message("Could not save", e.getMessage()); }
        })); dialog.show();
    }
    private String getVersion() { try { return getPackageManager().getPackageInfo(getPackageName(), 0).versionName; } catch (Exception e) { return ""; } }
    private long getVersionCode() { try { android.content.pm.PackageInfo info = getPackageManager().getPackageInfo(getPackageName(), 0); return android.os.Build.VERSION.SDK_INT >= 28 ? info.getLongVersionCode() : info.versionCode; } catch (Exception e) { return 0; } }
    private void message(String title, String body) { new AlertDialog.Builder(this).setTitle(title).setMessage(body).setPositiveButton("OK", null).show(); }
    @Override public void onBackPressed() { if (!screen.equals("home")) showHome(); else super.onBackPressed(); }
}
