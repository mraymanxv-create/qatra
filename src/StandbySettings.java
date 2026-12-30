package com.qatra.app;

import android.app.Activity;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.TimePicker;

// إعدادات وضع المكتب الزجاجي
public class StandbySettings extends Activity {
    private SharedPreferences sp;
    private LinearLayout box;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        sp = Store.sp(this);
        box = Design.page(this, "وضع المكتب الزجاجي", "ساعة وطقس وبطارية وموعدك القادم أثناء الشحن");

        LinearLayout k = Design.card(this, box, 20);
        toggle(k, "fx_standby", true, "تلقائي عند الشحن", "يظهر بعد توصيل الشاحن");
        k.addView(Design.pill(this, "تجربة الآن", new Runnable() {
            @Override
            public void run() {
                if (PauseRow.blocks(StandbySettings.this)) return;
                if (DropService.instance != null) DropService.instance.showStandby(true);
                else startActivity(new Intent(StandbySettings.this, GuideActivity.class));
            }
        }), Ui.lp(this, 10));

        LinearLayout m = Design.card(this, box, 14);
        m.addView(Ui.text(this, "الوضع", 17, Color.WHITE, true));
        m.addView(Ui.chips(this, new String[]{"حسب الميلان", "أفقي دائماً", "عمودي دائماً"}, sp.getInt("sb_mode", 0),
                new Ui.Choose() {
                    @Override
                    public void on(int i) {
                        sp.edit().putInt("sb_mode", i).apply();
                    }
                }), Ui.lp(this, 10));

        LinearLayout b = Design.card(this, box, 14);
        slider(b, "sb_bright", 0, 0, 100, "السطوع");
        toggle(b, "sb_night", false, "خفض الإضاءة ليلاً", null);
        time(b, "sb_from", 23 * 60, "من");
        time(b, "sb_to", 6 * 60, "إلى");
        slider(b, "sb_night_bright", 5, 1, 50, "سطوع الليل");
        Design.show(this, box);
    }

    private void toggle(LinearLayout k, final String key, final boolean def, String title, String sub) {
        final Design.Toggle t = new Design.Toggle(this);
        t.set(sp.getBoolean(key, def));
        LinearLayout r = Design.row(this, -1, 0, title, sub, t);
        k.addView(r);
        r.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Design.tap(v);
                boolean on = !sp.getBoolean(key, def);
                sp.edit().putBoolean(key, on).apply();
                t.set(on);
            }
        });
    }

    private void slider(LinearLayout k, final String key, int def, final int min, int max, final String title) {
        final TextView label = Ui.text(this, "", 14, Color.WHITE, false);
        k.addView(label, Ui.lp(this, 10));
        SeekBar bar = new SeekBar(this);
        bar.setMax(max - min);
        int now = sp.getInt(key, def);
        bar.setProgress(now - min);
        label.setText(title + ": " + (now == 0 ? "مثل الهاتف" : now + "%"));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int v, boolean user) {
                int n = v + min;
                sp.edit().putInt(key, n).apply();
                label.setText(title + ": " + (n == 0 ? "مثل الهاتف" : n + "%"));
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) { }

            @Override
            public void onStopTrackingTouch(SeekBar s) { }
        });
        k.addView(bar, Ui.lp(this, 4));
    }

    private void time(LinearLayout k, final String key, final int def, final String title) {
        final TextView[] b = new TextView[1];
        b[0] = Design.pill(this, title + "  " + Store.hm(sp.getInt(key, def)), new Runnable() {
            @Override
            public void run() {
                int now = sp.getInt(key, def);
                new TimePickerDialog(StandbySettings.this, new TimePickerDialog.OnTimeSetListener() {
                    @Override
                    public void onTimeSet(TimePicker p, int h, int m) {
                        sp.edit().putInt(key, h * 60 + m).apply();
                        b[0].setText(title + "  " + Store.hm(h * 60 + m));
                    }
                }, now / 60, now % 60, true).show();
            }
        });
        k.addView(b[0], Ui.lp(this, 8));
    }
}
