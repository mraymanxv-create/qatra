package com.qatra.app;

import android.app.Activity;
import android.app.TimePickerDialog;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.TimePicker;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Calendar;

// تذكيراتي: عنوان + وقت، ويُنشأ منبه في تطبيق الساعة
public class RemindersActivity extends Activity {
    private LinearLayout list;
    private EditText title;
    private TextView timeBtn;
    private int h, m;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        Calendar now = Calendar.getInstance();
        h = now.get(Calendar.HOUR_OF_DAY);
        m = now.get(Calendar.MINUTE);
        LinearLayout box = Ui.column(this);
        box.addView(Ui.text(this, "تذكيراتي", 28, Color.WHITE, true));
        title = Ui.edit(this, "ما الذي تريد أن أذكّرك به؟", false);
        box.addView(title, Ui.lp(this, 16));
        timeBtn = Ui.button(this, "", false, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                new TimePickerDialog(RemindersActivity.this, new TimePickerDialog.OnTimeSetListener() {
                    @Override
                    public void onTimeSet(TimePicker p, int hh, int mm) {
                        h = hh;
                        m = mm;
                        showTime();
                    }
                }, h, m, true).show();
            }
        });
        box.addView(timeBtn, Ui.lp(this, 10));
        showTime();
        box.addView(Ui.button(this, "⏰  أضف التذكير (منبه في الساعة)", true, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String t = title.getText().toString().trim();
                if (t.isEmpty()) {
                    Toast.makeText(RemindersActivity.this, "اكتب عنوان التذكير", Toast.LENGTH_SHORT).show();
                    return;
                }
                boolean ok = Alarms.set(RemindersActivity.this, h, m, 0, "FLUX • " + t);
                if (!ok) {
                    Toast.makeText(RemindersActivity.this, "تعذّر فتح تطبيق الساعة", Toast.LENGTH_LONG).show();
                    return;
                }
                try {
                    JSONArray old = Store.arr(RemindersActivity.this, "rem");
                    JSONArray n = new JSONArray();
                    n.put(new JSONObject().put("t", t).put("h", h).put("m", m));
                    for (int i = 0; i < old.length(); i++) n.put(old.opt(i));
                    Store.save(RemindersActivity.this, "rem", n);
                } catch (Exception e) { }
                title.setText("");
                refresh();
            }
        }), Ui.lp(this, 10));
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        box.addView(list, Ui.lp(this, 14));
        TextView note = Ui.text(this, "المنبه يُنشأ في تطبيق الساعة، ولحذفه نهائياً احذفه من هناك أيضاً.", 13, 0x88FFFFFF, false);
        box.addView(note, Ui.lp(this, 16));
        setContentView(Ui.page(this, box));
        refresh();
    }

    private void showTime() {
        timeBtn.setText("الوقت:  " + Store.hm(h * 60 + m));
    }

    private void refresh() {
        list.removeAllViews();
        JSONArray a = Store.arr(this, "rem");
        if (a.length() == 0) {
            list.addView(Ui.text(this, "لا توجد تذكيرات بعد", 14, 0x88FFFFFF, false));
            return;
        }
        for (int i = 0; i < a.length(); i++) {
            final int idx = i;
            JSONObject o = a.optJSONObject(i);
            if (o == null) continue;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12));
            row.setBackground(Ui.glass(this, 0x22FFFFFF, 0x44FFFFFF, 18));
            row.addView(Ui.text(this, o.optString("t"), 16, Color.WHITE, false), new LinearLayout.LayoutParams(0, -2, 1f));
            TextView tm = Ui.text(this, Store.hm(o.optInt("h") * 60 + o.optInt("m")), 16, 0xFFFFD27A, true);
            tm.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 10), 0);
            row.addView(tm);
            TextView x = Ui.text(this, "✕", 18, 0xAAFFFFFF, false);
            x.setPadding(Ui.dp(this, 14), Ui.dp(this, 6), Ui.dp(this, 14), Ui.dp(this, 6));
            x.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Store.removeAt(RemindersActivity.this, "rem", idx);
                    refresh();
                }
            });
            row.addView(x);
            list.addView(row, Ui.lp(this, 8));
        }
    }
}
