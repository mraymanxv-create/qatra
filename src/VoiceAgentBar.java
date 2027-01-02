package com.qatra.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.MotionEvent;
import android.view.View;

// كبسولة زجاجية صغيرة: موجة الاستماع ، النص المسموع ، الإجراء ، وزر الإغلاق
final class VoiceAgentBar extends View {
    static final int LISTEN = 0, THINK = 1, DONE = 2, ERROR = 3, CONFIRM = 4;
    static final int WIDTH = 330, HEIGHT = 62;

    interface Taps {
        void close();
        void yes();
        void again();
    }

    private final float d;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint t = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();
    private final LiquidGlass.Lens glass;
    private final Taps taps;
    private int state = LISTEN;
    private String title = "أستمع…", sub = "";
    private float level, shown;

    VoiceAgentBar(Context c, Taps taps) {
        super(c);
        this.taps = taps;
        d = c.getResources().getDisplayMetrics().density;
        glass = new LiquidGlass.Lens(c);
    }

    void show(int state, String title, String sub) {
        this.state = state;
        this.title = title == null ? "" : title;
        this.sub = sub == null ? "" : sub;
        invalidate();
    }

    void level(float rms) {
        level = Math.max(0, Math.min(1, (rms + 2) / 12f));
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight(), r = (h - 4 * d) / 2f;
        box.set(2 * d, 2 * d, w - 2 * d, h - 2 * d);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xF20A1A38);
        c.drawRoundRect(box, r, r, p);
        glass.draw(c, box.left, box.top, box.right, box.bottom, r, 0x332C62C9);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(d);
        p.setColor(state == ERROR ? 0x88FFB347 : state == CONFIRM ? 0xCCFFD166 : 0x557FB4FF);
        c.drawRoundRect(box, r, r, p);

        // الموجة على اليمين
        float cx = w - 31 * d, cy = h / 2f;
        double now = android.os.SystemClock.uptimeMillis() / 160.0;
        shown += (level - shown) * 0.25f;
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth(3 * d);
        p.setColor(state == ERROR ? 0xFFFFB347 : state == DONE ? 0xFF4ADE80 : 0xFF6FD6FF);
        for (int i = 0; i < 4; i++) {
            float x = cx + (i - 1.5f) * 6.5f * d;
            float a = state == LISTEN ? (3 + 11 * shown * (float) (0.5 + 0.5 * Math.sin(now + i * 1.7))) + (float) Math.sin(now / 2 + i)
                    : state == THINK ? 4 + 5 * (float) Math.max(0, Math.sin(now - i * 0.9)) : 4;
            c.drawLine(x, cy - a * d, x, cy + a * d, p);
        }

        // الإغلاق على اليسار
        float xx = 27 * d;
        p.setStyle(Paint.Style.FILL);
        p.setColor(0x22FFFFFF);
        c.drawCircle(xx, cy, 14 * d, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2 * d);
        p.setColor(0xFFDCEBFF);
        c.drawLine(xx - 5 * d, cy - 5 * d, xx + 5 * d, cy + 5 * d, p);
        c.drawLine(xx + 5 * d, cy - 5 * d, xx - 5 * d, cy + 5 * d, p);
        float left = 48 * d;
        if (state == CONFIRM) {
            float yx = 61 * d;
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFF2E9E62);
            c.drawCircle(yx, cy, 14 * d, p);
            p.setStyle(Paint.Style.STROKE);
            p.setColor(0xFFFFFFFF);
            c.drawLine(yx - 6 * d, cy, yx - 1.5f * d, cy + 4.5f * d, p);
            c.drawLine(yx - 1.5f * d, cy + 4.5f * d, yx + 6.5f * d, cy - 4.5f * d, p);
            left = 82 * d;
        }

        float right = w - 52 * d, room = right - left;
        t.setTextAlign(Paint.Align.CENTER);
        t.setColor(0xFFFFFFFF);
        t.setTextSize(13.5f * d);
        t.setFakeBoldText(true);
        float mid = (left + right) / 2f;
        c.drawText(TextUtils.ellipsize(title, t, room, TextUtils.TruncateAt.END).toString(), mid, sub.isEmpty() ? cy + 5 * d : cy - 3 * d, t);
        t.setFakeBoldText(false);
        t.setTextSize(11.5f * d);
        t.setColor(0xB3CFE3FF);
        if (!sub.isEmpty()) c.drawText(TextUtils.ellipsize(sub, t, room, TextUtils.TruncateAt.END).toString(), mid, cy + 15 * d, t);

        if (state == LISTEN || state == THINK) postInvalidateDelayed(33);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_UP) {
            float x = e.getX() / d;
            if (x < 44) taps.close();
            else if (state == CONFIRM && x < 82) taps.yes();
            else if (state == DONE || state == ERROR) taps.again();
        }
        return true;
    }
}
