package com.qatra.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Random;

// يرسم ويدجت الساعة: خلفية زجاجية + أرقام كبيرة + اسم اليوم بخط عربي ممدود
final class ClockArt {
    private static Typeface arabic, digits;
    private static boolean tried;
    static final String[] DAYS = {"الأَحَدُ", "الاِثْنَيْنِ", "الثُّلاثَاءُ", "الأَرْبِعَاءُ", "الخَمِيسُ", "الجُمُعَةُ", "السَّبْتُ"};
    static final int[] TINTS = {0xFF14141F, 0xFF5B3FD0, 0xFF1E7BE0, 0xFFFFFFFF};
    static final int[] DAYCOL = {0xFFA99BDB, 0xFFFFFFFF, 0xFF8FF0D0, 0xFFFFB38A, 0xFF7FD4FF};

    static synchronized void load(Context c) {
        if (tried) return;
        tried = true;
        try { arabic = Typeface.createFromAsset(c.getAssets(), "day.ttf"); } catch (Throwable t) { arabic = null; }
        try { digits = Typeface.createFromAsset(c.getAssets(), "digits.ttf"); } catch (Throwable t) { digits = null; }
        if (arabic == null) arabic = Typeface.create("serif", Typeface.BOLD);
        if (digits == null) digits = Typeface.create("sans-serif-condensed", Typeface.BOLD);
    }

    private static boolean mark(char ch) {
        return (ch >= 0x064B && ch <= 0x0652) || ch == 0x0670;
    }

    // يمدّ الكلمة بالتطويل (ـ) بعد الحروف التي تتصل بما بعدها
    static String stretch(String s, int n) {
        ArrayList<Integer> pos = new ArrayList<>();
        String stop = "اأإآدذرزوؤةى";
        int i = 0, len = s.length();
        while (i < len) {
            if (mark(s.charAt(i))) { i++; continue; }
            int end = i + 1;
            while (end < len && mark(s.charAt(end))) end++;
            if (end < len && stop.indexOf(s.charAt(i)) < 0) pos.add(end);
            i = end;
        }
        if (pos.isEmpty() || n <= 0) return s;
        StringBuilder out = new StringBuilder();
        int k = 0;
        for (int j = 0; j < len; j++) {
            out.append(s.charAt(j));
            for (int q = 0; q < pos.size(); q++) {
                if (pos.get(q) == j + 1) {
                    int cnt = n / pos.size() + (q < n % pos.size() ? 1 : 0);
                    for (int z = 0; z < cnt; z++) out.append('ـ');
                }
            }
        }
        return out.toString();
    }

    static Bitmap render(Context ctx, int W, int H) {
        load(ctx);
        SharedPreferences sp = ctx.getSharedPreferences("qatra", 0);
        int op = sp.getInt("c_op", 55);
        int tint = Math.max(0, Math.min(3, sp.getInt("c_tint", 0)));
        int dayc = Math.max(0, Math.min(4, sp.getInt("c_day", 0)));
        boolean h24 = sp.getBoolean("c_24", true);
        boolean fx = sp.getBoolean("c_fx", true);

        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Calendar now = Calendar.getInstance();
        int hh = now.get(Calendar.HOUR_OF_DAY), mm = now.get(Calendar.MINUTE);
        String day = DAYS[now.get(Calendar.DAY_OF_WEEK) - 1];

        // ===== الزجاج =====
        float R = Math.min(W, H) * 0.17f;
        RectF all = new RectF(0, 0, W, H);
        Path round = new Path();
        round.addRoundRect(all, R, R, Path.Direction.CW);
        float a = op / 100f;
        int base = TINTS[tint] & 0xFFFFFF;
        int a1 = (int) (255 * Math.min(1f, a * (tint == 3 ? 0.45f : 1.0f)));
        int a2 = (int) (255 * Math.min(1f, a * (tint == 3 ? 0.20f : 0.55f)));
        p.setStyle(Paint.Style.FILL);
        p.setShader(new LinearGradient(0, 0, W, H, new int[]{(a1 << 24) | base, (a2 << 24) | base},
                null, Shader.TileMode.CLAMP));
        c.drawPath(round, p);
        p.setShader(null);

        int clip = c.save();
        c.clipPath(round);
        // لمعة زجاج من الأعلى
        p.setShader(new LinearGradient(0, 0, 0, H * 0.55f, new int[]{0x38FFFFFF, 0x00FFFFFF},
                null, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, W, H * 0.55f, p);
        // انعكاس مائل
        p.setShader(new LinearGradient(0, 0, W, 0, new int[]{0x00FFFFFF, 0x1EFFFFFF, 0x00FFFFFF},
                new float[]{0.15f, 0.4f, 0.65f}, Shader.TileMode.CLAMP));
        Path sheen = new Path();
        sheen.moveTo(W * 0.25f, 0);
        sheen.lineTo(W * 0.62f, 0);
        sheen.lineTo(W * 0.40f, H);
        sheen.lineTo(W * 0.03f, H);
        sheen.close();
        c.drawPath(sheen, p);
        p.setShader(null);

        if (fx) {
            Random rnd = new Random(7);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(1.5f, H * 0.005f));
            for (int i = 0; i < 5; i++) {
                float x = rnd.nextFloat() * W, y = rnd.nextFloat() * H, len = H * (0.5f + rnd.nextFloat());
                p.setColor(0x22FFFFFF | ((int) (rnd.nextFloat() * 0x28) << 24));
                c.drawLine(x, y, x + len, y - len * 0.42f, p);
            }
            p.setStyle(Paint.Style.FILL);
            for (int i = 0; i < 12; i++) {
                p.setColor(0x44FFFFFF);
                c.drawCircle(rnd.nextFloat() * W, rnd.nextFloat() * H, H * (0.005f + rnd.nextFloat() * 0.010f), p);
            }
        }

        // ===== الأرقام =====
        int shown = h24 ? hh : (hh % 12 == 0 ? 12 : hh % 12);
        String sa = (h24 && shown < 10 ? "0" : "") + shown;
        String sb = (mm < 10 ? "0" : "") + mm;
        p.setStyle(Paint.Style.FILL);
        p.setTypeface(digits);
        p.setTextSize(100f);
        Rect ra = new Rect(), rb = new Rect();
        p.getTextBounds(sa, 0, sa.length(), ra);
        p.getTextBounds(sb, 0, sb.length(), rb);
        float wa = ra.width(), wb = rb.width(), gap = 26f;
        float total = wa + wb + gap;
        float sx = (W * 0.90f) / total;
        float ph = Math.max(ra.height(), rb.height());
        float sy = (H * 0.74f) / ph;
        float x0 = (W - total * sx) / 2f;
        float top = H * 0.05f;
        int s2 = c.save();
        c.translate(x0, top);
        c.scale(sx, sy);
        p.setShader(new LinearGradient(0, 0, 0, ph, new int[]{0xFFF4F4F8, 0xFFCFCFD8, 0x88A0A0AA},
                new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        c.drawText(sa, -ra.left, -ra.top, p);
        c.drawText(sb, wa + gap - rb.left, -rb.top, p);
        p.setShader(null);
        p.setColor(0xFFE2E2EA);
        float cxm = wa + gap / 2f, sq = 6f;
        c.drawRect(cxm - sq, ph * 0.30f - sq, cxm + sq, ph * 0.30f + sq, p);
        c.drawRect(cxm - sq, ph * 0.66f - sq, cxm + sq, ph * 0.66f + sq, p);
        c.restoreToCount(s2);

        // ===== اسم اليوم ممدود بالتطويل ليملأ العرض =====
        Paint t = new Paint(Paint.ANTI_ALIAS_FLAG);
        t.setTypeface(arabic);
        t.setTextAlign(Paint.Align.CENTER);
        float size = H * 0.38f;
        t.setTextSize(size);
        float target = W * 0.96f;
        String word = day;
        for (int n = 0; n <= 36; n++) {
            word = stretch(day, n);
            if (t.measureText(word) >= target * 0.85f) break;
        }
        float tw = Math.max(1f, t.measureText(word));
        // نمدّ الكلمة أفقياً لتصل من الحافة اليسرى إلى اليمنى مهما كان الخط
        float kx = Math.max(0.5f, Math.min(2.6f, target / tw));
        int s3 = c.save();
        c.rotate(-3f, W * 0.5f, H * 0.8f);
        c.scale(kx, 1f, W * 0.5f, H * 0.86f);
        t.setShadowLayer(size * 0.10f, 0, size * 0.04f, 0xAA000000);
        t.setColor(DAYCOL[dayc]);
        c.drawText(word, W * 0.5f, H * 0.86f, t);
        c.restoreToCount(s3);

        c.restoreToCount(clip);

        // حافة زجاج لامعة
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(2f, H * 0.008f));
        p.setShader(new LinearGradient(0, 0, W, H, new int[]{0xCCFFFFFF, 0x22FFFFFF, 0x66FFFFFF},
                new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
        c.drawRoundRect(new RectF(1, 1, W - 1, H - 1), R, R, p);
        p.setShader(null);
        return bmp;
    }
}
