package com.qatra.app;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

// صفحة الحركات: نمط للفتح ونمط للإغلاق مع معاينة حية لكل واحد
public class MotionActivity extends Activity {
    private SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        prefs = getSharedPreferences("qatra", MODE_PRIVATE);
        build();
    }

    private void build() {
        LinearLayout box = Ui.column(this);
        TextView title = Ui.text(this, "الحركات", 32, Color.WHITE, true);
        title.setGravity(Gravity.CENTER);
        box.addView(title, Ui.lp(this, 0));
        final boolean on = prefs.getBoolean("fx_motion", true);
        box.addView(Ui.button(this, on ? "مفعّلة • اضغط للإيقاف" : "متوقفة • اضغط للتشغيل", on, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                prefs.edit().putBoolean("fx_motion", !on).apply();
                build();
            }
        }), Ui.lp(this, 14));
        section(box, "عند الفتح", "mo_open", true, 0);
        section(box, "عند الإغلاق", "mo_close", false, 1);
        box.addView(Ui.text(this, "السرعة", 20, Color.WHITE, true), Ui.lp(this, 24));
        box.addView(Ui.chips(this, new String[]{"سريعة", "عادية", "سينمائية"}, prefs.getInt("mo_speed", 1), new Ui.Choose() {
            @Override
            public void on(int i) {
                prefs.edit().putInt("mo_speed", i).apply();
            }
        }), Ui.lp(this, 10));
        setContentView(Ui.page(this, box));
    }

    private void section(LinearLayout box, String name, final String key, final boolean open, int def) {
        box.addView(Ui.text(this, name, 20, Color.WHITE, true), Ui.lp(this, 24));
        LinearLayout row = new LinearLayout(this);
        row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        int chosen = prefs.getInt(key, def);
        for (int i = 0; i < MotionArt.NAMES.length; i++) {
            final int k = i;
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 10));
            card.setBackground(Ui.glass(this, i == chosen ? 0x668A5BFF : 0x1FFFFFFF, i == chosen ? 0xFFB9A2FF : 0x44FFFFFF, 24));
            card.addView(new Preview(this, k, open), new LinearLayout.LayoutParams(-1, Ui.dp(this, 210)));
            TextView t = Ui.text(this, (i == chosen ? "✓ " : "") + MotionArt.NAMES[i], 14, Color.WHITE, i == chosen);
            t.setGravity(Gravity.CENTER);
            card.addView(t, Ui.lp(this, 8));
            card.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    prefs.edit().putInt(key, k).apply();
                    DropService sv = DropService.instance;
                    if (sv == null) Toast.makeText(MotionActivity.this, "فعّل خدمة FLUX من إعدادات إمكانية الوصول", Toast.LENGTH_LONG).show();
                    else sv.previewMotion(open);
                    build();
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
            lp.setMargins(Ui.dp(this, 4), 0, Ui.dp(this, 4), 0);
            row.addView(card, lp);
        }
        box.addView(row, Ui.lp(this, 10));
    }

    // هاتف صغير يعيد الحركة باستمرار
    private static final class Preview extends View {
        private final MotionArt art = new MotionArt();
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path clip = new Path();
        private final int style;
        private final boolean open;

        Preview(Context c, int style, boolean open) {
            super(c);
            this.style = style;
            this.open = open;
        }

        @Override
        protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            float u = w / 400f;
            clip.reset();
            clip.addRoundRect(0, 0, w, h, 40 * u, 40 * u, Path.Direction.CW);
            c.save();
            c.clipPath(clip);
            long now = SystemClock.uptimeMillis() % 1700;
            float t = Math.min(1f, now / 900f);
            boolean app = open == (t > 0.45f);
            p.setColor(app ? 0xFFF1EEFF : 0xFF1B1540);
            c.drawRect(0, 0, w, h, p);
            for (int i = 0; i < 6; i++) {
                if (app) {
                    p.setColor(0xFFD6D0F0);
                    c.drawRoundRect(w * 0.1f, h * (0.14f + i * 0.13f), w * 0.9f, h * (0.22f + i * 0.13f), 20 * u, 20 * u, p);
                } else {
                    p.setColor(i == 4 ? 0xFF25D366 : (i % 2 == 0 ? 0xFF5CF2FF : 0xFFFF6FC0));
                    float x = w * (0.2f + (i % 3) * 0.3f), y = h * (0.62f + (i / 3) * 0.18f);
                    c.drawRoundRect(x - 40 * u, y - 40 * u, x + 40 * u, y + 40 * u, 24 * u, 24 * u, p);
                }
            }
            if (t < 1) art.draw(c, w, h, open ? w * 0.5f : w * 0.5f, open ? h * 0.8f : h * 0.04f, t, open, style, 0xFF25B89A, u * 1.6f);
            p.setColor(0xFF000000);
            c.drawCircle(w / 2f, h * 0.04f, 9 * u, p);
            c.restore();
            postInvalidateOnAnimation();
        }
    }
}
