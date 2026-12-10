package com.example.dailywallpaper;

import android.app.Activity;
import android.content.SharedPreferences;
import android.os.AsyncTask;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;

public class MainActivity extends Activity {

    private EditText folderEdit;
    private TextView info;
    private Spinner intervalSpin, orderSpin;
    private CheckBox enabledBox;
    private SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences(WallpaperChanger.PREFS, MODE_PRIVATE);

        int pad = (int) (16 * getResources().getDisplayMetrics().density);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, pad, pad, pad);

        root.addView(label("תיקיית התמונות בטלפון:"));
        folderEdit = new EditText(this);
        folderEdit.setSingleLine(true);
        folderEdit.setText(prefs.getString(WallpaperChanger.KEY_FOLDER, WallpaperChanger.defaultFolder()));
        root.addView(folderEdit);

        info = new TextView(this);
        info.setGravity(Gravity.RIGHT);
        root.addView(info);

        root.addView(label("תדירות החלפה:"));
        intervalSpin = new Spinner(this);
        intervalSpin.setAdapter(new ArrayAdapter<String>(this,
                android.R.layout.simple_spinner_dropdown_item, Scheduler.LABELS));
        intervalSpin.setSelection(prefs.getInt(WallpaperChanger.KEY_INTERVAL, 2));
        root.addView(intervalSpin);

        root.addView(label("סדר התמונות:"));
        orderSpin = new Spinner(this);
        orderSpin.setAdapter(new ArrayAdapter<String>(this,
                android.R.layout.simple_spinner_dropdown_item,
                new String[]{"לפי סדר השמות", "אקראי"}));
        orderSpin.setSelection(prefs.getBoolean(WallpaperChanger.KEY_RANDOM, false) ? 1 : 0);
        root.addView(orderSpin);

        enabledBox = new CheckBox(this);
        enabledBox.setText("הפעל החלפה אוטומטית");
        enabledBox.setChecked(prefs.getBoolean(WallpaperChanger.KEY_ENABLED, false));
        root.addView(enabledBox);

        Button save = new Button(this);
        save.setText("שמור");
        save.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { save(); }
        });
        root.addView(save);

        Button now = new Button(this);
        now.setText("החלף רקע עכשיו");
        now.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                save();
                changeNow();
            }
        });
        root.addView(now);

        TextView credit = new TextView(this);
        credit.setText("פותח על ידי y.g");
        credit.setGravity(Gravity.CENTER);
        credit.setTextSize(13);
        credit.setTextColor(0xFF888888);
        credit.setPadding(0, 40, 0, 0);
        root.addView(credit);

        ScrollView sv = new ScrollView(this);
        sv.addView(root);
        setContentView(sv);
        updateInfo();
    }

    private TextView label(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setGravity(Gravity.RIGHT);
        t.setTextSize(16);
        t.setPadding(0, 24, 0, 4);
        return t;
    }

    private void save() {
        String folder = folderEdit.getText().toString().trim();
        if (folder.length() == 0) folder = WallpaperChanger.defaultFolder();
        prefs.edit()
                .putString(WallpaperChanger.KEY_FOLDER, folder)
                .putInt(WallpaperChanger.KEY_INTERVAL, intervalSpin.getSelectedItemPosition())
                .putBoolean(WallpaperChanger.KEY_RANDOM, orderSpin.getSelectedItemPosition() == 1)
                .putBoolean(WallpaperChanger.KEY_ENABLED, enabledBox.isChecked())
                .commit();
        Scheduler.schedule(this);
        updateInfo();
        Toast.makeText(this, "נשמר", Toast.LENGTH_SHORT).show();
    }

    private void updateInfo() {
        String folder = prefs.getString(WallpaperChanger.KEY_FOLDER, WallpaperChanger.defaultFolder());
        File dir = new File(folder);
        if (!dir.isDirectory()) {
            info.setText("התיקייה לא קיימת - צור אותה והעתק אליה תמונות");
        } else {
            info.setText("נמצאו " + WallpaperChanger.listImages(folder).length + " תמונות");
        }
    }

    private void changeNow() {
        new AsyncTask<Void, Void, String>() {
            protected String doInBackground(Void... v) {
                return WallpaperChanger.change(getApplicationContext());
            }
            protected void onPostExecute(String msg) {
                Toast.makeText(MainActivity.this, msg, Toast.LENGTH_LONG).show();
            }
        }.execute();
    }
}
