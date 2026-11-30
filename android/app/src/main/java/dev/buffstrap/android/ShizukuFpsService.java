package dev.buffstrap.android;

import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

/** Read-only, fixed-purpose Shizuku service. It accepts no commands or paths from callers. */
public class ShizukuFpsService extends IFpsService.Stub {
    public ShizukuFpsService() {}
    @Override public void destroy() { System.exit(0); }
    private static String query(String... args) throws Exception {
        String[] cmd = new String[args.length + 2]; cmd[0] = "/system/bin/dumpsys"; cmd[1] = "SurfaceFlinger";
        System.arraycopy(args, 0, cmd, 2, args.length);
        Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        Thread reader = new Thread(() -> {
            try (InputStream in = p.getInputStream()) {
                byte[] b = new byte[4096]; int n;
                while ((n = in.read(b)) != -1) { if (buffer.size() + n > 262144) { p.destroy(); break; } buffer.write(b, 0, n); }
            } catch (Exception ignored) {}
        });
        reader.start();
        if (!p.waitFor(5, TimeUnit.SECONDS)) { p.destroyForcibly(); reader.join(1000); throw new Exception("SurfaceFlinger timed out"); }
        reader.join(1000);
        if (reader.isAlive() || p.exitValue() != 0) throw new Exception("SurfaceFlinger unavailable");
        return new String(buffer.toByteArray(), StandardCharsets.UTF_8);
    }
    @Override public String sample() {
        try {
            String list = query("--list"); FpsFrameData best = null; int candidates = 0;
            for (String line : list.split("\\r?\\n")) {
                String layer = line.trim();
                if (!layer.startsWith("SurfaceView[") || !layer.contains("com.roblox.client/") || layer.length() > 500) continue;
                if (++candidates > 8) break;
                FpsFrameData data = FpsFrameData.parse(query("--latency", layer));
                if (data != null && (best == null || data.newest > best.newest)) best = data;
            }
            if (best == null) return "{}";
            return new JSONObject().put("fps", best.fps).put("newest", best.newest).toString();
        } catch (Exception ignored) { return "{}"; }
    }
}
