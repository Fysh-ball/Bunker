# Bunker roadmap

Bunker exists because a work profile is the strongest isolation Android gives an
unprivileged app, and almost nothing ships on top of it. Shelter proved the
container works. Bunker is about what you can do once you are the profile owner.

Everything below is reachable with profile owner rights alone. No root, no
Shizuku, no privileged permissions, no proprietary dependency.

Status words used here mean exactly one thing each:

- **shipped** runs on a handset today
- **verified** the API exists and the semantics are documented, code not written
- **needs measuring** the API exists but a limit is suspected and has to be
  proven on a device before it is promised to anyone

## Shipped

**Sleep on screen off, wake on unlock.** Managed apps suspend when the screen
goes off and come back when the keyguard is dismissed, not when the screen
merely lights up. Suspension leaves the launcher icon in place, so folders
survive. Apps named in the hide list disappear completely instead.

**Nothing watches you type unless you say so.** A keyboard and an accessibility
service both see every word that crosses the screen, so each one installed in the
profile carries its own switch in the app's menu. The platform's resting state is
"no restriction", and ticking everything back on restores exactly that rather than
pinning today's list, so a keyboard installed next week is not silently blocked.
The profile refuses to drop a keyboard that is still switched on over there, and
that refusal reaches the UI instead of being painted over with a tick.

**Shell configuration.** The auto freeze and hide lists can be set from adb,
because marking 57 apps by hand is 57 long presses.

## Next: the per app firewall

Any managed app can be taken off the network without uninstalling it,
freezing it or trusting it to behave.

A profile owner can call `setAlwaysOnVpnPackage(admin, ourPackage,
lockdownEnabled = false)`. That pins our own VpnService on inside the work
profile: the user cannot turn it off and it comes back by itself. The VPN is
not a tunnel to anywhere. It terminates locally and never forwards, so any app
routed into it simply has no network.

`VpnService.Builder.addAllowedApplication` decides who gets routed in. Blocked
apps go into the tun and die there. Every other app is outside the VPN and its
traffic is untouched.

Lockdown is deliberately **off**, and that is worth being precise about because
the obvious reading is backwards. Lockdown blocks any app that is *not* routed
through the VPN. Combined with an allow list naming only the apps we want
offline, it would kill the network for everything else in the profile, which is
the exact opposite of the feature. Lockdown is the right switch for a real
tunnel and the wrong one for a black hole.

**Android allows exactly one VPN per profile, and Bunker will not take it from
you.** If you already run Mullvad, a tailnet node, or anything else inside the
work profile, that app owns the slot and the cut off cannot be turned on. This
is not a soft preference: the slot is singular, so a blocker that grabbed it
would silently drop your tunnel the first time you ticked one app.

Bunker checks before it acts, from two readings that do not share a source: the
always-on package the profile owner has pinned, and a scan of the profile's live
networks for one carrying VPN transport. If either says the slot is taken, the
service stands down and the menu says which app is holding it. Turning a block
*off* is never refused, so a VPN appearing later can never strand an app with no
network. A VPN in your personal profile is a separate slot and is unaffected.

The honest shape of the trade: per app internet control and a profile-wide VPN
are mutually exclusive on the same profile. Wanting both means putting the apps
you want offline in the work profile and the VPN in the personal one, or the
other way round.

Status: works on an Android 15 emulator, measured 2026-12-22, and not yet run on
a handset. The blocked app got no reply while two other apps in the profile and
the same app in the personal profile kept their network. The block held after
Bunker was killed, after a reboot and after a freeze and unlock, and switching it
off gave the network back and freed the VPN slot. It moves to shipped once a
handset shows the same.

## Next: per app permissions that the app cannot ask its way out of

`DevicePolicyManager.setPermissionGrantState` lets a profile owner pin a runtime
permission for a managed app to granted or denied. Denied means the app does not
get a prompt and cannot nag: the answer is already there and the user of the app
cannot change it in Settings either.

Paired with the profile-wide switches, that is a real privacy console:

- `setCameraDisabled` kills the camera for the whole profile.
- `DISALLOW_SHARE_LOCATION` kills location for the whole profile.
- `setScreenCaptureDisabled` stops screenshots and screen recording of profile
  windows, which also blocks other apps capturing them.
- `setPermissionGrantState` then does the per app detail work underneath.

Status: needs measuring. A profile owner on a personally owned device is more
restricted than one on a company owned device, and the sensor permissions
(location, camera, microphone, body sensors) are where that line is usually
drawn. Denying is expected to work where granting does not, which is the
direction we care about, but it gets measured on the handset before it is
written down as a feature.

## Then

**Schedule.** Sleep and wake by time of day, so work apps are simply not running
outside working hours. The freeze machinery already exists; this is an alarm and
a UI.

**Sleep on disuse.** An app untouched for N days puts itself back to sleep.
Shelter already holds the usage stats permission, so the data is there.

**Per app lock.** A credential prompt in front of a chosen app. Needs a
foreground watcher, which is the expensive part and the reason to do it last.

**Backup and restore.** One exported file holding the lists and settings, so a
wipe costs minutes rather than a day. Exported as plain readable JSON, not an
opaque blob.


## Parked

**Panic lock.** One tap locks the bunker and throws away the key its files are
decrypted with, so nothing inside can be read until the bunker's own lock is
entered. `lockNow(FLAG_EVICT_CREDENTIAL_ENCRYPTION_KEY)` on the profile side,
reached the same way the batch freeze shortcut is: a public action forwarded into
the profile, plus a launcher shortcut.

The platform refuses the flag unless the profile has a lock of its own, separate
from the phone's, and `isUsingUnifiedPassword` says whether it does. Warn when the
shortcut is made, while the user is looking at the screen: a toast fired behind a
lock screen is a toast nobody reads. On this handset a separate profile lock also
stops fingerprint working in the profile until it is enrolled again on both sides,
which is a real cost and gets said out loud before it is asked for.

**Settings lockdown.** `addUserRestriction` for the switches worth nailing shut
and `setApplicationRestrictions` for the per app detail. Pick the restrictions
from what actually leaks: installing from unknown sources, adding accounts,
changing the VPN, debugging.

## Loose ends

- GitHub Sponsors is applied for but not live, so `/sponsors/Fysh-ball` still
  redirects to the plain profile and that row ships hidden. The signup form was
  filed on 2026-09-21 (contact admin@fysh.site, Canada, bank account payouts) and
  two steps remain: a Stripe identity check that needs photo ID, then Publish,
  which stays greyed out until the identity check clears. Deliberately parked
  there: the ID check was more than the row is worth for now. If it is ever
  finished, `settings_support_github_url` takes
  `https://github.com/sponsors/Fysh-ball` and the row unhides itself. There is no
  Liberapay account, so that row is hidden too. Monero and Bitcoin are live and
  carry the whole Support section in the meantime.
- Tailscale holds the work profile's single VPN slot, so the per app network block
  stands down there and says so. That trade was made deliberately.
- The freeze list still names `com.apkmirror.helper.prod` and
  `de.rwth_aachen.phyphox`, both uninstalled.
- `com.samsung.android.authfw` was left installed in the profile on purpose while
  profile fingerprint is misbehaving. Revisit once it is enrolled on both sides.

## Not planned

**Cloning apps beyond what the work profile does.** That is what the profile is.

**Anything needing root or Shizuku.** The whole point is that an ordinary user
with an ordinary phone can run this.

**Telemetry.** There is none and there will be none. No analytics library, no
crash reporter, no network calls of our own.
- One UI's "Put unused apps to sleep" deep sleeps the main profile copy of Bunker
  about eighty seconds after it leaves the foreground, and a deep slept package is
  `DISABLED_UNTIL_USED`, so `CrossProfileDocumentsProvider` stops resolving and File
  Shuttle silently dies: the Bunker root disappears from the Documents UI drawer and
  anything already open says "Can't load content at the moment". The app cannot
  exempt itself. Bunker was added to Settings > Battery > Background usage limits >
  Never auto sleeping apps on 2026-09-21. Worth a line in the File Shuttle summary so
  the next person does not debug the provider.
