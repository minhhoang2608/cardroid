package vn.cardroid;

import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;

/** Vietmap's "?" stand-in sign never reaches the slot, on the dark and on the red bubble; other signs do. */
final class QuestionTest {
    private QuestionTest() {
    }

    private static final int W = 700;

    private static int[] frame(String golden, String name) throws Exception {
        BufferedImage img = ImageIO.read(new File(golden, "bubble/" + name + ".png"));
        return img.getRGB(0, 0, W, img.getHeight(), null, 0, W);
    }

    /** The middle of the lower left cell, at the same place in both frames used here. */
    private static final int CX = 166;
    private static final int CY = 647;

    /** Copies the round sign in the lower left cell of one frame to the other. */
    private static void copySign(int[] from, int[] to) {
        for (int dy = -42; dy <= 42; dy++) {
            for (int dx = -42; dx <= 42; dx++) {
                if (dx * dx + dy * dy <= 42 * 42) to[(CY + dy) * W + CX + dx] = from[(CY + dy) * W + CX + dx];
            }
        }
    }

    private static Reader.Result shown(Reader reader, int[] px) {
        Reader.Result r = reader.read(px, W, px.length / W);
        reader.dropQuestions(r);
        return r;
    }

    static void run(String golden, String templates) throws Exception {
        String[] lines = Files.readAllLines(Path.of(templates), StandardCharsets.UTF_8).toArray(new String[0]);
        int[] unknown = frame(golden, "synthetic-unknown-picture");
        int[] three = frame(golden, "synthetic-three-signs-in-force-one-unknown");
        int[] red = frame(golden, "real-22-red-80-83kmh-none-none");
        int[] turn = frame(golden, "real-18-red-60-77kmh-turnnoRightTurn-camera");
        Check.test("question sign: cell ahead", () -> {
            Reader.Result r = shown(new Reader(lines), unknown);
            Check.eq("sign", r.sign, "-");
            Check.eq("distance", r.signDistance, "--");
            Check.ok("no picture", r.signPic == null);
            Check.eq("other cell stays", r.camera, "turn_noRightTurnUTurn");
            Check.eq("limit stays", r.limit, "60");
        });
        Check.test("question sign: in force", () -> {
            Reader.Result r = shown(new Reader(lines), three);
            Check.eq("others stay", String.join(",", r.extraKinds), "nopass,noparkstop");
            Check.eq("pictures match", r.extras.size(), 2);
        });
        Check.test("question sign: over the limit", () -> {
            Reader reader = new Reader(lines);
            int[] px = red.clone();
            copySign(unknown, px);
            Check.ok("read as an unknown picture", reader.read(px, W, px.length / W).sign.startsWith("x"));
            Reader.Result r = shown(reader, px);
            Check.ok("red", r.red);
            Check.eq("limit", r.limit, "80");
            Check.eq("sign", r.sign, "-");
            Board board = new Board();
            new Cells().read(board, r.sign, r.signDistance, r.signPic, r.camera, r.cameraDistance, r.cameraPic, null, null, 83, 0);
            Check.eq("empty board", board.shown().size(), 0);
        });
        Check.test("question sign: real signs stay", () -> {
            Reader.Result r = shown(new Reader(lines), turn);
            Check.eq("sign", r.sign, "turn_noRightTurn");
            Check.eq("camera", r.camera, "camera");
        });
        Check.test("question sign: another unknown picture stays", () -> {
            // The same frame with the inside of the sign wiped is no longer Vietmap's "?".
            Reader reader = new Reader(lines);
            int[] px = unknown.clone();
            for (int y = -20; y <= 20; y++) for (int x = -20; x <= 20; x++) px[(CY + y) * W + CX + x] = 0xFF1F6FE0;
            Reader.Result r = shown(reader, px);
            Check.ok("still shown", r.sign.startsWith("x") && r.signPic != null);
        });
    }
}
