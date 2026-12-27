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
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

// إعدادات الزر: تطبيقا الثنائي، والتطبيقات التي يختفي فيها، والجهة
public class CornerActivity extends Activity {
    private SharedPreferences prefs;
    private final ArrayList<String> names = new ArrayList<>(), pkgs = new ArrayList<>();
    private Button first, second, side;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        prefs = getSharedPreferences("qatra", MODE_PRIVATE);
        load();
        float d = getResources().getDisplayMetrics().density;
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        box.setPadding((int) (22 * d), (int) (48 * d), (int) (22 * d), (int) (32 * d));
        TextView title = new TextView(this);
        title.setText("زر الاختصارات");
        title.setTextSize(30);
        box.addView(title);
        first = add(box, new Runnable() {
            @Override
            public void run() {
                pick("pair_a");
            }
        });
        second = add(box, new Runnable() {
            @Override
            public void run() {
                pick("pair_b");
            }
        });
        Button hide = add(box, new Runnable() {
            @Override
            public void run() {
                hidden();
            }
        });
        hide.setText("تطبيقات يختفي فيها الزر (ألعاب إضافية)");
        side = add(box, new Runnable() {
            @Override
            public void run() {
                prefs.edit().putBoolean("corner_left", !prefs.getBoolean("corner_left", false)).apply();
                labels();
                apply();
            }
        });
        if (!Profile.samsung()) {
            first.setVisibility(View.GONE);
            second.setVisibility(View.GONE);
        }
        labels();
        ScrollView scroll = new ScrollView(this);
        scroll.setFitsSystemWindows(true);
        scroll.addView(box);
        setContentView(scroll);
    }

    private Button add(LinearLayout box, final Runnable action) {
        Button b = new Button(this);
        b.setAllCaps(false);
        b.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                action.run();
            }
        });
        box.addView(b);
        return b;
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
        first.setText("ثنائي، التطبيق الأول: " + nameOf("pair_a"));
        second.setText("ثنائي، التطبيق الثاني: " + nameOf("pair_b"));
        side.setText("جهة الزر: " + (prefs.getBoolean("corner_left", false) ? "اليسار" : "اليمين"));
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
