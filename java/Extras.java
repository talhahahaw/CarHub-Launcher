package com.cardash.launcher;

import android.app.*;
import android.content.*;
import android.content.pm.ResolveInfo;
import android.graphics.*;
import android.location.*;
import android.os.*;
import android.view.*;
import android.widget.*;

public final class Extras {
    static float kmh, trip;
    static long start, lap, total;
    static int state; // 0 idle, 1 armed, 2 running, 3 done
    static Location last;
    static boolean gps;

    static final LocationListener GPS = new LocationListener() {
        public void onLocationChanged(Location l) {
            if (!l.hasSpeed()) return;
            float v = l.getSpeed() * 3.6f;
            if (last != null) {
                long t0 = last.getElapsedRealtimeNanos() / 1000000, t = l.getElapsedRealtimeNanos() / 1000000;
                if (v > 3 && l.getAccuracy() < 25) trip += last.distanceTo(l) / 1000;
                if (state == 1 && kmh < 1 && v >= 1) { start = t0; state = 2; }
                if (state == 2) {
                    if (lap == 0 && v >= 60) lap = t0 + (long) ((60 - kmh) / (v - kmh) * (t - t0)) - start;
                    if (v >= 100) { total = t0 + (long) ((100 - kmh) / (v - kmh) * (t - t0)) - start; state = 3; }
                }
            }
            kmh = v;
            last = l;
        }
        public void onStatusChanged(String p, int s, Bundle b) {}
        public void onProviderEnabled(String p) {}
        public void onProviderDisabled(String p) {}
    };

    public static void attach(final Activity a) {
        a.getWindow().getDecorView().post(new Runnable() { public void run() { setUp(a); } });
    }

    static View find(Activity a, String id) {
        return a.findViewById(a.getResources().getIdentifier(id, "id", a.getPackageName()));
    }

    static void setUp(final Activity a) {
        final FrameLayout root = a.findViewById(android.R.id.content);
        View sport = find(a, "sport");
        if (sport != null) sport.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { full(root, new Dial(a)); }
        });
        View apps = find(a, "toggle");
        if (apps != null) apps.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { drawer(a, root); }
        });
        if (root.findViewWithTag("extras") != null) return;

        final Road road = new Road(a);
        root.addView(road, new FrameLayout.LayoutParams(1, 1));

        final Button info = button(a, "");
        info.setTag("extras");
        root.addView(info, new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL));
        info.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { fuel(a); } });

        Button off = button(a, "Screen off");
        root.addView(off, new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.RIGHT));
        off.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                // Dims to minimum with a black cover. Tap to wake.
                brightness(a, 0f);
                View black = new View(a);
                black.setBackgroundColor(Color.BLACK);
                full(root, black);
                black.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View b) { brightness(a, -1f); root.removeView(b); }
                });
            }
        });

        Button aod = button(a, "Clock");
        root.addView(aod, new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL));
        aod.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                TextClock c = new TextClock(a);
                c.setFormat12Hour("h:mm\nEEE, d MMM");
                c.setFormat24Hour("HH:mm\nEEE, d MMM");
                c.setTextSize(56);
                c.setTextColor(Color.LTGRAY);
                c.setGravity(Gravity.CENTER);
                c.setBackgroundColor(Color.BLACK);
                full(root, c);
                c.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View x) { root.removeView(x); }
                });
            }
        });

        new Runnable() {
            public void run() {
                if (a.isDestroyed()) return;
                if (!gps && a.checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) == 0) {
                    LocationManager lm = (LocationManager) a.getApplicationContext().getSystemService(Context.LOCATION_SERVICE);
                    try { lm.requestLocationUpdates("gps", 200, 0, GPS); gps = true; } catch (Exception e) {}
                }
                float avg = a.getSharedPreferences("extras", 0).getFloat("avg", 0);
                info.setText(String.format("%.0f km/h  |  Trip %.1f km  |  %s", kmh, trip,
                        avg > 0 ? String.format("%.1f km/L", avg) : "Set fuel"));
                View car = find(a, "car");
                Rect r = new Rect();
                boolean show = kmh >= 1 && car != null && car.isShown() && car.getGlobalVisibleRect(r);
                road.setVisibility(show ? View.VISIBLE : View.GONE);
                if (show) {
                    int[] o = new int[2];
                    root.getLocationInWindow(o);
                    road.setX(r.left - o[0]);
                    road.setY(r.bottom - o[1] - r.height() / 4);
                    ViewGroup.LayoutParams p = road.getLayoutParams();
                    if (p.width != r.width()) { p.width = r.width(); p.height = r.height() / 4; road.requestLayout(); }
                }
                root.postDelayed(this, 500);
            }
        }.run();
    }

    static Button button(Context c, String s) {
        Button b = new Button(c);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        b.setBackgroundColor(0x99000000);
        return b;
    }

    static void full(FrameLayout root, View v) {
        v.setClickable(true);
        v.setKeepScreenOn(true);
        root.addView(v, new FrameLayout.LayoutParams(-1, -1));
    }

    static void brightness(Activity a, float b) {
        WindowManager.LayoutParams p = a.getWindow().getAttributes();
        p.screenBrightness = b;
        a.getWindow().setAttributes(p);
    }

    static void fuel(final Activity a) {
        final SharedPreferences s = a.getSharedPreferences("extras", 0);
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        final EditText odo = new EditText(a), litres = new EditText(a);
        odo.setHint("Odometer now (km)");
        litres.setHint("Litres to fill tank full");
        odo.setInputType(8194);
        litres.setInputType(8194);
        box.addView(odo);
        box.addView(litres);
        new AlertDialog.Builder(a).setTitle("Full-tank fill").setView(box).setNegativeButton("Cancel", null)
            .setPositiveButton("Save", new DialogInterface.OnClickListener() {
                public void onClick(DialogInterface d, int w) {
                    try {
                        float now = Float.parseFloat(odo.getText().toString()), l = Float.parseFloat(litres.getText().toString());
                        float before = s.getFloat("odo", 0);
                        SharedPreferences.Editor e = s.edit().putFloat("odo", now);
                        if (before > 0 && now > before && l > 0) e.putFloat("avg", (now - before) / l);
                        e.apply();
                    } catch (NumberFormatException x) {}
                }
            }).show();
    }

    static void drawer(final Activity a, final FrameLayout root) {
        final FrameLayout page = new FrameLayout(a);
        page.setBackgroundColor(0xF2000000);
        HorizontalScrollView scroll = new HorizontalScrollView(a);
        GridLayout grid = new GridLayout(a);
        grid.setOrientation(GridLayout.VERTICAL);
        grid.setRowCount(2);
        Intent q = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        for (final ResolveInfo i : a.getPackageManager().queryIntentActivities(q, 0)) {
            Button b = button(a, i.loadLabel(a.getPackageManager()).toString());
            b.setBackgroundColor(0);
            b.setMaxLines(1);
            android.graphics.drawable.Drawable icon = i.loadIcon(a.getPackageManager());
            int size = (int) (64 * a.getResources().getDisplayMetrics().density);
            icon.setBounds(0, 0, size, size);
            b.setCompoundDrawables(null, icon, null, null);
            b.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    root.removeView(page);
                    a.startActivity(new Intent(Intent.ACTION_MAIN).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        .setClassName(i.activityInfo.packageName, i.activityInfo.name));
                }
            });
            grid.addView(b, new ViewGroup.LayoutParams(root.getWidth() / 5, root.getHeight() * 2 / 5));
        }
        scroll.addView(grid);
        page.addView(scroll, new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER));
        Button close = button(a, "✕");
        close.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { root.removeView(page); } });
        page.addView(close, new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.RIGHT));
        full(root, page);
    }

    static final class Road extends View {
        final Paint p = new Paint();
        float move;
        long before;
        Road(Context c) { super(c); }
        protected void onDraw(Canvas c) {
            long now = SystemClock.uptimeMillis();
            float w = getWidth(), h = getHeight(), step = w / 5;
            move = (move + Math.min(now - before, 100) * (0.05f + kmh / 200)) % step;
            before = now;
            p.setColor(0x99FFFFFF);
            for (float x = -move; x < w; x += step) c.drawRect(x, h * 0.75f, x + step / 2, h * 0.8f, p);
            postInvalidateDelayed(50);
        }
    }

    static final class Dial extends View {
        final Paint p = new Paint(1);
        Dial(Context c) { super(c); }
        public boolean onTouchEvent(MotionEvent e) {
            if (e.getAction() == MotionEvent.ACTION_UP) {
                if (e.getX() > getWidth() * 0.85f && e.getY() < getHeight() * 0.2f) ((ViewGroup) getParent()).removeView(this);
                else { state = 1; lap = total = 0; }
            }
            return true;
        }
        void text(Canvas c, String s, float x, float y, float size) {
            p.setStyle(Paint.Style.FILL);
            p.setColor(Color.WHITE);
            p.setTextSize(size);
            c.drawText(s, x, y, p);
        }
        protected void onDraw(Canvas c) {
            c.drawColor(Color.BLACK);
            p.setTextAlign(Paint.Align.CENTER);
            float x = getWidth() / 2f, y = getHeight() / 2f, r = Math.min(x, y) * 0.85f;
            RectF arc = new RectF(x - r, y - r, x + r, y + r);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(r * 0.08f);
            p.setColor(Color.DKGRAY);
            c.drawArc(arc, 135, 270, false, p);
            p.setColor(Color.RED);
            c.drawArc(arc, 135, 270 * Math.min(kmh / 100, 1), false, p);
            long ms = state == 2 ? SystemClock.elapsedRealtime() - start : total;
            text(c, (int) kmh + " km/h", x, y - r * 0.3f, r * 0.2f);
            text(c, String.format("%.1f s", ms / 1000f), x, y + r * 0.1f, r * 0.35f);
            if (lap > 0) text(c, String.format("0-60: %.1f s", lap / 1000f), x, y + r * 0.35f, r * 0.13f);
            text(c, state == 1 ? "Ready" : state == 2 ? "" : "TAP TO GO", x, y + r * 0.65f, r * 0.13f);
            text(c, "✕", getWidth() * 0.93f, getHeight() * 0.1f, r * 0.15f);
            postInvalidateDelayed(100);
        }
    }
}
