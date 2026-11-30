package dev.buffstrap.android;
import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;
public class FlagImportTest {
    @Test public void validAndMerge() throws Exception {
        JSONObject old = FlagImport.parse("{\"FFlagDebugSkyGray\":\"True\",\"DFIntTextureQualityOverride\":3}");
        JSONObject add = FlagImport.parse("{\"DFIntTextureQualityOverride\":0,\"DFFlagTextureQualityOverrideEnabled\":true}");
        JSONObject result = FlagImport.merge(old, add);
        assertEquals("True", result.getString("FFlagDebugSkyGray")); assertEquals(0, result.getInt("DFIntTextureQualityOverride")); assertEquals(3, old.getInt("DFIntTextureQualityOverride"));
    }
    @Test public void rejectsInvalidValuesAndTrailingText() throws Exception {
        for (String bad : new String[]{"[]", "{} junk", "{\"x\":null}", "{\"x\":{}}", "{\"x\":[]}", "{\"\":1}"}) {
            try { FlagImport.parse(bad); fail(bad); } catch (Exception expected) { }
        }
    }
}
