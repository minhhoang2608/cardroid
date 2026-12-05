package vn.cardroid;

/** AppVersion: the version line (#97). */
final class AppVersionTest {
    private AppVersionTest() {
    }

    static void run() {
        Check.test("releaseLine", () -> Check.eq("release", AppVersion.line("1.1.0", 22, true, "abc1234"), "Phiên bản 1.1.0 (22)"));
        Check.test("debugLineWithCommit", () ->
                Check.eq("debug", AppVersion.line("1.1.0", 22, false, "abc1234"), "Phiên bản 1.1.0 (22) · bản thử abc1234"));
        Check.test("debugLineWithoutCommit", () -> {
            Check.eq("empty", AppVersion.line("1.1.0", 22, false, ""), "Phiên bản 1.1.0 (22) · bản thử");
            Check.eq("null", AppVersion.line("1.1.0", 22, false, null), "Phiên bản 1.1.0 (22) · bản thử");
        });
        Check.test("unknownVersionHidden", () -> {
            Check.eq("null name", AppVersion.line(null, 22, true, ""), "");
            Check.eq("empty name", AppVersion.line("", 22, true, ""), "");
            Check.eq("code 0", AppVersion.line("1.1.0", 0, true, ""), "");
        });
    }
}
