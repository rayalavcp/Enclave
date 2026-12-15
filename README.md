# Enclave

A minimal Android home-screen launcher (Kotlin + Jetpack Compose) with:

- A text-only app list with search (press Enter to open the first match)
- **Quick launch bar**: long-press any app → "Add to quick bar" (up to 5 icons above the search box)
- **Swipe** left for Work apps (asks for the fingerprint), right for Personal
- **Widgets**: built-in one-line widgets (battery, next alarm, a short note) and standard Android widgets from other apps
- **Themes**: Moon, Sage, Lavender, Ember (light text) and Paper (dark text)
- **Calm wallpapers** drawn by the app (Night sea, Forest, Dusk, Mist, Ember, Sand, Morning); setting one also picks a matching theme
- Settings: tap **⋯** next to the clock, or long-press the clock
- **Work profile** support: separate Personal / Work tabs and a switch that pauses or resumes work apps
- **Fingerprint lock on the Work tab**: on Android 11+ the device PIN/pattern works as a fallback, and the tab locks again after the launcher has been in the background for 30 seconds
- A **Samsung Secure Folder** shortcut on Galaxy devices that have it

## Requirements
- Android Studio (recent stable), JDK 17
- Device or emulator on Android 10 (API 29) or newer

## Previews
`./gradlew recordPaparazziDebug` renders the screens with sample apps into `app/src/test/snapshots/images`.

## Build
Open the folder in Android Studio, or run `./gradlew assembleDebug`.
Install it, then choose it as the default Home app in Settings.

## Notes on work profile and Secure Folder
- Work apps come from `LauncherApps.getProfiles()`. Pausing uses `UserManager.requestQuietModeEnabled`,
  which Android allows only for the **default** launcher.
- To test a work profile without a company, use Google's "Test DPC" app to create one.
- **Samsung Secure Folder** runs as a separate Knox user. Samsung provides no public API for third-party
  launchers to list the apps inside it, so this launcher opens the Secure Folder app, which then asks for its own lock.
  Check the package name on a real device: `adb shell pm list packages | grep securefolder`.
