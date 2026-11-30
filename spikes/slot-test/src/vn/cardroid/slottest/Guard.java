package vn.cardroid.slottest;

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
    private View view;

    Guard(Context context) {
        this.context = context;
        windows = context.getSystemService(WindowManager.class);
    }

    /** @param again the bubble was shown anew, so go on top of it once more */
    void set(boolean on, boolean again) {
        if (view != null && (!on || again)) {
            windows.removeView(view);
            view = null;
        }
        if (!on || view != null || !Settings.canDrawOverlays(context)) return;
        view = new View(context);
        view.setOnTouchListener((v, e) -> Lock.touch(e));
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
