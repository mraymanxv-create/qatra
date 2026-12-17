package com.qatra.app;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;

// ملاحظاتي: كتابة سريعة وحذف
public class NotesActivity extends Activity {
    private LinearLayout list;
    private EditText input;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        LinearLayout box = Ui.column(this);
        box.addView(Ui.text(this, "ملاحظاتي", 28, Color.WHITE, true));
        input = Ui.edit(this, "اكتب ملاحظة…", true);
        box.addView(input, Ui.lp(this, 16));
        box.addView(Ui.button(this, "＋  أضف الملاحظة", true, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String t = input.getText().toString().trim();
                if (t.isEmpty()) return;
                Store.addNote(NotesActivity.this, t);
                input.setText("");
                refresh();
            }
        }), Ui.lp(this, 10));
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        box.addView(list, Ui.lp(this, 14));
        setContentView(Ui.page(this, box));
        refresh();
    }

    private void refresh() {
        list.removeAllViews();
        JSONArray a = Store.arr(this, "notes");
        if (a.length() == 0) {
            list.addView(Ui.text(this, "لا توجد ملاحظات بعد", 14, 0x88FFFFFF, false));
            return;
        }
        for (int i = 0; i < a.length(); i++) {
            final int idx = i;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12));
            row.setBackground(Ui.glass(this, 0x22FFFFFF, 0x44FFFFFF, 18));
            TextView t = Ui.text(this, a.optString(i), 16, Color.WHITE, false);
            row.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
            TextView x = Ui.text(this, "✕", 18, 0xAAFFFFFF, false);
            x.setPadding(Ui.dp(this, 14), Ui.dp(this, 6), Ui.dp(this, 14), Ui.dp(this, 6));
            x.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Store.removeAt(NotesActivity.this, "notes", idx);
                    refresh();
                }
            });
            row.addView(x);
            list.addView(row, Ui.lp(this, 8));
        }
    }
}
