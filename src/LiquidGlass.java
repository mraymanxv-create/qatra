package com.qatra.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.RuntimeShader;
import android.graphics.drawable.Drawable;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.OvershootInterpolator;

// الزجاج السائل الأزرق الغامق: عدسة ترسمها AGSL، مشتركة بين الأزرار والخيارات والمفاتيح وزر الاختصارات
final class LiquidGlass {
    static final int NORMAL = 0x52233F75, STRONG = 0xC02C62C9, TRACK = 0x66101D40,
            LENS = 0xD02F66D0, COLUMN = 0xEA0E1832;

    // حافة لامعة حسب اتجاه الضوء ، انحناء مضيء قرب الأطراف ، ولمعة خفيفة من الأعلى
    private static final String AGSL =
            "uniform float2 origin;\n"
            + "uniform float2 size;\n"
            + "uniform float radius;\n"
            + "uniform float px;\n"
            + "uniform float2 light;\n"
            + "layout(color) uniform half4 tint;\n"
            + "half4 main(float2 xy) {\n"
            + "  float2 hs = size * 0.5;\n"
            + "  float2 p = xy - origin - hs;\n"
            + "  float r = min(radius, min(hs.x, hs.y));\n"
            + "  float2 q = abs(p) - hs + r;\n"
            + "  float2 m = max(q, float2(0.0));\n"
            + "  float d = length(m) + min(max(q.x, q.y), 0.0) - r;\n"
            + "  float a = clamp(0.5 - d, 0.0, 1.0);\n"
            + "  if (a <= 0.0) { return half4(0.0); }\n"
            + "  float2 n = float2(0.0, 1.0);\n"
            + "  if (length(m) > 0.0) { n = normalize(m); } else if (q.x > q.y) { n = float2(1.0, 0.0); }\n"
            + "  n *= sign(p);\n"
            + "  float facing = dot(n, normalize(light));\n"
            + "  float bevel = max(px * 4.0, r * 0.55);\n"
            + "  float e = clamp(1.0 + d / bevel, 0.0, 1.0);\n"
            + "  float rim = exp(-abs(d + 1.0 * px) / (0.9 * px));\n"
            + "  float f = max(facing, 0.0);\n"
            + "  float back = max(-facing, 0.0);\n"
            + "  float spec = rim * (0.14 + 0.75 * f * f + 0.40 * back * back * back);\n"
            + "  float sheen = (1.0 - clamp((p.y + hs.y) / (hs.y * 1.1), 0.0, 1.0)) * 0.10;\n"
            + "  float glow = clamp(spec + sheen + e * e * e * 0.16, 0.0, 1.0);\n"
            + "  float3 ice = float3(0.80, 0.89, 1.0);\n"
            + "  float3 col = tint.rgb * tint.a * (1.0 - glow) + ice * glow;\n"
            + "  float al = glow + tint.a * (1.0 - glow);\n"
            + "  return half4(half3(col * a), al * a);\n"
            + "}\n";

    static final class Lens {
        private RuntimeShader shader;
        private final Paint glass = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint flat = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF box = new RectF();
        private final float d;

        Lens(Context c) {
            d = c.getResources().getDisplayMetrics().density;
            try {
                shader = new RuntimeShader(AGSL);
                glass.setShader(shader);
            } catch (Throwable t) {
                // إن رفض الهاتف البرنامج نرسم زجاجاً مسطحاً بدل أن يتوقف التطبيق
                shader = null;
                DropService.lastError = "الزجاج: " + t;
            }
        }

        void draw(Canvas c, float l, float t, float r, float b, float radius, int tint) {
            box.set(l, t, r, b);
            if (shader == null || !c.isHardwareAccelerated()) {
                flat.setStyle(Paint.Style.FILL);
                flat.setColor(tint);
                c.drawRoundRect(box, radius, radius, flat);
                flat.setStyle(Paint.Style.STROKE);
                flat.setStrokeWidth(d);
                flat.setColor(0x55CFE0FF);
                c.drawRoundRect(box, radius, radius, flat);
                return;
            }
            shader.setFloatUniform("origin", l, t);
            shader.setFloatUniform("size", r - l, b - t);
            shader.setFloatUniform("radius", radius);
            shader.setFloatUniform("px", d);
            shader.setFloatUniform("light", -0.45f + Tilt.x, -0.9f + Tilt.y);
            shader.setColorUniform("tint", tint);
            c.drawRect(box, glass);
        }
    }

    // خلفية الأزرار
    static final class Backing extends Drawable {
        private final Lens lens;
        private final int tint;
        private final float radius;

        Backing(Context c, int tint, int radiusDp) {
            lens = new Lens(c);
            this.tint = tint;
            radius = radiusDp * c.getResources().getDisplayMetrics().density;
        }

        @Override
        public void draw(Canvas c) {
            lens.draw(c, getBounds().left, getBounds().top, getBounds().right, getBounds().bottom, radius, tint);
        }

        @Override
        public void setAlpha(int alpha) { }

        @Override
        public void setColorFilter(ColorFilter f) { }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }

    // انضغاط عند اللمس ثم ارتداد ناعم
    static void press(View view) {
        view.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent e) {
                int a = e.getActionMasked();
                if (a == MotionEvent.ACTION_DOWN) {
                    v.animate().scaleX(1.03f).scaleY(0.93f).setInterpolator(null).setDuration(90).start();
                } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                    v.animate().scaleX(1f).scaleY(1f).setInterpolator(new OvershootInterpolator(4f))
                            .setDuration(320).start();
                }
                return false;
            }
        });
    }

    // نابض بسيط: {الموضع، السرعة} نحو الهدف. يعيد true ما دام يتحرك
    static boolean spring(float[] s, float goal, float seconds) {
        float left = Math.min(seconds, 0.05f);
        while (left > 0) {
            float h = Math.min(left, 0.008f);
            s[1] += ((goal - s[0]) * 320f - s[1] * 23f) * h;
            s[0] += s[1] * h;
            left -= h;
        }
        if (Math.abs(goal - s[0]) < 0.002f && Math.abs(s[1]) < 0.02f) {
            s[0] = goal;
            s[1] = 0;
            return false;
        }
        return true;
    }
}
