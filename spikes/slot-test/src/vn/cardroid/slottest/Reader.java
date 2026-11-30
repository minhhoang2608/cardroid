package vn.cardroid.slottest;

import java.util.ArrayList;
import java.util.List;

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

        @Override
        public String toString() {
            return found ? (red ? "RED " : "") + "limit=" + limit + " speed=" + speed + " sign=" + sign + " @" + signDistance
                    + " cam=" + camera + " @" + cameraDistance : "no bubble";
        }
    }

    static final int IW = 16;
    private final List<String> iconNames = new ArrayList<>();
    private final List<float[]> iconPixels = new ArrayList<>();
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
        int back = px[(int) Math.round(y + 180 * s) * w + (int) Math.round(x + 178 * s)];
        r.red = (back >> 16 & 255) > 90 && (back >> 16 & 255) > 2 * (back >> 8 & 255);
        r.limit = sign(x + 94 * s, y + 96 * s, 68 * s);
        r.speed = text(area(x + 170 * s, y + 40 * s, x + 345 * s, y + 108 * s), false);
        r.sign = sign(x + 95 * s, y + 272 * s, 42 * s);
        r.signDistance = text(area(x + 12 * s, y + 317 * s, x + 176 * s, y + 362 * s), false);
        r.camera = sign(x + 261 * s, y + 272 * s, 42 * s);
        r.cameraDistance = text(area(x + 182 * s, y + 317 * s, x + 345 * s, y + 362 * s), false);
        r.worst = worst;
        return r;
    }

    /**
     * The divider is the only long, flat line that differs from what is above it; it spans the bubble.
     * The bubble background is dark normally and red over the limit, so only contrast is used.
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
                        int x0 = x - run;
                        double s = run / 357.0;
                        int top = (int) Math.round(y - 194 * s);
                        if (top < 0 || top + 391 * s > h) return null;
                        return new int[] {x0, top, x};
                    }
                    run = 0;
                }
            }
        }
        return null;
    }

    private static int[] area(double x0, double y0, double x1, double y1) {
        return new int[] {(int) Math.round(x0), (int) Math.round(y0),
                (int) Math.round(x1), (int) Math.round(y1)};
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
            else if (Math.abs(r - g) < 20 && Math.abs(g - b) < 20 && r > 100) grey++;
        }
        if (red >= 40) {
            double q = radius * 0.80 * 0.72;
            String t = text(area(cx - q * 1.2, cy - q * 0.6, cx + q * 1.2, cy + q * 0.6), true);
            if (plausible(t)) return t;
            return icon(cx, cy, radius);
        }
        if (grey >= 40) return "-";
        return "icon";
    }

    /** Posted limits are multiples of 5; anything else is a misread or a picture. */
    private static boolean plausible(String t) {
        if (t.isEmpty() || t.length() > 3) return false;
        for (int i = 0; i < t.length(); i++) if (t.charAt(i) < '0' || t.charAt(i) > '9') return false;
        int n = Integer.parseInt(t);
        return n >= 5 && n <= 130 && n % 5 == 0;
    }

    private String icon(double cx, double cy, double radius) {
        double half = radius * 28 / 42;
        float[] g = new float[IW * IW];
        for (int j = 0; j < IW; j++) {
            for (int i = 0; i < IW; i++) {
                int x0 = (int) Math.round(cx - half + 2 * half * i / IW);
                int x1 = (int) Math.round(cx - half + 2 * half * (i + 1) / IW);
                int y0 = (int) Math.round(cy - half + 2 * half * j / IW);
                int y1 = (int) Math.round(cy - half + 2 * half * (j + 1) / IW);
                int sum = 0;
                int n = 0;
                for (int y = y0; y < y1; y++) {
                    for (int x = x0; x < x1; x++) {
                        sum += luma(px[y * w + x]);
                        n++;
                    }
                }
                g[j * IW + i] = n == 0 ? 0 : sum / (float) n / 255f;
            }
        }
        String best = "icon";
        double bestDiff = 0.10;
        for (int k = 0; k < iconNames.size(); k++) {
            double sum = 0;
            for (int i = 0; i < g.length; i++) sum += Math.abs(g[i] - iconPixels.get(k)[i]);
            if (sum / g.length < bestDiff) {
                bestDiff = sum / g.length;
                best = iconNames.get(k);
            }
        }
        return best;
    }

    /** Columns of ink become glyphs; each is matched against the templates. */
    private String text(int[] a, boolean darkInk) {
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
