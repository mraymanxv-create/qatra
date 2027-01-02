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
    private CornerDock dock;
    private VoiceAgent voice;
    private CamTapView camFx;
    private View camCatcher;
    private DockBarView dockBar;
    private WindowManager.LayoutParams dockLp;
    private boolean dockBig;
    private long dockClosed;
    private long camLast;
    private Motion motion;
    private PanelRing ring;
    private StandbyView standby;
    private WindowManager.LayoutParams standbyLp;
    private final Runnable standbyRun = new Runnable() {
        @Override
        public void run() {
            showStandby(false);
        }
    };

    void voiceStart() {
        if (standby != null) return;
        if (voice == null) voice = new VoiceAgent(this);
        voice.start();
    }

    private void voiceStop() {
        if (voice != null) voice.stop();
    }

    void resetDock() {
        if (dock == null) return;
        dock.remove();
        dock.changed();
    }

    private final BroadcastReceiver power = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            String action = intent.getAction();
            if (Intent.ACTION_POWER_CONNECTED.equals(action)) {
                main.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        if (quiet) applyPause();
                        showCharge();
                        // حركة الشحن أولاً ثم وضع المكتب
                        main.removeCallbacks(standbyRun);
                        if (prefs().getBoolean("fx_standby", true)) main.postDelayed(standbyRun, charge != null ? 4300 : 0);
                    }
                }, 350);
            } else if (Intent.ACTION_USER_PRESENT.equals(action)) {
                if (glassBar != null) glassBar.stop();
                removePanel();
                main.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        if (quiet) applyPause();
                        showUnlock(false);
                    }
                }, 250);
            } else if (Intent.ACTION_SCREEN_OFF.equals(action)) {
                if (glassBar != null) glassBar.stop();
                voiceStop();
                remove();
                removePanel();
                removeEdge();
            } else if (Intent.ACTION_SCREEN_ON.equals(action)) {
                // المؤقت لا يتقدم والهاتف نائم ، فنتأكد من انتهاء الهدوء عند إضاءة الشاشة
                if (quiet) applyPause();
                NowBar.update(DropService.this);
            } else {
                main.removeCallbacks(standbyRun);
                removeCharge();
                if (standby != null) standby.close();
            }
        }
    };

    private GlassBar glassBar;

    // وضع المكتب مفتوح
    static boolean standing() {
        return instance != null && instance.standby != null;
    }

    void glassCheck() {
        if (glassBar != null) glassBar.check();
    }

    @Override
    protected void onServiceConnected() {
        instance = this;
        if (glassBar == null) glassBar = new GlassBar(this);
        if (ring == null) ring = new PanelRing(this);
        if (dock == null) dock = new CornerDock(this);
        dock.changed();
        if (motion == null) motion = new Motion(this);
        camSync();
        ClockWidget.watch(this);
        ClockWidget.updateAll(this);
        watchBluetooth();
        if (!listening) {
            IntentFilter filter = new IntentFilter(Intent.ACTION_POWER_CONNECTED);
            filter.addAction(Intent.ACTION_POWER_DISCONNECTED);
            filter.addAction(Intent.ACTION_USER_PRESENT);
            filter.addAction(Intent.ACTION_SCREEN_ON);
            filter.addAction(Intent.ACTION_SCREEN_OFF);
            registerReceiver(power, filter);
            listening = true;
            NowBar.start(this);
        }
        applyPause();
        glassCheck();
    }

    // ===== هدوء مؤقت =====
    private boolean quiet;
    private final Runnable pauseCheck = new Runnable() {
        @Override
        public void run() {
            applyPause();
        }
    };

    // يطابق ما على الشاشة مع حالة الهدوء ، دون لمس أي إعداد
    void applyPause() {
        main.removeCallbacks(pauseCheck);
        if (Store.paused(this)) {
            quiet = true;
            hideEffects();
            long until = prefs().getLong(Store.PAUSE, 0);
            if (until != Long.MAX_VALUE) {
                main.postDelayed(pauseCheck, Math.max(500, until - System.currentTimeMillis()));
            }
        } else if (quiet) {
            quiet = false;
            if (dock != null) dock.changed();
            camSync();
            glassCheck();
        }
    }

    private void hideEffects() {
        if (glassBar != null) glassBar.stop();
        main.removeCallbacks(standbyRun);
        main.removeCallbacks(camSyncRun);
        removeStandby();
        remove();
        removeCharge();
        removeUnlock();
        removeEdge();
        removePanel();
        removeCamCatcher();
        removeCamFx();
        removeDockBar();
        voiceStop();
        if (ring != null) ring.stop();
        if (motion != null) motion.reset();
        if (dock != null) dock.remove();
    }

    @Override
    public void onDestroy() {
        if (ring != null) ring.stop();
        if (PopupCloser.running != null) PopupCloser.running.finish("توقف");
        if (glassBar != null) glassBar.stop();
        main.removeCallbacks(pauseCheck);
        main.removeCallbacks(standbyRun);
        removeStandby();
        remove();
        removeCharge();
        removeUnlock();
        removeEdge();
        removePanel();
        removeCamCatcher();
        removeCamFx();
        removeDockBar();
        voiceStop();
        if (motion != null) motion.remove();
        if (dock != null) dock.remove();
        try { if (bt != null) unregisterReceiver(bt); } catch (Throwable ignored) { }
        if (listening) {
            unregisterReceiver(power);
            NowBar.stop(this);
            listening = false;
        }
        instance = null;
        super.onDestroy();
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (standby != null) return; // لا نضيف نوافذ فوق وضع المكتب
        if (quiet) {
            if (!Store.paused(this)) applyPause();
            return;
        }
        // تغيّر المحتوى تطلبه الهالة وحدها ، ولا يمر على بقية الميزات
        if (event.getEventType() == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) {
            if (ring != null) ring.onEvent(event);
            return;
        }
        if (motion != null) motion.onEvent(event);
        if (ring != null) ring.onEvent(event);
        int type = event.getEventType();
        if (type == AccessibilityEvent.TYPE_VIEW_CLICKED || type == AccessibilityEvent.TYPE_VIEW_SCROLLED) return;
        if (dock != null) dock.changed();
        main.removeCallbacks(camSyncRun);
        main.postDelayed(camSyncRun, 350);
    }

    @Override
    public void onConfigurationChanged(android.content.res.Configuration config) {
        super.onConfigurationChanged(config);
        voiceStop();
        resetDock();
        removeCamCatcher();
        camSync();
        glassCheck();
    }

    @Override
    public void onInterrupt() { }

    // أزرار الصوت: نراقبها ونترك النظام يعالجها كالمعتاد
    @Override
    protected boolean onKeyEvent(KeyEvent event) {
        int code = event.getKeyCode();
        // أثناء الهدوء تبقى أزرار الصوت للنظام
        if (Store.paused(this)) return false;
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
            if (!prefs().getBoolean("fx_notif", true)) return;
            if (checkSelfPermission("android.permission.BLUETOOTH_CONNECT") != android.content.pm.PackageManager.PERMISSION_GRANTED) return;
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
        if (Store.paused(this)) return;
        try {
            if (panel == null) {
                float d = getResources().getDisplayMetrics().density;
                WindowManager wm = getSystemService(WindowManager.class);
                int mode = prefs().getInt("vp_mode", 0);
                int h = (int) (VolumeView.heightDp(mode) * d);
                int screenHeight = wm.getMaximumWindowMetrics().getBounds().height();
                int y = Math.max(0, (int) (screenHeight * prefs().getInt("vol_y", VolumeView.defaultY(mode)) / 100f - h / 2f));
                panel = new VolumeView(this, mode, new Runnable() {
                    @Override
                    public void run() {
                        removePanel();
                    }
                });
                if (!addAt(wm, panel, (int) (VolumeView.widthDp(mode) * d), h, Gravity.TOP | Gravity.RIGHT, y, 0)) {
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
        if (standby != null || Store.paused(this)) return;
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
        if (Store.paused(this)) return "FLUX في هدوء مؤقت";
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

    void previewMotion(boolean open) {
        if (motion != null && !Store.paused(this)) motion.preview(open);
    }

    // ===== وضع المكتب الزجاجي =====
    void showStandby(boolean test) {
        try {
            if (standby != null || Store.paused(this)) return;
            if (!test) {
                // موصول بالشاحن ولو أوقف الهاتف الشحن لحماية البطارية
                Intent b = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
                if (b == null || b.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) == 0) return;
                if (getSystemService(AudioManager.class).getMode() != AudioManager.MODE_NORMAL) return;
                KeyguardManager keys = getSystemService(KeyguardManager.class);
                if (dock != null && !keys.isKeyguardLocked() && dock.gameOnTop()) return;
            }
            removeCharge();
            remove();
            removeUnlock();
            removeEdge();
            removePanel();
            removeCamFx();
            removeCamCatcher();
            removeDockBar();
            if (dock != null) dock.remove();
            WindowManager wm = getSystemService(WindowManager.class);
            standbyLp = new WindowManager.LayoutParams(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                            | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                            | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
                            | WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                            | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON,
                    PixelFormat.OPAQUE);
            standbyLp.screenOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT;
            standbyLp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
            standbyLp.setFitInsetsTypes(0);
            standbyLp.screenBrightness = standbyLevel();
            if (glassBar != null) glassBar.stop();
            standby = new StandbyView(this);
            wm.addView(standby, standbyLp);
        } catch (Throwable t) {
            lastError = "وضع المكتب: " + t;
            standby = null;
        }
    }

    // -1 = سطوع الهاتف
    private float standbyLevel() {
        SharedPreferences s = prefs();
        int percent = s.getInt("sb_bright", 0);
        if (s.getBoolean("sb_night", false)) {
            java.util.Calendar c = java.util.Calendar.getInstance();
            int now = c.get(java.util.Calendar.HOUR_OF_DAY) * 60 + c.get(java.util.Calendar.MINUTE);
            int from = s.getInt("sb_from", 23 * 60), to = s.getInt("sb_to", 6 * 60);
            boolean night = from <= to ? now >= from && now < to : now >= from || now < to;
            if (night) percent = s.getInt("sb_night_bright", 5);
        }
        return percent <= 0 ? -1f : percent / 100f;
    }

    void standbyBrightness() {
        try {
            if (standby == null || standbyLp.screenBrightness == standbyLevel()) return;
            standbyLp.screenBrightness = standbyLevel();
            getSystemService(WindowManager.class).updateViewLayout(standby, standbyLp);
        } catch (Throwable t) {
            lastError = "وضع المكتب: " + t;
        }
    }

    void removeStandby() {
        if (standby == null) return;
        removeView(standby);
        standby = null;
        glassCheck();
        if (dock != null) dock.changed();
        main.postDelayed(camSyncRun, 350);
    }

    // دوامة الفتح
    void showUnlock(boolean force) {
        try {
            if (Store.paused(this) || (!force && !prefs().getBoolean("fx_unlock", true))) return;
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

    // ===== الضغط على الكاميرا =====
    private final Runnable camSyncRun = new Runnable() {
        @Override
        public void run() {
            camSync();
        }
    };

    // نافذة صغيرة شفافة فوق الكاميرا تلتقط اللمسة، وتختفي في الألعاب والقفل والوضع الأفقي
    void camSync() {
        try {
            boolean want = standby == null && !Store.paused(this) && prefs().getBoolean("fx_cam", true);
            KeyguardManager keys = getSystemService(KeyguardManager.class);
            WindowManager wm = getSystemService(WindowManager.class);
            if (want && keys != null && keys.isKeyguardLocked()) want = false;
            if (want && wm.getDefaultDisplay().getRotation() != Surface.ROTATION_0) want = false;
            if (want && dock != null && dock.gameOnTop()) want = false;
            if (!want) {
                removeCamCatcher();
                return;
            }
            if (camCatcher != null) return;
            float d = getResources().getDisplayMetrics().density;
            Rect n = notch(wm);
            int sw = screenWidth(wm);
            float cx = n != null ? n.exactCenterX() : sw / 2f;
            int w = (int) (Math.max(n != null ? n.width() : 0, 30 * d) + 24 * d);
            int h = (int) Math.max(n != null ? n.bottom + 6 * d : 0, 40 * d);
            View v = new View(this);
            v.setOnTouchListener(new View.OnTouchListener() {
                @Override
                public boolean onTouch(View view, android.view.MotionEvent e) {
                    int a = e.getActionMasked();
                    if (a == android.view.MotionEvent.ACTION_DOWN) return true;
                    if (a == android.view.MotionEvent.ACTION_UP
                            && e.getX() >= 0 && e.getX() <= view.getWidth()
                            && e.getY() >= 0 && e.getY() <= view.getHeight()) {
                        view.performHapticFeedback(android.view.HapticFeedbackConstants.CONTEXT_CLICK);
                        showCamTap();
                    }
                    return true;
                }
            });
            WindowManager.LayoutParams p = new WindowManager.LayoutParams(w, h,
                    WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                            | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                            | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                            | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                    PixelFormat.TRANSLUCENT);
            p.gravity = Gravity.TOP | Gravity.LEFT;
            p.x = (int) (cx - w / 2f);
            p.y = 0;
            p.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
            p.setFitInsetsTypes(0);
            wm.addView(v, p);
            camCatcher = v;
        } catch (Throwable t) {
            lastError = "كاميرا: " + t;
            camCatcher = null;
        }
    }

    void showCamTap() {
        try {
            if (Store.paused(this)) return;
            long now = android.os.SystemClock.uptimeMillis();
            if (now - camLast < 350) return;
            camLast = now;
            WindowManager wm = getSystemService(WindowManager.class);
            if (wm.getDefaultDisplay().getRotation() != Surface.ROTATION_0) return;
            removeCamFx();
            camFx = new CamTapView(this, notch(wm), screenWidth(wm), new Runnable() {
                @Override
                public void run() {
                    removeCamFx();
                }
            });
            if (!add(wm, camFx, camFx.windowHeight(), WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE)) camFx = null;
            camSync();
            if (prefs().getBoolean("va_cam", false)) voiceStart();
            else if (prefs().getBoolean("fx_dock", true)) showDockBar();
        } catch (Exception e) {
            lastError = "ضغط الكاميرا: " + e;
        }
    }

    private void removeCamFx() {
        removeView(camFx);
        camFx = null;
    }

    private void removeCamCatcher() {
        removeView(camCatcher);
        camCatcher = null;
    }

    // ===== شريط التطبيقات النازل من الكاميرا =====
    boolean dockExpanded() {
        return dockBig;
    }

    void showDockBar() {
        try {
            if (Store.paused(this)) return;
            if (dockBar != null) {
                dockBar.close();
                return;
            }
            if (android.os.SystemClock.uptimeMillis() - dockClosed < 600) return;
            WindowManager wm = getSystemService(WindowManager.class);
            if (wm.getDefaultDisplay().getRotation() != Surface.ROTATION_0) return;
            float d = getResources().getDisplayMetrics().density;
            Rect n = notch(wm);
            int sw = screenWidth(wm);
            float cx = n != null ? n.exactCenterX() : sw / 2f;
            float cy = n != null ? n.bottom : 30 * d;
            int w = (int) (DockBarView.W * d), h = (int) (DockBarView.H * d);
            int x = (int) Math.max(8 * d, Math.min(sw - w - 8 * d, cx - w / 2f));
            int y = (int) (cy + 14 * d);
            dockBig = false;
            dockBar = new DockBarView(this, this, x, y);
            dockLp = new WindowManager.LayoutParams(w, h,
                    WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                            | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                            | WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
                            | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                            | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                    PixelFormat.TRANSLUCENT);
            dockLp.gravity = Gravity.TOP | Gravity.LEFT;
            dockLp.x = x;
            dockLp.y = y;
            dockLp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
            dockLp.setFitInsetsTypes(0);
            wm.addView(dockBar, dockLp);
        } catch (Throwable t) {
            lastError = "الشريط: " + t;
            dockBar = null;
        }
    }

    // أثناء سحب الأيقونة تتحول النافذة إلى كامل الشاشة كي ترسم النافذة العائمة تحت الإصبع
    void dockExpand() {
        try {
            if (dockBar == null || dockBig) return;
            dockBig = true;
            dockLp.width = WindowManager.LayoutParams.MATCH_PARENT;
            dockLp.height = WindowManager.LayoutParams.MATCH_PARENT;
            dockLp.x = 0;
            dockLp.y = 0;
            dockLp.flags &= ~WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH;
            getSystemService(WindowManager.class).updateViewLayout(dockBar, dockLp);
        } catch (Throwable t) {
            lastError = "الشريط: " + t;
        }
    }

    void dockCollapse() {
        try {
            if (dockBar == null || !dockBig) return;
            WindowManager wm = getSystemService(WindowManager.class);
            float d = getResources().getDisplayMetrics().density;
            dockBig = false;
            dockLp.width = (int) (DockBarView.W * d);
            dockLp.height = (int) (DockBarView.H * d);
            dockLp.flags |= WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH;
            Rect n = notch(wm);
            int sw = screenWidth(wm);
            float cx = n != null ? n.exactCenterX() : sw / 2f;
            float cy = n != null ? n.bottom : 30 * d;
            dockLp.x = (int) Math.max(8 * d, Math.min(sw - dockLp.width - 8 * d, cx - dockLp.width / 2f));
            dockLp.y = (int) (cy + 14 * d);
            wm.updateViewLayout(dockBar, dockLp);
        } catch (Throwable t) {
            lastError = "الشريط: " + t;
        }
    }

    void removeDockBar() {
        removeView(dockBar);
        if (dockBar != null) dockClosed = android.os.SystemClock.uptimeMillis();
        dockBar = null;
        dockBig = false;
    }

    void openDockSettings() {
        Intent i = new Intent(this, DockAppsActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(i);
    }

    // bounds فارغ = فتح عادي ، وإلا نافذة عائمة (وإن رفضها الهاتف فتنقسم الشاشة أو يفتح كاملاً)
    void launchDockApp(String pkg, Rect bounds) {
        try {
            Intent i = getPackageManager().getLaunchIntentForPackage(pkg);
            if (i == null) return;
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            android.app.ActivityOptions o = android.app.ActivityOptions.makeBasic();
            if (bounds != null) {
                i.addFlags(Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT);
                o.setLaunchBounds(bounds);
                try {
                    // 5 = وضع النوافذ الحرة
                    android.app.ActivityOptions.class.getMethod("setLaunchWindowingMode", int.class).invoke(o, 5);
                } catch (Throwable t) {
                    lastError = "نافذة عائمة: " + t;
                }
            }
            startActivity(i, o.toBundle());
        } catch (Throwable t) {
            lastError = "فتح التطبيق: " + t;
        }
    }

    // تأثير الصوت على حافة الأزرار
    void showVolume(boolean up, float level) {
        try {
            if (Store.paused(this)) return;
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
                int y = Math.max(0, (int) (screenHeight * s.getInt("vol_y", VolumeView.defaultY(s.getInt("vp_mode", 0))) / 100f - h / 2f));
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

    private void remove() {
        removeView(view);
        view = null;
    }
}
