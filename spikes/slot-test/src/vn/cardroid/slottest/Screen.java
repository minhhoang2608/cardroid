package vn.cardroid.slottest;

import android.graphics.Bitmap;
import android.graphics.Rect;
import android.os.IBinder;
import java.lang.reflect.Method;

/** Screen capture for the shell user, Android 16. */
final class Screen {
    private static Object windows;
    private static Method capture;
    private static Method listener;
    private static Class<?> builder;

    private Screen() {
    }

    static void init() throws Exception {
        IBinder binder = (IBinder) Class.forName("android.os.ServiceManager")
                .getMethod("getService", String.class).invoke(null, "window");
        windows = Class.forName("android.view.IWindowManager$Stub")
                .getMethod("asInterface", IBinder.class).invoke(null, binder);
        String p = "android.window.ScreenCaptureInternal";
        builder = Class.forName(p + "$CaptureArgs$Builder");
        listener = Class.forName(p).getMethod("createSyncCaptureListener");
        capture = Class.forName("android.view.IWindowManager").getMethod("captureDisplay", int.class,
                Class.forName(p + "$CaptureArgs"), Class.forName(p + "$ScreenCaptureListener"));
    }

    static Bitmap shot(Rect area) throws Exception {
        Object b = builder.getConstructor().newInstance();
        builder.getMethod("setSourceCrop", Rect.class).invoke(b, area);
        Object sync = listener.invoke(null);
        capture.invoke(windows, 0, builder.getMethod("build").invoke(b), sync);
        Method get = sync.getClass().getMethod("getBuffer");
        get.setAccessible(true);
        Object buffer = get.invoke(sync);
        if (buffer == null) return null;
        Bitmap hardware = (Bitmap) buffer.getClass().getMethod("asBitmap").invoke(buffer);
        Bitmap copy = hardware.copy(Bitmap.Config.ARGB_8888, false);
        hardware.recycle();
        ((android.hardware.HardwareBuffer) buffer.getClass().getMethod("getHardwareBuffer")
                .invoke(buffer)).close();
        return copy;
    }
}
