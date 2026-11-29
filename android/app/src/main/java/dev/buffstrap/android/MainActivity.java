package dev.buffstrap.android;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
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
import java.util.Iterator;

/** Android companion: never modifies or impersonates the separately installed Roblox app. */
public class MainActivity extends Activity {
    private static final String ROBLOX = "com.roblox.client";
    private static final int IMPORT_FLAGS = 1, EXPORT_FLAGS = 2, MAX_IMPORT = 1024 * 1024;
    private static final int BG = Color.rgb(32, 32, 32), CARD = Color.rgb(45, 45, 45), TEXT = Color.rgb(246, 246, 246), MUTED = Color.rgb(178, 178, 178), ACCENT = Color.rgb(144, 180, 255);
    private SharedPreferences prefs;
    private LinearLayout page;
    private String screen = "home";

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("buffstrap", MODE_PRIVATE);
        showHome();
    }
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
        TextView version = text("Android  ·  " + getVersion(), 12, MUTED); version.setGravity(Gravity.CENTER); page.addView(version); gap(36);
        action("Launch Roblox", "Open the installed Roblox app", "➜", this::launchRoblox);
        action("Configure settings", "FastFlags and Android information", "⚙", this::showSettings);
        action("Favorites", "Save and open Roblox experiences", "☆", this::showFavorites);
        note("Presets are experimental. They write FastFlags only if the optional root method is enabled; Roblox may ignore them.");
        TextView presets = text("Graphics presets", 20, TEXT); presets.setTypeface(null, Typeface.BOLD); page.addView(presets); gap(8);
        presetSlider("Mesh detail", "Same four LOD distances as Windows BuffStrap", 0, 3, 3, "mesh");
        presetSlider("Texture quality", "0 = lowest, 3 = highest; this does not remove all textures", 0, 3, 1, "texture");
        presetSlider("Rendering quality", "Experimental FRM override, 1–21", 1, 21, 21, "quality");
    }
    private void launchRoblox() {
        Intent launch = getPackageManager().getLaunchIntentForPackage(ROBLOX);
        if (launch == null) {
            new AlertDialog.Builder(this).setTitle("Roblox is not installed").setMessage("Install the official Roblox app, then return to BuffStrap to launch it.").setNegativeButton("Cancel", null).setPositiveButton("Open Google Play", (d,w) -> openUri(Uri.parse("https://play.google.com/store/apps/details?id=com.roblox.client"))).show(); return;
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
        action("FastFlag access", "Optional root setup and restore", "⚿", this::showAccess);
        action("About", "Version and Android compatibility", "ⓘ", this::showAbout);
        note("Windows-only features such as client installation, mods, account sessions, Discord integration and Roblox settings cannot be controlled from this app on Android.");
    }
    private void showAbout() {
        root("About", "BuffStrap for Android · " + getVersion());
        note("Made by Buffer. BuffStrap is based on Fishstrap and Bloxstrap and is not affiliated with Roblox Corporation.");
        note("Android isolates each app's data. Optional root access can write a ClientAppSettings.json file, but whether Roblox reads it or honors any flag is not verified. Roblox controls sign-in and updates.");
        action("Project on GitHub", "Source, releases and issues", "↗", () -> openUri(Uri.parse("https://github.com/bufferclick/BuffStrap-Android")));
    }
    private JSONObject flags() {
        try { return new JSONObject(prefs.getString("flags", "{}")); } catch (Exception e) { return new JSONObject(); }
    }
    private void saveFlags(JSONObject flags) { prefs.edit().putString("flags", flags.toString()).apply(); }
    private void showFlags() {
        root("FastFlag editor", "Stored locally in BuffStrap");
        note("The editor saves locally. Enable the experimental root method in FastFlag access to attempt writing these flags when launching. Roblox may ignore the file or flags."); gap(6);
        action("Add FastFlag", "Enter a name and value", "+", () -> editFlag(null));
        action("Import JSON", "Replace this list with a JSON object", "↓", this::importFlags);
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
    private void showAccess() {
        root("FastFlag access", "Experimental · root only");
        note("Root can write the private ClientSettings file for the current Android user. Community reports disagree about whether current Roblox Android builds read it. Roblox's allowlist and updates may prevent any effect. Shizuku and patched APKs are not supported.");
        boolean enabled = prefs.getBoolean("root_flags", false);
        action(enabled ? "Root method: enabled" : "Root method: disabled", enabled ? "Tap to disable future writes" : "Tap to opt in", "⚿", () -> {
            if (enabled) { prefs.edit().putBoolean("root_flags", false).apply(); showAccess(); }
            else new AlertDialog.Builder(this).setTitle("Enable experimental root method?").setMessage("On launch, BuffStrap will request root, back up any existing ClientAppSettings.json, force-stop Roblox and replace that file. This can disrupt Roblox. It does not guarantee the flags work. Use Restore to undo it.").setNegativeButton("Cancel", null).setPositiveButton("Enable", (d,w) -> { prefs.edit().putBoolean("root_flags", true).apply(); showAccess(); }).show();
        });
        action("Restore original file", "Undo the root file change and disable root writes", "↶", () -> new AlertDialog.Builder(this).setTitle("Restore original file?").setMessage("Roblox will be force-stopped. This restores the file backed up before BuffStrap's first write, or removes the file BuffStrap created. Later changes to this file will be lost.").setNegativeButton("Cancel", null).setPositiveButton("Restore", (d,w) -> rootTask(true, null)).show());
    }
    private void beforeLaunch(Runnable launch) {
        if (!prefs.getBoolean("root_flags", false)) { launch.run(); return; }
        rootTask(false, launch);
    }
    private void rootTask(boolean restore, Runnable launch) {
        AlertDialog progress = new AlertDialog.Builder(this).setTitle(restore ? "Restoring" : "Writing FastFlags").setMessage("Waiting for root access. Check your root manager for a permission prompt.").setCancelable(false).create(); progress.show();
        String json = flags().toString();
        new Thread(() -> {
            try { String result = restore ? RootFlags.restore() : RootFlags.apply(json); runOnUiThread(() -> { progress.dismiss(); if (restore) { prefs.edit().putBoolean("root_flags", false).apply(); message("Restore", result); showAccess(); } else { Toast.makeText(this, result, Toast.LENGTH_LONG).show(); launch.run(); } }); }
            catch (Exception e) { runOnUiThread(() -> { progress.dismiss(); message("Root operation failed", (e.getMessage() == null ? "Could not access root." : e.getMessage()) + "\n\nRoblox was not launched. Disable the root method to launch without it."); }); }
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
    private void importFlags() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("application/json").addCategory(Intent.CATEGORY_OPENABLE);
        try { startActivityForResult(i, IMPORT_FLAGS); } catch (ActivityNotFoundException e) { message("Unavailable", "No document picker is available."); }
    }
    private void exportFlags() {
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/json").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE, "ClientAppSettings.json");
        try { startActivityForResult(i, EXPORT_FLAGS); } catch (ActivityNotFoundException e) { message("Unavailable", "No document picker is available."); }
    }
    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data); if (result != RESULT_OK || data == null || data.getData() == null) return;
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
                JSONObject incoming = new JSONObject(bytes.toString("UTF-8")); JSONObject normalized = new JSONObject(); Iterator<String> keys = incoming.keys();
                while (keys.hasNext()) { String k = keys.next(); Object val = incoming.get(k); if (k.trim().isEmpty() || k.length() > 200 || val == JSONObject.NULL || val instanceof JSONObject || val instanceof JSONArray || String.valueOf(val).length() > 10000) throw new Exception("Flags must have nonempty names and scalar values."); normalized.put(k, val); }
                new AlertDialog.Builder(this).setTitle("Replace FastFlags?").setMessage("This replaces your current local list with " + normalized.length() + " imported flags. Roblox may ignore them.").setNegativeButton("Cancel", null).setPositiveButton("Replace", (d,w) -> { saveFlags(normalized); showFlags(); }).show();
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
    private void message(String title, String body) { new AlertDialog.Builder(this).setTitle(title).setMessage(body).setPositiveButton("OK", null).show(); }
    @Override public void onBackPressed() { if (!screen.equals("home")) showHome(); else super.onBackPressed(); }
}
