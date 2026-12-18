package com.mahmoud470047.quranapp;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

public class AdhanActivity extends Activity {
    private final BroadcastReceiver done = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            finish();
        }
    };
    private boolean registered = false;

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }

    private TextView text(String t, int sp, int color) {
        TextView tv = new TextView(this);
        tv.setText(t);
        tv.setTextSize(sp);
        tv.setTextColor(color);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(0, dp(8), 0, dp(8));
        return tv;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true);
            setTurnScreenOn(true);
        }
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        String name = getIntent().getStringExtra("name");
        if (name == null) name = "";

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xFF0B1C19);

        int bg = getResources().getIdentifier("adhan_bg", "drawable", getPackageName());
        if (bg != 0) {
            ImageView iv = new ImageView(this);
            iv.setImageResource(bg);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            root.addView(iv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            View shade = new View(this);
            shade.setBackgroundColor(0x55000000);
            root.addView(shade, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER);
        col.setPadding(dp(24), dp(24), dp(24), dp(24));
        col.addView(text("🕌", 64, 0xFFD9B45A));
        col.addView(text("حان الآن موعد أذان " + name, 26, 0xFFEEF3EF));
        col.addView(text("حيَّ على الصلاة، حيَّ على الفلاح", 18, 0xFF9DB5AC));

        Button stop = new Button(this);
        stop.setText("إيقاف الأذان");
        stop.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                stopAdhan();
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(28);
        col.addView(stop, lp);
        root.addView(col, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        int sb = 0;
        int rid = getResources().getIdentifier("status_bar_height", "dimen", "android");
        if (rid > 0) sb = getResources().getDimensionPixelSize(rid);

        TextView x = new TextView(this);
        x.setText("✕");
        x.setTextSize(24);
        x.setTextColor(0xFFEEF3EF);
        x.setGravity(Gravity.CENTER);
        GradientDrawable circle = new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        circle.setColor(0x33FFFFFF);
        x.setBackground(circle);
        x.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                stopAdhan();
            }
        });
        FrameLayout.LayoutParams xp = new FrameLayout.LayoutParams(dp(48), dp(48));
        xp.gravity = Gravity.TOP | Gravity.END;
        xp.topMargin = sb + dp(12);
        xp.setMarginEnd(dp(16));
        root.addView(x, xp);

        setContentView(root);

        ContextCompat.registerReceiver(this, done, new IntentFilter(AdhanService.ACTION_DONE), ContextCompat.RECEIVER_NOT_EXPORTED);
        registered = true;
    }

    private void stopAdhan() {
        Intent s = new Intent(this, AdhanService.class);
        s.setAction(AdhanService.ACTION_STOP);
        startService(s);
        finish();
    }

    @Override
    protected void onDestroy() {
        if (registered) {
            try {
                unregisterReceiver(done);
            } catch (Exception e) {
                // ignore
            }
        }
        super.onDestroy();
    }
}
