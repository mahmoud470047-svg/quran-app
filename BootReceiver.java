package com.mahmoud470047.quranapp;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context ctx, Intent in) {
        AdhanPlugin.scheduleFromPrefs(ctx);
        PrayerWidget.updateAll(ctx);
    }
}
