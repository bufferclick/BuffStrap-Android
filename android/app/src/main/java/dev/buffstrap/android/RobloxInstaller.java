package dev.buffstrap.android;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import androidx.core.content.FileProvider;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Downloads a single APK from the user-approved third-party mirror into private cache. */
final class RobloxInstaller {
    static final int UNKNOWN_SOURCES = 73, INSTALL_RESULT = 74;
    private static final String INFO = "https://tapi.pureapk.com/v3/get_app_his_version?package_name=com.roblox.client&hl=en";
    // Independently listed by APKMirror and Privacy Guides for the global package. This is
    // not an official Roblox trust statement; fail closed if Roblox rotates keys.
    private static final String ROBLOX_CERT_OLD = "44932ea35a17a267372d71b54d1a0cb3da0dca5113e94406ae2fe18090ba1477";
    private static final String ROBLOX_CERT_NEW = "2bebd189e8d3106401347056c93d045b61e20e22d0c3cbed85474aeb00a3d12a";
    private final Activity activity;
    private final Runnable onInstalled;
    private File readyFile;
    private final AtomicBoolean downloading = new AtomicBoolean(false);
    RobloxInstaller(Activity activity, Runnable onInstalled) { this.activity = activity; this.onInstalled = onInstalled; }
    private void show(String title, String detail) { if (!activity.isFinishing() && !activity.isDestroyed()) new AlertDialog.Builder(activity).setTitle(title).setMessage(detail).setPositiveButton("OK", null).show(); }
    void begin() {
        new AlertDialog.Builder(activity).setTitle("Download Roblox APK?")
            .setMessage("BuffStrap will contact APKPure, an unofficial third-party mirror. Its available version may lag behind Roblox releases. Android will ask you to confirm installation; Roblox will appear in your installed apps. Continue?")
            .setNegativeButton("Cancel", null).setPositiveButton("Check mirror", (d,w) -> lookup()).show();
    }
    private void lookup() {
        AlertDialog progress = new AlertDialog.Builder(activity).setTitle("Checking mirror").setMessage("Looking up the mirrored Android APK…").setCancelable(false).create(); progress.show();
        new Thread(() -> {
            try {
                HttpURLConnection c = open(INFO); String json;
                try {
                    if (c.getResponseCode() != 200) throw new Exception("Mirror returned HTTP " + c.getResponseCode());
                    try (InputStream in = c.getInputStream(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                        byte[] b = new byte[4096]; int n; while ((n = in.read(b)) != -1) { if (out.size() + n > 2097152) throw new Exception("Mirror response too large."); out.write(b, 0, n); } json = out.toString("UTF-8");
                    }
                } finally { c.disconnect(); }
                MirrorMetadata meta = MirrorMetadata.parse(json, Build.SUPPORTED_ABIS);
                activity.runOnUiThread(() -> {
                    progress.dismiss(); if (activity.isFinishing() || activity.isDestroyed()) return;
                    try {
                        PackageInfo current = activity.getPackageManager().getPackageInfo("com.roblox.client", 0);
                        long installedCode = Build.VERSION.SDK_INT >= 28 ? current.getLongVersionCode() : current.versionCode;
                        if (installedCode >= meta.versionCode) {
                            show("No newer mirrored build", "Installed Roblox: " + current.versionName + " (" + installedCode + "). Mirror: " + meta.version + " (" + meta.versionCode + "). The mirror is not newer, so BuffStrap will not attempt a downgrade."); return;
                        }
                    } catch (PackageManager.NameNotFoundException ignored) {}
                    new AlertDialog.Builder(activity).setTitle("APKPure build " + meta.version)
                        .setMessage(String.format(Locale.ROOT, "Download %.1f MB from APKPure? This is the newest compatible build with a usable standalone APK in its response, which may still lag Roblox releases. BuffStrap checks the package name, version, mirror digest and a known signing certificate; Android verifies the APK signature when installing. If Roblox rotates its certificate or the mirror supplies a split bundle, the download will be rejected.", meta.size / 1048576.0))
                        .setNegativeButton("Cancel", null).setPositiveButton("Download", (d,w) -> download(meta)).show();
                });
            } catch (Exception e) { activity.runOnUiThread(() -> { progress.dismiss(); show("Mirror unavailable", safeError(e)); }); }
        }).start();
    }
    private static HttpURLConnection open(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection(); c.setConnectTimeout(20000); c.setReadTimeout(30000); c.setInstanceFollowRedirects(false); c.setRequestProperty("Accept", "application/json, application/octet-stream");
        c.setRequestProperty("User-Agent", "Dalvik/2.1.0 (Linux; U; Android 13; Pixel 5); APKPure/3.20.34 (Aegon)");
        if (url.equals(INFO)) {
            c.setRequestProperty("Ual-Access-Businessid", "projecta");
            c.setRequestProperty("Ual-Access-ProjectA", "{\"device_info\":{\"abis\":[\"arm64-v8a\",\"armeabi-v7a\",\"x86_64\"],\"os_ver\":\"33\",\"platform\":1,\"language\":\"en-US\"},\"host_app_info\":{\"pkg_name\":\"com.apkpure.aegon\",\"sdk_ver\":\"3.20.34\",\"version_code\":3203427,\"version_name\":\"3.20.34\"}}");
        }
        return c;
    }
    private void download(MirrorMetadata meta) {
        if (!downloading.compareAndSet(false, true)) { show("Download in progress", "Wait for the previous download to stop."); return; }
        AtomicBoolean cancelled = new AtomicBoolean(false);
        AlertDialog progress = new AlertDialog.Builder(activity).setTitle("Downloading Roblox").setMessage("Starting…").setNegativeButton("Cancel", (d,w) -> cancelled.set(true)).setCancelable(false).create(); progress.show();
        new Thread(() -> {
            File dir = new File(activity.getCacheDir(), "roblox-installer"); File file = new File(dir, "roblox.apk");
            try {
                if (!dir.exists() && !dir.mkdirs()) throw new Exception("Cannot create temporary storage.");
                if (file.exists() && !file.delete()) throw new Exception("Cannot replace the previous download.");
                HttpURLConnection c = open(meta.url); long total = 0, lastUpdate = 0; MessageDigest digest = MessageDigest.getInstance("SHA-256");
                try {
                    if (c.getResponseCode() != 200) throw new Exception("Download returned HTTP " + c.getResponseCode());
                    try (InputStream in = c.getInputStream(); FileOutputStream out = new FileOutputStream(file)) {
                        byte[] buf = new byte[65536]; int n;
                        while ((n = in.read(buf)) != -1) {
                            if (cancelled.get()) throw new Exception("Download cancelled.");
                            total += n; if (total > meta.size) throw new Exception("Download exceeds the advertised size.");
                            digest.update(buf, 0, n); out.write(buf, 0, n);
                            long now = System.currentTimeMillis();
                            if (now - lastUpdate > 500) { final long done = total; lastUpdate = now; activity.runOnUiThread(() -> progress.setMessage(String.format(Locale.ROOT, "%.1f / %.1f MB", done / 1048576.0, meta.size / 1048576.0))); }
                        }
                        out.getFD().sync();
                    }
                } finally { c.disconnect(); }
                if (cancelled.get()) throw new Exception("Download cancelled.");
                if (total != meta.size || !hex(digest.digest()).equals(meta.hash)) throw new Exception("Download size or SHA-256 does not match the mirror metadata.");
                activity.runOnUiThread(() -> progress.setMessage("Checking package and signing certificate…"));
                verify(file, meta);
                if (cancelled.get()) throw new Exception("Download cancelled.");
                activity.runOnUiThread(() -> { progress.dismiss(); if (activity.isFinishing() || activity.isDestroyed()) { file.delete(); return; } readyFile = file; requestInstall(); });
            } catch (Exception e) { file.delete(); activity.runOnUiThread(() -> { progress.dismiss(); if (!cancelled.get()) show("Download failed", safeError(e)); }); }
            finally { downloading.set(false); }
        }).start();
    }
    private void verify(File file, MirrorMetadata meta) throws Exception {
        PackageManager pm = activity.getPackageManager();
        int flags = Build.VERSION.SDK_INT >= 28 ? PackageManager.GET_SIGNING_CERTIFICATES : PackageManager.GET_SIGNATURES;
        PackageInfo info = pm.getPackageArchiveInfo(file.getAbsolutePath(), flags);
        if (info == null || !"com.roblox.client".equals(info.packageName) || info.applicationInfo == null) throw new Exception("The downloaded file is not a valid Roblox APK.");
        long code = Build.VERSION.SDK_INT >= 28 ? info.getLongVersionCode() : info.versionCode;
        if (code != meta.versionCode || !meta.version.equals(info.versionName)) throw new Exception("APK version differs from mirror metadata.");
        if (info.applicationInfo.minSdkVersion > Build.VERSION.SDK_INT) throw new Exception("This Roblox APK requires a newer Android version.");
        Signature[] signatures = Build.VERSION.SDK_INT >= 28 ? (info.signingInfo == null ? null : info.signingInfo.getApkContentsSigners()) : info.signatures;
        if (signatures == null || signatures.length != 1) throw new Exception("APK signing information is missing or has multiple signers.");
        String certificate = hex(MessageDigest.getInstance("SHA-256").digest(signatures[0].toByteArray()));
        if (!ROBLOX_CERT_OLD.equals(certificate) && !ROBLOX_CERT_NEW.equals(certificate)) throw new Exception("APK signing certificate does not match a known Roblox certificate. No installation was started.");
        Set<String> nativeAbis = new HashSet<>();
        try (ZipFile zip = new ZipFile(file)) {
            java.util.Enumeration<? extends ZipEntry> entries = zip.entries();
            while (entries.hasMoreElements()) { String name = entries.nextElement().getName(); String[] parts = name.split("/"); if (parts.length == 3 && parts[0].equals("lib") && parts[2].endsWith(".so")) nativeAbis.add(parts[1]); }
        }
        boolean compatible = false; for (String abi : Build.SUPPORTED_ABIS) if (nativeAbis.contains(abi)) compatible = true;
        if (!compatible) throw new Exception("The APK does not contain native libraries for this device's CPU.");
    }
    private void requestInstall() {
        if (readyFile == null || !readyFile.isFile()) { show("Download missing", "Please download the APK again."); return; }
        if (!activity.getPackageManager().canRequestPackageInstalls()) {
            new AlertDialog.Builder(activity).setTitle("Allow APK installs")
                .setMessage("Android requires permission for BuffStrap to request APK installation. You can turn it off again afterward.")
                .setNegativeButton("Cancel", (d,w) -> discard()).setPositiveButton("Open settings", (d,w) -> {
                    try { activity.startActivityForResult(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + activity.getPackageName())), UNKNOWN_SOURCES); }
                    catch (ActivityNotFoundException e) { show("Settings unavailable", "Allow installs from BuffStrap in Android settings and try again."); }
                }).show(); return;
        }
        try {
            Uri uri = FileProvider.getUriForFile(activity, activity.getPackageName() + ".apkfiles", readyFile);
            Intent intent = new Intent(Intent.ACTION_INSTALL_PACKAGE).setData(uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION).putExtra(Intent.EXTRA_RETURN_RESULT, true);
            activity.startActivityForResult(intent, INSTALL_RESULT);
        } catch (Exception e) { show("Installer unavailable", safeError(e)); }
    }
    boolean onResult(int request, int result) {
        if (request == UNKNOWN_SOURCES) { if (activity.getPackageManager().canRequestPackageInstalls()) requestInstall(); else { discard(); show("Install permission not granted", "No installation was started."); } return true; }
        if (request == INSTALL_RESULT) {
            discard();
            if (result == Activity.RESULT_OK) onInstalled.run();
            else show("Installation not completed", "Android cancelled or could not install the APK. The temporary download was removed.");
            return true;
        }
        return false;
    }
    private void discard() { if (readyFile != null) readyFile.delete(); readyFile = null; }
    private static String safeError(Exception e) { String message = e.getMessage(); return message == null || message.contains("http") ? "Please check your connection and try again." : message; }
    private static String hex(byte[] bytes) { StringBuilder b = new StringBuilder(); for (byte v : bytes) b.append(String.format(Locale.ROOT, "%02x", v & 255)); return b.toString(); }
    static void clearOldFiles(Activity activity) {
        File f = new File(new File(activity.getCacheDir(), "roblox-installer"), "roblox.apk");
        if (f.exists() && System.currentTimeMillis() - f.lastModified() > 24L * 60 * 60 * 1000) f.delete();
    }
}
