package vn.cardroid;

import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.os.SystemClock;

/** Shared state of the main process: settings, car connection and what the reader should do. */
final class Hub {
    static final String AUTO = "auto";
    static final String CAMERA = "camera";
    static final String OVER = "over";
    static final String AWAKE = "awake";
    static final String CLOSE = "close";
    static final String LOCK = "lock";
    static final String SCREENOFF = ScreenOff.KEY;
    static final String LIFT = Lift.KEY;
    static final String ART = "art";
    static final String RIGHT = "right";

    private static final long READER_ALIVE_MS = 12_000;

    static volatile boolean manual;
    /** Set by "Tắt"; cleared when the car disconnects so the next trip starts by itself again. */
    static volatile boolean paused;
    static volatile boolean retry;
    static volatile long readerSeen = Long.MIN_VALUE / 2;
    static volatile String readerState = "none";
    static volatile boolean bubbleSeen;
    /** Shizuku is running (set by the binder listeners in Shell). */
    static volatile boolean shizuku;
    /** Our own picture has been on the dashboard since the car connected. */
    static volatile boolean drawn;
    /** The reader holds the panel dark (screen-off mode), and when it said so. */
    static volatile boolean panelDark;
    static volatile long panelDarkSeen = Long.MIN_VALUE / 2;
    /** The reader captures only Vietmap's layers (#75): no patch is needed. */
    static volatile boolean layersUid;
    /** BlackActivity is in front. */
    static volatile boolean blackShown;
    /** A wireless hiccup must not close and reopen everything. */
    private static final long DROP_MS = 20_000;
    private static long lastConnected = Long.MIN_VALUE / 2;
    private static int car = -1;
    private static long carChecked = Long.MIN_VALUE / 2;

    private Hub() {
    }

    static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences("cardroid", Context.MODE_PRIVATE);
    }

    static boolean on(Context context, String key) {
        return prefs(context).getBoolean(key, true);
    }

    /** Not {@link #on}: this one is on unless the user turned it off (#61). */
    static boolean screenOff(Context context) {
        android.content.SharedPreferences p = prefs(context);
        return ScreenOff.value(p.contains(SCREENOFF), p.getBoolean(SCREENOFF, ScreenOff.DEFAULT));
    }

    /** Pick-up gestures seen since the app process started; the reader watches it change (#77). */
    static volatile long liftCount;

    static boolean lift(Context context) {
        android.content.SharedPreferences p = prefs(context);
        return Lift.value(p.contains(LIFT), p.getBoolean(LIFT, Lift.DEFAULT));
    }

    /** The pick-up gesture sensor, or null when the phone has none or the lookup fails. */
    static android.hardware.Sensor liftSensor(Context context) {
        try {
            android.hardware.SensorManager m = context.getSystemService(android.hardware.SensorManager.class);
            return m == null ? null : m.getDefaultSensor(Lift.SENSOR, true);
        } catch (Throwable e) {
            return null;
        }
    }

    static boolean readerAlive() {
        return SystemClock.elapsedRealtime() - readerSeen < READER_ALIVE_MS;
    }

    static boolean wanted(Context context) {
        boolean near = car(context) == 2 || SystemClock.elapsedRealtime() - lastConnected < DROP_MS;
        return !paused && (manual || on(context, AUTO) && near);
    }

    /** 2 = Android Auto projection, 0 = not connected. */
    static synchronized int car(Context context) {
        long now = SystemClock.elapsedRealtime();
        if (now - carChecked < 1_500) return car;
        carChecked = now;
        int state = 0;
        try (Cursor c = context.getContentResolver().query(
                new Uri.Builder().scheme("content").authority("androidx.car.app.connection").build(),
                new String[] {"CarConnectionState"}, null, null, null)) {
            if (c != null && c.moveToNext()) {
                state = c.getInt(c.getColumnIndexOrThrow("CarConnectionState"));
            }
        } catch (RuntimeException e) {
            android.util.Log.w(AlertService.TAG, "car state unavailable", e);
        }
        if (state == 2) lastConnected = now;
        if (car == 2 && state != 2) manual = false;
        if (car != state) drawn = false;
        // A new connection always starts by itself, even if alerts were switched off before it.
        if (state == 2 && car == 0) paused = false;
        car = state;
        return car;
    }
}
