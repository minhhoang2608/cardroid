package vn.cardroid;

/** The touchscreen read from its input device, to spot a double tap on the dark panel (#72). Pure, no android.*. */
final class Tap {
    /** A tap: finger down then up within this time (ms) ... */
    static final long TAP_MAX_MS = 300;
    /** ... and moving no more than this (px). */
    static final int TAP_SLOP_PX = 60;
    /** The second tap's down comes at most this long (ms) after the first up ... */
    static final long DOUBLE_MS = 400;
    /** ... and at most this far (px) from where the first tap was. */
    static final int DOUBLE_PX = 200;

    private Tap() {
    }

    /** The touchscreen: its input path and the largest raw X and Y values (0 when not listed). */
    static final class Device {
        final String path;
        final int maxX;
        final int maxY;

        Device(String path, int maxX, int maxY) {
            this.path = path;
            this.maxX = maxX;
            this.maxY = maxY;
        }
    }

    /** The touchscreen from "getevent -lp": a name with "touchscreen" first, else a device with MT position axes; else null. */
    static Device device(String getEventLp) {
        if (getEventLp == null) return null;
        Device byCaps = null;
        String path = null;
        boolean named = false;
        boolean x = false;
        boolean y = false;
        boolean direct = false;
        boolean keysOnly = true;
        int maxX = 0;
        int maxY = 0;
        for (String raw : (getEventLp + "\nadd device end: x").split("\n")) {
            String line = raw.trim();
            if (line.startsWith("add device")) {
                if (path != null && x && y) {
                    Device d = new Device(path, maxX, maxY);
                    if (named) return d;
                    if (byCaps == null || direct) byCaps = d;
                }
                int slash = line.indexOf('/');
                path = slash < 0 ? null : line.substring(slash).trim();
                named = false;
                x = false;
                y = false;
                direct = false;
                maxX = 0;
                maxY = 0;
            } else if (line.startsWith("name:")) {
                named = line.toLowerCase(java.util.Locale.ROOT).contains("touchscreen");
            } else if (line.contains("INPUT_PROP_DIRECT")) {
                direct = true;
            } else if (line.contains("ABS_MT_POSITION_X")) {
                x = true;
                maxX = maxOf(line);
            } else if (line.contains("ABS_MT_POSITION_Y")) {
                y = true;
                maxY = maxOf(line);
            }
        }
        return byCaps;
    }

    private static int maxOf(String line) {
        int i = line.indexOf("max ");
        if (i < 0) return 0;
        int j = i + 4;
        int k = j;
        while (k < line.length() && Character.isDigit(line.charAt(k))) k++;
        try {
            return k > j ? Integer.parseInt(line.substring(j, k)) : 0;
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /**
     * Feeds "getevent -lt" lines; {@link #feed} is true once, on the finger-up that completes a double tap.
     * Times come from the event stamps, so a slow pipe changes nothing.
     */
    static final class Gesture {
        private final double scaleX;
        private final double scaleY;
        private boolean down;
        private boolean multi;
        private boolean started;
        private boolean broken;
        private long downAt;
        private long lastUpAt = -1;
        private int rawX;
        private int rawY;
        private int startX;
        private int startY;
        private int lastX;
        private int lastY;
        private int taps;
        private long now = -1;

        /** maxX/maxY: raw maximum of the axes (0 = unknown); width/height: display px. Unknown: raw counts as px. */
        Gesture(int maxX, int maxY, int width, int height) {
            scaleX = maxX > 0 && width > 0 ? (double) width / maxX : 1;
            scaleY = maxY > 0 && height > 0 ? (double) height / maxY : 1;
        }

        void reset() {
            down = false;
            multi = false;
            started = false;
            broken = false;
            lastUpAt = -1;
            taps = 0;
        }

        boolean feed(String line) {
            if (line == null) return false;
            long at = stamp(line);
            if (at >= 0) now = at;
            String[] part = line.trim().split("\\s+");
            int n = part.length;
            if (n < 3) return false;
            String type = part[n - 3];
            String code = part[n - 2];
            String value = part[n - 1];
            if (type.equals("EV_KEY") && code.equals("BTN_TOUCH")) {
                if (value.equals("DOWN")) return touchDown();
                if (value.equals("UP")) return touchUp();
            } else if (type.equals("EV_ABS")) {
                if (code.equals("ABS_MT_POSITION_X")) position(true, hex(value));
                else if (code.equals("ABS_MT_POSITION_Y")) position(false, hex(value));
                else if (code.equals("ABS_MT_SLOT") && hex(value) != 0) multi = true;
            } else if (type.equals("EV_SYN") && code.equals("SYN_REPORT") && down && !started) {
                started = true;
                startX = rawX;
                startY = rawY;
                lastX = rawX;
                lastY = rawY;
            }
            return false;
        }

        private boolean touchDown() {
            down = true;
            multi = false;
            started = false;
            broken = false;
            downAt = now;
            return false;
        }

        private boolean touchUp() {
            if (!down) return false;
            down = false;
            boolean tap = !multi && !broken && now >= 0 && downAt >= 0 && now - downAt <= TAP_MAX_MS;
            if (!tap) {
                taps = 0;
                lastUpAt = -1;
                return false;
            }
            int x = started ? lastX : rawX;
            int y = started ? lastY : rawY;
            boolean second = taps == 1 && lastUpAt >= 0 && downAt - lastUpAt <= DOUBLE_MS
                    && dist(x, y, tapX, tapY) <= DOUBLE_PX;
            lastUpAt = now;
            tapX = x;
            tapY = y;
            if (second) {
                taps = 0;
                lastUpAt = -1;
                return true;
            }
            taps = 1;
            return false;
        }

        private int tapX;
        private int tapY;

        private void position(boolean isX, int v) {
            if (isX) rawX = v;
            else rawY = v;
            if (!started) return;
            lastX = rawX;
            lastY = rawY;
            if (dist(lastX, lastY, startX, startY) > TAP_SLOP_PX) broken = true;
        }

        private double dist(int x1, int y1, int x2, int y2) {
            double dx = (x1 - x2) * scaleX;
            double dy = (y1 - y2) * scaleY;
            return Math.sqrt(dx * dx + dy * dy);
        }
    }

    /** The "[  sec.usec]" stamp of a "getevent -lt" line in ms; -1 when there is none. */
    static long stamp(String line) {
        int a = line.indexOf('[');
        int b = line.indexOf(']');
        if (a < 0 || b < a) return -1;
        try {
            return Math.round(Double.parseDouble(line.substring(a + 1, b).trim()) * 1000);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private static int hex(String v) {
        try {
            return (int) Long.parseLong(v, 16);
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
