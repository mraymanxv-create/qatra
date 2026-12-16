package com.qatra.app;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Rect;
import android.os.Bundle;
import android.view.WindowManager;

// شفافة فوق الشاشة الرئيسية، تعرض الشاشة الزجاجية بجانب الكرة
public class PanelActivity extends Activity implements PanelView.Host {
    private PanelView view;
    private boolean picking = false;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        getWindow().setDecorFitsSystemWindows(false);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS);
        WindowManager.LayoutParams lp = getWindow().getAttributes();
        lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        getWindow().setAttributes(lp);
        Rect src = getIntent() == null ? null : getIntent().getSourceBounds();
        view = new PanelView(this, src, this);
        setContentView(view);
        overridePendingTransition(0, 0);
    }

    @Override
    public void pick(int slot) {
        picking = true;
        startActivityForResult(new Intent(this, AppPickerActivity.class), slot);
    }

    @Override
    public void launch(String pkg) {
        Intent i = getPackageManager().getLaunchIntentForPackage(pkg);
        if (i != null) startActivity(i);
        close();
    }

    @Override
    public void close() {
        finish();
        overridePendingTransition(0, 0);
    }

    @Override
    protected void onActivityResult(int slot, int result, Intent data) {
        picking = false;
        if (result == RESULT_OK && data != null && slot >= 0 && slot < 4) {
            SharedPreferences.Editor e = getSharedPreferences("qatra", MODE_PRIVATE).edit();
            e.putString("ball_" + slot, data.getStringExtra("pkg") == null ? "" : data.getStringExtra("pkg"));
            e.apply();
            view.reload();
        }
    }

    @Override
    public void onBackPressed() {
        view.startClose();
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (!picking) close();
    }
}
