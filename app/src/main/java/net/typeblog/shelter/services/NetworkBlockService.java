package net.typeblog.shelter.services;

import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.VpnService;
import android.os.ParcelFileDescriptor;
import android.util.Log;

import net.typeblog.shelter.receivers.ShelterDeviceAdminReceiver;
import net.typeblog.shelter.util.LocalStorageManager;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

// Fork addition: a per app network kill switch for the work profile.
//
// This is a VpnService that is not a tunnel. It establishes an interface, routes the
// blocked apps into it with addAllowedApplication, and then never reads or writes it.
// Their packets have nowhere to go, so those apps have no network. Every app that is not
// on the list stays outside the VPN entirely and its traffic is untouched.
//
// Lockdown is deliberately OFF in the always-on call, and the reason is the opposite of
// the intuitive one. Lockdown blocks every app that is NOT routed through the VPN. With
// an allow list naming only the apps we want offline, lockdown would cut the network for
// everything else in the profile. It is the right switch for a real tunnel and the wrong
// one for a black hole.
//
// Always-on is still set, without lockdown, because it is what stops the user or the
// system quietly dropping the VPN and handing the blocked apps their network back.
public class NetworkBlockService extends VpnService {
    private static final String TAG = "NetworkBlockService";

    // A link-local address nothing routes to. Blocked apps get this interface and no path
    // off it. The addresses only have to be syntactically valid: nothing ever reads them.
    private static final String ADDRESS_V4 = "10.215.173.1";
    private static final String ADDRESS_V6 = "fd00:6275:6e6b:6572::1";

    private ParcelFileDescriptor mInterface = null;
    // Static because findConflictingVpn is also called from the UI to decide whether
    // to offer the toggle at all, and that caller has no instance to ask.
    private static volatile boolean sInterfaceUp = false;

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        // Read the list on every start, not in onCreate. onCreate runs once per process,
        // so a service that is already up would swallow the start that carries a freshly
        // written list. This is the same trap FreezeService documents.
        String[] blocked = LocalStorageManager.getInstance()
                .getStringList(LocalStorageManager.PREF_MANAGED_BLOCK_NETWORK_LIST);

        if (blocked.length == 0) {
            // Nothing to block. Tear the interface down rather than leaving an idle VPN
            // sitting in the profile, and release always-on so the slot is free for a
            // real VPN the user may want.
            setAlwaysOn(false);
            stopSelf();
            return START_NOT_STICKY;
        }

        // Android allows exactly one VPN per profile, and setting always-on would evict
        // whatever holds the slot. Check BEFORE seizing it. Taking a working Tailscale or
        // Mullvad connection away from someone because they ticked a checkbox in an app
        // list is not a trade the user agreed to.
        String conflict = findConflictingVpn();
        if (conflict != null) {
            Log.w(TAG, "standing down: " + conflict + " holds the VPN slot for this profile");
            stopSelf();
            return START_NOT_STICKY;
        }

        // Order matters. Setting always-on is what grants this service VPN consent as
        // profile owner, so it has to happen before establish() or the first run throws
        // for want of a consent dialog we have no way to show.
        setAlwaysOn(true);
        establish(blocked);
        return START_STICKY;
    }

    private void establish(String[] blocked) {
        closeInterface();

        Builder builder = new Builder()
                .setSession("Bunker")
                .addAddress(ADDRESS_V4, 32)
                .addRoute("0.0.0.0", 0)
                .addAddress(ADDRESS_V6, 128)
                .addRoute("::", 0)
                .setBlocking(false);

        List<String> routed = new ArrayList<>();
        for (String pkg : blocked) {
            if (getPackageName().equals(pkg)) {
                // Routing ourselves into our own dead interface. Nothing good is on the
                // other side of that, and the profile owner calls we depend on are local
                // binder traffic that must not be at the mercy of this list.
                Log.w(TAG, "refusing to block our own network");
                continue;
            }
            try {
                builder.addAllowedApplication(pkg);
                routed.add(pkg);
            } catch (PackageManager.NameNotFoundException e) {
                // The app was uninstalled while it was on the list. Drop it rather than
                // failing the whole interface, and say which one and why.
                Log.w(TAG, "not routing " + pkg + ": " + e.getMessage());
            }
        }

        if (routed.isEmpty()) {
            // Every package on the list is gone. An interface with an empty allow list
            // carries ALL apps, which would take the whole profile offline, so refuse.
            Log.w(TAG, "no installed package left on the block list, not establishing");
            setAlwaysOn(false);
            stopSelf();
            return;
        }

        mInterface = builder.establish();
        sInterfaceUp = mInterface != null;
        if (mInterface == null) {
            // establish() returns null when consent is missing or the profile already
            // has another VPN. Both are real states, neither is an exception.
            Log.w(TAG, "establish() returned null: consent missing or another VPN holds the profile");
            stopSelf();
            return;
        }

        Log.i(TAG, "blocking network for " + routed.size() + " app(s): " + routed);
    }

    // Returns a description of the VPN already holding this profile, or null if the slot
    // is free or already ours. Two independent readings, because they catch different
    // states: always-on names a VPN that is pinned but may not be up yet, and an active
    // VPN transport catches one the user started by hand with no always-on set.
    public static String findConflictingVpn(Context context) {
        DevicePolicyManager dpm = context.getSystemService(DevicePolicyManager.class);
        if (dpm != null && dpm.isProfileOwnerApp(context.getPackageName())) {
            ComponentName admin = new ComponentName(context, ShelterDeviceAdminReceiver.class);
            String pinned = dpm.getAlwaysOnVpnPackage(admin);
            if (pinned != null && !pinned.equals(context.getPackageName())) {
                return pinned;
            }
            // The slot is already pinned to us. Nothing else can be holding it, and the
            // network scan below would misread our own half-torn-down interface as a
            // rival: our process can be killed and restarted with sInterfaceUp back to
            // false while the kernel still shows the VPN network. Without this, a
            // restart would stand down forever against itself.
            if (pinned != null) return null;
        }

        ConnectivityManager cm = context.getSystemService(ConnectivityManager.class);
        if (cm == null) return null;

        // Fork fix: ask which network THIS app is on, not which networks exist on the device.
        // getAllNetworks() is not profile scoped. Measured on a handset 2026-09-20: Bunker in
        // work profile user 12 enumerated tun0 with OwnerUid 10484, which is Tailscale running
        // in the PERSONAL profile, and stood down against it. A VPN in another profile occupies
        // that profile's slot, not ours, and setting always-on here cannot evict it, so it was
        // never a conflict. The unscoped scan made the whole network block feature permanently
        // unreachable for anyone who runs a VPN in their personal profile, which is the common
        // case and was the reason this stood down on every single start.
        //
        // getActiveNetwork() answers the question the decision actually turns on: is OUR
        // traffic already inside a VPN. It needs no privileged permission, unlike the owner uid
        // on NetworkCapabilities, which reads back as INVALID_UID for an ordinary app and so
        // cannot be used to filter the scan by profile.
        Network active = cm.getActiveNetwork();
        if (active == null) return null;
        NetworkCapabilities caps = cm.getNetworkCapabilities(active);
        if (caps == null || !caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) return null;
        // Our own interface also reports TRANSPORT_VPN, so a running Bunker would
        // otherwise read as its own conflict and refuse to ever update its list.
        if (sInterfaceUp) return null;
        return "another VPN";
    }

    private String findConflictingVpn() {
        return findConflictingVpn(this);
    }

    private void setAlwaysOn(boolean enabled) {
        DevicePolicyManager dpm = getSystemService(DevicePolicyManager.class);
        if (dpm == null || !dpm.isProfileOwnerApp(getPackageName())) {
            // Outside the work profile we are not the profile owner and cannot pin
            // anything. The VPN still works, it is just not enforced.
            return;
        }
        ComponentName admin = new ComponentName(this, ShelterDeviceAdminReceiver.class);
        try {
            dpm.setAlwaysOnVpnPackage(admin, enabled ? getPackageName() : null, false);
        } catch (PackageManager.NameNotFoundException | UnsupportedOperationException e) {
            Log.w(TAG, "could not " + (enabled ? "set" : "clear") + " always-on VPN: " + e.getMessage());
        }
    }

    private void closeInterface() {
        if (mInterface == null) return;
        try {
            mInterface.close();
        } catch (IOException e) {
            Log.w(TAG, "closing the tun interface failed: " + e.getMessage());
        }
        mInterface = null;
        sInterfaceUp = false;
    }

    @Override
    public void onRevoke() {
        // Another VPN took the profile, or the user revoked consent. Do not fight it:
        // release always-on so we are not immediately restarted into the same conflict.
        Log.i(TAG, "VPN consent revoked, standing down");
        setAlwaysOn(false);
        closeInterface();
        stopSelf();
    }

    @Override
    public void onDestroy() {
        closeInterface();
        super.onDestroy();
    }

    // Apply the current block list. Safe to call when the list is empty: the service
    // starts, finds nothing to do, releases always-on and stops.
    public static void apply(Context context) {
        try {
            context.startService(new Intent(context, NetworkBlockService.class));
        } catch (IllegalStateException e) {
            // Background start restrictions. The list on disk is already correct and
            // always-on will bring the service up, so this is a delay and not a loss.
            // It still gets said out loud rather than swallowed.
            Log.w(TAG, "could not start now, leaving it to always-on: " + e.getMessage());
        }
    }

    public static boolean isBlocked(String pkg) {
        return LocalStorageManager.getInstance()
                .stringListContains(LocalStorageManager.PREF_MANAGED_BLOCK_NETWORK_LIST, pkg);
    }

    public static void setBlocked(Context context, String pkg, boolean blocked) {
        LocalStorageManager storage = LocalStorageManager.getInstance();
        if (blocked) {
            storage.appendStringList(LocalStorageManager.PREF_MANAGED_BLOCK_NETWORK_LIST, pkg);
        } else {
            storage.removeFromStringList(LocalStorageManager.PREF_MANAGED_BLOCK_NETWORK_LIST, pkg);
        }
        apply(context);
    }
}
