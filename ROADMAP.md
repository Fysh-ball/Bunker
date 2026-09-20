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

**Shell configuration.** The auto freeze and hide lists can be set from adb,
because marking 57 apps by hand is 57 long presses.

## Next: the per app firewall

This is the feature no work profile app offers, and it is the reason to build
Bunker rather than keep patching Shelter.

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

What that buys:

- Per app internet on or off, enforced by the routing table rather than by
  asking the app nicely.
- The app cannot escape it, and the user cannot accidentally switch it off.
- It composes with sleeping. An app can be awake, usable and permanently
  offline.

Cost to be honest about: Android allows one VPN per profile. Anyone already
running a VPN inside their work profile cannot have both. Personal side VPNs
are unaffected.

Status: the APIs are verified present in the SDK we compile against. The
lockdown semantics above are read off the documented behaviour and get
confirmed on a handset before this ships.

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

## Not planned

**Cloning apps beyond what the work profile does.** That is what the profile is.

**Anything needing root or Shizuku.** The whole point is that an ordinary user
with an ordinary phone can run this.

**Telemetry.** There is none and there will be none. No analytics library, no
crash reporter, no network calls of our own.
