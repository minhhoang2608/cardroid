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
    }
}
