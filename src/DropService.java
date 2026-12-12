package com.qatra.app;

import android.accessibilityservice.AccessibilityService;
import android.app.KeyguardManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.media.AudioManager;
import android.os.BatteryManager;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.Surface;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;

public class DropService extends AccessibilityService {
    static DropService instance;
    static String lastError = "";
    private final Handler main = new Handler(Looper.getMainLooper());
    private DropView view;
    private ChargeView charge;
    private UnlockView unlock;
    private EdgeView edge;
    private boolean listening = false;

    private final BroadcastReceiver power = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            String action = intent.getAction();
            if (Intent.ACTION_POWER_CONNECTED.equals(action)) {
                main.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        showCharge();
                    }
                }, 350);
            } else if (Intent.ACTION_USER_PRESENT.equals(action)) {
                main.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        showUnlock(false);
                    }
                }, 250);
            } else {
                removeCharge();
            }
        }
    };

    @Override
    protected void onServiceConnected() {
        instance = this;
        ClockWidget.watch(this);
        ClockWidget.updateAll(this);
        watchBluetooth();
        resumeTimer();
        if (!listening) {
            IntentFilter filter = new IntentFilter(Intent.ACTION_POWER_CONNECTED);
            filter.addAction(Intent.ACTION_POWER_DISCONNECTED);
            filter.addAction(Intent.ACTION_USER_PRESENT);
            registerReceiver(power, filter);
            listening = true;
        }
    }

    @Override
    public void onDestroy() {
        remove();
        removeCharge();
        removeUnlock();
        removeEdge();
        removePanel();
        try { if (bt != null) unregisterReceiver(bt); } catch (Throwable ignored) { }
        if (listening) {
            unregisterReceiver(power);
            listening = false;
        }
        instance = null;
        super.onDestroy();
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) { }

    @Override
    public void onInterrupt() { }

    // أزرار الصوت: نراقبها ونترك النظام يعالجها كالمعتاد
    @Override
    protected boolean onKeyEvent(KeyEvent event) {
        int code = event.getKeyCode();
        if (code == KeyEvent.KEYCODE_VOLUME_UP || code == KeyEvent.KEYCODE_VOLUME_DOWN) {
            try {
                if (prefs().getInt("vp_mode", 0) != 2 && ownPanelPossible()) {
                    if (event.getAction() == KeyEvent.ACTION_DOWN) volumeKey(code == KeyEvent.KEYCODE_VOLUME_UP);
                    return true;
                }
            } catch (Throwable t) {
                lastError = "لوحة الصوت: " + t;
                return false;
            }
        }
        if (event.getAction() == KeyEvent.ACTION_DOWN
                && (code == KeyEvent.KEYCODE_VOLUME_UP || code == KeyEvent.KEYCODE_VOLUME_DOWN)) {
            final boolean up = code == KeyEvent.KEYCODE_VOLUME_UP;
            main.postDelayed(new Runnable() {
                @Override
                public void run() {
                    showVolume(up, volumeLevel());
                }
            }, 70);
        }
        return false;
    }

    // نأخذ زرّي الصوت فقط في الوضع العمودي وخارج المكالمات الواردة
    private boolean ownPanelPossible() {
        AudioManager am = getSystemService(AudioManager.class);
        int mode = am.getMode();
        if (mode == AudioManager.MODE_RINGTONE) return false;
        WindowManager wm = getSystemService(WindowManager.class);
        return wm.getDefaultDisplay().getRotation() == Surface.ROTATION_0;
    }

    // ===== سماعات البلوتوث =====
    private BroadcastReceiver bt;
    private long btLast;
    private String btLastAddr = "";

    void watchBluetooth() {
        try {
            if (bt != null) {
                unregisterReceiver(bt);
                bt = null;
            }
            bt = new BroadcastReceiver() {
                @Override
                public void onReceive(Context ctx, Intent i) {
                    onBluetooth(i);
                }
            };
            registerReceiver(bt, new IntentFilter(android.bluetooth.BluetoothDevice.ACTION_ACL_CONNECTED));
        } catch (Throwable t) {
            lastError = "بلوتوث: " + t;
        }
    }

    private void onBluetooth(Intent i) {
        try {
            if (!prefs().getBoolean("fx_bt", true)) return;
            if (android.os.Build.VERSION.SDK_INT >= 31
                    && checkSelfPermission("android.permission.BLUETOOTH_CONNECT") != android.content.pm.PackageManager.PERMISSION_GRANTED) return;
            android.bluetooth.BluetoothDevice dev = i.getParcelableExtra(android.bluetooth.BluetoothDevice.EXTRA_DEVICE);
            if (dev == null) return;
            android.bluetooth.BluetoothClass cls = dev.getBluetoothClass();
            if (cls != null && cls.getMajorDeviceClass() != android.bluetooth.BluetoothClass.Device.Major.AUDIO_VIDEO) return;
            long now = android.os.SystemClock.uptimeMillis();
            String addr = String.valueOf(dev.getAddress());
            if (addr.equals(btLastAddr) && now - btLast < 4000) return;
            btLast = now;
            btLastAddr = addr;
            String name = dev.getName();
            show(btNote(name == null || name.isEmpty() ? "سماعات" : name));
        } catch (Throwable t) {
            lastError = "بلوتوث: " + t;
        }
    }

    private Note btNote(String name) {
        Intent s = new Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS);
        s.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        android.app.PendingIntent open = android.app.PendingIntent.getActivity(this, 21, s,
                android.app.PendingIntent.FLAG_UPDATE_CURRENT | android.app.PendingIntent.FLAG_IMMUTABLE);
        return new Note(getPackageName(), "البلوتوث", name, "متصل", Art.headphones(160), open);
    }

    void testBluetooth() {
        show(btNote("FLUX Buds"));
    }

    private int volStream = AudioManager.STREAM_MUSIC;
    private VolumeView panel;

    private void volumeKey(final boolean up) {
        AudioManager am = getSystemService(AudioManager.class);
        int mode = am.getMode();
        volStream = (mode == AudioManager.MODE_IN_CALL || mode == AudioManager.MODE_IN_COMMUNICATION)
                ? AudioManager.STREAM_VOICE_CALL : AudioManager.STREAM_MUSIC;
        am.adjustStreamVolume(volStream, up ? AudioManager.ADJUST_RAISE : AudioManager.ADJUST_LOWER, 0);
        final float level = levelOf(volStream);
        main.post(new Runnable() {
            @Override
            public void run() {
                showPanel(level);
                showVolume(up, level);
            }
        });
    }

    private float levelOf(int stream) {
        try {
            AudioManager am = getSystemService(AudioManager.class);
            int max = am.getStreamMaxVolume(stream);
            return max <= 0 ? 0f : am.getStreamVolume(stream) / (float) max;
        } catch (Exception e) {
            return 0.5f;
        }
    }

    // يُستدعى عند سحب الإصبع على اللوحة
    void setVolume(float level) {
        try {
            AudioManager am = getSystemService(AudioManager.class);
            int max = am.getStreamMaxVolume(volStream);
            am.setStreamVolume(volStream, Math.round(level * max), 0);
        } catch (Exception ignored) { }
    }

    void showPanel(float level) {
        try {
            if (panel == null) {
                float d = getResources().getDisplayMetrics().density;
                WindowManager wm = getSystemService(WindowManager.class);
                int h = (int) (VolumeView.H * d);
                int screenHeight = wm.getMaximumWindowMetrics().getBounds().height();
                int y = Math.max(0, (int) (screenHeight * prefs().getInt("vol_y", 50) / 100f - h / 2f));
                panel = new VolumeView(this, Math.min(1, prefs().getInt("vp_mode", 0)), new Runnable() {
                    @Override
                    public void run() {
                        removePanel();
                    }
                });
                if (!addAt(wm, panel, (int) (VolumeView.W * d), h, Gravity.TOP | Gravity.RIGHT, y, 0)) {
                    panel = null;
                    return;
                }
            }
            panel.show(level);
        } catch (Exception e) {
            lastError = "لوحة الصوت: " + e;
        }
    }

    void demoPanel() {
        volStream = AudioManager.STREAM_MUSIC;
        removePanel();
        showPanel(0.7f);
        main.postDelayed(new Runnable() {
            @Override
            public void run() {
                showPanel(0.3f);
            }
        }, 1000);
    }

    private void removePanel() {
        removeView(panel);
        panel = null;
    }

    private float volumeLevel() {
        try {
            AudioManager am = getSystemService(AudioManager.class);
            int max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
            return max <= 0 ? 0.5f : am.getStreamVolume(AudioManager.STREAM_MUSIC) / (float) max;
        } catch (Exception e) {
            return 0.5f;
        }
    }

    private SharedPreferences prefs() {
        return getSharedPreferences("qatra", MODE_PRIVATE);
    }

    void show(final Note note) {
        main.post(new Runnable() {
            @Override
            public void run() {
                showNow(note);
            }
        });
    }

    private void showNow(Note note) {
        KeyguardManager keys = getSystemService(KeyguardManager.class);
        if (keys != null && keys.isKeyguardLocked()) return; // لا نكشف الرسائل على شاشة القفل
        WindowManager wm = getSystemService(WindowManager.class);
        if (wm.getDefaultDisplay().getRotation() != Surface.ROTATION_0) return;
        removeCharge();
        if (view != null) {
            view.update(note);
            return;
        }
        view = new DropView(this, note, notch(wm), screenWidth(wm), new Runnable() {
            @Override
            public void run() {
                remove();
            }
        });
        if (!add(wm, view, view.windowHeight(), 0)) view = null;
    }

    String showCharge() {
        try {
            WindowManager wm = getSystemService(WindowManager.class);
            if (wm.getDefaultDisplay().getRotation() != Surface.ROTATION_0) return "الهاتف ليس بالوضع العمودي";
            remove();
            removeCharge();
            BatteryManager battery = getSystemService(BatteryManager.class);
            int level = battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
            charge = new ChargeView(this, level, notch(wm), screenWidth(wm), new Runnable() {
                @Override
                public void run() {
                    removeCharge();
                }
            });
            // لا تحجب اللمس أثناء حركة الشحن
            if (!add(wm, charge, charge.windowHeight(), WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE)) {
                charge = null;
                return "تعذر فتح النافذة";
            }
            return "تم تشغيل الحركة (" + level + "%)";
        } catch (Exception e) {
            lastError = "شحن: " + e;
            return lastError;
        }
    }

    // دوامة الفتح
    void showUnlock(boolean force) {
        try {
            if (!force && !prefs().getBoolean("fx_unlock", true)) return;
            WindowManager wm = getSystemService(WindowManager.class);
            if (wm.getDefaultDisplay().getRotation() != Surface.ROTATION_0) return;
            removeUnlock();
            unlock = new UnlockView(this, notch(wm), screenWidth(wm), new Runnable() {
                @Override
                public void run() {
                    removeUnlock();
                }
            });
            if (!add(wm, unlock, unlock.windowHeight(), WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE)) unlock = null;
        } catch (Exception e) {
            lastError = "فتح: " + e;
        }
    }

    // تأثير الصوت على حافة الأزرار
    void showVolume(boolean up, float level) {
        try {
            SharedPreferences s = prefs();
            boolean ripples = s.getBoolean("fx_ripple", true), dots = s.getBoolean("fx_dots", true);
            if (!ripples && !dots) return;
            WindowManager wm = getSystemService(WindowManager.class);
            if (wm.getDefaultDisplay().getRotation() != Surface.ROTATION_0) return;
            if (edge == null) {
                float d = getResources().getDisplayMetrics().density;
                edge = new EdgeView(this, ripples, dots, new Runnable() {
                    @Override
                    public void run() {
                        removeEdge();
                    }
                });
                int h = (int) (EdgeView.H * d);
                int screenHeight = wm.getMaximumWindowMetrics().getBounds().height();
                int y = Math.max(0, (int) (screenHeight * s.getInt("vol_y", 50) / 100f - h / 2f));
                if (!addAt(wm, edge, (int) (EdgeView.W * d), h, Gravity.TOP | Gravity.RIGHT, y,
                        WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE)) {
                    edge = null;
                    return;
                }
            }
            edge.pulse(up, level);
        } catch (Exception e) {
            lastError = "صوت: " + e;
        }
    }

    void testVolume() {
        showVolume(true, 0.6f);
        main.postDelayed(new Runnable() {
            @Override
            public void run() {
                showVolume(false, 0.35f);
            }
        }, 900);
    }

    // مكان الكاميرا يقرأ من الهاتف نفسه
    private Rect notch(WindowManager wm) {
        WindowInsets insets = wm.getMaximumWindowMetrics().getWindowInsets();
        if (insets.getDisplayCutout() == null) return null;
        Rect r = insets.getDisplayCutout().getBoundingRectTop();
        return r.isEmpty() ? null : r;
    }

    private int screenWidth(WindowManager wm) {
        return wm.getMaximumWindowMetrics().getBounds().width();
    }

    private boolean add(WindowManager wm, View v, int height, int extraFlags) {
        return addAt(wm, v, WindowManager.LayoutParams.MATCH_PARENT, height, Gravity.TOP | Gravity.LEFT, 0, extraFlags);
    }

    private boolean addAt(WindowManager wm, View v, int width, int height, int gravity, int y, int extraFlags) {
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(
                width,
                height,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                        | extraFlags,
                PixelFormat.TRANSLUCENT);
        p.gravity = gravity;
        p.x = 0;
        p.y = y;
        p.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        p.setFitInsetsTypes(0);
        try {
            wm.addView(v, p);
            return true;
        } catch (Exception e) {
            lastError = "نافذة: " + e;
            return false;
        }
    }

    private void removeView(View v) {
        if (v == null) return;
        try {
            getSystemService(WindowManager.class).removeView(v);
        } catch (Exception ignored) { }
    }

    private void removeCharge() {
        removeView(charge);
        charge = null;
    }

    private void removeUnlock() {
        removeView(unlock);
        unlock = null;
    }

    private void removeEdge() {
        removeView(edge);
        edge = null;
    }

    // ===== قطرة المكالمات =====
    void hideCall() {
        main.post(new Runnable() {
            @Override
            public void run() {
                if (view != null && view.isCall()) view.dismiss();
            }
        });
    }

    void testCall() {
        show(new Note(getPackageName(), "الهاتف", "اسم المتصل", "مكالمة واردة", Art.phone(160), null, 8000, true));
    }

    // ===== قطرة المؤقّت =====
    private TimerView timerView;
    private final Runnable timerTick = new Runnable() {
        @Override
        public void run() {
            SharedPreferences p = prefs();
            long end = p.getLong("t_end", 0);
            if (end == 0) {
                removeTimerView();
                return;
            }
            long left = end - System.currentTimeMillis();
            if (left <= 0) {
                timerDone();
                return;
            }
            if (timerView == null && p.getBoolean("fx_timer", true)) addTimerView();
            if (timerView != null) timerView.set(left, p.getLong("t_total", left));
            main.postDelayed(this, 250);
        }
    };

    private void addTimerView() {
        try {
            WindowManager wm = getSystemService(WindowManager.class);
            if (wm.getDefaultDisplay().getRotation() != Surface.ROTATION_0) return;
            float d = getResources().getDisplayMetrics().density;
            Rect n = notch(wm);
            int y = n == null ? (int) (34 * d) : n.bottom + (int) (6 * d);
            timerView = new TimerView(this);
            if (!addAt(wm, timerView, TimerView.widthPx(d), TimerView.heightPx(d),
                    Gravity.TOP | Gravity.CENTER_HORIZONTAL, y, WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE)) timerView = null;
        } catch (Exception e) {
            timerView = null;
        }
    }

    private void removeTimerView() {
        removeView(timerView);
        timerView = null;
    }

    void startTimer(final long ms) {
        main.post(new Runnable() {
            @Override
            public void run() {
                long end = System.currentTimeMillis() + ms;
                prefs().edit().putLong("t_end", end).putLong("t_total", ms).apply();
                TimerReceiver.schedule(DropService.this, end);
                main.removeCallbacks(timerTick);
                removeTimerView();
                main.post(timerTick);
            }
        });
    }

    void stopTimer() {
        main.post(new Runnable() {
            @Override
            public void run() {
                prefs().edit().remove("t_end").apply();
                TimerReceiver.cancel(DropService.this);
                main.removeCallbacks(timerTick);
                removeTimerView();
            }
        });
    }

    void resumeTimer() {
        main.removeCallbacks(timerTick);
        if (prefs().getLong("t_end", 0) != 0) main.post(timerTick);
    }

    void timerDone() {
        main.post(new Runnable() {
            @Override
            public void run() {
                prefs().edit().remove("t_end").apply();
                TimerReceiver.cancel(DropService.this);
                main.removeCallbacks(timerTick);
                removeTimerView();
                TimerReceiver.ring(DropService.this);
                showNow(new Note(getPackageName(), "المؤقّت", "انتهى المؤقّت", "انتهى الوقت", Art.timerIcon(160), null, 7000, false));
            }
        });
    }

    private void remove() {
        removeView(view);
        view = null;
    }
}
