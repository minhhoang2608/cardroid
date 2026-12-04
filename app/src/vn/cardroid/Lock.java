package vn.cardroid;

import android.content.Context;
import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.MotionEvent;

/** Touch lock of the dim screen: hold the lock button to open it. Main thread only. */
final class Lock {
    static final long HOLD_MS = 2_000;
    /** Open this long without a touch, then locked again. */
    static final long OPEN_MS = 15_000;

    /** Where the lock button is on screen, set by BlackActivity. */
    static final Rect button = new Rect();
    private static final Handler handler = new Handler(Looper.getMainLooper());
    private static volatile boolean open;
    private static long openUntil;
    private static long pressedAt;
    private static Runnable changed = () -> { };

    private static final Runnable unlock = () -> {
        pressedAt = 0;
        open = true;
        touched();
        changed.run();
    };

    private Lock() {
    }

    static void listener(Runnable r) {
        changed = r;
    }

    static boolean locked(Context context) {
        return ScreenOff.locked(Hub.on(context, Hub.LOCK), open, Hub.screenOff(context));
    }

    static void touched() {
        openUntil = SystemClock.elapsedRealtime() + OPEN_MS;
    }

    /** While the dim screen is in front and nobody touches it. */
    static void expire() {
        if (open && SystemClock.elapsedRealtime() > openUntil) close();
    }

    static void close() {
        open = false;
        pressedAt = 0;
        handler.removeCallbacks(unlock);
    }

    /** 0..1 while the button is held. */
    static float progress() {
        return pressedAt == 0 ? 0
                : Math.min(1, (SystemClock.elapsedRealtime() - pressedAt) / (float) HOLD_MS);
    }

    /** Every touch on the locked screen ends here and nothing else reacts to it. */
    static boolean touch(MotionEvent e) {
        boolean inside = button.contains((int) e.getRawX(), (int) e.getRawY());
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (inside) {
                    pressedAt = SystemClock.elapsedRealtime();
                    handler.postDelayed(unlock, HOLD_MS);
                }
                break;
            case MotionEvent.ACTION_MOVE:
                if (inside) break;
                // fall through: sliding off the button cancels
            default:
                pressedAt = 0;
                handler.removeCallbacks(unlock);
        }
        changed.run();
        return true;
    }
}
