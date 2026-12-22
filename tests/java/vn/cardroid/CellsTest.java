package vn.cardroid;

import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;

/** Cells end to end: the reading strings, through Cells, to the board the slot draws (#28). */
final class CellsTest {
    private static Board board;
    private static Cells cells;

    private CellsTest() {
    }

    private static void fresh() {
        board = new Board();
        cells = new Cells();
    }

    /** A camera cell at the given distance, plus a second cell (sign 50) that keeps changing when moving is true. */
    private static void read(String camDistance, String speed, long t, boolean second) {
        cells.read(board, second ? "50" : "-", second ? (120 - t) + "m" : "", null, "camera", camDistance, null, null, null,
                Cells.number(speed), t * 1000);
    }

    private static Board.Sign camera() {
        for (Board.Sign s : board.shown()) if (s.kind.equals("camera")) return s;
        return null;
    }

    private static Board.Sign other() {
        for (Board.Sign s : board.shown()) if (s.kind.equals("50")) return s;
        return null;
    }

    /** Seconds after which a frozen distance is stale: 5 s from 15 km/h, 10 s while crawling. */
    private static int limit(String speed) {
        return Integer.parseInt(speed) >= 15 ? 5 : 10;
    }

    static void run() {
        Check.test("cells: a limit misread as a picture is held", () -> {
            Cells.Field f = new Cells.Field();
            Check.eq("read", f.set(Cells.limit("100"), 0), "100");
            Check.eq("one bad frame", f.set(Cells.limit("x3"), 1_000), "100");
            Check.eq("bad for too long", f.set(Cells.limit("x3"), 2_500), "?");
            Check.eq("none", f.set(Cells.limit("-"), 2_600), "-");
        });
        for (String speed : new String[] {"10", "14", "15", "40"}) {
            int lim = limit(speed);
            Check.test("cells: stale after " + lim + " seconds at " + speed, () -> {
                fresh();
                for (long t = 0; t <= lim + 1; t++) read("300m", speed, t, true);
                Board.Sign c = camera();
                Check.ok("stale", c.stale);
                Check.eq("label", c.label(), "?");
                Check.eq("alpha", c.alpha(), Board.STALE_ALPHA);
                Check.ok("other not stale", !other().stale);
                Check.eq("other label", other().label(), (120 - (lim + 1)) + " m");
            });
            Check.test("cells: fresh up to " + lim + " seconds at " + speed, () -> {
                fresh();
                for (long t = 0; t <= lim; t++) {
                    read("300m", speed, t, false);
                    Check.eq("label at " + t, camera().label(), "300 m");
                    Check.eq("alpha at " + t, camera().alpha(), 255);
                    Check.ok("not stale at " + t, !camera().stale);
                }
            });
            Check.test("cells: exact edge at " + speed, () -> {
                fresh();
                cells.read(board, "-", "", null, "camera", "300m", null, null, null, Cells.number(speed), 0);
                cells.read(board, "-", "", null, "camera", "300m", null, null, null, Cells.number(speed), lim * 1000L);
                Check.ok("not stale at the limit", !camera().stale);
                cells.read(board, "-", "", null, "camera", "300m", null, null, null, Cells.number(speed), lim * 1000L + 1);
                Check.ok("stale 1 ms later", camera().stale);
            });
            Check.test("cells: back at once when the distance changes at " + speed, () -> {
                fresh();
                for (long t = 0; t <= lim + 2; t++) read("300m", speed, t, false);
                Check.ok("stale first", camera().stale);
                read("250m", speed, lim + 3, false);
                Check.eq("label", camera().label(), "250 m");
                Check.eq("alpha", camera().alpha(), 255);
            });
            Check.test("cells: in force never dimmed at " + speed, () -> {
                fresh();
                int[] pic = new int[Kinds.PIC * Kinds.PIC];
                for (long t = 0; t <= 30; t++) {
                    cells.read(board, "-", "", null, "-", "", null, new String[] {"f0"}, new int[][] {pic}, Cells.number(speed), t * 1000);
                }
                Check.ok("not stale", !board.shown().get(0).stale);
                Check.eq("alpha", board.shown().get(0).alpha(), 255);
            });
        }
        Check.test("cells: threshold boundary 14 vs 15", () -> {
            Check.eq("14", Board.staleAfter(14), 10_000L);
            Check.eq("15", Board.staleAfter(15), 5_000L);
            Check.eq("40", Board.staleAfter(40), 5_000L);
            Check.eq("6", Board.staleAfter(6), 10_000L);
            for (int speed : new int[] {5, 0, -1}) Check.eq("never at " + speed, Board.staleAfter(speed), -1L);
        });
        Check.test("cells: never stale when slow or speed unknown", () -> {
            for (String speed : new String[] {"5", "0", "?", null}) {
                fresh();
                for (long t = 0; t <= 30; t++) read("300m", speed, t, false);
                Check.ok("not stale at " + speed, !camera().stale);
                Check.eq("label at " + speed, camera().label(), "300 m");
            }
        });
        Check.test("cells: signs in force are never stale", () -> {
            fresh();
            int[] pic = new int[Kinds.PIC * Kinds.PIC];
            for (long t = 0; t <= 30; t++) {
                cells.read(board, "-", "", null, "-", "", null, new String[] {"f0"}, new int[][] {pic}, 40, t * 1000);
            }
            Check.eq("one sign", board.shown().size(), 1);
            Check.ok("in force", board.shown().get(0).inForce);
            Check.ok("not stale", !board.shown().get(0).stale);
            Check.eq("alpha", board.shown().get(0).alpha(), 255);
        });
        Check.test("cells: the phone card keeps the frozen text", () -> {
            fresh();
            for (long t = 0; t <= 7; t++) read("300m", "40", t, false);
            Check.ok("card text", cells.b.endsWith("chưa rõ"));
            Check.eq("card metres unknown", cells.second.metres(), -1);
            Check.eq("slot label is the board rule (5 s at 40 km/h)", camera().label(), "?");
            Check.eq("slot alpha", camera().alpha(), Board.STALE_ALPHA);
        });
    }

    static void runGolden(String goldenDir, String templates) throws Exception {
        Reader reader = new Reader(Files.readAllLines(Path.of(templates), StandardCharsets.UTF_8).toArray(new String[0]));
        BufferedImage img = ImageIO.read(new File(goldenDir, "bubble/real-05-normal-60-58kmh-camera-none.png"));
        int w = img.getWidth();
        int h = img.getHeight();
        Reader.Result r = reader.read(img.getRGB(0, 0, w, h, null, 0, w), w, h);
        for (String speed : new String[] {"10", "14", "15", "40"}) {
            long lim = limit(speed);
            Check.test("cells golden: frame to board at " + speed, () -> {
                fresh();
                Check.eq("camera distance", r.signDistance, "223m");
                for (long t = 0; t <= 12; t++) {
                    cells.read(board, r.sign, r.signDistance, r.signPic, r.camera, r.cameraDistance, r.cameraPic, null, null,
                            Cells.number(speed), t * 1000);
                    Board.Sign c = camera();
                    if (c == null) c = board.shown().get(0);
                    Check.eq("stale at " + t, c.stale, t > lim);
                    Check.eq("label at " + t, c.label(), t > lim ? "?" : "223 m");
                }
            });
        }
    }
}
