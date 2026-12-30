package com.qatra.app;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;

// شكلا الصوت الأزرقان: أنبوب الكريستال (3) وشريط الحافة (4). كل الفرش والتدرجات تُبنى مرة واحدة
final class VolumeSkin {
    static final int CRYSTAL = 3, EDGE = 4;
    static final int EDGE_W = 56, EDGE_H = 210; // dp
    // مجرى السائل في كل شكل: {مستوى السطح عند 100 ، وعند 0} بالـ dp
    static final float EDGE_TOP = 66, EDGE_BOTTOM = 170, TUBE_TOP = 58, TUBE_BOTTOM = 210;

    private final boolean edge;
    private final float d;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path shell = new Path(), cavity = new Path(), liquid = new Path(), speaker = new Path();
    private final RectF r = new RectF();
    private final LinearGradient glass, water, shine, rim, pill;

    VolumeSkin(int theme, float density) {
        edge = theme == EDGE;
        d = density;
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        text.setTextAlign(Paint.Align.CENTER);
        text.setTypeface(Typeface.DEFAULT_BOLD);
        text.setColor(0xFFFFFFFF);
        if (edge) {
            // منحنيان مقعّران يدمجان الشريط بالحافة اليمنى من أعلى ومن أسفل
            float w = EDGE_W, left = w - 34;
            shell.moveTo(w, 0);
            shell.cubicTo(w, 18, left, 12, left, 36);
            shell.lineTo(left, EDGE_H - 36);
            shell.cubicTo(left, EDGE_H - 12, w, EDGE_H - 18, w, EDGE_H);
            shell.close();
            r.set(w - 28, 28, w - 6, EDGE_BOTTOM + 3);
            cavity.addRoundRect(r, 11, 11, Path.Direction.CW);
        } else {
            r.set(24, 44, 60, 254);
            shell.addRoundRect(r, 18, 18, Path.Direction.CW);
            r.set(29, 49, 55, 249);
            cavity.addRoundRect(r, 13, 13, Path.Direction.CW);
        }
        float x0 = edge ? EDGE_W - 34 : 24, x1 = edge ? EDGE_W : 60;
        float low = edge ? EDGE_BOTTOM : TUBE_BOTTOM + 39;
        glass = new LinearGradient(x0, 0, x1, 0, new int[]{0xF0101D38, 0xE6081122, 0xF50A1630},
                null, Shader.TileMode.CLAMP);
        water = new LinearGradient(0, 45, 0, low, new int[]{0xFF4C86E0, 0xFF1E4C9C, 0xFF0C2456},
                new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP);
        shine = new LinearGradient(x0, 0, x1, 0,
                new int[]{0x66FFFFFF, 0x0DFFFFFF, 0x00FFFFFF, 0x26FFFFFF}, new float[]{0f, 0.28f, 0.75f, 1f},
                Shader.TileMode.CLAMP);
        rim = new LinearGradient(0, edge ? 0 : 44, 0, edge ? EDGE_H : 254,
                new int[]{0x99CFE0FF, 0x33CFE0FF, 0x66CFE0FF}, null, Shader.TileMode.CLAMP);
        pill = new LinearGradient(0, -20, 0, 20, new int[]{0xF2223A66, 0xE60B1730}, null, Shader.TileMode.CLAMP);
        // سماعة صغيرة حول المركز
        speaker.moveTo(-6, -3);
        speaker.lineTo(-3, -3);
        speaker.lineTo(2, -7);
        speaker.lineTo(2, 7);
        speaker.lineTo(-3, 3);
        speaker.lineTo(-6, 3);
        speaker.close();
    }

    // level: موضع السائل ، number: الرقم المعروض ، tilt: ميل السطح بالـ dp
    void draw(Canvas c, float level, int number, float tilt) {
        c.save();
        c.scale(d, d);
        fill.setStyle(Paint.Style.FILL);
        fill.setShader(glass);
        c.drawPath(shell, fill);

        float cx = edge ? EDGE_W - 17 : 42;
        float half = edge ? 11 : 13;
        float top = edge ? EDGE_TOP : TUBE_TOP, bottom = edge ? EDGE_BOTTOM : TUBE_BOTTOM;
        float f = Math.max(0f, Math.min(1.04f, level));
        float y = bottom - f * (bottom - top);
        float lean = Math.max(-4f, Math.min(4f, tilt));
        if (edge) lean = Math.max(-1f, Math.min(1f, tilt)); // ميل خفيف حتى لا ينفصل السطح عن الكبسولة

        c.save();
        c.clipPath(cavity);
        fill.setShader(null);
        fill.setColor(0x73000000);
        c.drawPath(cavity, fill);
        // السائل بسطح مقعّر (meniscus): طرفاه أعلى من وسطه
        liquid.reset();
        liquid.moveTo(cx - half, y - 2 - lean);
        liquid.quadTo(cx, y + 6, cx + half, y - 2 + lean);
        liquid.lineTo(cx + half, 260);
        liquid.lineTo(cx - half, 260);
        liquid.close();
        fill.setShader(water);
        c.drawPath(liquid, fill);
        liquid.reset();
        liquid.moveTo(cx - half, y - 2 - lean);
        liquid.quadTo(cx, y + 6, cx + half, y - 2 + lean);
        line.setShader(null);
        line.setColor(0xE6BFD8FF);
        line.setStrokeWidth(1.4f);
        c.drawPath(liquid, line);
        c.restore();

        fill.setShader(shine);
        c.drawPath(shell, fill);
        line.setShader(rim);
        line.setStrokeWidth(1.2f);
        c.save();
        if (edge) c.clipRect(0, 0, EDGE_W - 0.8f, EDGE_H); // لا خط على حافة الشاشة نفسها
        c.drawPath(shell, line);
        c.restore();

        // أيقونة السماعة محفورة في الأسفل
        c.save();
        c.translate(cx, edge ? 186 : 232);
        fill.setShader(null);
        fill.setColor(0xB3CFE0FF);
        c.drawPath(speaker, fill);
        line.setShader(null);
        line.setColor(0xB3CFE0FF);
        line.setStrokeWidth(1.3f);
        r.set(-2, -5, 7, 5);
        c.drawArc(r, -50, 100, false, line);
        c.restore();

        if (edge) {
            // كبسولة الرقم: قاعها يغمر سطح السائل فلا يبقى أي فراغ
            c.save();
            c.translate(cx, y + 4 - 20);
            r.set(-15, -20, 15, 20);
            fill.setShader(pill);
            c.drawRoundRect(r, 15, 15, fill);
            line.setColor(0x40CFE0FF);
            line.setStrokeWidth(1);
            c.drawRoundRect(r, 15, 15, line);
            // لمعتان منحنيتان: أعلى اليسار وأسفل اليمين
            line.setColor(0xD9FFFFFF);
            line.setStrokeWidth(1.5f);
            r.set(-12, -17, 12, 7);
            c.drawArc(r, 195, 60, false, line);
            line.setColor(0x73FFFFFF);
            r.set(-12, -7, 12, 17);
            c.drawArc(r, 15, 60, false, line);
            text.setTextSize(number >= 100 ? 12 : 14);
            c.drawText(String.valueOf(number), 0, 5, text);
            c.restore();
        } else {
            line.setColor(0x80FFFFFF);
            line.setStrokeWidth(2);
            c.drawLine(31, 66, 31, 150, line);
            text.setTextSize(19);
            c.drawText(String.valueOf(number), cx, 31, text);
        }
        c.restore();
    }
}
