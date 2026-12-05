package vn.cardroid;

import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import javax.imageio.ImageIO;

/** The uid-capture search: crop or full screen, judging a frame where the bubble may be anywhere. */
final class SearchTest {
    private static final int BACKDROP = 0xFF050A0F;
    private static final int W = 1080;
    private static final int H = 2340;

    private SearchTest() {
    }

    private static boolean contains(int[] outer, int[] inner) {
        return outer[0] <= inner[0] && outer[1] <= inner[1] && outer[2] >= inner[2] && outer[3] >= inner[3];
    }

    static void run() {
        Check.test("regionCropAroundBox", () -> {
            int[][] boxes = {{300, 800, 657, 1000}, {20, 800, 377, 1000}, {700, 800, 1057, 1000},
                    {300, 5, 657, 205}, {300, 2140, 657, 2335}, {200, 600, 736, 900}, {100, 600, 814, 1000}};
            for (int[] box : boxes) {
                int[] r = Search.region(box, 0, W, H);
                int[] want = {Math.max(0, box[0]), Math.max(0, box[1]), Math.min(W, box[2]), Math.min(H, box[3])};
                Check.ok("crop holds the box " + Arrays.toString(box), contains(r, want));
                Check.ok("crop is on the screen", r[0] >= 0 && r[1] >= 0 && r[2] <= W && r[3] <= H);
                Check.ok("crop is smaller than the screen", !Search.full(r, W, H));
                int extra = PatchArea.extra(box);
                Check.ok("crop holds the in-force column", r[2] >= Math.min(W, box[2] + extra));
            }
        });
        Check.test("regionFullWhenLost", () -> {
            Check.eq("no box", Arrays.toString(Search.region(null, 0, W, H)), "[0, 0, 1080, 2340]");
            Check.eq("missed", Arrays.toString(Search.region(new int[] {300, 800, 657, 1000}, 1, W, H)),
                    "[0, 0, 1080, 2340]");
            Check.ok("full", Search.full(Search.region(null, 0, W, H), W, H));
        });
        Check.test("aroundGapGrowsWithBox", () -> {
            Check.eq("small", Search.gap(new int[] {0, 0, 300, 200}), 4);
            Check.eq("100%", Search.gap(new int[] {0, 0, 700, 385}), 6);
            Check.eq("200%", Search.gap(new int[] {0, 0, 700, 770}), 12);
            int[][] boxes = {{300, 800, 685, 1185}, {100, 600, 870, 1370}, {372, 1283, 1075, 2053}};
            for (int[] box : boxes) {
                int[] px = backdrop();
                Check.ok("clean", Search.around(px, W, H, box, BACKDROP));
                for (int d = 1; d <= box[3] - box[1] - 1 && d <= 6; d++) {
                    for (int x = box[0]; x < box[2]; x++) {
                        px[(box[1] - d) * W + x] = 0xFFFFFFFF;
                        px[(box[3] + d - 1) * W + x] = 0xFFFFFFFF;
                    }
                }
                Check.ok("outline outside " + Arrays.toString(box), Search.around(px, W, H, box, BACKDROP));
            }
        });
        Check.test("aroundRejectsForeignPixels", () -> {
            int[][] boxes = {{300, 800, 685, 1185}, {100, 600, 870, 1370}, {300, 800, 600, 1000}};
            for (int[] box : boxes) {
                int gap = Search.gap(box);
                for (int off : new int[] {gap, gap + 4, gap + 6}) {
                    int[] px = backdrop();
                    row(px, box, box[1] - off - 2);
                    Check.ok("above +" + off, !Search.around(px, W, H, box, BACKDROP));
                    px = backdrop();
                    row(px, box, box[3] + off);
                    Check.ok("below +" + off, !Search.around(px, W, H, box, BACKDROP));
                }
                int[] px = backdrop();
                px[(box[3] + gap) * W + box[0]] = 0xFFFFFFFF;
                Check.ok("single pixel", !Search.around(px, W, H, box, BACKDROP));
            }
        });
        Check.test("meterLine", () -> {
            Search.Meter m = new Search.Meter();
            m.add(false, 2_000_000);
            m.add(false, 4_000_000);
            m.add(true, 10_000_000);
            Check.eq("line", m.line(), "cpu crop n=2 avg=3000us max=4000us | full n=1 avg=10000us max=10000us");
            Check.eq("empty", new Search.Meter().line(), "cpu crop n=0 avg=0us max=0us | full n=0 avg=0us max=0us");
        });
    }

    private static void row(int[] px, int[] box, int y) {
        for (int r = y; r < y + 2; r++) {
            for (int x = box[0]; x < box[2]; x++) px[r * W + x] = 0xFFFFFFFF;
        }
    }

    private static int[] backdrop() {
        int[] px = new int[W * H];
        Arrays.fill(px, BACKDROP);
        return px;
    }

    private static int[] paste(int[] screen, BufferedImage img, int x0, int y0) {
        for (int y = 0; y < img.getHeight(); y++) {
            for (int x = 0; x < img.getWidth(); x++) screen[(y0 + y) * W + x0 + x] = img.getRGB(x, y) | 0xFF000000;
        }
        return screen;
    }

    static void runGolden(String goldenDir, String templates) throws Exception {
        Reader reader = new Reader(Files.readAllLines(Path.of(templates), StandardCharsets.UTF_8).toArray(new String[0]));
        File dir = new File(goldenDir, "bubble");
        BufferedImage img = ImageIO.read(new File(dir, "real-01-normal-60-0kmh-50-none.png"));
        BufferedImage red = ImageIO.read(new File(dir, "real-02-red-60-61kmh-50-none.png"));
        Check.test("judgeBubbleAnywhere", () -> {
            for (BufferedImage frame : new BufferedImage[] {img, red}) {
                int[] own = new int[frame.getWidth() * frame.getHeight()];
                frame.getRGB(0, 0, frame.getWidth(), frame.getHeight(), own, 0, frame.getWidth());
                Reader.Result want = reader.read(own, frame.getWidth(), frame.getHeight());
                Check.ok("golden frame reads", want != null && want.found);
                int[][] spots = {{0, 0}, {W - frame.getWidth(), H - frame.getHeight()}, {200, 500}, {0, H - frame.getHeight()},
                        {W - frame.getWidth(), 0}, {100, 300}, {150, 900}};
                for (int[] at : spots) {
                    int[] px = paste(backdrop(), frame, at[0], at[1]);
                    Search.Judged j = Search.judge(reader, px, W, H, BACKDROP);
                    Check.eq("state at " + Arrays.toString(at), j.state, "ok");
                    if (j.result == null) continue;
                    Check.eq("limit", j.result.limit, want.limit);
                    Check.eq("speed", j.result.speed, want.speed);
                    Check.eq("sign", j.result.sign, want.sign);
                    Check.eq("box x", j.result.box[0], want.box[0] + at[0]);
                    Check.eq("box y", j.result.box[1], want.box[1] + at[1]);
                }
            }
        });
        Check.test("judgeMapScreenNotBubble", () -> {
            int[] px = new int[W * H];
            for (int y = 0; y < H; y++) {
                for (int x = 0; x < W; x++) {
                    int v = (x / 37 + y / 53) % 3;
                    px[y * W + x] = 0xFF000000 | (v == 0 ? 0xE8E4DA : v == 1 ? 0xA9C8E8 : 0x7FB069) + (x * 7 + y * 3) % 5;
                }
            }
            Check.ok("map is not ok", !Search.judge(reader, px, W, H, BACKDROP).state.equals("ok"));
            int[] blank = backdrop();
            Check.eq("only backdrop", Search.judge(reader, blank, W, H, BACKDROP).state, "nobubble");
        });
        Check.test("judgeShownWhenRejected", () -> {
            int[] ref = new int[img.getWidth() * img.getHeight()];
            img.getRGB(0, 0, img.getWidth(), img.getHeight(), ref, 0, img.getWidth());
            Reader.Result own = reader.read(ref, img.getWidth(), img.getHeight());
            int[] px = paste(backdrop(), img, 300, 900);
            int y = 900 + own.box[1] - 8;
            for (int x = 300 + own.box[0]; x < 300 + own.box[2]; x += 3) px[y * W + x] = 0xFFFFFFFF;
            Search.Judged j = Search.judge(reader, px, W, H, BACKDROP);
            Check.eq("rejected", j.state, "nobackdrop");
            Check.ok("but shown", j.shown);
            Check.ok("blank is not shown", !Search.judge(reader, backdrop(), W, H, BACKDROP).shown);
        });
        Check.test("judgeCoveredBubble", () -> {
            int[] ref = new int[img.getWidth() * img.getHeight()];
            img.getRGB(0, 0, img.getWidth(), img.getHeight(), ref, 0, img.getWidth());
            Reader.Result own = reader.read(ref, img.getWidth(), img.getHeight());
            int ox = 300;
            int oy = 900;
            for (int dy : new int[] {-8, own.box[3] - own.box[1] + 8}) {
                int[] px = paste(backdrop(), img, ox, oy);
                int y = oy + own.box[1] + dy;
                for (int x = ox + own.box[0]; x < ox + own.box[2]; x += 3) px[y * W + x] = 0xFFFFFFFF;
                Search.Judged j = Search.judge(reader, px, W, H, BACKDROP);
                Check.ok("covered beside the bubble is not ok (" + dy + ")", !j.state.equals("ok"));
            }
            // A cell overdrawn: never a number.
            int[] px = paste(backdrop(), img, ox, oy);
            int cy = oy + own.box[1] + 10;
            for (int y = cy; y < cy + (own.box[3] - own.box[1]) / 2 - 10; y++) {
                for (int x = ox + own.box[0]; x < ox + (own.box[0] + own.box[2]) / 2; x++) px[y * W + x] = 0xFFC0C0C0;
            }
            Search.Judged j = Search.judge(reader, px, W, H, BACKDROP);
            Check.ok("overdrawn cell gives no clear number", !j.state.equals("ok") || j.result.limit.equals("?")
                    || j.result.limit.startsWith("x") || !j.result.limit.equals(own.limit));
        });
    }
}
