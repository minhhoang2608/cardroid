package vn.cardroid;

/** Tap: the touchscreen read from its input device and the double tap (#72). */
final class TapTest {
    private TapTest() {
    }

    private static final String LP = "add device 1: /dev/input/event2\n  name:     \"mtk-pmic-keys\"\n  events:\n    KEY (0001): KEY_POWER\n"
            + "add device 2: /dev/input/event7\n  name:     \"sec_touchscreen\"\n  events:\n    KEY (0001): BTN_TOUCH\n"
            + "    ABS (0003): ABS_MT_SLOT           : value 0, min 0, max 9, fuzz 0, flat 0, resolution 0\n"
            + "                ABS_MT_POSITION_X     : value 0, min 0, max 4095, fuzz 0, flat 0, resolution 0\n"
            + "                ABS_MT_POSITION_Y     : value 0, min 0, max 8190, fuzz 0, flat 0, resolution 0\n"
            + "  input props:\n    INPUT_PROP_DIRECT\n"
            + "add device 3: /dev/input/event0\n  name:     \"gpio-keys\"\n  events:\n    KEY (0001): KEY_HOME\n";

    private static String t(double sec) {
        return String.format(java.util.Locale.ROOT, "[%12.6f] /dev/input/event7: ", sec);
    }

    /** Lines of one tap: down at downSec, up at upSec, at raw (x, y) ; raw max 1079x2339 so raw = px. */
    private static String[] tap(double downSec, double upSec, int x, int y) {
        return new String[] {
            t(downSec) + "EV_KEY       BTN_TOUCH            DOWN",
            t(downSec) + "EV_ABS       ABS_MT_POSITION_X    " + String.format("%08x", x),
            t(downSec) + "EV_ABS       ABS_MT_POSITION_Y    " + String.format("%08x", y),
            t(downSec) + "EV_SYN       SYN_REPORT           00000000",
            t(upSec) + "EV_KEY       BTN_TOUCH            UP",
            t(upSec) + "EV_SYN       SYN_REPORT           00000000",
        };
    }

    private static int count(Tap.Gesture g, String[]... taps) {
        int n = 0;
        for (String[] tp : taps) for (String l : tp) if (g.feed(l)) n++;
        return n;
    }

    private static Tap.Gesture px() {
        return new Tap.Gesture(0, 0, 0, 0);
    }

    static void run() {
        Check.test("tapDeviceFoundByName", () -> {
            Tap.Device d = Tap.device(LP);
            Check.eq("path", d.path, "/dev/input/event7");
            Check.eq("maxX", d.maxX, 4095);
            Check.eq("maxY", d.maxY, 8190);
        });
        Check.test("tapDeviceByCapabilities", () -> {
            Tap.Device d = Tap.device(LP.replace("sec_touchscreen", "unnamed_panel"));
            Check.eq("path", d.path, "/dev/input/event7");
        });
        Check.test("tapDeviceMissing", () -> {
            Check.eq("keys only", Tap.device(LP.replace("ABS_MT_POSITION_X", "ABS_X")), null);
            Check.eq("empty", Tap.device(""), null);
            Check.eq("null", Tap.device(null), null);
        });
        Check.test("tapDoubleTap", () -> Check.eq("count", count(px(), tap(10.0, 10.08, 500, 900), tap(10.3, 10.38, 510, 905)), 1));
        Check.test("tapSingleTap", () -> Check.eq("count", count(px(), tap(10.0, 10.08, 500, 900)), 0));
        Check.test("tapSlowSecondTap", () -> Check.eq("count", count(px(), tap(10.0, 10.08, 500, 900), tap(10.53, 10.6, 500, 900)), 0));
        Check.test("tapFarSecondTap", () -> Check.eq("count", count(px(), tap(10.0, 10.08, 500, 900), tap(10.3, 10.38, 750, 900)), 0));
        Check.test("tapLongPress", () -> Check.eq("count", count(px(), tap(10.0, 10.8, 500, 900), tap(11.0, 11.08, 500, 900)), 0));
        Check.test("tapSwipe", () -> {
            Tap.Gesture g = px();
            String[] first = tap(10.0, 10.08, 500, 900);
            String[] swipe = {
                t(10.3) + "EV_KEY       BTN_TOUCH            DOWN",
                t(10.3) + "EV_ABS       ABS_MT_POSITION_X    " + String.format("%08x", 500),
                t(10.3) + "EV_ABS       ABS_MT_POSITION_Y    " + String.format("%08x", 900),
                t(10.3) + "EV_SYN       SYN_REPORT           00000000",
                t(10.34) + "EV_ABS       ABS_MT_POSITION_X    " + String.format("%08x", 800),
                t(10.34) + "EV_SYN       SYN_REPORT           00000000",
                t(10.38) + "EV_KEY       BTN_TOUCH            UP",
            };
            Check.eq("count", count(g, first, swipe), 0);
        });
        Check.test("tapTripleCountsOnce", () -> Check.eq("count", count(px(), tap(10.0, 10.08, 500, 900), tap(10.3, 10.38, 500, 900),
                tap(10.6, 10.68, 500, 900)), 1));
        Check.test("tapSecondFingerCancels", () -> {
            Tap.Gesture g = px();
            String[] second = tap(10.3, 10.38, 500, 900);
            String[] withSlot = new String[second.length + 1];
            withSlot[0] = second[0];
            withSlot[1] = t(10.31) + "EV_ABS       ABS_MT_SLOT          00000001";
            System.arraycopy(second, 1, withSlot, 2, second.length - 1);
            Check.eq("count", count(g, tap(10.0, 10.08, 500, 900), withSlot), 0);
        });
        Check.test("tapScaling", () -> {
            // raw 4095 wide = 1080 px: 400 raw = 105 px apart, a double tap; 1000 raw = 264 px apart, not.
            Check.eq("near", count(new Tap.Gesture(4095, 8190, 1080, 2340), tap(10.0, 10.08, 1000, 2000), tap(10.3, 10.38, 1400, 2000)), 1);
            Check.eq("far", count(new Tap.Gesture(4095, 8190, 1080, 2340), tap(10.0, 10.08, 1000, 2000), tap(10.3, 10.38, 2000, 2000)), 0);
        });
        Check.test("tapReset", () -> {
            Tap.Gesture g = px();
            count(g, tap(10.0, 10.08, 500, 900));
            g.reset();
            Check.eq("count", count(g, tap(10.3, 10.38, 500, 900)), 0);
        });
        Check.test("tapGarbageLines", () -> {
            Tap.Gesture g = px();
            Check.ok("garbage", !g.feed("hello") && !g.feed("") && !g.feed(null) && !g.feed("EV_KEY BTN_TOUCH"));
            Check.eq("count", count(g, tap(10.0, 10.08, 500, 900), new String[] {"junk"}, tap(10.3, 10.38, 500, 900)), 1);
        });
    }
}
