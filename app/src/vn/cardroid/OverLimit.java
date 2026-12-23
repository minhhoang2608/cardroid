package vn.cardroid;

/**
 * Whether the slot is red. Vietmap turns its bubble red over the limit; two readings in a row are needed, so one
 * frame cannot raise it. When the GPS is late for about two seconds Vietmap shows 0 km/h and drops the red although
 * the car is still moving. A car does not go from driving speed to 0 between two readings, so the red then stays for
 * a moment.
 */
final class OverLimit {
    /** Below this, a drop to 0 can be the car really stopping. */
    static final int MOVING_KMH = 20;
    static final long HOLD_MS = 5_000;

    private int count;
    private int lastSpeed = -1;
    private long redAt;

    /** One reading; speed is -1 when unreadable. */
    boolean update(boolean red, int speed, long now) {
        if (red) {
            count = Math.min(2, count + 1);
            redAt = now;
        } else if (count < 2 || speed != 0 || lastSpeed < MOVING_KMH || now - redAt > HOLD_MS) {
            count = 0;
        }
        if (speed > 0) lastSpeed = speed;
        return count >= 2;
    }

    void reset() {
        count = 0;
        lastSpeed = -1;
    }
}
