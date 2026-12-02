package vn.cardroid;

import java.util.ArrayList;
import java.util.List;

/**
 * Turns what the reader decided into a diagnostics entry (result and reason). Pure: nothing is read from the
 * screen here and no threshold is touched, so the text is only a description of the reading.
 */
final class Diag {
    /** Keys of the optional entry in the reader-to-app tick bundle. */
    static final String TIME = "diagTime";
    static final String RESULT = "diagResult";
    static final String REASON = "diagReason";
    /** Set once on the first tick after the reader (re)starts: the app clears its list. */
    static final String START = "diagStart";
    static final String LOST = "Mất tín hiệu";
    static final long STALE_MS = 1_500;

    private Diag() {
    }

    /** The entry carried by a tick bundle, or null when the tick has none. */
    static DiagLog.Entry entry(long timeMs, String result, String reason) {
        if (result == null || result.isEmpty()) return null;
        return new DiagLog.Entry(timeMs, result, reason);
    }

    /** Applies what a tick carried: a reader restart empties the list first, then the entry (if any) is added. */
    static void apply(DiagLog log, boolean start, DiagLog.Entry e) {
        if (start) log.clear();
        log.receive(e);
    }

    private static boolean empty(String s) {
        return s == null || s.isEmpty() || s.matches("-+");
    }

    private static boolean glyphBad(String s) {
        return s != null && s.contains("?");
    }

    private static boolean picBad(String kind) {
        return kind != null && kind.matches("x\\d+");
    }

    /** "300m" becomes "300 m". */
    private static String distance(String d) {
        return d.replaceFirst("^([0-9.,]+)\\s*(\\D+)$", "$1 $2");
    }

    private static void cell(List<String> parts, String kind, String dist) {
        if (empty(kind)) return;
        String s = Kinds.name(kind);
        if (!empty(dist)) s += " " + distance(dist);
        parts.add(s);
    }

    /** Returns {result, reason} for a reading with a bubble. */
    static String[] describe(Reader.Result r) {
        List<String> reasons = new ArrayList<>();
        if (glyphBad(r.limit) || glyphBad(r.sign) || glyphBad(r.camera) || glyphBad(r.signDistance)
                || glyphBad(r.cameraDistance)) reasons.add("glyph không khớp");
        boolean pic = picBad(r.sign) || picBad(r.camera);
        for (String k : r.extraKinds) pic |= picBad(k);
        if (pic) reasons.add("hình không khớp");
        if (!reasons.isEmpty()) return new String[] {"?", String.join(", ", reasons)};
        List<String> parts = new ArrayList<>();
        if (!empty(r.limit)) parts.add("Giới hạn " + r.limit);
        cell(parts, r.sign, r.signDistance);
        cell(parts, r.camera, r.cameraDistance);
        return new String[] {parts.isEmpty() ? "Không có cảnh báo" : String.join(", ", parts), ""};
    }

    /** Emits an entry only when the result or the reason differs from the last one emitted. */
    static final class Tracker {
        private String last;
        private long badSince;

        void reset() {
            last = null;
            badSince = 0;
        }

        DiagLog.Entry next(long now, String state, Reader.Result r) {
            String result;
            String reason;
            if ("ok".equals(state) && r != null && r.found) {
                badSince = 0;
                String[] d = describe(r);
                result = d[0];
                reason = d[1];
            } else {
                if (badSince == 0) badSince = now;
                if (now - badSince <= STALE_MS) return null;
                result = LOST;
                reason = LOST;
            }
            String key = result + "\n" + reason;
            if (key.equals(last)) return null;
            last = key;
            return new DiagLog.Entry(now, result, reason);
        }
    }
}
