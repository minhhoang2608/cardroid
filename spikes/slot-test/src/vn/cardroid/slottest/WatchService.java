package vn.cardroid.slottest;

import android.app.Service;
import android.content.Intent;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.Message;
import android.os.Messenger;
import android.util.Log;

/**
 * Runs in its own process. Android Auto keeps a card on screen after the app that posted it dies,
 * so this replaces the card with "signal lost" when heartbeats stop or the main process goes away.
 */
public final class WatchService extends Service {
    static final int BEAT = 1;
    static final int BYE = 2;
    private static final long TIMEOUT_MS = 3_500;

    private boolean armed;

    private final Runnable expired = this::lost;

    private final Handler handler = new Handler(Looper.getMainLooper()) {
        @Override
        public void handleMessage(Message message) {
            removeCallbacks(expired);
            armed = message.what == BEAT;
            if (armed) postDelayed(expired, TIMEOUT_MS);
        }
    };

    private final Messenger messenger = new Messenger(handler);

    @Override
    public IBinder onBind(Intent intent) {
        return messenger.getBinder();
    }

    @Override
    public boolean onUnbind(Intent intent) {
        if (armed) lost();
        return false;
    }

    private void lost() {
        armed = false;
        handler.removeCallbacks(expired);
        Log.w(AlertService.TAG, "watch: main process stopped updating");
        AlertService.postLost(this);
    }
}
