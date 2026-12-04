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
}
