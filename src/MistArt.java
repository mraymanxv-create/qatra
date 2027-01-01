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
import java.util.List;
import java.util.Comparator;
import java.util.Collections;
import java.util.ArrayList;
import java.time.temporal.ChronoField;
import java.time.chrono.HijrahDate;
import java.time.LocalDate;
import org.json.JSONObject;
import org.json.JSONArray;
import android.os.StatFs;
import android.os.Environment;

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

    static final String[] BG_NAMES = {"ضبابي أسود", "زجاج أزرق", "شفاف نقي"};
    static final String[] THEME_NAMES = {"ضبابي أسود", "زجاج أزرق غامق", "شفاف نقي", "ذهبي ليلي"};
    static final String[] THEME_SUBS = {"أسود متدرّج إلى الشفافية دون إطار", "أزرق داكن شفاف متناسق مع FLUX",
            "أرقام ونصوص فوق الخلفية مباشرة", "أبيض دافئ مع ذهبي هادئ"};
    // كل ثيم: {الخلفية، لون الأرقام، لون التمييز}
    static final int[][] THEMES = {{0, 0, 0}, {1, 0, 1}, {2, 0, 0}, {0, 3, 0}};
    private static final String[] HIJRI_MONTHS = {"محرم", "صفر", "ربيع الأول", "ربيع الآخر", "جمادى الأولى",
            "جمادى الآخرة", "رجب", "شعبان", "رمضان", "شوال", "ذو القعدة", "ذو الحجة"};
    private static final String[] SAYINGS = {"سبحان الله وبحمده", "لا حول ولا قوة إلا بالله", "الحمد لله على كل حال",
            "أستغفر الله العظيم", "اللهم صلِّ وسلم على نبينا محمد", "خطوة صغيرة كل يوم تصنع فرقاً", "من جدَّ وجد"};
    private static final int DHIKR = 5; // أول خمسة أذكار والباقي حِكم
    private static int[] preview; // ثيم مؤقت لرسم معاينة الثيمات

    static int theme(Context c) {
        SharedPreferences sp = Store.sp(c);
        for (int i = 0; i < THEMES.length; i++) {
            if (THEMES[i][0] == sp.getInt("m_bg", 0) && THEMES[i][1] == sp.getInt("m_num", 0)
                    && THEMES[i][2] == sp.getInt("m_acc", 0)) return i;
        }
        return -1;
    }

    static void applyTheme(Context c, int i) {
        Store.sp(c).edit().putInt("m_bg", THEMES[i][0]).putInt("m_num", THEMES[i][1])
                .putInt("m_acc", THEMES[i][2]).apply();
        MistWidget.refresh(c, true);
    }

    static synchronized Bitmap themed(Context c, int theme, int type) {
        preview = THEMES[theme];
        try {
            return preview(c, type);
        } finally {
            preview = null;
        }
    }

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
        final int num, accent, fade, arc, bg;
        final boolean hindi;
        final Typeface digits, serif, arabic, script; // serif: أرقام الأسبوع والبطاقة ؛ script: اسم اليوم المتداخل

        Style(Context c) {
            SharedPreferences sp = Store.sp(c);
            bg = preview != null ? preview[0] : clamp(sp.getInt("m_bg", 0), 3);
            num = NUM_COLORS[preview != null ? preview[1] : clamp(sp.getInt("m_num", 0), NUM_COLORS.length)];
            accent = ACCENTS[preview != null ? preview[2] : clamp(sp.getInt("m_acc", 0), ACCENTS.length)];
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
    static String state(Context c, int type, int step) {
        Calendar n = Calendar.getInstance();
        String date = n.get(Calendar.YEAR) + "." + n.get(Calendar.DAY_OF_YEAR);
        if (type == MistWidget.STACK || type == MistWidget.CAPSULE) {
            return date + " " + n.get(Calendar.HOUR_OF_DAY) + ":" + n.get(Calendar.MINUTE);
        }
        if (type == MistWidget.WEEK || type == MistWidget.TRACK) return date + " " + dayPercent();
        if (type == MistWidget.ARC) {
            int[] v = arcValue(c, Store.sp(c).getInt("m_arc", 0));
            return v[0] + " " + v[1] + " " + v[2];
        }
        if (type == MistWidget.SYSTEM) return battery(c) + " " + free();
        if (type == MistWidget.AGENDA) {
            StringBuilder b = new StringBuilder(date);
            for (String[] row : agenda(c)) b.append(row[0]).append(row[1]);
            return b.toString();
        }
        if (type == MistWidget.TAP) {
            String[] item = item(c, step);
            return item[0] + item[1];
        }
        if (type == MistWidget.COUNT) {
            return date + Store.sp(c).getInt("m_cnt_day", 0) + Store.sp(c).getString("m_cnt_title", "");
        }
        return date;
    }

    // المساحة المتاحة بالجيجابايت
    private static String free() {
        try {
            long bytes = new StatFs(Environment.getDataDirectory().getPath()).getAvailableBytes();
            return String.valueOf(bytes / 1000000000L);
        } catch (Throwable t) {
            return "0";
        }
    }

    // حتى ثلاث حصص قادمة: {المادة، الوقت مع الفترة}
    private static List<String[]> agenda(Context c) {
        List<String[]> out = new ArrayList<String[]>();
        if (!Profile.student(c)) return out;
        JSONArray a = Store.arr(c, "tt");
        Calendar n = Calendar.getInstance();
        int today = n.get(Calendar.DAY_OF_WEEK);
        int now = n.get(Calendar.HOUR_OF_DAY) * 60 + n.get(Calendar.MINUTE);
        List<int[]> order = new ArrayList<int[]>();
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o == null) continue;
            int d = o.optInt("d"), s = Store.toMin(o.optString("s"));
            if (d < 1 || d > 7 || s < 0) continue;
            int delta = ((d - today + 7) % 7) * 1440 + s - now;
            if (delta < 0) delta += 7 * 1440;
            order.add(new int[]{delta, i});
        }
        Collections.sort(order, new Comparator<int[]>() {
            @Override
            public int compare(int[] x, int[] y) {
                return x[0] - y[0];
            }
        });
        for (int i = 0; i < Math.min(3, order.size()); i++) {
            JSONObject o = a.optJSONObject(order.get(i)[1]);
            int d = o.optInt("d"), s = Store.toMin(o.optString("s"));
            String when = (d == today && order.get(i)[0] < 1440 ? "" : Store.DAYS[d] + " · ")
                    + o.optString("s") + (s < 13 * 60 ? " صباحاً" : " مساءً");
            out.add(new String[]{o.optString("t"), when});
        }
        return out;
    }

    // عنصر البطاقة التفاعلية رقم step: ملاحظاتك ثم تذكيراتك ثم أذكار وحِكم
    private static String[] item(Context c, int step) {
        JSONArray notes = Store.arr(c, "notes"), rem = Store.arr(c, "rem");
        int total = notes.length() + rem.length() + SAYINGS.length;
        int i = ((step % total) + total) % total;
        if (i < notes.length()) return new String[]{"ملاحظة", notes.optString(i)};
        i -= notes.length();
        if (i < rem.length()) {
            JSONObject o = rem.optJSONObject(i);
            if (o != null) {
                return new String[]{"تذكير · " + Store.hm(o.optInt("h") * 60 + o.optInt("m")), o.optString("t")};
            }
        }
        i = Math.max(0, i - rem.length());
        return new String[]{i < DHIKR ? "ذِكر" : "حكمة", SAYINGS[i % SAYINGS.length]};
    }

    // أبعاد الصورة بالبكسل: نسبة الودجت نفسها ، وأطول ضلع لا يتجاوز 600 لتبقى خفيفة
    static int[] size(Context c, int type, int wdp, int hdp) {
        if (wdp <= 0 || hdp <= 0) {
            int[][] def = {{320, 104}, {160, 160}, {160, 330}, {320, 72}, {160, 160}, {160, 160},
                    {320, 150}, {320, 150}, {160, 160}, {320, 150}, {160, 160}, {320, 150}};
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
        return render(c, type, s[0], s[1], 0);
    }

    static Bitmap render(Context c, int type, int w, int h, int step) {
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(b);
        Style s = new Style(c);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        if (type == MistWidget.WEEK) week(cv, p, s, w, h);
        else if (type == MistWidget.OVERLAP) overlap(cv, p, s, w, h);
        else if (type == MistWidget.STACK) stack(cv, p, s, w, h);
        else if (type == MistWidget.CAPSULE) capsule(cv, p, s, w, h);
        else if (type == MistWidget.DISC) disc(cv, p, s, w, h);
        else if (type == MistWidget.ARC) arc(c, cv, p, s, w, h);
        else {
            RectF k = centred(w, h, w, h);
            card(cv, p, s, k);
            if (type == MistWidget.HIJRI) hijri(c, cv, p, s, k);
            else if (type == MistWidget.TRACK) track(cv, p, s, k);
            else if (type == MistWidget.COUNT) count(c, cv, p, s, k);
            else if (type == MistWidget.AGENDA) agendaCard(c, cv, p, s, k);
            else if (type == MistWidget.SYSTEM) system(c, cv, p, s, k);
            else tap(c, cv, p, s, k, step);
        }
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

    private static void card(Canvas c, Paint p, Style s, RectF k) {
        if (s.bg == 0) mist(c, p, k);
        else if (s.bg == 1) glass(c, p, k, Math.min(k.width(), k.height()) * 0.18f);
        shadow(p, s, k);
    }

    private static void round(Canvas c, Paint p, Style s, RectF k, float radius) {
        if (s.bg == 0) frost(c, p, k, radius);
        else if (s.bg == 1) glass(c, p, k, radius);
        shadow(p, s, k);
    }

    // في الثيم الشفاف لا سطح خلف النص ، فيكفيه ظل ناعم
    private static void shadow(Paint p, Style s, RectF k) {
        if (s.bg == 2) p.setShadowLayer(Math.min(k.width(), k.height()) * 0.03f, 0, 1, 0xB0000000);
    }

    // زجاج أزرق غامق: تعبئة متدرّجة ولمعة ناعمة على الحافة
    private static void glass(Canvas c, Paint p, RectF r, float radius) {
        Path shape = new Path();
        shape.addRoundRect(r, radius, radius, Path.Direction.CW);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF000000);
        p.setShader(new LinearGradient(0, r.top, 0, r.bottom, new int[]{0xC81B3D78, 0xC80E2550, 0xD0071330},
                new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
        c.drawPath(shape, p);
        p.setShader(null);
        c.save();
        c.clipPath(shape);
        float edge = Math.min(r.width(), r.height()) * 0.07f;
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(edge);
        p.setColor(0x669CC4FF);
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
        card(c, p, s, k);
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
        card(c, p, s, k);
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
        card(c, p, s, k);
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
        round(c, p, s, k, k.height() / 2f);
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
        round(c, p, s, k, side / 2f);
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
        if (s.bg == 1) glass(c, p, centred(w, h, w * 0.96f, w * 0.96f), w * 0.48f);
        float pad = w * (s.bg == 1 ? 0.17f : 0.10f);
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

    // سطر يصغر خطه حتى يسعه العرض ؛ x نقطة المحاذاة
    private static void line(Canvas c, Paint p, String text, Typeface face, int color, float size,
                             float x, float base, Paint.Align align, float max) {
        p.setShader(null);
        p.setStyle(Paint.Style.FILL);
        p.setTypeface(face);
        p.setTextAlign(align);
        p.setTextSize(size);
        float wide = p.measureText(text);
        if (wide > max && wide > 0) p.setTextSize(size * max / wide);
        p.setColor(color);
        c.drawText(text, x, base, p);
        p.setTextAlign(Paint.Align.LEFT);
    }

    private static boolean wide(RectF k) {
        return k.width() > k.height() * 1.5f;
    }

    private static void hijri(Context ctx, Canvas c, Paint p, Style s, RectF k) {
        Calendar n = Calendar.getInstance();
        int shift = clamp(Store.sp(ctx).getInt("m_hshift", 2), 5) - 2;
        HijrahDate h = HijrahDate.from(LocalDate.now().plusDays(shift));
        String sep = Store.sp(ctx).getInt("m_sep", 0) == 0 ? "، " : " ";
        String day = Store.DAYS[n.get(Calendar.DAY_OF_WEEK)];
        String hm = HIJRI_MONTHS[h.get(ChronoField.MONTH_OF_YEAR) - 1];
        String hd = s.num(h.get(ChronoField.DAY_OF_MONTH), false);
        String hy = s.num(h.get(ChronoField.YEAR), false);
        String gm = MONTHS[n.get(Calendar.MONTH)];
        String gd = s.num(n.get(Calendar.DAY_OF_MONTH), false);
        String gy = s.num(n.get(Calendar.YEAR), false);
        float u = k.height();
        if (wide(k)) {
            line(c, p, day, s.arabic, s.accent, u * 0.13f, x(k, 0.5f), y(k, 0.22f), Paint.Align.CENTER, k.width() * 0.5f);
            fit(c, p, hd, s.serif, s.num, x(k, 0.60f), y(k, 0.31f), x(k, 0.86f), y(k, 0.66f), 255);
            fit(c, p, gd, s.serif, alpha(s.num, 0xB0), x(k, 0.14f), y(k, 0.31f), x(k, 0.40f), y(k, 0.66f), 255);
            line(c, p, hm + sep + hy, s.arabic, s.accent, u * 0.11f, x(k, 0.73f), y(k, 0.83f),
                    Paint.Align.CENTER, k.width() * 0.4f);
            line(c, p, gm + sep + gy, s.arabic, alpha(s.num, 0xB0), u * 0.11f, x(k, 0.27f), y(k, 0.83f),
                    Paint.Align.CENTER, k.width() * 0.4f);
        } else {
            line(c, p, day, s.arabic, alpha(s.num, 0xC0), u * 0.11f, x(k, 0.5f), y(k, 0.19f),
                    Paint.Align.CENTER, k.width() * 0.8f);
            fit(c, p, hd, s.serif, s.num, x(k, 0.22f), y(k, 0.26f), x(k, 0.78f), y(k, 0.60f), 255);
            line(c, p, hm + sep + hy, s.arabic, s.accent, u * 0.12f, x(k, 0.5f), y(k, 0.74f),
                    Paint.Align.CENTER, k.width() * 0.8f);
            line(c, p, gd + " " + gm + sep + gy, s.arabic, alpha(s.num, 0x99), u * 0.085f, x(k, 0.5f), y(k, 0.88f),
                    Paint.Align.CENTER, k.width() * 0.8f);
        }
    }

    private static void track(Canvas c, Paint p, Style s, RectF k) {
        Calendar n = Calendar.getInstance();
        String[] names = {"اليوم", "الشهر", "السنة"};
        int[] value = {dayPercent(),
                (n.get(Calendar.DAY_OF_MONTH) - 1) * 100 / n.getActualMaximum(Calendar.DAY_OF_MONTH),
                (n.get(Calendar.DAY_OF_YEAR) - 1) * 100 / n.getActualMaximum(Calendar.DAY_OF_YEAR)};
        float size = Math.min(k.height() * 0.11f, k.width() * 0.055f);
        for (int i = 0; i < 3; i++) {
            float mid = y(k, 0.24f + 0.26f * i);
            line(c, p, names[i], s.arabic, s.num, size, x(k, 0.92f), mid + size * 0.35f,
                    Paint.Align.RIGHT, k.width() * 0.16f);
            float l = x(k, 0.23f), r = x(k, 0.72f), t = mid - k.height() * 0.018f, b = mid + k.height() * 0.018f;
            bar(c, p, l, t, r, b, alpha(s.num, 0x2A));
            bar(c, p, r - (r - l) * value[i] / 100f, t, r, b, s.accent);
            line(c, p, s.num(value[i], false) + (s.hindi ? "٪" : "%"), s.arabic, s.accent, size,
                    x(k, 0.08f), mid + size * 0.35f, Paint.Align.LEFT, k.width() * 0.13f);
        }
    }

    private static void count(Context ctx, Canvas c, Paint p, Style s, RectF k) {
        SharedPreferences sp = Store.sp(ctx);
        int target = sp.getInt("m_cnt_day", 0);
        String title = sp.getString("m_cnt_title", "").trim();
        if (title.length() == 0) title = "العدّاد التنازلي";
        long left = target == 0 ? -1 : target - LocalDate.now().toEpochDay();
        String number = target == 0 ? "؟" : s.num((int) Math.max(0, left), false);
        String under = target == 0 ? "اختر التاريخ من الاستوديو" : left > 0 ? "يوماً متبقياً" : left == 0 ? "اليوم" : "انتهى";
        float u = k.height();
        if (wide(k)) {
            line(c, p, title, s.arabic, s.accent, u * 0.17f, x(k, 0.92f), y(k, 0.45f), Paint.Align.RIGHT, k.width() * 0.46f);
            line(c, p, under, s.arabic, alpha(s.num, 0xB0), u * 0.11f, x(k, 0.92f), y(k, 0.68f),
                    Paint.Align.RIGHT, k.width() * 0.46f);
            fit(c, p, number, s.digits, s.num, x(k, 0.08f), y(k, 0.24f), x(k, 0.40f), y(k, 0.76f), tail(s, 210, 150, 70));
        } else {
            line(c, p, title, s.arabic, s.accent, u * 0.12f, x(k, 0.5f), y(k, 0.22f), Paint.Align.CENTER, k.width() * 0.8f);
            fit(c, p, number, s.digits, s.num, x(k, 0.18f), y(k, 0.31f), x(k, 0.82f), y(k, 0.70f), tail(s, 210, 150, 70));
            line(c, p, under, s.arabic, alpha(s.num, 0xB0), u * 0.09f, x(k, 0.5f), y(k, 0.85f),
                    Paint.Align.CENTER, k.width() * 0.8f);
        }
    }

    private static void agendaCard(Context ctx, Canvas c, Paint p, Style s, RectF k) {
        List<String[]> rows = agenda(ctx);
        float u = Math.min(k.height(), k.width() * 0.55f);
        line(c, p, "الحصص القادمة", s.arabic, s.accent, u * 0.11f, x(k, 0.92f), y(k, 0.20f),
                Paint.Align.RIGHT, k.width() * 0.8f);
        if (rows.isEmpty()) {
            line(c, p, "لا حصص في الجدول", s.arabic, alpha(s.num, 0xA0), u * 0.12f, x(k, 0.5f), y(k, 0.60f),
                    Paint.Align.CENTER, k.width() * 0.8f);
        }
        for (int i = 0; i < rows.size(); i++) {
            float base = y(k, 0.42f + 0.22f * i);
            line(c, p, rows.get(i)[0], s.arabic, i == 0 ? s.num : alpha(s.num, 0xB0), u * 0.12f,
                    x(k, 0.92f), base, Paint.Align.RIGHT, k.width() * 0.46f);
            line(c, p, rows.get(i)[1], s.arabic, alpha(s.accent, i == 0 ? 0xFF : 0xB0), u * 0.095f,
                    x(k, 0.08f), base, Paint.Align.LEFT, k.width() * 0.36f);
        }
    }

    private static void system(Context ctx, Canvas c, Paint p, Style s, RectF k) {
        String[] value = {s.num(battery(ctx), false) + (s.hindi ? "٪" : "%"), s.num(Integer.parseInt(free()), false)};
        String[] label = {"البطارية", "ج.ب متاحة"};
        boolean row = k.width() > k.height() * 1.3f;
        for (int i = 0; i < 2; i++) {
            // الأولى على اليمين أو في الأعلى
            float l = row ? x(k, i == 0 ? 0.55f : 0.10f) : x(k, 0.18f);
            float r = row ? x(k, i == 0 ? 0.90f : 0.45f) : x(k, 0.82f);
            float t = row ? y(k, 0.20f) : y(k, i == 0 ? 0.11f : 0.55f);
            float h = k.height() * (row ? 0.42f : 0.23f);
            fit(c, p, value[i], s.digits, s.num, l, t, r, t + h, tail(s, 220, 160, 90));
            line(c, p, label[i], s.arabic, s.accent, k.height() * (row ? 0.13f : 0.08f), (l + r) / 2f,
                    row ? y(k, 0.82f) : t + h + k.height() * 0.11f, Paint.Align.CENTER, r - l);
        }
    }

    // يقسم النص على أسطر لا تتجاوز العرض
    private static List<String> wrap(Paint p, String text, float max) {
        List<String> out = new ArrayList<String>();
        String cur = "";
        for (String word : text.trim().split("\\s+")) {
            String next = cur.length() == 0 ? word : cur + " " + word;
            if (cur.length() > 0 && p.measureText(next) > max) {
                out.add(cur);
                cur = word;
            } else {
                cur = next;
            }
        }
        out.add(cur);
        return out;
    }

    private static void tap(Context ctx, Canvas c, Paint p, Style s, RectF k, int step) {
        String[] item = item(ctx, step);
        float u = Math.min(k.width(), k.height());
        line(c, p, item[0], s.arabic, s.accent, u * 0.10f, x(k, 0.5f), y(k, 0.18f), Paint.Align.CENTER, k.width() * 0.8f);
        p.setTypeface(s.arabic);
        float size = u * 0.16f, max = k.width() * 0.82f;
        p.setTextSize(size);
        List<String> lines = wrap(p, item[1], max);
        // نصغّر الخط حتى يكفيه ثلاثة أسطر ، وما زاد بعد ذلك يُختصر
        while (lines.size() > 3 && size > u * 0.10f) {
            size *= 0.92f;
            p.setTextSize(size);
            lines = wrap(p, item[1], max);
        }
        int shown = Math.min(3, lines.size());
        float first = y(k, 0.57f) - (shown - 1) * size * 0.7f;
        for (int i = 0; i < shown; i++) {
            String text = i == 2 && lines.size() > 3 ? lines.get(i) + " …" : lines.get(i);
            line(c, p, text, s.arabic, s.num, size, x(k, 0.5f), first + i * size * 1.4f, Paint.Align.CENTER, max);
        }
        line(c, p, "اضغط للتالي", s.arabic, alpha(s.num, 0x66), u * 0.065f, x(k, 0.5f), y(k, 0.93f),
                Paint.Align.CENTER, k.width() * 0.6f);
    }
}
