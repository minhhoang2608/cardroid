package vn.cardroid;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Reads the 2x2 Vietmap bubble from ARGB pixels. Plain Java so the same code runs on the phone and on
 * the PC. Anything that does not match a known glyph clearly enough is reported as "?" and never guessed.
 */
final class Reader {
    static final int GW = 12;
    static final int GH = 18;
    /** Mean absolute difference (0..1) above this, or too close to the runner-up, means "unknown". */
    static final double MAX_DIFF = 0.13;
    static final double MIN_MARGIN = 0.015;

    static final class Template {
        final char c;
        final double aspect;
        final float[] px;

        Template(char c, double aspect, float[] px) {
            this.c = c;
            this.aspect = aspect;
            this.px = px;
        }
    }

    static final class Result {
        boolean found;
        int[] box;
        String limit = "";
        String speed = "";
        String sign = "";
        String signDistance = "";
        String camera = "";
        String cameraDistance = "";
        boolean red;
        double worst;
        /** The picture in a lower cell, when we have no drawing of our own for it. */
        int[] signPic;
        int[] cameraPic;
        /** Signs in force now, which Vietmap stacks to the right of the bubble. */
        final List<int[]> extras = new ArrayList<>();
        final List<String> extraKinds = new ArrayList<>();

        @Override
        public String toString() {
            return found ? (red ? "RED " : "") + "limit=" + limit + " speed=" + speed + " sign=" + sign + " @" + signDistance
                    + " cam=" + camera + " @" + cameraDistance + " extra=" + String.join(",", extraKinds) : "no bubble";
        }
    }

    static final int IW = 16;
    private final List<String> iconNames = new ArrayList<>();
    private final List<float[]> iconPixels = new ArrayList<>();
    /** Vietmap's stand-in picture (a red ring with "?") for a restriction it has no picture for. */
    private static final String QUESTION = "#question";
    /** The nearest real sign is 0.10 away from it, the picture itself below 0.01. */
    private static final double QUESTION_DIFF = 0.05;
    private float[] question;
    /** The x + n names that turned out to be that stand-in. */
    private final Set<String> questions = new HashSet<>();
    private final List<Template> templates;
    private int[] px;
    private int w;
    private int h;
    private double worst;

    /** Lines are "c aspect hex" for glyphs and "#name hex" for icons. */
    Reader(String[] lines) {
        List<String> glyphs = new ArrayList<>();
        for (String s : lines) {
            if (!s.startsWith("#")) {
                glyphs.add(s);
                continue;
            }
            String[] p = s.trim().split(" ");
            float[] v = new float[IW * IW];
            for (int i = 0; i < v.length; i++) v[i] = Integer.parseInt(p[1].substring(i * 2, i * 2 + 2), 16) / 255f;
            if (QUESTION.equals(p[0])) {
                question = v;
                continue;
            }
            iconNames.add(p[0].substring(1));
            iconPixels.add(v);
        }
        templates = parse(glyphs.toArray(new String[0]));
    }

    static int luma(int c) {
        return ((c >> 16 & 255) * 299 + (c >> 8 & 255) * 587 + (c & 255) * 114) / 1000;
    }

    /** Text is white: the weakest channel separates it from both the dark and the red background. */
    static int bright(int c) {
        return Math.min(c >> 16 & 255, Math.min(c >> 8 & 255, c & 255));
    }

    Result read(int[] pixels, int width, int height) {
        px = pixels;
        w = width;
        h = height;
        worst = 0;
        Result r = new Result();
        int[] box = findBox();
        if (box == null) return r;
        r.found = true;
        r.box = new int[] {box[0], box[1], box[2],
                (int) Math.round(box[1] + 391 * (box[2] - box[0]) / 357.0)};
        double s = (box[2] - box[0]) / 357.0;
        int x = box[0];
        int y = box[1];
        int backX = (int) Math.round(x + 178 * s);
        int back = backX < w ? px[(int) Math.round(y + 180 * s) * w + backX] : 0;
        r.red = (back >> 16 & 255) > 90 && (back >> 16 & 255) > 2 * (back >> 8 & 255);
        r.limit = sign(x + 94 * s, y + 96 * s, 68 * s);
        r.speed = text(area(x + 170 * s, y + 40 * s, x + 345 * s, y + 108 * s), false);
        r.signDistance = text(area(x + 12 * s, y + 317 * s, x + 176 * s, y + 362 * s), false);
        r.sign = ahead(x + 95 * s, y + 272 * s, 42 * s, r.signDistance);
        r.cameraDistance = text(area(x + 182 * s, y + 317 * s, x + 345 * s, y + 362 * s), false);
        r.camera = ahead(x + 261 * s, y + 272 * s, 42 * s, r.cameraDistance);
        if (picture(r.sign)) r.signPic = pic(x + 95 * s, y + 272 * s, 43 * s);
        if (picture(r.camera)) r.cameraPic = pic(x + 261 * s, y + 272 * s, 43 * s);
        extras(r, s);
        r.worst = worst;
        return r;
    }

    /**
     * The divider is a long, flat line that differs from what is above it and starts at the bubble's left edge.
     * The bubble background is dark normally and red over the limit, so only contrast is used. The scale is
     * never taken from the divider's length alone (the screen edge can cut it off): a scale is accepted only
     * when the top and bottom borders of the bubble sit where that scale puts them. A flat line that is not
     * a divider (the top border, a button outline) passes for no scale, so the scan goes on.
     */
    private int[] findBox() {
        for (int y = 6; y < h; y++) {
            int run = 0;
            for (int x = 0; x <= w; x++) {
                boolean on = false;
                if (x < w) {
                    int l = luma(px[y * w + x]);
                    on = l - luma(px[(y - 5) * w + x]) > 30
                            && (run == 0 || Math.abs(l - luma(px[y * w + x - 1])) < 14);
                }
                if (on) {
                    run++;
                } else {
                    if (run >= 300) {
                        int[] box = fit(x - run, y, x);
                        if (box != null) return box;
                    }
                    run = 0;
                }
            }
        }
        return null;
    }

    /** The box for a divider run from x0 to x1 (exclusive) on row y, or null when no scale fits. */
    private int[] fit(int x0, int y, int x1) {
        double s0 = (x1 - x0) / 357.0;
        if (x1 < w && borders(x0, y, s0)) return box(x0, y, s0, x1);
        double sum = 0;
        int n = 0;
        for (int i = 0; i <= 250; i++) {
            double s = 0.6 + i * 0.01;
            if (x0 + 357 * s < x1 - 3 || (x1 < w && x0 + 357 * s > x1 + 3)) continue;
            if (borders(x0, y, s)) {
                sum += s;
                n++;
            }
        }
        if (n == 0) return null;
        double s = sum / n;
        return box(x0, y, s, (int) Math.round(x0 + 357 * s));
    }

    private int[] box(int x0, int y, double s, int x1) {
        int top = (int) Math.round(y - 194 * s);
        return new int[] {x0, top, x1};
    }

    /** True when a bright border line lies near both the top and the bottom of a bubble of scale s. */
    private boolean borders(int x0, int y, double s) {
        int top = (int) Math.round(y - 194 * s);
        int bottom = (int) Math.round(y + 197 * s);
        if (top < 14 || bottom + 14 >= h) return false;
        int from = (int) Math.round(x0 + 130 * s);
        int to = (int) Math.min(w, Math.round(x0 + 230 * s));
        if (to - from < 20) return false;
        int hit = 0;
        int total = 0;
        for (int x = from; x < to; x += 2) {
            total++;
            if (edge(x, top, -12) && edge(x, bottom, 12)) hit++;
        }
        return hit * 10 >= total * 9;
    }

    /** A line within 4 rows of y is much brighter than the row 12 away on the outer side. */
    private boolean edge(int x, int y, int outer) {
        int base = luma(px[(y + outer) * w + x]);
        for (int d = -4; d <= 4; d++) if (luma(px[(y + d) * w + x]) - base > 30) return true;
        return false;
    }

    private static int[] area(double x0, double y0, double x1, double y1) {
        return new int[] {(int) Math.round(x0), (int) Math.round(y0),
                (int) Math.round(x1), (int) Math.round(y1)};
    }

    /**
     * A lower cell. The red bubble can be measured a few pixels too narrow, and then the thin grey ring of an empty
     * cell is missed at its expected place, so it is looked for close by too. Only where Vietmap shows no distance:
     * a warning always has one.
     */
    private String ahead(double cx, double cy, double radius, String distance) {
        if ("--".equals(distance)) {
            for (int dy = -2; dy <= 2; dy++) {
                for (int dx = -2; dx <= 2; dx++) if (greyRing(cx + dx, cy + dy, radius)) return "-";
            }
        }
        return sign(cx, cy, radius);
    }

    /** The outline of an empty cell: neutral grey almost all the way round. */
    private boolean greyRing(double cx, double cy, double radius) {
        int grey = 0;
        for (int i = 0; i < 48; i++) {
            double a = Math.PI * 2 * i / 48;
            int x = (int) Math.round(cx + Math.cos(a) * radius * 0.93);
            int y = (int) Math.round(cy + Math.sin(a) * radius * 0.93);
            if (x < 0 || y < 0 || x >= w || y >= h) return false;
            if (grey(px[y * w + x])) grey++;
        }
        return grey >= 40;
    }

    private static boolean grey(int c) {
        int r = c >> 16 & 255;
        int g = c >> 8 & 255;
        int b = c & 255;
        return Math.abs(r - g) < 20 && Math.abs(g - b) < 20 && r > 100;
    }

    /** Red ring + digits = speed limit number; grey ring = none; anything else = an icon we do not read. */
    private String sign(double cx, double cy, double radius) {
        int red = 0;
        int grey = 0;
        for (int i = 0; i < 48; i++) {
            double a = Math.PI * 2 * i / 48;
            int x = (int) Math.round(cx + Math.cos(a) * radius * 0.93);
            int y = (int) Math.round(cy + Math.sin(a) * radius * 0.93);
            if (x < 0 || y < 0 || x >= w || y >= h) return "?";
            int c = px[y * w + x];
            int r = c >> 16 & 255;
            int g = c >> 8 & 255;
            int b = c & 255;
            if (r > 120 && r > g * 1.5 && r > b * 1.5) red++;
            else if (grey(c)) grey++;
        }
        if (red >= 40) {
            double q = radius * 0.80 * 0.72;
            String t = text(area(cx - q * 1.2, cy - q * 0.6, cx + q * 1.2, cy + q * 0.6), true);
            if (plausible(t)) return t;
            return icon(cx, cy, radius);
        }
        if (grey >= 40) return "-";
        return icon(cx, cy, radius);
    }

    private static boolean picture(String kind) {
        return !kind.isEmpty() && !"-".equals(kind) && !"?".equals(kind) && !Kinds.drawn(kind);
    }

    private static final int BACK = 0xFF050A0F;
    /** Room right of the bubble body where the signs in force appear: 8 dp margin, then 40 dp pictures. */
    static final int EXTRA_FROM = 12;
    static final int EXTRA_TO = 150;
    private static final int MAX_EXTRAS = 3;

    private boolean lit(int x, int y) {
        int c = px[y * w + x];
        return Math.abs((c >> 16 & 255) - 5) + Math.abs((c >> 8 & 255) - 10) + Math.abs((c & 255) - 15) > 36;
    }

    /** Finds the stacked pictures by the empty rows between them; whatever they show is passed on as seen. */
    private void extras(Result r, double s) {
        int x0 = (int) Math.round(r.box[2] + EXTRA_FROM * s);
        int x1 = (int) Math.min(w, Math.round(r.box[2] + EXTRA_TO * s));
        int end = (int) Math.min(h, Math.round(r.box[3] + 10 * s));
        int start = -1;
        int left = 0;
        int right = 0;
        for (int y = Math.max(0, r.box[1]); y <= end; y++) {
            int a = -1;
            int b = -1;
            if (y < end) {
                for (int x = x0; x < x1; x++) {
                    if (!lit(x, y)) continue;
                    if (a < 0) a = x;
                    b = x;
                }
            }
            if (a >= 0) {
                if (start < 0) {
                    start = y;
                    left = a;
                    right = b;
                }
                left = Math.min(left, a);
                right = Math.max(right, b);
            } else if (start >= 0) {
                int bw = right - left + 1;
                int bh = y - start;
                // A whole sign is about 105 x 105; anything else (an edge, another window) is not one.
                if (bw > 80 * s && bw < 122 * s && bh > 80 * s && bh < 122 * s && r.extras.size() < MAX_EXTRAS) {
                    double cx = (left + right + 1) / 2.0;
                    double cy = (start + y) / 2.0;
                    r.extraKinds.add(icon(cx, cy, Math.max(bw, bh) / 2.0));
                    r.extras.add(pic(cx, cy, Math.max(bw, bh) / 2.0));
                }
                start = -1;
            }
        }
    }

    private final List<float[]> seen = new ArrayList<>();

    /** The same unknown picture keeps the same number, wherever it turns up. */
    private String unknown(double cx, double cy, double half) {
        List<float[]> tries = new ArrayList<>();
        for (int dy = -1; dy <= 1; dy++) for (int dx = -1; dx <= 1; dx++) tries.add(patch(cx + dx, cy + dy, half));
        for (int k = 0; k < seen.size(); k++) {
            for (float[] t : tries) if (diff(t, seen.get(k)) < 0.035) return "x" + k;
        }
        if (seen.size() >= 60) {
            seen.clear();
            questions.clear();
        }
        seen.add(tries.get(4));
        return "x" + (seen.size() - 1);
    }

    private static double diff(float[] a, float[] b) {
        double sum = 0;
        for (int i = 0; i < a.length; i++) sum += Math.abs(a[i] - b[i]);
        return sum / a.length;
    }

    /** The picture as Vietmap drew it: area-averaged, with the bubble's 80 % opacity taken out. */
    private int[] pic(double cx, double cy, double half) {
        int n = Kinds.PIC;
        int[] out = new int[n * n];
        for (int j = 0; j < n; j++) {
            for (int i = 0; i < n; i++) {
                int ax = (int) Math.floor(cx - half + 2 * half * i / n);
                int bx = Math.max(ax + 1, (int) Math.ceil(cx - half + 2 * half * (i + 1) / n));
                int ay = (int) Math.floor(cy - half + 2 * half * j / n);
                int by = Math.max(ay + 1, (int) Math.ceil(cy - half + 2 * half * (j + 1) / n));
                int r = 0;
                int g = 0;
                int b = 0;
                int k = 0;
                for (int y = Math.max(0, ay); y < Math.min(h, by); y++) {
                    for (int x = Math.max(0, ax); x < Math.min(w, bx); x++) {
                        int c = px[y * w + x];
                        r += c >> 16 & 255;
                        g += c >> 8 & 255;
                        b += c & 255;
                        k++;
                    }
                }
                if (k == 0) continue;
                out[j * n + i] = 0xFF000000 | undo(r / k, BACK >> 16 & 255) << 16 | undo(g / k, BACK >> 8 & 255) << 8
                        | undo(b / k, BACK & 255);
            }
        }
        cutOut(out, n);
        return out;
    }

    private static int undo(int value, int back) {
        return Math.max(0, Math.min(255, (int) Math.round((value - 0.2 * back) / 0.8)));
    }

    /** Makes everything that touches the edge and has the corner's colour transparent. */
    private static void cutOut(int[] p, int n) {
        int corner = p[0];
        int[] stack = new int[n * n * 4 + 4 * n];
        int top = 0;
        for (int i = 0; i < n; i++) {
            stack[top++] = i;
            stack[top++] = (n - 1) * n + i;
            stack[top++] = i * n;
            stack[top++] = i * n + n - 1;
        }
        while (top > 0) {
            int at = stack[--top];
            int c = p[at];
            if (c == 0 || Math.abs((c >> 16 & 255) - (corner >> 16 & 255)) + Math.abs((c >> 8 & 255) - (corner >> 8 & 255))
                    + Math.abs((c & 255) - (corner & 255)) > 42) continue;
            p[at] = 0;
            int x = at % n;
            if (x > 0) stack[top++] = at - 1;
            if (x < n - 1) stack[top++] = at + 1;
            if (at >= n) stack[top++] = at - n;
            if (at < n * (n - 1)) stack[top++] = at + n;
        }
    }

    /** Posted limits are multiples of 5; anything else is a misread or a picture. */
    private static boolean plausible(String t) {
        if (t.isEmpty() || t.length() > 3) return false;
        for (int i = 0; i < t.length(); i++) if (t.charAt(i) < '0' || t.charAt(i) > '9') return false;
        int n = Integer.parseInt(t);
        return n >= 5 && n <= 130 && n % 5 == 0;
    }

    private String icon(double cx, double cy, double radius) {
        String best = "";
        double bestDiff = 9;
        double asked = 9;
        double[] diffs = new double[iconNames.size()];
        java.util.Arrays.fill(diffs, 9);
        // The middle of a cell is only known to a pixel or two.
        for (int dy = -2; dy <= 2; dy++) {
            for (int dx = -2; dx <= 2; dx++) {
                float[] g = patch(cx + dx, cy + dy, radius * 28 / 42);
                for (int k = 0; k < diffs.length; k++) diffs[k] = Math.min(diffs[k], diff(g, iconPixels.get(k)));
                if (question != null) asked = Math.min(asked, diff(g, question));
            }
        }
        double second = 9;
        for (int k = 0; k < diffs.length; k++) {
            if (diffs[k] < bestDiff) {
                second = bestDiff;
                bestDiff = diffs[k];
                best = iconNames.get(k);
            } else {
                second = Math.min(second, diffs[k]);
            }
        }
        // The plain, red-light and speed cameras differ by 0.08 only, so a match has to be a close one.
        if (bestDiff < 0.06 && second - bestDiff > 0.015) return best;
        String name = unknown(cx, cy, radius * 28 / 42);
        if (asked < QUESTION_DIFF) questions.add(name);
        return name;
    }

    /** Takes Vietmap's "?" stand-in out of a reading: it tells the driver nothing. Other unknown pictures stay. */
    void dropQuestions(Result r) {
        if (questions.contains(r.sign)) {
            r.sign = "-";
            r.signDistance = "--";
            r.signPic = null;
        }
        if (questions.contains(r.camera)) {
            r.camera = "-";
            r.cameraDistance = "--";
            r.cameraPic = null;
        }
        for (int i = r.extraKinds.size() - 1; i >= 0; i--) {
            if (!questions.contains(r.extraKinds.get(i))) continue;
            r.extraKinds.remove(i);
            r.extras.remove(i);
        }
    }

    private float[] patch(double cx, double cy, double half) {
        float[] g = new float[IW * IW];
        for (int j = 0; j < IW; j++) {
            for (int i = 0; i < IW; i++) {
                int x0 = (int) Math.round(cx - half + 2 * half * i / IW);
                int x1 = (int) Math.round(cx - half + 2 * half * (i + 1) / IW);
                int y0 = (int) Math.round(cy - half + 2 * half * j / IW);
                int y1 = (int) Math.round(cy - half + 2 * half * (j + 1) / IW);
                int sum = 0;
                int n = 0;
                for (int y = Math.max(0, y0); y < Math.min(h, y1); y++) {
                    for (int x = Math.max(0, x0); x < Math.min(w, x1); x++) {
                        sum += luma(px[y * w + x]);
                        n++;
                    }
                }
                g[j * IW + i] = n == 0 ? 0 : sum / (float) n / 255f;
            }
        }
        return g;
    }

    /** Columns of ink become glyphs; each is matched against the templates. */
    private String text(int[] a, boolean darkInk) {
        // A cell cut off by the screen edge would give half a number: never guess.
        if (a[0] < 0 || a[1] < 0 || a[2] > w || a[3] > h) return "?";
        int x0 = Math.max(0, a[0]);
        int y0 = Math.max(0, a[1]);
        int aw = Math.min(w, a[2]) - x0;
        int ah = Math.min(h, a[3]) - y0;
        if (aw <= 0 || ah <= 0) return "";
        int[] v = new int[aw * ah];
        int lo = 255;
        int hi = 0;
        for (int y = 0; y < ah; y++) {
            for (int x = 0; x < aw; x++) {
                int c = px[(y0 + y) * w + x0 + x];
                int l = darkInk ? 255 - luma(c) : bright(c);
                v[y * aw + x] = l;
                lo = Math.min(lo, l);
                hi = Math.max(hi, l);
            }
        }
        if (hi - lo < 60) return "";
        float[] ink = new float[aw * ah];
        for (int i = 0; i < ink.length; i++) ink[i] = (v[i] - lo) / (float) (hi - lo);
        int top = -1;
        int bottom = -1;
        for (int y = 0; y < ah; y++) {
            for (int x = 0; x < aw; x++) {
                if (ink[y * aw + x] > 0.5f) {
                    if (top < 0) top = y;
                    bottom = y;
                    break;
                }
            }
        }
        int line = bottom - top + 1;
        StringBuilder out = new StringBuilder();
        int start = -1;
        for (int x = 0; x <= aw; x++) {
            boolean on = false;
            if (x < aw) {
                for (int y = top; y <= bottom; y++) if (ink[y * aw + x] > 0.45f) on = true;
            }
            if (on && start < 0) start = x;
            if (!on && start >= 0) {
                out.append(split(ink, aw, start, x, top, bottom + 1, line));
                start = -1;
            }
        }
        return out.toString();
    }

    /** Neighbouring digits such as "44" can touch; cut where both sides read clearly. */
    private String split(float[] ink, int aw, int x0, int x1, int y0, int y1, int line) {
        char whole = glyph(ink, aw, x0, x1, y0, y1, line);
        if (whole != '?' || x1 - x0 < line * 0.85) {
            worst = Math.max(worst, whole == '.' || whole == '-' ? 0 : lastDiff);
            return String.valueOf(whole);
        }
        String best = "?";
        double bestDiff = 9;
        for (int cut = x0 + (int) (line * 0.3); cut <= x1 - line * 0.3; cut++) {
            char left = glyph(ink, aw, x0, cut, y0, y1, line);
            double d = lastDiff;
            if (left == '?' || left == '.' || left == '-' || left == 'm') continue;
            double before = worst;
            String right = split(ink, aw, cut, x1, y0, y1, line);
            worst = before;
            if (right.indexOf('?') >= 0 || right.indexOf('.') >= 0 || right.indexOf('-') >= 0) continue;
            d = Math.max(d, lastDiff);
            if (d < bestDiff) {
                bestDiff = d;
                best = left + right;
            }
        }
        lastDiff = bestDiff;
        worst = Math.max(worst, bestDiff);
        return best;
    }

    private double lastDiff;

    private char glyph(float[] ink, int aw, int x0, int x1, int y0, int y1, int line) {
        int top = y1;
        int bottom = y0;
        for (int y = y0; y < y1; y++) {
            for (int x = x0; x < x1; x++) {
                if (ink[y * aw + x] > 0.45f) {
                    top = Math.min(top, y);
                    bottom = Math.max(bottom, y + 1);
                }
            }
        }
        int gw = x1 - x0;
        int gh = bottom - top;
        lastDiff = 0;
        if (gw > gh * 2) return '-';
        if (gh < line * 0.3) {
            return (top + bottom) / 2.0 > y0 + line * 0.75 ? '.' : '-';
        }
        float[] g = normalise(ink, aw, x0, top, gw, gh);
        double aspect = gw / (double) gh;
        double best = 9;
        double second = 9;
        char c = '?';
        for (Template t : templates) {
            double ratio = Math.abs(Math.log(aspect / t.aspect));
            if (ratio > 0.45) continue;
            double d = ratio * 0.15;
            double sum = 0;
            for (int i = 0; i < g.length; i++) sum += Math.abs(g[i] - t.px[i]);
            d += sum / g.length;
            if (t.c == c) {
                best = Math.min(best, d);
            } else if (d < best) {
                second = best;
                best = d;
                c = t.c;
            } else {
                second = Math.min(second, d);
            }
        }
        lastDiff = best;
        return best > MAX_DIFF || second - best < MIN_MARGIN ? '?' : c;
    }

    /** Area-averaged resize to GW x GH, shared with the template builder. */
    static float[] normalise(float[] src, int stride, int x0, int y0, int gw, int gh) {
        float[] out = new float[GW * GH];
        for (int j = 0; j < GH; j++) {
            for (int i = 0; i < GW; i++) {
                double ax = x0 + i * gw / (double) GW;
                double bx = x0 + (i + 1) * gw / (double) GW;
                double ay = y0 + j * gh / (double) GH;
                double by = y0 + (j + 1) * gh / (double) GH;
                double sum = 0;
                double area = 0;
                for (int y = (int) ay; y < Math.ceil(by); y++) {
                    double hy = Math.min(by, y + 1) - Math.max(ay, y);
                    for (int x = (int) ax; x < Math.ceil(bx); x++) {
                        double wx = Math.min(bx, x + 1) - Math.max(ax, x);
                        sum += src[y * stride + x] * wx * hy;
                        area += wx * hy;
                    }
                }
                out[j * GW + i] = (float) (sum / area);
            }
        }
        return out;
    }

    static List<Template> parse(String[] lines) {
        List<Template> out = new ArrayList<>();
        for (String s : lines) {
            if (s.trim().isEmpty()) continue;
            String[] p = s.trim().split(" ");
            float[] v = new float[GW * GH];
            for (int i = 0; i < v.length; i++) v[i] = Integer.parseInt(p[2].substring(i * 2, i * 2 + 2), 16) / 255f;
            out.add(new Template(p[0].charAt(0), Double.parseDouble(p[1]), v));
        }
        return out;
    }
}
