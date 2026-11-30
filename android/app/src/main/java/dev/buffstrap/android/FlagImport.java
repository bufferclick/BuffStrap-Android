package dev.buffstrap.android;

import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONTokener;
import java.util.Iterator;

/** Shared validation for pasted JSON and files; never changes saved flags itself. */
final class FlagImport {
    static JSONObject parse(String json) throws Exception {
        if (json.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 1024 * 1024) throw new Exception("JSON exceeds 1 MB.");
        JSONTokener tokener = new JSONTokener(json);
        Object root = tokener.nextValue();
        if (!(root instanceof JSONObject) || tokener.nextClean() != 0) throw new Exception("Enter a single JSON object, with no extra text.");
        JSONObject incoming = (JSONObject) root, normalized = new JSONObject();
        Iterator<String> keys = incoming.keys();
        while (keys.hasNext()) {
            String k = keys.next(); Object val = incoming.get(k);
            if (k.trim().isEmpty() || k.length() > 200 || val == JSONObject.NULL || val instanceof JSONObject || val instanceof JSONArray || !(val instanceof String || val instanceof Boolean || val instanceof Number) || String.valueOf(val).length() > 10000)
                throw new Exception("Flags must have nonempty names and scalar values (strings, numbers or booleans).");
            normalized.put(k, val);
        }
        return normalized;
    }
    static JSONObject merge(JSONObject old, JSONObject incoming) throws Exception {
        JSONObject result = new JSONObject(old.toString());
        Iterator<String> keys = incoming.keys();
        while (keys.hasNext()) { String key = keys.next(); result.put(key, incoming.get(key)); }
        return result;
    }
}
