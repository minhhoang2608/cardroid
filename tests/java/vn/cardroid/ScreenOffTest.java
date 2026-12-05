package vn.cardroid;

/** ScreenOff: the option, its lock row and the lock rule (#42). */
final class ScreenOffTest {
    private ScreenOffTest() {
    }

    static void run() {
        Check.test("noBackdropText", () -> {
            String[] on = ScreenOff.noBackdrop(true);
            Check.eq("on title", on[0], "Mất tín hiệu");
            Check.eq("on body", on[1], "Nhìn biển báo trên đường");
            Check.ok("no black screen when on", !on[0].contains("đen") && !on[1].contains("đen"));
            String[] off = ScreenOff.noBackdrop(false);
            Check.eq("off title", off[0], "Tạm dừng");
            Check.eq("off body", off[1], "Sắp tự mở lại màn hình đen");
        });
        Check.test("darkIgnoresUserActivityWhenTouchRead", () -> {
            Check.ok("activity, no tap", !ScreenOff.panelOn(true, true, true, 0, 5_000, 1_000, 0, 0));
            Check.ok("double tap after dark", ScreenOff.panelOn(true, true, true, 3_000, 5_000, 1_000, 0, 0));
            Check.ok("lit", !ScreenOff.panelOn(true, false, true, 3_000, 5_000, 1_000, 0, 0));
            Check.ok("option off", !ScreenOff.panelOn(false, true, true, 3_000, 5_000, 1_000, 0, 0));
        });
        Check.test("tapBeforeDarkIgnored", () -> Check.ok("old tap", !ScreenOff.panelOn(true, true, true, 900, 5_000, 1_000, 0, 0)));
        Check.test("darkFallbackWithoutTouchDevice", () -> {
            Check.ok("touch lights", ScreenOff.panelOn(true, true, false, 0, 5_000, 1_000, 0, 0));
            Check.ok("power window ignored", !ScreenOff.panelOn(true, true, false, 0, 5_000, 1_000, 4_000, 6_000));
        });
        Check.test("liftStartOnlySetsSeen", () -> {
            Check.ok("unseen 0", !ScreenOff.liftTriggered(ScreenOff.LIFT_UNSEEN, 0));
            Check.ok("unseen 7", !ScreenOff.liftTriggered(ScreenOff.LIFT_UNSEEN, 7));
        });
        Check.test("liftCountMoves", () -> {
            Check.ok("same", !ScreenOff.liftTriggered(3, 3));
            Check.ok("plus one", ScreenOff.liftTriggered(3, 4));
            Check.ok("plus two", ScreenOff.liftTriggered(3, 5));
        });
        Check.test("liftMissingKeyNeverTriggers", () -> {
            long[] answers = {0, 0, 1, 1};
            long seen = ScreenOff.LIFT_UNSEEN;
            for (int i = 0; i < answers.length; i++) {
                Check.ok("step " + i, ScreenOff.liftTriggered(seen, answers[i]) == (i == 2));
                seen = answers[i];
            }
        });
        Check.test("liftLightsOnlyWhenAllHold", () -> {
            for (boolean a : new boolean[] {false, true})
                for (boolean b : new boolean[] {false, true})
                    for (boolean c : new boolean[] {false, true})
                        Check.ok("combo", ScreenOff.liftLights(a, b, c) == (a && b && c));
        });
        Check.test("screenOffSubtitle", () -> Check.eq("text", ScreenOff.SUBTITLE, "Chạm 2 lần hoặc bấm nút nguồn để sáng lại"));
        boolean[] both = {false, true};
        Check.test("guardOnWhenDark", () -> {
            Check.ok("fresh", ScreenOff.guardWanted(true, true, true, 0));
            Check.ok("edge", ScreenOff.guardWanted(true, true, true, 2_999));
        });
        Check.test("guardOffWhenLitOrStoppedOrOptionOff", () -> {
            Check.ok("lit", !ScreenOff.guardWanted(true, true, false, 0));
            Check.ok("alerts off", !ScreenOff.guardWanted(true, false, true, 0));
            Check.ok("option off", !ScreenOff.guardWanted(false, true, true, 0));
        });
        Check.test("guardBackWhenDarkAgain", () -> {
            boolean[] dark = {true, false, true};
            boolean[] want = {true, false, true};
            for (int i = 0; i < dark.length; i++)
                Check.ok("step " + i, ScreenOff.guardWanted(true, true, dark[i], 10) == want[i]);
        });
        Check.test("guardOffWhenReaderGone", () -> {
            Check.ok("stale", !ScreenOff.guardWanted(true, true, true, 3_001));
            Check.ok("never seen", !ScreenOff.guardWanted(true, true, true, Long.MAX_VALUE / 2));
            Check.ok("negative", !ScreenOff.guardWanted(true, true, true, -1));
        });
        Check.test("screenOffDefaultIsOnAndLockRowHidden", () -> {
            Check.ok("default on", ScreenOff.DEFAULT);
            Check.eq("key", ScreenOff.KEY, "screenoff");
            Check.ok("lock row hidden", !ScreenOff.lockRowShown(ScreenOff.DEFAULT));
        });
        Check.test("screenOffFreshInstallReadsOn", () -> {
            Check.ok("nothing saved", ScreenOff.value(false, false));
            Check.ok("nothing saved, default read", ScreenOff.value(false, true));
        });
        Check.test("screenOffSavedValueWins", () -> {
            Check.ok("saved off", !ScreenOff.value(true, false));
            Check.ok("saved on", ScreenOff.value(true, true));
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
        Check.test("screenOffResetsTapsOnlyOnDarkEdge", () -> {
            boolean was = false;
            int resets = 0;
            for (int i = 0; i < 6; i++) {
                if (ScreenOff.resetTaps(was, true)) resets++;
                was = true;
            }
            Check.ok("once while dark", resets == 1);
            Check.ok("lit never", !ScreenOff.resetTaps(true, false) && !ScreenOff.resetTaps(false, false));
            Check.ok("again after lit", ScreenOff.resetTaps(false, true));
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
        trips();
    }

    private static final int I = Call.IDLE, R = Call.RINGING, C = Call.IN_CALL;

    private static void trips() {
        Check.test("tripRingingWhileDarkLightsPanel", () -> {
            ScreenOff.Trip t = new ScreenOff.Trip();
            t.next(true, I, true, true);
            Check.ok("ring", t.next(true, R, true, true) == ScreenOff.Event.CALL_LIGHT);
        });
        Check.test("tripInCallWhileDarkLightsPanel", () -> {
            ScreenOff.Trip t = new ScreenOff.Trip();
            t.next(true, I, true, true);
            Check.ok("in call", t.next(true, C, true, true) == ScreenOff.Event.CALL_LIGHT);
        });
        Check.test("tripCallWhileLitDoesNothing", () -> {
            ScreenOff.Trip t = new ScreenOff.Trip();
            t.next(true, I, true, false);
            Check.ok("lit", t.next(true, R, true, false) == ScreenOff.Event.NONE);
        });
        Check.test("tripCallLightsOnlyOnce", () -> {
            ScreenOff.Trip t = new ScreenOff.Trip();
            t.next(true, I, true, true);
            t.next(true, R, true, true);
            Check.ok("again", t.next(true, R, true, true) == ScreenOff.Event.NONE);
            Check.ok("answered", t.next(true, C, true, true) == ScreenOff.Event.NONE);
        });
        Check.test("tripCallEndedRestartsIdle", () -> {
            ScreenOff.Trip t = new ScreenOff.Trip();
            t.next(true, C, true, false);
            Check.ok("ended", t.next(true, I, true, false) == ScreenOff.Event.CALL_ENDED);
            IdleTimer idle = new IdleTimer(IdleTimer.IDLE_MS);
            idle.start(100_000);
            Check.ok("not due", !idle.due(100_000 + IdleTimer.IDLE_MS - 100));
            Check.ok("due", idle.due(100_000 + IdleTimer.IDLE_MS));
        });
        Check.test("tripCallEndedAfterCarGoneStaysLit", () -> {
            ScreenOff.Trip t = new ScreenOff.Trip();
            t.next(true, C, true, false);
            Check.ok("gone", t.next(true, C, false, false) == ScreenOff.Event.CAR_GONE);
            Check.ok("ended", t.next(true, I, false, false) == ScreenOff.Event.NONE);
            Check.ok("no dark", !t.mayDark());
        });
        Check.test("tripCarGoneLightsAndNeverDarkAgain", () -> {
            ScreenOff.Trip t = new ScreenOff.Trip();
            t.next(true, I, true, false);
            Check.ok("mayDark", t.mayDark());
            Check.ok("gone", t.next(true, I, false, true) == ScreenOff.Event.CAR_GONE);
            Check.ok("call", t.next(true, R, false, true) == ScreenOff.Event.NONE);
            Check.ok("idle", t.next(true, I, false, false) == ScreenOff.Event.NONE);
            Check.ok("no dark", !t.mayDark());
        });
        Check.test("tripManualStartWithoutCarNoCarGone", () -> {
            ScreenOff.Trip t = new ScreenOff.Trip();
            for (int i = 0; i < 3; i++) Check.ok("none", t.next(true, I, false, false) == ScreenOff.Event.NONE);
            Check.ok("mayDark", t.mayDark());
        });
        Check.test("tripReconnectAfterCarGone", () -> {
            ScreenOff.Trip t = new ScreenOff.Trip();
            t.next(true, I, true, false);
            t.next(true, I, false, false);
            Check.ok("back", t.next(true, I, true, false) == ScreenOff.Event.RECONNECT);
            Check.ok("mayDark", t.mayDark());
            Check.ok("once", t.next(true, I, true, false) == ScreenOff.Event.NONE);
        });
        Check.test("tripReconnectWithOptionOffIsNone", () -> {
            ScreenOff.Trip t = new ScreenOff.Trip();
            t.next(false, I, true, false);
            Check.ok("gone", t.next(false, I, false, false) == ScreenOff.Event.NONE);
            Check.ok("back", t.next(false, I, true, false) == ScreenOff.Event.NONE);
            Check.ok("mayDark", t.mayDark());
        });
        Check.test("tripResetForgetsCarGone", () -> {
            ScreenOff.Trip t = new ScreenOff.Trip();
            t.next(true, I, true, false);
            t.next(true, I, false, false);
            t.reset();
            Check.ok("mayDark", t.mayDark());
            Check.ok("fresh", t.next(true, I, true, false) == ScreenOff.Event.NONE);
        });
        Check.test("tripOptionOffAlwaysNone", () -> {
            boolean[] both = {false, true};
            int[] calls = {I, R, C};
            ScreenOff.Trip t = new ScreenOff.Trip();
            for (int c : calls) for (boolean car : both) for (boolean d : both)
                Check.ok("none", t.next(false, c, car, d) == ScreenOff.Event.NONE);
        });
        Check.test("screenOffLightNow", () -> {
            Check.ok("option off", ScreenOff.lightNow(true, false, true));
            Check.ok("stop", ScreenOff.lightNow(true, true, false));
            Check.ok("stop, option off", ScreenOff.lightNow(false, false, false));
            Check.ok("running", !ScreenOff.lightNow(true, true, true));
            Check.ok("1.1.0 mode", !ScreenOff.lightNow(false, false, true));
            Check.ok("option on", !ScreenOff.lightNow(false, true, true));
        });
        Check.test("screenOffLightOnStart", () -> {
            Check.ok("interactive", ScreenOff.lightOnStart(1));
            Check.ok("asleep", !ScreenOff.lightOnStart(0));
            Check.ok("unknown", !ScreenOff.lightOnStart(-1));
        });
        Check.test("screenOffRestartReader", () -> {
            Check.ok("died", ScreenOff.restartReader(true, false, true));
            Check.ok("still dead", !ScreenOff.restartReader(false, false, true));
            Check.ok("alive", !ScreenOff.restartReader(true, true, true));
            Check.ok("not live", !ScreenOff.restartReader(true, false, false));
        });
        Check.test("screenOffNoReconnectAfterOptionOff", () -> {
            ScreenOff.Trip t = new ScreenOff.Trip();
            t.next(true, Call.IDLE, true, false);
            t.next(false, Call.IDLE, true, false);
            Check.ok("gone", t.next(false, Call.IDLE, false, false) == ScreenOff.Event.NONE);
            Check.ok("may dark", t.mayDark());
            Check.ok("back", t.next(false, Call.IDLE, true, false) == ScreenOff.Event.NONE);
        });
        Check.test("recoverKeepsDarkPanelDark", () -> {
            Check.ok("dark", ScreenOff.afterRecover(true, true, true) == ScreenOff.After.DARK);
            Check.ok("was lit", ScreenOff.afterRecover(true, false, true) == ScreenOff.After.LIT);
            Check.ok("mode off", ScreenOff.afterRecover(false, true, true) == ScreenOff.After.LIT);
            Check.ok("car gone", ScreenOff.afterRecover(true, true, false) == ScreenOff.After.LIT);
        });
        Check.test("powerModeOff", () -> {
            Check.eq("off", 0, ScreenOff.powerMode(sample(111, "Off"), new long[] {111}));
        });
        Check.test("powerModeOn", () -> {
            Check.eq("on", 1, ScreenOff.powerMode(sample(111, "On"), new long[] {111}));
        });
        Check.test("powerModeSeveralDisplays", () -> {
            String two = sample(111, "Off") + sample(222, "On");
            Check.eq("follows ids", 0, ScreenOff.powerMode(two, new long[] {111}));
            Check.eq("any on", 1, ScreenOff.powerMode(two, new long[] {111, 222}));
            Check.eq("several no ids", -1, ScreenOff.powerMode(two, new long[0]));
            Check.eq("single no ids", 0, ScreenOff.powerMode(sample(111, "Off"), new long[0]));
        });
        Check.test("powerModeVirtualAfterOff", () -> {
            Check.eq("off", 0, ScreenOff.powerMode(withCar("Off"), new long[] {4627039422300187648L}));
        });
        Check.test("powerModeVirtualAfterOn", () -> {
            Check.eq("on", 1, ScreenOff.powerMode(withCar("On"), new long[] {4627039422300187648L}));
        });
        Check.test("powerModeVirtualNoIds", () -> {
            Check.eq("empty ids", -1, ScreenOff.powerMode(withCar("Off"), new long[0]));
            Check.eq("null ids", -1, ScreenOff.powerMode(withCar("Off"), null));
        });
        Check.test("powerModeVirtualFirst", () -> {
            String d = withCar("Off");
            int at = d.indexOf("Virtual Display");
            String swapped = d.substring(at) + d.substring(0, at);
            Check.eq("virtual first", 0, ScreenOff.powerMode(swapped, new long[] {4627039422300187648L}));
        });
        Check.test("powerModeOtherHeader", () -> {
            String d = sample(111, "Off") + "Layer stack 0\n  powerMode=On\n";
            Check.eq("unknown header", 0, ScreenOff.powerMode(d, new long[] {111}));
        });
        Check.test("powerModeVirtualIdNotPhys", () -> {
            String d = "Virtual Display 222\n  name=\"x\"\n  powerMode=On\n";
            Check.eq("virtual id", -1, ScreenOff.powerMode(d, new long[] {222}));
        });
        Check.test("powerModeGarbage", () -> {
            long[] ids = {111};
            Check.eq("null", -1, ScreenOff.powerMode(null, ids));
            Check.eq("empty", -1, ScreenOff.powerMode("", ids));
            Check.eq("no service", -1, ScreenOff.powerMode("Can't find service: SurfaceFlinger", ids));
            Check.eq("no mode", -1, ScreenOff.powerMode("Display 111 (physical):\n  other=1\n", ids));
            Check.eq("doze", -1, ScreenOff.powerMode(sample(111, "Doze"), ids));
            Check.eq("unknown id", -1, ScreenOff.powerMode(sample(222, "On"), ids));
        });
        Check.test("litBySystemDecision", () -> {
            Check.ok("lit", ScreenOff.litBySystem(true, 1, false, 10_000, 5_000));
            Check.ok("not dark", !ScreenOff.litBySystem(false, 1, false, 10_000, 5_000));
            Check.ok("mode off", !ScreenOff.litBySystem(true, 0, false, 10_000, 5_000));
            Check.ok("mode unknown", !ScreenOff.litBySystem(true, -1, false, 10_000, 5_000));
            Check.ok("busy", !ScreenOff.litBySystem(true, 1, true, 10_000, 5_000));
            Check.ok("grace", !ScreenOff.litBySystem(true, 1, false, 5_000 + ScreenOff.LIT_GRACE_MS - 1, 5_000));
        });
        Check.test("afterRecoverDarkAgain", () -> {
            // darkBefore is taken at the start of the recovery, so a flag cleared meanwhile does not matter.
            Check.ok("dark again", ScreenOff.afterRecover(true, true, true) == ScreenOff.After.DARK);
        });
    }
    private static String withCar(String mode) {
        return "Display 4627039422300187648 (physical, \"Integrated display\"):\n"
                + "  port=0\n  connectionType=Internal\n  powerMode=" + mode + "\n"
                + "Virtual Display 11529215048938027004\n  name=\"ShellDisplay\"\n  powerMode=On\n"
                + "Virtual Display 11529215048938027005\n  name=\"Dashboard\"\n  powerMode=On\n";
    }
    private static String sample(long id, String mode) {
        return "Display " + id + " (physical, \"Integrated display\"):\n    powerMode=" + mode + "\n    activeConfig=1\n";
    }
}
