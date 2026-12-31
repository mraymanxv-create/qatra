package com.qatra.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.SharedPreferences;
import android.net.Uri;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Map;
import java.util.Set;

// حفظ واستعادة عبر منتقي الملفات ، بلا أي إذن تخزين
final class Backup {
    private static final int LIMIT = 2 * 1024 * 1024;

    static void save(final Activity a, final Uri uri) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                String done = "حُفظت النسخة (بدون مفتاح Gemini)";
                try {
                    byte[] bytes = BackupData.write(Store.sp(a).getAll()).getBytes("UTF-8");
                    OutputStream out = a.getContentResolver().openOutputStream(uri, "wt");
                    try {
                        out.write(bytes);
                    } finally {
                        out.close();
                    }
                } catch (Throwable t) {
                    DropService.lastError = "النسخ الاحتياطي: " + t;
                    done = "تعذر حفظ النسخة، جرّب مكاناً آخر";
                }
                say(a, done);
            }
        }).start();
    }

    static void restore(final Activity a, final Uri uri, final Runnable after) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    InputStream in = a.getContentResolver().openInputStream(uri);
                    ByteArrayOutputStream all = new ByteArrayOutputStream();
                    try {
                        byte[] buf = new byte[8192];
                        int n;
                        while ((n = in.read(buf)) > 0) {
                            all.write(buf, 0, n);
                            if (all.size() > LIMIT) throw new Exception("too big");
                        }
                    } finally {
                        in.close();
                    }
                    final Map<String, Object> values = BackupData.read(all.toString("UTF-8"));
                    a.runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            confirm(a, values, after);
                        }
                    });
                } catch (Throwable t) {
                    DropService.lastError = "الاستعادة: " + t;
                    say(a, "الملف ليس نسخة FLUX سليمة. لم يتغير شيء.");
                }
            }
        }).start();
    }

    private static void confirm(final Activity a, final Map<String, Object> values, final Runnable after) {
        if (a.isFinishing() || a.isDestroyed()) return;
        new AlertDialog.Builder(a).setTitle("استعادة النسخة؟")
                .setMessage("ستحل محل إعداداتك وجدولك وملاحظاتك الحالية.")
                .setPositiveButton("استعادة", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int i) {
                        apply(a, values);
                        after.run();
                    }
                }).setNegativeButton("إلغاء", null).show();
    }

    @SuppressWarnings("unchecked")
    private static void apply(Activity a, Map<String, Object> values) {
        SharedPreferences sp = Store.sp(a);
        SharedPreferences.Editor e = sp.edit();
        for (String k : sp.getAll().keySet()) if (!BackupData.skipped(k)) e.remove(k);
        for (Map.Entry<String, Object> one : values.entrySet()) {
            String k = one.getKey();
            Object v = one.getValue();
            if (v instanceof Boolean) e.putBoolean(k, (Boolean) v);
            else if (v instanceof Integer) e.putInt(k, (Integer) v);
            else if (v instanceof Long) e.putLong(k, (Long) v);
            else if (v instanceof Float) e.putFloat(k, (Float) v);
            else if (v instanceof String) e.putString(k, (String) v);
            else if (v instanceof Set) e.putStringSet(k, (Set<String>) v);
        }
        boolean ok = e.commit();
        try {
            ClockWidget.updateAll(a);
            MistWidget.refresh(a, true);
            NowBar.update(a);
            if (DropService.instance != null) {
                DropService.instance.resetDock();
                DropService.instance.camSync();
            }
        } catch (Throwable t) {
            DropService.lastError = "الاستعادة: " + t;
        }
        say(a, ok ? "تمت الاستعادة" : "تعذر حفظ الإعدادات");
    }

    private static void say(final Activity a, final String text) {
        a.runOnUiThread(new Runnable() {
            @Override
            public void run() {
                Toast.makeText(a.getApplicationContext(), text, Toast.LENGTH_LONG).show();
            }
        });
    }
}
