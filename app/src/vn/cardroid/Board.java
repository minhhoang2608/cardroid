package vn.cardroid;

import java.util.ArrayList;
import java.util.List;

/**
 * The signs in the four cells beside the limit, in the order they turned up: a new sign goes to the end, and
 * when one is gone the ones behind it move up. A sign that stays in force after it was reached keeps its
 * place, without a distance, until Vietmap takes it away. Plain Java, so it can be tried out on the PC.
 */
final class Board {
    static final int CELLS = 4;
    /** Reached: a warning this near that disappears was passed. */
    private static final int NEAR = 40;
    /** The same warning never jumps back further than this. */
    private static final int JUMP = 150;
    /** Vietmap needs a moment to move a sign from the warnings to the signs in force. */
    private static final long MOVE_MS = 3_000;
    private static final long BLINK_MS = 1_500;
    /** A distance that has not changed for this long at normal speed is probably frozen. */
    static final long STALE_MS = 5_000;
    /** The same, while crawling (above MOVING_KMH, below FAST_KMH). */
    static final long SLOW_STALE_MS = 10_000;
    /** At this speed and above the short limit applies. */
    static final int FAST_KMH = 15;
    /** Faster than this the car counts as driving. */
    static final int MOVING_KMH = 5;

    /** A doubtful cell is drawn at half strength (of 255). */
    static final int STALE_ALPHA = 128;

    static final class Sign {
        final String kind;
        int[] pic;
        /** As shown, "" once the sign is in force, "?" when unknown. */
        String at;
        /** -1 when unknown. */
        int metres;
        boolean inForce;
        /** The distance has not changed for too long while driving: draw it as doubtful. */
        boolean stale;
        private boolean moving;
        private long changedAt;
        private boolean matched;
        private long seenAt;
        private int seen;

        /** How strong the cell is drawn: 255, or half when the distance is doubtful. */
        int alpha() {
            return stale ? STALE_ALPHA : 255;
        }

        /** The text under the picture: a question mark when the distance is doubtful. */
        String label() {
            return stale ? "?" : at;
        }

        Sign(String kind, int[] pic, String at, int metres, boolean inForce) {
            this.kind = kind;
            this.pic = pic;
            this.at = at;
            this.metres = metres;
            this.inForce = inForce;
        }
    }

    private final List<Sign> signs = new ArrayList<>();

    void clear() {
        signs.clear();
    }

    /** What to draw: at most four signs. */
    List<Sign> shown() {
        List<Sign> out = new ArrayList<>();
        for (Sign s : signs) {
            // A picture beside the bubble must be there in two readings before it is believed.
            if (s.inForce && s.seen < 2) continue;
            if (out.size() < CELLS) out.add(s);
        }
        return out;
    }

    String key() {
        StringBuilder b = new StringBuilder();
        for (Sign s : shown()) b.append(s.kind).append('@').append(s.at).append(s.stale ? "~" : "").append(s.pic == null ? ';' : '!');
        return b.toString();
    }

    void update(List<Sign> now, long time) {
        update(now, time, -1);
    }

    /** How long a distance may stay unchanged at this speed before it is stale; -1 = never. */
    static long staleAfter(int speed) {
        if (speed >= FAST_KMH) return STALE_MS;
        if (speed > MOVING_KMH) return SLOW_STALE_MS;
        return -1;
    }

    /** One reading: the warnings ahead, nearest first, then the signs in force. speed is -1 when unreadable. */
    void update(List<Sign> now, long time, int speed) {
        boolean driving = speed > MOVING_KMH;
        for (Sign s : signs) s.matched = false;
        List<Sign> fresh = new ArrayList<>();
        for (Sign n : now) {
            if (n.inForce) continue;
            Sign best = null;
            int bestGap = Integer.MAX_VALUE;
            for (Sign s : signs) {
                if (s.matched || s.inForce || s.moving || !s.kind.equals(n.kind)) continue;
                boolean known = s.metres >= 0 && n.metres >= 0;
                if (known && n.metres > s.metres + JUMP) continue;
                int gap = known ? Math.abs(n.metres - s.metres) : 0;
                if (gap < bestGap) {
                    best = s;
                    bestGap = gap;
                }
            }
            if (best == null) fresh.add(n);
            else take(best, n, time);
        }
        for (Sign n : now) {
            if (!n.inForce) continue;
            Sign best = null;
            for (Sign s : signs) {
                if (s.matched || !s.kind.equals(n.kind)) continue;
                boolean reached = s.moving || s.metres >= 0 && s.metres <= NEAR * 3;
                if (!s.inForce && !reached) continue;
                if (best == null || s.inForce && !best.inForce) best = s;
            }
            if (best == null) {
                fresh.add(n);
            } else {
                // It was already on show as a warning, so there is nothing to wait for.
                if (!best.inForce) best.seen = 2;
                best.inForce = true;
                best.moving = false;
                take(best, n, time);
            }
        }
        for (int i = signs.size() - 1; i >= 0; i--) {
            Sign s = signs.get(i);
            if (s.matched) continue;
            long gone = time - s.seenAt;
            if (!s.inForce && !s.moving && s.metres >= 0 && s.metres <= NEAR * 2 && Kinds.stays(s.kind)) {
                s.moving = true;
                s.at = "";
            }
            boolean passed = !s.inForce && !s.moving && s.metres >= 0 && s.metres <= NEAR;
            if (passed || gone > (s.moving ? MOVE_MS : BLINK_MS)) signs.remove(i);
        }
        for (Sign s : signs) {
            // The seconds count only while the car drives.
            if (!driving) s.changedAt = time;
            s.stale = !s.inForce && !s.moving && s.metres >= 0 && driving && time - s.changedAt > staleAfter(speed);
        }
        for (Sign n : fresh) {
            n.changedAt = time;
            n.seenAt = time;
            n.seen = 1;
            n.matched = true;
            signs.add(n);
        }
    }

    private static void take(Sign s, Sign n, long time) {
        s.matched = true;
        s.seen++;
        s.seenAt = time;
        if (n.metres != s.metres) s.changedAt = time;
        s.at = n.at;
        s.metres = n.metres;
        if (n.pic != null) s.pic = n.pic;
    }
}
