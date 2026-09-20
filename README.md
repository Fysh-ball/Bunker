# Bunker

Bunker turns Android's work profile into a privacy tool rather than a filing
cabinet. Apps you do not trust go in, and while they are in there you decide
what they may run, what they may see and, soon, whether they get a network at
all.

It is a fork of [Shelter](https://gitea.angry.im/PeterCxy/Shelter) by PeterCxy,
GPL-3.0 like its parent.

## Who maintains this

Bunker is maintained by Fysh-ball. Contact: bunker@fysh.site, or open an issue.

Shelter has been in declared maintenance mode for a while: one commit in 2026
and none in 2025, and its README says plainly that the author does not intend to
add much, because the work profile API is a fixed surface. That is an honest and
reasonable position for a container.

Bunker starts from a different premise. Setting up a work profile makes your app
the **profile owner**, and a profile owner can do a great deal more than hold
apps: pin permissions so an app cannot ask its way past them, force an always-on
VPN that apps cannot escape, disable the camera or screenshots for everything
inside. Almost none of that is exposed by any work-profile app today. That is
the gap Bunker is for.

No root, no Shizuku, no privileged permissions, no proprietary dependency, and
no telemetry of any kind.

## What is different from Shelter today

- **Managed apps sleep with the screen.** They suspend when the screen goes off
  and come back when you unlock, not when the screen merely lights up for a
  notification. Upstream freezes only what you launched, and leaves it frozen
  until you unfreeze it by hand.
- **Sleeping keeps the icon.** Suspension leaves the app installed and visible
  but greyed and unlaunchable, so your launcher is never told the app went away
  and folder placement survives. Apps named in the hide list still disappear
  completely, for the ones whose presence on screen is itself the problem.
- **The lists can be set from adb**, because marking 57 apps by hand is 57 long
  presses.
- **Per app internet cut off.** Any managed app can be taken off the network
  while staying installed and usable. It is enforced by the routing table, not
  by asking the app nicely, and the app cannot switch it off.
  Android allows one VPN per profile, so if you already run a VPN inside your
  work profile that app owns the slot and Bunker will refuse the cut off rather
  than take the slot and drop your tunnel. A VPN in your personal profile is a
  separate slot and is unaffected.
- **Different application id and signing key**, so Bunker and Shelter can be
  installed side by side and neither will try to update the other.

[ROADMAP.md](ROADMAP.md) has what comes next and, more usefully, what has been
verified against the SDK versus what still has to be measured on a handset.

## Installing

Bunker will be submitted to F-Droid. Until it is listed, take the APK from the
releases page.

You cannot switch between builds signed with different keys without
uninstalling first, and uninstalling Bunker means losing the work profile and
everything in it.

## Building

    ./gradlew assembleDebug

A release build needs signing details in `local.properties`, which is
gitignored and must stay that way:

    KEYSTORE_PATH=/path/to/your.jks
    KEYSTORE_PASSWORD=...
    KEY_ALIAS=...
    KEY_PASSWORD=...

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
Bunker useful, [his Patreon](https://www.patreon.com/PeterCxy) is the right
place to say so; this fork takes no money.

Translations came with the fork and are credited to Shelter's translators on
[Weblate](https://weblate.typeblog.net/projects/shelter/shelter/).

## License

GPL-3.0, inherited from Shelter. Modified by Fysh-ball in 2026. See
[LICENSE](LICENSE).
