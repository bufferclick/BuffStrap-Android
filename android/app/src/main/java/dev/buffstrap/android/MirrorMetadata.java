package dev.buffstrap.android;

import org.json.JSONArray;
import org.json.JSONObject;
import java.net.URI;
import java.util.Locale;

/** Selects the newest compatible standalone APK from APKPure's unofficial API. */
final class MirrorMetadata {
    final String version, hash, url;
    final long size, versionCode;
    private MirrorMetadata(String version, String hash, String url, long size, long versionCode) {
        this.version = version; this.hash = hash; this.url = url; this.size = size; this.versionCode = versionCode;
    }
    static MirrorMetadata parse(String json, String[] deviceAbis) throws Exception {
        JSONObject response = new JSONObject(json);
        JSONArray versions = response.getJSONArray("version_list");
        MirrorMetadata best = null; long newestCompatible = 0;
        for (int i = 0; i < versions.length(); i++) {
            try {
                JSONObject entry = versions.getJSONObject(i), asset = entry.getJSONObject("asset");
                if (!"com.roblox.client".equals(entry.optString("package_name"))) continue;
                JSONArray abis = entry.getJSONArray("native_code"); boolean compatible = false;
                for (int a = 0; a < abis.length(); a++) for (String deviceAbi : deviceAbis) if (deviceAbi.equals(abis.optString(a))) compatible = true;
                if (!compatible) continue;
                String type = asset.optString("type");
                if (!"APK".equalsIgnoreCase(type) && !"XAPK".equalsIgnoreCase(type)) continue;
                long advertisedCode = entry.getLong("version_code");
                if (advertisedCode > newestCompatible) newestCompatible = advertisedCode;
                if (!"APK".equalsIgnoreCase(type)) continue;
                String version = entry.getString("version_name"), hash = asset.getString("file_sha256").toLowerCase(Locale.ROOT), url = asset.getString("url");
                long size = asset.getLong("size"), code = entry.getLong("version_code");
                URI uri = new URI(url);
                if (!version.matches("[0-9]+(\\.[0-9]+){1,4}") || !hash.matches("[0-9a-f]{64}") || code <= 0 || size < 1024 * 1024 || size > 1024L * 1024 * 1024) continue;
                if (!"https".equalsIgnoreCase(uri.getScheme()) || !"data.winudf.com".equalsIgnoreCase(uri.getHost()) || !uri.getPath().startsWith("/APK/") || uri.getUserInfo() != null || (uri.getPort() != -1 && uri.getPort() != 443)) continue;
                if (best == null || code > best.versionCode) best = new MirrorMetadata(version, hash, url, size, code);
            } catch (Exception ignored) { /* Skip malformed candidates, never relax validation. */ }
        }
        if (best == null) throw new Exception("No compatible standalone Roblox APK with complete metadata was found. Split bundles are not supported.");
        if (newestCompatible > best.versionCode) throw new Exception("A newer compatible build is listed but is a split bundle or lacks usable APK metadata. No older build will be downloaded.");
        return best;
    }
}
