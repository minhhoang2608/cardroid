package vn.cardroid;

/** The red slot: raised by two readings, kept while Vietmap shows 0 km/h for a late GPS, dropped otherwise. */
final class OverLimitTest {
    private OverLimitTest() {
    }

    private static OverLimit red(int speed) {
        OverLimit o = new OverLimit();
        o.update(true, speed, 0);
        o.update(true, speed, 1_000);
        return o;
    }

    static void run() {
        Check.test("over limit: two readings", () -> {
            OverLimit o = new OverLimit();
            Check.ok("one is not enough", !o.update(true, 70, 0));
            Check.ok("two are", o.update(true, 70, 250));
        });
        Check.test("over limit: late GPS", () -> {
            OverLimit o = red(80);
            Check.ok("0 km/h keeps red", o.update(false, 0, 1_250));
            Check.ok("until 5 s", o.update(false, 0, 6_000));
            Check.ok("then not", !o.update(false, 0, 6_001));
            Check.ok("and does not come back", !o.update(false, 0, 6_250));
        });
        Check.test("over limit: red again after a late GPS", () -> {
            OverLimit o = red(80);
            o.update(false, 0, 2_000);
            Check.ok("no gap", o.update(true, 79, 3_000));
            Check.ok("held afresh", o.update(false, 0, 7_900));
        });
        Check.test("over limit: really slower", () -> {
            Check.ok("under the limit", !red(62).update(false, 59, 1_250));
            Check.ok("unreadable speed", !red(62).update(false, -1, 1_250));
            OverLimit o = red(62);
            o.update(false, 59, 1_250);
            Check.ok("0 after that", !o.update(false, 0, 1_500));
            Check.ok("walking pace to 0", !red(15).update(false, 0, 1_250));
        });
        Check.test("over limit: one red reading is not held", () -> {
            OverLimit o = new OverLimit();
            o.update(true, 80, 0);
            Check.ok("not red", !o.update(false, 0, 250));
        });
        Check.test("over limit: reset", () -> {
            OverLimit o = red(80);
            o.reset();
            Check.ok("nothing held", !o.update(false, 0, 1_250));
        });
    }
}
