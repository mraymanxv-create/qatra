package com.qatra.app;

import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.KeyguardManager;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;

import java.util.ArrayList;

// هالة اللوحة السريعة: ضوء صغير يدور حول كل زر. أماكن الأزرار تُقرأ من اللوحة نفسها
final class PanelRing {
    private final DropService s;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final float d;
    private Lights view;
    private boolean scanning, pending, settled;
    private long due, lookedAt;
    private ArrayList<RectF> shown = new ArrayList<RectF>(); // ما ترسمه الهالة الآن
    private String last = "";
    private int empty;
    private int labelWidth; // عرض مساحة الزر الذي تحته اسم
    private String report = "";

    PanelRing(DropService service) {
        s = service;
        d = service.getResources().getDisplayMetrics().density;
    }

    private final Runnable scan = new Runnable() {
        @Override
        public void run() {
            pending = false;
            lookedAt = SystemClock.uptimeMillis();
            boolean again = false;
            try {
                again = look();
            } catch (Throwable t) {
                DropService.lastError = "الهالة: " + t;
            }
            if (again) {
                // سريع أثناء الحركة ، وأبطأ بعد الاستقرار لتوفير البطارية
                schedule(settled ? 135 : empty > 8 ? 200 : 55);
            } else {
                scanning = false;
                hide();
            }
        }
    };

    // لا نؤخّر فحصاً قريباً أصلاً ، حتى لا تؤجله أحداث التمرير المتتالية
    private void schedule(long delay) {
        long when = SystemClock.uptimeMillis() + delay;
        if (pending && due <= when) return;
        main.removeCallbacks(scan);
        pending = true;
        due = when;
        main.postAtTime(scan, when);
    }

    private void cancel() {
        main.removeCallbacks(scan);
        pending = false;
    }

    void onEvent(AccessibilityEvent e) {
        int type = e.getEventType();
        String from = String.valueOf(e.getPackageName());
        boolean system = "com.android.systemui".equals(from);

        // عاد المستخدم للرئيسية أو لتطبيق: نخفي فوراً ثم نتأكد بعد لحظة
        if (type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && !system) {
            if (!scanning || e.getPackageName() == null || from.equals(s.getPackageName())) return;
            hide();
            cancel();
            last = "";
            empty = 0;
            schedule(250);
            return;
        }
        // اللوحة تتحرك والهالات ظاهرة: نقرأ الأماكن الجديدة حالاً
        if (system && view != null && (type == AccessibilityEvent.TYPE_VIEW_SCROLLED
                || type == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED)) {
            schedule(Math.max(0, 35 - (SystemClock.uptimeMillis() - lookedAt)));
            return;
        }
        if (type == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) return;
        if (!system && type != AccessibilityEvent.TYPE_WINDOWS_CHANGED) return;
        if (scanning || Store.paused(s) || !Store.sp(s).getBoolean("fx_ring", true)) return;
        scanning = true;
        empty = 0;
        schedule(50);
    }

    void stop() {
        cancel();
        scanning = false;
        last = "";
        hide();
    }

    private boolean look() {
        if (Store.paused(s) || !Store.sp(s).getBoolean("fx_ring", true)
                || !s.getSystemService(PowerManager.class).isInteractive()
                || s.getSystemService(KeyguardManager.class).isKeyguardLocked()) return false;
        Rect screen = s.getSystemService(WindowManager.class).getMaximumWindowMetrics().getBounds();
        ArrayList<RectF> found = new ArrayList<RectF>();
        StringBuilder seen = new StringBuilder();
        int round = 0;
        boolean big = false;
        for (AccessibilityWindowInfo w : s.getWindows()) {
            if (w.getType() == AccessibilityWindowInfo.TYPE_ACCESSIBILITY_OVERLAY) continue;
            Rect area = new Rect();
            w.getBoundsInScreen(area);
            if (area.height() < screen.height() / 2) continue;
            AccessibilityNodeInfo root = w.getRoot();
            if (root == null || !"com.android.systemui".equals(String.valueOf(root.getPackageName()))) continue;
            big = true;
            findLabelWidth(root, 0);
            walk(root, screen, found, seen, 0);
            // ما انزلق تحت شريط الساعة والإعدادات لا يأخذ ضوءاً
            int header = headerBottom(root, screen, 0);
            for (int i = found.size() - 1; i >= 0; i--) if (found.get(i).top < header) found.remove(i);
        }
        for (RectF r : found) if (Math.abs(r.width() - r.height()) < 2) round++;
        if (big) report = "أزرار: " + found.size() + " · دائرية: " + round + " · شاشة " + screen.width() + "×" + screen.height() + "\n" + seen;
        if (round < 6) {
            // ليست اللوحة (أو أُغلقت)
            if (big && found.size() >= 3 && !Store.sp(s).getBoolean("ring_ok", false)) save();
            last = "";
            settled = false;
            hide();
            return ++empty < 16;
        }
        empty = 0;
        if (!Store.sp(s).getBoolean("ring_ok", false)) Store.sp(s).edit().putBoolean("ring_ok", true).apply();
        StringBuilder now = new StringBuilder();
        for (RectF r : found) now.append((int) r.left).append(',').append((int) r.top).append(';');
        boolean same = now.toString().equals(last);
        last = now.toString();
        if (view != null && !same) {
            // رفع أو سحب خفيف: الهالات تتبع الأزرار. تغيّر كبير: تختفي فوراً
            if (follows(shown, found)) show(found);
            else hide();
        } else if (same) {
            // أول ظهور يحتاج قراءتين متطابقتين
            if (view == null) show(found);
            save();
        }
        settled = same && view != null;
        return true;
    }

    // هل الجديد هو القديم نفسه بإزاحة عمودية صغيرة؟
    private boolean follows(ArrayList<RectF> old, ArrayList<RectF> now) {
        if (Math.abs(old.size() - now.size()) > 4) return false;
        int matched = 0;
        for (RectF a : now) {
            for (RectF b : old) {
                if (Math.abs(a.left - b.left) <= 4 && Math.abs(a.width() - b.width()) <= 4
                        && Math.abs(a.height() - b.height()) <= 4 && Math.abs(a.top - b.top) <= 80 * d) {
                    matched++;
                    break;
                }
            }
        }
        return matched >= now.size() * 0.8f;
    }

    // تقرير لما رآه FLUX في اللوحة، يُنسخ من صفحة الأزرار عند الحاجة
    private void save() {
        if (!report.equals(Store.sp(s).getString("ring_debug", ""))) {
            Store.sp(s).edit().putString("ring_debug", report).apply();
        }
    }

    // الزر ذو الاسم في سطرين أطول من عرضه بوضوح ، ومنه نعرف عرض إخوته ذوي السطر الواحد
    private void findLabelWidth(AccessibilityNodeInfo n, int depth) {
        if (n == null || depth > 30) return;
        if (n.isVisibleToUser() && n.isClickable() && "android.widget.Button".equals(String.valueOf(n.getClassName()))) {
            Rect r = new Rect();
            n.getBoundsInScreen(r);
            float ratio = r.width() / (float) Math.max(1, r.height());
            if (ratio > 0.55f && ratio < 0.83f && r.width() >= 40 * d && r.width() <= 110 * d) labelWidth = r.width();
        }
        for (int i = 0; i < n.getChildCount(); i++) findLabelWidth(n.getChild(i), depth + 1);
    }

    // أسفل أزرار رأس اللوحة (الإعدادات ، الإطفاء ، القلم)
    private int headerBottom(AccessibilityNodeInfo n, Rect screen, int depth) {
        if (n == null || depth > 30) return 0;
        int bottom = 0;
        if (n.isVisibleToUser() && n.isClickable() && "android.view.View".equals(String.valueOf(n.getClassName()))) {
            Rect r = new Rect();
            n.getBoundsInScreen(r);
            if (r.top < screen.height() * 0.15f && r.height() < 70 * d && r.width() < 70 * d) bottom = r.bottom;
        }
        for (int i = 0; i < n.getChildCount(); i++) bottom = Math.max(bottom, headerBottom(n.getChild(i), screen, depth + 1));
        return bottom;
    }

    private void walk(AccessibilityNodeInfo n, Rect screen, ArrayList<RectF> out, StringBuilder seen, int depth) {
        if (n == null || depth > 30 || out.size() > 40) return;
        if (n.isVisibleToUser() && (n.isClickable() || n.isCheckable() || n.getRangeInfo() != null)) {
            Rect r = new Rect();
            n.getBoundsInScreen(r);
            if (seen.length() < 2500) {
                seen.append(n.getClassName()).append(' ').append(r.width()).append('×').append(r.height())
                        .append(" @").append(r.left).append(',').append(r.top).append('\n');
            }
            RectF shape = shapeOf(r, screen);
            // مربع «View» الصغير هو مقبض اللوحة وليس زراً
            if (shape != null && shape.width() == shape.height()
                    && "android.view.View".equals(String.valueOf(n.getClassName()))) shape = null;
            if (shape != null) add(out, shape);
        }
        for (int i = 0; i < n.getChildCount(); i++) walk(n.getChild(i), screen, out, seen, depth + 1);
    }

    // زر دائري ، أو شريط عريض ، أو منزلق عمودي
    private RectF shapeOf(Rect r, Rect screen) {
        float w = r.width(), h = r.height(), small = Math.min(w, h);
        if (small < 40 * d || small > 130 * d || r.left < 0 || r.right > screen.width()
                || r.top < 0 || r.bottom > screen.height()) return null;
        float ratio = w / h;
        // زر تحته اسم: المساحة أطول من عرضها ، والأيقونة دائرة في أعلاها
        boolean labelled = Math.abs(w - labelWidth) <= 3 && ratio > 0.55f && ratio < 1.2f;
        if (labelled || (ratio > 0.55f && ratio < 0.9f)) {
            if (w > 110 * d) return null;
            float dia = w * 0.645f, top = r.top + w * 0.065f;
            return new RectF(r.exactCenterX() - dia / 2f, top, r.exactCenterX() + dia / 2f, top + dia);
        }
        if (ratio >= 0.9f && ratio < 1.33f) {
            if (small > 100 * d) return null;
            // مساحة لمس أعرض من ارتفاعها (أزرار الصف السفلي): الدائرة المرئية أصغر
            float half = (ratio > 1.15f ? small * 0.83f : small) / 2f;
            return new RectF(r.exactCenterX() - half, r.exactCenterY() - half, r.exactCenterX() + half, r.exactCenterY() + half);
        }
        if (ratio >= 2.2f && w > screen.width() * 0.4f) return new RectF(r);
        if (ratio <= 0.45f && h > 150 * d) return new RectF(r);
        return null;
    }

    // سامسونج تعطي لكل زر مساحتين: لمس كبيرة ودائرة مرئية داخلها، فنأخذ المرئية
    private void add(ArrayList<RectF> all, RectF r) {
        for (RectF o : all) {
            if (!o.contains(r.centerX(), r.centerY()) && !r.contains(o.centerX(), o.centerY())) continue;
            boolean circles = o.width() == o.height() && r.width() == r.height();
            if (circles && r.width() < o.width() && r.width() > o.width() * 0.8f) o.set(r);
            return;
        }
        all.add(r);
    }

    private void show(ArrayList<RectF> tiles) {
        if (view == null) {
            view = new Lights(s);
            WindowManager.LayoutParams p = new WindowManager.LayoutParams(-1, -1,
                    WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                            | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                    PixelFormat.TRANSLUCENT);
            p.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
            p.setFitInsetsTypes(0);
            try {
                s.getSystemService(WindowManager.class).addView(view, p);
            } catch (Throwable t) {
                view = null;
                DropService.lastError = "الهالة: " + t;
                return;
            }
            listen(true);
        }
        shown = tiles;
        view.set(tiles);
    }

    // تغيّر محتوى النوافذ حدث كثير جداً: نطلبه فقط والهالات ظاهرة
    private void listen(boolean on) {
        try {
            AccessibilityServiceInfo info = s.getServiceInfo();
            if (info == null) return;
            int types = on ? info.eventTypes | AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
                    : info.eventTypes & ~AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED;
            if (types == info.eventTypes) return;
            info.eventTypes = types;
            s.setServiceInfo(info);
        } catch (Throwable t) {
            DropService.lastError = "الهالة: " + t;
        }
    }

    private void hide() {
        if (view == null) return;
        try {
            s.getSystemService(WindowManager.class).removeViewImmediate(view);
        } catch (Throwable ignored) { }
        view = null;
        settled = false;
        listen(false);
    }

    private final class Lights extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final ArrayList<PathMeasure> paths = new ArrayList<PathMeasure>();
        private final Path part = new Path();
        private final float[] head = new float[2];
        private final int[] at = new int[2];
        private final long born = SystemClock.uptimeMillis();
        private boolean dark;

        Lights(Context c) {
            super(c);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.BUTT);
            p.setStrokeWidth(2 * d);
            glow.setShader(new RadialGradient(0, 0, 9 * d, new int[]{0xFFFFFFFF, 0x66FFFFFF, 0x00FFFFFF},
                    new float[]{0f, 0.35f, 1f}, Shader.TileMode.CLAMP));
        }

        void set(ArrayList<RectF> tiles) {
            paths.clear();
            for (RectF r : tiles) {
                Path path = new Path();
                float k = Math.min(r.width(), r.height()) / 2f;
                path.addRoundRect(r, k, k, Path.Direction.CW);
                paths.add(new PathMeasure(path, true));
            }
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            if (PanelRing.this.view != this) return; // أُخفيت: لا نحسب شيئاً
            getLocationOnScreen(at);
            c.translate(-at[0], -at[1]);
            long t = SystemClock.uptimeMillis() - born;
            float fade = Math.min(1f, t / 150f);
            for (int i = 0; i < paths.size(); i++) {
                PathMeasure m = paths.get(i);
                float len = m.getLength();
                float tail = Math.min(len * 0.28f, 110 * d);
                float front = ((t / 2600f + i * 0.37f) % 1f) * len;
                // الذيل: قطع تزداد سطوعاً حتى رأس الضوء
                for (int k = 0; k < 10; k++) {
                    float from = front - tail + tail * k / 10f, to = from + tail / 10f;
                    part.rewind();
                    if (from < 0 && to <= 0) {
                        m.getSegment(from + len, to + len, part, true);
                    } else if (from < 0) {
                        m.getSegment(from + len, len, part, true);
                        m.getSegment(0, to, part, true);
                    } else {
                        m.getSegment(from, to, part, true);
                    }
                    p.setColor(((int) (255 * fade * (k + 1) / 10f) << 24) | 0xFFFFFF);
                    c.drawPath(part, p);
                }
                m.getPosTan(front, head, null);
                glow.setAlpha((int) (255 * fade));
                c.save();
                c.translate(head[0], head[1]);
                c.drawCircle(0, 0, 9 * d, glow);
                c.restore();
            }
            if (isAttachedToWindow() && !dark) postInvalidateOnAnimation();
        }

        @Override
        public void onScreenStateChanged(int state) {
            super.onScreenStateChanged(state);
            dark = state == SCREEN_STATE_OFF;
            if (dark) main.post(new Runnable() {
                @Override
                public void run() {
                    PanelRing.this.stop();
                }
            });
        }
    }
}
