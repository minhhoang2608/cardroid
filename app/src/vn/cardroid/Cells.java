package vn.cardroid;

import java.util.ArrayList;
import java.util.List;

/**
 * The two lower cells of the bubble (the warnings ahead) and how a reading becomes the signs on the board.
 * Plain Java, so the whole path from the reading strings to what the slot draws can be tried out on the PC.
 */
final class Cells {
    /** A single unreadable frame keeps the previous value this long before it becomes unknown. */
    private static final long HOLD_MS = 2_000;
    private static final long FROZEN_MS = 5_000;

    /** The two lower cells hold the next two warnings of any kind, nearest first. */
    final Slot first = new Slot();
    final Slot second = new Slot();
    /** The card text of the last reading ("" = nothing). */
    String a = "";
    String b = "";

    static final class Field {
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

        void clear() {
            value = "?";
            good = Long.MIN_VALUE / 2;
        }
    }

    static final class Slot {
        final Field kind = new Field();
        final Field distance = new Field();
        int[] pic;
        private String lastDistance = "";
        private long changedAt;
        /** The 1.0.1 rule, for the phone card only: the number has not moved for a while. */
        private boolean frozen;
        String at = "";

        /** Text such as "camera 120 m", or "" when there is nothing (or the bubble left an old value). */
        String read(String k, String d, int[] picture, int speed, long now) {
            kind.set(k, now);
            if (picture != null) pic = picture;
            else if (Kinds.drawn(kind.value)) pic = null;
            distance.set(d, now);
            if (!distance.value.equals(lastDistance) || speed < 15) {
                lastDistance = distance.value;
                changedAt = now;
            }
            // Vietmap was seen leaving the distance frozen after a warning was passed.
            if ("-".equals(kind.value)) return "";
            // Never claim the road is clear: keep the warning, without a number that may be wrong.
            frozen = now - changedAt > FROZEN_MS;
            at = frozen ? "chưa rõ" : Cells.distance(distance.value);
            if (number(kind.value) >= 0) return RING + " " + kind.value + ": " + at;
            if ("camera".equals(kind.value)) return CAM + " " + at;
            if ("ai".equals(kind.value)) return CAM + " AI " + at;
            if (Kinds.camera(kind.value)) return CAM + " " + Kinds.name(kind.value).substring(7) + " " + at;
            return WARN + " " + at;
        }

        /**
         * What the board gets: always the distance as Vietmap shows it. Whether it is doubtful is the board's
         * rule (Board.staleAfter), so the slot never shows the 1.0.1 "?" at full strength.
         */
        Board.Sign sign() {
            int[] p = Kinds.drawn(kind.value) ? null : pic;
            String shown = Cells.distance(distance.value);
            return new Board.Sign(kind.value, p, shown, Cells.metres(shown), false);
        }

        /** Metres for the card bar; -1 while the number is frozen or unknown. */
        int metres() {
            return frozen ? -1 : Cells.metres(Cells.distance(distance.value));
        }

        boolean camera() {
            return Kinds.camera(kind.value);
        }
    }

    void clear() {
        first.kind.clear();
        first.distance.clear();
        second.kind.clear();
        second.distance.clear();
    }

    void clearPics() {
        first.pic = null;
        second.pic = null;
    }

    /**
     * One reading: updates the two slots (card text in a and b) and the board.
     * extraKinds/extras are the signs in force beside the bubble (may be null); speed is -1 when unreadable.
     */
    void read(Board board, String sign, String signDistance, int[] signPic, String camera, String cameraDistance,
            int[] cameraPic, String[] extraKinds, int[][] extras, int speed, long now) {
        a = first.read(sign, signDistance, signPic, speed, now);
        b = second.read(camera, cameraDistance, cameraPic, speed, now);
        List<Board.Sign> signs = new ArrayList<>();
        if (!a.isEmpty()) signs.add(first.sign());
        if (!b.isEmpty()) signs.add(second.sign());
        for (int i = 0; extraKinds != null && i < extraKinds.length; i++) {
            int[] p = extras != null && i < extras.length ? extras[i] : null;
            if (p != null && p.length == Kinds.PIC * Kinds.PIC) signs.add(new Board.Sign(extraKinds[i], p, "", -1, true));
        }
        board.update(signs, now, speed);
    }

    /** A limit read as a picture is an unreadable one, so it is held for a moment like any other bad frame. */
    static String limit(String raw) {
        return "-".equals(raw) || number(raw) >= 0 ? raw : "?";
    }

    static int number(String s) {
        if (s == null || s.isEmpty() || s.length() > 3) return -1;
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) < '0' || s.charAt(i) > '9') return -1;
        return Integer.parseInt(s);
    }

    /** Exactly what Vietmap shows. */
    static String distance(String raw) {
        int m = raw.endsWith("km") ? -1 : raw.endsWith("m") ? number(raw.substring(0, raw.length() - 1)) : -1;
        if (m >= 0) return m + " m";
        if (raw.matches("[0-9]+([.,][0-9]+)?km")) return raw.replace("km", " km");
        return "?";
    }

    static int metres(String shownDistance) {
        if (shownDistance.endsWith(" km")) {
            return Math.round(Float.parseFloat(shownDistance.replace(" km", "").replace(',', '.')) * 1000);
        }
        return shownDistance.endsWith(" m") ? number(shownDistance.substring(0, shownDistance.length() - 2)) : -1;
    }

    static final String CAM = new String(Character.toChars(0x1F4F7));
    static final String RING = new String(Character.toChars(0x2B55));
    static final String WARN = new String(Character.toChars(0x26A0)) + (char) 0xFE0F;
}
