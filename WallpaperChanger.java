package com.example.dailywallpaper;

import android.app.WallpaperManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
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
    public static final String KEY_LAST = "last";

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

    /** מחליף את הרקע. מחזיר הודעה למשתמש. */
    public static synchronized String change(Context ctx) {
        SharedPreferences p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String folder = p.getString(KEY_FOLDER, defaultFolder());
        File[] files = listImages(folder);
        int n = files.length;
        if (n == 0) return "לא נמצאו תמונות בתיקייה:\n" + folder;

        int last = p.getInt(KEY_LAST, -1);
        int idx;
        if (p.getBoolean(KEY_RANDOM, false)) {
            idx = new Random().nextInt(n);
            if (n > 1 && idx == last) idx = (idx + 1) % n;
        } else {
            idx = (last + 1) % n;
        }

        WallpaperManager wm = WallpaperManager.getInstance(ctx);
        DisplayMetrics dm = ctx.getResources().getDisplayMetrics();
        int w = dm.widthPixels, h = dm.heightPixels;
        if (w > h) { int t = w; w = h; h = t; } // תמיד לאורך

        // אם תמונה פגומה - מנסים את הבאות
        for (int attempt = 0; attempt < Math.min(n, 5); attempt++) {
            File f = files[idx];
            Bitmap b = null;
            try {
                b = decodeFit(f, w, h);
                if (b != null) {
                    wm.setBitmap(b);
                    p.edit().putInt(KEY_LAST, idx).commit();
                    return "הרקע הוחלף: " + f.getName();
                }
            } catch (Throwable t) {
                // OutOfMemory / IO - ממשיכים לתמונה הבאה
            } finally {
                if (b != null) b.recycle();
            }
            idx = (idx + 1) % n;
        }
        return "שגיאה בקריאת התמונות";
    }

    /** טוען תמונה בגודל חסכוני וחותך למרכז כך שתמלא את המסך. */
    private static Bitmap decodeFit(File f, int w, int h) throws Exception {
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

        // סיבוב לפי EXIF
        int rot = 0;
        try {
            int ori = new ExifInterface(f.getAbsolutePath())
                    .getAttributeInt(ExifInterface.TAG_ORIENTATION, 1);
            if (ori == 6) rot = 90; else if (ori == 3) rot = 180; else if (ori == 8) rot = 270;
        } catch (Exception ignored) { }
        if (rot != 0) {
            Matrix m = new Matrix();
            m.postRotate(rot);
            Bitmap r = Bitmap.createBitmap(src, 0, 0, src.getWidth(), src.getHeight(), m, true);
            if (r != src) { src.recycle(); src = r; }
        }

        float scale = Math.max((float) w / src.getWidth(), (float) h / src.getHeight());
        int sw = Math.max(w, Math.round(src.getWidth() * scale));
        int sh = Math.max(h, Math.round(src.getHeight() * scale));
        Bitmap scaled = Bitmap.createScaledBitmap(src, sw, sh, true);
        if (scaled != src) src.recycle();

        Bitmap out = Bitmap.createBitmap(scaled, (sw - w) / 2, (sh - h) / 2, w, h);
        if (out != scaled) scaled.recycle();
        return out;
    }
}
