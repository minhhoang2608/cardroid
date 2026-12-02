package vn.cardroid;

import android.content.Context;
import android.os.Bundle;
import java.util.ArrayList;
import java.util.List;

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
    /** The four cells beside the limit. */
    final Board board = new Board();
    private boolean showBar = true;
    private boolean showOver = true;

    /** The "stress cameras that are near" setting. */
    boolean bar() {
        return showBar;
    }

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
    private final Call.Gate gate = new Call.Gate();
    private int call = Call.IDLE;

    /** The phone call state. While a call is active, a frame that is not a fresh reading is "Mất tín hiệu" at once. */
    void call(int state) {
        call = state;
    }

    private boolean shizuku = true;

    /** Whether Shizuku is running. When it is not, the card says so instead of any reading. */
    void shizuku(boolean up) {
        shizuku = up;
    }

    private boolean noShizuku() {
        if (!NoShizuku.force(shizuku)) return false;
        clearHeld();
        return true;
    }

    private void clearHeld() {
        for (Field f : new Field[] {limitField, first.kind, first.distance, second.kind, second.distance}) {
            f.value = "?";
            f.good = Long.MIN_VALUE / 2;
        }
        first.pic = null;
        second.pic = null;
    }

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
        int[] pic;
        private String lastDistance = "";
        private long changedAt;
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
            at = frozen ? "chưa rõ" : LiveAlert.distance(distance.value);
            if (number(kind.value) >= 0) return RING + " " + kind.value + ": " + at;
            if ("camera".equals(kind.value)) return CAM + " " + at;
            if ("ai".equals(kind.value)) return CAM + " AI " + at;
            if (Kinds.camera(kind.value)) return CAM + " " + Kinds.name(kind.value).substring(7) + " " + at;
            return WARN + " " + at;
        }

        /** Unreadable for a while: Vietmap shows something, we do not know what. */
        Board.Sign sign() {
            int[] p = Kinds.drawn(kind.value) ? null : pic;
            return new Board.Sign(kind.value, p, frozen ? "?" : at, metres(), false);
        }

        int metres() {
            return frozen ? -1 : LiveAlert.metres(LiveAlert.distance(distance.value));
        }

        boolean camera() {
            return Kinds.camera(kind.value);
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
        if (noShizuku()) {
            lost(NoShizuku.TITLE, NoShizuku.BODY);
            return;
        }
        lost("Đang chờ dữ liệu", "Tự mở Vietmap trên điện thoại");
    }

    /** Returns true when the card text or sign changed. */
    boolean update(Bundle data, long now) {
        String state = data.getString("state");
        boolean ok = "ok".equals(state);
        if (noShizuku()) return lost(NoShizuku.TITLE, NoShizuku.BODY);
        if (gate.forceLost(call, ok, now)) {
            clearHeld();
            return lost("Mất tín hiệu", "Tự thử lại, hoặc mở Cardroid");
        }
        if (!ok) {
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
        String a = first.read(data.getString("sign"), data.getString("signDistance"),
                data.getIntArray("signPic"), speed, now);
        String b = second.read(data.getString("camera"), data.getString("cameraDistance"),
                data.getIntArray("cameraPic"), speed, now);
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
        List<Board.Sign> signs = new ArrayList<>();
        if (!a.isEmpty()) signs.add(first.sign());
        if (!b.isEmpty()) signs.add(second.sign());
        String[] kinds = data.getStringArray("extraKinds");
        for (int i = 0; kinds != null && i < kinds.length; i++) {
            int[] p = data.getIntArray("extra" + i);
            if (p != null && p.length == Kinds.PIC * Kinds.PIC) signs.add(new Board.Sign(kinds[i], p, "", -1, true));
        }
        board.update(signs, now, speed);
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
                mainKind = "redlight";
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
        if (!lost) fakeBoard(tick / 10 % 6, ahead);
    }

    private void fakeBoard(int part, int ahead) {
        board.clear();
        List<Board.Sign> signs = new ArrayList<>();
        String[] kinds = part == 1 ? new String[0] : part == 2 ? new String[] {"redlight"}
                : part == 4 ? new String[] {"x"} : part == 0 ? new String[] {"ai", "80"} : new String[] {"camera", "80"};
        int[] gaps = {0, 230};
        for (int i = 0; i < kinds.length; i++) {
            signs.add(new Board.Sign(kinds[i], null, ahead + gaps[i] + " m", ahead + gaps[i], false));
        }
        for (int[] p : SlotArt.samples(part % 3)) signs.add(new Board.Sign("f" + signs.size(), p, "", -1, true));
        // Twice, as signs in force are only believed the second time.
        board.update(signs, 1);
        board.update(signs, 2);
        // One doubtful distance next to a normal one, to see how the slot draws it.
        List<Board.Sign> shown = board.shown();
        if (kinds.length == 2 && shown.size() > 1) shown.get(1).stale = true;
    }

    boolean checkStale(long age, long now) {
        if (noShizuku()) return lost(NoShizuku.TITLE, NoShizuku.BODY);
        boolean callLost = gate.tick(call, now);
        if (age <= STALE_MS && !callLost) return false;
        if (callLost) clearHeld();
        String[] card = NoShizuku.card(shizuku, Hub.readerAlive());
        return lost(card[0], card[1]);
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
        NoShizuku.clear(board);
        return changed();
    }

    private boolean changed() {
        String key = limit + over + lost + title + body + mainKind + mainDistance + nextKind + nextDistance + board.key();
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
        if (shownDistance.endsWith(" km")) {
            return Math.round(Float.parseFloat(shownDistance.replace(" km", "").replace(',', '.')) * 1000);
        }
        return shownDistance.endsWith(" m") ? number(shownDistance.substring(0, shownDistance.length() - 2)) : -1;
    }

    private static String bar(int metres) {
        return AlertService.bar(metres);
    }

    private static final String CAM = new String(Character.toChars(0x1F4F7));
    private static final String RING = new String(Character.toChars(0x2B55));
    private static final String WARN = new String(Character.toChars(0x26A0)) + (char) 0xFE0F;
}
