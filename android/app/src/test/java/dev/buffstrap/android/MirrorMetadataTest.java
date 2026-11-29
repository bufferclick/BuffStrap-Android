package dev.buffstrap.android;
import org.junit.Test;
import org.json.JSONObject;
import static org.junit.Assert.*;
public class MirrorMetadataTest {
    private JSONObject sample() throws Exception { return new JSONObject().put("platform", "android").put("kind", "apk").put("version", "2.738.1397").put("sha256", "a".repeat(64)).put("url", "https://abc.r2.cloudflarestorage.com/object?signature=temporary").put("sizeBytes", 2000000).put("versionCode", 3092); }
    @Test public void acceptsSingleApkMetadata() throws Exception { MirrorMetadata m = MirrorMetadata.parse(sample().toString()); assertEquals(3092, m.versionCode); }
    @Test public void rejectsBundleAndUnexpectedHost() throws Exception {
        try { MirrorMetadata.parse(sample().put("kind", "xapk").toString()); fail(); } catch (Exception expected) {}
        try { MirrorMetadata.parse(sample().put("url", "https://attacker.example/object").toString()); fail(); } catch (Exception expected) {}
        try { MirrorMetadata.parse(sample().put("url", "http://abc.r2.cloudflarestorage.com/object").toString()); fail(); } catch (Exception expected) {}
    }
}
