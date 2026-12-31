package com.qatra.app;

import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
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
    static final int[] ACCENTS = {0xFFE0C384, 0xFF9CCBF5, 0xFFB9C2D0, 0xB3FFFFFF};
    static final String[] ACCENT_NAMES = {"ذهبي هادئ", "أزرق جليدي", "فضي", "أبيض خافت"};
    static final String[] FONT_NAMES = {"عريض قوي", "متوازن", "رفيع", "كلاسيكي"};
    static final String[] DIGIT_NAMES = {"123", "١٢٣"};
    static final String[] ARABIC_NAMES = {"حديث", "عريض", "رفيع", "كلاسيكي", "رقعة"};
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
        final Typeface digits, arabic;

        Style(Context c) {
            SharedPreferences sp = Store.sp(c);
            num = NUM_COLORS[clamp(sp.getInt("m_num", 0), NUM_COLORS.length)];
            accent = ACCENTS[clamp(sp.getInt("m_acc", 0), ACCENTS.length)];
            fade = clamp(sp.getInt("m_fade", 1), 3);
            arc = clamp(sp.getInt("m_arc", 0), 3);
            hindi = sp.getInt("m_hindi", 0) == 1;
            int f = clamp(sp.getInt("m_font", 0), 4);
            digits = f == 3 ? Typeface.create(Typeface.SERIF, Typeface.BOLD)
                    : Typeface.create(Typeface.SANS_SERIF, f == 0 ? 900 : f == 1 ? 500 : 200, false);
            int a = clamp(sp.getInt("m_ar", 0), 5);
            Typeface ar = a == 1 ? Typeface.DEFAULT_BOLD
                    : a == 2 ? Typeface.create(Typeface.SANS_SERIF, 300, false)
                    : a == 3 ? Typeface.SERIF
                    : a == 4 ? ruqaa(c) : Typeface.DEFAULT;
            arabic = ar == null ? Typeface.DEFAULT : ar;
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
            int[][] def = {{320, 150}, {160, 160}, {160, 330}, {320, 72}, {160, 160}, {160, 160}};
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
        fog(cv, p, w, h);
        if (type == MistWidget.WEEK) week(cv, p, s, w, h);
        else if (type == MistWidget.OVERLAP) overlap(cv, p, s, w, h);
        else if (type == MistWidget.STACK) stack(cv, p, s, w, h);
        else if (type == MistWidget.CAPSULE) capsule(cv, p, s, w, h);
        else if (type == MistWidget.DISC) disc(cv, p, s, w, h);
        else arc(c, cv, p, s, w, h);
        return b;
    }

    // ضباب بيضوي: أسود عميق في الوسط يذوب إلى الشفافية عند الأطراف
    private static void fog(Canvas c, Paint p, int w, int h) {
        c.save();
        c.translate(w / 2f, h / 2f);
        c.scale(w / 2f, h / 2f);
        p.setColor(0xFFFFFFFF);
        p.setShader(new RadialGradient(0, 0, 1.08f, new int[]{0xE002050C, 0xC002050C, 0x6602050C, 0x0002050C},
                new float[]{0f, 0.55f, 0.8f, 0.93f}, Shader.TileMode.CLAMP));
        c.drawRect(-1, -1, 1, 1, p);
        c.restore();
        p.setShader(null);
    }

    // يكبّر النص ليملأ المستطيل ويوسّطه ، ثم يتلاشى حتى endAlpha في أسفله (255 = بلا تلاشٍ)
    private static void fit(Canvas c, Paint p, String text, Typeface face, int color, float l, float t,
                            float r, float b, int endAlpha) {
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
        float x = (l + r) / 2f - box.exactCenterX();
        float y = (t + b) / 2f - box.exactCenterY();
        p.setColor(color);
        if (endAlpha < 255) {
            int full = color >>> 24;
            p.setColor(0xFF000000);
            p.setShader(new LinearGradient(0, y + box.top, 0, y + box.bottom,
                    new int[]{color, color, alpha(color, full * endAlpha / 255)},
                    new float[]{0f, 0.3f, 1f}, Shader.TileMode.CLAMP));
        }
        c.drawText(text, x, y, p);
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
        Calendar n = Calendar.getInstance();
        // رقم اليوم على اليمين ، والنسبة على اليسار
        fit(c, p, s.num(n.get(Calendar.DAY_OF_MONTH), false), s.digits, s.num,
                w * 0.60f, h * 0.10f, w * 0.90f, h * 0.55f, tail(s, 190, 120, 40));
        int percent = dayPercent();
        fit(c, p, s.num(percent, false) + (s.hindi ? "٪" : "%"), s.digits, s.accent,
                w * 0.12f, h * 0.28f, w * 0.34f, h * 0.44f, 255);
        int today = n.get(Calendar.DAY_OF_WEEK);
        int[] order = {2, 3, 4, 5, 6, 7, 1}; // من الاثنين إلى الأحد ، يميناً إلى اليسار
        float left = w * 0.07f, right = w * 0.93f, cell = (right - left) / 7f;
        // حجم واحد لكل الأسماء حتى لا يكبر القصير على الطويل
        p.setShader(null);
        p.setTypeface(s.arabic);
        p.setTextSize(100);
        float widest = 1;
        for (int day : order) widest = Math.max(widest, p.measureText(Store.DAYS[day]));
        p.setTextSize(Math.min(h * 0.12f, 100 * cell * 0.9f / widest));
        p.setTextAlign(Paint.Align.CENTER);
        for (int i = 0; i < 7; i++) {
            p.setColor(order[i] == today ? s.accent : alpha(s.num, 0x77));
            c.drawText(Store.DAYS[order[i]], right - cell * (i + 0.5f), h * 0.72f, p);
        }
        float l = w * 0.14f, r = w * 0.86f, t = h * 0.81f, bb = t + Math.max(3f, h * 0.028f);
        bar(c, p, l, t, r, bb, alpha(s.num, 0x2E));
        bar(c, p, r - (r - l) * percent / 100f, t, r, bb, s.accent);
    }

    private static void overlap(Canvas c, Paint p, Style s, int w, int h) {
        Calendar n = Calendar.getInstance();
        fit(c, p, s.num(n.get(Calendar.DAY_OF_MONTH), false), s.digits, s.num,
                w * 0.10f, h * 0.12f, w * 0.90f, h * 0.76f, tail(s, 180, 100, 20));
        String day = Store.DAYS[n.get(Calendar.DAY_OF_WEEK)];
        p.setShadowLayer(w * 0.03f, 0, 0, 0xF002050C);
        fit(c, p, day, s.arabic, s.accent, w * 0.20f, h * 0.60f, w * 0.80f, h * 0.84f, 255);
        p.clearShadowLayer();
    }

    private static void stack(Canvas c, Paint p, Style s, int w, int h) {
        Calendar n = Calendar.getInstance();
        int end = tail(s, 70, 0, 0);
        float l = w * 0.14f, r = w * 0.86f;
        fit(c, p, s.num(n.get(Calendar.HOUR_OF_DAY), true), s.digits, s.num, l, h * 0.09f, r, h * 0.485f, end);
        fit(c, p, s.num(n.get(Calendar.MINUTE), true), s.digits, s.num, l, h * 0.515f, r, h * 0.91f, end);
    }

    private static void capsule(Canvas c, Paint p, Style s, int w, int h) {
        Calendar n = Calendar.getInstance();
        String time = s.num(n.get(Calendar.HOUR_OF_DAY), true) + ":" + s.num(n.get(Calendar.MINUTE), true);
        fit(c, p, time, s.digits, s.num, w * 0.22f, h * 0.22f, w * 0.74f, h * 0.78f, tail(s, 200, 140, 60));
        p.setColor(s.accent);
        c.drawCircle(w * 0.80f, h * 0.5f, Math.max(3f, h * 0.055f), p);
    }

    private static void disc(Canvas c, Paint p, Style s, int w, int h) {
        Calendar n = Calendar.getInstance();
        // قرص أغمق فوق الضباب ، حافته تذوب دون خط
        p.setColor(0xFFFFFFFF);
        p.setShader(new RadialGradient(w / 2f, h / 2f, w * 0.48f, new int[]{0xC0081430, 0xB0050C20, 0x00050C20},
                new float[]{0f, 0.86f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(w / 2f, h / 2f, w * 0.48f, p);
        fit(c, p, s.num(n.get(Calendar.DAY_OF_MONTH), false), s.digits, s.num,
                w * 0.20f, h * 0.17f, w * 0.80f, h * 0.65f, tail(s, 140, 50, 0));
        fit(c, p, MONTHS[n.get(Calendar.MONTH)], s.arabic, s.accent, w * 0.26f, h * 0.69f, w * 0.74f, h * 0.83f, 255);
    }

    private static void arc(Context ctx, Canvas c, Paint p, Style s, int w, int h) {
        int[] v = arcValue(ctx, s.arc);
        float pad = w * 0.14f;
        RectF ring = new RectF(pad, pad, w - pad, h - pad);
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth(w * 0.028f);
        p.setColor(alpha(s.num, 0x26));
        c.drawArc(ring, 135, 270, false, p);
        p.setColor(s.accent);
        c.drawArc(ring, 135, 270 * v[1] / 100f, false, p);
        p.setStyle(Paint.Style.FILL);
        fit(c, p, s.num(v[0], false), s.digits, s.num, w * 0.27f, h * 0.31f, w * 0.73f, h * 0.64f,
                tail(s, 200, 130, 50));
        String unit = v[2] == 2 ? "دقيقة" : v[2] == 1 ? "من اليوم" : "البطارية";
        fit(c, p, unit, s.arabic, s.accent, w * 0.32f, h * 0.71f, w * 0.68f, h * 0.81f, 255);
    }
}
