package vn.cardroid;

import java.util.Arrays;

/** The patch and capture rect around a found bubble box. */
final class PatchAreaTest {
    private PatchAreaTest() {
    }

    static void run() {
        Check.test("patchArea: rightEdge200", () -> {
            int[] box = {328, 900, 1042, 1720};
            int[] r = PatchArea.of(box, 1080, 2340);
            Check.eq("left", r[0], 328 - 180);
            Check.eq("top", r[1], 900 - 48);
            Check.eq("bottom", r[3], 1720 + 48);
            Check.eq("right clamped", r[2], 1080);
            Check.eq("extra", PatchArea.extra(box), 300);
            Check.eq("widened clamped", PatchArea.widened(r, 300, 1080)[2], 1080);
        });
        Check.test("patchArea: clampedTopLeft", () -> {
            int[] r = PatchArea.of(new int[] {10, 5, 367, 415}, 1080, 2340);
            Check.eq("left", r[0], 0);
            Check.eq("top", r[1], 0);
        });
        Check.test("patchArea: defaultSpotUnchanged", () -> {
            int[] box = {100, 500, 457, 910};
            int[] r = PatchArea.of(box, 1080, 2340);
            Check.eq("rect", Arrays.toString(r), Arrays.toString(new int[] {10, 476, 519, 934}));
            Check.eq("widened", PatchArea.widened(r, PatchArea.extra(box), 1080)[2], 519 + 150);
            Check.eq("small box same as 100 %", Arrays.toString(PatchArea.of(new int[] {100, 500, 400, 910}, 1080, 2340)),
                    Arrays.toString(new int[] {10, 476, 462, 934}));
            Check.ok("near", PatchArea.near(new int[] {0, 0, 10, 10}, new int[] {3, 3, 12, 8}));
            Check.ok("not near", !PatchArea.near(new int[] {0, 0, 10, 10}, new int[] {4, 0, 10, 10}));
        });
        Check.test("patchArea: captureIsRectOnly", () -> {
            int[] on = {10, 476, 519, 934};
            Check.eq("on screen is unchanged", Arrays.toString(PatchArea.clamp(on, 1080, 2340)), Arrays.toString(on));
            int[] c = PatchArea.clamp(new int[] {-5, -5, 1200, 2400}, 1080, 2340);
            Check.eq("never larger", Arrays.toString(c), Arrays.toString(new int[] {0, 0, 1080, 2340}));
        });
    }
}
