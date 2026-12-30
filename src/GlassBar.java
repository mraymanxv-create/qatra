package com.qatra.app;

import android.accessibilityservice.AccessibilityService;
import android.animation.ValueAnimator;
import android.app.KeyguardManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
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
import android.view.MotionEvent;
import android.view.Surface;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import android.view.animation.OvershootInterpolator;

// «كبسولة القفل الزجاجية»: بطاقة FLUX على شاشة القفل بدل بطاقتها في Now Bar
final class GlassBar {
    private static final long EVERY = 400; // نفحص ما دامت الشاشة مضاءة ومقفلة فقط
    private static final long OPEN = 6000;
    private static final int PAD = 8, HIGH = 52, TALL = 132, TALL_BUTTONS = 172;

    private final AccessibilityService s;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final float d;
    private Capsule view;
    private WindowManager.LayoutParams lp;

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
            NowBar.Card card = NowBar.current(s);
            if (card == null || s.getSystemService(WindowManager.class).getDefaultDisplay().getRotation() != Surface.ROTATION_0
                    || busy() || covered()) {
                hide();
                return;
            }
            show(card);
        } catch (Throwable t) {
            DropService.lastError = "كبسولة القفل: " + t;
            hide();
        }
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

    // نصف عرض الكبسولة المصغّرة: تبقى بين زرّي الهاتف والكاميرا
    private float smallWidth() {
        return Math.min(screen() - 156 * d, 232 * d);
    }

    private float bigWidth() {
        return Math.min(screen() - 40 * d, 380 * d);
    }

    private void show(NowBar.Card card) {
        if (view == null) {
            view = new Capsule(s);
            view.set(card);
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
                view = null;
                DropService.lastError = "كبسولة القفل: " + t;
            }
            return;
        }
        view.set(card);
        if (lp.y != bottom()) {
            lp.y = bottom();
            update();
        }
    }

    // النافذة بحجم المرسوم فقط حتى لا تحجب اللمس عن بقية شاشة القفل
    private void size(boolean big, int tall) {
        if (view == null) return;
        lp.width = (int) ((big ? bigWidth() : smallWidth()) + 2 * PAD * d);
        lp.height = (int) (((big ? tall : HIGH) + 2 * PAD) * d);
        update();
    }

    private void update() {
        try {
            s.getSystemService(WindowManager.class).updateViewLayout(view, lp);
        } catch (Throwable ignored) { }
    }

    private final class Capsule extends View {
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final LiquidGlass.Lens rim;
        private final LinearGradient shade = new LinearGradient(0, 0, 0, 1,
                0xCC071022, 0xAA0C1A36, Shader.TileMode.CLAMP);
        private final Matrix place = new Matrix();
        private final RectF box = new RectF(), done = new RectF(), later = new RectF();
        private NowBar.Card card;
        private String mini = "", title = "", line = "", shown = "";
        private float open; // 0 مصغّرة ، 1 موسّعة
        private boolean big;
        private ValueAnimator motion;

        Capsule(Context c) {
            super(c);
            rim = new LiquidGlass.Lens(c);
            fill.setShader(shade);
        }

        void set(NowBar.Card next) {
            card = next;
            String all = next.mini() + "\n" + next.title + "\n" + next.text + "\n" + next.snooze;
            if (all.equals(shown)) return;
            shown = all;
            mini = next.mini();
            title = next.title;
            line = next.text;
            setContentDescription(title + "، " + line);
            if (big) size(true, tall());
            invalidate();
        }

        private boolean buttons() {
            return card != null && card.key != null;
        }

        private int tall() {
            return buttons() ? TALL_BUTTONS : TALL;
        }

        void expand(boolean on) {
            main.removeCallbacks(close);
            if (on) main.postDelayed(close, OPEN);
            if (on == big) return;
            big = on;
            if (on) size(true, tall()); // نكبّر النافذة أولاً ثم يتمدد الزجاج داخلها
            stop();
            motion = ValueAnimator.ofFloat(open, on ? 1f : 0f);
            motion.setDuration(on ? 380 : 240);
            if (on) motion.setInterpolator(new OvershootInterpolator(0.9f));
            motion.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override
                public void onAnimationUpdate(ValueAnimator a) {
                    open = (Float) a.getAnimatedValue();
                    invalidate();
                    if (!big && open == 0f) size(false, HIGH);
                }
            });
            motion.start();
        }

        void stop() {
            if (motion != null) motion.cancel();
            motion = null;
        }

        @Override
        protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), in = PAD * d;
            float k = Math.max(0f, open);
            float bw = smallWidth() + (bigWidth() - smallWidth()) * k;
            float bh = (HIGH + (tall() - HIGH) * k) * d;
            bw = Math.min(bw, w - 2);
            bh = Math.min(bh, h - in);
            box.set((w - bw) / 2f, h - in - bh, (w + bw) / 2f, h - in);
            float radius = Math.min(box.height() / 2f, (26 + 6 * (1 - Math.min(1f, k))) * d);
            place.setScale(1, box.height());
            place.postTranslate(0, box.top);
            shade.setLocalMatrix(place);
            c.drawRoundRect(box, radius, radius, fill);
            rim.draw(c, box.left, box.top, box.right, box.bottom, radius, 0x00000000);
            float a = Math.min(1f, k);
            if (a < 0.5f) small(c, (int) (255 * (1 - a * 2)));
            else details(c, (int) (255 * (a * 2 - 1)));
        }

        // بلورة FLUX: حلقة زرقاء فضية صغيرة
        private void gem(Canvas c, float x, float y, int alpha) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(4 * d);
            p.setColor(0xFF5B8FE0);
            p.setAlpha(alpha);
            c.drawCircle(x, y, 9 * d, p);
            p.setStrokeWidth(1.4f * d);
            p.setColor(0xFFE3EEFF);
            p.setAlpha(alpha);
            c.drawCircle(x, y, 11 * d, p);
            p.setStyle(Paint.Style.FILL);
        }

        // يصغّر الخط حتى يدخل النص كاملاً
        private void write(Canvas c, String text, float x, float y, float room, float size, int color, int alpha, boolean bold) {
            p.setStyle(Paint.Style.FILL);
            p.setTypeface(bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            p.setTextSize(size * d);
            float wide = p.measureText(text);
            if (wide > room) p.setTextSize(Math.max(10f, size * room / wide) * d);
            p.setColor(color);
            p.setAlpha(alpha);
            p.setTextAlign(Paint.Align.CENTER);
            c.drawText(text, x, y, p);
        }

        private void small(Canvas c, int alpha) {
            float cy = box.centerY();
            gem(c, box.right - 26 * d, cy, alpha);
            write(c, mini, box.centerX() - 18 * d, cy + 5 * d, box.width() - 64 * d, 14.5f, 0xFFFFFFFF, alpha, true);
        }

        private void details(Canvas c, int alpha) {
            float cx = box.centerX(), room = box.width() - 36 * d, top = box.top;
            gem(c, cx, top + 24 * d, alpha);
            write(c, title, cx, top + 62 * d, room, 18, 0xFFFFFFFF, alpha, true);
            write(c, line, cx, top + 90 * d, room, 14, 0xFFB7CBEF, alpha, false);
            done.setEmpty();
            later.setEmpty();
            if (!buttons()) return;
            float y = top + 108 * d, half = (room - 8 * d) / 2f;
            if (card.snooze) {
                done.set(cx + 4 * d, y, cx + 4 * d + half, y + 40 * d);
                later.set(cx - 4 * d - half, y, cx - 4 * d, y + 40 * d);
                button(c, later, "ذكّرني بعد 10 د", alpha);
            } else {
                done.set(cx - half / 2f, y, cx + half / 2f, y + 40 * d);
            }
            button(c, done, "تم", alpha);
        }

        private void button(Canvas c, RectF r, String text, int alpha) {
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFF2F66D0);
            p.setAlpha(alpha * 120 / 255);
            c.drawRoundRect(r, r.height() / 2f, r.height() / 2f, p);
            write(c, text, r.centerX(), r.centerY() + 5 * d, r.width() - 12 * d, 13, 0xFFFFFFFF, alpha, false);
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            int a = e.getActionMasked();
            if (a == MotionEvent.ACTION_OUTSIDE) {
                expand(false);
                soon();
                return false;
            }
            if (a != MotionEvent.ACTION_UP) return true;
            float x = e.getX(), y = e.getY();
            if (!box.contains(x, y)) return true;
            performClick();
            if (big && done.contains(x, y)) {
                NowBar.done(s, card.key);
                expand(false);
            } else if (big && later.contains(x, y)) {
                NowBar.snooze(s, card.key, card.title);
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
