package net.typeblog.shelter.receivers;

import android.app.PendingIntent;
import android.app.admin.DevicePolicyManager;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.os.Build;
import android.util.Log;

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
    // The owner wants no keyboard in the profile but FUTO (org.futo.inputmethod.latin, never
    // listed here). Samsung's keyboard is a /system app: a Samsung update on 2026-10-16 put it
    // back into the profile, and on Android 17 shell `pm uninstall --user` and `pm disable-user`
    // now fail with no reason. The profile owner is the one caller left that can remove it.
    private static final String[] UNWANTED = { "com.samsung.android.honeyboard" };
    private static final String ACTION_UNINSTALL_RESULT = "site.fysh.bunker.action.UNWANTED_UNINSTALL_RESULT";
    private static final String TAG = "BunkerUnwanted";

    // Uninstall for this user through PackageInstaller (silent for a profile owner). The
    // result comes back here; anything but success falls back to setApplicationHidden.
    // Called at boot, on our own update, and on PACKAGE_ADDED while our process is alive.
    // ponytail: a re-add while Bunker's process is dead waits for the next boot. An OTA
    // re-add happens at boot, which is covered; a manifest PACKAGE_ADDED receiver is not
    // delivered on Android 8+, so the upgrade path is a JobScheduler content trigger.
    public static void removeUnwanted(Context context, String only) {
        PackageInstaller pi = context.getPackageManager().getPackageInstaller();
        for (String pkg : UNWANTED) {
            if (only != null && !only.equals(pkg)) continue;
            if (!isInstalled(context, pkg)) continue;
            Intent result = new Intent(context, BootReceiver.class)
                    .setAction(ACTION_UNINSTALL_RESULT)
                    .putExtra(PackageInstaller.EXTRA_PACKAGE_NAME, pkg);
            PendingIntent pending = PendingIntent.getBroadcast(context, pkg.hashCode(), result,
                    PendingIntent.FLAG_UPDATE_CURRENT
                    | (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ? PendingIntent.FLAG_MUTABLE : 0));
            try {
                pi.uninstall(pkg, pending.getIntentSender());
            } catch (Exception e) {
                Log.w(TAG, "uninstall " + pkg + " threw: " + e.getMessage());
                hide(context, pkg);
            }
        }
    }

    private static boolean isInstalled(Context context, String pkg) {
        try {
            context.getPackageManager().getApplicationInfo(pkg, 0);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private static void hide(Context context, String pkg) {
        DevicePolicyManager dpm = context.getSystemService(DevicePolicyManager.class);
        try {
            boolean ok = dpm.setApplicationHidden(
                    new ComponentName(context, ShelterDeviceAdminReceiver.class), pkg, true);
            Log.i(TAG, "hide " + pkg + " -> " + ok);
        } catch (Exception e) {
            Log.w(TAG, "hide " + pkg + " threw: " + e.getMessage());
        }
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        DevicePolicyManager dpm = context.getSystemService(DevicePolicyManager.class);
        if (dpm == null || !dpm.isProfileOwnerApp(context.getPackageName())) {
            // The main profile, or a profile we do not own. Nothing to do, and starting the
            // service here is fatal, not merely useless.
            return;
        }

        if (ACTION_UNINSTALL_RESULT.equals(intent.getAction())) {
            String pkg = intent.getStringExtra(PackageInstaller.EXTRA_PACKAGE_NAME);
            int status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
            Log.i(TAG, "uninstall " + pkg + " status=" + status + " "
                    + intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE));
            // Only names on our own list, so a forged broadcast can hide nothing else.
            for (String u : UNWANTED) {
                if (u.equals(pkg) && status != PackageInstaller.STATUS_SUCCESS) hide(context, pkg);
            }
            return;
        }
        // removeUnwanted itself runs from ShelterApplication.onCreate, which every boot and
        // self-update broadcast passes through on its way here.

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
