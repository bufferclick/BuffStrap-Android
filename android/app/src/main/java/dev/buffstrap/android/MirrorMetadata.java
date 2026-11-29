package dev.buffstrap.android;

import org.json.JSONObject;
import java.net.URI;
import java.util.Locale;

/** Strictly validates metadata before using a third-party mirror URL. */
final class MirrorMetadata {
    final String version, hash, url;
    final long size, versionCode;
    private MirrorMetadata(String version, String hash, String url, long size, long versionCode) {
        this.version = version; this.hash = hash; this.url = url; this.size = size; this.versionCode = versionCode;
    }
    static MirrorMetadata parse(String json) throws Exception {
        JSONObject o = new JSONObject(json);
        if (!"android".equals(o.getString("platform"))) throw new Exception("Mirror returned a non-Android build.");
        if (!"apk".equals(o.getString("kind"))) throw new Exception("The mirror returned a split bundle; only single APKs are supported.");
        String version = o.getString("version"), hash = o.getString("sha256").toLowerCase(Locale.ROOT), url = o.getString("url");
        long size = o.getLong("sizeBytes"), code = o.getLong("versionCode"); URI uri = new URI(url); String host = uri.getHost();
        if (!version.matches("[0-9]+(\\.[0-9]+){1,4}") || !hash.matches("[0-9a-f]{64}") || code <= 0 || size < 1024 * 1024 || size > 1024L * 1024 * 1024) throw new Exception("Invalid mirror version, size or digest.");
        if (!"https".equalsIgnoreCase(uri.getScheme()) || host == null || !host.toLowerCase(Locale.ROOT).endsWith(".r2.cloudflarestorage.com") || uri.getUserInfo() != null || (uri.getPort() != -1 && uri.getPort() != 443)) throw new Exception("Unexpected mirror download host.");
        return new MirrorMetadata(version, hash, url, size, code);
    }
}
