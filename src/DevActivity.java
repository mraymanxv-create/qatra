package com.qatra.app;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Insets;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

public class DevActivity extends Activity {
    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        getWindow().setDecorFitsSystemWindows(false);
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarColor(Color.TRANSPARENT);

        FrameLayout root = new FrameLayout(this);
        root.setBackground(new BgDrawable());

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setPadding(dp(36), dp(36), dp(36), dp(36));
        card.setBackground(new CardDrawable(dp(28), dp(1.2f)));

        EmblemView emblem = new EmblemView(this);
        LinearLayout.LayoutParams emblemLp = new LinearLayout.LayoutParams(dp(68), dp(68));
        card.addView(emblem, emblemLp);

        TextView role = new TextView(this);
        role.setText("المطوّر");
        role.setTextColor(0xFF64D2FF);
        role.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        role.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams roleLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        roleLp.topMargin = dp(20);
        card.addView(role, roleLp);

        TextView name = new TextView(this);
        name.setText("أيمن عيمر");
        name.setTextColor(0xFFFFFFFF);
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 30);
        name.setTypeface(Typeface.DEFAULT_BOLD);
        name.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams nameLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        nameLp.topMargin = dp(8);
        card.addView(name, nameLp);

        TextView brand = new TextView(this);
        brand.setText("FLUX");
        brand.setTextColor(0x99FFFFFF);
        brand.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        brand.setLetterSpacing(0.32f);
        brand.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams brandLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        brandLp.topMargin = dp(18);
        card.addView(brand, brandLp);

        FrameLayout.LayoutParams cardLp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT);
        cardLp.gravity = Gravity.CENTER;
        cardLp.leftMargin = dp(28);
        cardLp.rightMargin = dp(28);
        tools(card);
        android.widget.ScrollView scroll = new android.widget.ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        FrameLayout holder = new FrameLayout(this);
        holder.addView(card, cardLp);
        scroll.addView(holder);
        FrameLayout.LayoutParams scrollLp = new FrameLayout.LayoutParams(-1, -1);
        scrollLp.topMargin = dp(84);
        scrollLp.bottomMargin = dp(32);
        root.addView(scroll, scrollLp);

        final CloseBtn closeBtn = new CloseBtn(this);
        FrameLayout.LayoutParams closeLp = new FrameLayout.LayoutParams(dp(44), dp(44));
        closeLp.gravity = Gravity.TOP | Gravity.RIGHT;
        closeLp.topMargin = dp(16);
        closeLp.rightMargin = dp(16);
        root.addView(closeBtn, closeLp);

        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override
            public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                Insets bars = insets.getInsets(
                        WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) closeBtn.getLayoutParams();
                params.topMargin = bars.top + dp(14);
                params.rightMargin = bars.right + dp(16);
                closeBtn.setLayoutParams(params);
                return insets;
            }
        });

        closeBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        setContentView(root);
    }

    private TextView info;
    private String tilt = "";

    // أدوات التشخيص: لا يصل إليها إلا من يعرف رمز المطور
    private void tools(LinearLayout card) {
        info = Ui.text(this, "", 12, 0xCCFFFFFF, false);
        info.setTextIsSelectable(true);
        card.addView(info, Ui.lp(this, 18));
        show();
        card.addView(Design.pill(this, "قراءة مستشعر الميلان", new Runnable() {
            @Override
            public void run() {
                readTilt();
            }
        }), Ui.lp(this, 10));
        card.addView(Design.pill(this, "نسخ تقرير اللوحة", new Runnable() {
            @Override
            public void run() {
                copy(Store.sp(DevActivity.this).getString("ring_debug", ""), "اسحب اللوحة السريعة كاملة أولاً");
            }
        }), Ui.lp(this, 8));
        card.addView(Design.pill(this, "نسخ تقرير المنبثقات", new Runnable() {
            @Override
            public void run() {
                copy(Store.sp(DevActivity.this).getString("popup_debug", ""), "لا يوجد تقرير منبثقات");
            }
        }), Ui.lp(this, 8));
    }

    private void show() {
        String error = DropService.lastError.isEmpty() ? "لا يوجد" : DropService.lastError;
        String skip = Motion.lastSkip.isEmpty() ? "لا يوجد" : Motion.lastSkip;
        info.setText("آخر خطأ: " + error + "\nآخر حركة لم تُشغَّل: " + skip + tilt);
    }

    private void readTilt() {
        Tilt.start(this);
        info.postDelayed(new Runnable() {
            @Override
            public void run() {
                for (int i = 0; i < 40; i++) Tilt.smooth();
                tilt = "\nالميلان: " + Tilt.kind + " · قراءات: " + Tilt.events
                        + " · x=" + Math.round(Tilt.x * 100) + " y=" + Math.round(Tilt.y * 100);
                Tilt.stop();
                show();
            }
        }, 700);
    }

    private void copy(String text, String empty) {
        if (text.isEmpty()) {
            android.widget.Toast.makeText(this, empty, android.widget.Toast.LENGTH_LONG).show();
            return;
        }
        getSystemService(android.content.ClipboardManager.class)
                .setPrimaryClip(android.content.ClipData.newPlainText("FLUX", text));
        android.widget.Toast.makeText(this, "نُسخ", android.widget.Toast.LENGTH_SHORT).show();
    }

    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private static final class BgDrawable extends Drawable {
        private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint glow1 = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint glow2 = new Paint(Paint.ANTI_ALIAS_FLAG);

        @Override
        protected void onBoundsChange(Rect b) {
            super.onBoundsChange(b);
            int w = b.width();
            int h = b.height();
            bgPaint.setShader(new LinearGradient(
                    0, 0, w, h,
                    0xFF060913, 0xFF0D1B30,
                    Shader.TileMode.CLAMP));
            float r1 = Math.max(w, h) * 0.45f;
            glow1.setShader(new RadialGradient(
                    w * 0.2f, h * 0.25f, r1,
                    0x3064D2FF, 0x0064D2FF,
                    Shader.TileMode.CLAMP));
            float r2 = Math.max(w, h) * 0.40f;
            glow2.setShader(new RadialGradient(
                    w * 0.85f, h * 0.78f, r2,
                    0x1EFFFFFF, 0x00FFFFFF,
                    Shader.TileMode.CLAMP));
        }

        @Override
        public void draw(Canvas c) {
            Rect b = getBounds();
            c.drawRect(b, bgPaint);
            c.drawRect(b, glow1);
            c.drawRect(b, glow2);
        }

        @Override public void setAlpha(int alpha) {}
        @Override public void setColorFilter(ColorFilter colorFilter) {}
        @Override public int getOpacity() { return PixelFormat.OPAQUE; }
    }

    private static final class CardDrawable extends Drawable {
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private final float radius;
        private final float stroke;

        CardDrawable(float radius, float stroke) {
            this.radius = radius;
            this.stroke = stroke;
            fillPaint.setStyle(Paint.Style.FILL);
            fillPaint.setColor(0x18FFFFFF);
            borderPaint.setStyle(Paint.Style.STROKE);
            borderPaint.setStrokeWidth(stroke);
        }

        @Override
        protected void onBoundsChange(Rect b) {
            super.onBoundsChange(b);
            float pad = stroke / 2f;
            rect.set(b.left + pad, b.top + pad, b.right - pad, b.bottom - pad);
            borderPaint.setShader(new LinearGradient(
                    b.left, b.top, b.right, b.bottom,
                    0x77FFFFFF, 0x3364D2FF,
                    Shader.TileMode.CLAMP));
        }

        @Override
        public void draw(Canvas c) {
            c.drawRoundRect(rect, radius, radius, fillPaint);
            c.drawRoundRect(rect, radius, radius, borderPaint);
        }

        @Override public void setAlpha(int alpha) {}
        @Override public void setColorFilter(ColorFilter colorFilter) {}
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    private static final class EmblemView extends View {
        private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint accentPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final float d;

        EmblemView(Context ctx) {
            super(ctx);
            d = ctx.getResources().getDisplayMetrics().density;

            bgPaint.setStyle(Paint.Style.FILL);
            bgPaint.setColor(0x1E64D2FF);

            borderPaint.setStyle(Paint.Style.STROKE);
            borderPaint.setStrokeWidth(1.4f * d);

            strokePaint.setStyle(Paint.Style.STROKE);
            strokePaint.setColor(0xFFFFFFFF);
            strokePaint.setStrokeWidth(2.6f * d);
            strokePaint.setStrokeCap(Paint.Cap.ROUND);
            strokePaint.setStrokeJoin(Paint.Join.ROUND);

            accentPaint.setStyle(Paint.Style.STROKE);
            accentPaint.setColor(0xFF64D2FF);
            accentPaint.setStrokeWidth(2.6f * d);
            accentPaint.setStrokeCap(Paint.Cap.ROUND);
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            borderPaint.setShader(new LinearGradient(
                    0, 0, w, h,
                    0x88FFFFFF, 0x5564D2FF,
                    Shader.TileMode.CLAMP));
        }

        @Override
        protected void onDraw(Canvas c) {
            float cx = getWidth() / 2f;
            float cy = getHeight() / 2f;
            float r = Math.min(cx, cy) - 1.4f * d;

            c.drawCircle(cx, cy, r, bgPaint);
            c.drawCircle(cx, cy, r, borderPaint);

            path.reset();
            path.moveTo(cx - 8f * d, cy - 7f * d);
            path.lineTo(cx - 16f * d, cy);
            path.lineTo(cx - 8f * d, cy + 7f * d);
            path.moveTo(cx + 8f * d, cy - 7f * d);
            path.lineTo(cx + 16f * d, cy);
            path.lineTo(cx + 8f * d, cy + 7f * d);
            c.drawPath(path, strokePaint);

            c.drawLine(cx + 3f * d, cy - 9f * d, cx - 3f * d, cy + 9f * d, accentPaint);
        }
    }

    private static final class CloseBtn extends View {
        private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint xPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private final float d;

        CloseBtn(Context ctx) {
            super(ctx);
            d = ctx.getResources().getDisplayMetrics().density;

            bgPaint.setStyle(Paint.Style.FILL);
            bgPaint.setColor(0x22FFFFFF);

            borderPaint.setStyle(Paint.Style.STROKE);
            borderPaint.setStrokeWidth(1.2f * d);

            xPaint.setStyle(Paint.Style.STROKE);
            xPaint.setColor(0xFFFFFFFF);
            xPaint.setStrokeWidth(2f * d);
            xPaint.setStrokeCap(Paint.Cap.ROUND);
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            float pad = 1.2f * d;
            rect.set(pad, pad, w - pad, h - pad);
            borderPaint.setShader(new LinearGradient(
                    0, 0, w, h,
                    0x77FFFFFF, 0x4464D2FF,
                    Shader.TileMode.CLAMP));
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            int action = e.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                animate().scaleX(0.90f).scaleY(0.90f).setDuration(90).start();
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                animate().scaleX(1f).scaleY(1f).setDuration(120).start();
            }
            return super.onTouchEvent(e);
        }

        @Override
        protected void onDraw(Canvas c) {
            float r = 14f * d;
            c.drawRoundRect(rect, r, r, bgPaint);
            c.drawRoundRect(rect, r, r, borderPaint);

            float cx = getWidth() / 2f;
            float cy = getHeight() / 2f;
            float s = 6f * d;
            c.drawLine(cx - s, cy - s, cx + s, cy + s, xPaint);
            c.drawLine(cx + s, cy - s, cx - s, cy + s, xPaint);
        }
    }
}
