# Enclave privacy policy

Effective 16 December 2026.

Enclave is a home screen (launcher) app for Android. It has no account, no ads, no analytics and
no crash-reporting service. Enclave's developer receives no data about you.

## What stays on your phone

Enclave keeps everything below in its own private storage on your phone. Android backup is
turned off for Enclave, so none of it is copied to a cloud backup. Uninstalling Enclave, or
clearing its storage, deletes all of it.

- **Your apps.** Enclave reads the list of installed apps (including work-profile apps) to show
  them, and remembers your choices: home-screen apps, quick bar, hidden apps, new names, custom
  icons and recently opened apps.
- **Your settings.** Theme, wallpaper, widgets, gestures and the other options you choose.
- **Photos you pick.** A photo you choose as wallpaper or as an app icon is copied, scaled down,
  into Enclave's storage. Enclave uses Android's photo picker and has no access to your other photos.
- **Calendar (optional).** If you turn on the "next calendar event" widget and allow calendar
  access, Enclave reads your upcoming events on the phone to show the next one. Events are not
  stored or sent anywhere.
- **Usage access (optional).** If you allow usage access, Enclave reads which apps you used
  recently and for how long, to show recent apps and today's screen time. This stays on the phone.
- **Fingerprint.** The Work tab uses Android's own fingerprint prompt. Enclave only learns whether
  the check succeeded; it never receives fingerprint data.
- **Accessibility (optional).** If you turn on "double-tap to lock", Enclave uses Android's
  Accessibility service for one action only: turning the screen off. It does not read your
  screen, see what you type, or collect any data.

## What is sent over the internet

Only for the weather widget and the "match weather" wallpaper effect, Enclave contacts
Open-Meteo (open-meteo.com), a free weather service:

- **City search:** the text you type to find a city, and your phone's language.
- **Weather:** the latitude and longitude of your chosen city, or, if you allow approximate
  location, of your approximate position, rounded to two decimal places (about 1 km).

As with any internet request, Open-Meteo also sees your IP address. Their privacy policy:
https://open-meteo.com/en/terms. Enclave sends nothing else, and nothing at all if you don't use
weather.

Web and app-store searches from the app drawer open your browser or app store with what you
typed; Enclave itself sends nothing.

The version of Enclave published on GitHub (not the Google Play version) also checks
raw.githubusercontent.com for updates. That request contains no personal data.

## Permissions

| Permission | Why |
|---|---|
| Internet | Weather (see above) |
| Approximate location (optional) | Weather for where you are |
| Calendar (optional) | Next-event widget |
| Usage access (optional) | Recent apps and screen time |
| Accessibility (optional) | Double-tap to lock |
| Fingerprint | Unlock the Work tab |
| Set wallpaper | "Set as phone and lock screen wallpaper" |
| Expand status bar | Swipe down to open notifications |

## Children

Enclave is not directed at children and collects no personal data from anyone.

## Changes

Changes to this policy will be published at this address with a new effective date.

## Contact

[CONTACT EMAIL]
