package com.qatra.app;

import android.app.Activity;
import android.app.PendingIntent;
import android.app.PictureInPictureParams;
import android.app.RemoteAction;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.drawable.Icon;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.util.Rational;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;

// إرشاد تفعيل إمكانية الوصول: نافذة صغيرة (صورة داخل صورة) تبقى فوق الإعدادات بلا أي إذن
public class GuideActivity extends Activity {
    private static final String NEXT = "com.qatra.app.GUIDE_NEXT";
    private static final String BACK = "com.qatra.app.GUIDE_BACK";

    private String[] steps;
    private int step = 0;
    private TextView mini;

    private final BroadcastReceiver moves = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            if (NEXT.equals(i.getAction()) && step < steps.length - 1) step++;
            if (BACK.equals(i.getAction()) && step > 0) step--;
            showStep();
        }
    };

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        // الإذن المقيّد ظهر ابتداءً من Android 13
        steps = Build.VERSION.SDK_INT >= 33
                ? new String[]{
                "إمكانية الوصول ← التطبيقات المثبتة ← اضغط FLUX، ثم «إغلاق»",
                "الإعدادات ← التطبيقات ← FLUX",
                "⋮ في الأعلى ← «السماح بالإعدادات المقيّدة»",
                "ارجع إلى إمكانية الوصول ← FLUX ← تشغيل"}
                : new String[]{"إمكانية الوصول ← التطبيقات المثبتة ← FLUX ← تشغيل"};
        if (saved != null) step = saved.getInt("step");
        IntentFilter f = new IntentFilter(NEXT);
        f.addAction(BACK);
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(moves, f, Context.RECEIVER_NOT_EXPORTED);
        else registerReceiver(moves, f);
        full();
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("step", step);
    }

    @Override
    protected void onDestroy() {
        unregisterReceiver(moves);
        super.onDestroy();
    }

    // الصفحة الكاملة قبل البدء
    private void full() {
        mini = null;
        LinearLayout box = Ui.column(this);
        box.addView(Ui.text(this, "تفعيل FLUX", 30, Color.WHITE, true));
        if (DropService.instance != null) {
            box.addView(Ui.text(this, "✅  FLUX مفعّل، لا شيء مطلوب منك", 17, Color.WHITE, false), Ui.lp(this, 18));
        } else {
            box.addView(Ui.text(this, "أندرويد يقيّد التطبيقات المثبتة من خارج المتجر. اتبع الخطوات مرة واحدة:",
                    15, 0xCCFFFFFF, false), Ui.lp(this, 10));
            for (int i = 0; i < steps.length; i++) {
                TextView t = Ui.text(this, (i + 1) + ".  " + steps[i], 16, Color.WHITE, false);
                t.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
                t.setBackground(Ui.glass(this, 0x1FFFFFFF, 0x44FFFFFF, 18));
                box.addView(t, Ui.lp(this, 10));
            }
            box.addView(Ui.button(this, "ابدأ مع النافذة العائمة", true, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    start();
                }
            }), Ui.lp(this, 22));
        }
        box.addView(Ui.button(this, "إغلاق", false, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finishAndRemoveTask();
            }
        }), Ui.lp(this, 10));
        setContentView(Ui.page(this, box));
    }

    private void start() {
        boolean floating = false;
        try {
            floating = enterPictureInPictureMode(params());
        } catch (Throwable ignored) { }
        if (!floating) Toast.makeText(this, "النافذة العائمة غير متاحة، احفظ الخطوات", Toast.LENGTH_LONG).show();
        try {
            startActivity(page(step));
        } catch (Throwable t) {
            Toast.makeText(this, "افتح الإعدادات يدوياً", Toast.LENGTH_LONG).show();
        }
    }

    // صفحة الإعدادات المناسبة للخطوة
    private Intent page(int s) {
        boolean app = steps.length > 1 && (s == 1 || s == 2);
        Intent i = app
                ? new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()))
                : new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS);
        return i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
    }

    private PictureInPictureParams params() {
        ArrayList<RemoteAction> acts = new ArrayList<RemoteAction>();
        if (steps.length > 1) acts.add(move(BACK, "السابق", android.R.drawable.ic_media_previous, 1));
        PendingIntent open = PendingIntent.getActivity(this, 3, page(step),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        acts.add(new RemoteAction(Icon.createWithResource(this, android.R.drawable.ic_menu_preferences),
                "افتح", "افتح الإعدادات", open));
        if (steps.length > 1) acts.add(move(NEXT, "التالي", android.R.drawable.ic_media_next, 2));
        return new PictureInPictureParams.Builder().setAspectRatio(new Rational(16, 9)).setActions(acts).build();
    }

    private RemoteAction move(String action, String label, int icon, int code) {
        PendingIntent p = PendingIntent.getBroadcast(this, code, new Intent(action).setPackage(getPackageName()),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        return new RemoteAction(Icon.createWithResource(this, icon), label, label, p);
    }

    private void showStep() {
        if (mini == null) return;
        mini.setText(DropService.instance != null ? "✅ تم التفعيل"
                : (step + 1) + "/" + steps.length + "\n" + steps[step]);
        setPictureInPictureParams(params());
    }

    @Override
    public void onPictureInPictureModeChanged(boolean pip, Configuration cfg) {
        super.onPictureInPictureModeChanged(pip, cfg);
        if (!pip) {
            full();
            return;
        }
        mini = new TextView(this);
        mini.setTextColor(Color.WHITE);
        mini.setGravity(Gravity.CENTER);
        mini.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        mini.setBackgroundColor(0xFF150F3A);
        mini.setPadding(Ui.dp(this, 8), Ui.dp(this, 6), Ui.dp(this, 8), Ui.dp(this, 6));
        mini.setAutoSizeTextTypeUniformWithConfiguration(8, 18, 1, TypedValue.COMPLEX_UNIT_SP);
        setContentView(mini);
        showStep();
    }
}
