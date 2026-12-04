package vn.cardroid;

/** The power button read straight from its input device (#71). Pure, no android.*. */
final class PowerKey {
    /** The input device that carries KEY_POWER on the Galaxy M15. Found by name, never by event number. */
    static final String DEVICE_NAME = "mtk-pmic-keys";
    /** A press and the key events we inject after it (wake, back) are not touches for this long (ms). */
    static final long IGNORE_MS = 2_000;
    /** The key event may be stamped a little before we read its line. */
    static final long IGNORE_BEFORE_MS = 300;

    private PowerKey() {
    }

    /** What a press asks the panel to do. */
    enum Action { NONE, LIT, DARK }

    /** The path of the device named {@link #DEVICE_NAME} that lists KEY_POWER, from "getevent -lp"; else null. */
    static String device(String getEventLp) {
        if (getEventLp == null) return null;
        String path = null;
        boolean named = false;
        boolean power = false;
        for (String raw : (getEventLp + "\nadd device end: x").split("\n")) {
            String line = raw.trim();
            if (line.startsWith("add device")) {
                if (path != null && named && power) return path;
                int slash = line.indexOf('/');
                path = slash < 0 ? null : line.substring(slash).trim();
                named = false;
                power = false;
            } else if (line.startsWith("name:")) {
                named = line.equals("name:     \"" + DEVICE_NAME + "\"")
                        || line.replaceAll("\\s+", " ").equals("name: \"" + DEVICE_NAME + "\"");
            } else if (line.contains("KEY_POWER")) {
                power = true;
            }
        }
        return null;
    }

    /** True only for the key-down of KEY_POWER ("getevent -l": EV_KEY KEY_POWER DOWN). UP and repeats do not count. */
    static boolean down(String line) {
        if (line == null) return false;
        String[] part = line.trim().split("\\s+");
        int n = part.length;
        return n >= 3 && part[n - 3].equals("EV_KEY") && part[n - 2].equals("KEY_POWER") && part[n - 1].equals("DOWN");
    }

    /** NONE with the option or alerts off, or in a call; LIT when the car is gone; else the opposite of now. */
    static Action action(boolean screenoff, boolean live, boolean inCall, boolean mayDark, boolean dark) {
        if (!screenoff || !live || inCall) return Action.NONE;
        if (!mayDark) return Action.LIT;
        return ScreenOff.afterPower(dark) == ScreenOff.After.DARK ? Action.DARK : Action.LIT;
    }

    /** Steps to take when the press made Android sleep: with a dark target the panel goes off before the wake. */
    static String[] wakeOrder(Action target) {
        if (target == Action.DARK) return new String[] {"off", "wake", "off"};
        return new String[] {"wake", "on"};
    }

    /** The injected power key that undoes Android Auto's own "phone screen off" mode (#86). */
    static final String POWER_KEY = "input keyevent KEYCODE_POWER";
    /** How long to look for Android Auto's blanking activity after a press, and how often (ms). */
    static final long CAR_POLL_MS = 1_000;
    static final long CAR_POLL_STEP_MS = 200;
    /** Bubble-lost recovery stays quiet this long after a press (ms). */
    static final long QUIET_MS = 15_000;

    /** The focus lines name Android Auto's virtual-device activity, the one that blanks the phone screen. */
    static boolean carBlanking(String focus) {
        return focus != null && focus.contains("com.google.android.projection.gearhead/")
                && focus.contains("CarVirtualDeviceActivity");
    }

    /** Sleeps without real time in tests. */
    interface Sleeper {
        void sleep(long ms);
    }

    /** Polls the focus until Android Auto's blanking activity shows, for at most totalMs. */
    static boolean awaitCarBlanking(java.util.function.Supplier<String> focus, Sleeper sleeper, long totalMs, long stepMs) {
        long waited = 0;
        while (true) {
            if (carBlanking(focus.get())) return true;
            if (waited >= totalMs) return false;
            sleeper.sleep(stepMs);
            waited += stepMs;
        }
    }

    /**
     * Steps for a press on an awake phone. With Android Auto's blanking confirmed, one injected power key
     * undoes it; a dark target switches the panel off first so no flash shows. Otherwise nothing is injected.
     */
    static String[] pressSteps(boolean asleep, boolean carBlanking, Action target) {
        if (asleep) return wakeOrder(target);
        if (carBlanking) {
            if (target == Action.DARK) return new String[] {"off", "power", "off"};
            return new String[] {"power", "on"};
        }
        return new String[] {target == Action.DARK ? "off" : "on"};
    }

    /** True while a recent power press may have hidden the bubble. */
    static boolean recoveryQuiet(long nowUptime, long pressAt) {
        return pressAt > 0 && nowUptime - pressAt < QUIET_MS;
    }

    static long ignoreUntil(long pressAt) {
        return pressAt + IGNORE_MS;
    }

    static long ignoreFrom(long pressAt) {
        return pressAt - IGNORE_BEFORE_MS;
    }

    /** User activity inside the press's window came from the key (or our injected keys), so it is no touch. */
    static boolean touchCounts(long touchAt, long darkAt, long ignoreFrom, long ignoreUntil) {
        if (touchAt <= darkAt) return false;
        return !(touchAt >= ignoreFrom && touchAt <= ignoreUntil);
    }
}
