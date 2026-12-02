package vn.cardroid;

/** Call: an active phone call forces "Mất tín hiệu" unless the bubble is read fresh. */
final class CallTest {
    private CallTest() {
    }

    private static Call.Gate okFrames(long from, long to, long step, int call) {
        Call.Gate g = new Call.Gate();
        for (long t = from; t <= to; t += step) Check.ok("ok frame at " + t + " is not lost", !g.forceLost(call, true, t));
        return g;
    }

    static void run() {
        Check.test("fromMode", () -> {
            Check.eq("normal", Call.fromMode(0), Call.IDLE);
            Check.eq("ringtone", Call.fromMode(1), Call.RINGING);
            Check.eq("in call", Call.fromMode(2), Call.IN_CALL);
            Check.eq("in communication", Call.fromMode(3), Call.IN_CALL);
            Check.eq("screening", Call.fromMode(4), Call.IN_CALL);
            Check.eq("unknown", Call.fromMode(9), Call.IDLE);
            Check.eq("negative", Call.fromMode(-2), Call.IDLE);
        });
        Check.test("ringingForcesLostImmediately", () -> {
            Call.Gate g = okFrames(0, 900, 100, Call.RINGING);
            Check.ok("non-ok frame inside the grace window is lost", g.forceLost(Call.RINGING, false, 1000));
            Call.Gate idle = okFrames(0, 900, 100, Call.IDLE);
            Check.ok("no call keeps the grace", !idle.forceLost(Call.IDLE, false, 1000));
        });
        Check.test("inCallUnreadableBubbleForcesLost", () -> {
            Call.Gate g = okFrames(0, 900, 100, Call.IN_CALL);
            Check.ok("non-ok frame is lost", g.forceLost(Call.IN_CALL, false, 1000));
            Call.Gate h = okFrames(0, 900, 100, Call.IN_CALL);
            Check.ok("frames stop, still fresh at 2400", !h.tick(Call.IN_CALL, 2400));
            Check.ok("frames stop, lost after 1.5 s", h.tick(Call.IN_CALL, 2401));
            Check.ok("no call, tick never forces", !h.tick(Call.IDLE, 60_000));
        });
        Check.test("idleAndFreshReadingResumesWithin5s", () -> {
            Call.Gate g = okFrames(0, 900, 100, Call.IN_CALL);
            Check.ok("lost during the call", g.forceLost(Call.IN_CALL, false, 1000));
            Check.ok("still lost at 19000", g.tick(Call.IN_CALL, 19_000));
            Check.ok("call over: tick is false", !g.tick(Call.IDLE, 20_000));
            Check.ok("fresh frame after the call", !g.forceLost(Call.IDLE, true, 20_500));
            Check.ok("a bad frame after the call keeps the grace", !g.forceLost(Call.IDLE, false, 21_000));
        });
        Check.test("callWithFreshReadingKeepsReadings", () -> {
            Call.Gate g = new Call.Gate();
            for (long t = 0; t <= 10_000; t += 500) {
                Check.ok("ok at " + t, !g.forceLost(Call.IN_CALL, true, t));
                Check.ok("tick at " + t, !g.tick(Call.IN_CALL, t + 250));
            }
            Check.ok("then a bad frame is lost", g.forceLost(Call.IN_CALL, false, 10_500));
        });
    }
}
