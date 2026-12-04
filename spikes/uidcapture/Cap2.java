import android.graphics.Bitmap;
import android.os.IBinder;
import java.io.FileOutputStream;
import java.lang.reflect.Method;

/** Spike: IWindowManager.captureDisplay with CaptureArgs.setUid. CLASSPATH=cap2.dex app_process / Cap2 <uid|-1> <out.png> */
public final class Cap2 {
    public static void main(String[] a) throws Exception {
        String p = "android.window.ScreenCaptureInternal";
        IBinder binder = (IBinder) Class.forName("android.os.ServiceManager").getMethod("getService", String.class).invoke(null, "window");
        Object windows = Class.forName("android.view.IWindowManager$Stub").getMethod("asInterface", IBinder.class).invoke(null, binder);
        Class<?> builder = Class.forName(p + "$CaptureArgs$Builder");
        Object b = builder.getConstructor().newInstance();
        long uid = Long.parseLong(a[0]);
        for (Method m : builder.getMethods()) if (m.getName().startsWith("set")) System.out.println("setter " + m);
        if (uid >= 0) {
            for (Method m : builder.getMethods())
                if (m.getName().equals("setUid")) { m.invoke(b, uid); System.out.println("uid set " + uid); }
        }
        Object sync = Class.forName(p).getMethod("createSyncCaptureListener").invoke(null);
        Class.forName("android.view.IWindowManager").getMethod("captureDisplay", int.class, Class.forName(p + "$CaptureArgs"),
                Class.forName(p + "$ScreenCaptureListener")).invoke(windows, 0, builder.getMethod("build").invoke(b), sync);
        Method get = sync.getClass().getMethod("getBuffer");
        get.setAccessible(true);
        Object buffer = get.invoke(sync);
        System.out.println("buffer " + buffer);
        Bitmap hw = (Bitmap) buffer.getClass().getMethod("asBitmap").invoke(buffer);
        Bitmap bm = hw.copy(Bitmap.Config.ARGB_8888, false);
        try (FileOutputStream out = new FileOutputStream(a[1])) { bm.compress(Bitmap.CompressFormat.PNG, 100, out); }
        System.out.println("saved " + bm.getWidth() + "x" + bm.getHeight());
    }
}
