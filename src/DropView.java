package com.qatra.app;

import android.app.ActivityOptions;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.graphics.Typeface;
import android.os.Build;
import android.os.SystemClock;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextDirectionHeuristics;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.MotionEvent;
import android.view.View;

final class DropView extends View {
    private final float d;
    private final float camX, camY, camR, screen;
    private final float cardTop, cardH = 108, side = 10;
    private final Runnable done;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rim = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pic = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint small = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint bold = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint body = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final RectF card = new RectF();
    private final RectF shaded = new RectF();
    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint letter = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix place = new Matrix(), photo = new Matrix();
    private final int glass; // 0 أزرق غامق ، 1 أسود ، 2 لون التطبيق
    private LinearGradient body3, edge3;
    private BitmapShader face;
    private static final java.util.HashMap<String, Integer> HUES = new java.util.HashMap<String, Integer>();
    private Note note;
    private StaticLayout appLine, titleLine, textLines;
    private float progress = 0;
    private float downX, downY, dx = 0, dy = 0;
    private boolean closing = false, dragging = false, moved = false;

    // حركة واحدة تنتقل من القيم الحالية إلى الهدف خلال مدة محددة
    private long start, length;
    private float fromP, toP, fromX, toX, fromY, toY;
    private boolean leaving = false;
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            float t = Math.min(1, (SystemClock.uptimeMillis() - start) / (float) length);
            float ease = 1 - (1 - t) * (1 - t);
            progress = mix(fromP, toP, t);
            dx = mix(fromX, toX, ease);
            dy = mix(fromY, toY, ease);
            invalidate();
            if (t < 1) postDelayed(this, 16);
            else if (leaving) post(done);
        }
    };
    private final Runnable autoClose = new Runnable() {
        @Override
        public void run() {
            close();
        }
    };

    DropView(Context c, Note n, Rect notch, int screenWidth, Runnable done) {
        super(c);
        this.done = done;
        glass = Store.sp(c).getInt("drop_glass", 0);
        d = c.getResources().getDisplayMetrics().density;
        screen = screenWidth;
        if (notch != null) {
            camX = notch.exactCenterX();
            camY = notch.top + notch.height() * 0.5f;
            camR = Math.min(Math.max(notch.width(), notch.height()) * 0.5f + 4 * d, 30 * d);
            cardTop = Math.max(notch.bottom, camY + camR) + 14 * d;
        } else {
            camX = screen / 2f;
            camY = 18 * d;
            camR = 15 * d;
            cardTop = camY + camR + 14 * d;
        }
        small.setTextSize(12 * d);
        small.setColor(0xB3FFFFFF);
        bold.setTextSize(16 * d);
        bold.setColor(Color.WHITE);
        bold.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        body.setTextSize(14 * d);
        body.setColor(0xE6FFFFFF);
        rim.setStyle(Paint.Style.STROKE);
        rim.setStrokeWidth(1.3f * d);
        setNote(n);
    }

    boolean isCall() {
        return note != null && note.call;
    }

    void dismiss() {
        close();
    }

    int windowHeight() {
        return (int) (cardTop + (cardH + 24) * d);
    }

    private void setNote(Note n) {
        note = n;
        int w = (int) (screen - (side * 2 + 16 + 56 + 14 + 18) * d);
        appLine = line(n.app + " · الآن", small, w, 1);
        titleLine = line(n.title, bold, w, 1);
        textLines = line(n.text, body, w, 2);
        face = n.picture == null ? null : new BitmapShader(n.picture, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        tint(n.pkg);
    }

    // تدرجات بمساحة 1×1 تُبنى مرة لكل إشعار ، ثم تُمدَّد على البطاقة بمصفوفة
    private void tint(String pkg) {
        int[] fillColors = {0xF2102448, 0xF20B1730, 0xF2081020};
        int[] rimColors = {0xCCCFE0FF, 0x33FFFFFF, 0x22FFFFFF, 0x885B8FE0};
        if (glass == 1) {
            fillColors = new int[]{0xF6141519, 0xF6050506, 0xF60B0C0F};
            rimColors = new int[]{0xB3E8EAF0, 0x26FFFFFF, 0x1AFFFFFF, 0x66A0A6B4};
        } else if (glass == 2) {
            float[] hsv = new float[3];
            Color.colorToHSV(appColor(pkg), hsv);
            float s = Math.min(0.6f, hsv[1]);
            fillColors = new int[]{
                    Color.HSVToColor(0xF4, new float[]{hsv[0], s, 0.30f}),
                    Color.HSVToColor(0xF4, new float[]{hsv[0], s, 0.19f}),
                    Color.HSVToColor(0xF4, new float[]{hsv[0], s, 0.11f})};
            rimColors[3] = Color.HSVToColor(0x88, new float[]{hsv[0], s * 0.7f, 0.85f});
        }
        body3 = new LinearGradient(0, 0, 1, 1, fillColors, null, Shader.TileMode.CLAMP);
        edge3 = new LinearGradient(0, 0, 1, 1, rimColors, new float[]{0f, 0.3f, 0.7f, 1f}, Shader.TileMode.CLAMP);
        fill.setShader(body3);
        rim.setShader(edge3);
        shaded.setEmpty();
    }

    // لون الأيقونة الغالب: متوسط مرجّح بالتشبع ، وللأيقونة الرمادية رمادي
    private int appColor(String pkg) {
        Integer known = HUES.get(pkg);
        if (known != null) return known;
        int result = 0xFF33363D;
        try {
            Drawable icon = getContext().getPackageManager().getApplicationIcon(pkg);
            Bitmap small24 = Bitmap.createBitmap(24, 24, Bitmap.Config.ARGB_8888);
            icon.setBounds(0, 0, 24, 24);
            icon.draw(new Canvas(small24));
            float red = 0, green = 0, blue = 0, total = 0;
            float[] hsv = new float[3];
            for (int x = 0; x < 24; x++) {
                for (int y = 0; y < 24; y++) {
                    int px = small24.getPixel(x, y);
                    if (Color.alpha(px) < 200) continue;
                    Color.colorToHSV(px, hsv);
                    float weight = hsv[1] * hsv[1] * hsv[2];
                    if (weight < 0.08f) continue;
                    red += Color.red(px) * weight;
                    green += Color.green(px) * weight;
                    blue += Color.blue(px) * weight;
                    total += weight;
                }
            }
            if (total > 1) result = Color.rgb((int) (red / total), (int) (green / total), (int) (blue / total));
        } catch (Exception ignored) { } // تطبيق غير مرئي لنا: رمادي هادئ
        HUES.put(pkg, result);
        return result;
    }

    private StaticLayout line(String s, TextPaint p, int w, int max) {
        s = s.replace('\n', ' ');
        return StaticLayout.Builder.obtain(s, 0, s.length(), p, Math.max(w, 1))
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setTextDirection(TextDirectionHeuristics.FIRSTSTRONG_RTL)
                .setMaxLines(max)
                .setEllipsize(TextUtils.TruncateAt.END)
                .build();
    }

    void update(Note n) {
        setNote(n);
        if (!dragging) {
            if (closing) {
                closing = false;
                move(1, 0, 0, 500, false);
            }
            removeCallbacks(autoClose);
            postDelayed(autoClose, note.hold > 0 ? note.hold : 5000);
        }
        invalidate();
    }

    private final Runnable glowLoop = new Runnable() {
        @Override
        public void run() {
            Tilt.smooth();
            invalidate();
            postDelayed(this, 20);
        }
    };

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        Tilt.start(getContext());
        move(1, 0, 0, 850, false);
        post(glowLoop);
        postDelayed(autoClose, note.hold > 0 ? note.hold : 5500);
    }

    @Override
    protected void onDetachedFromWindow() {
        removeCallbacks(autoClose);
        removeCallbacks(tick);
        removeCallbacks(glowLoop);
        Tilt.stop();
        super.onDetachedFromWindow();
    }

    // الاختفاء التلقائي: ترجع القطرة إلى الكاميرا
    private void close() {
        if (closing) return;
        closing = true;
        removeCallbacks(autoClose);
        move(0, 0, 0, 620, true);
    }

    // السحب: تطير البطاقة في اتجاه الإصبع
    private void fly(float x, float y) {
        closing = true;
        removeCallbacks(autoClose);
        move(progress, x, y, 260, true);
    }

    private void move(float p, float x, float y, long time, boolean leave) {
        removeCallbacks(tick);
        fromP = progress;
        toP = p;
        fromX = dx;
        toX = x;
        fromY = dy;
        toY = y;
        length = time;
        leaving = leave;
        start = SystemClock.uptimeMillis();
        post(tick);
    }

    private static float part(float p, float from, float to) {
        float t = Math.max(0, Math.min(1, (p - from) / (to - from)));
        return t * t * (3 - 2 * t);
    }

    private static float mix(float a, float b, float t) {
        return a + (b - a) * t;
    }

    @Override
    protected void onDraw(Canvas c) {
        float bud = part(progress, 0f, 0.2f);    // تظهر القطرة
        float fall = part(progress, 0.12f, 0.55f); // تنزل
        float open = part(progress, 0.4f, 0.9f);   // تنفتح
        float words = part(progress, 0.75f, 1f);   // يظهر النص
        if (bud <= 0) return;

        // ارتداد خفيف عند الانفتاح
        float spring = (float) Math.sin(open * Math.PI) * 0.025f;

        float dropR = camR * 0.9f;
        float fullW = screen - side * 2 * d;
        float w = mix(dropR * 2, fullW, open) * (1 + spring);
        float h = mix(dropR * 2, cardH * d, open);
        float top = mix(camY - dropR, cardTop, fall);
        float cx = mix(camX, screen / 2f, open);
        card.set(cx - w / 2, top, cx + w / 2, top + h);
        float corner = mix(dropR, 34 * d, open);

        Path shape = new Path();
        shape.addRoundRect(card, corner, corner, Path.Direction.CW);

        // أثناء السحب تنفصل البطاقة عن الكاميرا وتتبع الإصبع
        boolean free = Math.abs(dx) > 3 * d || dy < -3 * d;
        int layer = c.save();
        if (free) {
            float gone = Math.max(Math.abs(dx) / screen, -dy / Math.max(1, card.bottom));
            int a = (int) (255 * Math.max(0, 1 - gone));
            layer = c.saveLayerAlpha(0, 0, getWidth(), getHeight(), a);
            c.translate(dx, dy);
        }

        Path head = new Path();
        head.addCircle(camX, camY, camR * bud, Path.Direction.CW);
        if (!free) shape.op(head, Path.Op.UNION);

        // العنق السائل بين الكاميرا والبطاقة
        float y1 = camY + camR * 0.55f;
        float y2 = card.top + 2 * d;
        if (!free && y2 > y1) {
            float a = camR * 0.8f * bud;
            float waist = camR * mix(0.75f, 0.42f, fall) * bud;
            float b = Math.min(camR * mix(0.9f, 1.55f, open), w / 2);
            float mid = (y1 + y2) / 2;
            Path neck = new Path();
            neck.moveTo(camX - a, y1);
            neck.cubicTo(camX - waist, mid, camX - waist, y2, camX - b, y2);
            neck.lineTo(camX - b, y2 + 4 * d);
            neck.lineTo(camX + b, y2 + 4 * d);
            neck.lineTo(camX + b, y2);
            neck.cubicTo(camX + waist, y2, camX + waist, mid, camX + a, y1);
            neck.close();
            shape.op(neck, Path.Op.UNION);
        }

        // زجاج داكن
        if (!card.equals(shaded)) {
            shaded.set(card);
            place.setScale(card.width(), card.height());
            place.postTranslate(card.left, card.top);
            body3.setLocalMatrix(place);
            edge3.setLocalMatrix(place);
        }
        fill.setShadowLayer(14 * d, 0, 6 * d, 0x66000000);
        c.drawPath(shape, fill);
        // في الأزرق فقط: توهج أزرق هادئ يتحرك مع الميلان
        if (glass == 0) {
            int gl = c.save();
            c.clipPath(shape);
            Liquid.calm(c, card.left, card.top, card.right, card.bottom, 0.55f, 0.6f);
            c.restoreToCount(gl);
        }

        // حافة لامعة
        c.drawPath(shape, rim);

        // حلقة حول الكاميرا
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeWidth(2 * d);
        ring.setColor(Color.argb((int) (150 * bud), 255, 255, 255));
        if (!free) c.drawCircle(camX, camY, camR * 0.78f * bud, ring);

        if (words <= 0) {
            c.restoreToCount(layer);
            return;
        }
        int alpha = (int) (255 * words);
        c.save();
        c.clipRect(card);
        c.translate(0, (1 - words) * 8 * d);

        // الصورة على اليسار كما في التصميم
        float r = 28 * d;
        float px = card.left + 16 * d + r;
        float py = card.centerY();
        pic.setAlpha(alpha);
        if (face != null) {
            photo.setScale(2 * r / note.picture.getWidth(), 2 * r / note.picture.getHeight());
            photo.postTranslate(px - r, py - r);
            face.setLocalMatrix(photo);
            pic.setShader(face);
            c.drawCircle(px, py, r, pic);
        } else {
            pic.setShader(null);
            pic.setColor(0xFF2F66D0);
            pic.setAlpha(alpha);
            c.drawCircle(px, py, r, pic);
            letter.setColor(Color.WHITE);
            letter.setAlpha(alpha);
            letter.setTextSize(24 * d);
            letter.setTextAlign(Paint.Align.CENTER);
            String first = note.title.isEmpty() ? "•" : note.title.substring(0, note.title.offsetByCodePoints(0, 1));
            c.drawText(first, px, py + 8 * d, letter);
        }

        small.setAlpha((int) (179 * words));
        bold.setAlpha(alpha);
        body.setAlpha((int) (230 * words));
        float tx = px + r + 14 * d;
        float total = appLine.getHeight() + titleLine.getHeight() + textLines.getHeight();
        c.translate(tx, card.centerY() - total / 2);
        appLine.draw(c);
        c.translate(0, appLine.getHeight());
        titleLine.draw(c);
        c.translate(0, titleLine.getHeight());
        textLines.draw(c);
        c.restore();
        c.restoreToCount(layer);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        float x = e.getRawX(), y = e.getRawY();
        int action = e.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            if (closing || !card.contains(e.getX(), e.getY())) return false;
            downX = x;
            downY = y;
            dragging = true;
            moved = false;
            removeCallbacks(autoClose);
            removeCallbacks(tick);
            progress = 1;
            invalidate();
            return true;
        }
        if (!dragging) return false;
        float mx = x - downX, my = y - downY;
        if (Math.abs(mx) > 10 * d || Math.abs(my) > 10 * d) moved = true;
        if (action == MotionEvent.ACTION_MOVE && moved) {
            // اتجاه واحد في كل سحبة: جانبي أو إلى الأعلى
            boolean sideways = Math.abs(mx) > Math.abs(my);
            dx = sideways ? mx : 0;
            dy = sideways ? 0 : Math.min(0, my);
            invalidate();
        }
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            dragging = false;
            if (action == MotionEvent.ACTION_UP && !moved) {
                open();
                close();
            } else if (Math.abs(dx) > 70 * d) {
                fly(Math.signum(dx) * screen, 0);
            } else if (dy < -30 * d) {
                fly(0, -card.bottom);
            } else {
                move(1, 0, 0, 220, false);
                postDelayed(autoClose, 4000);
            }
        }
        return true;
    }

    private void open() {
        try {
            if (note.open != null) {
                ActivityOptions options = ActivityOptions.makeBasic();
                if (Build.VERSION.SDK_INT >= 34) {
                    options.setPendingIntentBackgroundActivityStartMode(
                            ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED);
                }
                note.open.send(getContext(), 0, null, null, null, null, options.toBundle());
                return;
            }
        } catch (PendingIntent.CanceledException ignored) { }
        Intent launch = getContext().getPackageManager().getLaunchIntentForPackage(note.pkg);
        if (launch != null) {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getContext().startActivity(launch);
        }
    }
}
