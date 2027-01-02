package com.qatra.app;

import android.app.Activity;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.TextView;

// إعدادات المساعد الصوتي وطلب إذن الميكروفون
public class VoiceSettings extends Activity {
    private static final String[][] LANGS = {{"ar-MA", "العربية (المغرب) والدارجة"}, {"ar-SA", "العربية الفصحى"}, {"fr-FR", "Français"}, {"en-US", "English"}};
    private SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        prefs = Store.sp(this);
        build();
        if (saved == null && getIntent().getBooleanExtra("ask", false) && !granted()) ask();
    }

    private boolean granted() {
        return checkSelfPermission("android.permission.RECORD_AUDIO") == PackageManager.PERMISSION_GRANTED;
    }

    private void ask() {
        requestPermissions(new String[]{"android.permission.RECORD_AUDIO"}, 21);
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] names, int[] results) {
        build();
    }

    private void build() {
        LinearLayout box = Design.page(this, "المساعد الصوتي", "تحكّم بهاتفك بصوتك");

        LinearLayout top = Design.card(this, box, 20);
        row(top, "إذن الميكروفون", granted() ? "ممنوح" : "اضغط لمنحه", null, new Runnable() {
            @Override
            public void run() {
                if (!granted()) ask();
            }
        });
        row(top, "مفتاح Gemini", Store.key(this).length() < 10 ? "غير مضاف ، أضفه من صفحة الكائن" : "مضاف", null, new Runnable() {
            @Override
            public void run() { }
        });
        top.addView(Design.pill(this, "🎙  جرّب الآن", new Runnable() {
            @Override
            public void run() {
                if (DropService.instance != null) DropService.instance.voiceStart();
                else android.widget.Toast.makeText(VoiceSettings.this, "فعّل FLUX أولاً", android.widget.Toast.LENGTH_SHORT).show();
            }
        }), Ui.lp(this, 8));

        LinearLayout how = Design.card(this, box, 14);
        toggle(how, "va_dock", "زر في قائمة الاختصارات", "أيقونة ميكروفون في الزر الجانبي", true);
        toggle(how, "va_orb", "ضغطة مطولة على الزر", "بدل فتح إعدادات الزر", false);
        toggle(how, "va_cam", "ضغطة الكاميرا", "بدل شريط التطبيقات ، تحتاج «لمسة الكاميرا»", false);
        toggle(how, "va_cont", "الأوامر المتواصلة", "يبقى يستمع حتى تسكت أو تقول «توقف»", false);
        toggle(how, "va_bottom", "الكبسولة في الأسفل", "أطفئه لتكون في الأعلى", false);

        LinearLayout lang = Design.card(this, box, 14);
        String now = prefs.getString("va_lang", "ar-MA");
        for (final String[] l : LANGS) {
            row(lang, l[1], l[0], l[0].equals(now) ? Ui.text(this, "●", 14, 0xFF4ADE80, false) : null, new Runnable() {
                @Override
                public void run() {
                    prefs.edit().putString("va_lang", l[0]).apply();
                    build();
                }
            });
        }

        LinearLayout note = Design.card(this, box, 14);
        TextView t = Ui.text(this, "الأوامر البسيطة (انزل، ارجع، الصوت…) تُنفَّذ داخل الهاتف. أما الأوامر الذكية فيُرسل معها إلى Gemini نصُّ العناصر الظاهرة وأسماء تطبيقاتك، "
                + "دون صور ودون حقول كلمات السر. لا تستعملها وعلى الشاشة معلومات خاصة.", 13, 0xB3FFFFFF, false);
        note.addView(t);
        Design.show(this, box);
    }

    private void toggle(LinearLayout card, final String key, String title, String sub, final boolean def) {
        final Design.Toggle t = new Design.Toggle(this);
        t.set(prefs.getBoolean(key, def));
        row(card, title, sub, t, new Runnable() {
            @Override
            public void run() {
                boolean on = !prefs.getBoolean(key, def);
                prefs.edit().putBoolean(key, on).apply();
                t.set(on);
                if (key.equals("va_dock") && DropService.instance != null) DropService.instance.resetDock();
            }
        });
    }

    private void row(LinearLayout card, String title, String sub, android.view.View end, final Runnable go) {
        LinearLayout r = Design.row(this, -1, 0, title, sub, end);
        card.addView(r);
        r.setOnClickListener(new android.view.View.OnClickListener() {
            @Override
            public void onClick(android.view.View v) {
                Design.tap(v);
                go.run();
            }
        });
    }
}
