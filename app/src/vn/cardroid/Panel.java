package vn.cardroid;

import android.os.Binder;
import android.os.IBinder;
import android.os.SystemClock;
import java.lang.reflect.Method;

/**
 * Shell side: the display panel and the wake lock for screen-off mode. The panel goes dark with
 * SurfaceControl.setDisplayPowerMode while Android still thinks the screen is on, so Vietmap keeps drawing
 * and capture keeps working. Every path is by reflection and fails safe: a false return, never a throw,
 * and the panel stays as it was.
 */
final class Panel {
    private static final int POWER_MODE_OFF = 0;
    private static final int POWER_MODE_NORMAL = 2;
    /** PowerManager.SCREEN_BRIGHT_WAKE_LOCK (the old, deprecated flag still works for the shell user). */
    private static final int SCREEN_BRIGHT_WAKE_LOCK = 0x0000000a;

    private static volatile boolean dark;
    private static long[] lastIds = new long[0];
    private static boolean modeFailed;
    private static IBinder lockToken;
    private static Object power;
    private static boolean activityFailed;
    private static long darkAt;

    private Panel() {
    }

    static boolean dark() {
        return dark;
    }

    /** Uptime (ms) when the panel went dark. */
    static long darkAt() {
        return darkAt;
    }

    /** The phone went to sleep and woke again: Android lights the panel by itself, so it is no longer dark. */
    static synchronized void slept() {
        dark = false;
    }

    /** 1 interactive, 0 not, -1 unknown (the caller falls back to the app's value). Never throws. */
    static int interactive() {
        try {
            return (Boolean) power().getClass().getMethod("isInteractive").invoke(power()) ? 1 : 0;
        } catch (Throwable e) {
            return -1;
        }
    }

    static boolean off() {
        return set(POWER_MODE_OFF);
    }

    static boolean on() {
        return set(POWER_MODE_NORMAL);
    }

    /** The system lit the panel on its own: forget that it was dark, without touching SurfaceControl (#87). */
    static synchronized void lit() {
        dark = false;
    }

    /** 1 if a switched-off physical display is On, 0 if all are Off, -1 unknown. Never throws. */
    static int powerMode() {
        try {
            int m = ScreenOff.powerMode(Live.sh("dumpsys SurfaceFlinger --displays"), lastIds);
            if (m < 0 && !modeFailed) {
                modeFailed = true;
                Live.log("panel power mode unreadable");
            }
            return m;
        } catch (Throwable e) {
            return -1;
        }
    }

    private static synchronized boolean set(int mode) {
        try {
            Class<?> sc = Class.forName("android.view.SurfaceControl");
            Method set = sc.getMethod("setDisplayPowerMode", IBinder.class, int.class);
            IBinder[] tokens = tokens(sc);
            if (tokens.length == 0) return false;
            for (IBinder token : tokens) set.invoke(null, token, mode);
            dark = mode == POWER_MODE_OFF;
            if (dark) darkAt = SystemClock.uptimeMillis();
            return true;
        } catch (Throwable e) {
            Live.log("panel " + (mode == POWER_MODE_OFF ? "off" : "on") + " failed: " + e);
            return false;
        }
    }

    /** Tokens of the physical displays: SurfaceControl on Android 11-13, DisplayControl from 14. */
    private static IBinder[] tokens(Class<?> sc) throws Exception {
        Class<?> owner = sc;
        try {
            sc.getMethod("getPhysicalDisplayIds");
        } catch (NoSuchMethodException e) {
            owner = displayControl();
        }
        long[] ids = (long[]) owner.getMethod("getPhysicalDisplayIds").invoke(null);
        Method token = owner.getMethod("getPhysicalDisplayToken", long.class);
        lastIds = ids;
        IBinder[] out = new IBinder[ids.length];
        for (int i = 0; i < ids.length; i++) out[i] = (IBinder) token.invoke(null, ids[i]);
        return out;
    }

    private static Class<?> displayControl() throws Exception {
        Method create = Class.forName("com.android.internal.os.ClassLoaderFactory").getDeclaredMethod(
                "createClassLoader", String.class, String.class, String.class, ClassLoader.class, int.class,
                boolean.class, String.class);
        ClassLoader loader = (ClassLoader) create.invoke(null, "/system/framework/services.jar", null, null,
                ClassLoader.getSystemClassLoader(), 0, true, null);
        Class<?> dc = loader.loadClass("com.android.server.display.DisplayControl");
        Method load = Runtime.class.getDeclaredMethod("loadLibrary0", Class.class, String.class);
        load.setAccessible(true);
        load.invoke(Runtime.getRuntime(), dc, "android_servers");
        return dc;
    }

    private static Object power() throws Exception {
        if (power == null) {
            IBinder binder = (IBinder) Class.forName("android.os.ServiceManager")
                    .getMethod("getService", String.class).invoke(null, "power");
            power = Class.forName("android.os.IPowerManager$Stub").getMethod("asInterface", IBinder.class)
                    .invoke(null, binder);
        }
        return power;
    }

    /** Keeps the phone awake (true) or lets it sleep (false). Held by the reader, so it ends when the reader dies. */
    static void hold(boolean awake) {
        if (!awake) {
            release();
            return;
        }
        if (lockToken != null) return;
        try {
            Object pm = power();
            Method acquire = null;
            for (Method m : pm.getClass().getMethods()) {
                if (m.getName().equals("acquireWakeLock")) acquire = m;
            }
            if (acquire == null) throw new NoSuchMethodException("acquireWakeLock");
            // Signature differs per Android version (flags, tag, package, work source, history tag, display, callback):
            // fill by type, in order.
            Class<?>[] types = acquire.getParameterTypes();
            Object[] args = new Object[types.length];
            IBinder token = new Binder();
            int strings = 0;
            boolean first = true;
            for (int i = 0; i < types.length; i++) {
                if (types[i] == IBinder.class) {
                    args[i] = token;
                } else if (types[i] == int.class) {
                    args[i] = first ? SCREEN_BRIGHT_WAKE_LOCK : 0;
                    first = false;
                } else if (types[i] == String.class) {
                    args[i] = strings == 0 ? "Cardroid:reader" : strings == 1 ? "com.android.shell" : null;
                    strings++;
                }
            }
            acquire.invoke(pm, args);
            lockToken = token;
            Live.log("wake lock held");
        } catch (Throwable e) {
            Live.log("wake lock failed: " + e);
        }
    }

    static void release() {
        if (lockToken == null) return;
        IBinder token = lockToken;
        lockToken = null;
        try {
            Object pm = power();
            for (Method m : pm.getClass().getMethods()) {
                if (!m.getName().equals("releaseWakeLock")) continue;
                Class<?>[] types = m.getParameterTypes();
                Object[] args = new Object[types.length];
                for (int i = 0; i < types.length; i++) {
                    if (types[i] == IBinder.class) args[i] = token;
                    else if (types[i] == int.class) args[i] = 0;
                }
                m.invoke(pm, args);
                Live.log("wake lock released");
                return;
            }
        } catch (Throwable e) {
            Live.log("wake lock release failed: " + e);
        }
    }

    /** Uptime (ms) of the last touch, or -1 when dumpsys can't be parsed (then the panel is left on). */
    static long lastUserActivity() {
        String out = Live.sh("dumpsys power | grep -m1 mLastUserActivityTime");
        long t = IdleTimer.parseLastUserActivity(out);
        if (t < 0) {
            logFailureOnce();
            return -1;
        }
        return t > 0 && t <= SystemClock.uptimeMillis() + 1_000 ? t : -1;
    }

    private static void logFailureOnce() {
        if (activityFailed) return;
        activityFailed = true;
        Live.log("last user activity unreadable, panel stays on");
    }
}
