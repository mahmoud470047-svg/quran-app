package com.mahmoud470047.quranapp;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.appwidget.AppWidgetProviderInfo;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Calendar;
import java.util.Locale;

public class PrayerWidget extends AppWidgetProvider {
    static final String REFRESH = "com.mahmoud470047.quranapp.WIDGET_REFRESH";
    static final String[] KEYS = {"Fajr", "Dhuhr", "Asr", "Maghrib", "Isha"};
    static final String[] NAMES = {"الفجر", "الظهر", "العصر", "المغرب", "العشاء"};

    @Override
    public void onUpdate(Context ctx, AppWidgetManager am, int[] ids) {
        for (int id : ids) update(ctx, am, id);
    }

    @Override
    public void onReceive(Context ctx, Intent intent) {
        if (intent != null && REFRESH.equals(intent.getAction())) {
            updateAll(ctx);
            return;
        }
        super.onReceive(ctx, intent);
    }

    static void updateAll(Context ctx) {
        try {
            AppWidgetManager am = AppWidgetManager.getInstance(ctx);
            Class<?>[] kinds = {PrayerWidget.class, PrayerWidgetWide.class, PrayerWidgetMini.class, PrayerWidgetLight.class};
            for (Class<?> k : kinds) {
                int[] ids = am.getAppWidgetIds(new ComponentName(ctx, k));
                for (int id : ids) update(ctx, am, id);
            }
        } catch (Exception e) {
            // ignore
        }
    }

    static String ar(String x) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < x.length(); i++) {
            char ch = x.charAt(i);
            if (ch >= '0' && ch <= '9') b.append((char) ('٠' + (ch - '0')));
            else b.append(ch);
        }
        return b.toString();
    }

    static String fmt(String t) {
        int h = Integer.parseInt(t.substring(0, 2));
        int m = Integer.parseInt(t.substring(3, 5));
        String ap = h >= 12 ? "م" : "ص";
        int h12 = (h % 12 == 0) ? 12 : (h % 12);
        return ar(h12 + ":" + String.format(Locale.US, "%02d", m)) + " " + ap;
    }

    static String key(Calendar c) {
        return String.format(Locale.US, "%02d-%02d-%04d", c.get(Calendar.DAY_OF_MONTH), c.get(Calendar.MONTH) + 1, c.get(Calendar.YEAR));
    }

    static JSONObject find(JSONArray arr, String k) throws Exception {
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.getJSONObject(i);
            if (k.equals(o.optString("date"))) return o;
        }
        return null;
    }

    static Calendar at(Calendar day, String hhmm) {
        Calendar c = (Calendar) day.clone();
        c.set(Calendar.HOUR_OF_DAY, Integer.parseInt(hhmm.substring(0, 2)));
        c.set(Calendar.MINUTE, Integer.parseInt(hhmm.substring(3, 5)));
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c;
    }

    static String left(Calendar now, Calendar target) {
        long mins = (target.getTimeInMillis() - now.getTimeInMillis()) / 60000;
        if (mins < 0) mins = 0;
        long h = mins / 60;
        long m = mins % 60;
        String s = "بعد ";
        if (h > 0) s += ar(String.valueOf(h)) + " ساعة" + (m > 0 ? " و" : "");
        if (m > 0 || h == 0) s += ar(String.valueOf(m)) + " دقيقة";
        return s;
    }

    static void set(RemoteViews v, Context ctx, String idName, String text, int color) {
        int rid = ctx.getResources().getIdentifier(idName, "id", ctx.getPackageName());
        if (rid == 0) return;
        v.setTextViewText(rid, text);
        v.setTextColor(rid, color);
    }

    static String clsOf(AppWidgetManager am, int id) {
        try {
            AppWidgetProviderInfo info = am.getAppWidgetInfo(id);
            return info != null ? info.provider.getClassName() : "";
        } catch (Exception e) {
            return "";
        }
    }

    static void update(Context ctx, AppWidgetManager am, int id) {
        String cls = clsOf(am, id);
        boolean light = cls.endsWith("PrayerWidgetLight");
        String layoutName = "widget_prayer";
        if (cls.endsWith("PrayerWidgetWide")) layoutName = "widget_wide";
        else if (cls.endsWith("PrayerWidgetMini")) layoutName = "widget_mini";
        else if (light) layoutName = "widget_light";

        int gold = light ? 0xFF7A5806 : 0xFFD9B45A;
        int main = light ? 0xFF14261F : 0xFFEEF3EF;
        int mute = light ? 0xFF3A5246 : 0xFF9DB5AC;

        String pkg = ctx.getPackageName();
        int layout = ctx.getResources().getIdentifier(layoutName, "layout", pkg);
        if (layout == 0) return;
        RemoteViews v = new RemoteViews(pkg, layout);
        long refreshAt = 0;
        try {
            String s = ctx.getSharedPreferences(AdhanPlugin.PREFS, Context.MODE_PRIVATE).getString("times", "[]");
            JSONArray arr = new JSONArray(s);
            Calendar now = Calendar.getInstance();
            JSONObject today = find(arr, key(now));
            if (today == null) {
                set(v, ctx, "w_next", "افتح التطبيق لتحميل المواقيت", mute);
                set(v, ctx, "w_nname", "—", gold);
                set(v, ctx, "w_ntime", "افتح التطبيق", main);
                set(v, ctx, "w_nleft", "", mute);
            } else {
                JSONObject t = today.getJSONObject("t");
                int next = -1;
                for (int i = 0; i < 5; i++) {
                    Calendar c = at(now, t.getString(KEYS[i]));
                    if (c.after(now)) {
                        next = i;
                        break;
                    }
                }
                Calendar nextCal = null;
                String nextName = "";
                String nextTime = "";
                if (next >= 0) {
                    nextCal = at(now, t.getString(KEYS[next]));
                    nextName = NAMES[next];
                    nextTime = fmt(t.getString(KEYS[next]));
                    refreshAt = nextCal.getTimeInMillis() + 60000;
                } else {
                    Calendar tm = (Calendar) now.clone();
                    tm.add(Calendar.DAY_OF_MONTH, 1);
                    JSONObject tomorrow = find(arr, key(tm));
                    if (tomorrow != null) {
                        String fj = tomorrow.getJSONObject("t").getString("Fajr");
                        nextCal = at(tm, fj);
                        nextName = "الفجر";
                        nextTime = fmt(fj);
                    }
                    Calendar mid = (Calendar) tm.clone();
                    mid.set(Calendar.HOUR_OF_DAY, 0);
                    mid.set(Calendar.MINUTE, 5);
                    mid.set(Calendar.SECOND, 0);
                    refreshAt = mid.getTimeInMillis();
                }
                String label = nextCal != null ? "القادمة: " + nextName + " " + nextTime : "";
                set(v, ctx, "w_next", label, mute);
                set(v, ctx, "w_nname", nextName, gold);
                set(v, ctx, "w_ntime", nextTime, main);
                set(v, ctx, "w_nleft", nextCal != null ? left(now, nextCal) : "", mute);
                for (int i = 0; i < 5; i++) {
                    int col = (i == next) ? gold : main;
                    set(v, ctx, "n" + i, NAMES[i], col);
                    set(v, ctx, "t" + i, fmt(t.getString(KEYS[i])), col);
                }
            }
        } catch (Exception e) {
            // ignore
        }
        set(v, ctx, "w_title", "🕌 مواقيت الصلاة", gold);
        Intent open = new Intent(ctx, MainActivity.class);
        PendingIntent pi = PendingIntent.getActivity(ctx, 0, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        int root = ctx.getResources().getIdentifier("w_root", "id", pkg);
        if (root != 0) v.setOnClickPendingIntent(root, pi);
        am.updateAppWidget(id, v);
        if (refreshAt > System.currentTimeMillis()) scheduleRefresh(ctx, refreshAt);
    }

    static void scheduleRefresh(Context ctx, long when) {
        try {
            AlarmManager alarm = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
            Intent i = new Intent(ctx, PrayerWidget.class);
            i.setAction(REFRESH);
            PendingIntent pi = PendingIntent.getBroadcast(ctx, 9001, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, pi);
        } catch (Exception e) {
            // ignore
        }
    }
}
