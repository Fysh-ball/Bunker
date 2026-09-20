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
        LocalStorageManager storage = LocalStorageManager.getInstance();

        if (storage.getStringList(LocalStorageManager.PREF_MANAGED_FREEZE_LIST).length > 0) {
            context.startForegroundService(new Intent(context, FreezeService.class));
        }

        // NetworkBlockService is deliberately NOT started here. A BOOT_COMPLETED receiver
        // runs in the background, where startService() throws IllegalStateException on
        // Android 8 and later, and a VpnService cannot use startForegroundService without
        // carrying a permanent notification. Always-on VPN is the system's own restart
        // mechanism and is exactly what it is set for, so let it do its job.
    }
}
