1.0.1 (1001)
===

- New signing key. Android needs a fresh install: 1.0.1 cannot update an installed 1.0.0.
- Save what is in the work profile first. It gets deleted when you remove 1.0.0.
- No other changes.

1.0.0 (1000)
===

The first Bunker release. Entries below this one are Shelter's, which Bunker is forked from.

- Apps on your Auto Freeze list now sleep each time the screen goes off and wake when you unlock. Run Batch Freeze once to start it.
- Batch Freeze suspends apps instead of hiding them, so their icons stay in place in the launcher.
- The app list shows which apps are asleep or hidden.
- New switch to block one app's internet. It uses the work profile's only VPN slot, so it does not work next to a VPN inside that profile.
- New switches for which installed keyboards and accessibility services may be used in the work profile.
- The freeze, hide and internet lists can be set over adb.
- The work profile can be reached over adb. Android turns this off by default.
- New name, icon, colours and application id. Bunker cannot update an installed Shelter.
- New "Support us" section in Settings.
- Freezing the Auto Freeze list no longer crashes on Android 7.

1.9.1 (445)
===

- Hotfix crashes below Android 11.

1.9
===

- Updated targetSDK to 34 (Android 14) with compatibility fixes.
- More reliable delayed freezing using AlarmManager (thanks parmaster84).
- Support for cross-profile interactions allowlisting (e.g. for Gboard).
- Removed "Fake Camera" feature as it has not been supported since R.
- Version displayed within the app has now been changed to also reflect the exact Git commit when the app is built.
- File Shuttle no longer appends ".null" or ".bin" suffixes unnecessarily. This should make it work much better with file managers such as Material Files.
- File Shuttle now triggers media scanning much more robustly. Media files (pictures, videos, etc.) copied into the work profile should now show up much quicker in gallery apps.
- Added a fake NFC payment service to workaround a bug in Android that prevents payment apps inside the work profile from being used if none is present in the main profile.
- Fixed unintuitive colors of navigation icons under dark mode.

1.8
===

- Updated targetSDK to 33 (Android 13) with compatibility fixes.
- UI style revamp with Material You support on Android 12+.

1.7
===

- Revamped the initial setup process to include a full setup guide for better clarity and less confusion.
- Upgraded targetSDK to 31 (Android 12) with compatibility fixes.
- Upgraded dependencies.
- Translation updates thanks to our wonderful community.

1.6
===

- Start of in-repo changelogs
- Add support for Android 11 (c147377, 3852bd, and more) (__Note__: For now, File Shuttle is not available in the version on Google Play due to policy reasons, as they will not be allowing apps with All Files permission before 2021.)
- Shelter can no longer be installed to external storage (removable SD cards) (9a6777 by Camilio Alejo)
- Allow more browsable intents to be passed across work / main profile boundary (43444b by Camilio Alejo)
- A new shortcut to Documents UI is available in the three-dot menu of Shelter, because on Pixels the Google Files app may not be able to open File Shuttle correctly (a121ee)
- You can now choose to block or allow cross-profile contact access via a settings option (749ad1)
- Thanks to translators participating in our Weblate instance (https://weblate.typeblog.net), Shelter is now available in more languages. You can now contribute translations easier than ever by using the Weblate interface.
