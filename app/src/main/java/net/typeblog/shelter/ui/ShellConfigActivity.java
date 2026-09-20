package net.typeblog.shelter.ui;

import android.app.Activity;
import android.app.admin.DevicePolicyManager;
import android.content.Context;
import android.os.Bundle;
import android.widget.Toast;

import net.typeblog.shelter.R;
import net.typeblog.shelter.services.NetworkBlockService;
import net.typeblog.shelter.util.LocalStorageManager;

// Fork addition: a configuration entry point that adb can drive.
//
// Bulk profile setup is unworkable by hand: marking 57 apps for auto-freeze means 57
// long-presses in the app list.
//
// The guard is declarative, in the manifest: android:permission on this activity demands
// INTERACT_ACROSS_USERS_FULL, which is signature|privileged. adb shell holds it and no
// installed app can obtain it, so no app can reach this component. A getLaunchedFromUid()
// check cannot do this job from API 34 onwards, because the launching process must opt
// into sharing its identity and "am start" has no way to do that: it reports uid -1 and
// package null. Measured on Android 16, SDK 36.
//
// This writes one Shelter preference and nothing else. It cannot read or alter the
// contents of either profile.
public class ShellConfigActivity extends Activity {
    // Extra "list": comma separated package names. An empty string clears the list.
    public static final String SET_AUTO_FREEZE_LIST = "site.fysh.bunker.action.SET_AUTO_FREEZE_LIST";
    // Extra "list": comma separated package names. An empty string clears the list.
    public static final String SET_HIDE_LIST = "site.fysh.bunker.action.SET_HIDE_LIST";
    // Extra "list": comma separated package names. An empty string clears the list.
    public static final String SET_BLOCK_NETWORK_LIST = "site.fysh.bunker.action.SET_BLOCK_NETWORK_LIST";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (SET_AUTO_FREEZE_LIST.equals(getIntent().getAction())) {
            setAutoFreezeList();
        } else if (SET_HIDE_LIST.equals(getIntent().getAction())) {
            setHideList();
        } else if (SET_BLOCK_NETWORK_LIST.equals(getIntent().getAction())) {
            setBlockNetworkList();
        }

        finish();
    }

    // The mirror image of setAutoFreezeList: this list is read by FreezeService, which runs
    // in the work profile, so it must be written there. Launch with
    // "am start --user <profile>", where the id comes from "pm list users". It is NOT
    // fixed: rebuilding the profile on 2026-09-20 moved it from 11 to 12, then to 13.
    private void setHideList() {
        DevicePolicyManager policyManager =
                (DevicePolicyManager) getSystemService(Context.DEVICE_POLICY_SERVICE);
        if (!policyManager.isProfileOwnerApp(getPackageName())) {
            Toast.makeText(this, R.string.hide_list_wrong_profile, Toast.LENGTH_LONG).show();
            return;
        }

        String csv = getIntent().getStringExtra("list");
        String[] list = (csv == null || csv.isEmpty()) ? new String[0] : csv.split(",");
        LocalStorageManager.getInstance()
                .setStringList(LocalStorageManager.PREF_MANAGED_HIDE_LIST, list);
        Toast.makeText(this, getString(R.string.hide_list_set, list.length),
                Toast.LENGTH_LONG).show();
    }

    // Same profile as the hide list and for the same reason: NetworkBlockService runs
    // in the work profile, so the list has to be written there. Launch with
    // "am start --user <profile>", with the id read from "pm list users", never assumed.
    private void setBlockNetworkList() {
        DevicePolicyManager policyManager =
                (DevicePolicyManager) getSystemService(Context.DEVICE_POLICY_SERVICE);
        if (!policyManager.isProfileOwnerApp(getPackageName())) {
            Toast.makeText(this, R.string.block_network_list_wrong_profile, Toast.LENGTH_LONG).show();
            return;
        }

        String csv = getIntent().getStringExtra("list");
        String[] list = (csv == null || csv.isEmpty()) ? new String[0] : csv.split(",");
        LocalStorageManager.getInstance()
                .setStringList(LocalStorageManager.PREF_MANAGED_BLOCK_NETWORK_LIST, list);
        NetworkBlockService.apply(this);
        Toast.makeText(this, getString(R.string.block_network_list_set, list.length),
                Toast.LENGTH_LONG).show();
    }

    private void setAutoFreezeList() {
        // The list belongs to the main profile: that is where actionPublicFreezeAll()
        // reads it before forwarding FREEZE_ALL_IN_LIST to the profile owner. Writing it
        // on the profile side would store it where nothing ever reads it, so say so
        // rather than failing quietly.
        DevicePolicyManager policyManager =
                (DevicePolicyManager) getSystemService(Context.DEVICE_POLICY_SERVICE);
        if (policyManager.isProfileOwnerApp(getPackageName())) {
            Toast.makeText(this, R.string.auto_freeze_list_wrong_profile, Toast.LENGTH_LONG).show();
            return;
        }

        String csv = getIntent().getStringExtra("list");
        String[] list = (csv == null || csv.isEmpty()) ? new String[0] : csv.split(",");
        LocalStorageManager.getInstance()
                .setStringList(LocalStorageManager.PREF_AUTO_FREEZE_LIST_WORK_PROFILE, list);
        Toast.makeText(this, getString(R.string.auto_freeze_list_set, list.length),
                Toast.LENGTH_LONG).show();
    }
}
