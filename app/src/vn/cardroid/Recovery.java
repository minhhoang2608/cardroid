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

    /** Ordered steps without locating: wake, Vietmap when asked, then our dim screen, or home in screen-off mode. */
    static List<Step> steps(boolean screenoff, boolean vietmap) {
        return steps(screenoff, vietmap, false);
    }

    /**
     * Ordered steps: wake, Vietmap when asked, then our dim screen; in screen-off mode the home screen, unless the
     * bubble has to be found first (locate), which needs the backdrop for a short while.
     */
    static List<Step> steps(boolean screenoff, boolean vietmap, boolean locate) {
        List<Step> list = new ArrayList<>();
        list.add(new Step("wake", "input keyevent KEYCODE_WAKEUP; wm dismiss-keyguard", 0));
        if (vietmap) list.add(new Step("vietmap", "am start -n " + VIETMAP, 4_000));
        if (!screenoff || locate) list.add(new Step("black", "am start -n " + BLACK, 2_000));
        else list.add(homeStep());
        return list;
    }

    /** Back to the home screen, after the bubble was found (or not) over the backdrop. */
    static Step homeStep() {
        return new Step("home", "input keyevent KEYCODE_HOME", 2_000);
    }

    /** Whether a screen-off recovery shows the backdrop: the box is unknown, or the bubble is not in it. */
    static boolean locate(boolean screenoff, boolean boxKnown, String state) {
        return screenoff && (!boxKnown || !"ok".equals(state));
    }

    /** In uid mode the bubble is found anywhere on the screen, so there is never a backdrop step to locate it. */
    static boolean locate(boolean screenoff, boolean boxKnown, String state, boolean uid) {
        return !uid && locate(screenoff, boxKnown, state);
    }

    /** The wide search runs only over the backdrop: while locating on every frame, otherwise one in four. */
    static boolean wide(boolean black, boolean locating, long frames) {
        return black && (locating || frames % 4 == 0);
    }

    /** How long the backdrop may stay up while looking for the bubble. */
    static final long LOCATE_MS = 6_000;

    /** What the locating step asks next. */
    enum Next { NONE, HOME_FOUND, HOME_TIMEOUT }

    /** Clock-driven state of one locating step. */
    static final class Locate {
        private long deadline;
        private boolean active;

        synchronized void begin(long now) {
            deadline = now + LOCATE_MS;
            active = true;
        }

        synchronized boolean active() {
            return active;
        }

        /** found: a frame over the backdrop read "ok". */
        synchronized Next next(long now, boolean found, boolean black) {
            if (!active) return Next.NONE;
            if (found && black) {
                active = false;
                return Next.HOME_FOUND;
            }
            if (now > deadline) {
                active = false;
                return Next.HOME_TIMEOUT;
            }
            return Next.NONE;
        }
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
