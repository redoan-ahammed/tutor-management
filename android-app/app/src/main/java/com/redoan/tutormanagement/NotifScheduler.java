package com.redoan.tutormanagement;

import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Calendar;
import java.util.HashMap;
import java.util.Map;

/**
 * Native notification scheduling for Tutor Management.
 * Data comes from the native app store (same synced data as the website),
 * so notifications keep working when the app is closed.
 *
 * Scheduled:
 *  - Morning routine summary at settings.notifMorningTime (daily, self-rescheduling)
 *  - Evening attendance reminder at settings.notifEveningTime (daily; skipped at
 *    fire time only if the last synced data already has today's attendance)
 *  - Class reminder 10 minutes before each routine slot (next 7 days)
 *  - Reminder items at their exact date/time (pending only)
 *  - Payment-due summary every Monday 10:00 if unpaid students exist
 */
public final class NotifScheduler {
    public static final String CH_ROUTINE = "routine";
    public static final String CH_ATTENDANCE = "attendance";
    public static final String CH_CLASS = "class";
    public static final String CH_REMINDER = "reminder";
    public static final String CH_PAYMENT = "payment";
    public static final String CH_GENERAL = "general";

    private static final String PREFS = "tutor_notif";
    private static final String KEY_DATA = "schedule_json";
    private static final String KEY_HASH = "schedule_hash";
    private static final String KEY_IDS = "alarm_ids";

    private NotifScheduler() {}

    public static void createChannels(Context ctx) {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        nm.createNotificationChannel(new NotificationChannel(CH_ROUTINE, "সকালের রুটিন", NotificationManager.IMPORTANCE_DEFAULT));
        nm.createNotificationChannel(new NotificationChannel(CH_ATTENDANCE, "হাজিরা রিমাইন্ডার", NotificationManager.IMPORTANCE_DEFAULT));
        nm.createNotificationChannel(new NotificationChannel(CH_CLASS, "ক্লাস রিমাইন্ডার", NotificationManager.IMPORTANCE_HIGH));
        nm.createNotificationChannel(new NotificationChannel(CH_REMINDER, "রিমাইন্ডার", NotificationManager.IMPORTANCE_HIGH));
        nm.createNotificationChannel(new NotificationChannel(CH_PAYMENT, "পেমেন্ট বকেয়া", NotificationManager.IMPORTANCE_DEFAULT));
        nm.createNotificationChannel(new NotificationChannel(CH_GENERAL, "টিউটর ম্যানেজমেন্ট", NotificationManager.IMPORTANCE_DEFAULT));
    }

    /** Called by the native app whenever synced data changes. */
    public static void update(Context ctx, String json) {
        if (json == null || json.isEmpty()) return;
        SharedPreferences p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        int hash = json.hashCode();
        // Always store latest (evening skip-check reads it), reschedule only on change.
        p.edit().putString(KEY_DATA, json).apply();
        if (p.getInt(KEY_HASH, 0) == hash) return;
        p.edit().putInt(KEY_HASH, hash).apply();
        reschedule(ctx);
    }

    public static JSONObject storedData(Context ctx) {
        try {
            String s = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_DATA, null);
            return s == null ? null : new JSONObject(s);
        } catch (Exception e) {
            return null;
        }
    }

    public static void reschedule(Context ctx) {
        JSONObject data = storedData(ctx);
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        SharedPreferences p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);

        // Cancel previously scheduled alarms
        String oldIds = p.getString(KEY_IDS, "");
        if (oldIds != null && !oldIds.isEmpty()) {
            for (String part : oldIds.split(",")) {
                try {
                    int id = Integer.parseInt(part.trim());
                    am.cancel(pending(ctx, id, "", "", CH_GENERAL));
                } catch (Exception ignored) {}
            }
        }
        if (data == null) { p.edit().putString(KEY_IDS, "").apply(); return; }

        JSONObject settings = data.optJSONObject("settings");
        boolean enabled = settingOn(settings, "notifEnabled");
        StringBuilder ids = new StringBuilder();
        if (!enabled) { p.edit().putString(KEY_IDS, "").apply(); return; }

        Map<String, String> studentNames = new HashMap<>();
        JSONArray students = data.optJSONArray("students");
        if (students != null) {
            for (int i = 0; i < students.length(); i++) {
                JSONObject s = students.optJSONObject(i);
                if (s != null) studentNames.put(s.optString("id"), s.optString("name", "অজানা"));
            }
        }

        long now = System.currentTimeMillis();

        // Morning + evening (next occurrence; AlarmReceiver reschedules daily ones)
        if (settingOn(settings, "notifMorning")) {
            String t = settingTime(settings, "notifMorningTime", "00:05");
            long at = nextDaily(t);
            schedule(ctx, am, 1001, at, "📚 আজকের ক্লাস রুটিন", morningBody(data, studentNames, at), CH_ROUTINE, ids);
        }
        if (settingOn(settings, "notifEvening")) {
            String t = settingTime(settings, "notifEveningTime", "22:00");
            long at = nextDaily(t);
            schedule(ctx, am, 1002, at, "✅ হাজিরা ইনপুট রিমাইন্ডার",
                    "আজকের হাজিরা এখনো ইনপুট করা হয়নি। এখনই ইনপুট করুন।", CH_ATTENDANCE, ids);
        }

        // Class reminders: 10 minutes before each routine slot, next 7 days
        JSONArray routine = data.optJSONArray("routine");
        if (routine != null) {
            for (int d = 0; d < 7; d++) {
                Calendar day = Calendar.getInstance();
                day.add(Calendar.DAY_OF_YEAR, d);
                int jsDay = day.get(Calendar.DAY_OF_WEEK) - 1; // JS getDay(): Sun=0
                for (int i = 0; i < routine.length(); i++) {
                    JSONObject r = routine.optJSONObject(i);
                    if (r == null || r.optInt("day", -1) != jsDay) continue;
                    String start = r.optString("startTime", "");
                    int[] hm = parseTime(start);
                    if (hm == null) continue;
                    Calendar at = (Calendar) day.clone();
                    at.set(Calendar.HOUR_OF_DAY, hm[0]);
                    at.set(Calendar.MINUTE, hm[1]);
                    at.set(Calendar.SECOND, 0);
                    at.set(Calendar.MILLISECOND, 0);
                    long fire = classFireAt(at.getTimeInMillis(), now);
                    if (fire == 0) continue;
                    String name = studentNames.getOrDefault(r.optString("studentId"), "অজানা");
                    String subject = r.optString("subject", "");
                    String body = name + (subject.isEmpty() ? "" : " — " + subject) + " (" + start + ")";
                    int id = 200000 + Math.abs((r.optString("id") + "@" + at.get(Calendar.DAY_OF_YEAR)).hashCode() % 100000);
                    schedule(ctx, am, id, fire, "⏰ ১০ মিনিট পর ক্লাস", body, CH_CLASS, ids);
                }
            }
        }

        // Reminder items (pending, future)
        JSONArray reminders = data.optJSONArray("reminders");
        if (reminders != null) {
            for (int i = 0; i < reminders.length(); i++) {
                JSONObject r = reminders.optJSONObject(i);
                if (r == null) continue;
                String status = r.optString("status", "pending");
                if (!"pending".equals(status)) continue;
                long fire = parseDateTime(r.optString("date", ""), r.optString("time", "09:00"));
                if (fire <= now) continue;
                String title = r.optString("title", "রিমাইন্ডার");
                String desc = r.optString("description", "");
                String sid = r.optString("studentId", "");
                if (!sid.isEmpty() && studentNames.containsKey(sid)) {
                    desc = (desc.isEmpty() ? "" : desc + "\n") + studentNames.get(sid);
                }
                int id = 300000 + Math.abs(r.optString("id", title).hashCode() % 100000);
                schedule(ctx, am, id, fire, "🔔 " + title, desc, CH_REMINDER, ids);
            }
        }

        // Payment due summary: next Monday 10:00, only if someone is unpaid
        JSONArray unpaid = data.optJSONArray("unpaidThisMonth");
        if (unpaid != null && unpaid.length() > 0) {
            StringBuilder body = new StringBuilder("এই মাসের ফি বাকি: ");
            for (int i = 0; i < unpaid.length(); i++) {
                if (i > 0) body.append(", ");
                body.append(unpaid.optString(i));
            }
            schedule(ctx, am, 1003, nextMonday10(now), "💰 পেমেন্ট বকেয়া", body.toString(), CH_PAYMENT, ids);
        }

        // Silent daily refresh (00:01) so the 7-day class/reminder window
        // rolls forward even if the app is not opened for days.
        schedule(ctx, am, 1004, nextDaily("00:01"), "", "", CH_GENERAL, ids);

        p.edit().putString(KEY_IDS, ids.toString()).apply();
    }

    /** Website defaults: missing key = ON (UI uses !== false). */
    public static boolean settingOn(JSONObject s, String key) {
        return s == null || !s.has(key) || s.isNull(key) || s.optBoolean(key, true);
    }

    /** Website defaults: missing/empty/invalid time = default. */
    public static String settingTime(JSONObject s, String key, String def) {
        if (s == null) return def;
        String v = s.optString(key, def);
        return parseTime(v) == null ? def : v.trim();
    }

    /** Next daily occurrence strictly after nowMillis (testable). */
    public static long nextDailyAt(String hhmm, long nowMillis, String def) {
        int[] hm = parseTime(hhmm);
        if (hm == null) hm = parseTime(def);
        if (hm == null) hm = new int[]{8, 0};
        Calendar at = Calendar.getInstance();
        at.setTimeInMillis(nowMillis);
        at.set(Calendar.HOUR_OF_DAY, hm[0]);
        at.set(Calendar.MINUTE, hm[1]);
        at.set(Calendar.SECOND, 0);
        at.set(Calendar.MILLISECOND, 0);
        if (at.getTimeInMillis() <= nowMillis) at.add(Calendar.DAY_OF_YEAR, 1);
        return at.getTimeInMillis();
    }

    /** Next Monday 10:00 strictly after nowMillis (testable). */
    public static long nextMonday10(long nowMillis) {
        Calendar at = Calendar.getInstance();
        at.setTimeInMillis(nowMillis);
        at.set(Calendar.HOUR_OF_DAY, 10);
        at.set(Calendar.MINUTE, 0);
        at.set(Calendar.SECOND, 0);
        at.set(Calendar.MILLISECOND, 0);
        while (at.get(Calendar.DAY_OF_WEEK) != Calendar.MONDAY
                || at.getTimeInMillis() <= nowMillis) {
            at.add(Calendar.DAY_OF_YEAR, 1);
        }
        return at.getTimeInMillis();
    }

    /** Class reminder fire time = slot start - 10 min, or 0 if past (testable). */
    public static long classFireAt(long slotStartMillis, long nowMillis) {
        long fire = slotStartMillis - 10 * 60 * 1000L;
        return fire > nowMillis ? fire : 0;
    }

    private static String morningBody(JSONObject data, Map<String, String> names, long atMillis) {
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(atMillis);
        int jsDay = cal.get(Calendar.DAY_OF_WEEK) - 1;
        JSONArray routine = data.optJSONArray("routine");
        StringBuilder body = new StringBuilder();
        if (routine != null) {
            // simple insertion order by startTime via repeated min scan (small list)
            java.util.List<JSONObject> slots = new java.util.ArrayList<>();
            for (int i = 0; i < routine.length(); i++) {
                JSONObject r = routine.optJSONObject(i);
                if (r != null && r.optInt("day", -1) == jsDay) slots.add(r);
            }
            slots.sort((a, b) -> a.optString("startTime", "").compareTo(b.optString("startTime", "")));
            for (JSONObject r : slots) {
                String name = names.getOrDefault(r.optString("studentId"), "অজানা");
                String subject = r.optString("subject", "");
                String start = r.optString("startTime", "");
                String end = r.optString("endTime", "");
                if (body.length() > 0) body.append("\n");
                body.append("• ").append(name);
                if (!subject.isEmpty()) body.append(" — ").append(subject);
                if (!start.isEmpty()) body.append(" (").append(start).append(end.isEmpty() ? "" : "–" + end).append(")");
            }
        }
        return body.length() == 0 ? "আজকে কোনো ক্লাস নির্ধারিত নেই।" : body.toString();
    }

    private static void schedule(Context ctx, AlarmManager am, int id, long at,
                                 String title, String body, String channel, StringBuilder ids) {
        PendingIntent pi = pending(ctx, id, title, body, channel);
        try {
            if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
            } else if (Build.VERSION.SDK_INT >= 23) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
            } else {
                am.setExact(AlarmManager.RTC_WAKEUP, at, pi);
            }
        } catch (SecurityException e) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
        }
        if (ids.length() > 0) ids.append(",");
        ids.append(id);
    }

    static PendingIntent pending(Context ctx, int id, String title, String body, String channel) {
        Intent i = new Intent(ctx, AlarmReceiver.class);
        i.putExtra("id", id);
        i.putExtra("title", title);
        i.putExtra("body", body);
        i.putExtra("channel", channel);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
        return PendingIntent.getBroadcast(ctx, id, i, flags);
    }

    static long nextDaily(String hhmm) {
        return nextDailyAt(hhmm, System.currentTimeMillis(), "08:00");
    }

    static int[] parseTime(String s) {
        if (s == null) return null;
        String[] parts = s.trim().split(":");
        if (parts.length < 2) return null;
        try {
            int h = Integer.parseInt(parts[0].trim());
            int m = Integer.parseInt(parts[1].trim().substring(0, Math.min(2, parts[1].trim().length())));
            if (h < 0 || h > 23 || m < 0 || m > 59) return null;
            return new int[]{h, m};
        } catch (Exception e) {
            return null;
        }
    }

    public static long parseDateTime(String date, String time) {
        try {
            String[] d = date.trim().split("-");
            if (d.length != 3) return 0;
            int[] hm = parseTime(time);
            if (hm == null) hm = new int[]{9, 0};
            Calendar at = Calendar.getInstance();
            at.set(Calendar.YEAR, Integer.parseInt(d[0]));
            at.set(Calendar.MONTH, Integer.parseInt(d[1]) - 1);
            at.set(Calendar.DAY_OF_MONTH, Integer.parseInt(d[2]));
            at.set(Calendar.HOUR_OF_DAY, hm[0]);
            at.set(Calendar.MINUTE, hm[1]);
            at.set(Calendar.SECOND, 0);
            at.set(Calendar.MILLISECOND, 0);
            return at.getTimeInMillis();
        } catch (Exception e) {
            return 0;
        }
    }
}
