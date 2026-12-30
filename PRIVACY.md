# Privacy

Uncooked sends nothing anywhere. It does not request the internet permission, so Android does not let it open
network connections, and it has no accounts, ads or analytics.

## What the accessibility service sees

An accessibility service can read what is on screen. Uncooked limits what it asks Android for:

- Normally it asks for events only from the apps that have something switched on, from your home screen apps,
  from the supported browsers if a website block is on, and from itself.
- While one of its covers or panels is up (or hidden behind the notification shade), it asks for events from
  all apps, so that it can take it down when you leave.
- Android may also deliver some events from other apps to keep the service's copy of the screen up to date.
  Uncooked does not act on them.
- It reads which app each window on screen belongs to, and which keyboard is your default, to tell whether you
  have left an app.
- In a watched app it looks at view ids, class names, positions, state and labels to recognise the screens to
  block. In a watched browser it reads the address bar and compares it with the blocked sites.

What it reads this way is used on the spot. It is not stored and not written to logs.

## What is stored

Only on your device, in the app's private storage:

- your settings: the apps you chose (their package names) and their options, breaks, your pop-up message, and,
  if you set a password, a salted PBKDF2 hash of it, not the password itself;
- counters for each day: blocks per app, opens resisted, scroll alerts, and whether you paused, for about the
  last 60 days, and the date counting started;
- the state of the current pause.

Cloud backup is switched off for the app. A phone-to-phone transfer on Android 12 and later may still copy the
data. Clearing the app's storage or uninstalling it removes everything.

## Other access

- **Installed apps:** the app can list apps that have a launcher icon, and home screen apps, so that you can
  choose apps and so that it can tell when you go home. It asks which app is your default phone app, so that it
  is never offered for blocking.
- **Usage access** (optional): if you allow it, the stats screen shows how long you used the guarded apps,
  from Android's own usage records. Those records
  cover every app; Uncooked reads them when it shows the figures and keeps none of it.

## Test builds

The `debug` and `releaseTest` builds, which you only get by building them yourself, include a receiver that
lets `adb shell` change the settings, read the counters and write out the structure of the screen in front (view
ids, classes, positions and a fixed list of interface words, no other text) for writing rules. The release
build does not have it.

## The website

The app has no analytics. Its website, https://shanki200801.github.io/uncooked/, counts visits and clicks with
[tally](https://github.com/Shanki200801/tally), which the author hosts. It uses no cookies and does not store your
IP address.
