package vn.cardroid;

/** What the car card says when Shizuku is not running. Plain Java so it runs on the PC. */
final class NoShizuku {
    static final String TITLE = "Chưa bật Shizuku";
    static final String BODY = "Mở Shizuku trên điện thoại và bấm Bắt đầu";

    private NoShizuku() {
    }

    /** True when the Shizuku card must replace any reading at once. */
    static boolean force(boolean shizukuUp) {
        return !shizukuUp;
    }

    /** Title and body for a frame that is not a fresh reading. */
    static String[] card(boolean shizukuUp, boolean readerAlive) {
        if (force(shizukuUp)) return new String[] {TITLE, BODY};
        return new String[] {"Mất tín hiệu", readerAlive ? "Đang chờ bộ đọc" : "Bộ đọc trên điện thoại đã dừng"};
    }

    /** The notification card is used at once (no wait, no intro popup) when the car is connected and Shizuku is down. */
    static boolean cardNow(boolean shizukuUp, boolean carConnected) {
        return force(shizukuUp) && carConnected;
    }

    /** Old numbers must not stay on the board. */
    static void clear(Board board) {
        board.clear();
    }
}
