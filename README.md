<p align="center"><img src="docs/screenshots/icon.png" width="128" alt="Uncooked icon: a broccoli shaped like a brain"></p>

# Uncooked

**Your brain is cooked. This helps.**

An Android app that blocks short videos and feeds, and leaves direct messages and search usable. Free and open
source, for Android 12 or later.

[Download the APK](https://github.com/Shanki200801/uncooked/releases/latest) · [How it works](.learn/README.md) · [Privacy](PRIVACY.md)

## What it blocks

| App | Blocked | Stays usable | Checked on a real phone |
| --- | --- | --- | --- |
| Instagram | Reels. Optional: Home feed, Explore grid, Stories, post comments | DMs, search, profiles, posting | Reels tab, feed cover, jump to DMs, Explore |
| YouTube | Shorts | videos, search, subscriptions | Shorts tab |
| Snapchat | Spotlight | chats, camera | Spotlight |
| Facebook | Reels (English only) | the rest of the app | Reels tab |
| TikTok | the video player (covered) | the rest of the app | no |
| Reddit | the video player (experimental) | posts, comments, search | no |
| Websites of these six | short videos only, or the whole site | other sites, the address bar | a blocked site in a Chromium browser |

The phone ran Android 17, with development builds. **Not** checked on a real phone:
Reels sent in DMs, Instagram comments and Stories, the cover over a Reel on Home, Reddit videos, TikTok, and
any Android version other than 17. When Uncooked does not recognise a screen it does nothing.

By default, short videos are blocked in all six apps. Instagram also hides Reels on Home and allows Reels sent
in DMs. Everything else is off.

For these six, and for any other app with a launcher icon (except home screens, Settings, the phone app and
Uncooked itself):

- **Mindful Open:** a countdown (3 to 60 s) before the app opens.
- **Anti-Scroll:** a break after 2, 5 or 10 minutes of scrolling, or your own limit up to 60.
- **Full block**, and **breaks** at chosen weekdays and times when nothing is blocked.

Also: a pause of 5, 15 or 30 minutes (3 a day unless you change it), a password lock, and stats, including
screen time if you allow it.

## Payment and bank apps

Some payment (UPI) and bank apps refuse to work, or show a warning, while an accessibility service from outside
the Play Store is on. Uncooked is one. It has to be **switched off** while you pay; pausing it is not enough.

- **The Uncooked tile.** In Uncooked, open **Settings > Quick Settings tile** and press **Add the tile**. One tap
  then switches Uncooked off. Android does not let an app switch its own accessibility service on, so a second tap
  opens Accessibility settings, where you switch it on again.
- **Android's own shortcut** works both ways. In **Settings > Accessibility > Uncooked**, turn on **Uncooked
  shortcut** and choose a way to use it, such as holding both volume keys. The names differ between phones.

If the payment app still complains, close it in Recents and open it again. **Blocking stays off until you switch
it on.**

The tile can also be set to pause blocking for 5, 15 or 30 minutes instead. If you set a password, the tile asks
for it. Android's own shortcut does not.

## Screenshots

From the test emulator.

| First start | Mindful Open and Anti-Scroll | Website and breaks |
| --- | --- | --- |
| <img src="docs/screenshots/onboarding-1.png" width="220" alt="First start: what Uncooked reads and how to switch it on"> | <img src="docs/screenshots/detail-instagram-2.png" width="220" alt="App options: Mindful Open and Anti-Scroll"> | <img src="docs/screenshots/detail-instagram-3.png" width="220" alt="App options: website blocking and breaks"> |

| Stats | Settings | The pause before opening |
| --- | --- | --- |
| <img src="docs/screenshots/stats-week-1.png" width="220" alt="Stats for 7 days"> | <img src="docs/screenshots/settings-1.png" width="220" alt="Settings"> | <img src="docs/screenshots/e2e/panel-mindful.png" width="220" alt="Mindful Open countdown"> |

## Install

**From a release:** download the APK from the [latest release](https://github.com/Shanki200801/uncooked/releases/latest) on your phone, open it, and allow
your browser to install apps when Android asks. Compare its SHA-256 with the one in the release notes.

**Google Play Protect may block the APK.** In some countries it
[blocks apps](https://developers.google.com/android/play-protect/warning-dev-guidance) that ask for accessibility
access when they are installed from a browser, chat app or file manager. Uncooked needs that access to see what is
on screen. You do not have to turn Play Protect off: you can wait for a version it accepts, or read the code and
build it yourself.

**From source:** JDK 17 and the Android SDK with platform 36 and build tools 36.0.0.

```bash
export ANDROID_HOME=/path/to/Android/Sdk
./gradlew :app:assembleRelease
```

Android installs only signed APKs. To sign with your own key, create `~/.config/uncooked/signing.properties`:

| Key | Value |
| --- | --- |
| `storeFile` | absolute path to your keystore |
| `storePassword` | its password |
| `keyAlias` | the key's name in it |
| `keyPassword` | the key's password |

The result is `app/build/outputs/apk/release/app-release.apk` (signature scheme v3). Without the file
it is `app-release-unsigned.apk`. For a quick try without a key, `./gradlew :app:assembleDebug` builds a debug
APK; it contains test hooks for `adb shell`, so do not share it.

## Set up

1. **Settings > Accessibility > Uncooked**, and switch it on.
2. Android 13 and later shows an app installed from a file as **restricted**. Try step 1 once, then open
   **Settings > Apps > Uncooked**, open the three-dot menu, choose **Allow restricted settings**, and do step 1
   again. The wording differs between phones.
3. Optional, for screen time: **Settings > Apps > Special app access > Usage access > Uncooked**.

## Permissions

| Permission | Why |
| --- | --- |
| Accessibility service | to see which app is in front, recognise the screens to block, and press Back or Home, tap the Home or DMs tab, or draw a cover or panel |
| Usage access (optional) | screen time only |

No internet, no "draw over other apps", no list of all packages.

## Privacy

Uncooked has no internet permission, so nothing leaves your phone. What it reads on screen is used on the spot
and not stored; see [PRIVACY.md](PRIVACY.md).

## Size and battery

The release APK is about 0.1 MB.

On a mid-range phone with Android 17 (release build plus the test hook):

| What | Measured |
| --- | --- |
| Idle | 0 CPU ticks in 20 s |
| Swiping Instagram's Home feed non-stop (74 swipes a minute), default options, no suggested Reel on screen | 3.2 to 3.4 % of one core |
| Memory (PSS) after scrolling | 28 to 46 MB, depending on the run |

The project's own target for scrolling is 3 % of one core. **It is not quite met with the default options**, and
a suggested Reel on screen costs more: following it takes extra work, and that has not been measured on the phone.
**A full day of battery use has not been measured.** Emulator figures are in
[battery-and-size.md](.learn/battery-and-size.md).

## Known limits

- An app update can change its layout and break a rule until Uncooked is updated.
- "Hide Reels on Home" looks for the kinds of suggested Reel it knows. A new kind is not covered until added.
  The cover lets touches through so that the feed can scroll, so a tap on it reaches the hidden post.
- Reddit detection is experimental: its video player has no stable view ids.
- The Facebook rule reads English labels. With Facebook in another language, Reels may not be blocked.
- In split screen or a floating window, some videos are missed. See [screen-sizes.md](.learn/screen-sizes.md).
- Websites are blocked in Chrome, Brave, Vivaldi, Edge, Vanadium, Cromite, Opera, Firefox, Fennec and Firefox
  Focus, by reading the address bar. When the browser hides the bar, a blocked page is noticed late. Browsers
  built into other apps are not covered.
- Reddit has no separate address for short videos, so "short videos only" does nothing on its website.
- A full-screen panel hides an incoming-call banner until you press Leave.
- A cover or panel never lies over the navigation bar, so you can always leave.
- It does not stop you from switching it off or uninstalling it.
- A forgotten password cannot be recovered.
- Uncooked's own screens are in English only.

## Testing

```bash
./gradlew :app:testDebugUnitTest          # unit tests of the rules
scripts/e2e.sh                            # end-to-end tests on an emulator, with stand-in apps
E2E_BUILD=releaseTest scripts/e2e.sh      # the same on the shrunk build
scripts/measure.sh                        # size and CPU budgets on the emulator
UNCOOKED_SLOT=2 scripts/e2e.sh            # a second emulator, so two runs can go at once
```

The scripts run their own adb server and only their own emulator (see `scripts/guard.sh`). The stand-in apps
in `fixture/` use the package names of the real apps, so never install them on a phone.

## Credits and licence

The detection rules build on knowledge from [Curbox](https://github.com/curbox-app/curbox-android),
[Scrolless](https://github.com/duartebarbosadev/Scrolless) and
[AwayDoomscrollin'](https://github.com/ResolveCommunity/AwayDoomscrollin). See [NOTICE.md](NOTICE.md).

Licensed under GPL-3.0-only. See [LICENSE](LICENSE).
