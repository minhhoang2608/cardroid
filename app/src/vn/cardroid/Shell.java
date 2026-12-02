package vn.cardroid;

import android.content.ComponentName;
import android.content.Context;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.os.IBinder;
import android.util.Log;
import rikka.shizuku.Shizuku;

/** Starts the reader through Shizuku. */
final class Shell {
    private static boolean listening;
    private static Context app;

    private static final ServiceConnection connection = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName name, IBinder binder) {
            Log.i(AlertService.TAG, "reader service connected");
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
            Log.i(AlertService.TAG, "reader service gone");
            new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(Shell::start, 1_000);
        }
    };

    private Shell() {
    }

    /** Called when the process starts: whenever Shizuku comes up, the reader follows by itself. */
    static synchronized void listen(Context context) {
        app = context.getApplicationContext();
        if (listening) return;
        listening = true;
        Shizuku.addBinderReceivedListenerSticky(() -> {
            Hub.shizuku = true;
            if (app != null) AlertService.cancelNote(app);
            start();
        });
        Shizuku.addBinderDeadListener(() -> Hub.shizuku = false);
        Shizuku.addRequestPermissionResultListener((code, result) -> start());
    }

    static boolean up() {
        try {
            return Shizuku.pingBinder();
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** Fallback for the listeners: reads the Shizuku state now. */
    static boolean refresh() {
        Hub.shizuku = up();
        return Hub.shizuku;
    }

    static boolean allowed() {
        try {
            return up() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED;
        } catch (RuntimeException e) {
            return false;
        }
    }

    static void ask() {
        if (up() && !allowed()) Shizuku.requestPermission(1);
    }

    static void start() {
        if (!allowed()) return;
        try {
            android.content.pm.PackageInfo info = app.getPackageManager().getPackageInfo(app.getPackageName(), 0);
            int version = ReaderVersion.of(info.getLongVersionCode(), info.lastUpdateTime);
            Log.i(AlertService.TAG, "reader version " + version);
            Shizuku.bindUserService(new Shizuku.UserServiceArgs(new ComponentName(app, ReaderService.class))
                    .daemon(true).processNameSuffix("reader").version(version), connection);
        } catch (Exception e) {
            Log.w(AlertService.TAG, "reader start", e);
        }
    }
}
