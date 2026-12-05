package vn.cardroid;

/** What the user has in front on the phone's own screen, read from shell output. Pure, no android.*. */
final class Front {
    private Front() {
    }

    /**
     * The package of the resumed activity of "Display #0" in "dumpsys activity activities"; virtual displays
     * (Android Auto's) are ignored. Null when it cannot be read, so the caller holds recovery back.
     */
    static String top(String dump) {
        if (dump == null) return null;
        boolean inZero = false;
        for (String raw : dump.split("\n")) {
            String line = raw.trim();
            if (line.startsWith("Display #")) {
                inZero = line.startsWith("Display #0 ") || line.startsWith("Display #0:") || line.equals("Display #0");
                continue;
            }
            if (!inZero) continue;
            if (line.startsWith("topResumedActivity=") || line.startsWith("ResumedActivity:")
                    || line.startsWith("mResumedActivity:")) {
                String pkg = packageOf(line);
                if (pkg != null) return pkg;
            }
        }
        return null;
    }

    /** The package in the first "pkg/.Activity" token of a line; null when there is none. */
    private static String packageOf(String line) {
        for (String token : line.split("[\\s{}]+")) {
            int slash = token.indexOf('/');
            if (slash > 0 && token.indexOf('.') > 0 && token.indexOf('.') < slash) return token.substring(0, slash);
        }
        return null;
    }

    /** The home package from "cmd package resolve-activity --brief ... HOME": the last "pkg/.Activity" line. */
    static String home(String brief) {
        if (brief == null) return null;
        String found = null;
        for (String raw : brief.split("\n")) {
            String line = raw.trim();
            int slash = line.indexOf('/');
            if (slash > 0 && line.indexOf(' ') < 0 && line.indexOf('.') > 0) found = line.substring(0, slash);
        }
        return found;
    }
}
