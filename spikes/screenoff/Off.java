import android.os.IBinder;

import java.lang.reflect.Method;

/**
 * Spike: switch the phone's display panel off while Android still thinks the screen is on, so apps keep
 * drawing and screen capture keeps working. Runs as the shell user through app_process:
 * CLASSPATH=/data/local/tmp/off.dex app_process / Off off|on
 */
public final class Off {
    private static final int POWER_MODE_OFF = 0;
    private static final int POWER_MODE_NORMAL = 2;

    public static void main(String[] args) throws Exception {
        int mode = args.length > 0 && args[0].equals("on") ? POWER_MODE_NORMAL : POWER_MODE_OFF;
        Class<?> sc = Class.forName("android.view.SurfaceControl");
        Method set = sc.getMethod("setDisplayPowerMode", IBinder.class, int.class);
        for (IBinder token : tokens(sc)) {
            set.invoke(null, token, mode);
            System.out.println("display " + token + " -> " + (mode == POWER_MODE_OFF ? "off" : "on"));
        }
    }

    /** Tokens of the physical displays: SurfaceControl up to Android 13, DisplayControl from 14. */
    private static IBinder[] tokens(Class<?> sc) throws Exception {
        Class<?> owner;
        try {
            owner = sc;
            owner.getMethod("getPhysicalDisplayIds");
        } catch (NoSuchMethodException e) {
            owner = displayControl();
        }
        long[] ids = (long[]) owner.getMethod("getPhysicalDisplayIds").invoke(null);
        Method token = owner.getMethod("getPhysicalDisplayToken", long.class);
        IBinder[] out = new IBinder[ids.length];
        for (int i = 0; i < ids.length; i++) {
            out[i] = (IBinder) token.invoke(null, ids[i]);
            System.out.println("physical display " + ids[i]);
        }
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
}
