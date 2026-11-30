package vn.cardroid.slottest;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

/** Receives the two buttons Android Auto draws. While alerts are lost, pressing one tries again. */
public final class ActionReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        AlertService.touches++;
        Log.i(AlertService.TAG, "button: " + intent.getAction());
        if (AlertService.lost) CarEntryService.ask();
    }
}
