package com.qatra.app;

import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.BatteryManager;
import android.text.format.DateFormat;

import java.util.Calendar;

// رسم البلاطات الزجاجية على شبكة 440 × 440
final class GlassArt {
    private static final String[] MONTHS = {"يناير", "فبراير", "مارس", "أبريل", "ماي", "يونيو", "يوليوز", "غشت",
            "شتنبر", "أكتوبر", "نونبر", "دجنبر"};

    static Bitmap render(Context ctx, int type, boolean preview) {
        Bitmap b = Bitmap.createBitmap(440, 440, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        tile(c, p, type == Glass.WEATHER ? 0xFFFFC58A : 0xFF7FB2FF);
        Calendar now = Calendar.getInstance();
        if (type == Glass.DIGITAL) digital(ctx, c, p, now);
        else if (type == Glass.ANALOG) analog(c, p, preview ? now : null);
        else if (type == Glass.WEATHER) weather(ctx, c, p);
        else if (type == Glass.BATTERY) battery(ctx, c, p);
        else if (type == Glass.MUSIC) music(ctx, c, p);
        else date(c, p, now);
        return b;
    }

    private static void tile(Canvas c, Paint p, int glow) {
        RectF r = new RectF(24, 20, 416, 412);
        float k = 88;
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xB83A4660);
        p.setShadowLayer(18, 0, 10, 0x99000000);
        c.drawRoundRect(r, k, k, p);
        p.clearShadowLayer();
        p.setColor(0xFFFFFFFF);
        p.setShader(new LinearGradient(0, 20, 0, 412, new int[]{0x3DFFFFFF, 0x0AFFFFFF, 0x14000000},
                new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
        c.drawRoundRect(r, k, k, p);
        p.setShader(new RadialGradient(360, 410, 220, new int[]{(glow & 0xFFFFFF) | 0x40000000, glow & 0xFFFFFF},
                null, Shader.TileMode.CLAMP));
        c.drawRoundRect(r, k, k, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(4);
        p.setShader(new LinearGradient(24, 20, 416, 412, new int[]{0xE6FFFFFF, 0x26FFFFFF, 0x1AFFFFFF, 0x99FFFFFF},
                new float[]{0f, 0.3f, 0.7f, 1f}, Shader.TileMode.CLAMP));
        c.drawRoundRect(r, k, k, p);
        p.setShader(null);
        p.setStrokeWidth(2);
        p.setColor(0x24FFFFFF);
        c.drawRoundRect(new RectF(38, 34, 402, 398), 74, 74, p);
        p.setStyle(Paint.Style.FILL);
    }

    private static void text(Canvas c, Paint p, String s, float x, float y, float size, int color, boolean light) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
        p.setTextSize(size);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(Typeface.create(light ? "sans-serif-light" : "sans-serif", Typeface.NORMAL));
        p.setShadowLayer(8, 0, 3, 0x66000000);
        // النص الطويل يُصغّر حتى يبقى داخل البلاطة
        float w = p.measureText(s);
        if (w > 330) p.setTextSize(size * 330 / w);
        c.drawText(s, x, y, p);
        p.clearShadowLayer();
    }

    private static void line(Canvas c, Paint p, float x1, float y1, float x2, float y2, float width, int color) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth(width);
        p.setColor(color);
        c.drawLine(x1, y1, x2, y2, p);
        p.setStyle(Paint.Style.FILL);
    }

    private static void digital(Context ctx, Canvas c, Paint p, Calendar now) {
        boolean h24 = DateFormat.is24HourFormat(ctx);
        CharSequence t = DateFormat.format(h24 ? "HH:mm" : "hh:mm", now);
        text(c, p, t.toString(), 220, h24 ? 256 : 234, 128, 0xFFF4F7FF, false);
        if (!h24) text(c, p, now.get(Calendar.AM_PM) == Calendar.AM ? "AM" : "PM", 220, 298, 44, 0xB3DCE4F5, false);
    }

    // العقارب نفسها ساعة نظام تتحرك وحدها ، وهنا نرسم العلامات (والعقارب في المعاينة فقط)
    private static void analog(Canvas c, Paint p, Calendar now) {
        for (int i = 0; i < 60; i++) {
            double a = Math.PI * i / 30;
            float s = (float) Math.sin(a), k = (float) -Math.cos(a);
            float in = i % 5 == 0 ? 132 : 152;
            line(c, p, 220 + s * in, 216 + k * in, 220 + s * 164, 216 + k * 164, i % 5 == 0 ? 6 : 2,
                    i % 5 == 0 ? 0xE6F4F7FF : 0x66F4F7FF);
        }
        if (now == null) return;
        double h = Math.PI * (now.get(Calendar.HOUR) + now.get(Calendar.MINUTE) / 60f) / 6;
        double m = Math.PI * now.get(Calendar.MINUTE) / 30;
        line(c, p, 220, 216, 220 + (float) Math.sin(h) * 84, 216 - (float) Math.cos(h) * 84, 12, 0xFFF4F7FF);
        line(c, p, 220, 216, 220 + (float) Math.sin(m) * 122, 216 - (float) Math.cos(m) * 122, 9, 0xFFF4F7FF);
        p.setColor(0xFFFFFFFF);
        c.drawCircle(220, 216, 12, p);
    }

    private static void date(Canvas c, Paint p, Calendar now) {
        p.setColor(0x33FFFFFF);
        c.drawRoundRect(new RectF(160, 22, 280, 62), 18, 18, p);
        line(c, p, 190, 44, 250, 44, 7, 0xB3FFFFFF);
        text(c, p, String.valueOf(now.get(Calendar.DAY_OF_MONTH)), 220, 240, 164, 0xFFF4F7FF, true);
        text(c, p, MONTHS[now.get(Calendar.MONTH)], 220, 312, 54, 0xCCDCE4F5, false);
        text(c, p, Store.DAYS[now.get(Calendar.DAY_OF_WEEK)], 220, 368, 34, 0x99DCE4F5, false);
    }

    private static void battery(Context ctx, Canvas c, Paint p) {
        Intent i = ctx.getApplicationContext().registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        int level = i == null ? 0 : i.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) * 100
                / Math.max(1, i.getIntExtra(BatteryManager.EXTRA_SCALE, 100));
        boolean plugged = i != null && i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0;
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(8);
        p.setColor(0xD9F4F7FF);
        c.drawRoundRect(new RectF(92, 112, 332, 232), 30, 30, p);
        p.setStyle(Paint.Style.FILL);
        c.drawRoundRect(new RectF(340, 148, 360, 196), 8, 8, p);
        int top = level <= 20 && !plugged ? 0xFFFF9A8A : 0xFFBFE9FF;
        int low = level <= 20 && !plugged ? 0xFFE5534B : 0xFF5FB4F5;
        p.setColor(0xFFFFFFFF);
        p.setShader(new LinearGradient(0, 126, 0, 218, top, low, Shader.TileMode.CLAMP));
        float right = 106 + 212 * Math.max(6, level) / 100f;
        c.drawRoundRect(new RectF(106, 126, right, 218), 18, 18, p);
        p.setShader(null);
        if (plugged) {
            Path bolt = new Path();
            bolt.moveTo(226, 136);
            bolt.lineTo(192, 180);
            bolt.lineTo(212, 180);
            bolt.lineTo(204, 212);
            bolt.lineTo(242, 164);
            bolt.lineTo(220, 164);
            bolt.close();
            p.setColor(0xFFFFFFFF);
            p.setShadowLayer(8, 0, 0, 0x99000000);
            c.drawPath(bolt, p);
            p.clearShadowLayer();
        }
        text(c, p, level + "%", 220, 330, 76, 0xFFF4F7FF, false);
    }

    private static void music(Context ctx, Canvas c, Paint p) {
        MusicData m = MusicData.read(ctx);
        // النوتة
        p.setColor(0xFFCFE6FF);
        p.setShadowLayer(16, 0, 0, 0xAA7FB2FF);
        c.drawOval(new RectF(176, 112, 212, 138), p);
        c.drawOval(new RectF(238, 100, 274, 126), p);
        line(c, p, 208, 124, 208, 58, 8, 0xFFCFE6FF);
        line(c, p, 270, 112, 270, 46, 8, 0xFFCFE6FF);
        line(c, p, 208, 60, 270, 48, 14, 0xFFCFE6FF);
        p.clearShadowLayer();
        text(c, p, m.title, 220, 174, 32, 0xE6F4F7FF, false);
        // موجة مرسومة
        for (int i = 0; i < 34; i++) {
            float h = 6 + (float) Math.abs(Math.sin(i * 0.9) * Math.sin(i * 0.33 + 1)) * (m.playing ? 26 : 10);
            line(c, p, 88 + i * 8, 214 - h, 88 + i * 8, 214 + h, 4, 0xB3CFE6FF);
        }
        float x = 76 + 288 * m.part;
        line(c, p, 76, 270, 364, 270, 7, 0x4DFFFFFF);
        line(c, p, 76, 270, x, 270, 7, 0xFFCFE6FF);
        p.setColor(0xFFFFFFFF);
        c.drawCircle(x, 270, 11, p);
        p.setColor(0x33FFFFFF);
        c.drawCircle(220, 340, 38, p);
        p.setColor(0xFFF4F7FF);
        if (m.playing) {
            c.drawRoundRect(new RectF(206, 322, 215, 358), 3, 3, p);
            c.drawRoundRect(new RectF(225, 322, 234, 358), 3, 3, p);
        } else {
            triangle(c, p, 208, 340, 30, 1);
        }
        triangle(c, p, 124, 340, 22, -1);
        line(c, p, 120, 329, 120, 351, 6, 0xFFF4F7FF);
        p.setColor(0xFFF4F7FF);
        triangle(c, p, 298, 340, 22, 1);
        line(c, p, 324, 329, 324, 351, 6, 0xFFF4F7FF);
    }

    private static void triangle(Canvas c, Paint p, float x, float y, float size, int dir) {
        Path t = new Path();
        t.moveTo(x, y - size * 0.6f);
        t.lineTo(x + size * dir, y);
        t.lineTo(x, y + size * 0.6f);
        t.close();
        c.drawPath(t, p);
    }

    private static void weather(Context ctx, Canvas c, Paint p) {
        WeatherData w = WeatherData.read(ctx);
        if (w.place.length() == 0) {
            text(c, p, "اضغط لتحديد", 220, 200, 46, 0xFFF4F7FF, false);
            text(c, p, "موقعك", 220, 262, 46, 0xFFF4F7FF, false);
            return;
        }
        int code = w.code;
        boolean sky = code <= 2, cloud = code >= 1;
        if (sky) {
            float x = cloud ? 280 : 220, y = cloud ? 116 : 154, r = cloud ? 40 : 58;
            p.setColor(w.day ? 0xFFFFE2B0 : 0xFFE4EAFF);
            p.setShadowLayer(28, 0, 0, w.day ? 0xCCFFB75E : 0x99AFC4FF);
            c.drawCircle(x, y, r, p);
            p.clearShadowLayer();
            if (w.day) {
                for (int i = 0; i < 8; i++) {
                    float s = (float) Math.sin(Math.PI * i / 4), k = (float) Math.cos(Math.PI * i / 4);
                    line(c, p, x + s * (r + 14), y + k * (r + 14), x + s * (r + 32), y + k * (r + 32), 7, 0xFFFFD59A);
                }
            }
        }
        if (cloud) {
            Path shape = new Path();
            shape.addRoundRect(new RectF(96, 164, 310, 244), 40, 40, Path.Direction.CW);
            Path bump = new Path();
            bump.addCircle(184, 164, 62, Path.Direction.CW);
            shape.op(bump, Path.Op.UNION);
            bump.reset();
            bump.addCircle(250, 178, 40, Path.Direction.CW);
            shape.op(bump, Path.Op.UNION);
            p.setColor(0xFFFFFFFF);
            p.setShader(new LinearGradient(0, 104, 0, 244, 0xF2FFFFFF, 0x99B7C4DC, Shader.TileMode.CLAMP));
            c.drawPath(shape, p);
            p.setShader(null);
            for (int i = 0; i < 3; i++) {
                float x = 146 + i * 52;
                if ((code >= 51 && code <= 67) || (code >= 80 && code <= 82) || code >= 95) {
                    line(c, p, x + 10, 258, x, 282, 8, 0xFF9CCBFF);
                } else if (code >= 71 && code <= 86) {
                    p.setColor(0xFFFFFFFF);
                    c.drawCircle(x + 4, 270, 8, p);
                } else if (code >= 45 && code <= 48) {
                    line(c, p, 116, 260 + i * 12, 290, 260 + i * 12, 5, 0x99FFFFFF);
                }
            }
        }
        text(c, p, w.temp + "°", 122, 352, 72, 0xFFF4F7FF, false);
        text(c, p, w.sky(), 300, 326, 34, 0xE6F4F7FF, false);
        String place = w.place.length() > 14 ? w.place.substring(0, 13) + "…" : w.place;
        text(c, p, place, 300, 366, 28, 0x99DCE4F5, false);
    }
}
