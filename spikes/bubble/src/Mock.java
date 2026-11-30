import android.location.Location;
import android.os.IBinder;
import android.os.SystemClock;
import java.io.File;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/**
 * Test only: drives a route with mock locations, as the shell user. Needs the mock_location app-op for
 * com.android.shell. usage: Mock route.csv seconds kmhLow kmhHigh [skipMetres]; always removes itself.
 */
public final class Mock {
    private static final String PKG = "com.android.shell";
    private static final String[] NAMES = {"gps", "network", "fused"};

    private static Object service;

    private static Method method(String name) throws Exception {
        for (Method m : Class.forName("android.location.ILocationManager").getMethods()) {
            if (m.getName().equals(name)) return m;
        }
        throw new NoSuchMethodException(name);
    }

    private static Object call(String name, Object... args) throws Exception {
        return method(name).invoke(service, args);
    }

    private static void remove() {
        for (String n : NAMES) {
            try {
                call("removeTestProvider", n, PKG, null);
            } catch (Exception e) {
                System.out.println("remove " + n + " " + e.getCause());
            }
        }
        System.out.println("providers restored");
    }

    public static void main(String[] args) throws Exception {
        IBinder binder = (IBinder) Class.forName("android.os.ServiceManager")
                .getMethod("getService", String.class).invoke(null, "location");
        service = Class.forName("android.location.ILocationManager$Stub")
                .getMethod("asInterface", IBinder.class).invoke(null, binder);
        if (args[0].equals("remove")) {
            remove();
            System.exit(0);
        }
        List<double[]> route = new ArrayList<>();
        for (String s : Files.readAllLines(new File(args[0]).toPath())) {
            String[] p = s.split(",");
            route.add(new double[] {Double.parseDouble(p[0]), Double.parseDouble(p[1])});
        }
        long end = System.currentTimeMillis() + Long.parseLong(args[1]) * 1000;
        double low = Double.parseDouble(args[2]);
        double high = Double.parseDouble(args[3]);
        double skip = args.length > 4 ? Double.parseDouble(args[4]) : 0;
        Runtime.getRuntime().addShutdownHook(new Thread(Mock::remove));
        Object props = new android.location.provider.ProviderProperties.Builder()
                .setHasSpeedSupport(true).setHasBearingSupport(true).setHasAltitudeSupport(true)
                .setAccuracy(1).setPowerUsage(1).build();
        for (String n : NAMES) {
            try {
                call("addTestProvider", n, props, new ArrayList<String>(), PKG, null);
                call("setTestProviderEnabled", n, true, PKG, null);
            } catch (Exception e) {
                System.out.println("add " + n + " " + e.getCause());
            }
        }
        double travelled = skip;
        long t0 = SystemClock.elapsedRealtime();
        while (System.currentTimeMillis() < end) {
            double s = (SystemClock.elapsedRealtime() - t0) / 1000.0;
            double kmh = low + (high - low) * (0.5 - 0.5 * Math.cos(s * 2 * Math.PI / 60));
            travelled += kmh / 3.6;
            double left = travelled;
            double[] a = null;
            double[] b = null;
            double f = 0;
            for (int i = 1; i < route.size(); i++) {
                float[] d = new float[1];
                Location.distanceBetween(route.get(i - 1)[0], route.get(i - 1)[1],
                        route.get(i)[0], route.get(i)[1], d);
                if (d[0] > 0 && left <= d[0]) {
                    a = route.get(i - 1);
                    b = route.get(i);
                    f = left / d[0];
                    break;
                }
                left -= d[0];
            }
            if (a == null) break;
            float[] d = new float[2];
            Location.distanceBetween(a[0], a[1], b[0], b[1], d);
            for (String n : NAMES) {
                Location l = new Location(n);
                l.setLatitude(a[0] + (b[0] - a[0]) * f);
                l.setLongitude(a[1] + (b[1] - a[1]) * f);
                l.setAltitude(10);
                l.setAccuracy(4);
                l.setVerticalAccuracyMeters(4);
                l.setSpeed((float) (kmh / 3.6));
                l.setSpeedAccuracyMetersPerSecond(0.5f);
                l.setBearing((d[1] + 360) % 360);
                l.setBearingAccuracyDegrees(3);
                l.setTime(System.currentTimeMillis());
                l.setElapsedRealtimeNanos(SystemClock.elapsedRealtimeNanos());
                try {
                    call("setTestProviderLocation", n, l, PKG, null);
                } catch (Exception e) {
                    System.out.println("set " + n + " " + e.getCause());
                }
            }
            System.out.println(System.currentTimeMillis() + " kmh=" + Math.round(kmh) + " at=" + Math.round(travelled));
            Thread.sleep(1000);
        }
        System.exit(0);
    }
}
