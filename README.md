# Bunker

Bunker turns Android's work profile into a privacy tool rather than a filing
cabinet. Apps you do not trust go in, and while they are in there you decide
when they may run and what they may see.

It is a fork of [Shelter](https://gitea.angry.im/PeterCxy/Shelter) by PeterCxy,
GPL-3.0 like its parent.

<p>
<img src="metadata/en-US/images/phoneScreenshots/1.png" width="24%" alt="The app list, with four apps asleep">
<img src="metadata/en-US/images/phoneScreenshots/2.png" width="24%" alt="The menu for one app, with Auto Freeze and Block network switched on">
<img src="metadata/en-US/images/phoneScreenshots/3.png" width="24%" alt="The settings page">
<img src="metadata/en-US/images/phoneScreenshots/4.png" width="24%" alt="The first page of the setup">
</p>

## What differs from Shelter

The main differences, compared with Shelter's source in December 2026.

| | Shelter | Bunker |
| --- | --- | --- |
| **Automatic freezing** | Freezes the Auto Freeze apps you opened with "Unfreeze & Launch", after a delay you choose. They stay frozen until you unfreeze them. | Also puts every app on your Auto Freeze list to sleep each time the screen goes off, and wakes them when you unlock. Starts after your first Batch Freeze. |
| **What Batch Freeze does to the icon** | The app is hidden, so its icon leaves the launcher. | The app is suspended. The icon stays, greyed out, so folders keep their place. |
| **Blocking one app's internet** | Not included. | A switch per app. |
| **Keyboards and accessibility services in the profile** | No switch in the app. | A switch for each one you install, so you decide which may see what you type. |
| **Setting the lists from a computer** | Not included. | The freeze, hide and internet lists can be set over adb. |
| **adb access to the work profile** | Android's default, which is off. | Turned on, so the profile can be managed over adb. |
| **Colours** | Follows your wallpaper on Android 12 and later. | One fixed palette. |
| **Where to get it** | F-Droid, or the author's own repository. | This repository's releases page. |

Bunker has its own application id and signing key, so it can be installed next to
Shelter and neither will try to update the other. Android normally allows one
work profile at a time, so only one of them can be set up and in use.

**A keyboard tip.** A keyboard sees everything you type. If you want one inside the
work profile that works offline, we suggest [FUTO Keyboard](https://keyboard.futo.org/).
It is a suggestion only: Bunker never installs or removes a keyboard on its own.

**One VPN per profile.** Blocking an app's internet uses the work profile's only
VPN slot. If you already run a VPN inside the work profile, Bunker leaves it
alone and refuses the block. A VPN in your personal profile is a separate slot
and is unaffected.

## Why a fork

Shelter's author describes it as being in maintenance mode: kept working on new
Android versions, with few new features planned. Bunker starts from a different
premise. Setting up a work profile makes your app the **profile owner**, and a
profile owner can do a great deal more than hold apps: pin permissions so an app
cannot ask its way past them, force an always-on VPN, disable the camera or
screenshots for everything inside. That is what Bunker sets out to offer.

No root, no Shizuku, no privileged permissions, no proprietary dependency, and
no telemetry of any kind.

[ROADMAP.md](ROADMAP.md) has what comes next and, more usefully, what has been
verified against the SDK versus what still has to be measured on a handset.

## Who maintains this

Bunker is maintained by Fysh-ball. Contact: bunker@fysh.site, or open an issue.

## Installing

Take the APK from the
[releases page](https://github.com/Fysh-ball/Bunker/releases). Bunker is not on
F-Droid yet.

You cannot switch between builds signed with different keys without
uninstalling first, and uninstalling Bunker means losing the work profile and
everything in it.

## Building

You need JDK 21 and the Android SDK with platform 35 and build tools
35.0.0. Point `ANDROID_HOME` at the SDK.

    git clone --recurse-submodules https://github.com/Fysh-ball/Bunker.git
    cd Bunker
    ./gradlew assembleRelease

That gives an unsigned APK in `app/build/outputs/apk/release/`. To have the build
sign it, put the details in `local.properties`, which is gitignored and must stay
that way:

    KEYSTORE_PATH=/path/to/your.jks
    KEYSTORE_PASSWORD=...
    KEY_ALIAS=...
    KEY_PASSWORD=...

Every release needs the same key. Android refuses an update signed with a
different one.

`./gradlew assembleDebug` builds a debug version. `./gradlew
:app:testReleaseUnitTest :app:lintRelease` runs the tests and lint.

The Java package is still `net.typeblog.shelter` even though the application id
is `site.fysh.bunker`. That is deliberate: the package is a class namespace, not
an identity, and keeping it means upstream fixes still rebase cleanly.

## Caveats

- Bunker is only as strong as your Android version's work profile
  implementation. If you run a vendor ROM that plays loose with it, that is the
  ceiling, not this app. See Google's
  [work profile notes](https://support.google.com/work/android/answer/6191949).
- Read the setup wizard text. It is not boilerplate.
- To uninstall, delete the work profile in Settings first, then uninstall the
  app.

## Credit

Shelter is PeterCxy's work and most of this codebase is still his. If you find
Bunker useful, [his Patreon](https://www.patreon.com/PeterCxy) is a good place
to say so. Bunker's own support links are in the app under Settings, including
[Ko-fi](https://ko-fi.com/fysh_yum).

Most translations came with the fork, thanks to Shelter's translators.

## License

GPL-3.0, inherited from Shelter. Modified by Fysh-ball in 2026. See
[LICENSE](LICENSE).
