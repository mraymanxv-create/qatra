package com.qatra.app;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;

// ينبّه عند انتهاء المؤقّت حتى لو نام النظام
public class TimerReceiver extends BroadcastReceiver {
    private static Ringtone tone;

    static PendingIntent pending(Context c) {
        Intent i = new Intent(c, TimerReceiver.class);
        return PendingIntent.getBroadcast(c, 21, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static void schedule(Context c, long endMs) {
        try {
            AlarmManager am = c.getSystemService(AlarmManager.class);
            if (am.canScheduleExactAlarms()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endMs, pending(c));
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endMs, pending(c));
        } catch (Exception e) {
            // نعتمد على عدّاد الخدمة
        }
    }

    static void cancel(Context c) {
        try {
            c.getSystemService(AlarmManager.class).cancel(pending(c));
        } catch (Exception e) {
        }
    }

    // اهتزاز + نغمة المنبّه ٦ ثوانٍ
    static void ring(Context c) {
        try {
            Vibrator v = c.getSystemService(Vibrator.class);
            if (v != null) v.vibrate(VibrationEffect.createWaveform(new long[]{0, 450, 220, 450, 220, 450}, -1));
        } catch (Exception e) {
        }
        try {
            if (tone != null) tone.stop();
            tone = RingtoneManager.getRingtone(c.getApplicationContext(), RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM));
            if (tone != null) {
                tone.play();
                new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        try {
                            if (tone != null) tone.stop();
                        } catch (Exception e) {
                        }
                    }
                }, 6000);
            }
        } catch (Exception e) {
        }
    }

    @Override
    public void onReceive(Context c, Intent i) {
        SharedPreferences p = c.getSharedPreferences("qatra", Context.MODE_PRIVATE);
        long end = p.getLong("t_end", 0);
        if (end == 0 || System.currentTimeMillis() < end - 1500) return;
        if (DropService.instance != null) {
            DropService.instance.timerDone();
        } else {
            p.edit().remove("t_end").apply();
            ring(c);
        }
    }
}
