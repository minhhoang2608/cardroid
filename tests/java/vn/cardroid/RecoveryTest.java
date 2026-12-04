package vn.cardroid;

import java.util.List;

/** Recovery: screen-off mode never opens the dim screen; the default is the 1.1.0 sequence. */
final class RecoveryTest {
    private RecoveryTest() {
    }

    private static String names(List<Recovery.Step> steps) {
        StringBuilder b = new StringBuilder();
        for (Recovery.Step s : steps) b.append(b.length() == 0 ? "" : ",").append(s.name);
        return b.toString();
    }

    static void run() {
        Check.test("screenoffNeverStartsBlack", () -> {
            for (boolean vietmap : new boolean[] {true, false}) {
                for (Recovery.Step s : Recovery.steps(true, vietmap)) {
                    Check.ok("no BlackActivity in " + s.name, !s.command.contains("BlackActivity"));
                }
            }
            Check.eq("with vietmap", names(Recovery.steps(true, true)), "wake,vietmap,home");
            Check.eq("without vietmap", names(Recovery.steps(true, false)), "wake,home");
        });
        Check.test("defaultIsUnchanged", () -> {
            List<Recovery.Step> s = Recovery.steps(false, true);
            Check.eq("count", s.size(), 3);
            Check.eq("wake", s.get(0).command, "input keyevent KEYCODE_WAKEUP; wm dismiss-keyguard");
            Check.eq("vietmap", s.get(1).command, "am start -n vn.vietmap.live/.MainActivity");
            Check.eq("vietmap wait", s.get(1).sleepMs, 4_000L);
            Check.eq("black", s.get(2).command, "am start -n vn.cardroid/.BlackActivity");
            Check.eq("black wait", s.get(2).sleepMs, 2_000L);
            Check.eq("without vietmap", names(Recovery.steps(false, false)), "wake,black");
            Check.ok("black checks run", Recovery.blackChecks(false));
        });
        Check.test("screenoffSkipsBlackChecks", () -> {
            Check.ok("black checks off", !Recovery.blackChecks(true));
            List<Recovery.Step> s = Recovery.steps(true, true);
            Check.eq("ends on home", s.get(s.size() - 1).name, "home");
            Check.eq("home command", s.get(s.size() - 1).command, "input keyevent KEYCODE_HOME");
        });
        Check.test("recoveryWakeStepsNoBlackNoHome", () -> {
            Check.eq("only wake", names(Recovery.wakeSteps()), "wake");
            for (Recovery.Step s : Recovery.wakeSteps()) {
                Check.ok("no black", !s.command.contains("BlackActivity"));
                Check.ok("no home", !s.command.contains("KEYCODE_HOME"));
                Check.ok("no vietmap", !s.command.contains("vietmap"));
            }
        });
        Check.test("recoveryScreenOffNeverBlack", () -> {
            for (boolean vietmap : new boolean[] {false, true})
                for (Recovery.Step s : Recovery.steps(true, vietmap))
                    Check.ok("no black", !s.command.contains("BlackActivity"));
        });
    }
}
