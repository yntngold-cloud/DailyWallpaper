package com.example.dailywallpaper;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

import java.util.Calendar;

public class Scheduler {

    public static final String[] LABELS = {
            "כל שעה", "כל 6 שעות", "כל יום", "כל 3 ימים", "כל שבוע", "כל חודש"
    };
    private static final long HOUR = 60L * 60 * 1000;
    private static final long DAY = 24 * HOUR;
    public static final long[] INTERVALS = {
            HOUR, 6 * HOUR, DAY, 3 * DAY, 7 * DAY, 30 * DAY
    };

    private static PendingIntent pending(Context c) {
        return PendingIntent.getBroadcast(c, 0,
                new Intent(c, AlarmReceiver.class), PendingIntent.FLAG_UPDATE_CURRENT);
    }

    /** מפעיל / מבטל את ההחלפה האוטומטית לפי ההגדרות השמורות. */
    public static void schedule(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        PendingIntent pi = pending(c);
        am.cancel(pi);

        SharedPreferences p = c.getSharedPreferences(WallpaperChanger.PREFS, Context.MODE_PRIVATE);
        if (!p.getBoolean(WallpaperChanger.KEY_ENABLED, false)) return;

        int idx = p.getInt(WallpaperChanger.KEY_INTERVAL, 2);
        if (idx < 0 || idx >= INTERVALS.length) idx = 2;
        long interval = INTERVALS[idx];

        long first = System.currentTimeMillis() + interval;
        if (interval >= DAY) {
            // החלפה ראשונה בחצות (00:05) כדי שהרקע יתחלף עם תחילת היום
            Calendar cal = Calendar.getInstance();
            cal.add(Calendar.DAY_OF_YEAR, 1);
            cal.set(Calendar.HOUR_OF_DAY, 0);
            cal.set(Calendar.MINUTE, 5);
            cal.set(Calendar.SECOND, 0);
            cal.set(Calendar.MILLISECOND, 0);
            first = cal.getTimeInMillis();
        }
        am.setInexactRepeating(AlarmManager.RTC_WAKEUP, first, interval, pi);
    }
}
