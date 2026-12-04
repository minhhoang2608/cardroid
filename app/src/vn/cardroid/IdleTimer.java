package vn.cardroid;

/** Counts the time since the last touch, so the panel goes dark after a quiet spell. Pure, no android.*. */
final class IdleTimer {
    static final long IDLE_MS = 15_000;

    private final long idleMs;
    private boolean running;
    private long last;

    IdleTimer(long idleMs) {
        this.idleMs = idleMs;
    }

    void start(long now) {
        running = true;
        last = now;
    }

    /** A touch at time {@code at}; an older time than the one already known changes nothing. */
    void touched(long at) {
        if (running && at > last) last = at;
    }

    void stop() {
        running = false;
    }

    boolean due(long now) {
        return running && now - last >= idleMs;
    }

    private static final String KEY = "mLastUserActivityTime";

    /**
     * Reads the last touch time from a dumpsys power line: {@code mLastUserActivityTime=<n>} (AOSP) or
     * {@code mLastUserActivityTime(<text>)=<n>} (Samsung). Returns -1 when no form matches.
     */
    static long parseLastUserActivity(String dump) {
        if (dump == null) return -1;
        int from = 0;
        while (true) {
            int i = dump.indexOf(KEY, from);
            if (i < 0) return -1;
            from = i + KEY.length();
            int p = from;
            if (p < dump.length() && dump.charAt(p) == '(') {
                while (p < dump.length() && dump.charAt(p) != ')' && dump.charAt(p) != '\n') p++;
                if (p >= dump.length() || dump.charAt(p) != ')') continue;
                p++;
            }
            if (p >= dump.length() || dump.charAt(p) != '=') continue;
            p++;
            int b = p;
            while (b < dump.length() && dump.charAt(b) >= '0' && dump.charAt(b) <= '9') b++;
            if (b == p) continue;
            try {
                return Long.parseLong(dump.substring(p, b));
            } catch (NumberFormatException e) {
                continue;
            }
        }
    }
}
