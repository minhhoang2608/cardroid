package vn.cardroid;

import android.content.Context;
import android.graphics.PixelFormat;
import android.provider.Settings;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;

/**
 * Invisible full-screen window above the Vietmap bubble while the dim screen is locked, so neither the
 * bubble nor the buttons can be hit by accident. It must be added after the bubble.
 */
final class Guard {
    private final Context context;
    private final WindowManager windows;
    static final int OFF = 0;
    /** The dim screen is locked: touches go to {@link Lock}. */
    static final int LOCK = 1;
    /** The panel is dark: swallow every touch, the reader lights the panel (#66). */
    static final int DARK = 2;
    private View view;
    private int mode = OFF;

    Guard(Context context) {
        this.context = context;
        windows = context.getSystemService(WindowManager.class);
    }

    /** @param again the bubble was shown anew, so go on top of it once more */
    void set(int want, boolean again) {
        boolean on = want != OFF;
        if (view != null && (!on || again || want != mode)) {
            windows.removeView(view);
            view = null;
        }
        if (!on || view != null || !Settings.canDrawOverlays(context)) return;
        view = new View(context);
        mode = want;
        if (want == DARK) view.setOnTouchListener((v, e) -> true);
        else view.setOnTouchListener((v, e) -> Lock.touch(e));
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSPARENT);
        p.gravity = Gravity.TOP | Gravity.START;
        p.setFitInsetsTypes(0);
        p.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        p.setTitle("CardroidGuard");
        try {
            windows.addView(view, p);
        } catch (RuntimeException e) {
            Log.w(AlertService.TAG, "guard", e);
            view = null;
        }
    }
}
