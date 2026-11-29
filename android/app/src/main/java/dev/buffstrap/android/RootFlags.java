package dev.buffstrap.android;

import android.os.Process;
import android.util.Base64;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

/** Opt-in root operations against a single Roblox settings file. Never interpolates flag data into shell syntax. */
final class RootFlags {
    private static String directory() { return "/data/user/" + (Process.myUid() / 100000) + "/com.roblox.client/files/exe/ClientSettings"; }
    static String apply(String json) throws Exception {
        String encoded = Base64.encodeToString(json.getBytes(StandardCharsets.UTF_8), Base64.NO_WRAP);
        String dir = directory();
        String script = "set -eu\n" +
            "d='" + dir + "'; parent=${d%/*}; f=$d/ClientAppSettings.json; b=$d/.buffstrap-original; marker=$d/.buffstrap-created\n" +
            "[ -d \"$parent\" ] && [ ! -L \"$parent\" ] || { echo 'Roblox settings parent not found; open Roblox once first.'; exit 1; }\n" +
            "if [ ! -e \"$d\" ]; then mkdir \"$d\"; chown \"$(stat -c '%u:%g' \"$parent\")\" \"$d\"; chmod 700 \"$d\"; restorecon \"$d\"; fi\n" +
            "[ -d \"$d\" ] && [ ! -L \"$d\" ] && [ ! -L \"$f\" ] && [ ! -L \"$b\" ] && [ ! -L \"$marker\" ] || { echo 'Unsafe settings path; no file was changed.'; exit 1; }\n" +
            "if [ ! -e \"$b\" ] && [ ! -e \"$marker\" ]; then if [ -e \"$f\" ]; then cp -p \"$f\" \"$b\"; else touch \"$marker\"; chown \"$(stat -c '%u:%g' \"$d\")\" \"$marker\"; fi; fi\n" +
            "t=$d/.buffstrap-new; [ ! -L \"$t\" ] || exit 1; rm -f \"$t\"\n" +
            "printf '%s' '" + encoded + "' | base64 -d > \"$t\"\n" +
            "chown \"$(stat -c '%u:%g' \"$d\")\" \"$t\"; chmod 600 \"$t\"; restorecon \"$t\"\n" +
            "am force-stop --user " + (Process.myUid() / 100000) + " com.roblox.client\n" +
            "mv -f \"$t\" \"$f\"; restorecon \"$f\"\n" +
            "echo 'Settings file written; Roblox may ignore these flags.'\n";
        return run(script);
    }
    static String restore() throws Exception {
        String dir = directory();
        String script = "set -eu\nd='" + dir + "'; f=$d/ClientAppSettings.json; b=$d/.buffstrap-original; marker=$d/.buffstrap-created\n" +
            "[ -d \"$d\" ] && [ ! -L \"$d\" ] && [ ! -L \"$f\" ] && [ ! -L \"$b\" ] && [ ! -L \"$marker\" ] || { echo 'No safe settings directory found.'; exit 1; }\n" +
            "if [ -f \"$b\" ]; then am force-stop --user " + (Process.myUid() / 100000) + " com.roblox.client; mv -f \"$b\" \"$f\"; restorecon \"$f\"; rm -f \"$marker\"; echo 'Original file restored.'; " +
            "elif [ -f \"$marker\" ]; then am force-stop --user " + (Process.myUid() / 100000) + " com.roblox.client; rm -f \"$f\" \"$marker\"; echo 'BuffStrap-created file removed.'; " +
            "else echo 'No BuffStrap backup exists; nothing changed.'; fi\n";
        return run(script);
    }
    private static String run(String script) throws Exception {
        java.lang.Process p = new ProcessBuilder("su", "-c", script).redirectErrorStream(true).start();
        // Output is deliberately limited and commands never print the JSON contents.
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Thread reader = new Thread(() -> { try (InputStream in = p.getInputStream()) { byte[] b = new byte[1024]; int n; while ((n = in.read(b)) != -1) { if (out.size() < 8192) out.write(b, 0, Math.min(n, 8192 - out.size())); } } catch (Exception ignored) {} });
        reader.start();
        if (!p.waitFor(45, TimeUnit.SECONDS)) { p.destroy(); throw new Exception("Root request timed out. Check your root manager."); }
        reader.join(2000);
        String result = out.toString("UTF-8").trim();
        if (p.exitValue() != 0) throw new Exception(result.isEmpty() ? "Root access denied or command failed." : result);
        return result;
    }
}
