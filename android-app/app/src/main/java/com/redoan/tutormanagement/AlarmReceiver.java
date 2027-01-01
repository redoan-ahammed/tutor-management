package com.redoan.tutormanagement;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class AlarmReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context ctx, Intent intent) {
        int id = intent.getIntExtra("id", 0);
        String title = intent.getStringExtra("title");
        String body = intent.getStringExtra("body");
        String channel = intent.getStringExtra("channel");
        if (title == null) title = "টিউটর ম্যানেজমেন্ট";
        if (body == null) body = "";
        if (channel == null) channel = NotifScheduler.CH_GENERAL;

        // Silent daily refresh: roll the scheduling window forward, no UI.
        if (id == 1004) {
            NotifScheduler.reschedule(ctx);
            return;
        }

        // Evening attendance reminder: skip if today's attendance is already in
        // the last synced data (and that data was computed today).
        if (id == 1002) {
            JSONObject data = NotifScheduler.storedData(ctx);
            if (data != null) {
                JSONObject settings = data.optJSONObject("settings");
                if (!NotifScheduler.settingOn(settings, "notifEnabled")
                        || !NotifScheduler.settingOn(settings, "notifEvening")) {
                    NotifScheduler.reschedule(ctx);
                    return;
                }
                if (data.optBoolean("attendanceToday", false)
                        && todayKey().equals(data.optString("attendanceDate", ""))) {
                    NotifScheduler.reschedule(ctx);
                    return;
                }
            }
        }
        // Respect master toggle at fire time for daily alarms too.
        if (id == 1001 || id == 1003) {
            JSONObject data = NotifScheduler.storedData(ctx);
            if (data != null && !NotifScheduler.settingOn(
                    data.optJSONObject("settings"), "notifEnabled")) {
                NotifScheduler.reschedule(ctx);
                return;
            }
        }

        show(ctx, id == 0 ? (int) (System.currentTimeMillis() % 100000) : id, title, body, channel);

        // Daily/weekly alarms: schedule the next occurrence.
        if (id == 1001 || id == 1002 || id == 1003) {
            NotifScheduler.reschedule(ctx);
        }
    }

    public static boolean canPost(Context ctx) {
        if (Build.VERSION.SDK_INT >= 33) {
            return ctx.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                    == android.content.pm.PackageManager.PERMISSION_GRANTED;
        }
        NotificationManager nm = (NotificationManager)
                ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        return nm == null || nm.areNotificationsEnabled();
    }

    public static void show(Context ctx, int id, String title, String body, String channel) {
        if (!canPost(ctx)) return;
        NotifScheduler.createChannels(ctx);
        Intent open = new Intent(ctx, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
        PendingIntent pi = PendingIntent.getActivity(ctx, id, open, flags);

        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(ctx, channel)
                : new Notification.Builder(ctx);
        b.setSmallIcon(R.drawable.ic_stat_tutor)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(new Notification.BigTextStyle().bigText(body))
                .setContentIntent(pi)
                .setAutoCancel(true)
                .setColor(0xFF6366F1);
        if (Build.VERSION.SDK_INT < 26) {
            b.setPriority(Notification.PRIORITY_HIGH);
            b.setDefaults(Notification.DEFAULT_ALL);
        }
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) nm.notify(id, b.build());
    }

    static String todayKey() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
    }
}
