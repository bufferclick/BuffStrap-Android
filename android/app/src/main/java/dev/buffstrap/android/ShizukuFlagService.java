package dev.buffstrap.android;

import android.system.Os;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.security.MessageDigest;
import java.util.concurrent.TimeUnit;

/** Fixed-purpose Shizuku UserService; never executes caller-provided commands or paths. */
public class ShizukuFlagService extends IFlagService.Stub {
    private static final File DIR = new File("/data/local/tmp");
    private static final File TARGET = new File(DIR, "ClientAppSettings.json");
    private static final File BACKUP = new File(DIR, ".buffstrap-original.json");
    private static final File META = new File(DIR, ".buffstrap-metadata.json");
    private static final int LIMIT = 1024 * 1024;
    public ShizukuFlagService() {}
    @Override public void destroy() { System.exit(0); }
    private static boolean exists(File f) { return Files.exists(f.toPath(), LinkOption.NOFOLLOW_LINKS); }
    private static void safe(File f) throws Exception {
        if (Files.isSymbolicLink(f.toPath()) || (exists(f) && !Files.isRegularFile(f.toPath(), LinkOption.NOFOLLOW_LINKS))) throw new Exception("Unsafe non-regular file: " + f.getName());
    }
    private static byte[] read(File f) throws Exception {
        safe(f); if (f.length() > LIMIT) throw new Exception("Existing file exceeds 1 MB; no changes made."); return Files.readAllBytes(f.toPath());
    }
    private static String hash(byte[] b) throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(b); StringBuilder s = new StringBuilder(); for (byte n : digest) s.append(String.format(java.util.Locale.ROOT, "%02x", n & 255)); return s.toString();
    }
    private static String currentHash() throws Exception { return exists(TARGET) ? hash(read(TARGET)) : "absent"; }
    private static void atomic(File dst, byte[] data, int mode) throws Exception {
        safe(dst); File temp = File.createTempFile(".buffstrap-stage-", ".tmp", DIR);
        try { Files.write(temp.toPath(), data); Os.chmod(temp.getAbsolutePath(), mode); Os.rename(temp.getAbsolutePath(), dst.getAbsolutePath()); }
        finally { if (temp.exists()) temp.delete(); }
    }
    private static void stop(int userId) throws Exception {
        if (userId < 0 || userId > 9999) throw new Exception("Invalid Android user.");
        java.lang.Process p = new ProcessBuilder("/system/bin/am", "force-stop", "--user", String.valueOf(userId), "com.roblox.client").redirectErrorStream(true).start();
        if (!p.waitFor(15, TimeUnit.SECONDS)) { p.destroy(); throw new Exception("Force-stop timed out."); }
        if (p.exitValue() != 0) { ByteArrayOutputStream b = new ByteArrayOutputStream(); try (InputStream in = p.getInputStream()) { byte[] buf = new byte[1024]; int n; while ((n = in.read(buf)) > 0 && b.size() < 4096) b.write(buf,0,n); } throw new Exception("Could not stop Roblox: " + b.toString("UTF-8")); }
    }
    @Override public synchronized String apply(String json, int userId) {
        try {
            if (json == null || json.getBytes(StandardCharsets.UTF_8).length > 65536) throw new Exception("Flags exceed the 64 KB Shizuku limit.");
            new JSONObject(json); safe(TARGET); safe(BACKUP); safe(META);
            JSONObject meta;
            if (exists(META)) {
                meta = new JSONObject(new String(read(META), StandardCharsets.UTF_8));
                if (!meta.getString("lastHash").equals(currentHash())) throw new Exception("The shared file changed outside BuffStrap. Restore it manually before continuing.");
                if (meta.getBoolean("hadOriginal") && !exists(BACKUP)) throw new Exception("Original backup is missing; no changes made.");
            } else {
                if (exists(BACKUP)) throw new Exception("Existing backup without metadata; no changes made.");
                boolean hadOriginal = exists(TARGET);
                if (hadOriginal && Os.stat(TARGET.getAbsolutePath()).st_uid != Os.getuid()) throw new Exception("The existing shared file belongs to another user; refusing to replace it.");
                int mode = hadOriginal ? (Os.stat(TARGET.getAbsolutePath()).st_mode & 0777) : 0644;
                String originalHash = currentHash();
                if (hadOriginal) atomic(BACKUP, read(TARGET), 0600);
                meta = new JSONObject().put("hadOriginal", hadOriginal).put("mode", mode).put("lastHash", originalHash);
                atomic(META, meta.toString().getBytes(StandardCharsets.UTF_8), 0600);
            }
            stop(userId);
            byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
            atomic(TARGET, bytes, 0644);
            if (!hash(bytes).equals(currentHash())) throw new Exception("Read-back did not match the settings written.");
            meta.put("lastHash", hash(bytes)); atomic(META, meta.toString().getBytes(StandardCharsets.UTF_8), 0600);
            return "Written and read back from /data/local/tmp/ClientAppSettings.json. This does not prove Roblox loaded or accepted the flags.";
        } catch (Exception e) { return "ERROR: " + e.getMessage(); }
    }
    @Override public synchronized String restore(int userId) {
        try {
            safe(TARGET); safe(BACKUP); safe(META);
            if (!exists(META)) return "No BuffStrap backup was found; nothing changed.";
            JSONObject meta = new JSONObject(new String(read(META), StandardCharsets.UTF_8));
            if (!meta.getString("lastHash").equals(currentHash())) throw new Exception("The shared file changed outside BuffStrap; refusing to overwrite it. Restore manually.");
            if (meta.getBoolean("hadOriginal") && !exists(BACKUP)) throw new Exception("Original backup is missing.");
            stop(userId);
            if (meta.getBoolean("hadOriginal")) atomic(TARGET, read(BACKUP), meta.getInt("mode") & 0777);
            else if (exists(TARGET) && !TARGET.delete()) throw new Exception("Could not remove the BuffStrap file.");
            if (exists(BACKUP) && !BACKUP.delete()) throw new Exception("Restored, but could not remove backup.");
            if (!META.delete()) throw new Exception("Restored, but could not remove metadata.");
            return "Previous shared settings restored. Roblox was stopped.";
        } catch (Exception e) { return "ERROR: " + e.getMessage(); }
    }
}
