package com.qatra.app;

import android.content.Context;
import android.graphics.Canvas;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.LinearLayout;
import android.widget.TextView;

// شريط خيارات تنزلق فيه عدسة زجاج سائل: باللمس أو بسحب الإصبع
final class LiquidChips extends LinearLayout {
    private final Ui.Choose choose;
    private final LiquidGlass.Lens track, lens;
    private final float d;
    private final float[] move = new float[2]; // موضع العدسة (رقم الخيار) وسرعتها
    private float goal, downX, downY, seenX, seenY;
    private int selected, hover;
    private boolean dragging;
    private long last;

    private final Runnable tilt = new Runnable() {
        @Override
        public void run() {
            if (Math.abs(Tilt.x - seenX) > 0.04f || Math.abs(Tilt.y - seenY) > 0.04f) invalidate();
            postDelayed(this, 120);
        }
    };

    LiquidChips(Context c, String[] labels, int selected, Ui.Choose choose) {
        super(c);
        this.choose = choose;
        this.selected = selected;
        d = c.getResources().getDisplayMetrics().density;
        track = new LiquidGlass.Lens(c);
        lens = new LiquidGlass.Lens(c);
        setOrientation(HORIZONTAL);
        setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        setWillNotDraw(false);
        setPadding(Ui.dp(c, 3), Ui.dp(c, 3), Ui.dp(c, 3), Ui.dp(c, 3));
        for (int i = 0; i < labels.length; i++) {
            final int k = i;
            TextView t = Ui.text(c, labels[i], 14, i == selected ? 0xFFFFFFFF : 0xB3FFFFFF, false);
            t.setGravity(android.view.Gravity.CENTER);
            t.setPadding(Ui.dp(c, 6), Ui.dp(c, 11), Ui.dp(c, 6), Ui.dp(c, 11));
            t.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (k != LiquidChips.this.selected) Design.tap(v);
                    go(k);
                    LiquidChips.this.choose.on(k);
                }
            });
            addView(t, new LayoutParams(0, -2, 1f));
        }
        move[0] = goal = Math.max(0, selected);
    }

    private void go(int k) {
        if (selected < 0) {
            move[0] = k;
            move[1] = 0;
        }
        selected = k;
        goal = k;
        for (int i = 0; i < getChildCount(); i++) {
            ((TextView) getChildAt(i)).setTextColor(i == k ? 0xFFFFFFFF : 0xB3FFFFFF);
        }
        last = SystemClock.uptimeMillis();
        invalidate();
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
            downX = e.getX();
            downY = e.getY();
            dragging = false;
        } else if (e.getActionMasked() == MotionEvent.ACTION_MOVE && getChildCount() > 1) {
            float dx = Math.abs(e.getX() - downX);
            if (dx > ViewConfiguration.get(getContext()).getScaledTouchSlop() && dx > Math.abs(e.getY() - downY)) {
                dragging = true;
                hover = selected;
                if (selected < 0) move[0] = goal = at(e.getX());
                getParent().requestDisallowInterceptTouchEvent(true);
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        int a = e.getActionMasked();
        if (!dragging) return super.onTouchEvent(e);
        if (a == MotionEvent.ACTION_MOVE) {
            goal = at(e.getX());
            if (Math.round(goal) != hover) {
                hover = Math.round(goal);
                Design.tap(this);
            }
            if (last == 0) last = SystemClock.uptimeMillis();
            invalidate();
        } else if (a == MotionEvent.ACTION_UP) {
            dragging = false;
            int k = Math.round(at(e.getX()));
            boolean changed = k != selected;
            go(k);
            if (changed) choose.on(k);
        } else if (a == MotionEvent.ACTION_CANCEL) {
            dragging = false;
            if (selected >= 0) go(selected);
            else invalidate();
        }
        return true;
    }

    private float centre(int i) {
        View v = getChildAt(i);
        return (v.getLeft() + v.getRight()) / 2f;
    }

    // رقم الخيار (بكسور) تحت الإصبع ؛ يعمل في الاتجاهين لأن المسافة محسوبة من الأماكن الحقيقية
    private float at(float x) {
        float step = centre(1) - centre(0);
        return Math.max(0, Math.min(getChildCount() - 1, (x - centre(0)) / step));
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        seenX = Tilt.x;
        seenY = Tilt.y;
        track.draw(c, 0, 0, w, h, 19 * d, LiquidGlass.TRACK);
        if ((selected < 0 && !dragging) || getChildCount() == 0) return;
        long now = SystemClock.uptimeMillis();
        boolean moving = last != 0 && LiquidGlass.spring(move, goal, (now - last) / 1000f);
        last = moving ? now : 0;
        float step = getChildCount() > 1 ? centre(1) - centre(0) : 0;
        float cell = getChildAt(0).getWidth();
        // تتمدد مع السرعة وتنضغط قليلاً
        float stretch = Math.min(Math.abs(move[1]) * 0.06f, 0.45f);
        float half = cell * (1 + stretch) / 2f + (dragging ? 2 * d : 0);
        float cx = Math.max(half, Math.min(w - half, centre(0) + move[0] * step));
        float squash = (h - 6 * d) * stretch * 0.11f;
        lens.draw(c, cx - half, 3 * d + squash, cx + half, h - 3 * d - squash, 16 * d, LiquidGlass.LENS);
        if (moving) postInvalidateOnAnimation();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        removeCallbacks(tilt);
        post(tilt);
    }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        removeCallbacks(tilt);
        if (visibility == VISIBLE) post(tilt);
    }

    @Override
    protected void onDetachedFromWindow() {
        removeCallbacks(tilt);
        super.onDetachedFromWindow();
    }
}
