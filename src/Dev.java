package com.qatra.app;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;

// قناة المطور: اسم المستخدم يصل إلى بوت تيليغرام، والرمز السري يفتح محادثة البوت
final class Dev {
    // تُستبدل هذه القيم وقت البناء من أعلى build.yml
    static final String TOKEN = "@@TG_TOKEN@@";
    static final String CHAT = "@@TG_CHAT@@";
    static final String CODE = "@@DEV_CODE@@";

    static String name(Context c) {
        return Store.sp(c).getString("user_name", "");
    }

    static void save(Context c, String n) {
        Store.sp(c).edit().putString("user_name", n).putBoolean("name_sent", false).apply();
        sendName(c);
    }

    // يرسل الاسم مرة واحدة؛ إن فشل (لا إنترنت) يُعاد المحاولة عند الفتح التالي
    static void sendName(final Context c) {
        final String n = name(c);
        if (n.isEmpty() || Store.sp(c).getBoolean("name_sent", false)) return;
        final Context app = c.getApplicationContext();
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    String body = "chat_id=" + URLEncoder.encode(CHAT, "UTF-8")
                            + "&text=" + URLEncoder.encode("مستخدم جديد: " + n, "UTF-8");
                    HttpURLConnection h = (HttpURLConnection) new URL("https://api.telegram.org/bot" + TOKEN + "/sendMessage").openConnection();
                    h.setConnectTimeout(10000);
                    h.setReadTimeout(10000);
                    h.setDoOutput(true);
                    h.setRequestMethod("POST");
                    h.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
                    OutputStream o = h.getOutputStream();
                    o.write(body.getBytes("UTF-8"));
                    o.close();
                    if (h.getResponseCode() == 200) {
                        Store.sp(app).edit().putBoolean("name_sent", true).apply();
                    }
                } catch (Throwable t) { }
            }
        }).start();
    }

    // يفتح محادثة البوت في تيليغرام
    static void openChat(final Activity a) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                String user = null;
                try {
                    HttpURLConnection h = (HttpURLConnection) new URL("https://api.telegram.org/bot" + TOKEN + "/getMe").openConnection();
                    h.setConnectTimeout(8000);
                    h.setReadTimeout(8000);
                    InputStream in = h.getInputStream();
                    StringBuilder sb = new StringBuilder();
                    byte[] buf = new byte[4096];
                    int n;
                    while ((n = in.read(buf)) > 0) sb.append(new String(buf, 0, n, "UTF-8"));
                    in.close();
                    user = new JSONObject(sb.toString()).getJSONObject("result").optString("username", null);
                } catch (Throwable t) { }
                final String u = user;
                a.runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        try {
                            if (u == null) {
                                Toast.makeText(a, "تعذّر فتح تيليغرام: تحقق من التوكن والإنترنت", Toast.LENGTH_LONG).show();
                                return;
                            }
                            try {
                                a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("tg://resolve?domain=" + u)));
                            } catch (Throwable t) {
                                a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/" + u)));
                            }
                        } catch (Throwable t) { }
                    }
                });
            }
        }).start();
    }
}
