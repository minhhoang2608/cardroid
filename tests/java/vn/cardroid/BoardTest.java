package vn.cardroid;

import java.util.Arrays;

/** Board: four cells in arrival order, passed signs move the rest up, signs in force keep their place. */
final class BoardTest {
    private static Board board;
    private static long now;

    private BoardTest() {
    }

    private static Board.Sign ahead(String kind, int metres) {
        return new Board.Sign(kind, null, metres + " m", metres, false);
    }

    private static Board.Sign inForce(String kind) {
        return new Board.Sign(kind, null, "", -1, true);
    }

    /** Feeds one reading dt milliseconds after the last one and returns what the board shows. */
    private static String step(long dt, Board.Sign... signs) {
        now += dt;
        board.update(Arrays.asList(signs), now);
        return board.key();
    }

    private static String step(long dt, int speed, Board.Sign... signs) {
        now += dt;
        board.update(Arrays.asList(signs), now, speed);
        return board.key();
    }

    private static void fresh() {
        board = new Board();
        now = 0;
    }

    static void run() {
        Check.test("board: arrival order, sign in force, moving up", () -> {
            fresh();
            Check.eq("one", step(1000, ahead("camera", 300)), "camera@300 m;");
            Check.eq("two", step(1000, ahead("camera", 250), ahead("80", 400)), "camera@250 m;80@400 m;");
            Check.eq("sign in force seen once is not shown",
                    step(1000, ahead("camera", 200), ahead("80", 350), inForce("nopark")), "camera@200 m;80@350 m;");
            Check.eq("seen twice is shown",
                    step(1000, ahead("camera", 150), ahead("80", 300), inForce("nopark")), "camera@150 m;80@300 m;nopark@;");
            Check.eq("camera passed: kept until it is certainly gone",
                    step(1000, ahead("80", 60), ahead("nopass", 300), inForce("nopark")),
                    "camera@150 m;80@60 m;nopark@;nopass@300 m;");
            step(1000, ahead("80", 40), ahead("nopass", 250), inForce("nopark"));
            Check.eq("camera gone, the rest move up",
                    step(1000, ahead("80", 20), ahead("nopass", 200), inForce("nopark")), "80@20 m;nopark@;nopass@200 m;");
            Check.eq("80 passed", step(250, ahead("nopass", 150), inForce("nopark")), "nopark@;nopass@150 m;");
            Check.eq("near", step(1000, ahead("nopass", 5), inForce("nopark")), "nopark@;nopass@5 m;");
            Check.eq("reached: keeps its place without metres", step(500, inForce("nopark")), "nopark@;nopass@;");
            Check.eq("now in force", step(500, inForce("nopark"), inForce("nopass")), "nopark@;nopass@;");
            Check.eq("another no-overtaking ahead is a new sign",
                    step(1000, ahead("nopass", 400), inForce("nopark"), inForce("nopass")), "nopark@;nopass@;nopass@400 m;");
            Check.eq("no parking ends: kept one blink",
                    step(1000, ahead("nopass", 380), inForce("nopass")), "nopark@;nopass@;nopass@380 m;");
            Check.eq("then moves up", step(1000, ahead("nopass", 350), inForce("nopass")), "nopass@;nopass@350 m;");
        });

        Check.test("board: two cameras, at most four cells, lost frames", () -> {
            fresh();
            step(1000, ahead("camera", 60), ahead("camera", 400));
            Check.eq("two cameras", board.key(), "camera@60 m;camera@400 m;");
            step(1000, ahead("camera", 20), ahead("camera", 360));
            Check.eq("first passed", step(250, ahead("camera", 345)), "camera@345 m;");
            Check.eq("five signs, three in force seen once",
                    step(1000, ahead("camera", 300), ahead("60", 500), inForce("a"), inForce("b"), inForce("c")),
                    "camera@300 m;60@500 m;");
            Check.eq("only four shown",
                    step(1000, ahead("camera", 280), ahead("60", 480), inForce("a"), inForce("b"), inForce("c")),
                    "camera@280 m;60@480 m;a@;b@;");
            Check.eq("one lost frame keeps everything", step(250), "camera@280 m;60@480 m;a@;b@;");
            Check.eq("back again",
                    step(250, ahead("camera", 260), ahead("60", 460), inForce("a"), inForce("b"), inForce("c")),
                    "camera@260 m;60@460 m;a@;b@;");
            Check.ok("a jump back is a new camera, not the old one",
                    step(1000, ahead("camera", 900), ahead("60", 440)).startsWith("camera@260 m;60@440 m;"));
        });

        Check.test("board: stale distance", () -> {
            fresh();
            step(1000, 40, ahead("camera", 300), inForce("a"));
            step(1000, 40, ahead("camera", 300), inForce("a"));
            Check.eq("5 s unchanged is not stale yet", step(4000, 40, ahead("camera", 300), inForce("a")), "camera@300 m;a@;");
            Check.eq("one ms later it is stale", step(1, 40, ahead("camera", 300), inForce("a")), "camera@300 m~;a@;");
            Check.ok("only the camera is stale", board.shown().get(0).stale && !board.shown().get(1).stale);
            Check.eq("a new number recovers at once", step(1000, 40, ahead("camera", 250), inForce("a")), "camera@250 m;a@;");
            for (int i = 0; i < 60; i++) step(1000, 40, ahead("camera", 250), inForce("a"));
            Check.ok("in force never stale", !board.shown().get(1).stale);
        });

        Check.test("board: stale distance while crawling takes 10 s", () -> {
            fresh();
            step(1000, 10, ahead("camera", 300));
            Check.eq("9 s is fine", step(9000, 10, ahead("camera", 300)), "camera@300 m;");
            Check.eq("10 s is fine", step(1000, 10, ahead("camera", 300)), "camera@300 m;");
            Check.eq("then stale", step(1000, 10, ahead("camera", 300)), "camera@300 m~;");
        });

        Check.test("board: stale distance counts only while driving", () -> {
            for (int speed : new int[] {0, 5, -1}) {
                fresh();
                for (int i = 0; i < 30; i++) step(1000, speed, ahead("camera", 300));
                Check.eq("never stale at speed " + speed, board.key(), "camera@300 m;");
            }
            fresh();
            for (int i = 0; i < 30; i++) step(1000, 0, ahead("camera", 300));
            Check.eq("starts moving", step(1000, 40, ahead("camera", 300)), "camera@300 m;");
            step(3000, 40, ahead("camera", 300));
            Check.eq("5 s of moving", step(1000, 40, ahead("camera", 300)), "camera@300 m;");
            Check.eq("then stale", step(1000, 40, ahead("camera", 300)), "camera@300 m~;");
        });

        Check.test("board: stale and jumps, reaching", () -> {
            fresh();
            step(1000, 40, ahead("camera", 300));
            step(4000, 40, ahead("camera", 300));
            Check.eq("stale before", step(2000, 40, ahead("camera", 300)), "camera@300 m~;");
            Check.eq("a jump back is a changed number: not stale", step(1000, 40, ahead("camera", 320)), "camera@320 m;");
            Check.eq("a jump of more than 150 m is a new sign, not stale",
                    step(1000, 40, ahead("camera", 900)), "camera@320 m;camera@900 m;");
            fresh();
            step(1000, 40, ahead("nopass", 100));
            step(1000, 40, ahead("nopass", 100));
            step(1000, 40, ahead("nopass", 80));
            Check.eq("reached: moving to in force is not stale", step(1000, 40), "nopass@;");
            Check.ok("not stale", !board.shown().get(0).stale);
        });

        Check.test("board: stale cell is dimmed with a grey question mark", () -> {
            fresh();
            step(1000, 50, ahead("camera", 300), ahead("80", 500));
            step(1000, 50, ahead("camera", 300), ahead("80", 500));
            for (int i = 0; i < 12; i++) step(1000, 50, ahead("camera", 300), ahead("80", 500 - 20 * (i + 1)));
            Board.Sign cam = board.shown().get(0);
            Board.Sign other = board.shown().get(1);
            Check.eq("STALE_ALPHA", Board.STALE_ALPHA, 128);
            Check.eq("camera alpha", cam.alpha(), 128);
            Check.eq("camera label", cam.label(), "?");
            Check.eq("other alpha", other.alpha(), 255);
            Check.eq("other label", other.label(), other.at);
        });

        Check.test("board: a stale cell recovers at once", () -> {
            fresh();
            for (int i = 0; i < 14; i++) step(1000, 50, ahead("camera", 300));
            Check.eq("stale", board.shown().get(0).alpha(), 128);
            step(1000, 50, ahead("camera", 250));
            Check.eq("alpha", board.shown().get(0).alpha(), 255);
            Check.eq("label", board.shown().get(0).label(), "250 m");
        });

        Check.test("board: signs in force are never dimmed", () -> {
            fresh();
            for (int i = 0; i < 30; i++) step(1000, 50, inForce("a"));
            Check.eq("alpha", board.shown().get(0).alpha(), 255);
            Check.eq("label", board.shown().get(0).label(), "");
        });
    }
}
