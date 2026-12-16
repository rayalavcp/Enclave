# Releasing Enclave on Google Play

## Build

The Google Play version is the `play` flavor. It has no self-updater, no GitHub link and no
"install apps" permission; Play updates it.

    ./gradlew bundlePlayRelease
    # → app/build/outputs/bundle/playRelease/app-play-release.aab

The bundle is signed with the **upload key**, read from `~/.gradle/gradle.properties`
(never commit these):

    ENCLAVE_UPLOAD_STORE_FILE=/path/to/enclave-upload.jks
    ENCLAVE_UPLOAD_STORE_PASSWORD=...
    ENCLAVE_UPLOAD_KEY_ALIAS=upload
    ENCLAVE_UPLOAD_KEY_PASSWORD=...

Use **Play App Signing** (the default for new apps): Google keeps the key that signs what users
install. If the upload key is lost, Google can reset it.

versionCode is the number of commits on the current branch, so every new release must come from
a newer commit.

## Before the first upload

1. Put a contact email in PRIVACY.md and play/listing.md (replace `[CONTACT EMAIL]`), commit and push,
   so the privacy policy URL works.
2. Create the app in Play Console: name, default language, app (not game), free.
3. Fill in the store listing from play/listing.md and the graphics in play/graphics.
4. App content: privacy policy, ads, data safety (play/data-safety.md), content rating,
   target audience, and the declarations below.
5. Personal developer accounts created after November 2023 must run a closed test with at least
   12 testers for 14 days before they can publish to production. Check the current rule in Play Console.

## Declarations

**Accessibility API.** Enclave declares an accessibility service (LockService) used only for
double-tap to lock (performGlobalAction LOCK_SCREEN). It is off until the user turns it on;
Enclave shows a disclosure and asks for agreement before opening Accessibility settings.
In the Permissions declaration, describe it as: "Double-tap the home screen to lock the phone.
The service requests no events and cannot read window content
(canRetrieveWindowContent=false); it only calls performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)."
Play asks for a short video showing the feature and the disclosure: record the phone showing
Settings → Gestures & feel → Double-tap → Lock screen → Allow in Accessibility → disclosure →
Agree → turning the service on → double-tapping the home screen.

**Usage access (PACKAGE_USAGE_STATS).** Optional; a disclosure is shown before opening the
setting. Used on the device only (recent apps, screen time).

## Screenshots and graphics

Re-create them after UI changes:

    ./gradlew -Ppreviews testPlayDebugUnitTest --tests "*StoreScreenshotTest*"
    scripts/store-screenshots.py      # → app/build/store-screenshots (1080 × 1920)
    ./gradlew -Ppreviews recordPaparazziPlayDebug --tests "*StoreGraphics*"
