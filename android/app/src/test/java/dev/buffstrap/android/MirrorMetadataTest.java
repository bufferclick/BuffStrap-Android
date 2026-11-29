package dev.buffstrap.android;
import org.junit.Test;
import org.json.JSONArray;
import org.json.JSONObject;
import static org.junit.Assert.*;
public class MirrorMetadataTest {
    private JSONObject entry(long code, String type, String abi) throws Exception {
        return new JSONObject().put("package_name", "com.roblox.client").put("version_name", "2.748.1527").put("version_code", code).put("native_code", new JSONArray().put(abi))
            .put("asset", new JSONObject().put("type", type).put("file_sha256", "a".repeat(64)).put("url", "https://data.winudf.com/" + type + "/object?token=x").put("size", 2000000));
    }
    private String response(JSONObject... entries) throws Exception { JSONArray a = new JSONArray(); for (JSONObject e : entries) a.put(e); return new JSONObject().put("version_list", a).toString(); }
    @Test public void selectsHighestCompatibleStandaloneEvenIfUnsorted() throws Exception {
        MirrorMetadata m = MirrorMetadata.parse(response(entry(22294,"APK","arm64-v8a"), entry(20000,"XAPK","arm64-v8a"), entry(100,"APK","arm64-v8a"), entry(40000,"APK","x86_64")), new String[]{"arm64-v8a"}); assertEquals(22294, m.versionCode);
    }
    @Test public void refusesOlderApkWhenNewerSplitExists() throws Exception {
        try { MirrorMetadata.parse(response(entry(100,"APK","arm64-v8a"),entry(200,"XAPK","arm64-v8a")),new String[]{"arm64-v8a"}); fail(); } catch (Exception expected) { assertTrue(expected.getMessage().contains("newer compatible")); }
    }
    @Test public void rejectsWrongHostPackageAndMissingDigest() throws Exception {
        JSONObject e = entry(1,"APK","arm64-v8a"); e.getJSONObject("asset").put("url", "https://attacker.example/APK/a");
        try { MirrorMetadata.parse(response(e),new String[]{"arm64-v8a"}); fail(); } catch (Exception expected) {}
        e = entry(1,"APK","arm64-v8a").put("package_name", "not.roblox");
        try { MirrorMetadata.parse(response(e),new String[]{"arm64-v8a"}); fail(); } catch (Exception expected) {}
        e = entry(1,"APK","arm64-v8a"); e.getJSONObject("asset").put("file_sha256", "");
        try { MirrorMetadata.parse(response(e),new String[]{"arm64-v8a"}); fail(); } catch (Exception expected) {}
    }
}
