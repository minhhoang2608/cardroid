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
}
