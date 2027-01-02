package com.qatra.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

// إعدادات الزر: تطبيقا الثنائي، والتطبيقات التي يختفي فيها، والجهة
public class CornerActivity extends Activity {
    private SharedPreferences prefs;
    private final ArrayList<String> names = new ArrayList<>(), pkgs = new ArrayList<>();
    private TextView first, second;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        prefs = getSharedPreferences("qatra", MODE_PRIVATE);
        load();
        LinearLayout box = Design.page(this, "زر الاختصارات", "الجهة والتطبيقات");

        LinearLayout k = Design.card(this, box, 20);
        final Design.Toggle left = new Design.Toggle(this);
        left.set(prefs.getBoolean("corner_left", false));
        row(k, "الزر على اليسار", "أطفئه ليكون على اليمين", left, new Runnable() {
            @Override
            public void run() {
                boolean on = !prefs.getBoolean("corner_left", false);
                prefs.edit().putBoolean("corner_left", on).apply();
                left.set(on);
                apply();
            }
        });

        LinearLayout voice = Design.card(this, box, 14);
        final Design.Toggle hold = new Design.Toggle(this);
        hold.set(prefs.getBoolean("va_orb", false));
        row(voice, "ضغطة مطولة تشغل المساعد الصوتي", "بدل فتح هذه الصفحة", hold, new Runnable() {
            @Override
            public void run() {
                boolean on = !prefs.getBoolean("va_orb", false);
                prefs.edit().putBoolean("va_orb", on).apply();
                hold.set(on);
            }
        });
        row(voice, "إعدادات المساعد الصوتي", "الإذن واللغة والأوامر المتواصلة", Design.chevron(this), new Runnable() {
            @Override
            public void run() {
                startActivity(new Intent(CornerActivity.this, VoiceSettings.class));
            }
        });

        if (Profile.samsung()) {
            LinearLayout pair = Design.card(this, box, 14);
            first = row(pair, "ثنائي، التطبيق الأول", " ", Design.chevron(this), new Runnable() {
                @Override
                public void run() {
                    pick("pair_a");
                }
            });
            second = row(pair, "ثنائي، التطبيق الثاني", " ", Design.chevron(this), new Runnable() {
                @Override
                public void run() {
                    pick("pair_b");
                }
            });
        }

        LinearLayout hide = Design.card(this, box, 14);
        row(hide, "تطبيقات يختفي فيها الزر", "ألعاب إضافية", Design.chevron(this), new Runnable() {
            @Override
            public void run() {
                hidden();
            }
        });
        labels();
        Design.show(this, box);
    }

    // صف قابل للضغط، ويعيد سطر الشرح لتحديثه
    private TextView row(LinearLayout card, String title, String sub, View end, final Runnable action) {
        LinearLayout r = Design.row(this, -1, 0, title, sub, end);
        card.addView(r);
        r.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Design.tap(v);
                action.run();
            }
        });
        return (TextView) ((LinearLayout) r.getChildAt(0)).getChildAt(1);
    }

    private void apply() {
        if (DropService.instance != null) DropService.instance.resetDock();
    }

    private void load() {
        final PackageManager pm = getPackageManager();
        Intent main = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> list = pm.queryIntentActivities(main, 0);
        Collections.sort(list, new Comparator<ResolveInfo>() {
            @Override
            public int compare(ResolveInfo a, ResolveInfo b) {
                return a.loadLabel(pm).toString().compareToIgnoreCase(b.loadLabel(pm).toString());
            }
        });
        for (ResolveInfo r : list) {
            String pkg = r.activityInfo.packageName;
            if (pkgs.contains(pkg) || pkg.equals(getPackageName())) continue;
            pkgs.add(pkg);
            names.add(r.loadLabel(pm).toString());
        }
    }

    private String nameOf(String key) {
        int i = pkgs.indexOf(prefs.getString(key, ""));
        return i < 0 ? "اختر" : names.get(i);
    }

    private void labels() {
        if (first == null) return;
        first.setText(nameOf("pair_a"));
        second.setText(nameOf("pair_b"));
    }

    private void pick(final String key) {
        new AlertDialog.Builder(this)
                .setItems(names.toArray(new String[0]), new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int i) {
                        prefs.edit().putString(key, pkgs.get(i)).apply();
                        labels();
                    }
                }).show();
    }

    private void hidden() {
        String saved = prefs.getString("corner_hidden", "|");
        final boolean[] on = new boolean[pkgs.size()];
        for (int i = 0; i < on.length; i++) on[i] = saved.contains("|" + pkgs.get(i) + "|");
        new AlertDialog.Builder(this)
                .setMultiChoiceItems(names.toArray(new String[0]), on, new DialogInterface.OnMultiChoiceClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int i, boolean checked) {
                        on[i] = checked;
                    }
                })
                .setPositiveButton("حفظ", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int w) {
                        StringBuilder all = new StringBuilder("|");
                        for (int i = 0; i < on.length; i++) if (on[i]) all.append(pkgs.get(i)).append('|');
                        prefs.edit().putString("corner_hidden", all.toString()).apply();
                        apply();
                    }
                }).show();
    }
}
