package dev.buffstrap.android;
import org.junit.Test;
import org.json.JSONObject;
import static org.junit.Assert.*;
public class FlagFormatsTest {
    @Test public void formatsPreserveOrConvertScalarsWithoutChangingNames() throws Exception {
        JSONObject source = new JSONObject().put("DFFlagTextureQualityOverrideEnabled", "True").put("DFIntTextureQualityOverride", "1").put("FStringNote", "false");
        JSONObject nativeValues = new JSONObject(FlagFormats.encode(source, "native"));
        assertEquals(true, nativeValues.get("DFFlagTextureQualityOverrideEnabled"));
        assertEquals(1, nativeValues.getInt("DFIntTextureQualityOverride"));
        assertEquals("false", nativeValues.get("FStringNote"));
        JSONObject strings = new JSONObject(FlagFormats.encode(new JSONObject().put("x", false).put("n", 2), "strings"));
        assertEquals("False", strings.get("x")); assertEquals("2", strings.get("n"));
        assertEquals("1", new JSONObject(FlagFormats.encode(source, "preserve")).get("DFIntTextureQualityOverride"));
    }
}
