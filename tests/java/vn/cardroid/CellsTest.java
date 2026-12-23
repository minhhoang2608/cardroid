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
                Check.ok("not shown", camera() == null);
                Check.eq("other", other().at, (120 - (lim + 1)) + " m");
            });
            Check.test("cells: fresh up to " + lim + " seconds at " + speed, () -> {
                fresh();
                for (long t = 0; t <= lim; t++) {
                    read("300m", speed, t, false);
                    Check.eq("shown at " + t, camera().at, "300 m");
                }
            });
            Check.test("cells: exact edge at " + speed, () -> {
                fresh();
                cells.read(board, "-", "", null, "camera", "300m", null, null, null, Cells.number(speed), 0);
                cells.read(board, "-", "", null, "camera", "300m", null, null, null, Cells.number(speed), lim * 1000L);
                Check.ok("shown at the limit", camera() != null);
                cells.read(board, "-", "", null, "camera", "300m", null, null, null, Cells.number(speed), lim * 1000L + 1);
                Check.ok("gone 1 ms later", camera() == null);
            });
            Check.test("cells: back at once when the distance changes at " + speed, () -> {
                fresh();
                for (long t = 0; t <= lim + 2; t++) read("300m", speed, t, false);
                Check.ok("gone first", camera() == null);
                read("250m", speed, lim + 3, false);
                Check.eq("back", camera().at, "250 m");
            });
            Check.test("cells: in force always shown at " + speed, () -> {
                fresh();
                int[] pic = new int[Kinds.PIC * Kinds.PIC];
                for (long t = 0; t <= 30; t++) {
                    cells.read(board, "-", "", null, "-", "", null, new String[] {"f0"}, new int[][] {pic}, Cells.number(speed), t * 1000);
                }
                Check.eq("shown", board.shown().size(), 1);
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
                Check.eq("shown at " + speed, camera().at, "300 m");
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
        });
        Check.test("cells: the phone card keeps the frozen text", () -> {
            fresh();
            for (long t = 0; t <= 7; t++) read("300m", "40", t, false);
            Check.ok("card text", cells.b.endsWith("chưa rõ"));
            Check.eq("card metres unknown", cells.second.metres(), -1);
            Check.ok("the slot leaves it out (5 s at 40 km/h)", camera() == null);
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
                    String at = null;
                    for (Board.Sign s : board.shown()) if ("223 m".equals(s.at)) at = s.at;
                    Check.eq("shown at " + t, at != null, t <= lim);
                }
            });
        }
    }
}
