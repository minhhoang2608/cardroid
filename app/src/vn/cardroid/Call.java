package vn.cardroid;

/** Phone call state, kept free of android.* so it runs in tests/run.sh. */
final class Call {
    static final int IDLE = 0;
    static final int RINGING = 1;
    static final int IN_CALL = 2;

    /** A reading older than this does not count as fresh while a call is active. */
    static final long CALL_FRESH_MS = 1_500;

    private Call() {
    }

    /**
     * Maps an AudioManager mode: MODE_RINGTONE = 1, MODE_IN_CALL = 2, MODE_IN_COMMUNICATION = 3,
     * MODE_CALL_SCREENING = 4. Anything else (MODE_NORMAL = 0 …) is no call.
     */
    static int fromMode(int audioMode) {
        if (audioMode == 1) return RINGING;
        if (audioMode >= 2 && audioMode <= 4) return IN_CALL;
        return IDLE;
    }

    /**
     * Decides when the dim screen must come back after a call. Armed when a call starts while the dim
     * screen was in front; fires once, on the first idle update after the call.
     */
    static final class Back {
        private boolean wasBlack;
        private boolean armed;
        private boolean wasIdle = true;

        /** Called with every order. True once, when the dim screen has to be opened again. */
        boolean relaunch(int call, boolean car, boolean black, boolean busy) {
            if (call != IDLE) {
                if (wasIdle && wasBlack) armed = true;
                wasIdle = false;
                return false;
            }
            wasIdle = true;
            if (!armed) {
                wasBlack = black;
                return false;
            }
            if (busy) return false;
            armed = false;
            wasBlack = black;
            return car && !black;
        }

        void reset() {
            wasBlack = false;
            armed = false;
            wasIdle = true;
        }
    }

    /** Decides when a call forces "Mất tín hiệu". The caller passes the clock in. */
    static final class Gate {
        private long lastOk = Long.MIN_VALUE / 2;

        /** Called for every frame. True when a call is active and the frame is not a fresh ok reading. */
        boolean forceLost(int call, boolean okFrame, long now) {
            if (okFrame) {
                lastOk = now;
                return false;
            }
            return call != IDLE;
        }

        /** Called when frames may have stopped: true when a call is active and the last ok frame is old. */
        boolean tick(int call, long now) {
            return call != IDLE && now - lastOk > CALL_FRESH_MS;
        }
    }
}
