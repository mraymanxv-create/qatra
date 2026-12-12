package com.qatra.app;

import android.app.PendingIntent;
import android.graphics.Bitmap;

final class Note {
    final String pkg, app, title, text;
    final Bitmap picture;
    final PendingIntent open;
    final long hold;      // مدة البقاء بالملّي ثانية (0 = الافتراضية)
    final boolean call;   // قطرة مكالمة

    Note(String pkg, String app, String title, String text, Bitmap picture, PendingIntent open) {
        this(pkg, app, title, text, picture, open, 0, false);
    }

    Note(String pkg, String app, String title, String text, Bitmap picture, PendingIntent open, long hold, boolean call) {
        this.pkg = pkg;
        this.app = app;
        this.title = title;
        this.text = text;
        this.picture = picture;
        this.open = open;
        this.hold = hold;
        this.call = call;
    }
}
