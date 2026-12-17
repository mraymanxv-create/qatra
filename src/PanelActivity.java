package com.qatra.app;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Rect;
import android.os.Bundle;
import android.view.WindowManager;

// شفافة فوق الشاشة الرئيسية، تعرض الشاشة الزجاجية بجانب الكرة
public class PanelActivity extends Activity implements PanelView.Host {
    private PanelView view;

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
    public void open(int which) {
        Class<?> k = which == 0 ? NotesActivity.class : (which == 2 ? RemindersActivity.class : TimetableActivity.class);
        Intent i = new Intent(this, k);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if (which == 3) i.putExtra("pick", true);
        startActivity(i);
        close();
    }

    @Override
    public void close() {
        finish();
        overridePendingTransition(0, 0);
    }

    @Override
    public void onBackPressed() {
        view.startClose();
    }

    @Override
    protected void onStop() {
        super.onStop();
        close();
    }
}
