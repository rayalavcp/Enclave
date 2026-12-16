# Enclave

A minimal Android home-screen launcher (Kotlin + Jetpack Compose) with:

- **Home screen with only the apps you choose**; everything else is in **All apps** (swipe up, or tap "All apps")
- **All apps**: search, Personal / Work tabs, swipe between them
- **Quick launch bar**: up to 5 icons, at the bottom, under the clock, or hidden
- **Work profile**: swipe left for Work apps; fingerprint lock; pause / resume work apps
- **Samsung Secure Folder** shows as a normal app (real icon; can go on home)
- **Appearance**: Light / Dark / Follow phone; Slate, Sage, Lavender and Ember themes (each with light and dark versions); custom text and accent colours; five fonts; four text sizes
- **Layout**: app icons left, right or off; align left / centre / right; show or hide the clock
- **Icons**: built-in styles (Greyscale, Tinted, Soft), installed icon packs (Nova / ADW format), and a custom icon for any app from your photos
- **Calm wallpapers**: five scenes in light and dark versions, as a still picture or a **live wallpaper** with weather effects (rain, snow, fog, stars, fireflies) that follows light / dark mode
- **First-run setup**: make Enclave the default home app, pick a look, choose home apps and widgets
- **Clean home screen**: no buttons — long-press empty space for a menu (wallpaper, widgets, home screen, drive mode, phone settings, settings)
- **Settings** laid out like a phone's settings app: a short category list, each with its own page
- **Wallpaper drawn by Enclave**: calm scenes with moving weather, your own photo, or the phone's wallpaper; dim slider; optionally copy it to the lock screen
- **App list styles**: list, wheel (the middle app zooms in) or grid; icon size and spacing; press and haptic feedback; apps zoom open from their icon
- **App drawer**: list or grid, A–Z scrubber with magnifying letters, recent apps, hidden apps
- **Gestures**: swipe down (notifications / search), swipe right (an app you choose / drive mode), double-tap to lock (via a minimal accessibility service you turn on yourself)
- **Smart search**: best matches first, first-letter matching ("gm" → Google Maps), accents ignored, a built-in calculator, web and Play Store search, optional auto-open
- **App long-press**: the app's own shortcuts, rename, hide, custom icon, home / quick bar / drive mode
- **Screen time widget** (needs Usage access) and a work profile page that shows what Enclave detects
- **Privacy**: no backups or device transfer of Enclave's data; weather uses a rounded location; no analytics
- **Widgets**: minimal weather, next calendar event, countdown, world clock, battery, next alarm, flashlight and note — plus Android widgets from other apps
- **Weather**: pick a city or use approximate location; °C/°F; the wallpaper's "Match weather" effect follows it. Weather data by [Open-Meteo.com](https://open-meteo.com/) (free, no account)
- **Permissions**: internet (weather only); approximate location and calendar are optional and asked for only when you turn those features on
- **Drive mode**: big tiles and large text, screen stays on; open it from the car button, the Quick Settings tile, or by long-pressing the Enclave icon
- **Phone settings** one tap away (gear button), plus shortcuts to Wi-Fi, Bluetooth, Display and more in Enclave's settings
- Light and dark app icon

## Previews
`./gradlew -Ppreviews recordPaparazziPlayDebug` renders the screens with sample apps into `app/src/test/snapshots/images`.

## Build
Two versions (product flavors):
- `github`: the APK published on the `apk` branch; updates itself from GitHub. `./gradlew assembleGithubDebug`
- `play`: the Google Play version, updated by Play; no updater and no GitHub link. `./gradlew bundlePlayRelease`

See [play/README.md](play/README.md) for releasing on Google Play, and [PRIVACY.md](PRIVACY.md).

## Notes on work profile and Secure Folder
- Work apps come from `LauncherApps.getProfiles()`. Pausing uses `UserManager.requestQuietModeEnabled`,
  which Android allows only for the **default** launcher.
- To test a work profile without a company, use Google's "Test DPC" app to create one.
- **Samsung Secure Folder** runs as a separate Knox user. Samsung provides no public API for third-party
  launchers to list the apps inside it, so this launcher opens the Secure Folder app, which then asks for its own lock.
  Check the package name on a real device: `adb shell pm list packages | grep securefolder`.
