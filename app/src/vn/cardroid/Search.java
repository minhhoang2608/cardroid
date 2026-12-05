package vn.cardroid;

/**
 * Where to look for the bubble when only Vietmap's layers are captured (the uid capture): a crop around the last
 * box, or the whole screen once it is lost. Pure Java, so it runs in tests/run.sh.
 */
final class Search {
    static final String OK = "ok";
    static final String NO_BUBBLE = "nobubble";
    static final String NO_BACKDROP = "nobackdrop";

    private Search() {
    }

    /** What one look found: the state ("ok", "nobubble", "nobackdrop") and the reading when a bubble was found. */
    static final class Judged {
        final String state;
        final Reader.Result result;
        /** The reader found a bubble, also when it was rejected (something covers its surroundings). */
        final boolean shown;

        Judged(String state, Reader.Result result) {
            this(state, result, false);
        }

        Judged(String state, Reader.Result result, boolean shown) {
            this.state = state;
            this.result = result;
            this.shown = shown;
        }
    }

    /**
     * The area to capture, {l, t, r, b}: around the last box (with the in-force column) while the bubble is seen,
     * the whole screen when there is no last box or the last look missed.
     */
    static int[] region(int[] lastBox, int misses, int w, int h) {
        if (lastBox == null || misses > 0) return new int[] {0, 0, w, h};
        int[] r = PatchArea.widened(PatchArea.of(lastBox, w, h), PatchArea.extra(lastBox), w);
        return PatchArea.clamp(r, w, h);
    }

    static boolean full(int[] region, int w, int h) {
        return region[0] == 0 && region[1] == 0 && region[2] == w && region[3] == h;
    }

    /**
     * Reads a frame in which the bubble may be anywhere. "ok" only when the reader finds it and the rows just above
     * and below it are backdrop, so another screen (Vietmap's own map) is never read as a bubble.
     */
    static Judged judge(Reader reader, int[] px, int w, int h, int backdrop) {
        Reader.Result r = reader.read(px, w, h);
        if (r == null) return new Judged(NO_BACKDROP, null);
        if (!r.found) return new Judged(NO_BUBBLE, null);
        if (!around(px, w, h, r.box, backdrop)) return new Judged(NO_BACKDROP, null, true);
        return new Judged(OK, r, true);
    }

    /** Gap between the box and the checked rows: a large bubble's outline reaches further outside its box. Even, so the rows sampled every 2 px stay the same. */
    static int gap(int[] box) {
        return Math.max(4, (box[3] - box[1]) / 64 & ~1);
    }

    /** Rows just above and below the box (past the gap), over its width, are backdrop: nothing else covers the bubble. */
    static boolean around(int[] px, int w, int h, int[] box, int backdrop) {
        int from = Math.max(0, box[0]);
        int to = Math.min(w, box[2]);
        int gap = gap(box);
        for (int[] rows : new int[][] {{box[1] - gap - 8, box[1] - gap}, {box[3] + gap, box[3] + gap + 8}}) {
            for (int y = Math.max(0, rows[0]); y < Math.min(h, rows[1]); y += 2) {
                for (int x = from; x < to; x += 5) if (px[y * w + x] != backdrop) return false;
            }
        }
        return true;
    }

    /** CPU time per frame, kept apart for crop and full-screen looks. */
    static final class Meter {
        private final long[] sum = new long[2];
        private final long[] max = new long[2];
        private final long[] count = new long[2];

        void add(boolean fullScreen, long nanos) {
            int i = fullScreen ? 1 : 0;
            sum[i] += nanos;
            count[i]++;
            if (nanos > max[i]) max[i] = nanos;
        }

        private String part(String name, int i) {
            long avg = count[i] == 0 ? 0 : sum[i] / count[i] / 1_000;
            return name + " n=" + count[i] + " avg=" + avg + "us max=" + max[i] / 1_000 + "us";
        }

        String line() {
            return "cpu " + part("crop", 0) + " | " + part("full", 1);
        }
    }
}
