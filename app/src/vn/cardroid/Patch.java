package vn.cardroid;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.provider.Settings;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;

/**
 * A small opaque patch under the translucent Vietmap bubble, so the bubble stays readable while the user
 * uses another app. Windows of this type stack in the order they were added: the bubble must be added
 * after the patch, which happens whenever Vietmap goes to the background again.
 */
final class Patch {
    /** Wider for a while when signs in force appear there; it would cover other apps' buttons all the time. */
    private static final long WIDE_MS = 8_000;
    private static volatile long wideUntil;
    private boolean wide;

    private final Context context;
    private final WindowManager windows;
    private View view;

    Patch(Context context) {
        this.context = context;
        windows = context.getSystemService(WindowManager.class);
    }

    static Rect rect(Context context) {
        SharedPreferences p = Hub.prefs(context);
        int[] r = {p.getInt("l", 0), p.getInt("t", 450), p.getInt("r", 490), p.getInt("b", 892)};
        int[] size = screen(context);
        r = PatchArea.clamp(r, size[0], size[1]);
        if (wideNow()) r = PatchArea.widened(r, p.getInt("x", Reader.EXTRA_TO), size[0]);
        return new Rect(r[0], r[1], r[2], r[3]);
    }

    /** The screen size in pixels, so the patch never leaves it. */
    private static int[] screen(Context context) {
        Rect b = context.getSystemService(WindowManager.class).getMaximumWindowMetrics().getBounds();
        return new int[] {b.width(), b.height()};
    }

    /** The box was learned at least once (it is missing on a fresh install). */
    static boolean known(Context context) {
        return Hub.prefs(context).contains("t");
    }

    private static boolean wideNow() {
        return android.os.SystemClock.elapsedRealtime() < wideUntil;
    }

    /** Called with every reading: signs beside the bubble, or the edge of one, were seen. */
    void signs(boolean seen) {
        if (seen) wideUntil = android.os.SystemClock.elapsedRealtime() + WIDE_MS;
        if (wide == wideNow()) return;
        wide = wideNow();
        if (view != null) windows.updateViewLayout(view, params());
    }

    void show() {
        if (view != null || !Settings.canDrawOverlays(context)) return;
        view = new View(context);
        view.setBackgroundColor(BlackActivity.BACKDROP);
        try {
            windows.addView(view, params());
        } catch (RuntimeException e) {
            Log.w(AlertService.TAG, "patch", e);
            view = null;
        }
    }

    void hide() {
        if (view == null) return;
        windows.removeView(view);
        view = null;
    }

    /** Follows the bubble when it was found somewhere else. */
    void follow(int l, int t, int r, int b) {
        int[] size = screen(context);
        int[] box = {l, t, r, b};
        int[] next = PatchArea.of(box, size[0], size[1]);
        SharedPreferences p = Hub.prefs(context);
        int[] now = PatchArea.clamp(new int[] {p.getInt("l", 0), p.getInt("t", 450), p.getInt("r", 490), p.getInt("b", 892)},
                size[0], size[1]);
        int extra = PatchArea.extra(box);
        if (PatchArea.near(now, next) && Math.abs(p.getInt("x", Reader.EXTRA_TO) - extra) < 4) return;
        p.edit().putInt("l", next[0]).putInt("t", next[1]).putInt("r", next[2]).putInt("b", next[3])
                .putInt("x", extra).apply();
        if (view != null) windows.updateViewLayout(view, params());
    }

    private WindowManager.LayoutParams params() {
        Rect r = rect(context);
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(r.width(), r.height(),
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                // Touchable on purpose: Android draws untouchable overlays at 80 % opacity.
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.OPAQUE);
        p.gravity = Gravity.TOP | Gravity.START;
        p.x = r.left;
        p.y = r.top;
        p.setFitInsetsTypes(0);
        p.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        p.setTitle("CardroidPatch");
        return p;
    }
}
