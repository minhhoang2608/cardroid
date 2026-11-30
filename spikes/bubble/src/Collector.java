import android.graphics.Bitmap;
import android.graphics.Rect;
import android.os.IBinder;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FileWriter;
import java.lang.reflect.Method;
import java.util.Arrays;

/** Runs as the shell user (app_process). Saves the bubble area once a second, only over BlackActivity. */
public final class Collector {
    static final int BACKDROP = 0xFF050A0F;
    static final Rect AREA = new Rect(0, 100, 700, 1500);
    static final long MAX_BYTES = 400L << 20;
    static final File DIR = new File("/data/local/tmp/cardroid");

    private static Object windows;
    private static Method capture;
    private static Method listener;
    private static Class<?> builder;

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

    /** The strip right of the bubble must be pure backdrop: a heads-up notification would cover it. */
    static boolean safe(int[] px, int w, int h) {
        for (int y = 0; y < h; y += 7) {
            for (int x = w - 100; x < w; x += 9) if (px[y * w + x] != BACKDROP) return false;
        }
        return true;
    }

    public static void main(String[] args) throws Exception {
        init();
        DIR.mkdirs();
        int w = AREA.width();
        int h = AREA.height();
        int[] px = new int[w * h];
        int last = 0;
        int saved = 0;
        int frames = 0;
        long bytes = 0;
        long captureMs = 0;
        long start = System.currentTimeMillis();
        FileWriter log = new FileWriter(new File(DIR, "log.txt"), true);
        while (bytes < MAX_BYTES) {
            long t = System.nanoTime();
            try {
                Bitmap shot = shot(AREA);
                captureMs += (System.nanoTime() - t) / 1_000_000;
                if (shot != null) {
                    shot.getPixels(px, 0, w, 0, 0, w, h);
                    if (safe(px, w, h)) {
                        frames++;
                        int hash = Arrays.hashCode(px);
                        if (hash != last) {
                            last = hash;
                            File f = new File(DIR, System.currentTimeMillis() + ".png");
                            try (FileOutputStream out = new FileOutputStream(f)) {
                                shot.compress(Bitmap.CompressFormat.PNG, 100, out);
                            }
                            saved++;
                            bytes += f.length();
                        }
                        if (frames % 10 == 1) {
                            new ProcessBuilder("am", "broadcast", "-a", "vn.cardroid.slottest.SAMPLES",
                                    "-p", "vn.cardroid.slottest", "--ei", "saved", "" + saved,
                                    "--ei", "kb", "" + (bytes >> 10))
                                    .redirectErrorStream(true)
                                    .redirectOutput(new File("/dev/null")).start();
                            log.write(System.currentTimeMillis() + " frames=" + frames + " saved=" + saved
                                    + " bytes=" + bytes + " captureMs=" + captureMs
                                    + " cpuMs=" + android.os.Process.getElapsedCpuTime()
                                    + " wallMs=" + (System.currentTimeMillis() - start) + "\n");
                            log.flush();
                        }
                    }
                    shot.recycle();
                }
            } catch (Exception e) {
                log.write(e + "\n");
                log.flush();
            }
            Thread.sleep(Math.max(100, 1000 - (System.nanoTime() - t) / 1_000_000));
        }
    }
}
