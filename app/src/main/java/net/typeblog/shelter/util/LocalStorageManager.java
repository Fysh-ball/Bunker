package net.typeblog.shelter.util;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class LocalStorageManager {
    public static final String PREF_IS_SETTING_UP = "is_setting_up";
    public static final String PREF_HAS_SETUP = "has_setup";
    public static final String PREF_AUTO_FREEZE_LIST_WORK_PROFILE = "auto_freeze_list_work_profile";
    public static final String PREF_CROSS_PROFILE_FILE_CHOOSER = "cross_profile_file_chooser";
    public static final String PREF_AUTH_KEY = "auth_key";
    public static final String PREF_AUTO_FREEZE_SERVICE = "auto_freeze_service";
    public static final String PREF_DONT_FREEZE_FOREGROUND = "dont_freeze_foreground";
    public static final String PREF_AUTO_FREEZE_DELAY = "auto_freeze_delay";
    // Fork addition: work-profile side copy of the list this profile puts to sleep on
    // screen off and wakes on screen on, plus which of those two states it is in now.
    public static final String PREF_MANAGED_FREEZE_LIST = "managed_freeze_list";
    public static final String PREF_MANAGED_FROZEN = "managed_frozen";
    // The subset of the managed list that disappears completely rather than merely greying
    // out. Everything managed and NOT in here is suspended instead, which is what keeps the
    // launcher from forgetting the folder an icon lived in.
    public static final String PREF_MANAGED_HIDE_LIST = "managed_hide_list";
    // Fork addition: packages whose network NetworkBlockService routes into a dead
    // interface. Lives in the work profile, because that is where the VPN runs.
    public static final String PREF_MANAGED_BLOCK_NETWORK_LIST = "managed_block_network_list";
    // One-shot: the migration off "hide everything" has been applied.
    public static final String PREF_MANAGED_UNHIDE_DONE = "managed_unhide_done";
    public static final String PREF_BLOCK_CONTACTS_SEARCHING = "block_contacts_searching";
    public static final String PREF_PAYMENT_STUB = "payment_stub";

    private static final String LIST_DIVIDER = ",";

    private static LocalStorageManager sInstance = null;
    private SharedPreferences mPrefs = null;

    private LocalStorageManager(Context context) {
        mPrefs = context.getSharedPreferences("prefs", Context.MODE_PRIVATE);
    }

    // Should be called in Application class
    public static void initialize(Context context) {
        sInstance = new LocalStorageManager(context);
    }

    public static LocalStorageManager getInstance() {
        if (sInstance == null) {
            throw new IllegalStateException("LocalStorageManager must be initialized at start-up");
        }
        return sInstance;
    }

    // === Wrapper methods from SharedPreferences ===
    public void remove(String pref) {
        mPrefs.edit().remove(pref).apply();
    }

    public boolean getBoolean(String pref) {
        return mPrefs.getBoolean(pref, false);
    }

    public void setBoolean(String pref, boolean value) {
        mPrefs.edit().putBoolean(pref, value).apply();
    }

    public int getInt(String pref) {
        return mPrefs.getInt(pref, Integer.MIN_VALUE);
    }

    public void setInt(String pref, int value) {
        mPrefs.edit().putInt(pref, value).apply();
    }

    public String getString(String pref) {
        return mPrefs.getString(pref, null);
    }

    public void setString(String pref, String value) {
        mPrefs.edit().putString(pref, value).apply();
    }

    public String[] getStringList(String pref) {
        return mPrefs.getString(pref, "").split(LIST_DIVIDER);
    }

    public void setStringList(String pref, String[] list) {
        mPrefs.edit().putString(pref, Utility.stringJoin(LIST_DIVIDER, list)).apply();
    }

    public boolean stringListContains(String pref, String item) {
        return Arrays.asList(getStringList(pref)).indexOf(item) >= 0;
    }

    public void appendStringList(String pref, String newItem) {
        String str = mPrefs.getString(pref, null);
        if (str == null) {
            str = newItem;
        } else {
            str += LIST_DIVIDER + newItem;
        }
        mPrefs.edit().putString(pref, str).apply();
    }

    public void removeFromStringList(String pref, String item) {
        List<String> list = new ArrayList<>(Arrays.asList(getStringList(pref)));
        list.removeIf(item::equals);
        setStringList(pref, list.toArray(new String[]{}));
    }
}
