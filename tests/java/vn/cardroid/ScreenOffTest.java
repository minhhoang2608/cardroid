package vn.cardroid;

/** ScreenOff: the option, its lock row and the lock rule (#42). */
final class ScreenOffTest {
    private ScreenOffTest() {
    }

    static void run() {
        boolean[] both = {false, true};
        Check.test("screenOffDefaultIsOffAndLockRowShown", () -> {
            Check.ok("default off", !ScreenOff.DEFAULT);
            Check.eq("key", ScreenOff.KEY, "screenoff");
            Check.ok("lock row shown", ScreenOff.lockRowShown(ScreenOff.DEFAULT));
        });
        Check.test("screenOffHidesLockRowAndItComesBack", () -> {
            Check.ok("hidden when on", !ScreenOff.lockRowShown(true));
            Check.ok("shown when off", ScreenOff.lockRowShown(false));
            for (boolean lock : both) Check.ok("lock value kept", ScreenOff.locked(lock, false, false) == lock);
        });
        Check.test("screenOffOffChangesNothing", () -> {
            for (boolean lock : both)
                for (boolean open : both)
                    Check.ok("1.1.0 formula", ScreenOff.locked(lock, open, false) == (lock && !open));
        });
        Check.test("screenOffUnlocks", () -> {
            for (boolean lock : both)
                for (boolean open : both) Check.ok("unlocked", !ScreenOff.locked(lock, open, true));
        });
        Check.test("panelOffOnlyInScreenOffModeWhenIdle", () -> {
            Check.ok("fires", ScreenOff.panelOff(true, true, false, false, true));
            Check.ok("not due", !ScreenOff.panelOff(true, true, false, false, false));
            Check.ok("already dark", !ScreenOff.panelOff(true, true, true, false, true));
            Check.ok("not interactive", !ScreenOff.panelOff(true, false, false, false, true));
            Check.ok("in call", !ScreenOff.panelOff(true, true, false, true, true));
            for (boolean a : both)
                for (boolean b : both)
                    for (boolean c : both)
                        for (boolean d : both) Check.ok("option off", !ScreenOff.panelOff(false, a, b, c, d));
        });
        Check.test("screenOffPanelOnAfterTouch", () -> {
            Check.ok("later touch", ScreenOff.panelOn(true, true, 2_000, 1_000));
            Check.ok("touch before", !ScreenOff.panelOn(true, true, 500, 1_000));
            Check.ok("touch at the same time", !ScreenOff.panelOn(true, true, 1_000, 1_000));
            Check.ok("not dark", !ScreenOff.panelOn(true, false, 2_000, 1_000));
            Check.ok("option off", !ScreenOff.panelOn(false, true, 2_000, 1_000));
            Check.ok("unreadable touch", !ScreenOff.panelOn(true, true, -1, 1_000));
        });
        Check.test("screenOffPowerWhileDarkStaysLit", () -> {
            Check.ok("lit", ScreenOff.afterPower(true) == ScreenOff.After.LIT);
        });
        Check.test("screenOffPowerWhileLitGoesDark", () -> {
            Check.ok("dark", ScreenOff.afterPower(false) == ScreenOff.After.DARK);
        });
        Check.test("screenOffPollsFastWhileDark", () -> {
            Check.ok("dark 250", ScreenOff.pollMs(true) == 250);
            Check.ok("lit 1000", ScreenOff.pollMs(false) == 1_000);
        });
    }
}
