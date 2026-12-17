package com.qatra.app;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.app.PendingIntent;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

// التحديث المباشر: يفحص آخر إصدار على GitHub، وعند الضغط يحمّله ويثبّته من داخل التطبيق
final class Updater {
    static final String REPO = "mraymanxv-create/qatra";
    static final int IDLE = 0, AVAILABLE = 1, DOWNLOADING = 2, INSTALLING = 3;

    static volatile int state = IDLE;
    static volatile int progress = 0;
    static volatile int newVersion = 0;
    static volatile String url = null;
    static volatile long size = 0;

    private static volatile String etag = null;
    private static volatile boolean checking = false;
    private static Runnable listener;
    private static final Handler main = new Handler(Looper.getMainLooper());

    static void listen(Runnable r) {
        listener = r;
    }

    private static void fire() {
        main.post(new Runnable() {
            @Override
            public void run() {
                Runnable l = listener;
                if (l != null) l.run();
            }
        });
    }

    static int current(Context c) {
        try {
            return (int) c.getPackageManager().getPackageInfo(c.getPackageName(), 0).getLongVersionCode();
        } catch (Throwable t) {
            return 0;
        }
    }

    private static int digits(String s) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch >= '0' && ch <= '9') b.append(ch);
        }
        try {
            return b.length() == 0 ? 0 : Integer.parseInt(b.toString());
        } catch (Exception e) {
            return 0;
        }
    }

    // فحص صامت لآخر إصدار؛ لا يعمل أثناء التحميل
    static void check(Context c) {
        if (checking || state == DOWNLOADING || state == INSTALLING) return;
        checking = true;
        final int cur = current(c);
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    HttpURLConnection h = (HttpURLConnection) new URL("https://api.github.com/repos/" + REPO + "/releases/latest").openConnection();
                    h.setConnectTimeout(8000);
                    h.setReadTimeout(8000);
                    h.setRequestProperty("Accept", "application/vnd.github+json");
                    h.setRequestProperty("User-Agent", "FLUX-updater");
                    if (etag != null) h.setRequestProperty("If-None-Match", etag);
                    int code = h.getResponseCode();
                    if (code == 304) {
                        return;
                    }
                    if (code != 200) return;
                    String tag = h.getHeaderField("ETag");
                    StringBuilder sb = new StringBuilder();
                    InputStream in = h.getInputStream();
                    byte[] buf = new byte[8192];
                    int n;
                    while ((n = in.read(buf)) > 0) sb.append(new String(buf, 0, n, "UTF-8"));
                    in.close();
                    JSONObject o = new JSONObject(sb.toString());
                    int v = digits(o.optString("tag_name", ""));
                    String link = null;
                    long sz = 0;
                    JSONArray as = o.optJSONArray("assets");
                    if (as != null) {
                        for (int i = 0; i < as.length(); i++) {
                            JSONObject a = as.optJSONObject(i);
                            if (a != null && a.optString("name", "").endsWith(".apk")) {
                                link = a.optString("browser_download_url", null);
                                sz = a.optLong("size", 0);
                                break;
                            }
                        }
                    }
                    etag = tag;
                    if (state == DOWNLOADING || state == INSTALLING) return;
                    if (v > cur && link != null) {
                        newVersion = v;
                        url = link;
                        size = sz;
                        state = AVAILABLE;
                    } else {
                        state = IDLE;
                    }
                    fire();
                } catch (Throwable t) {
                    // لا إنترنت أو حد الطلبات: نتجاهل بصمت ونحاول لاحقاً
                } finally {
                    checking = false;
                }
            }
        }).start();
    }

    // عند الضغط على الأيقونة
    static void start(final Context c) {
        if (state != AVAILABLE || url == null) return;
        if (!c.getPackageManager().canRequestPackageInstalls()) {
            Toast.makeText(c, "اسمح لـ FLUX بتثبيت التطبيقات ثم اضغط أيقونة التحديث مرة أخرى", Toast.LENGTH_LONG).show();
            try {
                Intent i = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + c.getPackageName()));
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                c.startActivity(i);
            } catch (Throwable t) { }
            return;
        }
        state = DOWNLOADING;
        progress = 0;
        fire();
        final Context app = c.getApplicationContext();
        final String link = url;
        final long expect = size;
        new Thread(new Runnable() {
            @Override
            public void run() {
                PackageInstaller.Session s = null;
                PackageInstaller pi = null;
                int id = -1;
                try {
                    HttpURLConnection h = (HttpURLConnection) new URL(link).openConnection();
                    h.setConnectTimeout(15000);
                    h.setReadTimeout(30000);
                    h.setRequestProperty("User-Agent", "FLUX-updater");
                    long total = h.getContentLengthLong();
                    if (total <= 0) total = expect;
                    InputStream in = h.getInputStream();
                    pi = app.getPackageManager().getPackageInstaller();
                    PackageInstaller.SessionParams sp = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
                    if (total > 0) sp.setSize(total);
                    if (Build.VERSION.SDK_INT >= 31) {
                        try {
                            sp.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED);
                        } catch (Throwable t) { }
                    }
                    id = pi.createSession(sp);
                    s = pi.openSession(id);
                    OutputStream out = s.openWrite("FLUX.apk", 0, total > 0 ? total : -1);
                    byte[] buf = new byte[65536];
                    long got = 0;
                    int last = -1, n;
                    while ((n = in.read(buf)) > 0) {
                        out.write(buf, 0, n);
                        got += n;
                        if (total > 0) {
                            int p = (int) (got * 100 / total);
                            if (p != last) {
                                last = p;
                                progress = p;
                                fire();
                            }
                        }
                    }
                    s.fsync(out);
                    out.close();
                    in.close();
                    state = INSTALLING;
                    fire();
                    Intent ri = new Intent(app, InstallReceiver.class);
                    PendingIntent pend = PendingIntent.getBroadcast(app, id, ri,
                            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE);
                    s.commit(pend.getIntentSender());
                    s.close();
                } catch (Throwable t) {
                    try {
                        if (s != null) s.abandon();
                    } catch (Throwable x) { }
                    fail(app, "تعذّر التحديث: " + t.getClass().getSimpleName() + (t.getMessage() == null ? "" : " " + t.getMessage()));
                }
            }
        }).start();
    }

    // يُستدعى من المستقبِل أو عند الخطأ: نعود لحالة «متاح» ليحاول المستخدم مجدداً
    static void fail(final Context c, final String msg) {
        state = url != null ? AVAILABLE : IDLE;
        fire();
        if (msg != null) {
            main.post(new Runnable() {
                @Override
                public void run() {
                    Toast.makeText(c, msg, Toast.LENGTH_LONG).show();
                }
            });
        }
    }
}
