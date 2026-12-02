package vn.cardroid;

/** Kinds: which picture names are cameras, numbers, drawn by the app, or kept while in force. */
final class KindsTest {
    private KindsTest() {
    }

    static void run() {
        Check.test("kinds", () -> {
            for (String k : new String[] {"camera", "ai", "redlight", "speedcam"}) {
                Check.ok(k + " is a camera", Kinds.camera(k));
                Check.ok(k + " is drawn by the app", Kinds.drawn(k));
            }
            Check.ok("80 is a number", Kinds.number("80"));
            Check.ok("80 is drawn", Kinds.drawn("80"));
            Check.ok("empty is not a number", !Kinds.number(""));
            Check.ok("nopass is not a camera", !Kinds.camera("nopass"));
            Check.ok("nopass stays", Kinds.stays("nopass"));
            Check.ok("noparkstop stays", Kinds.stays("noparkstop"));
            Check.ok("unknown picture stays", Kinds.stays("x3"));
            Check.ok("a camera does not stay", !Kinds.stays("camera"));
            Check.eq("name of a limit", Kinds.name("60"), "Giới hạn mới");
            Check.eq("name of AI camera", Kinds.name("ai"), "Camera AI");
            Check.eq("name of a turn ban", Kinds.name("turn_noLeftTurn"), "Biển cấm hướng đi");
            Check.eq("name of an unknown kind", Kinds.name("x0"), "Cảnh báo");
        });
    }
}
