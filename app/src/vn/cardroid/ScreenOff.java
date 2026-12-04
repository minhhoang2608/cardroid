package vn.cardroid;

/** The "Tắt hẳn màn hình khi chạy" option and what it does to the touch lock. Pure, no android.*. */
final class ScreenOff {
    static final String KEY = "screenoff";
    static final boolean DEFAULT = false;

    private ScreenOff() {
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

    /** What the panel does after a power-button press and the wake that follows. */
    enum After { LIT, DARK }

    /** The panel lights when a touch is later than the moment it went dark; never outside screen-off mode. */
    static boolean panelOn(boolean screenoff, boolean dark, long touchAt, long darkAt) {
        return screenoff && dark && touchAt > darkAt;
    }

    /** Pressed while dark: the user wants to see the screen, keep it lit. Pressed while lit: back to dark. */
    static After afterPower(boolean wasDark) {
        return wasDark ? After.LIT : After.DARK;
    }

    /** Touch poll period (ms): quick while dark so a tap lights the panel at once, relaxed otherwise. */
    static long pollMs(boolean dark) {
        return dark ? 250 : 1_000;
    }
}
