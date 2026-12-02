package vn.cardroid;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/** Diagnostics log: the last readings of this process, newest first. In memory only, never saved or sent. */
final class DiagLog {
    static final int CAP = 50;
    static final DiagLog APP = new DiagLog();

    static final class Entry {
        final long timeMs;
        final String result;
        final String reason;

        Entry(long timeMs, String result, String reason) {
            this.timeMs = timeMs;
            this.result = result == null ? "" : result;
            this.reason = reason == null ? "" : reason;
        }
    }

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");
    private final ArrayDeque<Entry> items = new ArrayDeque<>();

    synchronized void add(Entry e) {
        items.addFirst(e);
        while (items.size() > CAP) items.removeLast();
    }

    synchronized void clear() {
        items.clear();
    }

    /** Adds an entry from the reader; null and a resend of the newest entry are ignored. */
    synchronized boolean receive(Entry e) {
        if (e == null) return false;
        Entry n = items.peekFirst();
        if (n != null && n.timeMs == e.timeMs && n.result.equals(e.result) && n.reason.equals(e.reason)) return false;
        add(e);
        return true;
    }

    synchronized List<Entry> entries() {
        return new ArrayList<>(items);
    }

    static String time(Entry e, ZoneId z) {
        return TIME.format(Instant.ofEpochMilli(e.timeMs).atZone(z));
    }

    static String line(Entry e, ZoneId z) {
        String s = time(e, z) + " | " + e.result;
        return e.reason.isEmpty() ? s : s + " | " + e.reason;
    }

    String toText(ZoneId z) {
        StringBuilder b = new StringBuilder();
        for (Entry e : entries()) {
            if (b.length() > 0) b.append('\n');
            b.append(line(e, z));
        }
        return b.toString();
    }

    String toText() {
        return toText(ZoneId.systemDefault());
    }
}
