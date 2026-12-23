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

        Check.test("board: a warning stays while its distance does not change", () -> {
            fresh();
            for (int i = 0; i < 120; i++) step(1000, ahead("redlight", 12), ahead("80", 500), inForce("a"));
            Check.eq("two minutes at a red light", board.key(), "redlight@12 m;80@500 m;a@;");
            Check.eq("driving on", step(1000, ahead("redlight", 8), ahead("80", 496), inForce("a")),
                    "redlight@8 m;80@496 m;a@;");
        });

        Check.test("board: a warning with a still distance leaves when Vietmap drops it", () -> {
            fresh();
            for (int i = 0; i < 30; i++) step(1000, ahead("camera", 300));
            step(1000);
            Check.eq("gone", step(1000), "");
        });
    }
}
