package vn.cardroid;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.view.Surface;
import android.view.SurfaceControl;
import java.lang.reflect.Method;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Runs as the shell user. Puts our picture over one card of Android Auto's "Dashboard" display, the row
 * with weather and music. The layer belongs to this process: when the process dies it is gone at once.
 */
final class SlotLayer {
    private static final long FIND_MS = 3_000;
    private static final long CHECK_MS = 8_000;
    /** Without a sign of life for this long nothing is shown rather than old numbers. */
    private static final long STALE_MS = 4_000;
    private static final Pattern SIZE = Pattern.compile("init=(\\d+)x(\\d+) (\\d+)dpi");

    private int display = -1;
    private int width;
    private int height;
    private int dpi;
    private boolean right;
    private SurfaceControl control;
    private Surface surface;
    private Bitmap picture;
    private boolean dirty;
    private volatile long alive;
    private volatile boolean wanted;

    SlotLayer() {
        Thread t = new Thread(this::watch, "slot");
        t.setDaemon(true);
        t.start();
    }

    /** The slot's size in pixels and density, or null while there is no dashboard. */
    synchronized Rect slot() {
        if (display < 0) return null;
        int gap = Math.round(12 * dpi / 160f);
        if (width < height) {
            int one = (height - gap) / 2;
            return right ? new Rect(0, height - one, width, height) : new Rect(0, 0, width, one);
        }
        int one = (width - gap) / 2;
        return right ? new Rect(width - one, 0, width, height) : new Rect(0, 0, one, height);
    }

    synchronized float density() {
        return dpi / 160f;
    }

    synchronized boolean shown() {
        return control != null;
    }

    synchronized void side(boolean r) {
        if (right == r) return;
        right = r;
        remove();
    }

    void want(boolean w) {
        wanted = w;
        if (!w) hide();
    }

    void alive() {
        alive = System.currentTimeMillis();
    }

    synchronized void show(Bitmap b) {
        picture = b;
        dirty = true;
        paint();
    }

    synchronized void hide() {
        picture = null;
        remove();
    }

    private void paint() {
        Rect r = slot();
        if (r == null || picture == null) return;
        try {
            if (control == null) {
                control = new SurfaceControl.Builder().setName("CardroidSlot")
                        .setBufferSize(r.width(), r.height()).setFormat(PixelFormat.TRANSLUCENT).build();
                SurfaceControl.Transaction t = new SurfaceControl.Transaction();
                Method stack = SurfaceControl.Transaction.class.getMethod("setLayerStack",
                        SurfaceControl.class, int.class);
                stack.invoke(t, control, display);
                // setPosition is public from Android 13 and hidden before, so it is looked up by name.
                SurfaceControl.Transaction.class.getMethod("setPosition", SurfaceControl.class, float.class,
                        float.class).invoke(t, control, (float) r.left, (float) r.top);
                t.setLayer(control, Integer.MAX_VALUE - 10).setVisibility(control, true).apply();
                surface = new Surface(control);
                dirty = true;
            }
            if (!dirty) return;
            if (picture.getWidth() != r.width() || picture.getHeight() != r.height()) return;
            Canvas c = surface.lockCanvas(null);
            c.drawColor(0, android.graphics.PorterDuff.Mode.CLEAR);
            c.drawBitmap(picture, 0, 0, null);
            surface.unlockCanvasAndPost(c);
            dirty = false;
        } catch (Exception e) {
            Live.log("slot " + e);
            remove();
        }
    }

    private void remove() {
        if (control == null) return;
        new SurfaceControl.Transaction().reparent(control, null).apply();
        surface.release();
        control.release();
        control = null;
        surface = null;
    }

    private void watch() {
        long next = 0;
        while (true) {
            try {
                Thread.sleep(500);
                long now = System.currentTimeMillis();
                if (!wanted) continue;
                if (now - alive > STALE_MS) {
                    synchronized (this) {
                        if (control != null) {
                            Live.log("slot hidden, no sign of life");
                            remove();
                            picture = null;
                        }
                    }
                }
                if (now >= next) {
                    find();
                    next = now + (display < 0 ? FIND_MS : CHECK_MS);
                }
            } catch (InterruptedException e) {
                return;
            } catch (RuntimeException e) {
                Live.log("slot watch " + e);
            }
        }
    }

    private void find() {
        String id = Live.sh("dumpsys window windows | grep -A1 ' Dashboard}:' | grep -oE 'mDisplayId=[0-9]+' | head -1")
                .replace("mDisplayId=", "").trim();
        int found = -1;
        int w = 0;
        int h = 0;
        int d = 0;
        if (!id.isEmpty()) {
            Matcher m = SIZE.matcher(Live.sh("dumpsys window displays | grep -A2 -E 'Display: mDisplayId=" + id
                    + "( |$)' | grep -m1 init="));
            if (m.find()) {
                found = Integer.parseInt(id);
                w = Integer.parseInt(m.group(1));
                h = Integer.parseInt(m.group(2));
                d = Integer.parseInt(m.group(3));
            }
        }
        synchronized (this) {
            if (found == display && w == width && h == height && d == dpi) {
                if (found >= 0 && control == null && picture != null) paint();
                return;
            }
            Live.log("dashboard " + found + " " + w + "x" + h + " " + d + "dpi");
            remove();
            picture = null;
            display = found;
            width = w;
            height = h;
            dpi = d;
        }
    }
}
