package vn.cardroid;

/** What the reader's picture names mean. Numbers are speed limits, "-" is nothing, "x" + n an unknown picture. */
final class Kinds {
    /** Pictures have this many pixels per side. */
    static final int PIC = 64;

    private Kinds() {
    }

    static boolean camera(String kind) {
        return "camera".equals(kind) || "ai".equals(kind) || "redlight".equals(kind) || "speedcam".equals(kind);
    }

    /** Drawn by SlotArt itself; anything else is shown as the picture seen in the bubble. */
    static boolean drawn(String kind) {
        return camera(kind) || number(kind);
    }

    /** Signs Vietmap keeps showing after they were reached, until they no longer apply. */
    static boolean stays(String kind) {
        return "nopass".equals(kind) || "noparkstop".equals(kind) || kind.startsWith("x");
    }

    static boolean number(String kind) {
        return !kind.isEmpty() && Character.isDigit(kind.charAt(0));
    }

    static String name(String kind) {
        if (number(kind)) return "Giới hạn mới";
        if (kind.startsWith("turn_no")) return "Biển cấm hướng đi";
        if (kind.startsWith("turn_")) return "Biển hướng đi";
        switch (kind) {
            case "camera":
                return "Camera";
            case "ai":
                return "Camera AI";
            case "redlight":
                return "Camera đèn đỏ";
            case "speedcam":
                return "Camera tốc độ";
            case "nopass":
                return "Cấm vượt";
            case "nopassend":
                return "Hết cấm vượt";
            case "rail":
                return "Đường sắt";
            case "town":
                return "Khu dân cư";
            case "townend":
                return "Hết khu dân cư";
            case "rest":
                return "Trạm dừng nghỉ";
            case "tunnel":
                return "Hầm đường bộ";
            case "toll":
                return "Trạm thu phí";
            case "slow":
                return "Đi chậm";
            case "sos":
                return "Làn dừng khẩn cấp";
            case "light":
                return "Đèn giao thông";
            case "noparkstop":
                return "Cấm đỗ xe";
            default:
                return "Cảnh báo";
        }
    }
}
