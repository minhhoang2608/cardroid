package vn.cardroid;

/** Lift: the pick-up gesture option (#77). */
final class LiftTest {
    private LiftTest() {
    }

    static void run() {
        Check.test("liftWantedAllSixteen", () -> {
            for (int i = 0; i < 16; i++) {
                boolean a = (i & 1) != 0, b = (i & 2) != 0, c = (i & 4) != 0, d = (i & 8) != 0;
                Check.eq("combo " + i, Lift.wanted(a, b, c, d), i == 15);
            }
        });
        Check.test("liftNoSensorNeverWanted", () -> {
            Check.eq("no sensor", Lift.wanted(true, true, true, false), false);
            Check.eq("row hidden", Lift.rowShown(true, false), false);
        });
        Check.test("liftRowShown", () -> {
            Check.eq("both", Lift.rowShown(true, true), true);
            Check.eq("screenoff off", Lift.rowShown(false, true), false);
            Check.eq("neither", Lift.rowShown(false, false), false);
        });
        Check.test("liftDefaults", () -> {
            Check.eq("key", Lift.KEY, "lift");
            Check.eq("default", Lift.DEFAULT, true);
            Check.eq("fresh install", Lift.value(false, false), true);
            Check.eq("saved off", Lift.value(true, false), false);
            Check.eq("saved on", Lift.value(true, true), true);
        });
        Check.test("liftCounterCountsEachTrigger", () -> {
            long c = 0;
            long n1 = Lift.next(c);
            long n2 = Lift.next(n1);
            Check.eq("first", n1, 1L);
            Check.eq("second", n2, 2L);
        });
    }
}
