package vn.cardroid;

/** PowerKey: the power button read from its input device (#71). */
final class PowerKeyTest {
    private PowerKeyTest() {
    }

    private static final String LP = "add device 1: /dev/input/event7\n  name:     \"mtk-tpd\"\n  events:\n    KEY (0001): BTN_TOUCH\n"
            + "add device 2: /dev/input/event3\n  name:     \"mtk-pmic-keys\"\n  events:\n    KEY (0001): KEY_VOLUMEDOWN KEY_VOLUMEUP KEY_POWER\n"
            + "add device 3: /dev/input/event0\n  name:     \"gpio-keys\"\n  events:\n    KEY (0001): KEY_HOME\n";

    static void run() {
        Check.test("powerKeyDeviceFoundByName", () -> {
            Check.eq("odd number", PowerKey.device(LP), "/dev/input/event3");
            Check.eq("last device", PowerKey.device("add device 1: /dev/input/event12\n  name:     \"mtk-pmic-keys\"\n  events:\n    KEY (0001): KEY_POWER\n"),
                    "/dev/input/event12");
        });
        Check.test("powerKeyDeviceMissing", () -> {
            Check.eq("no such name", PowerKey.device(LP.replace("mtk-pmic-keys", "other-keys")), null);
            Check.eq("no KEY_POWER", PowerKey.device(LP.replace("KEY_POWER", "KEY_MENU")), null);
            Check.eq("empty", PowerKey.device(""), null);
            Check.eq("null", PowerKey.device(null), null);
        });
        Check.test("powerKeyOnlyDownCounts", () -> {
            Check.ok("down", PowerKey.down("[  1234.5] /dev/input/event3: EV_KEY       KEY_POWER            DOWN"));
            Check.ok("down no prefix", PowerKey.down("EV_KEY       KEY_POWER            DOWN"));
            Check.ok("up", !PowerKey.down("/dev/input/event3: EV_KEY       KEY_POWER            UP"));
            Check.ok("repeat", !PowerKey.down("/dev/input/event3: EV_KEY       KEY_POWER            REPEAT"));
            Check.ok("other key", !PowerKey.down("/dev/input/event3: EV_KEY       KEY_VOLUMEUP         DOWN"));
            Check.ok("sync", !PowerKey.down("/dev/input/event3: EV_SYN       SYN_REPORT           00000000"));
            Check.ok("garbage", !PowerKey.down("hello") && !PowerKey.down("") && !PowerKey.down(null));
        });
        Check.test("powerToggleDarkToLit", () -> Check.eq("dark", PowerKey.action(true, true, false, true, true), PowerKey.Action.LIT));
        Check.test("powerToggleLitToDark", () -> Check.eq("lit", PowerKey.action(true, true, false, true, false), PowerKey.Action.DARK));
        Check.test("powerAfterCarGoneStaysLit", () -> {
            Check.eq("lit", PowerKey.action(true, true, false, false, false), PowerKey.Action.LIT);
            Check.eq("dark", PowerKey.action(true, true, false, false, true), PowerKey.Action.LIT);
        });
        Check.test("powerSleptDarkTargetPanelOffFirst", () -> {
            Check.eq("dark", String.join(",", PowerKey.wakeOrder(PowerKey.Action.DARK)), "off,wake,off");
            Check.eq("lit", String.join(",", PowerKey.wakeOrder(PowerKey.Action.LIT)), "wake,on");
        });
        Check.test("carBlankingNeedsVirtualDeviceActivity", () -> {
            Check.ok("virtual device", PowerKey.carBlanking(
                    "mCurrentFocus=Window{1 u0 com.google.android.projection.gearhead/com.google.android.apps.auto.carservice.CarVirtualDeviceActivity}"));
            Check.ok("other gearhead", !PowerKey.carBlanking("mFocusedApp=ActivityRecord{2 u0 com.google.android.projection.gearhead/.Foo t5}"));
            Check.ok("vietmap", !PowerKey.carBlanking("mCurrentFocus=Window{1 u0 vn.vietmap.live/.MainActivity}"));
            Check.ok("launcher", !PowerKey.carBlanking("mCurrentFocus=Window{1 u0 com.sec.android.app.launcher/.Home}"));
            Check.ok("null", !PowerKey.carBlanking(null));
        });
        Check.test("awaitCarBlankingFindsLateActivity", () -> {
            int[] polls = {0};
            long[] slept = {0};
            boolean found = PowerKey.awaitCarBlanking(() -> ++polls[0] >= 3 ? "gearhead/.CarVirtualDeviceActivity com.google.android.projection.gearhead/x" : "vn.vietmap.live/.Main",
                    ms -> slept[0] += ms, PowerKey.CAR_POLL_MS, PowerKey.CAR_POLL_STEP_MS);
            Check.ok("found", found);
            Check.ok("within a second", slept[0] <= 1_000);
        });
        Check.test("awaitCarBlankingGivesUpAfterOneSecond", () -> {
            long[] slept = {0};
            boolean found = PowerKey.awaitCarBlanking(() -> "vn.vietmap.live/.Main", ms -> slept[0] += ms,
                    PowerKey.CAR_POLL_MS, PowerKey.CAR_POLL_STEP_MS);
            Check.ok("not found", !found);
            Check.ok("one second", slept[0] == 1_000);
        });
        Check.test("pressCarFocusedInjectsOnce", () -> {
            for (PowerKey.Action a : new PowerKey.Action[] {PowerKey.Action.LIT, PowerKey.Action.DARK}) {
                int n = 0;
                for (String s : PowerKey.pressSteps(false, true, a)) if (s.equals("power")) n++;
                Check.ok("once " + a, n == 1);
            }
        });
        Check.test("pressNotFocusedNoInjection", () -> {
            Check.eq("dark", String.join(",", PowerKey.pressSteps(false, false, PowerKey.Action.DARK)), "off");
            Check.eq("lit", String.join(",", PowerKey.pressSteps(false, false, PowerKey.Action.LIT)), "on");
        });
        Check.test("pressAsleepKeepsWakeOrder", () -> {
            for (PowerKey.Action a : new PowerKey.Action[] {PowerKey.Action.LIT, PowerKey.Action.DARK}) {
                String got = String.join(",", PowerKey.pressSteps(true, true, a));
                Check.eq("wake order " + a, got, String.join(",", PowerKey.wakeOrder(a)));
                Check.ok("no power " + a, !got.contains("power"));
            }
        });
        Check.test("pressDarkTargetPanelOffBeforePower", () -> {
            Check.eq("dark", String.join(",", PowerKey.pressSteps(false, true, PowerKey.Action.DARK)), "off,power,off");
            Check.eq("lit", String.join(",", PowerKey.pressSteps(false, true, PowerKey.Action.LIT)), "power,on");
        });
        Check.test("injectedPowerIsNotATouch", () -> {
            long at = 20_000;
            Check.ok("inside window", !PowerKey.touchCounts(at + 500, 5_000, PowerKey.ignoreFrom(at), PowerKey.ignoreUntil(at)));
            Check.ok("after window", PowerKey.touchCounts(at + PowerKey.IGNORE_MS + 1, 5_000, PowerKey.ignoreFrom(at), PowerKey.ignoreUntil(at)));
        });
        Check.test("recoveryQuietAroundPress", () -> {
            Check.ok("inside", PowerKey.recoveryQuiet(10_000, 5_000));
            Check.ok("after", !PowerKey.recoveryQuiet(5_000 + PowerKey.QUIET_MS, 5_000));
            Check.ok("no press", !PowerKey.recoveryQuiet(10_000, 0));
        });
        Check.test("recoveryHoldWindow", () -> {
            Check.eq("window", 15_000L, PowerKey.QUIET_MS);
            Check.ok("inside", PowerKey.recoveryQuiet(5_000 + 14_999, 5_000));
            Check.ok("edge", !PowerKey.recoveryQuiet(5_000 + 15_000, 5_000));
            Check.ok("no press", !PowerKey.recoveryQuiet(100_000, 0));
        });
        Check.test("powerPressIsNotATouch", () -> {
            long press = 10_000;
            long from = PowerKey.ignoreFrom(press);
            long until = PowerKey.ignoreUntil(press);
            Check.ok("at the press", !PowerKey.touchCounts(press, 5_000, from, until));
            Check.ok("our key events", !PowerKey.touchCounts(press + 1_000, 5_000, from, until));
            Check.ok("later touch", PowerKey.touchCounts(until + 1, 5_000, from, until));
            Check.ok("touch before the press", PowerKey.touchCounts(from - 1, 5_000, from, until));
            Check.ok("before dark", !PowerKey.touchCounts(4_000, 5_000, from, until));
        });
        Check.test("powerIgnoredInCallOptionOffAlertsOff", () -> {
            Check.eq("call", PowerKey.action(true, true, true, true, true), PowerKey.Action.NONE);
            Check.eq("option off", PowerKey.action(false, true, false, true, true), PowerKey.Action.NONE);
            Check.eq("alerts off", PowerKey.action(true, false, false, true, false), PowerKey.Action.NONE);
        });
    }
}
