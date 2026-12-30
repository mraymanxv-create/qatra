package com.qatra.app;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

// صيغة ملف النسخة الاحتياطية: {"app":"FLUX","v":1,"prefs":{"المفتاح":{"t":"النوع","v":القيمة}}}
final class BackupData {
    static final int VERSION = 1;

    // مؤقتة أو تشخيصية أو سرّية: لا تُحفظ في الملف ولا تتغير عند الاستعادة
    private static final Set<String> SKIP = new HashSet<String>(Arrays.asList(
            "now_demo", "now_key", "ring_debug", "ring_ok", "popup_debug", "popup_result",
            "flux_paused_until", "name_sent", "c_key"));

    static boolean skipped(String key) {
        return SKIP.contains(key);
    }

    static String write(Map<String, ?> all) throws JSONException {
        JSONObject prefs = new JSONObject();
        for (Map.Entry<String, ?> e : all.entrySet()) {
            if (skipped(e.getKey())) continue;
            Object v = e.getValue();
            JSONObject o = new JSONObject();
            if (v instanceof Boolean) o.put("t", "boolean").put("v", ((Boolean) v).booleanValue());
            else if (v instanceof Integer) o.put("t", "int").put("v", ((Integer) v).intValue());
            else if (v instanceof Long) o.put("t", "long").put("v", ((Long) v).longValue());
            else if (v instanceof Float) o.put("t", "float").put("v", ((Float) v).doubleValue());
            else if (v instanceof String) o.put("t", "string").put("v", (String) v);
            else if (v instanceof Set) {
                JSONArray a = new JSONArray();
                for (Object one : (Set<?>) v) a.put(String.valueOf(one));
                o.put("t", "stringSet").put("v", a);
            } else continue;
            prefs.put(e.getKey(), o);
        }
        return new JSONObject().put("app", "FLUX").put("v", VERSION).put("prefs", prefs).toString(2);
    }

    // يقرأ الملف كله قبل أي كتابة: أي خلل يرمي استثناءً ولا يتغير شيء
    static Map<String, Object> read(String text) throws JSONException {
        JSONObject root = new JSONObject(text);
        if (!"FLUX".equals(root.optString("app")) || root.getInt("v") != VERSION) throw new JSONException("version");
        JSONObject prefs = root.getJSONObject("prefs");
        Map<String, Object> out = new LinkedHashMap<String, Object>();
        JSONArray keys = prefs.names();
        if (keys == null) throw new JSONException("empty");
        for (int i = 0; i < keys.length(); i++) {
            String k = keys.getString(i);
            if (skipped(k)) continue;
            JSONObject o = prefs.getJSONObject(k);
            String t = o.getString("t");
            Object v = o.get("v");
            if (t.equals("boolean") && v instanceof Boolean) out.put(k, v);
            else if (t.equals("int") && v instanceof Number) out.put(k, ((Number) v).intValue());
            else if (t.equals("long") && v instanceof Number) out.put(k, ((Number) v).longValue());
            else if (t.equals("float") && v instanceof Number) out.put(k, ((Number) v).floatValue());
            else if (t.equals("string") && v instanceof String) out.put(k, v);
            else if (t.equals("stringSet") && v instanceof JSONArray) {
                Set<String> set = new HashSet<String>();
                for (int j = 0; j < ((JSONArray) v).length(); j++) set.add(((JSONArray) v).getString(j));
                out.put(k, set);
            } else throw new JSONException("type " + k);
        }
        if (out.isEmpty()) throw new JSONException("empty");
        return out;
    }
}
