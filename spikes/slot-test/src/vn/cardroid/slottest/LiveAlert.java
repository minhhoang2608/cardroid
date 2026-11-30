package vn.cardroid.slottest;

import android.content.Context;
import android.os.Bundle;

/** Turns bubble readings into card text. Speed is never shown; it only turns the sign red. */
final class LiveAlert {
    /** A single unreadable frame keeps the previous value this long before it becomes unknown. */
    private static final long HOLD_MS = 2_000;
    private static final long STALE_MS = 3_000;
    private static final long FROZEN_MS = 5_000;

    String title = "";
    String body = "";
    String limit = "?";
    boolean over;
    boolean lost;
    boolean bar;
    /** The nearest and the following warning: kind ("" = none), distance as shown, metres (-1 = unknown). */
    String mainKind = "";
    String mainDistance = "";
    int mainMetres = -1;
    String nextKind = "";
    String nextDistance = "";
    private boolean showBar = true;
    private boolean showOver = true;

    void settings(Context context) {
        showBar = Hub.on(context, Hub.CAMERA);
        showOver = Hub.on(context, Hub.OVER);
    }

    private static final long GRACE_MS = 1_500;
    private long lastOk = Long.MIN_VALUE / 2;
    private String shown = "";
    private final Field limitField = new Field();
    /** The two lower cells hold the next two warnings of any kind, nearest first. */
    private final Slot first = new Slot();
    private final Slot second = new Slot();
    private int overCount;

    private static final class Field {
        String value = "?";
        long good = Long.MIN_VALUE / 2;

        String set(String next, long now) {
            boolean readable = next != null && !next.isEmpty() && next.indexOf('?') < 0;
            if (readable) {
                value = next;
                good = now;
            } else if (now - good > HOLD_MS) {
                value = "?";
            }
            return value;
        }
    }

    private static final class Slot {
        final Field kind = new Field();
        final Field distance = new Field();
        private String lastDistance = "";
        private long changedAt;
        private boolean frozen;
        String at = "";

        /** Text such as "camera 120 m", or "" when there is nothing (or the bubble left an old value). */
        String read(String k, String d, int speed, long now) {
            kind.set(k, now);
            distance.set(d, now);
            if (!distance.value.equals(lastDistance) || speed < 15) {
                lastDistance = distance.value;
                changedAt = now;
            }
            // Vietmap was seen leaving the distance frozen after a warning was passed.
            if ("-".equals(kind.value)) return "";
            // Never claim the road is clear: keep the warning, without a number that may be wrong.
            frozen = now - changedAt > FROZEN_MS;
            at = frozen ? "chưa rõ" : LiveAlert.distance(distance.value);
            if (number(kind.value) >= 0) return RING + " " + kind.value + ": " + at;
            if ("camera".equals(kind.value)) return CAM + " " + at;
            if ("ai".equals(kind.value)) return CAM + " AI " + at;
            return WARN + " " + at;
        }

        int metres() {
            return frozen ? -1 : LiveAlert.metres(LiveAlert.distance(distance.value));
        }

        boolean camera() {
            return "camera".equals(kind.value) || "ai".equals(kind.value);
        }
    }

    void reset() {
        shown = "";
        overCount = 0;
        limit = "?";
        over = false;
        for (Field f : new Field[] {limitField, first.kind, first.distance, second.kind, second.distance}) {
            f.value = "?";
            f.good = Long.MIN_VALUE / 2;
        }
        lost("Đang chờ dữ liệu", "Tự mở Vietmap trên điện thoại");
    }

    /** Returns true when the card text or sign changed. */
    boolean update(Bundle data, long now) {
        String state = data.getString("state");
        if (!"ok".equals(state)) {
            // One bad frame (a toast, an animation) keeps the last values for a moment.
            if (now - lastOk < GRACE_MS) return false;
            if ("recovering".equals(state)) return lost("Đang kết nối lại", "Tự mở lại Vietmap");
            if ("nobackdrop".equals(state)) return lost("Tạm dừng", "Sắp tự mở lại màn hình đen");
            return lost("Mất tín hiệu", "Tự thử lại, hoặc mở Cardroid");
        }
        lastOk = now;
        lost = false;
        String l = limitField.set(data.getString("limit"), now);
        limit = number(l) >= 0 ? l : "?";
        int speed = number(data.getString("speed"));
        // Vietmap turns the bubble red over the limit. Two readings in a row, so one frame cannot raise it.
        overCount = data.getBoolean("red") ? Math.min(2, overCount + 1) : 0;
        over = showOver && overCount >= 2;
        String a = first.read(data.getString("sign"), data.getString("signDistance"), speed, now);
        String b = second.read(data.getString("camera"), data.getString("cameraDistance"), speed, now);
        Slot near = a.isEmpty() ? second : first;
        boolean two = !a.isEmpty() && !b.isEmpty();
        String main = a.isEmpty() ? b : a;
        String next = a.isEmpty() ? "" : b;
        int metres = main.isEmpty() ? -1 : near.metres();
        String bar = showBar && near.camera() && metres >= 0 && metres <= 500 ? bar(metres) : "";
        this.bar = showBar && near.camera();
        mainKind = main.isEmpty() ? "" : near.kind.value;
        mainDistance = main.isEmpty() ? "" : near.at;
        mainMetres = metres;
        nextKind = two ? second.kind.value : "";
        nextDistance = two ? second.at : "";
        if (over) {
            title = WARN + " Giảm tốc độ";
            body = join(main, main.isEmpty() ? "" : bar.isEmpty() ? next : bar, "Vượt giới hạn");
        } else if (!main.isEmpty()) {
            title = main;
            body = join(next, bar, "Sau đó: chưa có");
        } else {
            title = "Giới hạn " + limit;
            body = "Phía trước: chưa có";
        }
        return changed();
    }

    /** Made-up states for the test screen, ten seconds each. */
    void fake(int tick) {
        int ahead = 480 - (tick % 10) * 44;
        lost = false;
        over = false;
        limit = "60";
        bar = true;
        mainKind = "camera";
        mainDistance = ahead + " m";
        mainMetres = ahead;
        nextKind = "80";
        nextDistance = ahead + 230 + " m";
        switch (tick / 10 % 6) {
            case 0:
                mainKind = "80";
                bar = false;
                nextKind = "ai";
                break;
            case 1:
                mainKind = "";
                nextKind = "";
                mainMetres = -1;
                break;
            case 2:
                mainKind = "ai";
                break;
            case 3:
                over = true;
                break;
            case 4:
                mainKind = "icon";
                bar = false;
                nextKind = "";
                break;
            default:
                lost("Mất tín hiệu", "Tự thử lại, hoặc mở Cardroid");
        }
    }

    boolean checkStale(long age) {
        if (age <= STALE_MS) return false;
        return lost("Mất tín hiệu", Hub.readerAlive() ? "Đang chờ bộ đọc" : "Bộ đọc trên điện thoại đã dừng");
    }

    private boolean lost(String t, String b) {
        lost = true;
        title = t;
        body = b;
        limit = "?";
        over = false;
        overCount = 0;
        mainKind = "";
        nextKind = "";
        mainMetres = -1;
        return changed();
    }

    private boolean changed() {
        String key = limit + over + lost + title + body + mainKind + mainDistance + nextKind + nextDistance;
        if (key.equals(shown)) return false;
        shown = key;
        return true;
    }

    private static String join(String a, String b, String fallback) {
        String s = a.isEmpty() ? b : b.isEmpty() ? a : a + "   " + b;
        return s.isEmpty() ? fallback : s;
    }

    private static int number(String s) {
        if (s == null || s.isEmpty() || s.length() > 3) return -1;
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) < '0' || s.charAt(i) > '9') return -1;
        return Integer.parseInt(s);
    }

    /** Exactly what Vietmap shows. */
    private static String distance(String raw) {
        int m = raw.endsWith("km") ? -1 : raw.endsWith("m") ? number(raw.substring(0, raw.length() - 1)) : -1;
        if (m >= 0) return m + " m";
        if (raw.matches("[0-9]+([.,][0-9]+)?km")) return raw.replace("km", " km");
        return "?";
    }

    private static int metres(String shownDistance) {
        return shownDistance.endsWith(" m") ? number(shownDistance.substring(0, shownDistance.length() - 2)) : -1;
    }

    private static String bar(int metres) {
        return AlertService.bar(metres);
    }

    private static final String CAM = new String(Character.toChars(0x1F4F7));
    private static final String RING = new String(Character.toChars(0x2B55));
    private static final String WARN = new String(Character.toChars(0x26A0)) + (char) 0xFE0F;
}
