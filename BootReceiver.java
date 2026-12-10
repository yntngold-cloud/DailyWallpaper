package com.example.dailywallpaper;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        // אחרי הפעלה מחדש של הטלפון צריך לתזמן מחדש
        Scheduler.schedule(context);
    }
}
