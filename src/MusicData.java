package com.qatra.app;

import android.app.PendingIntent;
import android.content.ComponentName;
import android.content.Context;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.provider.Settings;

import java.util.List;

// ما يُشغَّل الآن ، من جلسات الوسائط (يحتاج إذن قراءة الإشعارات)
final class MusicData {
    String title = "لا توجد موسيقى";
    boolean playing;
    float part;

    private static final Handler main = new Handler(Looper.getMainLooper());
    private static Context app;
    private static boolean listening;
    private static MediaController watched;

    static boolean allowed(Context c) {
        String on = Settings.Secure.getString(c.getContentResolver(), "enabled_notification_listeners");
        return on != null && on.contains(c.getPackageName() + "/");
    }

    private static MediaController current(Context c) {
        try {
            List<MediaController> all = c.getSystemService(MediaSessionManager.class)
                    .getActiveSessions(new ComponentName(c, Listener.class));
            for (MediaController m : all) {
                PlaybackState s = m.getPlaybackState();
                if (s != null && s.getState() == PlaybackState.STATE_PLAYING) return m;
            }
            return all.isEmpty() ? null : all.get(0);
        } catch (Throwable t) {
            return null;
        }
    }

    static MusicData read(Context c) {
        MusicData d = new MusicData();
        if (!allowed(c)) {
            d.title = "اضغط للتفعيل";
            return d;
        }
        MediaController m = current(c);
        if (m == null) return d;
        MediaMetadata data = m.getMetadata();
        PlaybackState s = m.getPlaybackState();
        if (data != null) {
            CharSequence t = data.getText(MediaMetadata.METADATA_KEY_TITLE);
            if (t != null && t.length() > 0) d.title = t.length() > 26 ? t.subSequence(0, 25) + "…" : t.toString();
        }
        if (s != null) {
            d.playing = s.getState() == PlaybackState.STATE_PLAYING;
            long length = data == null ? 0 : data.getLong(MediaMetadata.METADATA_KEY_DURATION);
            long at = s.getPosition();
            if (d.playing) at += (long) ((SystemClock.elapsedRealtime() - s.getLastPositionUpdateTime()) * s.getPlaybackSpeed());
            if (length > 0) d.part = Math.max(0f, Math.min(1f, at / (float) length));
        }
        return d;
    }

    private static final MediaController.Callback changes = new MediaController.Callback() {
        @Override
        public void onPlaybackStateChanged(PlaybackState state) {
            refresh();
        }

        @Override
        public void onMetadataChanged(MediaMetadata data) {
            refresh();
        }

        @Override
        public void onSessionDestroyed() {
            refresh();
        }
    };

    // يحرك شريط التقدم كل خمس ثوانٍ ما دامت الأغنية تعمل والشاشة مضاءة
    private static final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (app == null || Glass.placed(app, Glass.MUSIC).length == 0) return;
            if (app.getSystemService(PowerManager.class).isInteractive()) Glass.update(app, Glass.MUSIC);
            if (read(app).playing) main.postDelayed(this, 5000);
        }
    };

    private static void follow() {
        MediaController now = current(app);
        if (watched != null) watched.unregisterCallback(changes);
        watched = now;
        if (watched != null) watched.registerCallback(changes, main);
    }

    static void refresh() {
        if (app == null) return;
        follow();
        main.removeCallbacks(tick);
        Glass.update(app, Glass.MUSIC);
        main.postDelayed(tick, 5000);
    }

    static synchronized void listen(Context c) {
        app = c.getApplicationContext();
        try {
            if (!listening) {
                app.getSystemService(MediaSessionManager.class).addOnActiveSessionsChangedListener(
                        new MediaSessionManager.OnActiveSessionsChangedListener() {
                            @Override
                            public void onActiveSessionsChanged(List<MediaController> list) {
                                refresh();
                            }
                        }, new ComponentName(app, Listener.class), main);
                listening = true;
            }
            refresh();
        } catch (Throwable t) {
            DropService.lastError = "الموسيقى: " + t;
        }
    }

    static void press(Context c, String what) {
        listen(c);
        MediaController m = current(c);
        if (m == null) return;
        try {
            if (what.equals("prev")) {
                m.getTransportControls().skipToPrevious();
            } else if (what.equals("next")) {
                m.getTransportControls().skipToNext();
            } else if (what.equals("play")) {
                if (read(c).playing) m.getTransportControls().pause();
                else m.getTransportControls().play();
            } else {
                PendingIntent player = m.getSessionActivity();
                if (player != null) player.send();
            }
        } catch (Throwable t) {
            DropService.lastError = "الموسيقى: " + t;
        }
    }
}
