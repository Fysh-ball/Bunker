package net.typeblog.shelter.receivers;

import android.app.admin.DevicePolicyManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import androidx.core.content.ContextCompat;

import net.typeblog.shelter.services.FreezeService;
import net.typeblog.shelter.util.LocalStorageManager;

// Fork addition: the auto-freeze service is also what WAKES the managed apps when the screen
// comes on, so it has to be running. After a reboot or an app update nothing would start it,
// and the managed apps would stay hidden and unreachable from the launcher until something
// else happened to bring the service up.
//
// This is declared in the shared manifest, so it fires in BOTH profiles.
//
// Fork fix: the original claim here was that the main profile "has no managed list and
// returns immediately". That was an assumption, not a guarantee, and it was wrong. On
// MY_PACKAGE_REPLACED in the main profile this receiver called startForegroundService()
// on a service that cannot possibly run there, and the process was killed twice over:
// first by SecurityException, because the systemExempted foreground type needs
// SCHEDULE_EXACT_ALARM, USE_EXACT_ALARM or android:activate_vpn and the main profile holds
// none of them; then, once the service learned to stand down, by
// ForegroundServiceDidNotStartInTimeException, because startForegroundService() demands a
// startForeground() that was never going to come. Measured on a handset 2026-09-20 during
// Bunker's own setup wizard, caller confirmed from the startServiceCommon() stack.
//
// Profile ownership is the real precondition: FreezeService acts only through
// dpm.setPackagesSuspended(), for the bulk of the list, and dpm.setApplicationHidden(),
// for the explicit hide list. Both are profile-owner only. Check that, not the list.
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        DevicePolicyManager dpm = context.getSystemService(DevicePolicyManager.class);
        if (dpm == null || !dpm.isProfileOwnerApp(context.getPackageName())) {
            // The main profile, or a profile we do not own. Nothing to do, and starting the
            // service here is fatal, not merely useless.
            return;
        }

        LocalStorageManager storage = LocalStorageManager.getInstance();

        if (storage.getStringList(LocalStorageManager.PREF_MANAGED_FREEZE_LIST).length > 0) {
            ContextCompat.startForegroundService(context, new Intent(context, FreezeService.class));
        }

        // NetworkBlockService is deliberately NOT started here. A BOOT_COMPLETED receiver
        // runs in the background, where startService() throws IllegalStateException on
        // Android 8 and later, and a VpnService cannot use startForegroundService without
        // carrying a permanent notification. Always-on VPN is the system's own restart
        // mechanism and is exactly what it is set for, so let it do its job.
    }
}
