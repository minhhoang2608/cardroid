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
        Check.test("carActivityDetected", () -> {
            Check.ok("virtual device", PowerKey.carActivity(
                    "mCurrentFocus=Window{1 u0 com.google.android.projection.gearhead/com.google.android.apps.auto.carservice.CarVirtualDeviceActivity}"));
            Check.ok("other gearhead", PowerKey.carActivity("mFocusedApp=ActivityRecord{2 u0 com.google.android.projection.gearhead/.Foo t5}"));
            Check.ok("vietmap", !PowerKey.carActivity("mCurrentFocus=Window{1 u0 vn.vietmap.live/.MainActivity}"));
            Check.ok("launcher", !PowerKey.carActivity("mCurrentFocus=Window{1 u0 com.sec.android.app.launcher/.Home}"));
            Check.ok("null", !PowerKey.carActivity(null));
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
