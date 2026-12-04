package vn.cardroid;

/** The "Nhấc máy lên thì sáng màn" option and when the pick-up sensor is armed (#77). Pure, no android.*. */
final class Lift {
    static final String KEY = "lift";
    /** On unless the driver switched it off. */
    static final boolean DEFAULT = true;
    /** Sensor.TYPE_PICK_UP_GESTURE (a one-shot trigger sensor). */
    static final int SENSOR = 25;

    private Lift() {
    }

    /** A saved value wins; with none saved the default applies. */
    static boolean value(boolean hasSaved, boolean saved) {
        return hasSaved ? saved : DEFAULT;
    }

    /** Arm the sensor only in screen-off mode while alerts run, the panel is dark, the option is on and a sensor exists. */
    static boolean wanted(boolean screenOffRunning, boolean panelDark, boolean optionOn, boolean hasSensor) {
        return screenOffRunning && panelDark && optionOn && hasSensor;
    }

    /** The settings row shows only in screen-off mode and when the phone has the sensor. */
    static boolean rowShown(boolean screenoff, boolean hasSensor) {
        return screenoff && hasSensor;
    }

    /** The trigger counter the reader watches: +1 per trigger. */
    static long next(long count) {
        return count + 1;
    }
}
