package com.qatra.app;

import android.accessibilityservice.AccessibilityService;
import android.animation.ValueAnimator;
import android.app.KeyguardManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Path;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.media.AudioManager;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.Surface;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import android.view.animation.LinearInterpolator;
import android.view.animation.OvershootInterpolator;
import android.view.animation.PathInterpolator;

import java.util.ArrayList;

// «كبسولة القفل الزجاجية»: بطاقة FLUX على شاشة القفل بدل بطاقتها في Now Bar
final class GlassBar {
    private static final long EVERY = 400; // نفحص ما دامت الشاشة مضاءة ومقفلة فقط
    private static final long OPEN = 7000;
    private static final int PAD = 10, HIGH = 52, TALL = 132, TALL_BUTTONS = 172, TALL_SKY = 236;
    private static final int LESSON = 0, REMINDER = 1, SKY = 2;

    // صفحة واحدة في الكبسولة: حصة أو تذكير أو طقس ، بنصوصها جاهزة حتى لا يُنشأ شيء أثناء الرسم
    private static final class Page {
        int kind;
        NowBar.Card card;
        boolean live;
        String mini = "", title = "", line = "", all = "";
        WeatherData sky;
        String temp = "", range = "", wind = "", hum = "", rain = "";
        final String[] hours = new String[4], temps = new String[4];

        boolean buttons() {
            return card != null && card.key != null;
        }

        int tall() {
            return kind == SKY ? TALL_SKY : buttons() ? TALL_BUTTONS : TALL;
        }
    }

    private final AccessibilityService s;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final float d;
    private Capsule view;
    private WindowManager.LayoutParams lp;
    private int chosen = -1; // الصفحة التي سحب إليها المستخدم ، تُنسى عند إطفاء الشاشة

    GlassBar(AccessibilityService service) {
        s = service;
        d = service.getResources().getDisplayMetrics().density;
    }

    private final Runnable poll = new Runnable() {
        @Override
        public void run() {
            check();
        }
    };

    private final Runnable close = new Runnable() {
        @Override
        public void run() {
            if (view != null) view.expand(false);
        }
    };

    // تُظهر أو تُخفي حسب الشروط كلها ، وتعيد الفحص ما دام القفل ظاهراً
    void check() {
        main.removeCallbacks(poll);
        try {
            PowerManager power = s.getSystemService(PowerManager.class);
            KeyguardManager keys = s.getSystemService(KeyguardManager.class);
            SharedPreferences sp = Store.sp(s);
            if (!power.isInteractive() || !keys.isKeyguardLocked() || Store.paused(s) || DropService.standing()
                    || !NowBar.glass(s) || !sp.getBoolean("fx_now", true)) {
                hide();
                return;
            }
            main.postDelayed(poll, EVERY);
            WeatherData.fetch(s, false, null); // يحدّث في الخلفية إن مضت نصف ساعة
            if (s.getSystemService(WindowManager.class).getDefaultDisplay().getRotation() != Surface.ROTATION_0
                    || busy() || covered()) {
                hide();
                return;
            }
            ArrayList<Page> pages = pages();
            if (pages.isEmpty()) hide();
            else show(pages);
        } catch (Throwable t) {
            DropService.lastError = "كبسولة القفل: " + t;
            hide();
        }
    }

    private ArrayList<Page> pages() {
        ArrayList<Page> out = new ArrayList<Page>();
        NowBar.Card[] faces = NowBar.faces(s);
        for (int i = 0; i < faces.length; i++) {
            NowBar.Card card = faces[i];
            if (card == null) continue;
            Page p = new Page();
            p.kind = i == 0 ? LESSON : REMINDER;
            p.card = card;
            p.live = card.live;
            p.mini = card.mini();
            p.title = card.title;
            p.line = card.text;
            p.all = p.kind + p.mini + p.title + p.line + card.snooze + card.key;
            out.add(p);
        }
        WeatherData w = WeatherData.full(s);
        if (w != null) {
            Page p = new Page();
            p.kind = SKY;
            p.sky = w;
            p.temp = w.temp + "°";
            p.range = w.more ? w.max + "° / " + w.min + "°" : "";
            p.title = w.sky();
            long age = (System.currentTimeMillis() - w.at) / 3600000L;
            p.line = age >= 3 ? "محدّث قبل " + age + " س" : w.place;
            p.wind = w.more ? w.wind + " كم/س" : "—";
            p.hum = w.more ? w.hum + "%" : "—";
            p.rain = w.more ? w.rain + "%" : "—";
            StringBuilder all = new StringBuilder("sky" + p.temp + p.range + p.title + p.line + p.wind + p.hum + p.rain);
            for (int i = 0; i < w.next.size(); i++) {
                WeatherData.Hour h = w.next.get(i);
                p.hours[i] = android.text.format.DateFormat.getTimeFormat(s).format(new java.util.Date(h.at));
                p.temps[i] = h.temp + "°";
                all.append(p.hours[i]).append(p.temps[i]).append(h.code);
            }
            p.mini = p.temp + "  " + p.title;
            p.all = all.append(w.code).append(w.day).toString();
            out.add(p);
        }
        return out;
    }

    // فحوص متقاربة بعد لمسة خارج الكبسولة: ربما بدأ سحب الفتح
    void soon() {
        main.removeCallbacks(poll);
        main.postDelayed(poll, 150);
    }

    void hide() {
        main.removeCallbacks(close);
        if (view == null) return;
        view.stop();
        try {
            s.getSystemService(WindowManager.class).removeViewImmediate(view);
        } catch (Throwable ignored) { }
        view = null;
    }

    // إيقاف كامل: عند فتح القفل أو إطفاء الشاشة أو الهدوء المؤقت
    void stop() {
        main.removeCallbacks(poll);
        chosen = -1;
        hide();
    }

    // موسيقى أو مكالمة أو نشاط مستمر لتطبيق آخر: الأولوية لـ Now Bar سامسونج
    private boolean busy() {
        AudioManager am = s.getSystemService(AudioManager.class);
        if (am.getMode() != AudioManager.MODE_NORMAL || am.isMusicActive()) return true;
        return Listener.busy();
    }

    // لوحة الرمز أو النقش أو الإعدادات السريعة مفتوحة فوق القفل؟
    private boolean covered() {
        int[] found = new int[2]; // {أزرار مربعة، عقد مفحوصة}
        for (AccessibilityWindowInfo w : s.getWindows()) {
            if (w.getType() == AccessibilityWindowInfo.TYPE_ACCESSIBILITY_OVERLAY) continue;
            if (w.getType() == AccessibilityWindowInfo.TYPE_INPUT_METHOD) return true;
            AccessibilityNodeInfo root = w.getRoot();
            if (root != null && secret(root, found, 0)) return true;
        }
        return false;
    }

    private boolean secret(AccessibilityNodeInfo n, int[] found, int depth) {
        if (n == null || depth > 30 || ++found[1] > 700) return false;
        if (n.isVisibleToUser()) {
            if (n.isPassword()) return true;
            String kind = String.valueOf(n.getClassName());
            String id = String.valueOf(n.getViewIdResourceName());
            if (kind.contains("LockPattern") || id.contains("lockPattern") || id.contains("pinEntry")
                    || id.contains("passwordEntry") || id.contains("keyguard_pin") || id.contains("keyguard_password")) return true;
            if (n.isClickable()) {
                Rect r = new Rect();
                n.getBoundsInScreen(r);
                // ثمانية أزرار متقاربة الأبعاد أو أكثر = لوحة أرقام أو أزرار سريعة
                if (r.width() >= 30 * d && r.width() <= 130 * d && r.height() >= 30 * d && r.height() <= 130 * d
                        && Math.abs(r.width() - r.height()) <= 24 * d && ++found[0] >= 8) return true;
            }
        }
        for (int i = 0; i < n.getChildCount(); i++) {
            if (secret(n.getChild(i), found, depth + 1)) return true;
        }
        return false;
    }

    // من أسفل الشاشة: شريط التنقل ثم إزاحة المستخدم
    private int bottom() {
        WindowManager wm = s.getSystemService(WindowManager.class);
        int nav = wm.getMaximumWindowMetrics().getWindowInsets()
                .getInsetsIgnoringVisibility(WindowInsets.Type.navigationBars()).bottom;
        return nav + (int) ((Store.sp(s).getInt("glass_y", 24) - PAD) * d);
    }

    private int screen() {
        return s.getSystemService(WindowManager.class).getMaximumWindowMetrics().getBounds().width();
    }

    // عرض الكبسولة المصغّرة: تبقى بين زرّي الهاتف والكاميرا
    private float smallWidth() {
        return Math.min(screen() - 156 * d, 232 * d);
    }

    private float bigWidth() {
        return Math.min(screen() - 40 * d, 380 * d);
    }

    private void show(ArrayList<Page> pages) {
        if (view == null) {
            view = new Capsule(s);
            view.set(pages);
            lp = new WindowManager.LayoutParams((int) (smallWidth() + 2 * PAD * d), (int) ((HIGH + 2 * PAD) * d),
                    WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                            | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                            | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                            | WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
                    PixelFormat.TRANSLUCENT);
            lp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
            lp.y = bottom();
            lp.windowAnimations = 0;
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
            lp.setFitInsetsTypes(0);
            try {
                s.getSystemService(WindowManager.class).addView(view, lp);
            } catch (Throwable t) {
                view.stop();
                view = null;
                DropService.lastError = "كبسولة القفل: " + t;
            }
            return;
        }
        view.set(pages);
        if (lp.y != bottom()) {
            lp.y = bottom();
            update();
        }
    }

    // النافذة بحجم المرسوم فقط حتى لا تحجب اللمس عن بقية شاشة القفل
    private void size(boolean big, int tall) {
        if (view == null) return;
        int width = (int) ((big ? bigWidth() : smallWidth()) + 2 * PAD * d);
        int height = (int) (((big ? tall : HIGH) + 2 * PAD) * d);
        if (lp.width == width && lp.height == height) return;
        lp.width = width;
        lp.height = height;
        update();
    }

    private void update() {
        try {
            s.getSystemService(WindowManager.class).updateViewLayout(view, lp);
        } catch (Throwable ignored) { }
    }

    private final class Capsule extends View {
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint shine = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final LiquidGlass.Lens rim;
        private final LinearGradient shade = new LinearGradient(0, 0, 0, 1,
                0xCC071022, 0xAA0C1A36, Shader.TileMode.CLAMP);
        private final LinearGradient band = new LinearGradient(0, 0, 1, 0,
                new int[]{0x00FFFFFF, 0xFFDCEBFF, 0x00FFFFFF}, null, Shader.TileMode.CLAMP);
        private final Matrix place = new Matrix();
        private final Path cloud = new Path(), moon = new Path();
        private final RectF box = new RectF(), done = new RectF(), later = new RectF(), arc = new RectF();

        private final ArrayList<Page> pages = new ArrayList<Page>();
        private Page page, before; // before: الصفحة الخارجة أثناء الانزلاق
        private int at;
        private String shown = "";

        private float open;           // 0 مصغّرة ، 1 موسّعة
        private boolean big;
        private float reveal = 1000;  // مللي ثانية منذ بدء ظهور المحتوى
        private float sheen = -1;     // 0..1 أثناء مرور اللمعة
        private float slide = 1;      // 0..1 أثناء تبديل الصفحة
        private float slideFrom;      // من أي جهة تدخل الصفحة الجديدة
        private float drag, downX, downY;
        private boolean dragging;
        private ValueAnimator morph, rows, glint, turn, idle;

        Capsule(Context c) {
            super(c);
            rim = new LiquidGlass.Lens(c);
            fill.setShader(shade);
            shine.setShader(band);
            // غيمة وهلال على شبكة 24 × 24 حول المركز
            cloud.moveTo(-7, 6);
            cloud.cubicTo(-12, 6, -12, -1, -6, -1);
            cloud.cubicTo(-6, -8, 4, -9, 5, -2);
            cloud.cubicTo(11, -3, 12, 6, 6, 6);
            cloud.close();
            moon.moveTo(3, -8);
            moon.cubicTo(-10, -8, -10, 9, 3, 8);
            moon.cubicTo(6, 8, 8, 6, 9, 4);
            moon.cubicTo(0, 6, -3, -4, 3, -8);
            moon.close();
        }

        void set(ArrayList<Page> next) {
            StringBuilder all = new StringBuilder();
            for (Page one : next) all.append(one.all).append('\n');
            if (all.toString().equals(shown)) return;
            shown = all.toString();
            int keep = page == null ? chosen : page.kind;
            pages.clear();
            pages.addAll(next);
            at = -1;
            for (int i = 0; i < pages.size(); i++) if (pages.get(i).kind == chosen) at = i; // اختيار المستخدم
            if (at < 0) for (int i = 0; i < pages.size(); i++) if (pages.get(i).live) at = i; // ثم بطاقة اللحظة
            if (at < 0) for (int i = 0; i < pages.size(); i++) if (pages.get(i).kind == keep) at = i;
            if (at < 0) at = 0;
            page = pages.get(at);
            before = null;
            setContentDescription(page.mini);
            if (big) size(true, page.tall());
            breathe();
            invalidate();
        }

        // ===== الحركات =====
        private ValueAnimator animate(float from, float to, long ms) {
            ValueAnimator a = ValueAnimator.ofFloat(from, to);
            a.setDuration(ms);
            a.setInterpolator(new LinearInterpolator());
            return a;
        }

        private void cancel(ValueAnimator a) {
            if (a != null) a.cancel();
        }

        // يوقف كل شيء: عند الإخفاء والفتح وإطفاء الشاشة
        void stop() {
            cancel(morph);
            cancel(rows);
            cancel(glint);
            cancel(turn);
            cancel(idle);
            morph = rows = glint = turn = idle = null;
        }

        @Override
        protected void onDetachedFromWindow() {
            stop();
            super.onDetachedFromWindow();
        }

        // حركة الأيقونة الهادئة: تعمل فقط والطقس ظاهر
        private void breathe() {
            boolean want = page != null && page.kind == SKY;
            if (want && idle == null) {
                idle = animate(0, 1, 4000);
                idle.setRepeatCount(ValueAnimator.INFINITE);
                idle.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                    @Override
                    public void onAnimationUpdate(ValueAnimator a) {
                        invalidate();
                    }
                });
                idle.start();
            } else if (!want && idle != null) {
                idle.cancel();
                idle = null;
            }
        }

        private void glint() {
            cancel(glint);
            glint = animate(0, 1, 450);
            glint.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override
                public void onAnimationUpdate(ValueAnimator a) {
                    float v = (Float) a.getAnimatedValue();
                    sheen = v >= 1 ? -1 : v;
                    invalidate();
                }
            });
            glint.start();
        }

        void expand(boolean on) {
            main.removeCallbacks(close);
            if (on) main.postDelayed(close, OPEN);
            if (on == big || page == null) return;
            big = on;
            cancel(morph);
            cancel(rows);
            if (on) {
                size(true, page.tall()); // نكبّر النافذة أولاً ثم يتمدد الزجاج داخلها
                reveal = 0;
                rows = animate(0, 420, 420);
                rows.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                    @Override
                    public void onAnimationUpdate(ValueAnimator a) {
                        reveal = (Float) a.getAnimatedValue();
                        invalidate();
                    }
                });
                rows.start();
                glint();
            }
            morph = ValueAnimator.ofFloat(open, on ? 1f : 0f);
            morph.setDuration(on ? 320 : 240);
            morph.setInterpolator(on ? new OvershootInterpolator(0.7f) : new PathInterpolator(0.4f, 0f, 0.2f, 1f));
            morph.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override
                public void onAnimationUpdate(ValueAnimator a) {
                    open = (Float) a.getAnimatedValue();
                    invalidate();
                    if (!big && open == 0f) size(false, HIGH);
                }
            });
            morph.start();
        }

        // step: +1 التالية ، -1 السابقة
        private void turn(int step) {
            if (pages.size() < 2) return;
            before = page;
            at = (at + step + pages.size()) % pages.size();
            page = pages.get(at);
            chosen = page.kind;
            slideFrom = -step; // مع العربية: السحب يميناً يأتي بالتالية من اليسار
            slide = 0;
            reveal = 1000;
            setContentDescription(page.mini);
            performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
            if (big) size(true, Math.max(before.tall(), page.tall()));
            cancel(turn);
            turn = animate(0, 1, 260);
            turn.setInterpolator(new PathInterpolator(0.2f, 0.8f, 0.2f, 1f));
            turn.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override
                public void onAnimationUpdate(ValueAnimator a) {
                    slide = (Float) a.getAnimatedValue();
                    if (slide >= 1) {
                        before = null;
                        if (big) size(true, page.tall());
                    }
                    invalidate();
                }
            });
            turn.start();
            breathe();
            glint();
        }

        // ===== الرسم =====
        @Override
        protected void onDraw(Canvas c) {
            if (page == null) return;
            float w = getWidth(), h = getHeight(), in = PAD * d;
            float k = Math.max(0f, open);
            float tall = before == null ? page.tall() : before.tall() + (page.tall() - before.tall()) * slide;
            float bw = Math.min(smallWidth() + (bigWidth() - smallWidth()) * k, w - 2);
            float bh = Math.min((HIGH + (tall - HIGH) * k) * d, h - in);
            box.set((w - bw) / 2f, h - in - bh, (w + bw) / 2f, h - in);
            float radius = Math.min(box.height() / 2f, (26 + 4 * Math.min(1f, k)) * d);
            place.setScale(1, box.height());
            place.postTranslate(0, box.top);
            shade.setLocalMatrix(place);
            c.drawRoundRect(box, radius, radius, fill);
            rim.draw(c, box.left, box.top, box.right, box.bottom, radius, 0x00000000);

            c.save();
            c.clipRect(box);
            if (before != null) {
                float shift = box.width() * 0.6f;
                content(c, before, -slideFrom * slide * shift, 1f - slide);
                content(c, page, slideFrom * (1 - slide) * shift, slide);
            } else {
                content(c, page, drag, 1f);
            }
            c.restore();

            if (sheen >= 0) sheen(c, radius);
            if (pages.size() > 1) dots(c, h - in / 2f);
        }

        // شريط ضوء مائل يعبر الزجاج وحافته مرة واحدة
        private void sheen(Canvas c, float radius) {
            float wide = 70 * d;
            place.setScale(wide, 1);
            place.postSkew(-0.5f, 0, 0, box.centerY());
            place.postTranslate(box.left - wide * 1.5f + (box.width() + wide * 2) * sheen, 0);
            band.setLocalMatrix(place);
            shine.setStyle(Paint.Style.FILL);
            shine.setAlpha(26);
            c.drawRoundRect(box, radius, radius, shine);
            shine.setStyle(Paint.Style.STROKE);
            shine.setStrokeWidth(1.6f * d);
            shine.setAlpha(170);
            c.drawRoundRect(box, radius, radius, shine);
        }

        // صفحات من اليمين إلى اليسار ، والمضيئة هي الحالية
        private void dots(Canvas c, float y) {
            float gap = 9 * d, x = box.centerX() + gap * (pages.size() - 1) / 2f;
            p.setStyle(Paint.Style.FILL);
            for (int i = 0; i < pages.size(); i++) {
                p.setColor(i == at ? 0xFFE3EEFF : 0x55C9DAF5);
                c.drawCircle(x - i * gap, y, (i == at ? 2f : 1.5f) * d, p);
            }
        }

        private void content(Canvas c, Page g, float dx, float alpha) {
            float k = Math.max(0f, Math.min(1f, open));
            c.save();
            c.translate(dx, 0);
            if (k < 0.45f) {
                small(c, g, (int) (255 * alpha * (1 - k / 0.45f)));
            } else {
                float fade = alpha * Math.min(1f, (k - 0.45f) / 0.4f);
                if (g.kind == SKY) sky(c, g, fade);
                else details(c, g, fade);
            }
            c.restore();
        }

        // ظهور متتابع: كل صف يتأخر 45ms ويصعد 8dp
        private int row(Canvas c, int i, float fade) {
            float a = Math.max(0f, Math.min(1f, (reveal - 60 - i * 45) / 200f));
            c.save();
            c.translate(0, (1 - a) * 8 * d);
            return (int) (255 * a * fade);
        }

        // يصغّر الخط حتى يدخل النص كاملاً
        private void write(Canvas c, String text, float x, float y, float room, float size, int color, int alpha,
                           boolean bold, Paint.Align align) {
            if (text == null || text.isEmpty()) return;
            p.setStyle(Paint.Style.FILL);
            p.setTypeface(bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            p.setTextSize(size * d);
            float wide = p.measureText(text);
            if (wide > room) p.setTextSize(Math.max(9f, size * room / wide) * d);
            p.setColor(color);
            p.setAlpha(alpha * (color >>> 24) / 255);
            p.setTextAlign(align);
            c.drawText(text, x, y, p);
        }

        private void centre(Canvas c, String text, float x, float y, float room, float size, int color, int alpha, boolean bold) {
            write(c, text, x, y, room, size, color, alpha, bold, Paint.Align.CENTER);
        }

        private void small(Canvas c, Page g, int alpha) {
            float cy = box.centerY();
            if (g.kind == SKY) icon(c, g.sky.code, g.sky.day, box.right - 28 * d, cy, 1f, alpha);
            else gem(c, box.right - 26 * d, cy, alpha);
            centre(c, g.mini, box.centerX() - 18 * d, cy + 5 * d, box.width() - 66 * d, 14.5f, 0xFFFFFFFF, alpha, true);
        }

        private void details(Canvas c, Page g, float fade) {
            float cx = box.centerX(), room = box.width() - 36 * d, top = box.top;
            int alpha = row(c, 0, fade);
            gem(c, cx, top + 24 * d, alpha);
            centre(c, g.title, cx, top + 62 * d, room, 18, 0xFFFFFFFF, alpha, true);
            c.restore();
            alpha = row(c, 1, fade);
            centre(c, g.line, cx, top + 90 * d, room, 14, 0xFFB7CBEF, alpha, false);
            c.restore();
            if (g != page) return;
            done.setEmpty();
            later.setEmpty();
            if (!g.buttons()) return;
            alpha = row(c, 2, fade);
            float y = top + 108 * d, half = (room - 8 * d) / 2f;
            if (g.card.snooze) {
                done.set(cx + 4 * d, y, cx + 4 * d + half, y + 40 * d);
                later.set(cx - 4 * d - half, y, cx - 4 * d, y + 40 * d);
                button(c, later, "ذكّرني بعد 10 د", alpha);
            } else {
                done.set(cx - half / 2f, y, cx + half / 2f, y + 40 * d);
            }
            button(c, done, "تم", alpha);
            c.restore();
        }

        private void sky(Canvas c, Page g, float fade) {
            done.setEmpty();
            later.setEmpty();
            float left = box.left + 20 * d, right = box.right - 20 * d, top = box.top;
            float width = right - left;
            int alpha = row(c, 0, fade);
            icon(c, g.sky.code, g.sky.day, right - 22 * d, top + 42 * d, 1.7f, alpha);
            write(c, g.temp, right - 56 * d, top + 56 * d, width * 0.35f, 38, 0xFFFFFFFF, alpha, true, Paint.Align.RIGHT);
            write(c, g.title, left, top + 32 * d, width * 0.42f, 16, 0xFFFFFFFF, alpha, true, Paint.Align.LEFT);
            write(c, g.range, left, top + 52 * d, width * 0.42f, 13, 0xFFB7CBEF, alpha, false, Paint.Align.LEFT);
            write(c, g.line, left, top + 70 * d, width * 0.42f, 11, 0x99B7CBEF, alpha, false, Paint.Align.LEFT);
            c.restore();

            alpha = row(c, 1, fade);
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFFFFFFFF);
            p.setAlpha(alpha / 6);
            c.drawRect(left, top + 82 * d, right, top + 82.5f * d, p);
            float cell = width / 3f;
            stat(c, "الرياح", g.wind, right - cell * 0.5f, top, cell, alpha);
            stat(c, "الرطوبة", g.hum, right - cell * 1.5f, top, cell, alpha);
            stat(c, "المطر", g.rain, right - cell * 2.5f, top, cell, alpha);
            c.restore();

            alpha = row(c, 2, fade);
            float hour = width / 4f;
            // الساعات من اليمين: الأقرب أولاً
            for (int i = 0; i < g.sky.next.size(); i++) {
                float x = right - hour * (i + 0.5f);
                WeatherData.Hour h = g.sky.next.get(i);
                centre(c, g.hours[i], x, top + 160 * d, hour - 4 * d, 11, 0xFFB7CBEF, alpha, false);
                icon(c, h.code, h.day, x, top + 186 * d, 0.85f, alpha);
                centre(c, g.temps[i], x, top + 220 * d, hour - 4 * d, 14, 0xFFFFFFFF, alpha, true);
            }
            c.restore();
        }

        private void stat(Canvas c, String name, String value, float x, float top, float room, int alpha) {
            centre(c, value, x, top + 108 * d, room - 6 * d, 15, 0xFFFFFFFF, alpha, true);
            centre(c, name, x, top + 126 * d, room - 6 * d, 11, 0xFF8FA9D8, alpha, false);
        }

        private void stroke(int color, int alpha, float width) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(width);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
            p.setColor(color);
            p.setAlpha(alpha);
        }

        // أيقونة خطّية: شمس أو هلال أو غيمة أو مطر أو ثلج أو برق ، مع حركتها الهادئة
        private void icon(Canvas c, int code, boolean isDay, float x, float y, float scale, int alpha) {
            float t = idle == null ? 0f : (Float) idle.getAnimatedValue();
            float wave = (float) Math.sin(t * 2 * Math.PI);
            boolean rain = (code >= 51 && code <= 67) || (code >= 80 && code <= 82);
            boolean snow = (code >= 71 && code <= 77) || code == 85 || code == 86;
            boolean storm = code >= 95;
            boolean clear = code == 0, partly = code == 1 || code == 2;
            c.save();
            c.translate(x, y);
            c.scale(d * scale, d * scale);
            if (clear || partly) {
                int glow = (int) (alpha * (0.925f + 0.075f * wave));
                c.save();
                if (partly) c.translate(4, -4);
                if (isDay) {
                    stroke(0xFFE3EEFF, glow, 1.6f);
                    c.drawCircle(0, 0, partly ? 3.5f : 5, p);
                    float from = partly ? 6 : 8, to = partly ? 8 : 11;
                    for (int i = 0; i < 8; i++) {
                        c.drawLine(0, -from, 0, -to, p);
                        c.rotate(45);
                    }
                } else {
                    if (partly) c.scale(0.7f, 0.7f);
                    stroke(0xFFC9DAF5, glow, 1.6f);
                    c.drawPath(moon, p);
                }
                c.restore();
            }
            if (!clear) {
                c.save();
                // الغيمة تنزلق ±2dp ؛ ومع المطر ترتفع ليتسع للقطرات
                c.translate(wave * 2f / scale, rain || snow || storm ? -3 : partly ? 2 : 0);
                if (partly) c.scale(0.85f, 0.85f);
                stroke(0xFFFFFFFF, alpha, 1.6f);
                c.drawPath(cloud, p);
                c.restore();
            }
            if (rain) {
                for (int i = 0; i < 3; i++) {
                    float f = (t * 4 + i / 3f) % 1f;
                    float px = -5 + 5 * i - f * 2, py = 5 + f * 5;
                    stroke(0xFF7FB0FF, (int) (alpha * (1 - f * 0.8f)), 1.3f);
                    c.drawLine(px, py, px - 1.2f, py + 2.8f, p);
                }
            } else if (snow) {
                stroke(0xFFE3EEFF, alpha, 2.2f);
                c.drawPoint(-5, 8, p);
                c.drawPoint(0, 10, p);
                c.drawPoint(5, 8, p);
            } else if (storm) {
                stroke(0xFFB7CBEF, alpha, 1.5f);
                c.drawLine(1, 4, -2, 8, p);
                c.drawLine(-2, 8, 2, 8, p);
                c.drawLine(2, 8, -1, 12, p);
            } else if (code == 45 || code == 48) {
                stroke(0xFFB7CBEF, alpha, 1.4f);
                c.drawLine(-7, 9, 7, 9, p);
                c.drawLine(-4, 12, 4, 12, p);
            }
            c.restore();
        }

        // بلورة FLUX: حلقة زرقاء فضية صغيرة
        private void gem(Canvas c, float x, float y, int alpha) {
            stroke(0xFF5B8FE0, alpha, 4 * d);
            c.drawCircle(x, y, 9 * d, p);
            stroke(0xFFE3EEFF, alpha, 1.4f * d);
            c.drawCircle(x, y, 11 * d, p);
        }

        private void button(Canvas c, RectF r, String text, int alpha) {
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFF2F66D0);
            p.setAlpha(alpha * 120 / 255);
            arc.set(r);
            c.drawRoundRect(arc, r.height() / 2f, r.height() / 2f, p);
            centre(c, text, r.centerX(), r.centerY() + 5 * d, r.width() - 12 * d, 13, 0xFFFFFFFF, alpha, false);
        }

        // ===== اللمس: ضغطة توسّع ، وسحب أفقي يبدّل الصفحة =====
        @Override
        public boolean onTouchEvent(MotionEvent e) {
            int a = e.getActionMasked();
            if (a == MotionEvent.ACTION_OUTSIDE) {
                expand(false);
                soon();
                return false;
            }
            float x = e.getX(), y = e.getY();
            if (a == MotionEvent.ACTION_DOWN) {
                downX = e.getRawX();
                downY = e.getRawY();
                dragging = false;
                main.removeCallbacks(close);
                return true;
            }
            float dx = e.getRawX() - downX;
            if (a == MotionEvent.ACTION_MOVE) {
                if (!dragging && pages.size() > 1 && before == null
                        && Math.abs(dx) > ViewConfiguration.get(getContext()).getScaledTouchSlop()
                        && Math.abs(dx) > Math.abs(e.getRawY() - downY)) dragging = true;
                if (dragging) {
                    drag = Math.max(-60 * d, Math.min(60 * d, dx * 0.6f));
                    invalidate();
                }
                return true;
            }
            if (big) main.postDelayed(close, OPEN);
            boolean swiped = dragging;
            dragging = false;
            drag = 0;
            invalidate();
            if (a != MotionEvent.ACTION_UP) return true;
            if (swiped) {
                if (Math.abs(dx) > 36 * d) turn(dx > 0 ? 1 : -1);
                return true;
            }
            if (!box.contains(x, y) || Math.hypot(dx, e.getRawY() - downY) > 24 * d) return true;
            performClick();
            if (big && page.buttons() && done.contains(x, y)) {
                NowBar.done(s, page.card.key);
                expand(false);
            } else if (big && page.buttons() && later.contains(x, y)) {
                NowBar.snooze(s, page.card.key, page.card.title);
                expand(false);
            } else {
                expand(!big);
            }
            return true;
        }

        @Override
        public boolean performClick() {
            return super.performClick();
        }
    }
}
