package com.qatra.app;

import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;

// يقرأ ميلان الهاتف (الجاذبية) ويعطي قيمتين ناعمتين بين -1 و 1
final class Tilt implements SensorEventListener {
    static float x, y;           // القيمة الناعمة
    private static float tx, ty; // القيمة الخام
    private static int users;
    private static Tilt me;
    private static SensorManager sm;

    static String kind = "لم يبدأ";
    static int events;

    static synchronized void start(Context c) {
        users++;
        if (me != null) return;
        try {
            sm = (SensorManager) c.getApplicationContext().getSystemService(Context.SENSOR_SERVICE);
            int[] types = {Sensor.TYPE_GRAVITY, Sensor.TYPE_ACCELEROMETER, Sensor.TYPE_LINEAR_ACCELERATION};
            String[] names = {"gravity", "accelerometer", "linear"};
            for (int i = 0; i < types.length; i++) {
                Sensor s = sm.getDefaultSensor(types[i]);
                if (s == null) continue;
                Tilt t = new Tilt();
                if (sm.registerListener(t, s, SensorManager.SENSOR_DELAY_GAME)) {
                    me = t;
                    kind = names[i];
                    return;
                }
            }
            kind = "لا يوجد مستشعر";
        } catch (Throwable t) {
            kind = "خطأ: " + t;
            me = null;
        }
    }

    static synchronized void stop() {
        if (users > 0) users--;
        if (users == 0 && me != null) {
            try { sm.unregisterListener(me); } catch (Throwable t) { }
            me = null;
        }
    }

    // تنعيم يُستدعى عند كل رسم
    static void smooth() {
        x += (tx - x) * 0.12f;
        y += (ty - y) * 0.12f;
    }

    @Override
    public void onSensorChanged(SensorEvent e) {
        events++;
        float gx = e.values[0] / 9.81f, gy = e.values[1] / 9.81f;
        tx = Math.max(-1f, Math.min(1f, -gx * 1.6f));
        ty = Math.max(-1f, Math.min(1f, gy * 1.6f));
    }

    @Override
    public void onAccuracyChanged(Sensor s, int a) { }
}
