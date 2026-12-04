package vn.cardroid;

import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import javax.imageio.ImageIO;

/** Edits of golden frames in memory only (never saved): the bubble anywhere on a full screen, cut off or masked. */
final class ReaderSizesTest {
    private ReaderSizesTest() {
    }

    private static int[] load(File f) throws Exception {
        BufferedImage img = ImageIO.read(f);
        return img.getRGB(0, 0, img.getWidth(), img.getHeight(), null, 0, img.getWidth());
    }

    private static File first(String dir, String prefix) {
        File[] f = new File(dir).listFiles((d, n) -> n.startsWith(prefix) && n.endsWith(".png"));
        Arrays.sort(f);
        return f[0];
    }

    private static boolean number(String s) {
        return s.matches("[0-9]+m?");
    }

    static void run(String golden, String templates) throws Exception {
        String[] lines = Files.readAllLines(Path.of(templates), StandardCharsets.UTF_8).toArray(new String[0]);
        int[] big = load(first(golden + "/bubble-sizes", "real-27"));
        int[] mid = load(first(golden + "/bubble-sizes", "real-26"));
        int[] small = load(first(golden + "/bubble-sizes", "real-25"));
        int w = 1080;
        int h = 2340;

        Check.test("sizes: scale from the borders at 100/150/200 %", () -> {
            Reader.Result a = new Reader(lines).read(small, w, h);
            Reader.Result b = new Reader(lines).read(mid, w, h);
            Reader.Result c = new Reader(lines).read(big, w, h);
            Check.ok("found all", a.found && b.found && c.found);
            double sa = (a.box[2] - a.box[0]) / 357.0;
            double sb = (b.box[2] - b.box[0]) / 357.0;
            double sc = (c.box[2] - c.box[0]) / 357.0;
            Check.ok("scale 1", Math.abs(sa - 1) < 0.04);
            Check.ok("scale 1.5", Math.abs(sb - 1.5) < 0.06);
            Check.ok("scale 2", Math.abs(sc - 2) < 0.08);
        });

        Check.test("sizes: patch covers the found box and stays on the screen", () -> {
            for (int[] f : new int[][] {small, mid, big}) {
                Reader.Result r = new Reader(lines).read(f, w, h);
                int[] p = PatchArea.of(r.box, w, h);
                int[] wide = PatchArea.widened(p, PatchArea.extra(r.box), w);
                Check.ok("covers box", p[0] <= r.box[0] && p[1] <= r.box[1] && p[3] >= r.box[3]
                        && p[2] >= Math.min(w, r.box[2]));
                Check.ok("on screen", p[0] >= 0 && p[1] >= 0 && wide[2] <= w && p[3] <= h);
            }
        });

        Check.test("sizes: a 100 % bubble moved anywhere reads the same", () -> {
            int[][] spots = {{0, 100}, {300, 900}, {500, 1500}, {700, 1900}, {720, 300}};
            for (int[] spot : spots) {
                int[] f = new int[w * h];
                Arrays.fill(f, 0xFF050A0F);
                // The 100 % bubble body lies at x 700..1064, y 838..1248 in the source frame.
                for (int y = 0; y < 410; y++) {
                    for (int x = 0; x < 364; x++) f[(spot[1] + y) * w + spot[0] + x] = small[(838 + y) * w + 700 + x];
                }
                Reader.Result r = new Reader(lines).read(f, w, h);
                String at = spot[0] + "," + spot[1];
                Check.ok("found at " + at, r.found);
                Check.eq("limit at " + at, r.limit, "60");
                Check.eq("speed at " + at, r.speed, "0");
                Check.eq("sign at " + at, r.sign, "50");
                Check.eq("distance at " + at, r.signDistance, "134m");
            }
        });

        Check.test("sizes: button outlines on a full screen are not a bubble", () -> {
            int[] f = new int[w * h];
            Arrays.fill(f, 0xFF050A0F);
            for (int y = 1600; y < 1700; y++) {
                for (int x = 40; x < 1040; x++) {
                    boolean edge = y < 1604 || y >= 1696 || x < 44 || x >= 1036;
                    f[y * w + x] = edge ? 0xFFCCCCCC : 0xFF1B3A5C;
                }
            }
            Check.ok("not found", !new Reader(lines).read(f, w, h).found);
        });

        Check.test("sizes: a masked limit cell is never a number", () -> {
            int[] f = big.clone();
            // The limit cell at 200 %: centre about (x0 + 188, top + 192); paint it the bubble colour.
            Reader.Result ok = new Reader(lines).read(big, w, h);
            int cx = ok.box[0] + 188;
            int cy = ok.box[1] + 192;
            for (int y = cy - 80; y < cy + 80; y++) for (int x = cx - 80; x < cx + 80; x++) f[y * w + x] = 0xFF11161F;
            Reader.Result r = new Reader(lines).read(f, w, h);
            Check.ok("found", r.found);
            Check.ok("limit not a number: " + r.limit, !number(r.limit));
            Check.eq("sign still read", r.sign, "50");
        });

        Check.test("sizes: a masked digit of the distance is not a clean number", () -> {
            Reader.Result ok = new Reader(lines).read(big, w, h);
            int[] f = big.clone();
            int x0 = ok.box[0] + 200;
            int y0 = ok.box[1] + 634;
            for (int y = y0; y < y0 + 90; y++) for (int x = x0 - 120; x < x0 - 40; x++) f[y * w + x] = 0xFF11161F;
            Reader.Result r = new Reader(lines).read(f, w, h);
            Check.ok("distance never the full 134m: " + r.signDistance, !r.signDistance.equals("134m"));
        });

        Check.test("sizes: a cut-off right column reads ? and never half a number", () -> {
            Reader.Result ok = new Reader(lines).read(big, w, h);
            int cut = ok.box[0] + 560;
            int[] g = new int[cut * h];
            for (int y = 0; y < h; y++) System.arraycopy(big, y * w, g, y * cut, cut);
            Reader.Result r = new Reader(lines).read(g, cut, h);
            Check.ok("found", r.found);
            Check.ok("speed " + r.speed, r.speed.equals("?"));
            Check.ok("camera " + r.camera, r.camera.equals("?"));
            Check.ok("camera distance " + r.cameraDistance, r.cameraDistance.equals("?"));
        });
    }
}
