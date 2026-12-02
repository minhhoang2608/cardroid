package vn.cardroid;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.time.ZoneId;

/** Diag: the reason text for each reading and when the tracker emits an entry. */
final class DiagTest {
    private DiagTest() {
    }

    private static Reader.Result reading(String limit, String sign, String signD, String cam, String camD) {
        Reader.Result r = new Reader.Result();
        r.found = true;
        r.limit = limit;
        r.sign = sign;
        r.signDistance = signD;
        r.camera = cam;
        r.cameraDistance = camD;
        return r;
    }

    static void run() {
        Check.test("describeClear", () -> {
            String[] d = Diag.describe(reading("60", "camera", "300m", "-", "--"));
            Check.eq("result", d[0], "Giới hạn 60, Camera 300 m");
            Check.eq("reason", d[1], "");
            Check.eq("line", DiagLog.line(new DiagLog.Entry(0, d[0], d[1]), ZoneId.of("UTC")),
                    "00:00:00 | Giới hạn 60, Camera 300 m");
        });
        Check.test("describeUnclearGlyph", () -> {
            String[] d = Diag.describe(reading("6?", "-", "", "-", ""));
            Check.eq("result", d[0], "?");
            Check.eq("reason", d[1], "glyph không khớp");
        });
        Check.test("describeUnknownPicture", () -> {
            String[] d = Diag.describe(reading("60", "x0", "85m", "-", ""));
            Check.eq("result", d[0], "?");
            Check.eq("reason", d[1], "hình không khớp");
            Reader.Result r = reading("60", "-", "", "-", "");
            r.extraKinds.add("x3");
            Check.eq("in force column", Diag.describe(r)[1], "hình không khớp");
            Check.eq("both", Diag.describe(reading("6?", "x1", "", "-", ""))[1], "glyph không khớp, hình không khớp");
        });
        Check.test("trackerEmitsOnChangeOnly", () -> {
            Diag.Tracker t = new Diag.Tracker();
            Reader.Result a = reading("60", "camera", "300m", "-", "");
            DiagLog.Entry e = t.next(1000, "ok", a);
            Check.eq("first", e.result, "Giới hạn 60, Camera 300 m");
            Check.ok("same again", t.next(1250, "ok", a) == null);
            Check.eq("new distance", t.next(1500, "ok", reading("60", "camera", "250m", "-", "")).result,
                    "Giới hạn 60, Camera 250 m");
        });
        Check.test("trackerLostSignal", () -> {
            Diag.Tracker t = new Diag.Tracker();
            Check.ok("first ok", t.next(0, "ok", reading("60", "-", "", "-", "")) != null);
            Check.ok("within grace", t.next(1000, "nobubble", null) == null);
            Check.ok("at grace", t.next(2500, "nobubble", null) == null);
            DiagLog.Entry e = t.next(2750, "nobackdrop", null);
            Check.eq("result", e.result, "Mất tín hiệu");
            Check.eq("reason", e.reason, "Mất tín hiệu");
            Check.ok("once", t.next(5000, "none", null) == null);
            Check.ok("back to ok", t.next(5250, "ok", reading("60", "-", "", "-", "")) != null);
        });
        Check.test("entryHoldsOnlyText", () -> {
            for (Field f : DiagLog.Entry.class.getDeclaredFields()) {
                if (Modifier.isStatic(f.getModifiers())) continue;
                Check.ok(f.getName(), f.getType() == String.class || f.getType() == long.class);
            }
        });
    }
}
