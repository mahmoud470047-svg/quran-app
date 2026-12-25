package com.mahmoud470047.quranapp;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import androidx.core.content.ContextCompat;

public class AdhanReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context ctx, Intent in) {
        Intent s = new Intent(ctx, AdhanService.class);
        s.putExtra("name", in.getStringExtra("name"));
        s.putExtra("sound", in.getStringExtra("sound"));
        ContextCompat.startForegroundService(ctx, s);
        PrayerWidget.updateAll(ctx);
    }
}
