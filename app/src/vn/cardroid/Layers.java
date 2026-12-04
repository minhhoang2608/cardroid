package vn.cardroid;

/** Pure helpers for capturing only Vietmap's layers: the uid lookup and the blend onto the backdrop. */
final class Layers {
    static final String UID = "uid";
    static final String FULL = "full";

    private Layers() {
    }

    /** Blends each pixel (unpremultiplied ARGB) over the opaque backdrop, in place. The result is opaque. */
    static void composite(int[] px, int backdrop) {
        int br = backdrop >> 16 & 255, bg = backdrop >> 8 & 255, bb = backdrop & 255;
        for (int i = 0; i < px.length; i++) {
            int p = px[i];
            int a = p >>> 24;
            if (a == 255) continue;
            if (a == 0) {
                px[i] = 0xFF000000 | backdrop & 0xFFFFFF;
                continue;
            }
            int r = ((p >> 16 & 255) * a + br * (255 - a) + 127) / 255;
            int g = ((p >> 8 & 255) * a + bg * (255 - a) + 127) / 255;
            int b = ((p & 255) * a + bb * (255 - a) + 127) / 255;
            px[i] = 0xFF000000 | r << 16 | g << 8 | b;
        }
    }

    /** Reads the uid from `cmd package list packages -U` output; -1 when the package is not there. */
    static int uid(String out, String pkg) {
        if (out == null || pkg == null) return -1;
        String head = "package:" + pkg;
        for (String line : out.split("\n")) {
            line = line.trim();
            if (!line.startsWith(head)) continue;
            String rest = line.substring(head.length());
            if (!rest.startsWith(" ") && !rest.startsWith("\t")) continue;
            int at = rest.indexOf("uid:");
            if (at < 0) continue;
            int end = at + 4;
            while (end < rest.length() && Character.isDigit(rest.charAt(end))) end++;
            if (end == at + 4 || end - at - 4 > 9) continue;
            return Integer.parseInt(rest.substring(at + 4, end));
        }
        return -1;
    }
}
