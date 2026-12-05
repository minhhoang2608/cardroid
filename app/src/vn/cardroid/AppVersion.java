package vn.cardroid;

/** The version line at the bottom of the main page (#97). Pure, no android.*. */
final class AppVersion {
    private AppVersion() {
    }

    /** "" (line hidden) when the version is unknown. Non-release builds are marked with "bản thử" and the commit. */
    static String line(String name, long code, boolean release, String commit) {
        if (name == null || name.isEmpty() || code < 1) return "";
        String s = "Phiên bản " + name + " (" + code + ")";
        if (release) return s;
        s += " · bản thử";
        if (commit != null && !commit.isEmpty()) s += " " + commit;
        return s;
    }
}
