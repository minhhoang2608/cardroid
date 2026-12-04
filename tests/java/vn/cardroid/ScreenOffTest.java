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
    }
}
