package com.qatra.app;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

// إعدادات ويدجت البحث (خاصة به وحده): رموز ، تطبيقات ، لون ، شكل ، زجاج
public class SearchConfigActivity extends Activity {
    private float d;
    private SharedPreferences sp;
    private ImageView prev;
    private LinearLayout box;
    private int wid;
    private ImageView leftApp, rightApp;
    private final ImageView[] shapeTiles = new ImageView[2];

    private int dp(int v) {
        return (int) (v * d);
    }

    private void refresh(boolean push) {
        prev.setImageBitmap(SearchArt.render(this, 720, 150));
        if (push) SearchWidget.updateAll(this);
    }

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        d = getResources().getDisplayMetrics().density;
        sp = getSharedPreferences("qatra", MODE_PRIVATE);
        wid = getIntent().getIntExtra("appWidgetId", 0);
        if (wid != 0) {
            Intent r = new Intent();
            r.putExtra("appWidgetId", wid);
            setResult(RESULT_OK, r);
        }
        box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        box.setPadding(dp(18), dp(36), dp(18), dp(28));

        prev = new ImageView(this);
        prev.setAdjustViewBounds(true);
        box.addView(prev, new LinearLayout.LayoutParams(-1, -2));

        // الرمز الأيسر والأيمن (ننتبه: الصف بالاتجاه LTR ليطابق الويدجت)
        glyphRow("s_gl", 1);
        glyphRow("s_gr", 3);

        // التطبيق الذي تفتحه كل جهة
        LinearLayout apps = new LinearLayout(this);
        apps.setOrientation(LinearLayout.HORIZONTAL);
        apps.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        apps.setGravity(Gravity.CENTER);
        leftApp = appTile(1);
        rightApp = appTile(2);
        apps.addView(leftApp, tileLp(64));
        apps.addView(new View(this), new LinearLayout.LayoutParams(dp(60), 1));
        apps.addView(rightApp, tileLp(64));
        LinearLayout.LayoutParams al = new LinearLayout.LayoutParams(-1, -2);
        al.topMargin = dp(20);
        box.addView(apps, al);
        paintApp(leftApp, "s_la", SearchArt.GEMINI);
        paintApp(rightApp, "s_ra", SearchArt.GOOGLE);

        // لون الرمز
        LinearLayout colors = new LinearLayout(this);
        colors.setOrientation(LinearLayout.HORIZONTAL);
        colors.setGravity(Gravity.CENTER);
        colors.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        chips(colors, "s_col", SearchArt.GCOL);
        box.addView(colors, topLp(20));

        // لون الزجاج
        LinearLayout tints = new LinearLayout(this);
        tints.setOrientation(LinearLayout.HORIZONTAL);
        tints.setGravity(Gravity.CENTER);
        tints.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        chips(tints, "s_tint", ClockArt.TINTS);
        box.addView(tints, topLp(14));

        // شكل الكبسولة
        LinearLayout shapes = new LinearLayout(this);
        shapes.setOrientation(LinearLayout.HORIZONTAL);
        shapes.setGravity(Gravity.CENTER);
        shapes.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        shapeTile(shapes, 0);
        shapeTile(shapes, 1);
        box.addView(shapes, topLp(16));

        // كثافة الزجاج
        SeekBar bar = new SeekBar(this);
        bar.setMax(80);
        bar.setProgress(sp.getInt("s_op", 55) - 10);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int v, boolean user) {
                sp.edit().putInt("s_op", v + 10).apply();
                refresh(false);
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) { }

            @Override
            public void onStopTrackingTouch(SeekBar s) {
                refresh(true);
            }
        });
        box.addView(bar, topLp(18));

        TextView done = new TextView(this);
        done.setText("✓");
        done.setTextSize(26);
        done.setTextColor(Color.WHITE);
        done.setGravity(Gravity.CENTER);
        GradientDrawable g = new GradientDrawable();
        g.setColor(0x558A5BFF);
        g.setStroke(dp(1), 0x99FFFFFF);
        g.setCornerRadius(dp(24));
        done.setBackground(g);
        done.setPadding(dp(16), dp(12), dp(16), dp(12));
        box.addView(done, topLp(24));
        done.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                SearchWidget.updateAll(SearchConfigActivity.this);
                finish();
            }
        });

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setFitsSystemWindows(true);
        scroll.addView(box);
        FrameLayout root = new FrameLayout(this);
        root.addView(new LiquidBg(this, new int[]{0xFF2A1B6A, 0xFF120E33, 0xFF06050F}));
        root.addView(scroll);
        setContentView(root);
        refresh(false);
    }

    private LinearLayout.LayoutParams topLp(int top) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(top);
        return lp;
    }

    private LinearLayout.LayoutParams tileLp(int size) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(size), dp(size));
        lp.leftMargin = dp(4);
        lp.rightMargin = dp(4);
        return lp;
    }

    private void frame(View v, boolean on) {
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(16));
        g.setColor(0x22FFFFFF);
        g.setStroke(dp(on ? 3 : 1), on ? 0xFFFFFFFF : 0x44FFFFFF);
        v.setBackground(g);
    }

    private Bitmap glyphBitmap(int type) {
        int s = dp(48);
        Bitmap b = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        SearchArt.glyph(c, type, s / 2f, s / 2f, s * 0.32f, 0xFFFFFFFF);
        return b;
    }

    // صف رموز: 6 رسومات تُختار باللمس
    private void glyphRow(final String key, int def) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER);
        row.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        final ImageView[] tiles = new ImageView[SearchArt.GLYPHS];
        int cur = sp.getInt(key, def);
        for (int i = 0; i < SearchArt.GLYPHS; i++) {
            final int idx = i;
            ImageView t = new ImageView(this);
            t.setImageBitmap(glyphBitmap(i));
            t.setPadding(dp(4), dp(4), dp(4), dp(4));
            tiles[i] = t;
            frame(t, i == cur);
            row.addView(t, tileLp(50));
            t.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    sp.edit().putInt(key, idx).apply();
                    for (int j = 0; j < tiles.length; j++) frame(tiles[j], j == idx);
                    refresh(true);
                }
            });
        }
        box.addView(row, topLp(key.equals("s_gl") ? 20 : 10));
    }

    private ImageView appTile(final int side) {
        ImageView t = new ImageView(this);
        t.setPadding(dp(8), dp(8), dp(8), dp(8));
        frame(t, true);
        t.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivityForResult(new Intent(SearchConfigActivity.this, AppPickerActivity.class), side);
            }
        });
        return t;
    }

    private void paintApp(ImageView tile, String key, String defPkg) {
        String pkg = sp.getString(key, "");
        Bitmap b = SearchArt.appIcon(this, pkg.isEmpty() ? defPkg : pkg, dp(64));
        if (b == null) b = SearchArt.appIcon(this, getPackageName(), dp(64));
        tile.setImageBitmap(b);
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (res != RESULT_OK || data == null) return;
        String pkg = data.getStringExtra("pkg");
        if (pkg == null) pkg = "";
        if (req == 1) {
            sp.edit().putString("s_la", pkg).apply();
            paintApp(leftApp, "s_la", SearchArt.GEMINI);
        } else if (req == 2) {
            sp.edit().putString("s_ra", pkg).apply();
            paintApp(rightApp, "s_ra", SearchArt.GOOGLE);
        }
        SearchWidget.updateAll(this);
    }

    private void chips(final LinearLayout row, final String key, final int[] colors) {
        final TextView[] all = new TextView[colors.length];
        int cur = sp.getInt(key, 0);
        for (int i = 0; i < colors.length; i++) {
            final int idx = i;
            TextView c = new TextView(this);
            all[i] = c;
            row.addView(c, tileLp(44));
            c.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    sp.edit().putInt(key, idx).apply();
                    for (int j = 0; j < all.length; j++) dot(all[j], colors[j], j == idx);
                    refresh(true);
                }
            });
        }
        for (int j = 0; j < all.length; j++) dot(all[j], colors[j], j == cur);
    }

    private void dot(TextView t, int color, boolean on) {
        GradientDrawable o = new GradientDrawable();
        o.setShape(GradientDrawable.OVAL);
        o.setColor(color);
        o.setStroke(dp(on ? 3 : 1), on ? 0xFFFFFFFF : 0x66FFFFFF);
        t.setBackground(o);
    }

    private void shapeTile(LinearLayout row, final int shape) {
        int w = dp(96), h = dp(48);
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xFFFFFFFF);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(dp(2));
        float r = shape == 0 ? (h - dp(16)) / 2f : (h - dp(16)) * 0.28f;
        c.drawRoundRect(new RectF(dp(8), dp(8), w - dp(8), h - dp(8)), r, r, p);
        final ImageView t = new ImageView(this);
        shapeTiles[shape] = t;
        t.setImageBitmap(b);
        frame(t, sp.getInt("s_shape", 0) == shape);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(w, h);
        lp.leftMargin = dp(6);
        lp.rightMargin = dp(6);
        row.addView(t, lp);
        t.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sp.edit().putInt("s_shape", shape).apply();
                for (int j = 0; j < 2; j++) if (shapeTiles[j] != null) frame(shapeTiles[j], j == shape);
                refresh(true);
            }
        });
    }
}
