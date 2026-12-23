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

    /**
     * How long Vietmap stays in front when the drive starts again without a bubble. Right after Android Auto connects,
     * Vietmap may still be loading when it is sent back after 4 s, and then it shows no bubble until it is opened again.
     */
    static final long[] AGAIN_MS = {6_000, 8_000};
    /** The bubble shows about 1.5 s after Vietmap leaves the front; the last step already waits 2 s. */
    static final long BUBBLE_WAIT_MS = 1_500;

    /** Vietmap once more for frontMs, then back to the same screen as steps(). */
    static List<Step> again(boolean screenoff, long frontMs) {
        List<Step> list = new ArrayList<>();
        list.add(new Step("vietmap", "am start -n " + VIETMAP, frontMs));
        list.add(screenoff ? homeStep() : new Step("black", "am start -n " + BLACK, 2_000));
        return list;
    }

    /**
     * Whether the start of a drive may open Vietmap once more: no bubble yet, and the phone is as we left it (our
     * screen in front, not touched since). Otherwise the user is using it, and mayRecover decides later.
     */
    static boolean mayStartAgain(boolean bubbleSeen, String front, String home, boolean touched) {
        return !bubbleSeen && !touched && ours(front, home);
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

    /** What the car slot says while recovery is held back for a user who is using the phone (#93). */
    static final String HELD_TITLE = "Mất tín hiệu";
    static final String HELD_BODY = "Nhìn biển báo trên đường";
    static final String OWN = "vn.cardroid";

    /**
     * Whether a lost bubble may be brought back now. Never while a bubble is shown; always when the panel is dark
     * with screen-off mode or the phone is not interactive; otherwise only from the home screen or our dim screen,
     * after the user was idle. An unreadable front app (null) holds recovery back.
     */
    static boolean mayRecover(boolean bubbleShown, boolean screenoff, boolean dark, boolean interactive,
            String front, String home, boolean idle) {
        if (bubbleShown) return false;
        if (screenoff && dark) return true;
        if (!interactive) return true;
        if (front == null) return false;
        return ours(front, home) && idle;
    }

    /** The front app is one recovery may take over: the home screen or our own dim screen. */
    static boolean ours(String front, String home) {
        return front != null && (front.equals(OWN) || (home != null && front.equals(home)));
    }

    /** How long the user must leave the phone alone before recovery may take over the screen (ms). */
    static final long USER_IDLE_MS = 15_000;

    /** The wait for a quiet user: restarted by a counted touch, by arriving somewhere recovery may run, and by our own actions. */
    static final class UserIdle {
        private long since;
        private long ownFrom = -1;
        private long ownTo = -1;

        void restart(long now) {
            since = now;
        }

        /** Our own action (key, am start) ran between from and to: touches inside it are not the user's. */
        void own(long from, long to) {
            ownFrom = from - PowerKey.IGNORE_BEFORE_MS;
            ownTo = to + PowerKey.IGNORE_MS;
            since = Math.max(since, to);
        }

        /** A touch at uptime touchAt (the last user activity). */
        void touched(long touchAt) {
            if (touchAt <= since) return;
            if (touchAt >= ownFrom && touchAt <= ownTo) return;
            since = touchAt;
        }

        /** The last user activity, at uptime touchAt, is not one of our own actions. Unreadable (negative) counts as the user. */
        boolean isUser(long touchAt) {
            return touchAt < 0 || touchAt > ownTo;
        }

        boolean due(long now) {
            return now - since >= USER_IDLE_MS;
        }
    }
}
