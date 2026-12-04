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
        Check.test("locateNeverInUidMode", () -> {
            for (boolean boxKnown : new boolean[] {true, false}) {
                for (String state : new String[] {"ok", "nobubble", "nobackdrop", "none"}) {
                    Check.ok("no locate in uid mode", !Recovery.locate(true, boxKnown, state, true));
                    Check.eq("non-uid matches the old call", Recovery.locate(true, boxKnown, state, false),
                            Recovery.locate(true, boxKnown, state));
                }
            }
        });
        Check.test("uidStepsVietmapHome", () -> {
            Check.eq("steps", names(Recovery.steps(true, true, Recovery.locate(true, false, "nobubble", true))),
                    "wake,vietmap,home");
            Check.eq("black mode still opens black", names(Recovery.steps(false, true, false)), "wake,vietmap,black");
        });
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
        Check.test("locateWhenBoxUnknown", () -> {
            Check.ok("unknown", Recovery.locate(true, false, "ok"));
            Check.ok("known", !Recovery.locate(true, true, "ok"));
        });
        Check.test("locateWhenNotInPatch", () -> {
            Check.ok("nobubble", Recovery.locate(true, true, "nobubble"));
            Check.ok("nobackdrop", Recovery.locate(true, true, "nobackdrop"));
            for (boolean known : new boolean[] {true, false})
                for (String st : new String[] {"ok", "nobubble", "nobackdrop"})
                    Check.ok("default path", !Recovery.locate(false, known, st));
        });
        Check.test("locateStepsEndOnBlack", () -> {
            Check.eq("with vietmap", names(Recovery.steps(true, true, true)), "wake,vietmap,black");
            Check.eq("without vietmap", names(Recovery.steps(true, false, true)), "wake,black");
            Check.eq("no locate", names(Recovery.steps(true, true, false)), "wake,vietmap,home");
            Check.eq("home", Recovery.homeStep().command, "input keyevent KEYCODE_HOME");
        });
        Check.test("wideOnlyOverBackdrop", () -> {
            for (long n = 0; n < 8; n++) {
                Check.ok("no backdrop a", !Recovery.wide(false, true, n));
                Check.ok("no backdrop b", !Recovery.wide(false, false, n));
                Check.ok("locating", Recovery.wide(true, true, n));
                Check.eq("one in four", Recovery.wide(true, false, n), n % 4 == 0);
            }
        });
        Check.test("locateGoesHomeWhenFound", () -> {
            Recovery.Locate l = new Recovery.Locate();
            l.begin(0);
            Check.ok("active", l.active());
            Check.eq("not yet", l.next(500, false, true), Recovery.Next.NONE);
            Check.eq("found", l.next(1500, true, true), Recovery.Next.HOME_FOUND);
            Check.ok("done", !l.active());
        });
        Check.test("locateTimesOut", () -> {
            Recovery.Locate l = new Recovery.Locate();
            l.begin(0);
            Check.eq("found without backdrop", l.next(100, true, false), Recovery.Next.NONE);
            Check.eq("timeout", l.next(6001, false, true), Recovery.Next.HOME_TIMEOUT);
            Check.ok("done", !l.active());
        });
    }
}
