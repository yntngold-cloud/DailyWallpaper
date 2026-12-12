package com.example.dailywallpaper;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.PowerManager;

import java.util.Calendar;

public class Scheduler {

    public static final String[] LABELS = {
            "כל שעה", "כל 6 שעות", "כל יום", "כל 3 ימים", "כל שבוע", "כל חודש"
    };
    private static final int[] INTERVAL_HOURS = {1, 6, 24, 72, 168, 720};
    private static final long HOUR = 60L * 60 * 1000;
    private static final long DAY = 24 * HOUR;

    /** מההחלפות "כל יום" ומעלה אפשר לבחור שעה. */
    public static boolean hasTime(int intervalIdx) {
        return intervalIdx >= 2;
    }

    public static long dayStart(long t) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(t);
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    private static long slotOf(long anchor, int addDays, int hour, int minute) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(anchor);
        c.add(Calendar.DAY_OF_YEAR, addDays);
        c.set(Calendar.HOUR_OF_DAY, hour);
        c.set(Calendar.MINUTE, minute);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    private static int intervalIdx(SharedPreferences p) {
        int idx = p.getInt(WallpaperChanger.KEY_INTERVAL, 2);
        return (idx < 0 || idx >= INTERVAL_HOURS.length) ? 2 : idx;
    }

    /** מחזיר {מועד ההחלפה האחרון שהיה אמור לקרות (או -1), מועד ההחלפה הבאה}. */
    public static long[] slots(SharedPreferences p, long now) {
        int idx = intervalIdx(p);
        long prev, next;
        if (idx < 2) {
            long step = INTERVAL_HOURS[idx] * HOUR;
            long ds = dayStart(now);
            prev = ds + ((now - ds) / step) * step;
            next = prev + step;
        } else {
            int d = INTERVAL_HOURS[idx] / 24;
            int hour = p.getInt(WallpaperChanger.KEY_HOUR, 7);
            int minute = p.getInt(WallpaperChanger.KEY_MIN, 0);
            long anchor = p.getLong(WallpaperChanger.KEY_ANCHOR, dayStart(now));
            long since = Math.round((dayStart(now) - anchor) / (double) DAY);
            if (since < 0) since = 0;
            int k = (int) (since / d);
            long cand = slotOf(anchor, k * d, hour, minute);
            if (cand > now) {
                next = cand;
                prev = (k > 0) ? slotOf(anchor, (k - 1) * d, hour, minute) : -1;
            } else {
                prev = cand;
                next = slotOf(anchor, (k + 1) * d, hour, minute);
            }
        }
        return new long[]{prev, next};
    }

    private static PendingIntent pending(Context c) {
        return PendingIntent.getBroadcast(c, 0,
                new Intent(c, AlarmReceiver.class), PendingIntent.FLAG_UPDATE_CURRENT);
    }

    /** קובע את ההתראה להחלפה הבאה (או מבטל אם כבוי). */
    public static void schedule(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        PendingIntent pi = pending(c);
        am.cancel(pi);
        SharedPreferences p = WallpaperChanger.prefs(c);
        if (!p.getBoolean(WallpaperChanger.KEY_ENABLED, false)) return;
        long next = slots(p, System.currentTimeMillis())[1];
        am.set(AlarmManager.RTC_WAKEUP, next, pi);
    }

    /** אם פספסנו החלפה (הטלפון היה כבוי למשל) - מחליף עכשיו. בסוף מתזמן את הבאה. */
    public static synchronized void runIfDue(Context c) {
        SharedPreferences p = WallpaperChanger.prefs(c);
        if (p.getBoolean(WallpaperChanger.KEY_ENABLED, false)) {
            long[] s = slots(p, System.currentTimeMillis());
            long last = p.getLong(WallpaperChanger.KEY_LASTTIME, 0);
            if (s[0] >= 0 && last < s[0]) {
                WallpaperChanger.forward(c);
            }
        }
        schedule(c);
    }

    /** מריץ runIfDue ברקע (עם נעילת הערה קצרה) מתוך Receiver. */
    public static void runAsync(final Context c, final BroadcastReceiver.PendingResult result) {
        final Context app = c.getApplicationContext();
        new Thread(new Runnable() {
            public void run() {
                PowerManager.WakeLock wl = null;
                try {
                    PowerManager pm = (PowerManager) app.getSystemService(Context.POWER_SERVICE);
                    wl = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "dailywallpaper");
                    wl.acquire(60000);
                    runIfDue(app);
                } catch (Throwable t) {
                    // לא מפילים את האפליקציה
                } finally {
                    try {
                        if (wl != null && wl.isHeld()) wl.release();
                    } catch (Throwable ignored) { }
                    if (result != null) result.finish();
                }
            }
        }).start();
    }
}
