package com.qatra.app;

import android.accessibilityservice.AccessibilityService;
import android.app.KeyguardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.LinearGradient;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.media.AudioManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.Surface;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

// زر اللؤلؤة المجوفة في أقصى الأسفل، وعمود الاختصارات الزجاجي
final class CornerDock {
    private static final String[] LABELS = {"الكيبورد", "تقسيم", "ثنائي", "لقطة", "الإشعارات", "تشغيل", "قفل", "صوت"};
    // تقسيم وثنائي يعتمدان على حركات سامسونج
    private static final int[] ALL = Profile.samsung() ? new int[]{0, 1, 2, 3, 4, 5, 6} : new int[]{0, 3, 4, 5, 6};
    private int[] ITEMS = ALL;
    private static final int ORB = 46, MINI = 28, COL = 58, STEP = 50;

    private final AccessibilityService s;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final float d;
    private View orb, column;
    private final Splitter splitter;
    private String topApp = "";
    private int imeTop = 0;

    CornerDock(AccessibilityService service) {
        s = service;
        splitter = new Splitter(service);
        d = service.getResources().getDisplayMetrics().density;
    }

    private SharedPreferences prefs() {
        return s.getSharedPreferences("qatra", Context.MODE_PRIVATE);
    }

    private final Runnable update = new Runnable() {
        @Override
        public void run() {
            refresh();
        }
    };

    void changed() {
        main.removeCallbacks(update);
        main.postDelayed(update, 250);
    }

    // نقرأ التطبيق الظاهر ومكان الكيبورد، ثم نقرر هل يظهر الزر
    private void refresh() {
        try {
            int ime = 0;
            String app = null;
            for (AccessibilityWindowInfo w : s.getWindows()) {
                if (w.getType() == AccessibilityWindowInfo.TYPE_INPUT_METHOD) {
                    Rect r = new Rect();
                    w.getBoundsInScreen(r);
                    ime = r.top;
                } else if (w.getType() == AccessibilityWindowInfo.TYPE_APPLICATION && (w.isActive() || w.isFocused())) {
                    AccessibilityNodeInfo root = w.getRoot();
                    if (root != null && root.getPackageName() != null) app = root.getPackageName().toString();
                }
            }
            if (app != null) topApp = app;
            boolean moved = ime != imeTop;
            imeTop = ime;
            if (!allowed()) {
                remove();
                return;
            }
            if (moved) remove();
            if (orb == null) showOrb();
        } catch (Throwable t) {
            DropService.lastError = "الزر: " + t;
        }
    }

    private boolean allowed() {
        if (Store.paused(s) || !prefs().getBoolean("fx_corner", true)) return false;
        KeyguardManager keys = s.getSystemService(KeyguardManager.class);
        if (keys != null && keys.isKeyguardLocked()) return false;
        // الوضع الأفقي: غالباً لعبة أو فيديو
        if (s.getSystemService(WindowManager.class).getDefaultDisplay().getRotation() != Surface.ROTATION_0) return false;
        if (prefs().getString("corner_hidden", "|").contains("|" + topApp + "|")) return false;
        return !isGame(topApp);
    }

    boolean gameOnTop() {
        return topApp != null && isGame(topApp);
    }

    @SuppressWarnings("deprecation")
    private boolean isGame(String pkg) {
        try {
            ApplicationInfo a = s.getPackageManager().getApplicationInfo(pkg, 0);
            return a.category == ApplicationInfo.CATEGORY_GAME || (a.flags & ApplicationInfo.FLAG_IS_GAME) != 0;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    private boolean left() {
        return prefs().getBoolean("corner_left", false);
    }

    private int bottomGap() {
        WindowManager wm = s.getSystemService(WindowManager.class);
        int nav = wm.getMaximumWindowMetrics().getWindowInsets()
                .getInsetsIgnoringVisibility(WindowInsets.Type.navigationBars()).bottom;
        int screen = wm.getMaximumWindowMetrics().getBounds().height();
        int base = imeTop > 0 ? screen - imeTop : nav;
        return base + (int) (4 * d);
    }

    private WindowManager.LayoutParams params(int w, int h, int y) {
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(w, h,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.BOTTOM | (left() ? Gravity.LEFT : Gravity.RIGHT);
        p.x = (int) (4 * d);
        p.y = y;
        p.setFitInsetsTypes(0);
        return p;
    }

    // صغير في أقصى الزاوية وهو مغلق، وبحجمه العادي وهو مفتوح
    private WindowManager.LayoutParams orbParams(boolean open) {
        int size = (int) ((open ? ORB : MINI) * d);
        WindowManager.LayoutParams p = params(size, size, open ? bottomGap() : bottomGap() - (int) (4 * d));
        if (!open) p.x = 0;
        return p;
    }

    private void sizeOrb(boolean open) {
        if (orb == null) return;
        try {
            s.getSystemService(WindowManager.class).updateViewLayout(orb, orbParams(open));
        } catch (Exception ignored) { }
        orb.setAlpha(open ? 1f : 0.7f);
        orb.invalidate();
    }

    private void showOrb() {
        orb = new Orb(s);
        try {
            s.getSystemService(WindowManager.class).addView(orb, orbParams(false));
        } catch (Exception e) {
            orb = null;
            DropService.lastError = "الزر: " + e;
        }
    }

    private void toggleColumn() {
        if (column != null) {
            closeColumn();
            return;
        }
        column = new Column(s);
        // الميكروفون أسفل العمود ، أقرب ما يكون للإبهام
        if (s.getSharedPreferences("qatra", 0).getBoolean("va_dock", true)) {
            ITEMS = java.util.Arrays.copyOf(ALL, ALL.length + 1);
            ITEMS[ALL.length] = 7;
        } else ITEMS = ALL;
        int h = (int) ((ITEMS.length * STEP + 12) * d);
        try {
            s.getSystemService(WindowManager.class).addView(column,
                    params((int) (COL * d), h, bottomGap() + (int) ((ORB + 4) * d)));
        } catch (Exception e) {
            column = null;
            DropService.lastError = "العمود: " + e;
        }
        sizeOrb(column != null);
    }

    private void closeColumn() {
        drop(column);
        column = null;
        sizeOrb(false);
    }

    private void drop(View v) {
        if (v == null) return;
        try {
            s.getSystemService(WindowManager.class).removeView(v);
        } catch (Exception ignored) { }
    }

    void remove() {
        closeColumn();
        drop(orb);
        orb = null;
    }

    private void say(String text) {
        Toast.makeText(s, text, Toast.LENGTH_SHORT).show();
    }

    private void global(int action) {
        if (!s.performGlobalAction(action)) say("هاتفك لم يقبل هذا الأمر هنا");
    }

    private void run(int i) {
        closeColumn();
        try {
            if (i == 0) keyboard(true);
            else if (i == 1) {
                // ننتظر حتى يختفي العمود قبل الحركة
                main.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        splitter.split(topApp, null);
                    }
                }, 300);
            }
            else if (i == 2) pair();
            else if (i == 3) screenshot();
            else if (i == 4) global(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS);
            else if (i == 5) {
                AudioManager am = s.getSystemService(AudioManager.class);
                am.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE));
                am.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE));
            } else if (i == 7) { if (DropService.instance != null) DropService.instance.voiceStart(); }
            else global(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN);
        } catch (Throwable t) {
            DropService.lastError = "اختصار: " + t;
            say("تعذر تنفيذ الاختصار");
        }
    }

    // نخفي الزر حتى لا يظهر في الصورة
    private void screenshot() {
        drop(orb);
        orb = null;
        main.postDelayed(new Runnable() {
            @Override
            public void run() {
                global(AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT);
                main.postDelayed(update, 1200);
            }
        }, 350);
    }

    private void pair() {
        final Intent a = launch("pair_a"), b = launch("pair_b");
        if (a == null || b == null) {
            say("اختر التطبيقين أولاً");
            Intent set = new Intent(s, CornerActivity.class);
            set.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            s.startActivity(set);
            return;
        }
        s.startActivity(a);
        main.postDelayed(new Runnable() {
            @Override
            public void run() {
                splitter.split(prefs().getString("pair_a", ""), prefs().getString("pair_b", ""));
            }
        }, 1200);
    }

    private Intent launch(String key) {
        String pkg = prefs().getString(key, "");
        if (pkg.isEmpty()) return null;
        Intent i = s.getPackageManager().getLaunchIntentForPackage(pkg);
        if (i != null) i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return i;
    }

    // ===== الكيبورد: نضغط على خانة الكتابة =====
    private void keyboard(boolean mayOpenComments) {
        AccessibilityNodeInfo root = s.getRootInActiveWindow();
        if (root == null) {
            say("لم أجد خانة كتابة");
            return;
        }
        AccessibilityNodeInfo field = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
        if (field == null || !field.isEditable()) {
            List<AccessibilityNodeInfo> all = new ArrayList<>();
            walk(root, all, 0);
            field = null;
            int best = -1;
            for (AccessibilityNodeInfo n : all) {
                if (!n.isEditable() || !n.isVisibleToUser()) continue;
                Rect r = new Rect();
                n.getBoundsInScreen(r);
                if (r.bottom > best) {
                    best = r.bottom;
                    field = n;
                }
            }
            if (field == null) {
                if (mayOpenComments && openComments(all)) {
                    main.postDelayed(new Runnable() {
                        @Override
                        public void run() {
                            keyboard(false);
                        }
                    }, 900);
                } else {
                    say("لم أجد خانة كتابة في هذه الشاشة");
                }
                return;
            }
        }
        field.performAction(AccessibilityNodeInfo.ACTION_FOCUS, (Bundle) null);
        field.performAction(AccessibilityNodeInfo.ACTION_CLICK);
    }

    private void walk(AccessibilityNodeInfo n, List<AccessibilityNodeInfo> out, int depth) {
        if (n == null || depth > 40 || out.size() > 1500) return;
        out.add(n);
        for (int i = 0; i < n.getChildCount(); i++) walk(n.getChild(i), out, depth + 1);
    }

    private boolean openComments(List<AccessibilityNodeInfo> all) {
        String[] words = {"أضف تعليق", "إضافة تعليق", "اكتب تعليق", "add a comment", "write a comment",
                "ajouter un commentaire", "écrivez un commentaire", "تعليق", "comment"};
        for (String word : words) {
            for (AccessibilityNodeInfo n : all) {
                if (!n.isVisibleToUser()) continue;
                String text = (n.getText() + " " + n.getContentDescription()).toLowerCase(java.util.Locale.ROOT);
                if (!text.contains(word)) continue;
                AccessibilityNodeInfo c = n;
                for (int up = 0; up < 4 && c != null; up++, c = c.getParent()) {
                    if (c.isClickable()) return c.performAction(AccessibilityNodeInfo.ACTION_CLICK);
                }
            }
        }
        return false;
    }

    // ===== الزر: حلقة لؤلؤية متدرجة =====
    private final class Orb extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float downX, downY;
        private final Runnable fade = new Runnable() {
            @Override
            public void run() {
                if (column == null) setAlpha(0.45f);
            }
        };
        private boolean held;
        private final Runnable hold = new Runnable() {
            @Override
            public void run() {
                held = true;
                closeColumn();
                if (prefs().getBoolean("va_orb", false)) {
                    if (DropService.instance != null) DropService.instance.voiceStart();
                    return;
                }
                Intent set = new Intent(s, CornerActivity.class);
                set.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                s.startActivity(set);
            }
        };

        // الحلقة المجوفة: ظل ، جسم زجاجي بسماكة ، حافتان رفيعتان ولمعتان منحنيتان. التدرجات تُبنى مرة واحدة
        private final Paint shadow = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint body = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF arc = new RectF();

        Orb(Context c) {
            super(c);
            float r = 15 * d;
            shadow.setShader(new RadialGradient(0, 0, 23 * d,
                    new int[]{0x00000000, 0x00000000, 0x70000000, 0x00000000},
                    new float[]{0f, 0.45f, 0.72f, 1f}, Shader.TileMode.CLAMP));
            body.setStyle(Paint.Style.STROKE);
            body.setStrokeWidth(7 * d);
            body.setShader(new LinearGradient(-r, -r, r, r,
                    new int[]{0xF2C9DAF5, 0xF22E5396, 0xF20D1A3A, 0xF25B7DB8},
                    new float[]{0f, 0.35f, 0.72f, 1f}, Shader.TileMode.CLAMP));
            postDelayed(fade, 3000);
        }

        @Override
        protected void onDraw(Canvas c) {
            float r = 15 * d;
            c.translate(getWidth() / 2f, getHeight() / 2f);
            float scale = getWidth() / (ORB * d);
            c.scale(scale, scale);
            c.drawCircle(0, 0, 23 * d, shadow);
            c.drawCircle(0, 0, r, body);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeWidth(d);
            p.setColor(0x80D6E6FF);
            c.drawCircle(0, 0, r + 3.5f * d, p);
            p.setColor(0x4DD6E6FF);
            c.drawCircle(0, 0, r - 3.5f * d, p);
            p.setStrokeWidth(2 * d);
            p.setColor(0xE6FFFFFF);
            arc.set(-r - 1.5f * d, -r - 1.5f * d, r + 1.5f * d, r + 1.5f * d);
            c.drawArc(arc, 195, 68, false, p);
            p.setColor(0x80BFD8FF);
            arc.set(-r + 1.5f * d, -r + 1.5f * d, r - 1.5f * d, r - 1.5f * d);
            c.drawArc(arc, 25, 55, false, p);
            if (column != null) {
                float k = 4 * d;
                p.setStrokeWidth(1.5f * d);
                p.setColor(0xF2FFFFFF);
                c.drawLine(-k, -k, k, k, p);
                c.drawLine(k, -k, -k, k, p);
            }
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            int a = e.getActionMasked();
            if (a == MotionEvent.ACTION_OUTSIDE) return true;
            if (a == MotionEvent.ACTION_DOWN) {
                removeCallbacks(fade);
                setAlpha(1f);
                downX = e.getRawX();
                downY = e.getRawY();
                held = false;
                postDelayed(hold, 600);
            } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                removeCallbacks(hold);
                postDelayed(fade, 3000);
                float dx = e.getRawX() - downX;
                if (held) return true;
                // سحب أفقي طويل ينقل الزر إلى الجهة الأخرى
                if (Math.abs(dx) > 60 * d) {
                    prefs().edit().putBoolean("corner_left", dx < 0).apply();
                    CornerDock.this.remove();
                    changed();
                } else if (a == MotionEvent.ACTION_UP) {
                    toggleColumn();
                }
            } else if (a == MotionEvent.ACTION_MOVE
                    && Math.hypot(e.getRawX() - downX, e.getRawY() - downY) > 12 * d) {
                removeCallbacks(hold);
            }
            return true;
        }

        @Override
        protected void onDetachedFromWindow() {
            removeCallbacks(hold);
            removeCallbacks(fade);
            super.onDetachedFromWindow();
        }
    }

    // ===== العمود الزجاجي =====
    private final class Column extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final LiquidGlass.Lens glass = new LiquidGlass.Lens(s);
        private final Paint shade = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private final Path path = new Path();

        Column(Context c) {
            super(c);
            shade.setColor(0x33000000);
            shade.setShadowLayer(3 * d, 0, d, 0x99000000);
        }

        @Override
        protected void onDraw(Canvas c) {
            float w = getWidth(), in = 2 * d;
            rect.set(in, in, w - in, getHeight() - in - d);
            c.drawRoundRect(rect, 29 * d, 29 * d, shade);
            glass.draw(c, rect.left, rect.top, rect.right, rect.bottom, 29 * d, LiquidGlass.COLUMN);
            for (int k = 0; k < ITEMS.length; k++) {
                int i = ITEMS[k];
                float cy = (6 + k * STEP + 19) * d;
                c.save();
                c.translate(w / 2f, cy);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(2 * d);
                p.setStrokeCap(Paint.Cap.ROUND);
                p.setStrokeJoin(Paint.Join.ROUND);
                p.setColor(0xFFDCEBFF);
                icon(c, i);
                p.setStyle(Paint.Style.FILL);
                p.setColor(0xFFFFFFFF);
                p.setTextSize(9 * d);
                p.setTextAlign(Paint.Align.CENTER);
                c.drawText(LABELS[i], 0, 24 * d, p);
                c.restore();
            }
        }

        private void line(Canvas c, float x1, float y1, float x2, float y2) {
            c.drawLine(x1 * d, y1 * d, x2 * d, y2 * d, p);
        }

        private void box(Canvas c, float l, float t, float r, float b) {
            rect.set(l * d, t * d, r * d, b * d);
            c.drawRoundRect(rect, 2 * d, 2 * d, p);
        }

        private void icon(Canvas c, int i) {
            path.rewind();
            if (i == 0) {
                box(c, -11, -7, 11, 7);
                for (int x = -6; x <= 6; x += 4) line(c, x, -3, x, -3);
                line(c, -5, 3, 5, 3);
            } else if (i == 1) {
                box(c, -8, -11, 8, -1.5f);
                box(c, -8, 1.5f, 8, 11);
            } else if (i == 2) {
                box(c, -10, -9, -1.5f, 9);
                box(c, 1.5f, -9, 10, 9);
            } else if (i == 3) {
                line(c, -10, -4, -10, -9);
                line(c, -10, -9, -5, -9);
                line(c, 10, -4, 10, -9);
                line(c, 10, -9, 5, -9);
                line(c, -10, 4, -10, 9);
                line(c, -10, 9, -5, 9);
                line(c, 10, 4, 10, 9);
                line(c, 10, 9, 5, 9);
                c.drawCircle(0, 0, 3 * d, p);
            } else if (i == 4) {
                path.moveTo(-9 * d, 6 * d);
                path.quadTo(-6 * d, 4 * d, -6 * d, -2 * d);
                path.cubicTo(-6 * d, -11 * d, 6 * d, -11 * d, 6 * d, -2 * d);
                path.quadTo(6 * d, 4 * d, 9 * d, 6 * d);
                path.close();
                c.drawPath(path, p);
                line(c, -2, 10, 2, 10);
            } else if (i == 5) {
                path.moveTo(-9 * d, -8 * d);
                path.lineTo(2 * d, 0);
                path.lineTo(-9 * d, 8 * d);
                path.close();
                c.drawPath(path, p);
                line(c, 6, -7, 6, 7);
                line(c, 10, -7, 10, 7);
            } else if (i == 7) {
                rect.set(-4 * d, -11 * d, 4 * d, 3 * d);
                c.drawRoundRect(rect, 4 * d, 4 * d, p);
                c.drawArc(new RectF(-8 * d, -8 * d, 8 * d, 7 * d), 20, 140, false, p);
                line(c, 0, 7, 0, 11);
            } else {
                box(c, -8, -1, 8, 10);
                c.drawArc(new RectF(-5 * d, -10 * d, 5 * d, 2 * d), 180, 180, false, p);
            }
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            if (e.getActionMasked() == MotionEvent.ACTION_OUTSIDE) {
                float x = e.getRawX(), y = e.getRawY();
                // اللمس على الزر نفسه يتولاه الزر
                if (orb != null && (x != 0 || y != 0)) {
                    int[] at = new int[2];
                    orb.getLocationOnScreen(at);
                    if (x >= at[0] && x <= at[0] + orb.getWidth() && y >= at[1] && y <= at[1] + orb.getHeight()) return true;
                }
                post(new Runnable() {
                    @Override
                    public void run() {
                        closeColumn();
                    }
                });
            } else if (e.getActionMasked() == MotionEvent.ACTION_UP) {
                int i = (int) ((e.getY() / d - 6) / STEP);
                if (i >= 0 && i < ITEMS.length) CornerDock.this.run(ITEMS[i]);
            }
            return true;
        }
    }
}
