package com.qatra.app;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

// صفحة الحركات: معاينة حية للجاذبية الهادئة
public class MotionActivity extends Activity {
    private SharedPreferences prefs;
    private TextView diag;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        prefs = getSharedPreferences("qatra", MODE_PRIVATE);
        build();
    }

    @Override
    protected void onResume() {
        super.onResume();
        showSkip();
    }

    private void showSkip() {
        if (diag == null) return;
        diag.setText(Motion.lastSkip.isEmpty() ? "" : "للتشخيص، آخر حركة لم تُشغَّل:\n" + Motion.lastSkip);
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
        final Preview view = new Preview(this);
        box.addView(view, new LinearLayout.LayoutParams(-1, Ui.dp(this, 400)));
        LinearLayout row = new LinearLayout(this);
        row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        for (int i = 0; i < 2; i++) {
            final boolean open = i == 0;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
            lp.setMargins(Ui.dp(this, 4), 0, Ui.dp(this, 4), 0);
            row.addView(Ui.button(this, open ? "جرّب الفتح" : "جرّب الإغلاق", false, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    DropService sv = DropService.instance;
                    if (sv == null) Toast.makeText(MotionActivity.this, "فعّل خدمة FLUX من إعدادات إمكانية الوصول", Toast.LENGTH_LONG).show();
                    else sv.previewMotion(open);
                }
            }), lp);
        }
        box.addView(row, Ui.lp(this, 12));
        box.addView(Ui.text(this, "السرعة", 20, Color.WHITE, true), Ui.lp(this, 24));
        box.addView(Ui.chips(this, new String[]{"سريعة", "عادية", "سينمائية"}, prefs.getInt("mo_speed", 1), new Ui.Choose() {
            @Override
            public void on(int i) {
                prefs.edit().putInt("mo_speed", i).apply();
            }
        }), Ui.lp(this, 10));
        diag = Ui.text(this, "", 12, 0x99FFFFFF, false);
        box.addView(diag, Ui.lp(this, 20));
        showSkip();
        setContentView(Ui.page(this, box));
    }

    // هاتف صغير يعيد الفتح ثم الإغلاق
    private static final class Preview extends View {
        private final MotionArt art = new MotionArt();
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path clip = new Path();
        private final MotionIcons icons;
        private List<MotionArt.Item> items;

        Preview(Context c) {
            super(c);
            icons = new MotionIcons(c);
        }

        @Override
        protected void onDraw(Canvas c) {
            float h = getHeight(), w = h * 0.5f;
            if (items == null) items = icons.demo(w, h, w * 0.16f);
            if (items.size() < 10) return;
            c.save();
            c.translate((getWidth() - w) / 2f, 0);
            clip.reset();
            clip.addRoundRect(0, 0, w, h, w * 0.1f, w * 0.1f, Path.Direction.CW);
            c.clipPath(clip);
            long now = SystemClock.uptimeMillis() % 4400;
            boolean open = now < 2200;
            float t = Math.min(1f, (now % 2200) / 1500f);
            boolean app = open ? t > 0.7f : t < 0.1f;
            p.setColor(app ? 0xFFF4F1EA : 0xFF1C2233);
            c.drawRect(0, 0, w, h, p);
            MotionArt.Item sel = items.get(9);
            if (app) {
                p.setColor(0xFFE2DDD2);
                for (int i = 0; i < 5; i++) {
                    c.drawRoundRect(w * 0.08f, h * (0.14f + i * 0.15f), w * 0.92f, h * (0.25f + i * 0.15f), w * 0.05f, w * 0.05f, p);
                }
            } else if (t >= 1) {
                p.setColor(0xFFFFFFFF);
                for (MotionArt.Item i : items) {
                    c.drawBitmap(i.icon, null, new RectF(i.x - i.size / 2, i.y - i.size / 2, i.x + i.size / 2, i.y + i.size / 2), p);
                }
            }
            if (t < 1) {
                List<MotionArt.Item> others = new ArrayList<>(items);
                others.remove(sel);
                art.draw(c, w, h, others, sel, t, open);
            }
            c.restore();
            postInvalidateOnAnimation();
        }
    }
}
