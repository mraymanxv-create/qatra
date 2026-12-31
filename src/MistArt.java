package com.qatra.app;

import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Path;
import android.graphics.BlurMaskFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.BatteryManager;

import java.util.Calendar;

// رسم الودجات الضبابية: ضباب بلا إطار وأرقام تتلاشى نحو الأسفل
final class MistArt {
    static final int[] NUM_COLORS = {0xFFFFFFFF, 0xFFD3DAE6, 0xFFC4E2FF, 0xFFF3E3B8};
    static final String[] NUM_NAMES = {"أبيض ناصع", "فضي ثلجي", "أزرق جليدي", "ذهبي فاتح"};
    static final int[] ACCENTS = {0xFFCFAE5E, 0xFF9CCBF5, 0xFFB9C2D0, 0xB3FFFFFF};
    static final String[] ACCENT_NAMES = {"ذهبي هادئ", "أزرق جليدي", "فضي", "أبيض خافت"};
    static final String[] FONT_NAMES = {"كالصور", "متوازن", "رفيع", "كلاسيكي"};
    static final String[] DIGIT_NAMES = {"123", "١٢٣"};
    static final String[] ARABIC_NAMES = {"كالصور", "عريض", "رفيع", "كلاسيكي", "رقعة"};
    static final String[] FADE_NAMES = {"خفيف", "متوازن", "عميق"};
    static final String[] ARC_NAMES = {"البطارية", "تقدّم اليوم", "الحصة القادمة"};
    private static final String[] MONTHS = {"يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو", "يوليو",
            "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر"};

    private static Typeface ruqaa;
    private static boolean ruqaaTried;

    // خط الرقعة المرفق مع التطبيق (يستعمله ويدجت الساعة)؛ null إن لم يُنزَّل وقت البناء
    static synchronized Typeface ruqaa(Context c) {
        if (!ruqaaTried) {
            ruqaaTried = true;
            try {
                ruqaa = Typeface.createFromAsset(c.getAssets(), "day.ttf");
            } catch (Throwable ignored) { }
        }
        return ruqaa;
    }

    private static final class Style {
        final int num, accent, fade, arc;
        final boolean hindi;
        final Typeface digits, serif, arabic, script; // serif: أرقام الأسبوع والبطاقة ؛ script: اسم اليوم المتداخل

        Style(Context c) {
            SharedPreferences sp = Store.sp(c);
            num = NUM_COLORS[clamp(sp.getInt("m_num", 0), NUM_COLORS.length)];
            accent = ACCENTS[clamp(sp.getInt("m_acc", 0), ACCENTS.length)];
            fade = clamp(sp.getInt("m_fade", 1), 3);
            arc = clamp(sp.getInt("m_arc", 0), 3);
            hindi = sp.getInt("m_hindi", 0) == 1;
            int f = clamp(sp.getInt("m_font", 0), 4);
            digits = f == 3 ? Typeface.create(Typeface.SERIF, Typeface.BOLD)
                    : Typeface.create(Typeface.SANS_SERIF, f == 0 ? 800 : f == 1 ? 500 : 200, false);
            serif = f == 0 ? Typeface.create(Typeface.SERIF, Typeface.BOLD) : digits;
            int a = clamp(sp.getInt("m_ar", 0), 5);
            Typeface ar = a == 1 ? Typeface.DEFAULT_BOLD
                    : a == 2 ? Typeface.create(Typeface.SANS_SERIF, 300, false)
                    : a == 4 ? ruqaa(c) : Typeface.SERIF;
            arabic = ar == null ? Typeface.SERIF : ar;
            Typeface hand = a == 0 ? ruqaa(c) : null;
            script = hand == null ? arabic : hand;
        }

        String num(int v, boolean pad) {
            String s = (pad && v < 10 ? "0" : "") + v;
            if (!hindi) return s;
            StringBuilder b = new StringBuilder();
            for (int i = 0; i < s.length(); i++) {
                char ch = s.charAt(i);
                b.append(ch >= '0' && ch <= '9' ? (char) ('\u0660' + ch - '0') : ch);
            }
            return b.toString();
        }
    }

    private static int clamp(int v, int n) {
        return v < 0 || v >= n ? 0 : v;
    }

    private static int alpha(int color, int a) {
        return (color & 0x00FFFFFF) | (a << 24);
    }

    private static int battery(Context c) {
        Intent i = c.getApplicationContext().registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (i == null) return 0;
        int scale = Math.max(1, i.getIntExtra(BatteryManager.EXTRA_SCALE, 100));
        return i.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) * 100 / scale;
    }

    private static int dayPercent() {
        Calendar n = Calendar.getInstance();
        return (n.get(Calendar.HOUR_OF_DAY) * 60 + n.get(Calendar.MINUTE)) * 100 / 1440;
    }

    // القوس: {القيمة المعروضة، النسبة من 100، نوع المصدر الفعلي}
    private static int[] arcValue(Context c, int source) {
        if (source == 0) {
            int b = battery(c);
            return new int[]{b, b, 0};
        }
        if (source == 2) {
            String[] next = Store.nextLesson(c);
            if (next != null && next[2].equals("اليوم")) {
                Calendar n = Calendar.getInstance();
                int left = Store.toMin(next[3]) - (n.get(Calendar.HOUR_OF_DAY) * 60 + n.get(Calendar.MINUTE));
                // القوس يمتلئ خلال آخر ثلاث ساعات قبل الحصة
                if (left >= 0) return new int[]{left, 100 - Math.min(left, 180) * 100 / 180, 2};
            }
        }
        int p = dayPercent();
        return new int[]{p, p, 1};
    }

    // بصمة ما يظهر على الودجت: إن لم تتغير لا نعيد الرسم
    static String state(Context c, int type) {
        Calendar n = Calendar.getInstance();
        String date = n.get(Calendar.YEAR) + "." + n.get(Calendar.DAY_OF_YEAR);
        if (type == MistWidget.STACK || type == MistWidget.CAPSULE) {
            return date + " " + n.get(Calendar.HOUR_OF_DAY) + ":" + n.get(Calendar.MINUTE);
        }
        if (type == MistWidget.WEEK) return date + " " + dayPercent();
        if (type == MistWidget.ARC) {
            int[] v = arcValue(c, Store.sp(c).getInt("m_arc", 0));
            return v[0] + " " + v[1] + " " + v[2];
        }
        return date;
    }

    // أبعاد الصورة بالبكسل: نسبة الودجت نفسها ، وأطول ضلع لا يتجاوز 600 لتبقى خفيفة
    static int[] size(Context c, int type, int wdp, int hdp) {
        if (wdp <= 0 || hdp <= 0) {
            int[][] def = {{320, 104}, {160, 160}, {160, 330}, {320, 72}, {160, 160}, {160, 160}};
            wdp = def[type][0];
            hdp = def[type][1];
        }
        if (type == MistWidget.OVERLAP || type == MistWidget.DISC || type == MistWidget.ARC) {
            wdp = hdp = Math.min(wdp, hdp);
        }
        float k = Math.min(c.getResources().getDisplayMetrics().density, 600f / Math.max(wdp, hdp));
        return new int[]{Math.max(80, (int) (wdp * k)), Math.max(60, (int) (hdp * k))};
    }

    static Bitmap preview(Context c, int type) {
        int[] s = size(c, type, 0, 0);
        return render(c, type, s[0], s[1]);
    }

    static Bitmap render(Context c, int type, int w, int h) {
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(b);
        Style s = new Style(c);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        if (type == MistWidget.WEEK) week(cv, p, s, w, h);
        else if (type == MistWidget.OVERLAP) overlap(cv, p, s, w, h);
        else if (type == MistWidget.STACK) stack(cv, p, s, w, h);
        else if (type == MistWidget.CAPSULE) capsule(cv, p, s, w, h);
        else if (type == MistWidget.DISC) disc(cv, p, s, w, h);
        else arc(c, cv, p, s, w, h);
        return b;
    }

    // ضباب داكن مستطيل: وسطه رمادي هادئ وأطرافه تذوب بلا خط
    private static void mist(Canvas c, Paint p, RectF r) {
        float soft = Math.min(r.width(), r.height()) * 0.035f;
        RectF in = new RectF(r.left + soft, r.top + soft, r.right - soft, r.bottom - soft);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFFFFFFF);
        p.setShader(new RadialGradient(r.centerX(), r.centerY(), Math.max(r.width(), r.height()) * 0.62f,
                new int[]{0xD82C303B, 0xC01A1E29, 0x900A0E19}, new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        p.setMaskFilter(new BlurMaskFilter(soft, BlurMaskFilter.Blur.NORMAL));
        c.drawRoundRect(in, soft * 3, soft * 3, p);
        p.setMaskFilter(null);
        p.setShader(null);
    }

    // سطح مثلّج: تعبئة شفافة وتوهج داخلي ناعم عند الحواف (ليس خطاً)
    private static void frost(Canvas c, Paint p, RectF r, float radius) {
        Path shape = new Path();
        shape.addRoundRect(r, radius, radius, Path.Direction.CW);
        p.setShader(null);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0x42727C92);
        c.drawPath(shape, p);
        c.save();
        c.clipPath(shape);
        float edge = Math.min(r.width(), r.height()) * 0.16f;
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(edge);
        p.setColor(0x4CB4BED2);
        p.setMaskFilter(new BlurMaskFilter(edge * 0.6f, BlurMaskFilter.Blur.NORMAL));
        c.drawPath(shape, p);
        p.setMaskFilter(null);
        p.setStyle(Paint.Style.FILL);
        c.restore();
    }

    private static RectF centred(int w, int h, float maxW, float maxH) {
        float cw = Math.min(w, maxW), ch = Math.min(h, maxH);
        return new RectF((w - cw) / 2f, (h - ch) / 2f, (w + cw) / 2f, (h + ch) / 2f);
    }

    private static float x(RectF r, float f) {
        return r.left + r.width() * f;
    }

    private static float y(RectF r, float f) {
        return r.top + r.height() * f;
    }

    // يكبّر النص ليملأ المستطيل ويوسّطه ، ثم يتلاشى حتى endAlpha في أسفله (255 = بلا تلاشٍ)
    private static void fit(Canvas c, Paint p, String text, Typeface face, int color, float l, float t,
                            float r, float b, int endAlpha) {
        // التلاشي يبدأ من منتصف الرقم نفسه
        fit(c, p, text, face, color, l, t, r, b, endAlpha, Float.NaN, Float.NaN);
    }

    // fadeTop و fadeBottom: مدى تدرّج مشترك بين أكثر من سطر ؛ NaN = مدى النص نفسه
    private static void fit(Canvas c, Paint p, String text, Typeface face, int color, float l, float t,
                            float r, float b, int endAlpha, float fadeTop, float fadeBottom) {
        p.setShader(null);
        p.setStyle(Paint.Style.FILL);
        p.setTypeface(face);
        p.setTextAlign(Paint.Align.LEFT);
        p.setTextSize(100);
        Rect box = new Rect();
        p.getTextBounds(text, 0, text.length(), box);
        if (box.width() <= 0 || box.height() <= 0) return;
        float k = Math.min((r - l) / box.width(), (b - t) / box.height());
        p.setTextSize(100 * k);
        p.getTextBounds(text, 0, text.length(), box);
        float tx = (l + r) / 2f - box.exactCenterX();
        float ty = (t + b) / 2f - box.exactCenterY();
        p.setColor(color);
        if (endAlpha < 255) {
            int full = color >>> 24;
            p.setColor(0xFF000000);
            float top = Float.isNaN(fadeTop) ? ty + box.top : fadeTop;
            float bottom = Float.isNaN(fadeBottom) ? ty + box.bottom : fadeBottom;
            p.setShader(new LinearGradient(0, top, 0, bottom,
                    new int[]{color, color, alpha(color, full * endAlpha / 255)},
                    new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
        }
        c.drawText(text, tx, ty, p);
        p.setShader(null);
    }

    // مقدار ما يبقى من الرقم في أسفله حسب قوة التدرّج
    private static int tail(Style s, int light, int normal, int deep) {
        return s.fade == 0 ? light : s.fade == 1 ? normal : deep;
    }

    private static void bar(Canvas c, Paint p, float l, float t, float r, float b, int color) {
        p.setShader(null);
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
        float rad = (b - t) / 2f;
        c.drawRoundRect(new RectF(l, t, r, b), rad, rad, p);
    }

    private static void week(Canvas c, Paint p, Style s, int w, int h) {
        RectF k = centred(w, h, w, w * 0.33f);
        mist(c, p, k);
        Calendar n = Calendar.getInstance();
        // رقم اليوم على اليسار ، ثم الأيام وتحتها الشريط
        fit(c, p, s.num(n.get(Calendar.DAY_OF_MONTH), false), s.serif, s.num,
                x(k, 0.05f), y(k, 0.32f), x(k, 0.21f), y(k, 0.69f), tail(s, 255, 230, 140));
        int today = n.get(Calendar.DAY_OF_WEEK);
        int[] order = {2, 3, 4, 5, 6, 7, 1}; // من الاثنين (يميناً) إلى الأحد
        float left = x(k, 0.255f), right = x(k, 0.94f);
        p.setShader(null);
        p.setTypeface(s.arabic);
        p.setTextSize(100);
        float total = 0;
        for (int day : order) total += p.measureText(Store.DAYS[day]);
        // نفس الفراغ بين كل الأسماء مهما اختلف طولها
        p.setTextSize(Math.min(k.height() * 0.11f, 100 * (right - left) * 0.80f / total));
        float used = 0;
        for (int day : order) used += p.measureText(Store.DAYS[day]);
        float gap = (right - left - used) / 6f;
        p.setTextAlign(Paint.Align.LEFT);
        float edge = right;
        for (int day : order) {
            float width = p.measureText(Store.DAYS[day]);
            p.setColor(day == today ? s.accent : alpha(s.num, 0x99));
            c.drawText(Store.DAYS[day], edge - width, y(k, 0.43f), p);
            edge -= width + gap;
        }
        int percent = dayPercent();
        float l = left, r = x(k, 0.865f), t = y(k, 0.585f), bb = t + Math.max(3f, k.height() * 0.035f);
        bar(c, p, l, t, r, bb, alpha(s.num, 0x2A));
        bar(c, p, l, t, l + (r - l) * percent / 100f, bb, s.accent);
        fit(c, p, s.num(percent, false) + (s.hindi ? "٪" : "%"), s.arabic, s.accent,
                x(k, 0.885f), y(k, 0.56f), right, y(k, 0.65f), 255);
    }

    private static void overlap(Canvas c, Paint p, Style s, int w, int h) {
        RectF k = centred(w, h, w, h);
        mist(c, p, k);
        Calendar n = Calendar.getInstance();
        fit(c, p, s.num(n.get(Calendar.DAY_OF_MONTH), false), s.serif, s.num,
                x(k, 0.19f), y(k, 0.22f), x(k, 0.81f), y(k, 0.73f), tail(s, 255, 220, 100));
        // اسم اليوم مائل فوق الرقم
        c.save();
        c.rotate(-27, x(k, 0.47f), y(k, 0.54f));
        p.setShadowLayer(w * 0.012f, 0, 0, 0x8002050C);
        fit(c, p, Store.DAYS[n.get(Calendar.DAY_OF_WEEK)], s.script, s.accent,
                x(k, 0.08f), y(k, 0.34f), x(k, 0.86f), y(k, 0.74f), 255);
        p.clearShadowLayer();
        c.restore();
    }

    private static void stack(Canvas c, Paint p, Style s, int w, int h) {
        RectF k = centred(w, h, h * 0.52f, h);
        mist(c, p, k);
        Calendar n = Calendar.getInstance();
        // تدرّج واحد من أعلى الساعة إلى أسفل الدقائق
        int end = tail(s, 110, 45, 0);
        float l = x(k, 0.13f), r = x(k, 0.87f), top = y(k, 0.20f), bottom = y(k, 0.80f);
        fit(c, p, s.num(n.get(Calendar.HOUR_OF_DAY), true), s.digits, s.num,
                l, top, r, y(k, 0.485f), end, top, bottom);
        fit(c, p, s.num(n.get(Calendar.MINUTE), true), s.digits, s.num,
                l, y(k, 0.515f), r, bottom, end, top, bottom);
    }

    private static void capsule(Canvas c, Paint p, Style s, int w, int h) {
        RectF k = centred(w, h, h * 2.6f, w / 2.4f);
        frost(c, p, k, k.height() / 2f);
        Calendar n = Calendar.getInstance();
        String time = s.num(n.get(Calendar.HOUR_OF_DAY), true) + ":" + s.num(n.get(Calendar.MINUTE), true);
        fit(c, p, time, s.digits, s.num, x(k, 0.19f), y(k, 0.28f), x(k, 0.80f), y(k, 0.73f),
                tail(s, 180, 110, 30));
        p.setColor(s.accent);
        c.drawCircle(x(k, 0.845f), y(k, 0.33f), Math.max(3f, k.height() * 0.045f), p);
    }

    private static void disc(Canvas c, Paint p, Style s, int w, int h) {
        float side = Math.min(w, h) * 0.96f;
        RectF k = centred(w, h, side, side);
        frost(c, p, k, side / 2f);
        Calendar n = Calendar.getInstance();
        fit(c, p, s.num(n.get(Calendar.DAY_OF_MONTH), false), s.digits, s.num,
                x(k, 0.23f), y(k, 0.31f), x(k, 0.75f), y(k, 0.69f), tail(s, 140, 60, 0));
        // الشهر صغير عند الزاوية السفلى للرقم
        p.setShadowLayer(w * 0.015f, 0, 0, 0xC002050C);
        fit(c, p, MONTHS[n.get(Calendar.MONTH)], s.arabic, s.accent,
                x(k, 0.52f), y(k, 0.62f), x(k, 0.82f), y(k, 0.73f), 255);
        p.clearShadowLayer();
    }

    private static void arc(Context ctx, Canvas c, Paint p, Style s, int w, int h) {
        int[] v = arcValue(ctx, s.arc);
        float pad = w * 0.10f;
        RectF ring = new RectF(pad, pad, w - pad, h - pad);
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth(w * 0.038f);
        p.setColor(alpha(s.accent, 0x44));
        c.drawArc(ring, 135, 270, false, p);
        p.setColor(s.accent);
        c.drawArc(ring, 135, 270 * v[1] / 100f, false, p);
        p.setStyle(Paint.Style.FILL);
        fit(c, p, s.num(v[0], false), s.digits, s.num, w * 0.27f, h * 0.34f, w * 0.73f, h * 0.64f,
                tail(s, 180, 90, 20));
    }
}
