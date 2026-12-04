package vn.cardroid;

/** IdleTimer: 15 s after the last touch (#44). */
final class IdleTimerTest {
    private IdleTimerTest() {
    }

    static void run() {
        Check.test("idleTimerDueAfterFifteenSeconds", () -> {
            IdleTimer t = new IdleTimer(IdleTimer.IDLE_MS);
            t.start(0);
            Check.ok("14 s", !t.due(14_000));
            Check.ok("15 s", t.due(15_000));
        });
        Check.test("idleTimerTouchRestarts", () -> {
            IdleTimer t = new IdleTimer(IdleTimer.IDLE_MS);
            t.start(0);
            t.touched(10_000);
            Check.ok("24.999 s", !t.due(24_999));
            Check.ok("25 s", t.due(25_000));
            t.touched(5_000);
            Check.ok("older touch ignored", t.due(25_000));
        });
        Check.test("idleTimerNeverDueWhenNotRunning", () -> {
            IdleTimer t = new IdleTimer(IdleTimer.IDLE_MS);
            Check.ok("not started", !t.due(1_000_000));
            t.start(0);
            t.stop();
            Check.ok("stopped", !t.due(1_000_000));
            t.touched(5);
            Check.ok("touch while stopped", !t.due(1_000_000));
        });
        Check.test("idleTimerLitPanelTimeline", () -> {
            IdleTimer t = new IdleTimer(IdleTimer.IDLE_MS);
            t.start(0);
            long at = 100_000;
            t.touched(at);
            Check.ok("10 s after touch", !ScreenOff.panelOff(true, true, false, false, t.due(at + 10_000)));
            Check.ok("15 s after touch", ScreenOff.panelOff(true, true, false, false, t.due(at + 15_000)));
            t.touched(at + 12_000);
            Check.ok("27 s still lit at 26 s", !t.due(at + 26_000));
            Check.ok("dark at 27 s", t.due(at + 27_000));
        });
        Check.test("lastActivityAosp", () -> {
            Check.ok("aosp", IdleTimer.parseLastUserActivity(" mLastUserActivityTime=94811299\n") == 94811299L);
            Check.ok("trailing", IdleTimer.parseLastUserActivity("mLastUserActivityTime=123 (5 ms ago)") == 123L);
        });
        Check.test("lastActivitySamsung", () -> {
            Check.ok("samsung",
                    IdleTimer.parseLastUserActivity(" mLastUserActivityTime(excludingAttention)=94811299") == 94811299L);
            String dump = "  lastUserActivityTime=94810346 (14513 ms ago)\n"
                    + " mLastUserActivityTime(excludingAttention)=94811299\n"
                    + "  lastUserActivityTime=94810346 (14513 ms ago)\n";
            Check.ok("full dump", IdleTimer.parseLastUserActivity(dump) == 94811299L);
            Check.ok("later valid line",
                    IdleTimer.parseLastUserActivity("mLastUserActivityTimeNoChangeLights=1\nmLastUserActivityTime=7") == 7L);
        });
        Check.test("lastActivityNeither", () -> {
            String[] bad = {"", "mLastUserActivityTime=", "mLastUserActivityTime(x)", "mLastUserActivityTime(x=5",
                "mLastUserActivityTime(x\n)=5", "lastUserActivityTime=94810346"};
            for (String b : bad) Check.ok("unreadable: " + b, IdleTimer.parseLastUserActivity(b) == -1L);
            Check.ok("null", IdleTimer.parseLastUserActivity(null) == -1L);
        });
        Check.test("lastActivityOverflow", () -> {
            Check.ok("30 digits", IdleTimer.parseLastUserActivity("mLastUserActivityTime=" + "9".repeat(30)) == -1L);
        });
    }
}
