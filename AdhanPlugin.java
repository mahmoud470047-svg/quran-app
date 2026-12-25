package com.mahmoud470047.quranapp;

import android.app.AlarmManager;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;

import androidx.core.content.ContextCompat;

import com.getcapacitor.JSArray;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

import org.json.JSONArray;
import org.json.JSONObject;

@CapacitorPlugin(name = "Adhan")
public class AdhanPlugin extends Plugin {
    static final String PREFS = "adhan_prefs";
    static final String ACTION = "com.mahmoud470047.quranapp.ADHAN";

    @PluginMethod
    public void schedule(PluginCall call) {
        JSArray items = call.getArray("items");
        if (items == null) {
            call.reject("no items");
            return;
        }
        Context ctx = getContext();
        cancelAll(ctx);
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("items", items.toString()).apply();
        int n = scheduleFromPrefs(ctx);
        JSObject r = new JSObject();
        r.put("count", n);
        call.resolve(r);
    }

    @PluginMethod
    public void setTimes(PluginCall call) {
        JSArray days = call.getArray("days");
        if (days == null) {
            call.reject("no days");
            return;
        }
        Context ctx = getContext();
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("times", days.toString()).apply();
        PrayerWidget.updateAll(ctx);
        call.resolve();
    }

    @PluginMethod
    public void pinWidget(PluginCall call) {
        Context ctx = getContext();
        if (Build.VERSION.SDK_INT >= 26) {
            AppWidgetManager am = ctx.getSystemService(AppWidgetManager.class);
            if (am != null && am.isRequestPinAppWidgetSupported()) {
                String v = call.getString("variant", "classic");
                Class<?> k = PrayerWidget.class;
                if ("wide".equals(v)) k = PrayerWidgetWide.class;
                else if ("mini".equals(v)) k = PrayerWidgetMini.class;
                else if ("light".equals(v)) k = PrayerWidgetLight.class;
                am.requestPinAppWidget(new ComponentName(ctx, k), null, null);
                call.resolve();
                return;
            }
        }
        call.reject("unsupported");
    }

    @PluginMethod
    public void cancel(PluginCall call) {
        Context ctx = getContext();
        cancelAll(ctx);
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove("items").apply();
        call.resolve();
    }

    @PluginMethod
    public void test(PluginCall call) {
        Intent s = new Intent(getContext(), AdhanService.class);
        s.putExtra("name", call.getString("name", "العصر"));
        s.putExtra("sound", call.getString("sound", "adhan_makkah"));
        ContextCompat.startForegroundService(getContext(), s);
        call.resolve();
    }

    @PluginMethod
    public void stop(PluginCall call) {
        Intent s = new Intent(getContext(), AdhanService.class);
        s.setAction(AdhanService.ACTION_STOP);
        getContext().startService(s);
        call.resolve();
    }

    @PluginMethod
    public void status(PluginCall call) {
        Context ctx = getContext();
        JSObject r = new JSObject();
        boolean overlay = true;
        if (Build.VERSION.SDK_INT >= 23) {
            overlay = Settings.canDrawOverlays(ctx);
        }
        boolean fullScreen = true;
        if (Build.VERSION.SDK_INT >= 34) {
            NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
            fullScreen = nm.canUseFullScreenIntent();
        }
        r.put("overlay", overlay);
        r.put("fullScreen", fullScreen);
        call.resolve(r);
    }

    @PluginMethod
    public void openOverlaySettings(PluginCall call) {
        Intent i = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getContext().getPackageName()));
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        getContext().startActivity(i);
        call.resolve();
    }

    @PluginMethod
    public void openFullScreenSettings(PluginCall call) {
        if (Build.VERSION.SDK_INT >= 34) {
            Intent i = new Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:" + getContext().getPackageName()));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getContext().startActivity(i);
        }
        call.resolve();
    }

    static PendingIntent pending(Context ctx, int id, JSONObject o, boolean create) {
        Intent i = new Intent(ctx, AdhanReceiver.class);
        i.setAction(ACTION);
        if (o != null) {
            i.putExtra("name", o.optString("name"));
            i.putExtra("sound", o.optString("sound"));
        }
        int flags = PendingIntent.FLAG_IMMUTABLE;
        flags |= create ? PendingIntent.FLAG_UPDATE_CURRENT : PendingIntent.FLAG_NO_CREATE;
        return PendingIntent.getBroadcast(ctx, id, i, flags);
    }

    static void cancelAll(Context ctx) {
        try {
            String s = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("items", "[]");
            JSONArray arr = new JSONArray(s);
            AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
            for (int k = 0; k < arr.length(); k++) {
                int id = arr.getJSONObject(k).getInt("id");
                PendingIntent p = pending(ctx, id, null, false);
                if (p != null) {
                    am.cancel(p);
                    p.cancel();
                }
            }
        } catch (Exception e) {
            // ignore
        }
    }

    static int scheduleFromPrefs(Context ctx) {
        int count = 0;
        try {
            String s = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("items", "[]");
            JSONArray arr = new JSONArray(s);
            AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
            long now = System.currentTimeMillis();
            for (int k = 0; k < arr.length(); k++) {
                JSONObject o = arr.getJSONObject(k);
                long at = o.getLong("at");
                if (at <= now) continue;
                PendingIntent p = pending(ctx, o.getInt("id"), o, true);
                try {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p);
                } catch (SecurityException se) {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p);
                }
                count++;
            }
        } catch (Exception e) {
            // ignore
        }
        return count;
    }
}
