package vn.cardroid;

/** The rect of the black patch and of the capture region around a found bubble box. Pure Java. */
final class PatchArea {
    /** Room left of the bubble, above/below it, and right of it, at 100 %; they grow with the bubble. */
    static final int LEFT = 90;
    static final int MARGIN = 24;
    static final int RIGHT = 62;
    /** Width of the bubble box at 100 %. */
    private static final double BOX_W = 357.0;

    private PatchArea() {
    }

    private static double scale(int[] box) {
        return Math.max(1, (box[2] - box[0]) / BOX_W);
    }

    /** The patch around the box, without the in-force column, on the screen: {l, t, r, b}. */
    static int[] of(int[] box, int screenW, int screenH) {
        double s = scale(box);
        return clamp(new int[] {box[0] - (int) Math.round(LEFT * s), box[1] - (int) Math.round(MARGIN * s),
                box[2] + (int) Math.round(RIGHT * s), box[3] + (int) Math.round(MARGIN * s)}, screenW, screenH);
    }

    /** Width of the column for the signs in force at the scale of this box. */
    static int extra(int[] box) {
        return (int) Math.round(Reader.EXTRA_TO * scale(box));
    }

    /** The rect with the in-force column added on the right, still on the screen. */
    static int[] widened(int[] rect, int extra, int screenW) {
        return new int[] {rect[0], rect[1], Math.min(screenW, rect[2] + extra), rect[3]};
    }

    static int[] clamp(int[] rect, int w, int h) {
        return new int[] {Math.max(0, Math.min(w, rect[0])), Math.max(0, Math.min(h, rect[1])),
                Math.max(0, Math.min(w, rect[2])), Math.max(0, Math.min(h, rect[3]))};
    }

    /** Less than 4 px apart on every side: not worth moving the patch. */
    static boolean near(int[] a, int[] b) {
        for (int i = 0; i < 4; i++) if (Math.abs(a[i] - b[i]) >= 4) return false;
        return true;
    }
}
