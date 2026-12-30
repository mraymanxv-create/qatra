package com.qatra.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.Toast;

// صف «هدوء مؤقت» داخل بطاقة الحالة
final class PauseRow {
    private static final String[] NAMES = {"30 دقيقة", "ساعة", "ساعتان", "حتى أعيد تشغيله يدوياً"};
    private static final int[] MINUTES = {30, 60, 120, 0}; // 0 = يدوي

    static void add(final Activity a, final LinearLayout card, final Runnable changed) {
        final boolean on = Store.paused(a);
        final long until = Store.sp(a).getLong(Store.PAUSE, 0);
        String sub = !on ? "يخفي كل تأثيرات FLUX فوق الشاشة لفترة"
                : until == Long.MAX_VALUE ? "متوقف حتى تعيد تشغيله"
                : "يعود وحده عند " + android.text.format.DateFormat.getTimeFormat(a).format(new java.util.Date(until));
        final Design.Toggle toggle = new Design.Toggle(a);
        toggle.set(on);
        LinearLayout row = Design.row(a, -1, 0, "هدوء مؤقت", sub, toggle);
        card.addView(row);
        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Design.tap(v);
                if (Store.paused(a)) {
                    set(a, 0);
                    changed.run();
                    return;
                }
                new AlertDialog.Builder(a).setTitle("هدوء لمدة")
                        .setItems(NAMES, new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface d, int i) {
                                set(a, MINUTES[i] == 0 ? Long.MAX_VALUE
                                        : System.currentTimeMillis() + MINUTES[i] * 60000L);
                                changed.run();
                            }
                        }).show();
            }
        });
        // إن انتهت المدة والصفحة مفتوحة نحدّثها
        if (on && until != Long.MAX_VALUE) row.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (!a.isFinishing() && !a.isDestroyed()) changed.run();
            }
        }, Math.max(500, until - System.currentTimeMillis() + 200));
    }

    private static void set(Activity a, long until) {
        Store.sp(a).edit().putLong(Store.PAUSE, until).apply();
        if (DropService.instance != null) DropService.instance.applyPause();
    }

    // أزرار التجربة أثناء الهدوء: نوضّح السبب بدل الصمت
    static boolean blocks(Activity a) {
        if (!Store.paused(a)) return false;
        Toast.makeText(a, "FLUX في هدوء مؤقت، أوقف الهدوء لتجرّب", Toast.LENGTH_SHORT).show();
        return true;
    }
}
