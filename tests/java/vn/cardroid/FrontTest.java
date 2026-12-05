package vn.cardroid;

/** Front: the app on the phone's own screen, never Android Auto's virtual display. */
final class FrontTest {
    private FrontTest() {
    }

    static void run() {
        Check.test("multiDisplay", () -> {
            String dump = "ACTIVITY MANAGER ACTIVITIES (dumpsys activity activities)\n"
                    + "Display #0 (activities from top to bottom):\n"
                    + "  topResumedActivity=ActivityRecord{1a2b3c u0 com.sec.android.app.launcher/.activities.LauncherActivity t5}\n"
                    + "  Task id #5\n"
                    + "Display #422 (activities from top to bottom):\n"
                    + "  topResumedActivity=ActivityRecord{9f u0 com.google.android.projection.gearhead/.CarVirtualDeviceActivity t9}\n";
            Check.eq("display 0", Front.top(dump), "com.sec.android.app.launcher");
        });
        Check.test("onlyVirtual", () -> {
            Check.eq("virtual only", Front.top("Display #422 (x):\n  topResumedActivity=ActivityRecord{9 u0 com.google.android.projection.gearhead/.A t9}\n"), null);
        });
        Check.test("garbage", () -> {
            Check.eq("empty", Front.top(""), null);
            Check.eq("null", Front.top(null), null);
            Check.eq("garbage", Front.top("hello\nworld"), null);
            Check.eq("no line", Front.top("Display #0 (a):\n  Task id #1\n"), null);
        });
        Check.test("aosp", () -> {
            String dump = "Display #0 (activities from top to bottom):\n  ResumedActivity: ActivityRecord{abc u0 com.google.android.youtube/.HomeActivity t3}\n";
            Check.eq("aosp", Front.top(dump), "com.google.android.youtube");
        });
        Check.test("home", () -> {
            Check.eq("brief", Front.home("priority=0 preferredOrder=0 match=0x108000\ncom.sec.android.app.launcher/.activities.LauncherActivity\n"),
                    "com.sec.android.app.launcher");
            Check.eq("none", Front.home("No activity found"), null);
        });
    }
}
