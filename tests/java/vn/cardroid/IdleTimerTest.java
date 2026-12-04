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
    }
}
