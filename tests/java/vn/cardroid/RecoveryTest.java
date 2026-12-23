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
        Check.test("gateMatrix", () -> {
            String[] fronts = {"com.google.android.youtube", "vn.vietmap.live", "home", "vn.cardroid", null};
            for (String f : fronts) {
                for (boolean screenoff : new boolean[] {true, false}) {
                    for (boolean dark : new boolean[] {true, false}) {
                        for (boolean interactive : new boolean[] {true, false}) {
                            for (boolean idle : new boolean[] {true, false}) {
                                boolean want = (screenoff && dark) || !interactive
                                        || (idle && ("home".equals(f) || "vn.cardroid".equals(f)));
                                Check.eq("gate " + f + screenoff + dark + interactive + idle,
                                        Recovery.mayRecover(false, screenoff, dark, interactive, f, "home", idle), want);
                            }
                        }
                    }
                }
            }
        });
        Check.test("bubbleShownNeverRecovers", () -> {
            for (String f : new String[] {"home", "vn.cardroid", null})
                for (boolean b : new boolean[] {true, false})
                    Check.ok("shown", !Recovery.mayRecover(true, b, b, !b, f, "home", true));
        });
        Check.test("unreadableFrontHolds", () -> {
            Check.ok("null front", !Recovery.mayRecover(false, false, false, true, null, "home", true));
            Check.ok("unknown home", !Recovery.mayRecover(false, false, false, true, "home", null, true));
        });
        Check.test("userIdle", () -> {
            Recovery.UserIdle u = new Recovery.UserIdle();
            u.restart(0);
            Check.ok("not due at 14 s", !u.due(14_999));
            Check.ok("due at 15 s", u.due(15_000));
            u.touched(10_000);
            Check.ok("touch moves due", !u.due(24_999) && u.due(25_000));
            u.own(30_000, 31_000);
            u.touched(31_500);
            Check.ok("own window ignored", u.due(46_000));
            u.touched(40_000);
            Check.ok("later touch counts", !u.due(54_999) && u.due(55_000));
            u.restart(60_000);
            Check.ok("arriving restarts", !u.due(74_999));
        });
        Check.test("startAgain", () -> {
            Check.eq("screen off", names(Recovery.again(true, 6_000)), "vietmap,home");
            Check.eq("dim screen", names(Recovery.again(false, 6_000)), "vietmap,black");
            Check.eq("longer in front", Recovery.again(true, 6_000).get(0).sleepMs, 6_000L);
            Check.ok("each try is longer than the first", Recovery.AGAIN_MS[0] > 4_000 && Recovery.AGAIN_MS[1] > Recovery.AGAIN_MS[0]);
            Check.ok("no bubble on the home screen", Recovery.mayStartAgain(false, "home", "home", false));
            Check.ok("no bubble on our screen", Recovery.mayStartAgain(false, "vn.cardroid", "home", false));
            Check.ok("bubble seen", !Recovery.mayStartAgain(true, "home", "home", false));
            Check.ok("user touched", !Recovery.mayStartAgain(false, "home", "home", true));
            Check.ok("user in an app", !Recovery.mayStartAgain(false, "com.google.android.youtube", "home", false));
            Check.ok("front unreadable", !Recovery.mayStartAgain(false, null, "home", false));
        });
        Check.test("ownActionIsNoTouch", () -> {
            Recovery.UserIdle u = new Recovery.UserIdle();
            u.own(10_000, 10_200);
            Check.ok("our key", !u.isUser(10_100));
            Check.ok("just after", !u.isUser(10_200 + PowerKey.IGNORE_MS));
            Check.ok("unreadable", u.isUser(-1));
            Check.ok("later", u.isUser(10_201 + PowerKey.IGNORE_MS));
        });
        Check.test("heldText", () -> {
            Check.eq("title", Recovery.HELD_TITLE, "Mất tín hiệu");
            Check.eq("body", Recovery.HELD_BODY, "Nhìn biển báo trên đường");
            Check.ok("no reopen promise", !Recovery.HELD_BODY.contains("mở lại"));
        });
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
