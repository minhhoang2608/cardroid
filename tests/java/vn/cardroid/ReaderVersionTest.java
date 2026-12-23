package vn.cardroid;

/** ReaderVersion: a new install must change the Shizuku service version, the same install must not. */
final class ReaderVersionTest {
    private ReaderVersionTest() {
    }

    static void run() {
        Check.test("whoMayReplaceAReader", () -> {
            Check.ok("shell by shell", ReaderVersion.mayReplace(2000, 2000));
            Check.ok("shell by root", ReaderVersion.mayReplace(0, 2000));
            Check.ok("not by an app", !ReaderVersion.mayReplace(10_307, 2000));
            Check.ok("root not by shell", !ReaderVersion.mayReplace(2000, 0));
        });
        Check.test("newInstallChangesVersion", () -> {
            long base = 1_764_000_000_000L;
            java.util.HashSet<Integer> seen = new java.util.HashSet<>();
            for (int i = 0; i < 50; i++) {
                int v = ReaderVersion.of(21, base + i * 1000L);
                Check.ok("distinct for install " + i, seen.add(v));
            }
        });
        Check.test("newVersionCodeChangesVersion", () -> {
            Check.ok("code differs", ReaderVersion.of(21, 1_764_000_000_000L) != ReaderVersion.of(22, 1_764_000_000_000L));
        });
        Check.test("stableForSameInstall", () -> {
            int a = ReaderVersion.of(21, 1_764_000_000_000L);
            for (int i = 0; i < 5; i++) Check.eq("repeat", ReaderVersion.of(21, 1_764_000_000_000L), a);
        });
        Check.test("alwaysPositive", () -> {
            long[] edge = {0, 1, -1, Long.MAX_VALUE, Long.MIN_VALUE, 21, -1_764_000_000_000L};
            for (long c : edge) for (long t : edge) Check.ok("positive for " + c + "," + t, ReaderVersion.of(c, t) >= 1);
        });
    }
}
