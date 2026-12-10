package com.example.dailywallpaper;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class AlarmReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(final Context context, Intent intent) {
        final PendingResult result = goAsync();
        new Thread(new Runnable() {
            public void run() {
                try {
                    WallpaperChanger.change(context.getApplicationContext());
                } finally {
                    result.finish();
                }
            }
        }).start();
    }
}
