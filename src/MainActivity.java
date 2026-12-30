package com.qatra.app;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.app.AlertDialog;
import android.graphics.Color;
import android.text.InputType;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {
    private UpdateButton upd;
    private DevButton dev;
    private FrameLayout rootView;
    private boolean resumed = false;
    private static final long EVERY = 30 * 60000L;
    private long checkedAt;

    private final Runnable poll = new Runnable() {
        @Override
        public void run() {
            if (!resumed) return;
            checkedAt = android.os.SystemClock.elapsedRealtime();
            Updater.check(MainActivity.this);
            upd.postDelayed(this, EVERY);
        }
    };

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        final FrameLayout root = new FrameLayout(this);
        rootView = root;
        root.addView(new OrbitView(this, new OrbitView.Pick() {
            @Override
            public void on(int index) {
                if (index == 0) {
                    startActivity(new Intent(MainActivity.this, NotifActivity.class));
                } else if (index == 1) {
                    startActivity(new Intent(MainActivity.this, EffectsActivity.class));
                } else if (index == 2) {
                    startActivity(new Intent(MainActivity.this, WidgetsActivity.class));
                } else if (index == 4) {
                    startActivity(new Intent(MainActivity.this, MotionActivity.class));
                } else {
                    startActivity(new Intent(MainActivity.this, CreatureActivity.class));
                }
            }
        }));

        upd = new UpdateButton(this);
        float d = getResources().getDisplayMetrics().density;
        final FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams((int) (86 * d), (int) (96 * d), Gravity.TOP | Gravity.RIGHT);
        lp.topMargin = (int) (34 * d);
        lp.rightMargin = (int) (10 * d);
        root.addView(upd, lp);
        dev = new DevButton(this);
        final FrameLayout.LayoutParams dlp = new FrameLayout.LayoutParams((int) (44 * d), (int) (44 * d), Gravity.TOP | Gravity.LEFT);
        dlp.topMargin = (int) (44 * d);
        dlp.leftMargin = (int) (14 * d);
        root.addView(dev, dlp);
        final int dBase = dlp.topMargin;
        dev.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                askCode();
            }
        });
        final int baseTop = lp.topMargin;
        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override
            public WindowInsets onApplyWindowInsets(View v, WindowInsets in) {
                lp.topMargin = baseTop + in.getSystemWindowInsetTop() - (int) (24 * getResources().getDisplayMetrics().density);
                if (lp.topMargin < 0) lp.topMargin = 0;
                upd.setLayoutParams(lp);
                dlp.topMargin = dBase + in.getSystemWindowInsetTop() - (int) (24 * getResources().getDisplayMetrics().density);
                if (dlp.topMargin < 0) dlp.topMargin = 0;
                dev.setLayoutParams(dlp);
                return in;
            }
        });
        upd.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Updater.start(MainActivity.this);
            }
        });
        setContentView(root);
        if (Dev.name(this).isEmpty()) root.addView(nameScreen(root), new FrameLayout.LayoutParams(-1, -1));
        else if (saved == null && !Profile.chosen(this)) setup();
    }

    private void setup() {
        if (!Profile.chosen(this)) startActivity(new Intent(this, SetupActivity.class));
    }

    // شاشة الاسم الإجبارية عند أول فتح
    private View nameScreen(final FrameLayout root) {
        final FrameLayout o = new FrameLayout(this);
        o.setClickable(true);
        o.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        o.addView(new LiquidBg(this, new int[]{0xFF2A1B6A, 0xFF120E33, 0xFF06050F}));
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER);
        col.setPadding(Ui.dp(this, 32), 0, Ui.dp(this, 32), 0);
        TextView t1 = Ui.text(this, "FLUX", 40, Color.WHITE, true);
        t1.setGravity(Gravity.CENTER);
        col.addView(t1, Ui.lp(this, 0));
        TextView t2 = Ui.text(this, "ما اسمك؟", 24, Color.WHITE, false);
        t2.setGravity(Gravity.CENTER);
        col.addView(t2, Ui.lp(this, 26));
        final EditText name = Ui.edit(this, "اكتب اسمك", false);
        name.setGravity(Gravity.CENTER);
        name.setTextSize(20);
        col.addView(name, Ui.lp(this, 18));
        TextView note = Ui.text(this, "اسمك يصل إلى مطوّر التطبيق فقط", 12, 0x88FFFFFF, false);
        note.setGravity(Gravity.CENTER);
        col.addView(note, Ui.lp(this, 10));
        col.addView(Ui.button(this, "ابدأ", true, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String n = name.getText().toString().trim();
                if (n.length() < 2) {
                    Toast.makeText(MainActivity.this, "اكتب اسمك للمتابعة", Toast.LENGTH_SHORT).show();
                    return;
                }
                Dev.save(MainActivity.this, n);
                root.removeView(o);
                setup();
            }
        }), Ui.lp(this, 22));
        o.addView(col, new FrameLayout.LayoutParams(-1, -1));
        return o;
    }

    // الرمز السري: إذا صحّ يفتح محادثة البوت
    private void devMenu() {
        new AlertDialog.Builder(this).setItems(new String[]{"محادثة البوت", "أدوات التشخيص"},
                new android.content.DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(android.content.DialogInterface d, int i) {
                        if (i == 0) Dev.openChat(MainActivity.this);
                        else startActivity(new Intent(MainActivity.this, DevActivity.class));
                    }
                }).show();
    }

    private void askCode() {
        final EditText e = new EditText(this);
        e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        e.setGravity(Gravity.CENTER);
        new AlertDialog.Builder(this).setTitle("الرمز").setView(e)
                .setPositiveButton("دخول", new android.content.DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(android.content.DialogInterface di, int w) {
                        if (e.getText().toString().trim().equals(Dev.CODE)) {
                            devMenu();
                        } else {
                            Toast.makeText(MainActivity.this, "رمز خاطئ", Toast.LENGTH_SHORT).show();
                        }
                    }
                }).setNegativeButton("إلغاء", null).show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        resumed = true;
        Updater.listen(new Runnable() {
            @Override
            public void run() {
                upd.sync();
            }
        });
        upd.sync();
        Dev.sendName(this);
        upd.removeCallbacks(poll);
        // فحص عند فتح التطبيق، وليس عند كل رجوع سريع من صفحة داخلية
        long since = android.os.SystemClock.elapsedRealtime() - checkedAt;
        if (checkedAt == 0 || since >= 60000L) poll.run();
        else upd.postDelayed(poll, EVERY - since);
    }

    @Override
    protected void onPause() {
        resumed = false;
        upd.removeCallbacks(poll);
        Updater.listen(null);
        super.onPause();
    }
}
