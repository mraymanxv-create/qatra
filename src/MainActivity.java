package com.qatra.app;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;

public class MainActivity extends Activity {
    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        setContentView(new OrbitView(this, new OrbitView.Pick() {
            @Override
            public void on(int index) {
                if (index == 0) {
                    startActivity(new Intent(MainActivity.this, NotifActivity.class));
                } else if (index == 1) {
                    startActivity(new Intent(MainActivity.this, EffectsActivity.class));
                } else if (index == 2) {
                    startActivity(new Intent(MainActivity.this, WidgetsActivity.class));
                } else {
                    Toast.makeText(MainActivity.this, "قريباً", Toast.LENGTH_SHORT).show();
                }
            }
        }));
    }
}
