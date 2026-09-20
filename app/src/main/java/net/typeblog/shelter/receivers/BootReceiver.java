package net.typeblog.shelter.receivers;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import net.typeblog.shelter.services.FreezeService;
import net.typeblog.shelter.util.LocalStorageManager;

// Fork addition: the auto-freeze service is also what WAKES the managed apps when the screen
// comes on, so it has to be running. After a reboot or an app update nothing would start it,
// and the managed apps would stay hidden and unreachable from the launcher until something
// else happened to bring the service up.
//
// This is declared in the shared manifest, so it fires in both profiles. The main profile has
// no managed list and returns immediately.
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        String[] managed = LocalStorageManager.getInstance()
                .getStringList(LocalStorageManager.PREF_MANAGED_FREEZE_LIST);
        if (managed.length == 0) return;

        context.startForegroundService(new Intent(context, FreezeService.class));
    }
}
