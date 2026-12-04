package vn.cardroid;

import android.graphics.Bitmap;
import android.graphics.Rect;
import android.os.IBinder;
import java.lang.reflect.Method;

/**
 * Screen capture for the shell user. Each Android version hides it somewhere else, so init() picks the first
 * path this phone has: Android 16, 14–15, 12–13, then 11. When none is there init() throws and the reader
 * reports no signal.
 */
final class Screen {
    /** IWindowManager.captureDisplay with ScreenCaptureInternal (16) or ScreenCapture (14–15). */
    private static final int WINDOW = 1;
    /** SurfaceControl.captureDisplay(DisplayCaptureArgs), Android 12–13. */
    private static final int ARGS = 2;
    /** SurfaceControl.screenshot(Rect, int, int, int), Android 11. */
    private static final int OLD = 3;

    private static int path;
    private static Object windows;
    private static Method capture;
    private static Method listener;
    private static Class<?> builder;
    private static IBinder token;
    /** Vietmap's uid, or -1 when the capture takes the whole screen. */
    private static int uid = -1;
    private static Method setUid;

    private Screen() {
    }

    static String mode() {
        return uidMode() ? Layers.UID : Layers.FULL;
    }

    static boolean uidMode() {
        return uid >= 0 && setUid != null;
    }

    static void init() throws Exception {
        initPath();
        uid = path == OLD ? -1 : vietmapUid();
        setUid = null;
        if (uid >= 0 && path != OLD) {
            try {
                setUid = builder.getMethod("setUid", long.class);
            } catch (ReflectiveOperationException e) {
                // this version cannot filter by uid
            }
        }
        Live.log("capture: path=" + path + " mode=" + mode() + (uidMode() ? " uid=" + uid : ""));
    }

    private static int vietmapUid() {
        try {
            Object pm = Class.forName("android.content.pm.IPackageManager$Stub").getMethod("asInterface",
                    IBinder.class).invoke(null, Class.forName("android.os.ServiceManager")
                    .getMethod("getService", String.class).invoke(null, "package"));
            Class<?> c = Class.forName("android.content.pm.IPackageManager");
            for (Object flags : new Object[] {0L, 0}) {
                try {
                    Class<?> t = flags instanceof Long ? long.class : int.class;
                    int u = (Integer) c.getMethod("getPackageUid", String.class, t, int.class).invoke(pm,
                            "vn.vietmap.live", flags, 0);
                    if (u >= 0) return u;
                } catch (ReflectiveOperationException e) {
                    // other signature
                }
            }
        } catch (Throwable e) {
            // fall back to the shell
        }
        return Layers.uid(Live.sh("cmd package list packages -U vn.vietmap.live"), "vn.vietmap.live");
    }

    private static void initPath() throws Exception {
        for (String p : new String[] {"android.window.ScreenCaptureInternal", "android.window.ScreenCapture"}) {
            try {
                initWindow(p);
                path = WINDOW;
                return;
            } catch (ReflectiveOperationException e) {
                // not this version
            }
        }
        try {
            Class<?> sc = Class.forName("android.view.SurfaceControl");
            builder = Class.forName("android.view.SurfaceControl$DisplayCaptureArgs$Builder");
            capture = sc.getMethod("captureDisplay", Class.forName("android.view.SurfaceControl$DisplayCaptureArgs"));
            token = (IBinder) sc.getMethod("getInternalDisplayToken").invoke(null);
            if (token == null) throw new IllegalStateException("no display token");
            path = ARGS;
            return;
        } catch (ReflectiveOperationException e) {
            // not this version
        }
        capture = Class.forName("android.view.SurfaceControl").getMethod("screenshot", Rect.class, int.class,
                int.class, int.class);
        path = OLD;
    }

    private static void initWindow(String p) throws Exception {
        IBinder binder = (IBinder) Class.forName("android.os.ServiceManager")
                .getMethod("getService", String.class).invoke(null, "window");
        windows = Class.forName("android.view.IWindowManager$Stub")
                .getMethod("asInterface", IBinder.class).invoke(null, binder);
        builder = Class.forName(p + "$CaptureArgs$Builder");
        listener = Class.forName(p).getMethod("createSyncCaptureListener");
        capture = Class.forName("android.view.IWindowManager").getMethod("captureDisplay", int.class,
                Class.forName(p + "$CaptureArgs"), Class.forName(p + "$ScreenCaptureListener"));
    }

    static Bitmap shot(Rect area) throws Exception {
        if (uidMode()) {
            try {
                Bitmap b = grab(area, true);
                if (b != null) {
                    int w = b.getWidth(), h = b.getHeight();
                    int[] px = new int[w * h];
                    b.getPixels(px, 0, w, 0, 0, w, h);
                    Layers.composite(px, BlackActivity.BACKDROP);
                    b.setPixels(px, 0, w, 0, 0, w, h);
                    return b;
                }
            } catch (Throwable e) {
                Live.log("capture: uid failed, full screen: " + e);
                setUid = null;
                return grab(area, false);
            }
            setUid = null;
            Live.log("capture: uid failed, full screen: no buffer");
        }
        return grab(area, false);
    }

    private static Bitmap grab(Rect area, boolean byUid) throws Exception {
        if (path == OLD) {
            Bitmap hardware = (Bitmap) capture.invoke(null, area, area.width(), area.height(), 0);
            if (hardware == null) return null;
            Bitmap copy = hardware.copy(Bitmap.Config.ARGB_8888, false);
            hardware.recycle();
            return copy;
        }
        Object buffer;
        if (path == ARGS) {
            Object b = builder.getConstructor(IBinder.class).newInstance(token);
            builder.getMethod("setSourceCrop", Rect.class).invoke(b, area);
            if (byUid) setUid.invoke(b, (long) uid);
            buffer = capture.invoke(null, builder.getMethod("build").invoke(b));
        } else {
            Object b = builder.getConstructor().newInstance();
            builder.getMethod("setSourceCrop", Rect.class).invoke(b, area);
            if (byUid) setUid.invoke(b, (long) uid);
            Object sync = listener.invoke(null);
            capture.invoke(windows, 0, builder.getMethod("build").invoke(b), sync);
            Method get = sync.getClass().getMethod("getBuffer");
            get.setAccessible(true);
            buffer = get.invoke(sync);
        }
        if (buffer == null) return null;
        Bitmap hardware = (Bitmap) buffer.getClass().getMethod("asBitmap").invoke(buffer);
        Bitmap copy = hardware.copy(Bitmap.Config.ARGB_8888, false);
        hardware.recycle();
        ((android.hardware.HardwareBuffer) buffer.getClass().getMethod("getHardwareBuffer")
                .invoke(buffer)).close();
        return copy;
    }
}
