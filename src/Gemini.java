package com.qatra.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.Base64;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

// قراءة صورة الجدول بالذكاء الاصطناعي (Gemini) وتحويلها إلى حصص
final class Gemini {
    interface Done {
        void ok(JSONArray lessons);

        void fail(String why);
    }

    private static final String[] MODELS = {"gemini-flash-latest", "gemini-2.5-flash", "gemini-2.5-flash-lite", "gemini-2.0-flash"};

    private static final String PROMPT = "This image is a weekly school or university timetable, written in Arabic or French. "
            + "Extract every lesson. Return ONLY JSON of this exact shape: "
            + "{\"lessons\":[{\"day\":N,\"start\":\"HH:MM\",\"end\":\"HH:MM\",\"subject\":\"...\"}]}. "
            + "day is a number: 1=Sunday, 2=Monday, 3=Tuesday, 4=Wednesday, 5=Thursday, 6=Friday, 7=Saturday. "
            + "start and end use 24-hour time with Western digits. "
            + "subject is the short subject name, written in the same language as in the image. "
            + "Merge a lesson that spans several adjacent cells into one lesson. "
            + "Skip empty cells and skip any lesson whose time you cannot read.";

    static void timetable(final Context c, final Uri uri, final Done done) {
        final Handler h = new Handler(Looper.getMainLooper());
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    String key = Store.key(c);
                    if (key.length() < 10) throw new Exception("ضع مفتاح Gemini أولاً في صفحة الكائن");
                    final JSONArray lessons = ask(key, encode(c, uri));
                    h.post(new Runnable() {
                        @Override
                        public void run() {
                            done.ok(lessons);
                        }
                    });
                } catch (final Throwable t) {
                    final String m = t.getMessage() == null ? t.toString() : t.getMessage();
                    h.post(new Runnable() {
                        @Override
                        public void run() {
                            done.fail(m);
                        }
                    });
                }
            }
        }).start();
    }

    private static String encode(Context c, Uri uri) throws Exception {
        InputStream in = c.getContentResolver().openInputStream(uri);
        if (in == null) throw new Exception("تعذّر فتح الصورة");
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeStream(in, null, o);
        in.close();
        int s = 1;
        while (Math.max(o.outWidth, o.outHeight) / s > 2000) s *= 2;
        BitmapFactory.Options o2 = new BitmapFactory.Options();
        o2.inSampleSize = s;
        in = c.getContentResolver().openInputStream(uri);
        if (in == null) throw new Exception("تعذّر فتح الصورة");
        Bitmap b = BitmapFactory.decodeStream(in, null, o2);
        in.close();
        if (b == null) throw new Exception("تعذّرت قراءة الصورة");
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        b.compress(Bitmap.CompressFormat.JPEG, 88, bo);
        return Base64.encodeToString(bo.toByteArray(), Base64.NO_WRAP);
    }

    private static JSONArray ask(String key, String b64) throws Exception {
        JSONObject img = new JSONObject().put("mime_type", "image/jpeg").put("data", b64);
        JSONArray parts = new JSONArray()
                .put(new JSONObject().put("text", PROMPT))
                .put(new JSONObject().put("inline_data", img));
        JSONObject body = new JSONObject()
                .put("contents", new JSONArray().put(new JSONObject().put("parts", parts)))
                .put("generationConfig", new JSONObject().put("responseMimeType", "application/json").put("temperature", 0));
        byte[] data = body.toString().getBytes("UTF-8");
        String last = "تعذّر الاتصال";
        for (int round = 0; round < 3; round++) {
            boolean busy = false;
            for (String model : MODELS) {
                URL u = new URL("https://generativelanguage.googleapis.com/v1beta/models/" + model + ":generateContent");
                HttpURLConnection cn = (HttpURLConnection) u.openConnection();
                cn.setRequestMethod("POST");
                cn.setConnectTimeout(20000);
                cn.setReadTimeout(120000);
                cn.setDoOutput(true);
                cn.setRequestProperty("Content-Type", "application/json");
                cn.setRequestProperty("x-goog-api-key", key);
                OutputStream os = cn.getOutputStream();
                os.write(data);
                os.close();
                int code = cn.getResponseCode();
                InputStream is = code >= 400 ? cn.getErrorStream() : cn.getInputStream();
                String txt = read(is);
                if (code == 400 && txt.contains("API key")) throw new Exception("المفتاح غير صالح، تأكد من نسخه كاملاً");
                if (code == 401 || code == 403) throw new Exception("المفتاح مرفوض من Google");
                if (code == 404) {
                    last = "النموذج غير متاح";
                    continue;
                }
                // 429 و5xx: الخدمة مزدحمة أو انتهت حصة هذا النموذج، نجرب نموذجاً آخر ثم نعيد المحاولة
                if (code == 429 || code >= 500) {
                    busy = true;
                    last = code == 429 ? "انتهى الحد المجاني حالياً، جرّب بعد قليل" : "خدمة Google مزدحمة الآن، جرّب بعد دقيقة (" + code + ")";
                    continue;
                }
                if (code >= 400) throw new Exception("خطأ من الخدمة (" + code + ")");
                try {
                    return parse(txt);
                } catch (Exception pe) {
                    last = pe.getMessage();
                    if (last != null && last.startsWith("لم أجد")) throw pe;
                    busy = true;
                }
            }
            if (!busy) break;
            Thread.sleep(4000L * (round + 1));
        }
        throw new Exception(last);
    }

    private static String read(InputStream is) throws Exception {
        if (is == null) return "";
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = is.read(buf)) > 0) bo.write(buf, 0, n);
        is.close();
        return bo.toString("UTF-8");
    }

    private static JSONArray parse(String resp) throws Exception {
        JSONObject r = new JSONObject(resp);
        JSONArray cand = r.optJSONArray("candidates");
        if (cand == null || cand.length() == 0) throw new Exception("لم يرجع الذكاء الاصطناعي نتيجة");
        JSONArray parts = cand.getJSONObject(0).getJSONObject("content").getJSONArray("parts");
        String t = parts.getJSONObject(0).optString("text", "");
        int a = t.indexOf('{'), b = t.lastIndexOf('}');
        if (a < 0 || b <= a) throw new Exception("تعذّر فهم رد الذكاء الاصطناعي");
        JSONArray in = new JSONObject(t.substring(a, b + 1)).optJSONArray("lessons");
        JSONArray out = new JSONArray();
        if (in != null) {
            for (int i = 0; i < in.length(); i++) {
                JSONObject o = in.optJSONObject(i);
                if (o == null) continue;
                int d = o.optInt("day", 0);
                int s = Store.toMin(o.optString("start", ""));
                String subj = o.optString("subject", "").trim();
                if (d < 1 || d > 7 || s < 0 || subj.isEmpty()) continue;
                int e = Store.toMin(o.optString("end", ""));
                out.put(new JSONObject().put("d", d).put("s", Store.hm(s)).put("e", e < 0 ? "" : Store.hm(e)).put("t", subj));
            }
        }
        if (out.length() == 0) throw new Exception("لم أجد حصصاً واضحة في الصورة، جرّب صورة أوضح");
        return out;
    }

    // ===== أمر صوتي: رد JSON واحد، بمهلة قصيرة =====
    interface Reply {
        void ok(JSONObject action);
        void fail(String why);
    }

    static void command(Context c, final String system, final String user, final Reply done) {
        final String key = Store.key(c);
        final android.os.Handler main = new android.os.Handler(android.os.Looper.getMainLooper());
        new Thread(new Runnable() {
            @Override
            public void run() {
                String why = "Gemini مشغول الآن، أعد المحاولة";
                for (String model : MODELS) {
                    java.net.HttpURLConnection h = null;
                    try {
                        JSONObject body = new JSONObject()
                                .put("system_instruction", new JSONObject().put("parts", new JSONArray().put(new JSONObject().put("text", system))))
                                .put("contents", new JSONArray().put(new JSONObject().put("parts", new JSONArray().put(new JSONObject().put("text", user)))))
                                .put("generationConfig", new JSONObject().put("responseMimeType", "application/json").put("temperature", 0));
                        h = (java.net.HttpURLConnection) new java.net.URL(
                                "https://generativelanguage.googleapis.com/v1beta/models/" + model + ":generateContent").openConnection();
                        h.setConnectTimeout(8000);
                        h.setReadTimeout(15000);
                        h.setRequestMethod("POST");
                        h.setDoOutput(true);
                        h.setRequestProperty("Content-Type", "application/json");
                        h.setRequestProperty("x-goog-api-key", key);
                        java.io.OutputStream out = h.getOutputStream();
                        out.write(body.toString().getBytes("UTF-8"));
                        out.close();
                        int code = h.getResponseCode();
                        if (code == 200) {
                            java.io.InputStream in = h.getInputStream();
                            java.io.ByteArrayOutputStream all = new java.io.ByteArrayOutputStream();
                            byte[] buf = new byte[8192];
                            for (int n; (n = in.read(buf)) > 0; ) all.write(buf, 0, n);
                            in.close();
                            String text = new JSONObject(all.toString("UTF-8")).getJSONArray("candidates").getJSONObject(0)
                                    .getJSONObject("content").getJSONArray("parts").getJSONObject(0).getString("text");
                            final JSONObject action = new JSONObject(text.substring(text.indexOf('{'), text.lastIndexOf('}') + 1));
                            main.post(new Runnable() {
                                @Override
                                public void run() {
                                    done.ok(action);
                                }
                            });
                            return;
                        }
                        if (code == 400 || code == 401 || code == 403) {
                            why = "مفتاح Gemini غير مقبول (" + code + ")";
                            break;
                        }
                        why = code == 429 ? "تجاوزت حد Gemini المجاني مؤقتاً" : "خطأ من Gemini (" + code + ")";
                    } catch (java.net.UnknownHostException e) {
                        why = "لا يوجد إنترنت";
                        break;
                    } catch (Exception e) {
                        why = "تعذر الاتصال بـ Gemini";
                    } finally {
                        if (h != null) h.disconnect();
                    }
                }
                final String message = why;
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        done.fail(message);
                    }
                });
            }
        }).start();
    }
}
