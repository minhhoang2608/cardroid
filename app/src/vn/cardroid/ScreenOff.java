package vn.cardroid;

/** The "Tắt hẳn màn hình khi chạy" option and what it does to the touch lock. Pure, no android.*. */
final class ScreenOff {
    static final String KEY = "screenoff";
    /** On unless the driver switched it off (#61); it passed on the DHU in #39. */
    static final boolean DEFAULT = true;

    private ScreenOff() {
    }

    /** A saved value wins; with none saved the default applies. */
    static boolean value(boolean hasSaved, boolean saved) {
        return hasSaved ? saved : DEFAULT;
    }

    /** Title and body of the card when the black screen is missing (#97): no black screen is mentioned with the mode on. */
    static String[] noBackdrop(boolean screenOff) {
        if (screenOff) return new String[] {"Mất tín hiệu", "Nhìn biển báo trên đường"};
        return new String[] {"Tạm dừng", "Sắp tự mở lại màn hình đen"};
    }

    /** The lock row in settings is hidden while the screen is switched off. */
    static boolean lockRowShown(boolean screenoff) {
        return !screenoff;
    }

    /** With the screen off there is no black screen to lock. */
    static boolean locked(boolean lockPref, boolean open, boolean screenoff) {
        return lockPref && !open && !screenoff;
    }

    /** The panel goes dark only in screen-off mode, on an interactive phone, outside calls, after the idle time. */
    static boolean panelOff(boolean screenoff, boolean interactive, boolean dark, boolean inCall, boolean due) {
        return screenoff && interactive && !dark && !inCall && due;
    }

    /** Light the panel now: alerts stopped, or the option went from on to off while it was on (#47). */
    static boolean lightNow(boolean wasScreenoff, boolean screenoff, boolean want) {
        return !want || (wasScreenoff && !screenoff);
    }

    /** A freshly started reader lights the panel when Android says it is interactive (1); never when 0 or -1. */
    static boolean lightOnStart(int interactive) {
        return interactive == 1;
    }

    /** App side: restart the reader at once when it goes from alive to dead while alerts are on. */
    static boolean restartReader(boolean wasAlive, boolean alive, boolean live) {
        return live && wasAlive && !alive;
    }

    /** How long (ms) the reader's "dark" flag is trusted without a new exchange. */
    static final long GUARD_FRESH_MS = 3_000;

    /** Cover the dark panel so the first touch only lights it (#66). Missing or stale flag: no guard. */
    static boolean guardWanted(boolean screenoff, boolean live, boolean dark, long ageMs) {
        return screenoff && live && dark && ageMs >= 0 && ageMs <= GUARD_FRESH_MS;
    }

    /** How often (ms) the reader asks SurfaceFlinger for the panel power mode while it thinks the panel is dark (#87). */
    static final long MODE_POLL_MS = 1_000;
    /** After the reader switched the panel off, the reported mode may lag this long (ms). */
    static final long LIT_GRACE_MS = 1_000;

    /**
     * Power mode of the physical displays in "dumpsys SurfaceFlinger --displays": 1 if any of the given ids is On,
     * 0 if all are Off, -1 for anything else (never guess). With no ids, a single powerMode= is used.
     * Only lines in a physical display's own section count: any other section (Virtual Display ...) belongs to no id (#90).
     */
    static int powerMode(String dumpsys, long[] ids) {
        if (dumpsys == null || dumpsys.isEmpty()) return -1;
        java.util.List<String> words = new java.util.ArrayList<>();
        java.util.List<Long> owners = new java.util.ArrayList<>();
        long current = -1;
        for (String raw : dumpsys.split("\n")) {
            String line = raw.trim();
            boolean header = !line.isEmpty() && ((!Character.isWhitespace(raw.charAt(0)) && line.indexOf('=') < 0)
                    || line.startsWith("Virtual Display "));
            if (header && !line.startsWith("Display ")) current = -1;
            if (line.startsWith("Display ")) {
                int i = 8;
                while (i < line.length() && Character.isDigit(line.charAt(i))) i++;
                if (i > 8) {
                    try {
                        current = Long.parseLong(line.substring(8, i));
                    } catch (NumberFormatException e) {
                        current = -1;
                    }
                } else {
                    current = -1;
                }
            }
            int at = line.indexOf("powerMode=");
            if (at >= 0) {
                int from = at + 10;
                int to = from;
                while (to < line.length() && Character.isLetterOrDigit(line.charAt(to))) to++;
                words.add(line.substring(from, to));
                owners.add(current);
            }
        }
        if (words.isEmpty()) return -1;
        if (ids == null || ids.length == 0) return words.size() == 1 ? modeOf(words.get(0)) : -1;
        boolean anyOn = false;
        for (long id : ids) {
            int found = -1;
            for (int i = 0; i < words.size(); i++) {
                if (owners.get(i) == id) found = modeOf(words.get(i));
            }
            if (found < 0) return -1;
            if (found == 1) anyOn = true;
        }
        return anyOn ? 1 : 0;
    }

    private static int modeOf(String word) {
        if (word.equals("On")) return 1;
        if (word.equals("Off")) return 0;
        return -1;
    }

    /** The system lit the panel the reader switched off, and the reader did not just ask for that (#87). */
    static boolean litBySystem(boolean dark, int mode, boolean busy, long now, long darkAt) {
        return dark && mode == 1 && !busy && now - darkAt >= LIT_GRACE_MS;
    }

    /** What the panel does after a power-button press and the wake that follows. */
    enum After { LIT, DARK }

    /** The panel lights when a touch is later than the moment it went dark; never outside screen-off mode. */
    static boolean panelOn(boolean screenoff, boolean dark, long touchAt, long darkAt) {
        return screenoff && dark && touchAt > darkAt;
    }

    /** As above, but activity inside the power press's window is the key, not a touch (#71). */
    static boolean panelOn(boolean screenoff, boolean dark, long touchAt, long darkAt, long ignoreFrom, long ignoreUntil) {
        return screenoff && dark && PowerKey.touchCounts(touchAt, darkAt, ignoreFrom, ignoreUntil);
    }

    /** The option's subtitle on the phone screen (#72). */
    static final String SUBTITLE = "Chạm 2 lần hoặc bấm nút nguồn để sáng lại";

    /**
     * With the touchscreen read, only a double tap after the panel went dark lights it; user activity from
     * activity starts, injected keys or the locate step is no touch (#72). Without it: the old rule.
     */
    static boolean panelOn(boolean screenoff, boolean dark, boolean touchRead, long tapAt, long touchAt, long darkAt,
            long ignoreFrom, long ignoreUntil) {
        if (!touchRead) return panelOn(screenoff, dark, touchAt, darkAt, ignoreFrom, ignoreUntil);
        return screenoff && dark && tapAt > darkAt;
    }

    /** Reset the tap gesture once per dark period (on the edge), never mid-gesture on every poll (#72). */
    static boolean resetTaps(boolean wasDark, boolean dark) {
        return dark && !wasDark;
    }

    /** The reader has seen no answer from the app yet (#78). */
    static final long LIFT_UNSEEN = Long.MIN_VALUE;

    /** The app's lift count moved since the last answer; the first answer only sets the baseline (#78). */
    static boolean liftTriggered(long lastSeen, long current) {
        return lastSeen != LIFT_UNSEEN && current != lastSeen;
    }

    /** A lift lights the panel only in screen-off mode while it is dark (#78). */
    static boolean liftLights(boolean screenoff, boolean dark, boolean triggered) {
        return screenoff && dark && triggered;
    }

    /** After a recovery in screen-off mode: stay dark only if it was dark and the car is still there (#86). */
    static After afterRecover(boolean screenoff, boolean darkBefore, boolean mayDark) {
        return screenoff && darkBefore && mayDark ? After.DARK : After.LIT;
    }

    /** Pressed while dark: the user wants to see the screen, keep it lit. Pressed while lit: back to dark. */
    static After afterPower(boolean wasDark) {
        return wasDark ? After.LIT : After.DARK;
    }

    /** Touch poll period (ms): quick while dark so a tap lights the panel at once, relaxed otherwise. */
    static long pollMs(boolean dark) {
        return dark ? 250 : 1_000;
    }

    /** What a change of call or car asks the panel to do (#46). */
    enum Event { NONE, CALL_LIGHT, CALL_ENDED, CAR_GONE, RECONNECT }

    /** Tracks the last call and car state, so each change is reported once. */
    static final class Trip {
        private int call = Call.IDLE;
        private boolean car;
        private boolean seenCar;
        private boolean gone;

        void reset() {
            call = Call.IDLE;
            car = false;
            seenCar = false;
            gone = false;
        }

        /** False from the moment the car is gone until it connects again. */
        boolean mayDark() {
            return !gone;
        }

        Event next(boolean screenoff, int callNow, boolean carNow, boolean dark) {
            int prevCall = call;
            boolean prevCar = car;
            call = callNow;
            car = carNow;
            if (!screenoff) {
                gone = false;
                if (carNow) seenCar = true;
                return Event.NONE;
            }
            if (carNow && !prevCar) {
                seenCar = true;
                if (gone) {
                    gone = false;
                    return Event.RECONNECT;
                }
            }
            if (!carNow && prevCar && seenCar) {
                gone = true;
                return Event.CAR_GONE;
            }
            if (gone) return Event.NONE;
            if (callNow != Call.IDLE && prevCall == Call.IDLE && dark) return Event.CALL_LIGHT;
            if (callNow == Call.IDLE && prevCall != Call.IDLE && carNow) return Event.CALL_ENDED;
            return Event.NONE;
        }
    }
}
