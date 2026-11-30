package vn.cardroid.slottest;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** After an app update the process starts for this, and DataProvider starts the reader again. */
public final class UpdateReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        Shell.start();
    }
}
