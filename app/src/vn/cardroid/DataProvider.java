package vn.cardroid;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

/**
 * The reader (shell user) calls this with each reading and learns what to do. Only the shell user holds
 * DUMP, so other apps cannot feed false alerts. Being called also starts this process when it is dead.
 */
public final class DataProvider extends ContentProvider {
    private final Handler handler = new Handler(Looper.getMainLooper());

    @Override
    public boolean onCreate() {
        Shell.listen(getContext());
        return true;
    }

    @Override
    public Bundle call(String method, String arg, Bundle data) {
        getContext().enforceCallingPermission(android.Manifest.permission.DUMP, "reader only");
        Hub.readerSeen = SystemClock.elapsedRealtime();
        if (data != null && data.containsKey("state")) {
            Hub.readerState = data.getString("state", "none");
            if ("ok".equals(Hub.readerState)) Hub.bubbleSeen = true;
        }
        // The service hides the patch on its next tick (it runs on the main thread, this is a binder thread).
        if (data != null && data.containsKey("layers")) Hub.layersUid = Layers.UID.equals(data.getString("layers"));
        if (data != null && data.containsKey("dark")) {
            Hub.panelDark = data.getBoolean("dark");
            Hub.panelDarkSeen = SystemClock.elapsedRealtime();
        }
        if (data != null) {
            Diag.apply(DiagLog.APP, data.getBoolean(Diag.START), Diag.entry(data.getLong(Diag.TIME, 0),
                    data.getString(Diag.RESULT), data.getString(Diag.REASON)));
        }
        AlertService service = AlertService.instance;
        Bitmap art = null;
        boolean answered = true;
        if (service != null && data != null) {
            FutureTask<Bitmap> task = new FutureTask<>(() -> service.onData(data));
            handler.post(task);
            try {
                art = task.get(400, TimeUnit.MILLISECONDS);
            } catch (Exception e) {
                answered = false;
            }
        }
        Bundle out = new Bundle();
        out.putBoolean("answered", answered);
        if (art != null) out.putParcelable("art", art);
        out.putBoolean("draw", service != null && Hub.on(getContext(), Hub.ART));
        out.putBoolean("right", Hub.prefs(getContext()).getBoolean(Hub.RIGHT, false));
        out.putBoolean("want", Hub.wanted(getContext()));
        out.putBoolean("running", AlertService.running);
        out.putBoolean("live", AlertService.running && AlertService.showingLive);
        out.putBoolean("retry", Hub.retry);
        out.putInt("car", Hub.car(getContext()));
        Hub.retry = false;
        out.putParcelable("patch", Patch.rect(getContext()));
        out.putBoolean("black", Hub.blackShown);
        int call = Call.IDLE;
        try {
            call = Call.fromMode(getContext().getSystemService(android.media.AudioManager.class).getMode());
        } catch (Exception e) {
            // no reading: treat as no call
        }
        out.putInt("call", call);
        out.putBoolean("locked", Lock.locked(getContext()));
        out.putBoolean("screenoff", Hub.screenOff(getContext()));
        out.putLong("lift", Hub.liftCount);
        out.putBoolean("boxKnown", Patch.known(getContext()));
        out.putBoolean("awake", Hub.on(getContext(), Hub.AWAKE));
        out.putBoolean("close", Hub.on(getContext(), Hub.CLOSE));
        out.putBoolean("interactive", getContext().getSystemService(android.os.PowerManager.class).isInteractive());
        out.putBoolean("overlay", android.provider.Settings.canDrawOverlays(getContext()));
        return out;
    }

    @Override
    public Cursor query(Uri uri, String[] p, String s, String[] a, String o) {
        return null;
    }

    @Override
    public String getType(Uri uri) {
        return null;
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        return null;
    }

    @Override
    public int delete(Uri uri, String s, String[] a) {
        return 0;
    }

    @Override
    public int update(Uri uri, ContentValues v, String s, String[] a) {
        return 0;
    }
}
