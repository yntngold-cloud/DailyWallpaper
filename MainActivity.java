package com.example.dailywallpaper;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.TimePickerDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.os.AsyncTask;
import android.os.Bundle;
import android.os.Environment;
import android.view.Gravity;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.TimePicker;
import android.widget.Toast;

import java.io.File;
import java.io.FileFilter;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Date;
import java.util.List;

public class MainActivity extends Activity {

    private SharedPreferences prefs;
    private float density;
    private boolean uiReady = false;

    private ImageView curImg, nextImg;
    private Button nextBtn, prevBtn, folderBtn, timeBtn;
    private TextView info, folderText;
    private Spinner intervalSpin, orderSpin, fitSpin;
    private CheckBox enabledBox;

    private String folder;
    private int hour, minute;

    private int dp(int v) {
        return (int) (v * density + 0.5f);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = WallpaperChanger.prefs(this);
        density = getResources().getDisplayMetrics().density;

        folder = prefs.getString(WallpaperChanger.KEY_FOLDER, WallpaperChanger.defaultFolder());
        hour = prefs.getInt(WallpaperChanger.KEY_HOUR, 7);
        minute = prefs.getInt(WallpaperChanger.KEY_MIN, 0);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(12), dp(16), dp(16));

        TextView title = new TextView(this);
        title.setText("תמונת רקע יומית");
        title.setTextSize(24);
        title.setGravity(Gravity.CENTER);
        root.addView(title);

        // ---- תצוגה מקדימה ----
        curImg = new ImageView(this);
        nextImg = new ImageView(this);
        LinearLayout previews = new LinearLayout(this);
        previews.setOrientation(LinearLayout.HORIZONTAL);
        previews.setPadding(0, dp(12), 0, 0);
        previews.addView(previewColumn("הבאה", nextImg), weighted());
        previews.addView(previewColumn("עכשיו", curImg), weighted());
        root.addView(previews);

        // ---- כפתורי מעבר ----
        nextBtn = bigButton("הבאה", new View.OnClickListener() {
            public void onClick(View v) { runChange(true); }
        });
        prevBtn = bigButton("הקודמת", new View.OnClickListener() {
            public void onClick(View v) { runChange(false); }
        });
        LinearLayout navRow = new LinearLayout(this);
        navRow.setOrientation(LinearLayout.HORIZONTAL);
        navRow.addView(nextBtn, weighted());
        navRow.addView(prevBtn, weighted());
        root.addView(navRow);

        info = new TextView(this);
        info.setGravity(Gravity.CENTER);
        info.setTextSize(15);
        info.setPadding(0, dp(8), 0, dp(4));
        root.addView(info);

        // ---- תיקייה ----
        root.addView(label("תיקיית התמונות:"));
        folderText = new TextView(this);
        folderText.setTextSize(13);
        folderText.setTextColor(0xFF666666);
        folderText.setGravity(Gravity.RIGHT);
        root.addView(folderText);
        folderBtn = bigButton("בחר תיקייה", new View.OnClickListener() {
            public void onClick(View v) { showFolderPicker(new File(folder)); }
        });
        root.addView(folderBtn);

        // ---- תדירות ----
        root.addView(label("תדירות החלפה:"));
        intervalSpin = spinner(Scheduler.LABELS);
        intervalSpin.setSelection(prefs.getInt(WallpaperChanger.KEY_INTERVAL, 2));
        root.addView(intervalSpin);

        timeBtn = bigButton("", new View.OnClickListener() {
            public void onClick(View v) { showTimePicker(); }
        });
        root.addView(timeBtn);

        // ---- סדר ----
        root.addView(label("סדר התמונות:"));
        orderSpin = spinner(new String[]{"לפי סדר השמות", "אקראי"});
        orderSpin.setSelection(prefs.getBoolean(WallpaperChanger.KEY_RANDOM, false) ? 1 : 0);
        root.addView(orderSpin);

        // ---- התאמה למסך ----
        root.addView(label("התאמה למסך:"));
        fitSpin = spinner(new String[]{"מילוי המסך (חיתוך קל)", "התמונה כולה (פסים שחורים)"});
        fitSpin.setSelection(prefs.getBoolean(WallpaperChanger.KEY_FIT, false) ? 1 : 0);
        root.addView(fitSpin);

        // ---- הפעלה ----
        enabledBox = new CheckBox(this);
        enabledBox.setText("החלפה אוטומטית פעילה");
        enabledBox.setTextSize(18);
        enabledBox.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        enabledBox.setMinimumHeight(dp(64));
        enabledBox.setChecked(prefs.getBoolean(WallpaperChanger.KEY_ENABLED, false));
        enabledBox.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { saveFromUi(); }
        });
        root.addView(enabledBox);

        TextView credit = new TextView(this);
        credit.setText("פותח על ידי y.g");
        credit.setGravity(Gravity.CENTER);
        credit.setTextSize(13);
        credit.setTextColor(0xFF888888);
        credit.setPadding(0, dp(16), 0, 0);
        root.addView(credit);

        AdapterView.OnItemSelectedListener spinListener = new AdapterView.OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                saveFromUi();
            }
            public void onNothingSelected(AdapterView<?> parent) { }
        };
        intervalSpin.setOnItemSelectedListener(spinListener);
        orderSpin.setOnItemSelectedListener(spinListener);
        fitSpin.setOnItemSelectedListener(spinListener);

        ScrollView sv = new ScrollView(this);
        sv.addView(root);
        setContentView(sv);

        uiReady = true;
        updateTimeRow();
    }

    @Override
    protected void onResume() {
        super.onResume();
        // משלים החלפה שהוחמצה, מוודא שההתראה קיימת, ומרענן תצוגה
        new AsyncTask<Void, Void, Void>() {
            protected Void doInBackground(Void... v) {
                try { Scheduler.runIfDue(getApplicationContext()); } catch (Throwable ignored) { }
                return null;
            }
            protected void onPostExecute(Void v) {
                updateInfo();
                refreshPreview();
            }
        }.execute();
        updateInfo();
    }

    // ---------- בניית רכיבים ----------

    private LinearLayout.LayoutParams weighted() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        lp.setMargins(dp(4), 0, dp(4), 0);
        return lp;
    }

    private LinearLayout previewColumn(String title, ImageView iv) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView t = new TextView(this);
        t.setText(title);
        t.setTextSize(15);
        t.setGravity(Gravity.CENTER);
        c.addView(t);
        iv.setBackgroundColor(0xFFDDDDDD);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        c.addView(iv, new LinearLayout.LayoutParams(dp(120), dp(213)));
        return c;
    }

    private TextView label(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setGravity(Gravity.RIGHT);
        t.setTextSize(17);
        t.setPadding(0, dp(16), 0, dp(4));
        return t;
    }

    private Button bigButton(String s, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(s);
        b.setTextSize(18);
        b.setMinimumHeight(dp(56));
        b.setOnClickListener(l);
        return b;
    }

    private Spinner spinner(String[] items) {
        Spinner sp = new Spinner(this);
        ArrayAdapter<String> ad = new ArrayAdapter<String>(this,
                android.R.layout.simple_spinner_item, items);
        ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        sp.setAdapter(ad);
        sp.setMinimumHeight(dp(56));
        return sp;
    }

    // ---------- שמירה אוטומטית ----------

    private void saveFromUi() {
        if (!uiReady) return;
        int interval = intervalSpin.getSelectedItemPosition();
        boolean random = orderSpin.getSelectedItemPosition() == 1;
        boolean fit = fitSpin.getSelectedItemPosition() == 1;
        boolean enabled = enabledBox.isChecked();

        boolean schedChanged = interval != prefs.getInt(WallpaperChanger.KEY_INTERVAL, 2)
                || enabled != prefs.getBoolean(WallpaperChanger.KEY_ENABLED, false)
                || hour != prefs.getInt(WallpaperChanger.KEY_HOUR, 7)
                || minute != prefs.getInt(WallpaperChanger.KEY_MIN, 0);
        boolean randomChanged = random != prefs.getBoolean(WallpaperChanger.KEY_RANDOM, false);
        boolean fitChanged = fit != prefs.getBoolean(WallpaperChanger.KEY_FIT, false);
        boolean folderChanged = !folder.equals(prefs.getString(WallpaperChanger.KEY_FOLDER,
                WallpaperChanger.defaultFolder()));

        if (!schedChanged && !randomChanged && !fitChanged && !folderChanged) return;

        long now = System.currentTimeMillis();
        SharedPreferences.Editor e = prefs.edit();
        e.putString(WallpaperChanger.KEY_FOLDER, folder)
                .putInt(WallpaperChanger.KEY_INTERVAL, interval)
                .putBoolean(WallpaperChanger.KEY_RANDOM, random)
                .putBoolean(WallpaperChanger.KEY_FIT, fit)
                .putBoolean(WallpaperChanger.KEY_ENABLED, enabled)
                .putInt(WallpaperChanger.KEY_HOUR, hour)
                .putInt(WallpaperChanger.KEY_MIN, minute);
        if (schedChanged) {
            e.putLong(WallpaperChanger.KEY_ANCHOR, Scheduler.dayStart(now));
            e.putLong(WallpaperChanger.KEY_LASTTIME, now);
        }
        if (folderChanged) {
            e.putInt(WallpaperChanger.KEY_CUR, -1).putInt(WallpaperChanger.KEY_PREV, -1)
                    .putInt(WallpaperChanger.KEY_NEXT, -1);
        } else if (randomChanged) {
            e.putInt(WallpaperChanger.KEY_NEXT, -1);
        }
        e.commit();

        Scheduler.schedule(this);
        updateTimeRow();
        updateInfo();
        refreshPreview();
    }

    // ---------- תצוגה ----------

    private void updateTimeRow() {
        int interval = intervalSpin.getSelectedItemPosition();
        timeBtn.setText(String.format("שעת ההחלפה: %02d:%02d", hour, minute));
        timeBtn.setVisibility(Scheduler.hasTime(interval) ? View.VISIBLE : View.GONE);
    }

    private void updateInfo() {
        String f = prefs.getString(WallpaperChanger.KEY_FOLDER, WallpaperChanger.defaultFolder());
        folderText.setText(f);
        StringBuilder sb = new StringBuilder();
        if (!new File(f).isDirectory()) {
            sb.append("התיקייה לא קיימת - בחר תיקייה עם תמונות");
        } else {
            sb.append("נמצאו ").append(WallpaperChanger.listImages(f).length).append(" תמונות");
        }
        if (prefs.getBoolean(WallpaperChanger.KEY_ENABLED, false)) {
            long next = Scheduler.slots(prefs, System.currentTimeMillis())[1];
            sb.append("\nההחלפה הבאה: ")
                    .append(new SimpleDateFormat("dd/MM HH:mm").format(new Date(next)));
        } else {
            sb.append("\nהחלפה אוטומטית כבויה");
        }
        info.setText(sb.toString());
    }

    private void refreshPreview() {
        final boolean fit = prefs.getBoolean(WallpaperChanger.KEY_FIT, false);
        final int tw = dp(120), th = dp(213);
        new AsyncTask<Void, Void, Bitmap[]>() {
            protected Bitmap[] doInBackground(Void... v) {
                Bitmap[] r = new Bitmap[2];
                try {
                    Context c = getApplicationContext();
                    SharedPreferences p = WallpaperChanger.prefs(c);
                    File[] files = WallpaperChanger.listImages(
                            p.getString(WallpaperChanger.KEY_FOLDER, WallpaperChanger.defaultFolder()));
                    int n = files.length;
                    if (n == 0) return r;
                    WallpaperChanger.ensureNext(c);
                    int cur = p.getInt(WallpaperChanger.KEY_CUR, -1);
                    int next = p.getInt(WallpaperChanger.KEY_NEXT, -1);
                    if (cur >= 0 && cur < n) r[0] = WallpaperChanger.render(files[cur], tw, th, fit);
                    if (next >= 0 && next < n) r[1] = WallpaperChanger.render(files[next], tw, th, fit);
                } catch (Throwable ignored) { }
                return r;
            }
            protected void onPostExecute(Bitmap[] r) {
                curImg.setImageBitmap(r[0]);
                nextImg.setImageBitmap(r[1]);
            }
        }.execute();
    }

    // ---------- החלפה ידנית ----------

    private void runChange(final boolean forward) {
        nextBtn.setEnabled(false);
        prevBtn.setEnabled(false);
        new AsyncTask<Void, Void, String>() {
            protected String doInBackground(Void... v) {
                Context c = getApplicationContext();
                return forward ? WallpaperChanger.forward(c) : WallpaperChanger.back(c);
            }
            protected void onPostExecute(String msg) {
                nextBtn.setEnabled(true);
                prevBtn.setEnabled(true);
                Toast.makeText(MainActivity.this, msg, Toast.LENGTH_SHORT).show();
                updateInfo();
                refreshPreview();
            }
        }.execute();
    }

    // ---------- בחירת שעה ----------

    private void showTimePicker() {
        new TimePickerDialog(this, new TimePickerDialog.OnTimeSetListener() {
            public void onTimeSet(TimePicker view, int h, int m) {
                hour = h;
                minute = m;
                updateTimeRow();
                saveFromUi();
            }
        }, hour, minute, true).show();
    }

    // ---------- בחירת תיקייה ----------

    private void showFolderPicker(File start) {
        while (start != null && !start.isDirectory()) start = start.getParentFile();
        if (start == null) start = Environment.getExternalStorageDirectory();
        final File dir = start;

        File[] subs = dir.listFiles(new FileFilter() {
            public boolean accept(File f) {
                return f.isDirectory() && !f.getName().startsWith(".");
            }
        });
        if (subs == null) subs = new File[0];
        Arrays.sort(subs, new Comparator<File>() {
            public int compare(File a, File b) {
                return a.getName().compareToIgnoreCase(b.getName());
            }
        });

        final File parent = dir.getParentFile();
        final List<File> entries = new ArrayList<File>();
        List<String> names = new ArrayList<String>();
        if (parent != null) {
            entries.add(parent);
            names.add(".. (תיקייה למעלה)");
        }
        for (File s : subs) {
            entries.add(s);
            names.add(s.getName());
        }

        int count = WallpaperChanger.listImages(dir.getAbsolutePath()).length;
        AlertDialog.Builder b = new AlertDialog.Builder(this);
        b.setTitle(dir.getAbsolutePath());
        b.setItems(names.toArray(new String[names.size()]), new DialogInterface.OnClickListener() {
            public void onClick(DialogInterface d, int which) {
                showFolderPicker(entries.get(which));
            }
        });
        b.setPositiveButton("בחר (" + count + " תמונות)", new DialogInterface.OnClickListener() {
            public void onClick(DialogInterface d, int which) {
                folder = dir.getAbsolutePath();
                saveFromUi();
                updateInfo();
            }
        });
        b.setNegativeButton("ביטול", null);
        b.show();
    }
}
