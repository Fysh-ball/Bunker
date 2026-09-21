package net.typeblog.shelter.services;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.PendingIntent;
import android.app.Service;
import android.app.admin.DevicePolicyManager;
import android.app.usage.UsageStats;
import android.app.usage.UsageStatsManager;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.IBinder;
import android.util.Log;

import androidx.annotation.Nullable;

import net.typeblog.shelter.R;
import net.typeblog.shelter.receivers.ShelterDeviceAdminReceiver;
import net.typeblog.shelter.ui.DummyActivity;
import net.typeblog.shelter.util.LocalStorageManager;
import net.typeblog.shelter.util.SettingsManager;
import net.typeblog.shelter.util.Utility;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.HashSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

// This service simply registers a screen-off listener that will be called
// when the user locks the screen. When this happens, this service
// will freeze all the apps that the user launched through Unfreeze & Launch
// during the last session.
public class FreezeService extends Service {
    // Freeze the managed list now, instead of the wake-on-start behaviour below. "Freeze all"
    // runs while the phone is unlocked, and onStartCommand's unlocked branch would otherwise
    // immediately undo it. An explicit action keeps the two intents from cancelling out.
    public static final String ACTION_FREEZE_NOW = "site.fysh.bunker.action.FREEZE_NOW";

    private static final String TAG = "FreezeService";
    // Set when the service finds itself outside the work profile and gives up in
    // onCreate. onDestroy has to know, or it unregisters receivers that were never
    // registered and throws on the way out.
    private boolean mStoodDown = false;
    // Use a static variable and static methods to store the current list to be frozen
    // We don't need to run this service in another process, so the static context should
    // be sufficient for this. DummyActivity will use these static methods to add more apps
    // to the list
    private static List<String> sAppToFreeze = new ArrayList<>();
    public static synchronized void registerAppToFreeze(String app) {
        if (!sAppToFreeze.contains(app)) {
            sAppToFreeze.add(app);
        }
    }

    public static synchronized boolean hasPendingAppToFreeze() {
        return sAppToFreeze.size() > 0;
    }

    // An app being inactive for this amount of time will be frozen
    private static final long APP_INACTIVE_TIMEOUT = 1000;

    // Notification ID
    private static final int NOTIFICATION_ID = 0xe49c0;

    // The actual receiver of the screen-off event
    private BroadcastReceiver mLockReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            // Save usage statistics right now!
            // We need to use the statics at this moment
            // for "skipping foreground apps"
            // No app is foreground after the screen is locked.
            mScreenLockTime = new Date().getTime();

            // Fork change: freeze the managed list NOW, not on the delayed alarm below.
            // That alarm is AlarmManager.set(), which is inexact, and the device starts
            // dropping toward idle the moment the screen goes off, so the system defers it.
            // Measured: with the delay set to 0 the managed apps were still awake 20s after
            // screen-off on one run and asleep by 31s on the next. "Asleep while the screen
            // is off" cannot be built on an alarm the system is free to postpone.
            //
            // The alarm still guards upstream's sAppToFreeze list, where the delay is wanted:
            // it exists so unlocking again quickly cancels the freeze of apps you just used.
            freezeManagedApps();
            if (SettingsManager.getInstance().getSkipForegroundEnabled() &&
                    Utility.checkUsageStatsPermission(FreezeService.this)) {
                UsageStatsManager usm = getSystemService(UsageStatsManager.class);
                mUsageStats = usm.queryAndAggregateUsageStats(mScreenLockTime - APP_INACTIVE_TIMEOUT, mScreenLockTime);
            }

            // Delay the work so that it can be canceled if the screen
            // gets unlocked before the delay passes
            mAlarmManager.set(AlarmManager.RTC_WAKEUP,
                    System.currentTimeMillis() + ((long) SettingsManager.getInstance().getAutoFreezeDelay()) * 1000,
                    null, mFreezeWork, null);
        }
    };

    // Two different events, deliberately.
    //
    // Upstream registered a receiver only for the length of the freeze delay, purely to cancel
    // a pending freeze. That still happens here on ACTION_SCREEN_ON, because the screen coming
    // on at all is what should call off a freeze of the apps you were just using.
    //
    // Waking the managed list is the half upstream does not have, and it is deliberately NOT
    // on ACTION_SCREEN_ON. That fires when the screen merely lights up, so glancing at a
    // notification on a locked phone would wake all of them. ACTION_USER_PRESENT fires only
    // after the keyguard is actually dismissed.
    private BroadcastReceiver mWakeReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            mAlarmManager.cancel(mFreezeWork);

            if (Intent.ACTION_USER_PRESENT.equals(intent.getAction())) {
                wakeManagedApps();
            }
        }
    };

    // Usage statistics when the screen was locked
    // We keep it here since we need the data AT THE MOMENT when screen gets locked
    // If we don't have the permission to use UsageStats
    // or "do not freeze foreground apps" is not enabled,
    // then we won't need any usage stats, so we just keep
    // it empty in those cases
    private Map<String, UsageStats> mUsageStats = new HashMap<>();
    private long mScreenLockTime = -1;

    // Delayed work
    private AlarmManager mAlarmManager;

    // Serialises the managed wake/freeze passes off the main thread.
    private final ExecutorService mWorker = Executors.newSingleThreadExecutor();

    private AlarmManager.OnAlarmListener mFreezeWork = () -> {
        synchronized (FreezeService.class) {
            if (sAppToFreeze.size() > 0) {
                DevicePolicyManager dpm = getSystemService(DevicePolicyManager.class);
                ComponentName adminComponent = new ComponentName(FreezeService.this, ShelterDeviceAdminReceiver.class);
                for (String app : sAppToFreeze) {
                    boolean shouldFreeze = true;
                    UsageStats stats =  mUsageStats.get(app);
                    if (stats != null && mScreenLockTime - stats.getLastTimeUsed() <= APP_INACTIVE_TIMEOUT &&
                            stats.getTotalTimeInForeground() >= APP_INACTIVE_TIMEOUT) {
                        // Don't freeze foreground apps if requested
                        shouldFreeze = false;
                    }

                    if (shouldFreeze) {
                        dpm.setApplicationHidden(adminComponent, app, true);
                    }
                }
                sAppToFreeze.clear();
            }

            // Fork change: upstream stopped here, because the service existed only to freeze
            // what the user had launched. This fork must stay alive to catch the next
            // screen-on, so it only stops when there is nothing left to manage.
            if (getManagedList().length == 0) {
                stopSelf();
            }
        }
    };

    private String[] getManagedList() {
        return LocalStorageManager.getInstance()
                .getStringList(LocalStorageManager.PREF_MANAGED_FREEZE_LIST);
    }

    private DevicePolicyManager dpm() {
        return getSystemService(DevicePolicyManager.class);
    }

    private ComponentName admin() {
        return new ComponentName(this, ShelterDeviceAdminReceiver.class);
    }

    // Two mechanisms, because they differ in exactly one way that matters to the user.
    //
    // setApplicationHidden makes the app look uninstalled, so the launcher drops its icon and
    // One UI forgets which folder it was in. On wake it returns as a brand new app, loose.
    //
    // setPackagesSuspended leaves the app installed and visible, just greyed and unlaunchable,
    // so the launcher is never told anything went away and the folder survives. It also takes
    // the whole array in ONE binder call rather than one per app.
    //
    // So: suspend by default, and hide only the packages the user explicitly listed as ones
    // that should vanish entirely. Both stop the app running, which is the privacy half.
    //
    // There is deliberately NO "we are already in that state" short circuit on a stored flag.
    // One was here, and it is what made the bug above unrecoverable: waking set the flag to
    // awake after unhiding only the hide list, so the flag then said awake while all 57 apps
    // were still hidden, and every later wake early-returned without repairing them. Measured
    // on a handset 2026-09-20. The wake pass is the recovery path, so it must not be gated on
    // the piece of state that goes wrong. Both directions are idempotent at the framework
    // level, which makes redoing them safe; the price is one bulk setPackagesSuspended call
    // plus one setApplicationHidden call per managed app on each lock and each unlock.
    private void setManagedHidden(boolean hidden) {
        String[] list = getManagedList();
        if (list.length == 0) return;

        LocalStorageManager storage = LocalStorageManager.getInstance();

        Set<String> toHide = new HashSet<>(Arrays.asList(
                storage.getStringList(LocalStorageManager.PREF_MANAGED_HIDE_LIST)));

        List<String> toSuspend = new ArrayList<>(list.length);
        for (String app : list) {
            // Only ever touch packages that are actually managed, so a stale hide list cannot
            // reach outside the set the user signed up for.
            if (!toHide.contains(app)) toSuspend.add(app);
        }

        if (!toSuspend.isEmpty()) {
            dpm().setPackagesSuspended(admin(), toSuspend.toArray(new String[0]), hidden);
        }
        if (hidden) {
            for (String app : list) {
                if (toHide.contains(app)) dpm().setApplicationHidden(admin(), app, true);
            }
        } else {
            // Waking unhides EVERY managed package, not just the hide list. An app hidden by
            // an older build, or by a freeze path that did not go through here, is invisible
            // to the launcher and nothing else would ever bring it back: the hide list is the
            // only thing the old code unhid, so a package absent from it stayed gone. Measured
            // 2026-09-20: "freeze all" hid all 57, the hide list was empty, and the wake pass
            // unhid none of them. setApplicationHidden(false) on a visible app is a no-op, so
            // the repair costs one binder call per managed app and cannot make things worse.
            for (String app : list) {
                dpm().setApplicationHidden(admin(), app, false);
            }
        }
    }

    // Both entry points are on the main thread: onCreate, and a broadcast receiver whose
    // onReceive has a hard time budget. Walking the managed list is one binder call per app,
    // so doing it inline is an ANR at any realistic list size. Serialise it onto one worker
    // instead, which also keeps a wake and a freeze from interleaving.
    private void wakeManagedApps() {
        mWorker.execute(() -> {
            setManagedHidden(false);
            // An app on the hide list is setApplicationHidden while asleep, which makes it
            // invisible to PackageManager, so NetworkBlockService.addAllowedApplication
            // skipped it when the interface was built. Unhiding it makes it visible again
            // and it would come back with a working network until something else happened
            // to rebuild the VPN. Rebuild it here, while we know the set just changed.
            NetworkBlockService.apply(FreezeService.this);
        });
    }

    private void freezeManagedApps() {
        mWorker.execute(() -> setManagedHidden(true));
    }

    @Override
    public void onCreate() {
        super.onCreate();

        // Fork fix: this service acts only through dpm.setPackagesSuspended(), for the bulk
        // of the list, and dpm.setApplicationHidden(), for the explicit hide list. Both are
        // profile-owner only, so it has no work at all in the main profile. Started
        // there it used to reach startForeground() and die: the systemExempted foreground
        // service type demands SCHEDULE_EXACT_ALARM, USE_EXACT_ALARM or android:activate_vpn,
        // and the main profile holds none of them, while the work profile holds activate_vpn
        // through the always-on VPN consent. The SecurityException killed the process in the
        // middle of the setup wizard. Stand down rather than ask for a slot we cannot have.
        // Measured on a handset 2026-09-20, Android 16 / SDK 36.
        //
        // This guard is defence in depth, NOT a licence to start the service here. It cannot
        // satisfy the startForegroundService() contract: there is no foreground type this
        // process may claim outside the work profile, so a caller that used
        // startForegroundService() still gets the process killed, now with
        // ForegroundServiceDidNotStartInTimeException. BootReceiver is the caller that used
        // to do this and it now checks ownership itself. Keep it that way.
        if (!dpm().isProfileOwnerApp(getPackageName())) {
            Log.w(TAG, "not the profile owner in this user, standing down");
            mStoodDown = true;
            stopSelf();
            return;
        }

        mAlarmManager = getSystemService(AlarmManager.class);
        // This is the only thing that we do
        registerReceiver(mLockReceiver, new IntentFilter(Intent.ACTION_SCREEN_OFF));
        IntentFilter wakeFilter = new IntentFilter(Intent.ACTION_SCREEN_ON);
        wakeFilter.addAction(Intent.ACTION_USER_PRESENT);
        registerReceiver(mWakeReceiver, wakeFilter);
        // Use foreground notification to keep this service alive until screen is locked
        setForeground();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        // onCreate gave up: there is nothing here to start, and nothing to restart later.
        if (mStoodDown) {
            return START_NOT_STICKY;
        }

        // The service can be started while the screen is already on: at boot, or right after
        // the managed list is first applied. Nothing would deliver ACTION_SCREEN_ON in that
        // case, so wake here rather than leaving the apps hidden until the next screen cycle.
        //
        // This belongs in onStartCommand, NOT onCreate. onCreate runs once per process, so an
        // already-running service swallows the start that was meant to apply a freshly written
        // list. Measured: startForegroundService on a live service bumped lastStartId to 2 and
        // left all 57 apps hidden.
        if (intent != null && ACTION_FREEZE_NOW.equals(intent.getAction())) {
            freezeManagedApps();
            return super.onStartCommand(intent, flags, startId);
        }

        if (Utility.isUnlocked(this)) {
            wakeManagedApps();
        }

        return super.onStartCommand(intent, flags, startId);
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        if (mStoodDown) {
            // Nothing was ever registered, and unregisterReceiver throws on an unknown one.
            return;
        }
        unregisterReceiver(mLockReceiver);
        unregisterReceiver(mWakeReceiver);
        mWorker.shutdown();
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void setForeground() {
        Notification notification = Utility.buildNotification(this,
                getString(R.string.service_auto_freeze_title),
                getString(R.string.service_auto_freeze_title),
                getString(R.string.service_auto_freeze_desc),
                R.drawable.ic_lock_open_white_24dp
        );

        // Add a quick action to freeze all applications in list right now
        // by just reusing the intent for the "freeze all" desktop shortcut
        Intent intentFreeze = new Intent(DummyActivity.PUBLIC_FREEZE_ALL);
        // The intent for the shortcut lives in the main profile, while this
        // service runs in the work profile.
        //
        // Fork fix: the action is a CONVENIENCE and must never be able to take the service
        // down. transferIntentToProfileUnsigned throws when nothing in the other profile
        // resolves the intent, which is the normal state while a profile is still being
        // provisioned and the permanent state when there is no profile at all. Thrown out of
        // onCreate it kills the process, so freezing and waking stop working because the
        // button beside them could not be drawn. Verified on a handset 2026-09-20: two fatal
        // crashes during Bunker's own setup wizard, both from exactly this line.
        try {
            Utility.transferIntentToProfileUnsigned(this, intentFreeze);
            notification.actions = new Notification.Action[] {
                    new Notification.Action.Builder(
                            null, getString(R.string.service_auto_freeze_now),
                            PendingIntent.getActivity(this, 0, intentFreeze, PendingIntent.FLAG_IMMUTABLE)
                    ).build()
            };
        } catch (IllegalStateException e) {
            Log.w(TAG, "freeze-all notification action omitted, no counterpart in the other "
                    + "profile: " + e.getMessage());
        }

        // Show the notification and begin foreground operation
        startForeground(NOTIFICATION_ID, notification);
    }
}
