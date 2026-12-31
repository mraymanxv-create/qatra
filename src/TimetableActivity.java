package com.qatra.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;

// جدولي: تُرسل له صورة الجدول (من هنا أو بالمشاركة) فيقرؤها Gemini ويُنشئ المنبهات
public class TimetableActivity extends Activity {
    private static final int PICK = 31;
    private LinearLayout list;
    private TextView status;
    private TextView alarmBtn;
    private FrameLayout root;
    private LoadingView loading;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        LinearLayout box = Ui.column(this);
        box.addView(Ui.text(this, "جدولي", 28, Color.WHITE, true));
        status = Ui.text(this, "", 14, 0xBBFFFFFF, false);
        status.setPadding(0, Ui.dp(this, 6), 0, 0);
        box.addView(status);
        box.addView(Ui.button(this, "📷  اختر صورة الجدول", true, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pick();
            }
        }), Ui.lp(this, 14));
        alarmBtn = Ui.button(this, "", false, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                int n = Alarms.fromTimetable(TimetableActivity.this);
                if (n < 0) {
                    Toast.makeText(TimetableActivity.this, "اختر نوع المنبه من صفحة الكائن أولاً", Toast.LENGTH_LONG).show();
                } else if (n == 0) {
                    Toast.makeText(TimetableActivity.this, "لا توجد منبهات جديدة لإنشائها", Toast.LENGTH_SHORT).show();
                } else {
                    status.setText("جارٍ إنشاء " + n + " منبه في تطبيق الساعة…");
                }
            }
        });
        box.addView(alarmBtn, Ui.lp(this, 10));
        box.addView(Ui.button(this, "مسح الجدول", false, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Store.save(TimetableActivity.this, "tt", new JSONArray());
                render();
            }
        }), Ui.lp(this, 10));
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        box.addView(list, Ui.lp(this, 14));
        root = (FrameLayout) Ui.page(this, box);
        setContentView(root);
        render();
        if (saved == null) handle(getIntent());
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        setIntent(i);
        handle(i);
    }

    private void handle(Intent i) {
        if (i == null) return;
        if (Intent.ACTION_SEND.equals(i.getAction())) {
            Uri u = (Uri) i.getParcelableExtra(Intent.EXTRA_STREAM);
            if (u != null) read(u);
        } else if (i.getBooleanExtra("pick", false)) {
            i.removeExtra("pick");
            pick();
        }
    }

    private void pick() {
        Intent g = new Intent(Intent.ACTION_GET_CONTENT);
        g.setType("image/*");
        g.addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(g, PICK);
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == PICK && res == RESULT_OK && data != null && data.getData() != null) read(data.getData());
    }

    private void read(Uri u) {
        if (Store.key(this).length() < 10) {
            Toast.makeText(this, "ضع مفتاح Gemini أولاً", Toast.LENGTH_LONG).show();
            startActivity(new Intent(this, CreatureActivity.class));
            return;
        }
        status.setText("جارٍ قراءة الصورة بالذكاء الاصطناعي…");
        if (loading != null) root.removeView(loading);
        loading = new LoadingView(this, "جارٍ قراءة جدولك…");
        root.addView(loading, new FrameLayout.LayoutParams(-1, -1));
        Gemini.timetable(this, u, new Gemini.Done() {
            @Override
            public void ok(JSONArray lessons) {
                hideLoading();
                Store.save(TimetableActivity.this, "tt", lessons);
                status.setText("قرأتُ " + lessons.length() + " حصة. اضغط مطولاً على أي حصة لحذفها إن كانت خاطئة.");
                render();
            }

            @Override
            public void fail(String why) {
                hideLoading();
                status.setText("تعذّرت القراءة: " + why);
            }
        });
    }

    private void hideLoading() {
        if (loading != null) root.removeView(loading);
        loading = null;
    }

    @Override
    public void onBackPressed() {
        if (loading != null) return;
        super.onBackPressed();
    }

    private View part(String name) {
        TextView t = Ui.text(this, name, 12, 0x88CFE0FF, false);
        t.setPadding(Ui.dp(this, 8), 0, Ui.dp(this, 8), 0);
        return t;
    }

    private void render() {
        alarmBtn.setText("⏰  أنشئ المنبهات قبل " + Store.lead(this) + " دقيقة");
        list.removeAllViews();
        final JSONArray tt = Store.arr(this, "tt");
        if (tt.length() == 0) {
            if (status.getText().length() == 0) status.setText("أرسل صورة جدولك الدراسي وسأقرؤها لك.");
            return;
        }
        int[] order = {2, 3, 4, 5, 6, 7, 1};
        for (int day : order) {
            final int dd = day;
            ArrayList<Integer> idx = new ArrayList<Integer>();
            for (int i = 0; i < tt.length(); i++) {
                JSONObject o = tt.optJSONObject(i);
                if (o != null && o.optInt("d") == dd) idx.add(i);
            }
            if (idx.isEmpty()) continue;
            Collections.sort(idx, new Comparator<Integer>() {
                @Override
                public int compare(Integer a, Integer b) {
                    return Store.toMin(tt.optJSONObject(a).optString("s")) - Store.toMin(tt.optJSONObject(b).optString("s"));
                }
            });
            list.addView(Ui.text(this, Store.DAYS[dd], 18, 0xFFE8EEFF, true), Ui.lp(this, 18));
            // عنوانا «صباحاً / مساءً» يظهران فقط إن كان في اليوم فترتان
            boolean am = false, pm = false;
            for (int k : idx) {
                if (Store.toMin(tt.optJSONObject(k).optString("s")) < 13 * 60) am = true;
                else pm = true;
            }
            boolean split = am && pm;
            boolean evening = false;
            if (split) list.addView(part("صباحاً"), Ui.lp(this, 6));
            for (final int k : idx) {
                JSONObject o = tt.optJSONObject(k);
                if (split && !evening && Store.toMin(o.optString("s")) >= 13 * 60) {
                    evening = true;
                    list.addView(part("مساءً"), Ui.lp(this, 16));
                }
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(Ui.dp(this, 20), Ui.dp(this, 14), Ui.dp(this, 20), Ui.dp(this, 14));
                row.setBackground(new LiquidGlass.Backing(this, 0xB8142B58, 30));
                LiquidGlass.press(row);
                row.addView(Ui.text(this, o.optString("t"), 16, Color.WHITE, false), new LinearLayout.LayoutParams(0, -2, 1f));
                String e = o.optString("e");
                TextView tm = Ui.text(this, e.isEmpty() ? o.optString("s") : o.optString("s") + " – " + e, 15, 0xFFE8CE96, true);
                row.addView(tm);
                row.setOnLongClickListener(new View.OnLongClickListener() {
                    @Override
                    public boolean onLongClick(View v) {
                        new AlertDialog.Builder(TimetableActivity.this)
                                .setMessage("حذف هذه الحصة؟")
                                .setPositiveButton("حذف", new DialogInterface.OnClickListener() {
                                    @Override
                                    public void onClick(DialogInterface d, int w) {
                                        Store.removeAt(TimetableActivity.this, "tt", k);
                                        render();
                                    }
                                })
                                .setNegativeButton("إلغاء", null)
                                .show();
                        return true;
                    }
                });
                list.addView(row, Ui.lp(this, 8));
            }
        }
    }
}
