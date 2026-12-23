package vn.cardroid;

import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;

/**
 * The red bubble as captured on Android 16 (#104): its 3 px side borders are brighter than the divider they
 * cross, so the box comes out a few pixels too narrow. An empty cell must still be read as empty.
 */
final class RedBorderTest {
    private RedBorderTest() {
    }

    private static final int W = 700;
    /** The bubble's edges in the golden frames, and the rows its divider covers. */
    private static final int LEFT = 71;
    private static final int RIGHT = 428;
    /** The divider's colour, and the colour of the border where the divider crosses it, as captured. */
    private static final int LINE = 0xFFAB6967;
    private static final int CROSSING = 0xFFC9706B;

    /** A golden frame with the divider and its two ends in the captured colours. */
    private static int[] frame(String golden, String name) throws Exception {
        BufferedImage img = ImageIO.read(new File(golden, "bubble/" + name + ".png"));
        int[] px = img.getRGB(0, 0, W, img.getHeight(), null, 0, W);
        for (int y = 566; y <= 573; y++) {
            int middle = px[y * W + 249];
            if (Reader.luma(middle) - Reader.luma(px[560 * W + 249]) < 30) continue;
            for (int x = LEFT; x < RIGHT; x++) px[y * W + x] = x < LEFT + 3 || x >= RIGHT - 3 ? CROSSING : LINE;
        }
        return px;
    }

    static void run(String golden, String templates) throws Exception {
        String[] lines = Files.readAllLines(Path.of(templates), StandardCharsets.UTF_8).toArray(new String[0]);
        int[] empty = frame(golden, "real-03-red-60-77kmh-none-none");
        int[] camera = frame(golden, "real-04-red-60-92kmh-camera-none");
        int[] turn = frame(golden, "real-18-red-60-77kmh-turnnoRightTurn-camera");
        Check.test("red border: empty cells", () -> {
            Reader.Result r = new Reader(lines).read(empty, W, empty.length / W);
            Check.ok("red", r.red);
            Check.ok("the narrow box this is about", r.box[2] - r.box[0] < RIGHT - LEFT);
            Check.eq("limit", r.limit, "60");
            Check.eq("speed", r.speed, "77");
            Check.eq("sign", r.sign, "-");
            Check.eq("camera", r.camera, "-");
            Board board = new Board();
            new Cells().read(board, r.sign, r.signDistance, r.signPic, r.camera, r.cameraDistance, r.cameraPic, null, null, 77, 0);
            Check.eq("empty board", board.shown().size(), 0);
        });
        Check.test("red border: warnings stay", () -> {
            Reader.Result r = new Reader(lines).read(camera, W, camera.length / W);
            Check.eq("camera ahead", r.sign + " " + r.signDistance, "camera 382m");
            Check.eq("nothing after it", r.camera, "-");
            r = new Reader(lines).read(turn, W, turn.length / W);
            Check.eq("turn", r.sign + " " + r.signDistance, "turn_noRightTurn 131m");
            Check.eq("camera", r.camera + " " + r.cameraDistance, "camera 250m");
        });
        Check.test("red border: a grey ring with a distance is no empty cell", () -> {
            // The distance text of the turn sign under the empty cell's ring: something is ahead, so it is not dropped.
            int[] px = empty.clone();
            for (int y = 692; y < 737; y++) for (int x = 84; x < 247; x++) px[y * W + x] = turn[y * W + x];
            Reader.Result r = new Reader(lines).read(px, W, px.length / W);
            Check.eq("distance", r.signDistance, "131m");
            Check.ok("still shown", !"-".equals(r.sign));
        });
    }
}
