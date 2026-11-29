package dev.buffstrap.android;

import org.json.JSONObject;
import java.util.Iterator;

/** Serialization alternatives only; they all target the same experimental path. */
final class FlagFormats {
    static String encode(JSONObject input, String format) throws Exception {
        JSONObject result = new JSONObject();
        Iterator<String> keys = input.keys();
        while (keys.hasNext()) {
            String key = keys.next(); Object value = input.get(key);
            if ("strings".equals(format)) {
                String v = String.valueOf(value);
                if (value instanceof Boolean || key.startsWith("FFlag") || key.startsWith("DFFlag")) {
                    if ("true".equalsIgnoreCase(v)) v = "True";
                    if ("false".equalsIgnoreCase(v)) v = "False";
                }
                result.put(key, v);
            } else if ("native".equals(format) && value instanceof String) {
                String v = (String) value;
                if ((key.startsWith("FFlag") || key.startsWith("DFFlag")) && (v.equalsIgnoreCase("true") || v.equalsIgnoreCase("false"))) result.put(key, Boolean.parseBoolean(v.toLowerCase(java.util.Locale.ROOT)));
                else if ((key.startsWith("FInt") || key.startsWith("DFInt")) && v.matches("-?[0-9]+")) {
                    try { result.put(key, Long.parseLong(v)); } catch (NumberFormatException e) { result.put(key, v); }
                } else result.put(key, value);
            } else result.put(key, value);
        }
        return result.toString(2);
    }
}
