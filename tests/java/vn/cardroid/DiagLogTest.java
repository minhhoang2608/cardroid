package vn.cardroid;

import java.time.ZoneId;
import java.util.List;

/** DiagLog: the diagnostics log of the "Chẩn đoán" page. */
final class DiagLogTest {
    private DiagLogTest() {
    }

    private static final ZoneId UTC = ZoneId.of("UTC");

    static void run() {
        Check.test("capKeepsNewest50", () -> {
            DiagLog log = new DiagLog();
            for (int t = 1; t <= 60; t++) log.add(new DiagLog.Entry(t * 1000L, "r" + t, null));
            List<DiagLog.Entry> all = log.entries();
            Check.eq("size", all.size(), 50);
            Check.eq("newest", all.get(0).timeMs, 60000L);
            Check.eq("oldest", all.get(49).timeMs, 11000L);
        });
        Check.test("toTextLinesNewestFirst", () -> {
            DiagLog log = new DiagLog();
            log.add(new DiagLog.Entry(1000, "Giới hạn 60", ""));
            log.add(new DiagLog.Entry(2000, "?", "glyph không khớp"));
            log.add(new DiagLog.Entry(3000, "Mất tín hiệu", "Mất tín hiệu"));
            Check.eq("text", log.toText(UTC), "00:00:03 | Mất tín hiệu | Mất tín hiệu\n"
                    + "00:00:02 | ? | glyph không khớp\n00:00:01 | Giới hạn 60");
            Check.eq("no trailing bar", DiagLog.line(new DiagLog.Entry(0, "x", ""), UTC), "00:00:00 | x");
        });
        Check.test("entriesKeepReason", () -> {
            DiagLog log = new DiagLog();
            log.add(new DiagLog.Entry(1000, "?", "glyph không khớp"));
            log.add(new DiagLog.Entry(2000, "x", null));
            Check.eq("null reason", log.entries().get(0).reason, "");
            Check.eq("kept reason", log.entries().get(1).reason, "glyph không khớp");
        });
        Check.test("newLogIsEmpty", () -> {
            DiagLog log = new DiagLog();
            Check.ok("no entries", log.entries().isEmpty());
            Check.eq("text", log.toText(UTC), "");
        });
    }
}
