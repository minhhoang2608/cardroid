package vn.cardroid;

import java.util.ArrayList;
import java.util.List;

/**
 * A very small test harness: no JUnit, so the tests build with javac alone, like the app.
 * Run with tests/run.sh. Exits with status 1 when a check fails.
 */
public final class Check {
    private static int passed;
    private static final List<String> failures = new ArrayList<>();
    private static String current = "";

    private Check() {
    }

    static void test(String name, Runnable body) {
        current = name;
        try {
            body.run();
        } catch (RuntimeException e) {
            fail("threw " + e);
        }
    }

    static void eq(String what, Object got, Object want) {
        if (String.valueOf(got).equals(String.valueOf(want))) {
            passed++;
        } else {
            fail(what + ": got <" + got + ">, want <" + want + ">");
        }
    }

    static void ok(String what, boolean cond) {
        if (cond) passed++;
        else fail(what);
    }

    static void fail(String message) {
        failures.add(current + " - " + message);
    }

    public static void main(String[] args) throws Exception {
        String suite = args.length > 0 ? args[0] : "all";
        if (suite.equals("unit") || suite.equals("all")) {
            BoardTest.run();
            KindsTest.run();
            CallTest.run();
            ReaderVersionTest.run();
            NoShizukuTest.run();
            DiagLogTest.run();
            CellsTest.run();
            DiagTest.run();
            DiagLiveTest.run();
            ScreenOffTest.run();
            RecoveryTest.run();
            FrontTest.run();
            IdleTimerTest.run();
            PatchAreaTest.run();
            PowerKeyTest.run();
            TapTest.run();
            LiftTest.run();
            LayersTest.run();
            SearchTest.run();
            AppVersionTest.run();
            OverLimitTest.run();
        }
        if (suite.equals("golden") || suite.equals("all")) {
            ReaderGoldenTest.run(args.length > 1 ? args[1] : "tests/golden", args.length > 2 ? args[2] : "app/assets/templates.txt");
            QuestionTest.run(args.length > 1 ? args[1] : "tests/golden", args.length > 2 ? args[2] : "app/assets/templates.txt");
            RedBorderTest.run(args.length > 1 ? args[1] : "tests/golden", args.length > 2 ? args[2] : "app/assets/templates.txt");
            ReaderSizesTest.run(args.length > 1 ? args[1] : "tests/golden", args.length > 2 ? args[2] : "app/assets/templates.txt");
            CellsTest.runGolden(args.length > 1 ? args[1] : "tests/golden", args.length > 2 ? args[2] : "app/assets/templates.txt");
            SearchTest.runGolden(args.length > 1 ? args[1] : "tests/golden", args.length > 2 ? args[2] : "app/assets/templates.txt");
            DiagGoldenTest.run(args.length > 1 ? args[1] : "tests/golden", args.length > 2 ? args[2] : "app/assets/templates.txt");
        }
        for (String f : failures) System.out.println("FAIL " + f);
        System.out.println(passed + " checks passed, " + failures.size() + " failed (" + suite + ")");
        if (!failures.isEmpty()) System.exit(1);
    }
}
