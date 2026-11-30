package com.laqta.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.IBinder;
import android.os.PowerManager;

/**
 * Keeps the app alive while a video exports: a foreground service with a progress notification,
 * plus a partial wake lock so the CPU keeps working when the screen turns off.
 */
public class ExportService extends Service {
    static final String CHANNEL = "export";
    static final int ID_PROGRESS = 1, ID_DONE = 2;
    private PowerManager.WakeLock lock;

    static void ensureChannel(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm.getNotificationChannel(CHANNEL) == null) {
            NotificationChannel ch = new NotificationChannel(CHANNEL, "التصدير", NotificationManager.IMPORTANCE_LOW);
            ch.setDescription("تقدّم تصدير الفيديو");
            nm.createNotificationChannel(ch);
        }
    }

    static Notification build(Context c, String text, int pct, boolean ongoing) {
        ensureChannel(c);
        Intent open = new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent pi = PendingIntent.getActivity(c, 0, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification.Builder b = new Notification.Builder(c, CHANNEL)
                .setSmallIcon(R.drawable.ic_stat)
                .setContentTitle("لقطة")
                .setContentText(text)
                .setContentIntent(pi)
                .setOnlyAlertOnce(true)
                .setOngoing(ongoing)
                .setAutoCancel(!ongoing);
        if (ongoing) b.setProgress(100, Math.max(0, pct), pct < 0);
        return b.build();
    }

    static void progress(Context c, int pct) {
        c.getSystemService(NotificationManager.class).notify(ID_PROGRESS, build(c, "جاري التصدير… " + pct + "%", pct, true));
    }

    static void finished(Context c, String text) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        nm.cancel(ID_PROGRESS);
        nm.notify(ID_DONE, build(c, text, 100, false));
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        Notification n = build(this, "جاري التصدير…", -1, true);
        startForeground(ID_PROGRESS, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC);
        if (lock == null) {
            lock = ((PowerManager) getSystemService(POWER_SERVICE)).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "laqta:export");
            lock.acquire(3L * 60 * 60 * 1000);
        }
        return START_NOT_STICKY;
    }

    @Override
    public void onDestroy() {
        if (lock != null && lock.isHeld()) lock.release();
        lock = null;
        stopForeground(true);
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent i) {
        return null;
    }
}
