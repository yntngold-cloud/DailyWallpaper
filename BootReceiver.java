package com.example.dailywallpaper;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** רץ אחרי הפעלת הטלפון ואחרי כל ביטול נעילה: משלים החלפה שהוחמצה ומתזמן מחדש. */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        Scheduler.runAsync(context, goAsync());
    }
}
