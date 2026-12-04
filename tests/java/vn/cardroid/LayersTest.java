package vn.cardroid;

/** The uid lookup and the blend onto the backdrop. */
final class LayersTest {
    private static final int BD = 0xFF050A0F;

    private LayersTest() {
    }

    static void run() {
        Check.test("uid: parsesVietmapLine", () -> {
            Check.eq("uid", Layers.uid("package:vn.vietmap.live uid:10234\n", "vn.vietmap.live"), 10234);
            Check.eq("among others", Layers.uid("package:a uid:1\npackage:vn.vietmap.live uid:10234\n", "vn.vietmap.live"), 10234);
        });
        Check.test("uid: missingPackageIsMinusOne", () -> {
            Check.eq("empty", Layers.uid("", "vn.vietmap.live"), -1);
            Check.eq("other", Layers.uid("package:com.x uid:10001\n", "vn.vietmap.live"), -1);
            Check.eq("no number", Layers.uid("package:vn.vietmap.live uid:\n", "vn.vietmap.live"), -1);
        });
        Check.test("uid: prefixPackageIgnored", () -> {
            Check.eq("live2", Layers.uid("package:vn.vietmap.live2 uid:10300\n", "vn.vietmap.live"), -1);
        });
        Check.test("uid: garbageIsMinusOne", () -> {
            Check.eq("garbage", Layers.uid("Error: cmd failed\n\u0000??", "vn.vietmap.live"), -1);
            Check.eq("null", Layers.uid(null, "vn.vietmap.live"), -1);
        });
        Check.test("composite: transparentIsBackdrop", () -> {
            int[] px = {0x00FFFFFF, 0x00000000};
            Layers.composite(px, BD);
            Check.eq("0", px[0], BD);
            Check.eq("1", px[1], BD);
        });
        Check.test("composite: opaqueUnchanged", () -> {
            int[] px = {0xFF123456};
            Layers.composite(px, BD);
            Check.eq("px", px[0], 0xFF123456);
        });
        Check.test("composite: halfAlphaBlends", () -> {
            int[] px = {0x80FFFFFF};
            Layers.composite(px, BD);
            int r = (255 * 128 + 5 * 127 + 127) / 255;
            int g = (255 * 128 + 10 * 127 + 127) / 255;
            int b = (255 * 128 + 15 * 127 + 127) / 255;
            Check.eq("px", px[0], 0xFF000000 | r << 16 | g << 8 | b);
        });
        Check.test("composite: alphaAlwaysOpaque", () -> {
            int[] px = {0x01FF0000, 0x7F00FF00, 0xFE0000FF, 0x00123456};
            Layers.composite(px, BD);
            for (int p : px) Check.eq("alpha", p >>> 24, 255);
        });
    }
}
