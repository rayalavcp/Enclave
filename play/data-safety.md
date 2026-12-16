# Data safety form: suggested answers

Based on the code in this repository (Google Play version). Play's wording changes; check each
answer against the form when you fill it in.

## What leaves the phone

Only the weather requests to Open-Meteo (open-meteo.com), over HTTPS:
- the coordinates of the chosen city, or of the approximate location if allowed, rounded to two
  decimals (about 1 km);
- the city name typed into the search box, and the phone's language.

Nothing else is sent. There is no analytics, ads or crash-reporting library.

## Suggested answers

- **Does your app collect or share any of the required user data types?** Yes, because of the
  approximate location sent for weather.
- **Location → Approximate location:** collected; not shared (Open-Meteo provides the weather
  service the app uses); optional (users can pick a city instead); purpose: App functionality.
  If the form offers "processed ephemerally", that fits: Enclave keeps no copy anywhere but the phone.
- **Encrypted in transit:** Yes.
- **Deletion:** data is only on the device; clearing Enclave's storage or uninstalling deletes it.

## Not declared (stays on the device)

App list, calendar events, app usage, photos picked by the user, settings. Play counts data as
collected only when it is sent off the device.

## Other App content forms

- **Privacy policy:** https://github.com/rayalavcp/Enclave/blob/main/PRIVACY.md
- **Ads:** No ads.
- **App access:** All features are available without an account or login.
- **Target audience:** 18+ (or 13+); not designed for children.
- **Content rating questionnaire:** utility app, no user-generated content shared, no violence etc.
- **Government app / financial / health:** No.
- **Accessibility API declaration (required):** see play/README.md.
