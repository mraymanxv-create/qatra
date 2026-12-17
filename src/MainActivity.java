package com.qatra.app;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.FrameLayout;

public class MainActivity extends Activity {
    private UpdateButton upd;
    private boolean resumed = false;

    private final Runnable poll = new Runnable() {
        @Override
        public void run() {
            if (!resumed) return;
            Updater.check(MainActivity.this);
            upd.postDelayed(this, 60000);
        }
    };

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        final FrameLayout root = new FrameLayout(this);
        root.addView(new OrbitView(this, new OrbitView.Pick() {
            @Override
            public void on(int index) {
                if (index == 0) {
                    startActivity(new Intent(MainActivity.this, NotifActivity.class));
                } else if (index == 1) {
                    startActivity(new Intent(MainActivity.this, EffectsActivity.class));
                } else if (index == 2) {
                    startActivity(new Intent(MainActivity.this, WidgetsActivity.class));
                } else {
                    startActivity(new Intent(MainActivity.this, CreatureActivity.class));
                }
            }
        }));

        upd = new UpdateButton(this);
        float d = getResources().getDisplayMetrics().density;
        final FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams((int) (86 * d), (int) (96 * d), Gravity.TOP | Gravity.RIGHT);
        lp.topMargin = (int) (34 * d);
        lp.rightMargin = (int) (10 * d);
        root.addView(upd, lp);
        final int baseTop = lp.topMargin;
        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override
            public WindowInsets onApplyWindowInsets(View v, WindowInsets in) {
                lp.topMargin = baseTop + in.getSystemWindowInsetTop() - (int) (24 * getResources().getDisplayMetrics().density);
                if (lp.topMargin < 0) lp.topMargin = 0;
                upd.setLayoutParams(lp);
                return in;
            }
        });
        upd.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Updater.start(MainActivity.this);
            }
        });
        setContentView(root);
    }

    @Override
    protected void onResume() {
        super.onResume();
        resumed = true;
        Updater.listen(new Runnable() {
            @Override
            public void run() {
                upd.sync();
            }
        });
        upd.sync();
        upd.removeCallbacks(poll);
        poll.run();
    }

    @Override
    protected void onPause() {
        resumed = false;
        upd.removeCallbacks(poll);
        Updater.listen(null);
        super.onPause();
    }
}
