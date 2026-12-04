package vn.cardroid;

import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.imageio.ImageIO;

/**
 * Runs the Reader over every frame in tests/golden/bubble and compares it with the case's "expected" block.
 * Format: tests/golden/README.md. Only fields present in "expected" are compared.
 */
final class ReaderGoldenTest {
    private ReaderGoldenTest() {
    }

    static void run(String goldenDir, String templates) throws Exception {
        // A fresh Reader per folder keeps the x<n> numbering of each folder independent.
        run(goldenDir, "bubble", templates);
        run(goldenDir, "bubble-sizes", templates);
    }

    private static void run(String goldenDir, String folder, String templates) throws Exception {
        Reader reader = new Reader(Files.readAllLines(Path.of(templates), StandardCharsets.UTF_8).toArray(new String[0]));
        File[] cases = new File(goldenDir, folder).listFiles((d, n) -> n.endsWith(".json"));
        Check.test("golden: cases exist", () -> Check.ok("tests/golden/" + folder + " has cases", cases != null && cases.length > 0));
        if (cases == null) return;
        Arrays.sort(cases);
        for (File c : cases) {
            String json = Files.readString(c.toPath(), StandardCharsets.UTF_8);
            String expected = block(json, "expected");
            File frame = new File(c.getParentFile(), string(json, "frame"));
            BufferedImage img = ImageIO.read(frame);
            int w = img.getWidth();
            int h = img.getHeight();
            Reader.Result r = reader.read(img.getRGB(0, 0, w, h, null, 0, w), w, h);
            Check.test("golden " + folder + "/" + c.getName(), () -> {
                compare(expected, "found", String.valueOf(r.found));
                compare(expected, "red", String.valueOf(r.red));
                compare(expected, "limit", r.limit);
                compare(expected, "speed", r.speed);
                compare(expected, "sign", r.sign);
                compare(expected, "signDistance", r.signDistance);
                compare(expected, "camera", r.camera);
                compare(expected, "cameraDistance", r.cameraDistance);
                if (expected.contains("\"extras\"")) Check.eq("extras", String.join(",", r.extraKinds), String.join(",", array(expected, "extras")));
            });
        }
    }

    private static void compare(String expected, String key, String got) {
        Matcher m = Pattern.compile("\"" + key + "\"\\s*:\\s*(\"([^\"]*)\"|true|false)").matcher(expected);
        if (!m.find()) return;
        Check.eq(key, got, m.group(2) != null ? m.group(2) : m.group(1));
    }

    private static String string(String json, String key) {
        Matcher m = Pattern.compile("\"" + key + "\"\\s*:\\s*\"([^\"]*)\"").matcher(json);
        if (!m.find()) throw new IllegalArgumentException("missing \"" + key + "\"");
        return m.group(1);
    }

    private static String block(String json, String key) {
        int i = json.indexOf("\"" + key + "\"");
        if (i < 0) throw new IllegalArgumentException("missing \"" + key + "\"");
        int start = json.indexOf('{', i);
        int depth = 0;
        for (int j = start; j < json.length(); j++) {
            if (json.charAt(j) == '{') depth++;
            if (json.charAt(j) == '}' && --depth == 0) return json.substring(start, j + 1);
        }
        throw new IllegalArgumentException("unclosed \"" + key + "\"");
    }

    private static List<String> array(String json, String key) {
        Matcher m = Pattern.compile("\"" + key + "\"\\s*:\\s*\\[([^\\]]*)\\]").matcher(json);
        List<String> out = new ArrayList<>();
        if (!m.find()) return out;
        Matcher s = Pattern.compile("\"([^\"]*)\"").matcher(m.group(1));
        while (s.find()) out.add(s.group(1));
        return out;
    }
}
