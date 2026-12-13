package com.khayt.game;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;

/** يفحص كل ربع ساعة تقريباً إذا نزلت نسخة أحدث، ويبعت إشعار مرة وحدة لكل نسخة. */
public class UpdateJob extends JobService {

    private static final String BASE = "https://github.com/ahmadomo106-ops/SYREX/releases/download/khayt-latest/";
    private static final String APK = BASE + "Rihlat-Al-Muhaqqiq.apk";

    static void schedule(Context c) {
        JobScheduler js = (JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        js.cancel(1); // الجدولة القديمة (كل 6 ساعات)
        if (js.getPendingJob(2) != null) return;
        js.schedule(new JobInfo.Builder(2, new ComponentName(c, UpdateJob.class))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPeriodic(15 * 60 * 1000L)
                .setPersisted(true)
                .build());
    }

    static void check(Context c) {
        try {
            HttpURLConnection h = (HttpURLConnection) new URL(BASE + "version.json").openConnection();
            h.setConnectTimeout(10000);
            h.setReadTimeout(10000);
            h.setUseCaches(false);
            StringBuilder text = new StringBuilder();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(h.getInputStream(), "UTF-8"))) {
                String line;
                while ((line = r.readLine()) != null) text.append(line);
            }
            int latest = new JSONObject(text.toString()).getInt("code");
            int mine = c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionCode;
            SharedPreferences p = c.getSharedPreferences("update", MODE_PRIVATE);
            if (latest <= mine || latest <= p.getInt("told", 0)) return;
            if (show(c)) p.edit().putInt("told", latest).apply();
        } catch (Exception ignored) {
            // بلا إنترنت: منجرب بالمرة الجاية
        }
    }

    private static boolean show(Context c) {
        if (Build.VERSION.SDK_INT >= 33
                && c.checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED) {
            return false;
        }
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        Notification.Builder b;
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(new NotificationChannel("update",
                    c.getString(R.string.update_channel), NotificationManager.IMPORTANCE_DEFAULT));
            b = new Notification.Builder(c, "update");
        } else {
            b = new Notification.Builder(c);
        }
        int flags = Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0;
        PendingIntent open = PendingIntent.getActivity(c, 0, new Intent(Intent.ACTION_VIEW, Uri.parse(APK)), flags);
        nm.notify(1, b.setSmallIcon(R.drawable.ic_notify)
                .setContentTitle(c.getString(R.string.update_title))
                .setContentText(c.getString(R.string.update_text))
                .setContentIntent(open)
                .setAutoCancel(true)
                .build());
        return true;
    }

    @Override
    public boolean onStartJob(final JobParameters params) {
        new Thread(() -> {
            check(getApplicationContext());
            jobFinished(params, false);
        }).start();
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        return false;
    }
}
