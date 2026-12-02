package vn.cardroid;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.time.ZoneId;

/** The reader entries reaching the app's diagnostics log (what DataProvider does with a tick). */
final class DiagLiveTest {
    private DiagLiveTest() {
    }

    private static final ZoneId UTC = ZoneId.of("UTC");

    private static Reader.Result reading(String limit, String sign) {
        Reader.Result r = new Reader.Result();
        r.found = true;
        r.limit = limit;
        r.sign = sign;
        r.signDistance = "";
        r.camera = "-";
        r.cameraDistance = "";
        return r;
    }

    private static DiagLog.Entry e(long t, String result) {
        return new DiagLog.Entry(t, result, "");
    }

    static void run() {
        Check.test("readerEntryAppearsFirst", () -> {
            DiagLog log = new DiagLog();
            Diag.apply(log, false, e(1000, "old"));
            DiagLog.Entry sent = new Diag.Tracker().next(5000, "ok", reading("60", "-"));
            DiagLog.Entry got = Diag.entry(sent.timeMs, sent.result, sent.reason);
            Diag.apply(log, false, got);
            Check.eq("line", DiagLog.line(log.entries().get(0), UTC), "00:00:05 | Giới hạn 60");
            Check.eq("size", log.entries().size(), 2);
        });
        Check.test("noEntryOnPlainTick", () -> {
            Check.ok("null", Diag.entry(0, null, null) == null);
            Check.ok("empty", Diag.entry(0, "", "x") == null);
            DiagLog log = new DiagLog();
            Diag.apply(log, false, e(1, "a"));
            Diag.apply(log, false, Diag.entry(0, null, null));
            Check.eq("unchanged", log.entries().size(), 1);
        });
        Check.test("resendIsNotDuplicated", () -> {
            DiagLog log = new DiagLog();
            Diag.apply(log, false, e(1000, "a"));
            Diag.apply(log, false, e(1000, "a"));
            Check.eq("one line", log.entries().size(), 1);
            Diag.apply(log, false, e(2000, "b"));
            Check.eq("later kept", log.entries().size(), 2);
        });
        Check.test("liveCapKeeps50", () -> {
            DiagLog log = new DiagLog();
            for (int t = 1; t <= 60; t++) Diag.apply(log, false, e(t * 1000L, "r" + t));
            Check.eq("size", log.entries().size(), 50);
            Check.eq("newest", log.entries().get(0).timeMs, 60000L);
            Check.eq("oldest", log.entries().get(49).timeMs, 11000L);
        });
        Check.test("unknownShowsQuestionWithReason", () -> {
            Reader.Result r = reading("60", "x3");
            r.limit = "6?";
            DiagLog.Entry s = new Diag.Tracker().next(0, "ok", r);
            DiagLog log = new DiagLog();
            Diag.apply(log, false, Diag.entry(s.timeMs, s.result, s.reason));
            Check.eq("result", log.entries().get(0).result, "?");
            Check.eq("reason", log.entries().get(0).reason, "glyph không khớp, hình không khớp");
        });
        Check.test("lostAndStaleShowMatSignal", () -> {
            Diag.Tracker t = new Diag.Tracker();
            t.next(100, "nobackdrop", null);
            DiagLog.Entry s = t.next(100 + Diag.STALE_MS + 1, "nobackdrop", null);
            DiagLog log = new DiagLog();
            Diag.apply(log, false, Diag.entry(s.timeMs, s.result, s.reason));
            Check.eq("result", log.entries().get(0).result, "Mất tín hiệu");
            Check.eq("reason", log.entries().get(0).reason, "Mất tín hiệu");
        });
        Check.test("appRestartStartsEmpty", () -> {
            Check.ok("empty", new DiagLog().entries().isEmpty());
            for (Field f : DiagLog.class.getDeclaredFields()) {
                if (Modifier.isStatic(f.getModifiers())) continue;
                Check.ok(f.getName(), f.getType() == java.util.ArrayDeque.class);
            }
        });
        Check.test("readerRestartClears", () -> {
            DiagLog log = new DiagLog();
            for (int t = 1; t <= 3; t++) Diag.apply(log, false, e(t, "r" + t));
            Diag.apply(log, false, e(4, "r4"));
            Check.eq("kept", log.entries().size(), 4);
            Diag.apply(log, true, e(9, "new"));
            Check.eq("only new", log.entries().size(), 1);
            Check.eq("is new", log.entries().get(0).result, "new");
            Diag.apply(log, true, null);
            Check.ok("emptied", log.entries().isEmpty());
        });
    }
}
