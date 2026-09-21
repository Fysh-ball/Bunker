// IShelterService.aidl
package net.typeblog.shelter.services;

import android.content.pm.ApplicationInfo;

import net.typeblog.shelter.services.IAppInstallCallback;
import net.typeblog.shelter.services.IGetAppsCallback;
import net.typeblog.shelter.services.ILoadIconCallback;
import net.typeblog.shelter.services.IStartActivityProxy;
import net.typeblog.shelter.util.ApplicationInfoWrapper;
import net.typeblog.shelter.util.UriForwardProxy;

interface IShelterService {
    void ping();
    void stopShelterService(boolean kill);
    void getApps(IGetAppsCallback callback, boolean showAll);
    void loadIcon(in ApplicationInfoWrapper info, ILoadIconCallback callback);
    void installApp(in ApplicationInfoWrapper app, IAppInstallCallback callback);
    void installApk(in UriForwardProxy uri, IAppInstallCallback callback);
    void uninstallApp(in ApplicationInfoWrapper app, IAppInstallCallback callback);
    void freezeApp(in ApplicationInfoWrapper app);
    void unfreezeApp(in ApplicationInfoWrapper app);
    boolean hasUsageStatsPermission();
    boolean hasSystemAlertPermission();
    boolean hasAllFileAccessPermission();
    List<String> getCrossProfileWidgetProviders();
    boolean setCrossProfileWidgetProviderEnabled(String pkgName, boolean enabled);
    void setStartActivityProxy(in IStartActivityProxy proxy);
    List<String> getCrossProfilePackages();
    void setCrossProfilePackages(in List<String> packages);
    List<String> getNetworkBlockedPackages();
    void setNetworkBlockedPackages(in List<String> packages);
    String getVpnConflict();

    // Fork additions. A keyboard or an accessibility service sees everything on screen, so
    // these say which non-system ones may run inside the profile. All four are profile
    // owner calls and cannot run in the main profile process where the UI lives.
    //
    // The permitted lists are nullable, and null is the platform's own "no restriction"
    // state rather than an error. The setters return whether the platform accepted the
    // list: it refuses while something outside it is still switched on over there.
    List<String> getInputMethodPackages();
    @nullable List<String> getPermittedInputMethods();
    boolean setPermittedInputMethods(in @nullable List<String> packages);
    List<String> getAccessibilityPackages();
    @nullable List<String> getPermittedAccessibilityServices();
    boolean setPermittedAccessibilityServices(in @nullable List<String> packages);
}
