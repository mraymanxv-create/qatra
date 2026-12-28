package com.qatra.app;

import android.app.Activity;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

// «أنت وهاتفك»: سؤال واحد، والهاتف يتعرف عليه التطبيق وحده
public class SetupActivity extends Activity {
    private LinearLayout list;
    private int who = -1;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        if (Profile.chosen(this)) who = Profile.who(this);
        LinearLayout box = Ui.column(this);
        box.addView(Ui.text(this, "أنت وهاتفك", 30, Color.WHITE, true));
        box.addView(Ui.text(this, "ما الذي يناسبك؟", 17, Color.WHITE, false), Ui.lp(this, 18));
        box.addView(Ui.chips(this, new String[]{"طالب", "أعمل", "متقاعد أو غير ذلك"}, who, new Ui.Choose() {
            @Override
            public void on(int i) {
                who = i;
                fill();
            }
        }), Ui.lp(this, 10));
        String maker = Build.MANUFACTURER.isEmpty() ? "" : Build.MANUFACTURER.substring(0, 1).toUpperCase() + Build.MANUFACTURER.substring(1);
        box.addView(Ui.text(this, "هاتفك: " + maker + " " + Build.MODEL + " · Android " + Build.VERSION.RELEASE,
                13, 0x99FFFFFF, false), Ui.lp(this, 14));
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        box.addView(list, Ui.lp(this, 4));
        box.addView(Ui.button(this, "تم", true, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (who < 0) {
                    Toast.makeText(SetupActivity.this, "اختر ما يناسبك أولاً", Toast.LENGTH_SHORT).show();
                    return;
                }
                Store.sp(SetupActivity.this).edit().putInt("who", who).apply();
                try {
                    BallWidget.updateAll(SetupActivity.this);
                    NowBar.update(SetupActivity.this);
                    if (DropService.instance != null) DropService.instance.resetDock();
                } catch (Throwable t) { }
                if (DropService.instance == null) {
                    startActivity(new android.content.Intent(SetupActivity.this, GuideActivity.class));
                }
                finish();
            }
        }), Ui.lp(this, 22));
        setContentView(Ui.page(this, box));
        fill();
    }

    private void fill() {
        list.removeAllViews();
        boolean sam = Profile.samsung();
        group("✅  يعمل على هاتفك",
                "قطرة الإشعارات والمكالمات والبلوتوث\n"
                + "التأثيرات وشريط التطبيقات ولوحة الصوت\n"
                + "الودجات والحركات والملاحظات والتذكيرات\n"
                + "زر الاختصارات"
                + (sam ? "\nتقسيم الشاشة وثنائي التطبيقات" : "")
                + (sam && Build.VERSION.SDK_INT >= 36 ? "\nبطاقة المواعيد داخل Now Bar" : ""));
        String maybe = "";
        if (!(sam && Build.VERSION.SDK_INT >= 36)) {
            maybe += "بطاقة المواعيد: تظهر كإشعار، وشكلها حسب هاتفك\n";
        }
        if (!sam) {
            maybe += "التأثيرات والقطرة: قد تحتاج ضبطاً حسب مكان الكاميرا\n"
                    + "اسمح لـ FLUX بالعمل في الخلفية حتى لا يوقفه الهاتف\n";
        }
        maybe += "النافذة العائمة: بعض الهواتف تفتح التطبيق كاملاً أو مقسوماً";
        group("⚠️  قد يختلف", maybe);
        String off = "";
        if (!sam) off += "تقسيم الشاشة وثنائي التطبيقات (خاصة بسامسونج)\n";
        if (who > 0) off += "الجدول الدراسي وقراءة صورته";
        if (!off.isEmpty()) group("➖  لن يظهر لك", off.trim());
    }

    private void group(String title, String body) {
        list.addView(Ui.text(this, title, 16, Color.WHITE, true), Ui.lp(this, 16));
        TextView t = Ui.text(this, body, 14, 0xDDFFFFFF, false);
        t.setLineSpacing(0, 1.35f);
        t.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
        t.setBackground(Ui.glass(this, 0x1FFFFFFF, 0x44FFFFFF, 18));
        list.addView(t, Ui.lp(this, 8));
    }
}
