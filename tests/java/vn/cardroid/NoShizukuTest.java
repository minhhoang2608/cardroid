package vn.cardroid;

import java.util.ArrayList;
import java.util.List;

/** NoShizuku: the car card when Shizuku is not running. */
final class NoShizukuTest {
    private NoShizukuTest() {
    }

    private static boolean digits(String s) {
        for (int i = 0; i < s.length(); i++) if (Character.isDigit(s.charAt(i))) return true;
        return false;
    }

    static void run() {
        Check.test("shizukuDownShowsShizukuCard", () -> {
            for (boolean alive : new boolean[] {false, true}) {
                String[] c = NoShizuku.card(false, alive);
                Check.eq("title", c[0], "Chưa bật Shizuku");
                Check.eq("body", c[1], "Mở Shizuku trên điện thoại và bấm Bắt đầu");
            }
            Check.ok("force", NoShizuku.force(false));
            Check.ok("card now with car", NoShizuku.cardNow(false, true));
            Check.ok("no card without car", !NoShizuku.cardNow(false, false));
        });
        Check.test("shizukuDownClearsBoard", () -> {
            Board board = new Board();
            List<Board.Sign> signs = new ArrayList<>();
            signs.add(new Board.Sign("camera", null, "300 m", 300, false));
            signs.add(new Board.Sign("80", null, "", -1, false));
            board.update(signs, 1);
            board.update(signs, 2);
            Check.ok("board has signs", !board.key().isEmpty());
            NoShizuku.clear(board);
            Check.eq("board empty", board.key(), "");
            Check.ok("no digit in title", !digits(NoShizuku.TITLE));
            Check.ok("no digit in body", !digits(NoShizuku.BODY));
        });
        Check.test("shizukuUpKeepsLostCard", () -> {
            String[] a = NoShizuku.card(true, true);
            Check.eq("title", a[0], "Mất tín hiệu");
            Check.eq("body alive", a[1], "Đang chờ bộ đọc");
            Check.eq("body dead", NoShizuku.card(true, false)[1], "Bộ đọc trên điện thoại đã dừng");
            Check.ok("force", !NoShizuku.force(true));
            Check.ok("card now", !NoShizuku.cardNow(true, true));
        });
        Check.test("shizukuBackReleasesCard", () -> {
            Check.ok("down forces", NoShizuku.force(false));
            Check.ok("up releases", !NoShizuku.force(true));
            Check.eq("lost text back", NoShizuku.card(true, true)[0], "Mất tín hiệu");
        });
        Check.test("shizukuNoteOnConnect", () -> {
            Check.ok("post", NoShizuku.note(false, false, true));
            Check.ok("no car", !NoShizuku.note(false, false, false));
            Check.eq("title", NoShizuku.NOTE_TITLE, "Cardroid cần Shizuku");
            Check.eq("body", NoShizuku.NOTE_BODY, "Chạm để mở Shizuku và bấm Bắt đầu");
        });
        Check.test("shizukuNoteCancelledWhenUp", () -> {
            Check.ok("up, car", !NoShizuku.note(true, true, true));
            Check.ok("up, no car", !NoShizuku.note(true, true, false));
            Check.ok("car dropped, keep", NoShizuku.note(true, false, false));
        });
        Check.test("homeStatusShizuku", () -> {
            String down = "3. Bật Shizuku\nLàm lại sau mỗi lần khởi động máy";
            for (int m = 0; m < 8; m++) {
                Check.eq("down " + m, NoShizuku.home(false, (m & 1) != 0, (m & 2) != 0, (m & 4) != 0), down);
            }
            Check.eq("dead", NoShizuku.home(true, false, false, false), "Bộ đọc chưa chạy, xem mục Thiết lập");
            Check.eq("ready", NoShizuku.home(true, true, false, false), "Bộ đọc sẵn sàng");
            Check.eq("car", NoShizuku.home(true, true, true, true), "Đang hiện trên xe, đọc từ bong bóng Vietmap");
            Check.eq("nocar", NoShizuku.home(true, true, true, false), "Đang đọc, chưa nối Android Auto");
        });
    }
}
