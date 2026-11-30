package vn.cardroid.slottest;

import android.content.Context;
import android.os.Binder;
import android.os.Parcel;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;

/** Started by Shizuku as the shell user; keeps reading after the app's own process is gone. */
public final class ReaderService extends Binder {
    /** Shizuku's reserved "destroy" transaction. */
    private static final int DESTROY = 16777115;

    public ReaderService(Context context) {
        new Thread(() -> {
            while (true) {
                try {
                    List<String> lines = new ArrayList<>();
                    try (BufferedReader r = new BufferedReader(new InputStreamReader(
                            context.getAssets().open("templates.txt")))) {
                        String line;
                        while ((line = r.readLine()) != null) lines.add(line);
                    }
                    Live.run(lines.toArray(new String[0]));
                } catch (Throwable e) {
                    android.util.Log.e(AlertService.TAG, "reader", e);
                    try {
                        Thread.sleep(3_000);
                    } catch (InterruptedException stop) {
                        return;
                    }
                }
            }
        }, "reader").start();
    }

    @Override
    protected boolean onTransact(int code, Parcel data, Parcel reply, int flags) throws android.os.RemoteException {
        if (code == DESTROY) System.exit(0);
        return super.onTransact(code, data, reply, flags);
    }
}
