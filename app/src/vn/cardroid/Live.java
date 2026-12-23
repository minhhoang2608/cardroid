package vn.cardroid;

import android.graphics.Bitmap;
import android.graphics.Rect;
import android.net.LocalServerSocket;
import android.os.Binder;
import android.os.Build;
import android.os.Bundle;
import android.os.IBinder;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipFile;

/**
 * Runs as the shell user (app_process). Idle until the app wants alerts (car connected or switched on by
 * hand); then opens Vietmap and the backdrop, reads the bubble four times a second and hands values to
 * the app. When the bubble or the backdrop disappears it brings them back by itself.
 */
public final class Live {
    private static final String PKG = "vn.cardroid";
    private static final long PERIOD_MS = 250;
    private static final long IDLE_MS = 3_000;
    /** The app's screen-off option as last answered, and a request to send the next exchange at once. */
    private static volatile boolean screenOn;
    private static volatile boolean resend;
    private static long lastWake;
    private static long wakeAt;
    private static final int STRIP = 40;
    /** The whole display, learned once: the bubble may sit anywhere on it while the backdrop is up. */
    private static Rect wide;

    private static Object activityManager;
    private static Object provider;
    private static Method providerCall;
    /** Who calls, from Android 12; null on Android 11, which takes the package name instead. */
    private static Object attribution;
    private static volatile boolean recovering;
    /** A power-press thread is switching the panel itself (#87). */
    private static volatile boolean pressing;
    private static long nextRecover;
    private static int attempts;
    private static long lastHeldLog;
    /** Power key (#71): presses counted by a reader thread; true while the key device is being read. */
    private static volatile boolean powerKeys;
    private static long liftSeen = ScreenOff.LIFT_UNSEEN;
    /** Double tap (#72): taps counted by a reader thread; true while the touchscreen is being read. */
    private static volatile boolean touchRead;
    private static volatile int doubleTaps;
    private static volatile long tapAt;
    private static volatile boolean tapReset;
    private static boolean tapWasDark;
    private static volatile int presses;
    private static volatile long pressAt;
    private static volatile long ignoreFrom;
    private static volatile long ignoreUntil;
    private static volatile ScreenOff.Trip trip = new ScreenOff.Trip();
    private static final Recovery.Locate locator = new Recovery.Locate();
    private static final Call.Back callBack = new Call.Back();

    private static void connect() throws Exception {
        if (activityManager == null) {
            IBinder binder = (IBinder) Class.forName("android.os.ServiceManager")
                    .getMethod("getService", String.class).invoke(null, "activity");
            activityManager = Class.forName("android.app.IActivityManager$Stub")
                    .getMethod("asInterface", IBinder.class).invoke(null, binder);
        }
        Method get = Class.forName("android.app.IActivityManager").getMethod("getContentProviderExternal",
                String.class, int.class, IBinder.class, String.class);
        Object holder = get.invoke(activityManager, PKG + ".data", 0, new Binder(), null);
        if (holder == null) throw new IllegalStateException("app not installed");
        provider = holder.getClass().getField("provider").get(holder);
        Class<?> contentProvider = Class.forName("android.content.IContentProvider");
        if (Build.VERSION.SDK_INT >= 31) {
            Class<?> source = Class.forName("android.content.AttributionSource$Builder");
            Object b = source.getConstructor(int.class).newInstance(2000);
            source.getMethod("setPackageName", String.class).invoke(b, "com.android.shell");
            attribution = source.getMethod("build").invoke(b);
            providerCall = contentProvider.getMethod("call", attribution.getClass(), String.class, String.class,
                    String.class, Bundle.class);
        } else {
            // Android 11: call(callingPkg, attributionTag, authority, method, arg, extras)
            attribution = null;
            providerCall = contentProvider.getMethod("call", String.class, String.class, String.class,
                    String.class, String.class, Bundle.class);
        }
    }

    private static final SlotLayer slot = new SlotLayer();

    /** One round with the app: our picture's state goes along, a new picture may come back. */
    private static Bundle exchange(Bundle data) {
        Rect r = slot.slot();
        if (r != null) {
            data.putInt("w", r.width());
            data.putInt("h", r.height());
            data.putFloat("density", slot.density());
        }
        data.putBoolean("drawn", slot.shown());
        data.putBoolean("dark", screenOn && Panel.dark());
        Bundle out = call(data);
        if (out == null || !out.getBoolean("answered")) return out;
        out.setClassLoader(Live.class.getClassLoader());
        slot.alive();
        slot.side(out.getBoolean("right"));
        slot.want(out.getBoolean("draw") && out.getInt("car") == 2);
        Bitmap art = out.getParcelable("art");
        if (art != null) slot.show(art);
        return out;
    }

    private static Bundle call(Bundle data) {
        try {
            if (provider == null) connect();
            if (attribution == null) {
                return (Bundle) providerCall.invoke(provider, "com.android.shell", null, PKG + ".data", "tick",
                        null, data);
            }
            return (Bundle) providerCall.invoke(provider, attribution, PKG + ".data", "tick", null, data);
        } catch (Throwable e) {
            Throwable cause = e.getCause() == null ? e : e.getCause();
            log("exchange " + cause);
            provider = null;
            return null;
        }
    }

    static void log(String s) {
        System.out.println(System.currentTimeMillis() / 1000 + " " + s);
        android.util.Log.i("CardroidReader", s);
    }

    static String sh(String command) {
        StringBuilder out = new StringBuilder();
        try {
            Process p = new ProcessBuilder("sh", "-c", command).redirectErrorStream(true).start();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                String line;
                while ((line = r.readLine()) != null) out.append(line).append('\n');
            }
            p.waitFor();
        } catch (Exception e) {
            log("sh " + e);
        }
        return out.toString();
    }

    private static boolean focused(String part) {
        return sh("dumpsys window | grep -E 'mCurrentFocus|mFocusedApp'").contains(part);
    }

    /** At the end of a drive: closes what was opened for it, unless the user is looking at Vietmap. */
    private static void closeApps(boolean close) {
        if (close && !focused("vn.vietmap.live")) {
            log("close vietmap");
            sh("am force-stop vn.vietmap.live");
        }
    }

    private static boolean inCall() {
        return sh("dumpsys audio | grep -m1 -E 'mMode: *MODE_(IN_CALL|RINGTONE|IN_COMMUNICATION)'").length() > 0;
    }

    /** Wakes the phone and opens what is missing. Runs on its own thread so reading never stops. */
    private static void recover(String why, boolean vietmap, boolean userWaiting, boolean screenoff,
            boolean locate) {
        if (recovering) return;
        recovering = true;
        new Thread(() -> {
            try {
                if (!userWaiting && inCall()) {
                    log("in call, not touching the screen");
                    return;
                }
                log("recover " + why + " vietmap=" + vietmap + (locate ? " locate" : ""));
                boolean darkBefore = screenoff && Panel.dark();
                for (Recovery.Step step : Recovery.steps(screenoff, vietmap, locate)) {
                    long from = android.os.SystemClock.uptimeMillis();
                    sh(step.command);
                    userIdle.own(from, android.os.SystemClock.uptimeMillis());
                    if (locate && step.name.equals("black")) {
                        locator.begin(System.currentTimeMillis());
                        Thread.sleep(step.sleepMs);
                    } else if (step.sleepMs > 0) Thread.sleep(step.sleepMs);
                }
                userIdle.own(android.os.SystemClock.uptimeMillis(), android.os.SystemClock.uptimeMillis());
                if (why.equals("start") && !locate) startAgain(screenoff);
                if (ScreenOff.afterRecover(screenoff, darkBefore, trip.mayDark()) == ScreenOff.After.DARK && Panel.off()) {
                    resend = true;
                    log("panel off (after recovery)");
                }
            } catch (InterruptedException e) {
                log("interrupted");
            } finally {
                recovering = false;
            }
        }).start();
    }

    /** When a bubble was last read, in uptime. */
    private static volatile long okAt;

    /** At the start of a drive: opens Vietmap again, for longer, while it has not shown its bubble. Part of recover(). */
    private static void startAgain(boolean screenoff) throws InterruptedException {
        long leftFront = android.os.SystemClock.uptimeMillis() - 2_000;
        for (long frontMs : Recovery.AGAIN_MS) {
            long until = android.os.SystemClock.uptimeMillis() + Recovery.BUBBLE_WAIT_MS;
            while (okAt < leftFront && android.os.SystemClock.uptimeMillis() < until) Thread.sleep(100);
            if (okAt >= leftFront) return;
            String home = Front.home(sh("cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME"));
            String front = Front.top(sh("dumpsys activity activities"));
            boolean touched = userIdle.isUser(Panel.lastUserActivity());
            if (!Recovery.mayStartAgain(okAt >= leftFront, front, home, touched) || inCall()) {
                log("start: no bubble, left alone, front=" + front + " touched=" + touched);
                return;
            }
            log("start: no bubble, vietmap again for " + frontMs + " ms");
            for (Recovery.Step step : Recovery.again(screenoff, frontMs)) {
                if (!step.name.equals("vietmap")) {
                    // The user took over while Vietmap was in front: do not take the screen away.
                    if (userIdle.isUser(Panel.lastUserActivity()) || inCall()) return;
                    leftFront = android.os.SystemClock.uptimeMillis();
                }
                long from = android.os.SystemClock.uptimeMillis();
                sh(step.command);
                userIdle.own(from, android.os.SystemClock.uptimeMillis());
                Thread.sleep(step.sleepMs);
            }
        }
    }

    /** Reads KEY_POWER from its input device on a daemon thread. Not found or unreadable: logs once, old path stays. */
    private static void startPowerKeys() {
        Thread t = new Thread(() -> {
            boolean logged = false;
            long wait = 2_000;
            while (true) {
                Process p = null;
                try {
                    String dev = PowerKey.device(sh("getevent -lp 2>/dev/null"));
                    if (dev == null) {
                        if (!logged) log("power key unavailable: no " + PowerKey.DEVICE_NAME);
                        logged = true;
                        powerKeys = false;
                        return;
                    }
                    p = new ProcessBuilder("getevent", "-l", dev).redirectErrorStream(true).start();
                    log("power key " + dev);
                    powerKeys = true;
                    try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                        String line;
                        while ((line = r.readLine()) != null) {
                            if (PowerKey.down(line)) {
                                pressAt = android.os.SystemClock.uptimeMillis();
                                ignoreFrom = PowerKey.ignoreFrom(pressAt);
                                ignoreUntil = PowerKey.ignoreUntil(pressAt);
                                presses++;
                            }
                        }
                    }
                    wait = 2_000;
                } catch (Throwable e) {
                    if (!logged) log("power key unavailable: " + e);
                    logged = true;
                } finally {
                    if (p != null) p.destroy();
                }
                // The process ended: the old path takes over until it is read again.
                powerKeys = false;
                try {
                    Thread.sleep(wait);
                } catch (InterruptedException e) {
                    return;
                }
                wait = Math.min(60_000, wait * 2);
            }
        }, "power-keys");
        t.setDaemon(true);
        t.start();
    }

    /** Reads the touchscreen on a daemon thread and counts double taps. Not found: logs once, old path stays. */
    private static void startTouches() {
        Thread t = new Thread(() -> {
            boolean logged = false;
            long wait = 2_000;
            while (true) {
                Process p = null;
                try {
                    Tap.Device dev = Tap.device(sh("getevent -lp 2>/dev/null"));
                    if (dev == null) {
                        if (!logged) log("touch unavailable: no touchscreen");
                        logged = true;
                        touchRead = false;
                        return;
                    }
                    Rect screen = wide();
                    Tap.Gesture gesture = new Tap.Gesture(dev.maxX, dev.maxY, screen.width(), screen.height());
                    p = new ProcessBuilder("getevent", "-lt", dev.path).redirectErrorStream(true).start();
                    log("touch " + dev.path);
                    touchRead = true;
                    try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                        String line;
                        while ((line = r.readLine()) != null) {
                            if (tapReset) {
                                tapReset = false;
                                gesture.reset();
                            }
                            if (gesture.feed(line)) {
                                tapAt = android.os.SystemClock.uptimeMillis();
                                doubleTaps++;
                            }
                        }
                    }
                    wait = 2_000;
                } catch (Throwable e) {
                    if (!logged) log("touch unavailable: " + e);
                    logged = true;
                } finally {
                    if (p != null) p.destroy();
                }
                touchRead = false;
                try {
                    Thread.sleep(wait);
                } catch (InterruptedException e) {
                    return;
                }
                wait = Math.min(60_000, wait * 2);
            }
        }, "touches");
        t.setDaemon(true);
        t.start();
    }

    /** One power press: wake if Android slept, leave Android Auto's screen, then dark or lit as asked. */
    /** Stores the app's lift count; true when it moved since the last answer (#78). */
    private static boolean liftSeen(Bundle order) {
        long now = order.getLong("lift");
        boolean triggered = ScreenOff.liftTriggered(liftSeen, now);
        liftSeen = now;
        return triggered;
    }

    private static void powerPressed(PowerKey.Action target, IdleTimer idle) {
        if (recovering) return;
        recovering = true;
        pressing = true;
        new Thread(() -> {
            try {
                Thread.sleep(300);
                if (inCall()) {
                    log("in call, not touching the screen");
                    return;
                }
                log("power press -> " + target);
                boolean asleep = Panel.interactive() == 0;
                if (asleep) {
                    for (String step : PowerKey.wakeOrder(target)) {
                        if (step.equals("off")) {
                            if (Panel.off()) resend = true;
                        } else if (step.equals("wake")) {
                            for (Recovery.Step w : Recovery.wakeSteps()) {
                                sh(w.command);
                                if (w.sleepMs > 0) Thread.sleep(w.sleepMs);
                            }
                            Panel.slept();
                        } else {
                            Panel.on();
                            idle.start(android.os.SystemClock.uptimeMillis());
                        }
                    }
                } else {
                    boolean blanking = PowerKey.awaitCarBlanking(
                            () -> sh("dumpsys window | grep -E 'mCurrentFocus|mFocusedApp'"),
                            ms -> {
                                try {
                                    Thread.sleep(ms);
                                } catch (InterruptedException e) {
                                    Thread.currentThread().interrupt();
                                }
                            }, PowerKey.CAR_POLL_MS, PowerKey.CAR_POLL_STEP_MS);
                    for (String step : PowerKey.pressSteps(false, blanking, target)) {
                        if (step.equals("power")) {
                            log("undo android auto blanking");
                            sh(PowerKey.POWER_KEY);
                            Thread.sleep(300);
                        } else if (step.equals("off")) {
                            if (Panel.off()) resend = true;
                        } else {
                            Panel.on();
                            idle.start(android.os.SystemClock.uptimeMillis());
                        }
                    }
                }
                // Our own key events happened after the press: they are not touches either.
                long doneAt = android.os.SystemClock.uptimeMillis();
                pressAt = doneAt;
                ignoreFrom = PowerKey.ignoreFrom(doneAt);
                ignoreUntil = PowerKey.ignoreUntil(doneAt);
                tapReset = true;
            } catch (InterruptedException e) {
                log("interrupted");
            } finally {
                pressing = false;
                recovering = false;
            }
        }).start();
    }

    /** Power press in screen-off mode: wake only (the previous screen comes back), then dark or lit as asked. */
    private static void wakeAfterPower(ScreenOff.After after, IdleTimer idle) {
        if (recovering) return;
        recovering = true;
        pressing = true;
        new Thread(() -> {
            try {
                if (inCall()) {
                    log("in call, not touching the screen");
                    return;
                }
                log("power press, wake then " + after);
                for (Recovery.Step step : Recovery.wakeSteps()) {
                    sh(step.command);
                    if (step.sleepMs > 0) Thread.sleep(step.sleepMs);
                }
                Panel.slept();
                if (after == ScreenOff.After.DARK) {
                    if (Panel.off()) {
                        log("panel off");
                        resend = true;
                    }
                } else {
                    // Some ROMs do not reset the panel power mode on wake: light it once to be sure.
                    Panel.on();
                    idle.start(android.os.SystemClock.uptimeMillis());
                }
            } catch (InterruptedException e) {
                log("interrupted");
            } finally {
                pressing = false;
                recovering = false;
            }
        }).start();
    }

    /** True when the strip at the right edge is pure backdrop, so nothing covers the bubble. */
    private static boolean backdrop(int[] px, int w, int h, int from, int to) {
        for (int y = from; y < Math.min(h, to); y += 5) {
            for (int x = w - STRIP; x < w; x += 5) if (px[y * w + x] != BlackActivity.BACKDROP) return false;
        }
        return true;
    }

    /** Quick check before reading: the last rows and the first ones are backdrop, so only the middle is lit. */
    private static boolean signEdge(int[] px, int w, int h) {
        return backdrop(px, w, h, 0, 20) && backdrop(px, w, h, h - 10, h);
    }

    /** The capture region never goes beyond the display, even when the patch was saved by an older version. */
    private static Rect crop(Rect patch) {
        if (patch == null) return null;
        Rect d = wide();
        int[] c = PatchArea.clamp(new int[] {patch.left, patch.top, patch.right, patch.bottom}, d.width(), d.height());
        return new Rect(c[0], c[1], c[2], c[3]);
    }

    /** The whole display, from "wm size" (the override wins over the physical size); 1080x2340 when unreadable. */
    private static Rect wide() {
        if (wide == null) {
            int w = 1080;
            int h = 2340;
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("(\\d+)x(\\d+)").matcher(sh("wm size"));
            while (m.find()) {
                w = Integer.parseInt(m.group(1));
                h = Integer.parseInt(m.group(2));
            }
            wide = new Rect(0, 0, w, h);
        }
        return wide;
    }

    private static boolean column(int[] px, int w, int x, int from, int to) {
        for (int y = from; y < to; y += 3) if (px[y * w + x] != BlackActivity.BACKDROP) return false;
        return true;
    }

    private static final Diag.Tracker tracker = new Diag.Tracker();
    private static DiagLog.Entry pending;
    /** Uid capture (#75): the last box seen, how many looks in a row missed, and the CPU time of the looks. */
    private static int[] lastBox;
    private static int misses;
    private static final Search.Meter meter = new Search.Meter();
    private static long meterFrames;

    /** True until the app has answered the first tick after a start, so it clears its diagnostics list. */
    private static boolean freshStart;
    private static boolean lastEdge;
    private static Reader.Result last;
    private static String lastState;
    /** The reader found a bubble in this frame, also one that was rejected (#93). */
    private static boolean lastShown;
    /** Waits for a quiet user before recovery takes the screen (#93). */
    private static final Recovery.UserIdle userIdle = new Recovery.UserIdle();

    /** Reads one area; sets lastState and, when a bubble was found, last. */
    private static void look(Reader reader, Rect area) throws Exception {
        look(reader, area, false);
    }

    /** The wide look cannot demand a clear strip at the screen edge (status bar, buttons): it checks around the box. */
    private static void look(Reader reader, Rect area, boolean everywhere) throws Exception {
        last = null;
        lastEdge = false;
        lastState = "none";
        Bitmap shot = Screen.shot(area);
        if (shot == null) return;
        int w = shot.getWidth();
        int h = shot.getHeight();
        int[] px = new int[w * h];
        shot.getPixels(px, 0, w, 0, 0, w, h);
        shot.recycle();
        boolean clear = !everywhere && backdrop(px, w, h, 0, h);
        Reader.Result r = clear || everywhere || signEdge(px, w, h) ? reader.read(px, w, h) : null;
        if (r != null && r.found) lastShown = true;
        if (everywhere && r != null) clear = !r.found || Search.around(px, w, h, r.box, BlackActivity.BACKDROP);
        if (!everywhere && r != null && !clear && r.found) {
            // The left edge of a sign beside the bubble: everything else in the strip must be backdrop.
            int from = r.box[1];
            int to = Math.min(h, r.box[3] + 12);
            clear = w - r.box[2] < 100 && backdrop(px, w, h, 0, from) && backdrop(px, w, h, to, h)
                    && column(px, w, r.box[2] + 8, from, to);
            lastEdge = clear;
        }
        if (r == null || !clear) {
            lastState = "nobackdrop";
            return;
        }
        if (!r.found) {
            lastState = "nobubble";
            return;
        }
        lastState = "ok";
        r.box = new int[] {area.left + r.box[0], area.top + r.box[1], area.left + r.box[2], area.top + r.box[3]};
        last = r;
    }

    /** Uid capture: a crop around the last box; when it misses, the whole screen in the same frame. */
    private static void searchUid(Reader reader) throws Exception {
        Rect d = wide();
        int[] region = Search.region(lastBox, misses, d.width(), d.height());
        boolean fullLook = Search.full(region, d.width(), d.height());
        lookUid(reader, region, fullLook);
        if (lastState.equals(Search.OK)) {
            lastBox = last.box;
            misses = 0;
            return;
        }
        if (!fullLook) {
            lookUid(reader, new int[] {0, 0, d.width(), d.height()}, true);
            if (lastState.equals(Search.OK)) {
                lastBox = last.box;
                misses = 0;
                return;
            }
        }
        misses++;
    }

    private static void lookUid(Reader reader, int[] region, boolean fullLook) throws Exception {
        long cpu = android.os.Debug.threadCpuTimeNanos();
        last = null;
        lastEdge = false;
        lastState = "none";
        Rect area = new Rect(region[0], region[1], region[2], region[3]);
        Bitmap shot = Screen.shot(area);
        if (shot != null) {
            int w = shot.getWidth();
            int h = shot.getHeight();
            int[] px = new int[w * h];
            shot.getPixels(px, 0, w, 0, 0, w, h);
            shot.recycle();
            Search.Judged j = Search.judge(reader, px, w, h, BlackActivity.BACKDROP);
            lastState = j.state;
            if (j.shown) lastShown = true;
            if (j.result != null) {
                Reader.Result r = j.result;
                r.box = new int[] {area.left + r.box[0], area.top + r.box[1], area.left + r.box[2],
                        area.top + r.box[3]};
                last = r;
            }
        }
        meter.add(fullLook, android.os.Debug.threadCpuTimeNanos() - cpu);
        if (++meterFrames % 240 == 0) log(meter.line());
    }

    /** From adb: CLASSPATH=apk app_process / vn.cardroid.Live apk */
    public static void main(String[] args) throws Exception {
        List<String> lines = new ArrayList<>();
        try (ZipFile zip = new ZipFile(args[0]);
                BufferedReader r = new BufferedReader(new InputStreamReader(
                        zip.getInputStream(zip.getEntry("assets/templates.txt"))))) {
            String line;
            while ((line = r.readLine()) != null) lines.add(line);
        }
        run(lines.toArray(new String[0]));
    }

    static void run(String[] templates) throws Exception {
        // Only one reader at a time, whether started by Shizuku or by adb.
        LocalServerSocket only = null;
        while (only == null) {
            try {
                only = new LocalServerSocket("cardroid_reader");
            } catch (IOException e) {
                Thread.sleep(5_000);
            }
        }
        Screen.init();
        startPowerKeys();
        startTouches();
        int seenPresses = presses;
        int seenTaps = doubleTaps;
        Reader reader = new Reader(templates);
        Rect patch = null;
        boolean overlay = false;
        boolean active = false;
        boolean opened = false;
        boolean interactive = true;
        boolean wasInteractive = true;
        boolean black = false;
        boolean locked = false;
        boolean screenoff = false;
        long nextModeCheck = 0;
        boolean awake = false;
        boolean boxKnown = true;
        int call = Call.IDLE;
        long nextIdleCheck = 0;
        long screenoffWakeAt = 0;
        ScreenOff.After screenoffAfter = ScreenOff.After.DARK;
        IdleTimer idle = new IdleTimer(IdleTimer.IDLE_MS);
        trip = new ScreenOff.Trip();
        long leftAt = 0;
        long badSince = 0;
        long frames = 0;
        long lastSent = 0;
        String lastKey = "";
        long shownAt = -10_000;
        long frontAt = 0;
        String front = null;
        String homePkg = null;
        boolean held = false;
        // A new reader has no reason for a dark panel: undo what a dead one left behind.
        if (ScreenOff.lightOnStart(Panel.interactive()) && Panel.on()) log("panel on (reader start)");
        while (true) {
            long t = System.nanoTime();
            long now = System.currentTimeMillis();
            if (!active) {
                Bundle order = exchange(new Bundle());
                if (order != null) liftSeen(order);
                if (order == null || !order.getBoolean("want")) {
                    if (order != null && opened && order.getInt("car") != 2) {
                        // Alerts were switched off by hand earlier; the car is gone now.
                        opened = false;
                        closeApps(order.getBoolean("close"));
                    }
                    // The test screen draws made-up values without reading anything.
                    Thread.sleep(order != null && order.getBoolean("draw") ? 500 : IDLE_MS);
                    continue;
                }
                active = true;
                opened = true;
                wasInteractive = true;
                locked = false;
                screenoff = order.getBoolean("screenoff");
                screenOn = screenoff;
                awake = order.getBoolean("awake");
                boxKnown = order.getBoolean("boxKnown");
                call = order.getInt("call");
                trip.reset();
                trip.next(screenoff, call, order.getInt("car") == 2, Panel.dark());
                if (screenoff) {
                    idle.start(android.os.SystemClock.uptimeMillis());
                    Panel.hold(awake);
                }
                leftAt = 0;
                attempts = 0;
                badSince = 0;
                nextRecover = 0;
                homePkg = null;
                front = null;
                held = false;
                userIdle.restart(android.os.SystemClock.uptimeMillis());
                callBack.reset();
                lastKey = "";
                tracker.reset();
                pending = null;
                freshStart = true;
                patch = order.getParcelable("patch");
                overlay = order.getBoolean("overlay");
                log("start, car=" + order.getInt("car"));
                sh("am start-foreground-service -n " + PKG + "/.AlertService -a live");
                // Vietmap must show its bubble again after our patch exists, so it ends up on top.
                // A reader that restarted mid-drive (the service is already running) goes through the gate instead.
                if (!order.getBoolean("running"))
                    recover("start", true, true, screenoff, Recovery.locate(screenoff, boxKnown, "ok", Screen.uidMode()));
            }
            String state = "none";
            Reader.Result r = null;
            lastShown = false;
            try {
                if (Screen.uidMode()) {
                    searchUid(reader);
                    state = lastState;
                    r = last;
                } else {
                    lastBox = null;
                    look(reader, crop(patch));
                    state = lastState;
                    r = last;
                }
                if (!Screen.uidMode() && r == null && Recovery.wide(black, locator.active(), frames)) {
                    // The bubble may have been moved: over the full backdrop it can be found anywhere.
                    look(reader, wide(), true);
                    if (last != null) {
                        state = lastState;
                        r = last;
                    }
                }
                frames++;
            } catch (Exception e) {
                log("read " + e);
            }
            if (state.equals("ok")) okAt = android.os.SystemClock.uptimeMillis();
            if (lastShown || state.equals("ok")) shownAt = android.os.SystemClock.uptimeMillis();
            if (state.equals("ok")) {
                held = false;
                badSince = 0;
                attempts = 0;
            } else if (badSince == 0) {
                badSince = now;
            }
            Bundle order = null;
            boolean asked = false;
            if (r != null) reader.dropQuestions(r);
            String key = state + held + lastEdge + Panel.dark() + (r == null ? "" : r);
            DiagLog.Entry entry = tracker.next(now, state, r);
            if (entry != null) pending = entry;
            if (!key.equals(lastKey) || now - lastSent >= 1_000 || pending != null || freshStart || resend) {
                resend = false;
                Bundle data = new Bundle();
                data.putString("state", (recovering || locator.active()) && !state.equals("ok") ? "recovering"
                        : held && !state.equals("ok") ? "held" : state);
                data.putLong("seen", now);
                data.putString("layers", Screen.mode());
                if (r != null) {
                    data.putIntArray("box", r.box);
                    data.putBoolean("red", r.red);
                    data.putString("limit", r.limit);
                    data.putString("speed", r.speed);
                    data.putString("sign", r.sign);
                    data.putString("signDistance", r.signDistance);
                    data.putString("camera", r.camera);
                    data.putString("cameraDistance", r.cameraDistance);
                    data.putBoolean("edge", lastEdge);
                    data.putIntArray("signPic", r.signPic);
                    data.putIntArray("cameraPic", r.cameraPic);
                    data.putStringArray("extraKinds", r.extraKinds.toArray(new String[0]));
                    for (int i = 0; i < r.extras.size(); i++) data.putIntArray("extra" + i, r.extras.get(i));
                }
                if (freshStart) data.putBoolean(Diag.START, true);
                if (pending != null) {
                    data.putLong(Diag.TIME, pending.timeMs);
                    data.putString(Diag.RESULT, pending.result);
                    data.putString(Diag.REASON, pending.reason);
                }
                order = exchange(data);
                // Kept until the app has answered, so an entry is not lost while it is busy.
                if (order != null && order.getBoolean("answered")) {
                    pending = null;
                    freshStart = false;
                }
                lastKey = key;
                lastSent = now;
            }
            if (order != null) {
                boolean lifted = liftSeen(order);
                asked = order.getBoolean("retry");
                patch = order.getParcelable("patch");
                overlay = order.getBoolean("overlay");
                interactive = order.getBoolean("interactive");
                black = order.getBoolean("black");
                locked = order.getBoolean("locked");
                boolean wasScreenoff = screenoff;
                screenoff = order.getBoolean("screenoff");
                screenOn = screenoff;
                awake = order.getBoolean("awake");
                boxKnown = order.getBoolean("boxKnown");
                call = order.getInt("call");
                if (screenoff && !wasScreenoff) idle.start(android.os.SystemClock.uptimeMillis());
                ScreenOff.Event ev = trip.next(screenoff, call, order.getInt("car") == 2, Panel.dark());
                if (screenoff && trip.mayDark()) Panel.hold(awake);
                else if (wasScreenoff && !screenoff) {
                    if (ScreenOff.lightNow(wasScreenoff, screenoff, true) && Panel.dark() && Panel.on())
                        log("panel on (option off)");
                    idle.stop();
                    Panel.release();
                    screenoffWakeAt = 0;
                }
                long upNow = android.os.SystemClock.uptimeMillis();
                if (ScreenOff.liftLights(screenoff, Panel.dark(), lifted) && Panel.on()) {
                    log("panel on (lift)");
                    idle.touched(upNow);
                }
                if (ev == ScreenOff.Event.CALL_LIGHT) {
                    if (Panel.on()) log("panel on (call)");
                } else if (ev == ScreenOff.Event.CALL_ENDED) {
                    idle.start(upNow);
                } else if (ev == ScreenOff.Event.CAR_GONE) {
                    if (Panel.dark()) Panel.on();
                    idle.stop();
                    Panel.release();
                    log("car gone, panel kept lit");
                } else if (ev == ScreenOff.Event.RECONNECT) {
                    idle.start(upNow);
                    Panel.hold(awake);
                    log("car back");
                    recover("reconnect", true, true, true, Recovery.locate(true, boxKnown, "ok", Screen.uidMode()));
                }
                if (order.getBoolean("want") && Recovery.blackChecks(screenoff)
                        && callBack.relaunch(order.getInt("call"), order.getInt("car") == 2, black, recovering)) {
                    // A call just ended and the dim screen is gone: bring it back without reopening Vietmap.
                    attempts = 0;
                    badSince = now;
                    nextRecover = now + 6_000;
                    recover("call ended", false, true, screenoff, false);
                }
                if (!order.getBoolean("want")) {
                    active = false;
                    boolean gone = order.getInt("car") != 2;
                    log("stop, car gone=" + gone);
                    // Not when the test screen has just replaced it with made-up numbers.
                    if (order.getBoolean("live")) sh("am stopservice -n " + PKG + "/.AlertService");
                    if (gone) {
                        opened = false;
                        if (black) sh("input keyevent KEYCODE_HOME");
                        closeApps(order.getBoolean("close"));
                        // Our own dim screen kept the phone awake; let it sleep now.
                        if (black) sh("input keyevent KEYCODE_SLEEP");
                    }
                    if (ScreenOff.lightNow(screenoff, false, false) && Panel.dark() && Panel.on())
                        log("panel on (stop)");
                    screenoff = false;
                    idle.stop();
                    Panel.release();
                    screenoffWakeAt = 0;
                    continue;
                }
                if (!order.getBoolean("running")) sh("am start-foreground-service -n " + PKG + "/.AlertService -a live");
            }
            if (locator.active()) {
                Recovery.Next go = locator.next(now, order != null && state.equals("ok") && r != null, black);
                if (go != Recovery.Next.NONE) {
                    // The box went out with this exchange (the app saves it); back to the home screen.
                    log(go == Recovery.Next.HOME_FOUND ? "located, home" : "locate failed, home");
                    Recovery.Step home = Recovery.homeStep();
                    sh(home.command);
                }
            }
            if (screenoff) {
                // Ask the power manager directly, so a power press is seen within one loop, not up to a second later.
                int now2 = Panel.interactive();
                if (now2 >= 0) interactive = now2 == 1;
            }
            if (presses != seenPresses) {
                seenPresses = presses;
                if (screenoff && !recovering) {
                    PowerKey.Action target = PowerKey.action(screenoff, order == null || order.getBoolean("want") || active,
                            false, trip.mayDark(), Panel.dark());
                    if (target != PowerKey.Action.NONE) powerPressed(target, idle);
                }
            }
            if (screenoff && Panel.dark() && now >= nextModeCheck) {
                nextModeCheck = now + ScreenOff.MODE_POLL_MS;
                int mode = Panel.powerMode();
                if (ScreenOff.litBySystem(true, mode, pressing, android.os.SystemClock.uptimeMillis(), Panel.darkAt())) {
                    Panel.lit();
                    log("panel lit by system");
                    idle.start(android.os.SystemClock.uptimeMillis());
                    tapReset = true;
                    resend = true;
                }
            }
            if (!powerKeys && screenoff && !interactive && wasInteractive && !recovering) {
                // Power press: Android did not know the panel was dark, so it went to sleep. Wake it again.
                long gap = now - lastWake;
                lastWake = now;
                ScreenOff.After after = trip.mayDark() ? ScreenOff.afterPower(Panel.dark()) : ScreenOff.After.LIT;
                screenoffWakeAt = now + (gap < 5_000 ? 5_000 : 700);
                screenoffAfter = after;
                pressAt = android.os.SystemClock.uptimeMillis();
                Panel.slept();
                log("power press, wake in " + (screenoffWakeAt - now) + " ms");
            }
            if (!powerKeys && screenoff && screenoffWakeAt > 0 && !interactive && now >= screenoffWakeAt) {
                screenoffWakeAt = 0;
                wakeAfterPower(screenoffAfter, idle);
            }
            if (interactive) screenoffWakeAt = 0;
            // Screen switched off (power button or timeout): come back at once on the dim screen.
            if (Recovery.blackChecks(screenoff) && !interactive && wasInteractive && !recovering) {
                // Pressed again within seconds: wait a little, so the phone never flickers on and off.
                long gap = now - lastWake;
                lastWake = now;
                badSince = now;
                nextRecover = now + (gap < 5_000 ? 5_000 : 700);
                log("screen off, again in " + (nextRecover - now) + " ms");
                wakeAt = nextRecover;
            }
            wasInteractive = interactive;
            if (screenoff && now >= nextIdleCheck) {
                nextIdleCheck = now + ScreenOff.pollMs(Panel.dark());
                long uptime = android.os.SystemClock.uptimeMillis();
                long touch = Panel.lastUserActivity();
                // A tap on the dark panel still reaches the focused app (nothing of ours covers it, the phone counts
                // as interactive), so lighting the panel late means the user sees the result of the tap.
                // A tap from before the dark must not count: the gesture starts afresh once it is dark.
                boolean darkNow = Panel.dark();
                if (ScreenOff.resetTaps(tapWasDark, darkNow)) tapReset = true;
                tapWasDark = darkNow;
                int taps = doubleTaps;
                boolean tapped = taps != seenTaps;
                seenTaps = taps;
                if (touchRead) {
                    if (ScreenOff.panelOn(screenoff, Panel.dark(), true, tapAt, touch, Panel.darkAt(), ignoreFrom, ignoreUntil)
                            && tapped && Panel.on()) {
                        log("panel on (double tap)");
                        idle.touched(tapAt);
                    }
                } else if (ScreenOff.panelOn(screenoff, Panel.dark(), touch, Panel.darkAt(), ignoreFrom, ignoreUntil) && Panel.on()) {
                    log("panel on (touch)");
                    idle.touched(touch);
                }
                // Unreadable: count as touched now, so the panel is never turned off blind.
                idle.touched(touch < 0 ? uptime : touch);
                if (ScreenOff.panelOff(screenoff, interactive, Panel.dark(), call != Call.IDLE, idle.due(uptime)) && trip.mayDark()
                        && Panel.off()) log("panel off");
            }
            if (Recovery.blackChecks(screenoff) && !interactive && wakeAt > 0 && now >= wakeAt) {
                wakeAt = 0;
                nextRecover = now + 6_000;
                recover("screen off", false, false, screenoff, false);
            }
            if (interactive) wakeAt = 0;
            // Left the dim screen without unlocking it: an accident, go back.
            if (Recovery.blackChecks(screenoff) && locked && !black && interactive && !recovering) {
                if (leftAt == 0) leftAt = now;
                if (now - leftAt > 1_000) {
                    leftAt = now + 2_000;
                    recover("left while locked", false, false, screenoff, false);
                }
            } else {
                leftAt = 0;
            }
            // With the patch, another app on screen is fine, so a covered patch is only a passing thing
            // (notification shade, call screen). Without it the full backdrop has to come back.
            long patience = !state.equals("nobackdrop") ? 4_000 : overlay ? 15_000 : 8_000;
            if (PowerKey.recoveryQuiet(android.os.SystemClock.uptimeMillis(), pressAt) && !asked) badSince = now;
            boolean lostLong = interactive && badSince > 0 && now - badSince > patience;
            held = false;
            if (!asked && lostLong && !state.equals("ok")) {
                long up = android.os.SystemClock.uptimeMillis();
                if (up - frontAt >= 1_000) {
                    frontAt = up;
                    if (homePkg == null) homePkg = Front.home(sh("cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME"));
                    String f = Front.top(sh("dumpsys activity activities"));
                    if (Recovery.ours(f, homePkg) && !Recovery.ours(front, homePkg)) userIdle.restart(up);
                    front = f;
                    long touch = Panel.lastUserActivity();
                    if (touch >= 0) userIdle.touched(touch);
                }
                boolean may = Recovery.mayRecover(up - shownAt < 2_000, screenoff, Panel.dark(), interactive, front, homePkg,
                        userIdle.due(up));
                if (!may) {
                    held = true;
                    if (now - lastHeldLog >= 30_000) {
                        lastHeldLog = now;
                        log("recovery held, front=" + front);
                    }
                }
                lostLong = may;
            }
            if (asked || lostLong && now > nextRecover) {
                attempts++;
                nextRecover = now + Math.min(60_000, 10_000L * attempts);
                recover(asked ? "asked" : state + " #" + attempts,
                        asked || overlay || state.equals("nobubble"), asked, screenoff,
                        Recovery.locate(screenoff, boxKnown, state, Screen.uidMode()));
            }
            if (frames % 2400 == 1) log("frames=" + frames + " cpu ms="
                    + android.os.Process.getElapsedCpuTime() + " " + lastKey);
            Thread.sleep(Math.max(20, PERIOD_MS - (System.nanoTime() - t) / 1_000_000));
        }
    }
}
