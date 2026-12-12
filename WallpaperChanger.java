package com.example.dailywallpaper;

import android.app.WallpaperManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.media.ExifInterface;
import android.os.Environment;
import android.util.DisplayMetrics;

import java.io.File;
import java.io.FilenameFilter;
import java.util.Arrays;
import java.util.Random;

public class WallpaperChanger {

    public static final String PREFS = "prefs";
    public static final String KEY_FOLDER = "folder";
    public static final String KEY_INTERVAL = "interval";
    public static final String KEY_RANDOM = "random";
    public static final String KEY_ENABLED = "enabled";
    public static final String KEY_FIT = "fit";
    public static final String KEY_HOUR = "hour";
    public static final String KEY_MIN = "minute";
    public static final String KEY_ANCHOR = "anchor";
    public static final String KEY_LASTTIME = "lasttime";
    public static final String KEY_CUR = "cur";
    public static final String KEY_NEXT = "next";
    public static final String KEY_PREV = "prev";

    private static final Random RND = new Random();

    public static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static String defaultFolder() {
        return new File(Environment.getExternalStorageDirectory(), "DailyWallpaper").getAbsolutePath();
    }

    private static final FilenameFilter IMAGES = new FilenameFilter() {
        public boolean accept(File dir, String name) {
            String n = name.toLowerCase();
            return !n.startsWith(".") && (n.endsWith(".jpg") || n.endsWith(".jpeg")
                    || n.endsWith(".png") || n.endsWith(".bmp") || n.endsWith(".webp"));
        }
    };

    public static File[] listImages(String folder) {
        File[] files = new File(folder).listFiles(IMAGES);
        if (files == null) return new File[0];
        Arrays.sort(files);
        return files;
    }

    private static int valid(int idx, int n) {
        return (idx >= 0 && idx < n) ? idx : -1;
    }

    private static int pickNext(SharedPreferences p, int n, int cur) {
        if (n <= 1) return 0;
        if (p.getBoolean(KEY_RANDOM, false)) {
            int r = RND.nextInt(n);
            if (r == cur) r = (r + 1) % n;
            return r;
        }
        return (cur + 1) % n;
    }

    /** מוודא שיש "תמונה הבאה" שמורה (בשביל התצוגה המקדימה). */
    public static synchronized void ensureNext(Context ctx) {
        SharedPreferences p = prefs(ctx);
        int n = listImages(p.getString(KEY_FOLDER, defaultFolder())).length;
        if (n == 0) return;
        int cur = valid(p.getInt(KEY_CUR, -1), n);
        if (valid(p.getInt(KEY_NEXT, -1), n) < 0) {
            p.edit().putInt(KEY_NEXT, pickNext(p, n, cur)).commit();
        }
    }

    private static void save(SharedPreferences p, int cur, int prev, int next) {
        p.edit().putInt(KEY_CUR, cur).putInt(KEY_PREV, prev).putInt(KEY_NEXT, next)
                .putLong(KEY_LASTTIME, System.currentTimeMillis()).commit();
    }

    /** מעביר לתמונה הבאה. מחזיר הודעה למשתמש. */
    public static synchronized String forward(Context ctx) {
        SharedPreferences p = prefs(ctx);
        String folder = p.getString(KEY_FOLDER, defaultFolder());
        File[] files = listImages(folder);
        int n = files.length;
        if (n == 0) return "לא נמצאו תמונות בתיקייה:\n" + folder;

        int cur = valid(p.getInt(KEY_CUR, -1), n);
        int next = valid(p.getInt(KEY_NEXT, -1), n);
        if (next < 0) next = pickNext(p, n, cur);

        int used = applyFrom(ctx, files, next);
        if (used < 0) return "שגיאה בקריאת התמונות";
        save(p, used, cur, pickNext(p, n, used));
        return "הרקע הוחלף: " + files[used].getName();
    }

    /** חוזר לתמונה הקודמת. */
    public static synchronized String back(Context ctx) {
        SharedPreferences p = prefs(ctx);
        String folder = p.getString(KEY_FOLDER, defaultFolder());
        File[] files = listImages(folder);
        int n = files.length;
        if (n == 0) return "לא נמצאו תמונות בתיקייה:\n" + folder;

        int cur = valid(p.getInt(KEY_CUR, -1), n);
        int prev = valid(p.getInt(KEY_PREV, -1), n);
        if (prev < 0) prev = (cur < 0) ? 0 : (cur - 1 + n) % n;

        int used = applyFrom(ctx, files, prev);
        if (used < 0) return "שגיאה בקריאת התמונות";
        int next = (cur >= 0) ? cur : pickNext(p, n, used);
        save(p, used, (used - 1 + n) % n, next);
        return "חזרנו לרקע: " + files[used].getName();
    }

    /** מנסה להציב את התמונה idx; אם היא פגומה מנסה את הבאות. מחזיר את האינדקס שהוצב או -1. */
    private static int applyFrom(Context ctx, File[] files, int idx) {
        int n = files.length;
        SharedPreferences p = prefs(ctx);
        boolean fit = p.getBoolean(KEY_FIT, false);
        DisplayMetrics dm = ctx.getResources().getDisplayMetrics();
        int w = dm.widthPixels, h = dm.heightPixels;
        if (w > h) { int t = w; w = h; h = t; }
        WallpaperManager wm = WallpaperManager.getInstance(ctx);

        for (int attempt = 0; attempt < Math.min(n, 5); attempt++) {
            Bitmap b = null;
            try {
                b = render(files[idx], w, h, fit);
                if (b != null) {
                    wm.setBitmap(b);
                    return idx;
                }
            } catch (Throwable t) {
                // OutOfMemory / IO - ממשיכים לתמונה הבאה
            } finally {
                if (b != null) b.recycle();
            }
            idx = (idx + 1) % n;
        }
        return -1;
    }

    /**
     * מצייר את התמונה בגודל w x h.
     * fit=false: ממלא את כל המסך (חיתוך קל מהצדדים).
     * fit=true: כל התמונה נראית, עם פסים שחורים אם צריך.
     */
    public static Bitmap render(File f, int w, int h, boolean fit) {
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(f.getAbsolutePath(), o);
            if (o.outWidth <= 0 || o.outHeight <= 0) return null;

            int sample = 1;
            while (o.outWidth / (sample * 2) >= w && o.outHeight / (sample * 2) >= h) sample *= 2;

            BitmapFactory.Options o2 = new BitmapFactory.Options();
            o2.inSampleSize = sample;
            Bitmap src = BitmapFactory.decodeFile(f.getAbsolutePath(), o2);
            if (src == null) return null;

            int rot = 0;
            try {
                int ori = new ExifInterface(f.getAbsolutePath())
                        .getAttributeInt(ExifInterface.TAG_ORIENTATION, 1);
                if (ori == 6) rot = 90; else if (ori == 3) rot = 180; else if (ori == 8) rot = 270;
            } catch (Exception ignored) { }
            if (rot != 0) {
                Matrix rm = new Matrix();
                rm.postRotate(rot);
                Bitmap r = Bitmap.createBitmap(src, 0, 0, src.getWidth(), src.getHeight(), rm, true);
                if (r != src) { src.recycle(); src = r; }
            }

            Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas cv = new Canvas(out);
            cv.drawColor(Color.BLACK);
            float sx = (float) w / src.getWidth();
            float sy = (float) h / src.getHeight();
            float s = fit ? Math.min(sx, sy) : Math.max(sx, sy);
            Matrix m = new Matrix();
            m.setScale(s, s);
            m.postTranslate((w - src.getWidth() * s) / 2f, (h - src.getHeight() * s) / 2f);
            Paint paint = new Paint();
            paint.setFilterBitmap(true);
            cv.drawBitmap(src, m, paint);
            src.recycle();
            return out;
        } catch (Throwable t) {
            return null;
        }
    }
}
