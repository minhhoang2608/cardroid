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
    private static void read(String camDistance, long t, boolean second) {
        cells.read(board, second ? "50" : "-", second ? (120 - t) + "m" : "", null, "camera", camDistance, null, null, null,
                t * 1000);
    }

    private static Board.Sign camera() {
        for (Board.Sign s : board.shown()) if (s.kind.equals("camera")) return s;
        return null;
    }

    private static Board.Sign other() {
        for (Board.Sign s : board.shown()) if (s.kind.equals("50")) return s;
        return null;
    }

    static void run() {
        Check.test("cells: a limit misread as a picture is held", () -> {
            Cells.Field f = new Cells.Field();
            Check.eq("read", f.set(Cells.limit("100"), 0), "100");
            Check.eq("one bad frame", f.set(Cells.limit("x3"), 1_000), "100");
            Check.eq("bad for too long", f.set(Cells.limit("x3"), 2_500), "?");
            Check.eq("none", f.set(Cells.limit("-"), 2_600), "-");
        });
        Check.test("cells: a still distance is shown as it is", () -> {
            fresh();
            for (long t = 0; t <= 120; t++) {
                read("300m", t, t <= 100);
                Check.eq("slot at " + t, camera().at, "300 m");
                Check.ok("card at " + t, cells.b.endsWith("300 m"));
                Check.eq("metres at " + t, cells.second.metres(), 300);
                if (t <= 100) Check.eq("other at " + t, other().at, (120 - t) + " m");
            }
        });
        Check.test("cells: a sign in force stays", () -> {
            fresh();
            int[] pic = new int[Kinds.PIC * Kinds.PIC];
            for (long t = 0; t <= 30; t++) {
                cells.read(board, "-", "", null, "-", "", null, new String[] {"f0"}, new int[][] {pic}, t * 1000);
            }
            Check.eq("one sign", board.shown().size(), 1);
            Check.ok("in force", board.shown().get(0).inForce);
        });
    }

    static void runGolden(String goldenDir, String templates) throws Exception {
        Reader reader = new Reader(Files.readAllLines(Path.of(templates), StandardCharsets.UTF_8).toArray(new String[0]));
        BufferedImage img = ImageIO.read(new File(goldenDir, "bubble/real-05-normal-60-58kmh-camera-none.png"));
        int w = img.getWidth();
        int h = img.getHeight();
        Reader.Result r = reader.read(img.getRGB(0, 0, w, h, null, 0, w), w, h);
        Check.test("cells golden: frame to board", () -> {
            fresh();
            Check.eq("camera distance", r.signDistance, "223m");
            for (long t = 0; t <= 12; t++) {
                cells.read(board, r.sign, r.signDistance, r.signPic, r.camera, r.cameraDistance, r.cameraPic, null, null,
                        t * 1000);
                Check.eq("at " + t, board.shown().get(0).at, "223 m");
            }
        });
    }
}
