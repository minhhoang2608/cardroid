package vn.cardroid;

import java.util.ArrayList;
import java.util.List;

/** What one recovery runs as shell steps, kept free of android.* so it runs in tests/run.sh. */
final class Recovery {
    static final String VIETMAP = "vn.vietmap.live/.MainActivity";
    static final String BLACK = "vn.cardroid/.BlackActivity";

    /** One shell command and how long to wait after it. */
    static final class Step {
        final String name;
        final String command;
        final long sleepMs;

        Step(String name, String command, long sleepMs) {
            this.name = name;
            this.command = command;
            this.sleepMs = sleepMs;
        }
    }

    private Recovery() {
    }

    /** Ordered steps: wake, Vietmap when asked, then our dim screen, or the home screen in screen-off mode. */
    static List<Step> steps(boolean screenoff, boolean vietmap) {
        List<Step> list = new ArrayList<>();
        list.add(new Step("wake", "input keyevent KEYCODE_WAKEUP; wm dismiss-keyguard", 0));
        if (vietmap) list.add(new Step("vietmap", "am start -n " + VIETMAP, 4_000));
        if (screenoff) list.add(new Step("home", "input keyevent KEYCODE_HOME", 2_000));
        else list.add(new Step("black", "am start -n " + BLACK, 2_000));
        return list;
    }

    /** After a power press in screen-off mode: only wake the phone, so the previous screen comes back (no Vietmap, no HOME). */
    static List<Step> wakeSteps() {
        List<Step> list = new ArrayList<>();
        list.add(new Step("wake", "input keyevent KEYCODE_WAKEUP; wm dismiss-keyguard", 0));
        return list;
    }

    /** Whether the checks that only make sense with our dim screen run (screen off, call ended, left while locked). */
    static boolean blackChecks(boolean screenoff) {
        return !screenoff;
    }
}
