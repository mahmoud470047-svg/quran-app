package com.mahmoud470047.quranapp;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;

import androidx.core.app.NotificationCompat;

public class AdhanService extends Service {
    static final String ACTION_STOP = "com.mahmoud470047.quranapp.ADHAN_STOP";
    static final String ACTION_DONE = "com.mahmoud470047.quranapp.ADHAN_DONE";
    static final String CH = "adhan_native";
    static final int NID = 7001;

    private MediaPlayer mp;
    private AudioManager am;
    private AudioFocusRequest focus;

    @Override
    public IBinder onBind(Intent i) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            finishAdhan();
            return START_NOT_STICKY;
        }
        String name = intent != null ? intent.getStringExtra("name") : "";
        String sound = intent != null ? intent.getStringExtra("sound") : "";
        if (name == null) name = "";
        if (sound == null || sound.isEmpty()) sound = "adhan_makkah";

        stopPlayer();
        Notification n = buildNotification(name);
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
        } else {
            startForeground(NID, n);
        }
        launchActivity(name);
        play(sound);
        return START_NOT_STICKY;
    }

    private Notification buildNotification(String name) {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel c = new NotificationChannel(CH, "الأذان", NotificationManager.IMPORTANCE_HIGH);
            c.setSound(null, null);
            c.enableVibration(false);
            c.setDescription("تشغيل الأذان عند دخول وقت الصلاة");
            nm.createNotificationChannel(c);
        }
        Intent act = new Intent(this, AdhanActivity.class);
        act.putExtra("name", name);
        act.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent actPi = PendingIntent.getActivity(this, 1, act, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Intent stop = new Intent(this, AdhanService.class);
        stop.setAction(ACTION_STOP);
        PendingIntent stopPi = PendingIntent.getService(this, 2, stop, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        int icon = getResources().getIdentifier("ic_stat_icon", "drawable", getPackageName());
        if (icon == 0) icon = android.R.drawable.ic_lock_idle_alarm;

        return new NotificationCompat.Builder(this, CH)
                .setSmallIcon(icon)
                .setColor(0xFFD9B45A)
                .setContentTitle("حان الآن موعد أذان " + name)
                .setContentText("حيَّ على الصلاة")
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setOngoing(true)
                .setAutoCancel(false)
                .setContentIntent(actPi)
                .setFullScreenIntent(actPi, true)
                .addAction(0, "✕ إيقاف الأذان", stopPi)
                .build();
    }

    private void launchActivity(String name) {
        try {
            Intent a = new Intent(this, AdhanActivity.class);
            a.putExtra("name", name);
            a.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            startActivity(a);
        } catch (Exception e) {
            // يحتاج إذن "العرض فوق التطبيقات الأخرى"
        }
    }

    private void play(String sound) {
        try {
            int res = getResources().getIdentifier(sound, "raw", getPackageName());
            if (res == 0) res = getResources().getIdentifier("adhan_makkah", "raw", getPackageName());
            if (res == 0) {
                finishAdhan();
                return;
            }
            am = (AudioManager) getSystemService(AUDIO_SERVICE);
            AudioAttributes attrs = new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build();
            if (Build.VERSION.SDK_INT >= 26) {
                focus = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                        .setAudioAttributes(attrs)
                        .build();
                am.requestAudioFocus(focus);
            }
            mp = new MediaPlayer();
            mp.setAudioAttributes(attrs);
            AssetFileDescriptor afd = getResources().openRawResourceFd(res);
            mp.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength());
            afd.close();
            mp.setWakeMode(getApplicationContext(), PowerManager.PARTIAL_WAKE_LOCK);
            mp.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                @Override
                public void onCompletion(MediaPlayer m) {
                    finishAdhan();
                }
            });
            mp.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                @Override
                public boolean onError(MediaPlayer m, int what, int extra) {
                    finishAdhan();
                    return true;
                }
            });
            mp.prepare();
            mp.start();
        } catch (Exception e) {
            finishAdhan();
        }
    }

    private void stopPlayer() {
        try {
            if (mp != null) mp.stop();
        } catch (Exception e) {
            // ignore
        }
        try {
            if (mp != null) mp.release();
        } catch (Exception e) {
            // ignore
        }
        mp = null;
        if (Build.VERSION.SDK_INT >= 26 && am != null && focus != null) {
            am.abandonAudioFocusRequest(focus);
        }
    }

    private void finishAdhan() {
        stopPlayer();
        Intent done = new Intent(ACTION_DONE);
        done.setPackage(getPackageName());
        sendBroadcast(done);
        stopForeground(true);
        stopSelf();
    }

    @Override
    public void onDestroy() {
        stopPlayer();
        super.onDestroy();
    }
}
