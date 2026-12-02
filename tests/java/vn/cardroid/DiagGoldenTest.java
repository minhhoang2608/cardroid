package vn.cardroid;

import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;

/** The diagnostics entry for a real reader result on a golden frame. */
final class DiagGoldenTest {
    private DiagGoldenTest() {
    }

    static void run(String goldenDir, String templates) throws Exception {
        Reader reader = new Reader(Files.readAllLines(Path.of(templates), StandardCharsets.UTF_8).toArray(new String[0]));
        BufferedImage img = ImageIO.read(new File(goldenDir, "bubble/synthetic-unknown-picture.png"));
        int w = img.getWidth();
        int h = img.getHeight();
        Reader.Result r = reader.read(img.getRGB(0, 0, w, h, null, 0, w), w, h);
        Check.test("diag golden unknown picture", () -> {
            String[] d = Diag.describe(r);
            Check.eq("result", d[0], "?");
            Check.eq("reason", d[1], "hình không khớp");
        });
        BufferedImage ok = ImageIO.read(new File(goldenDir, "bubble/real-01-normal-60-0kmh-50-none.png"));
        Reader.Result r2 = reader.read(ok.getRGB(0, 0, ok.getWidth(), ok.getHeight(), null, 0, ok.getWidth()), ok.getWidth(), ok.getHeight());
        Check.test("diag golden clear", () -> Check.eq("reason", Diag.describe(r2)[1], ""));
    }
}
