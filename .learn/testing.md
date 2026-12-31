# Testing

You need JDK 17 and the Android SDK with platform 36 and build tools 36.0.0.

## Unit tests

```bash
./gradlew :app:testDebugUnitTest
```

They cover the policies, settings and stats formats, URL matching, every rule (on fake screens and on
[recorded screens](../app/src/test/resources/outlines)) and the decision helpers of the service. They do not
cover the Android wiring: `Enforcer`, `GuardService`, `OverlayHost`, `Panels`, `NodeScreen` and the app's
screens. The emulator
tests do.

## Emulator tests

```bash
scripts/e2e.sh              # all groups
scripts/e2e.sh leave dms    # some
scripts/emu.sh stop
E2E_BUILD=releaseTest scripts/e2e.sh   # on the shrunk build
UNCOOKED_SLOT=2 scripts/e2e.sh split   # on a second emulator
```

[e2e.sh](../scripts/e2e.sh) builds the debug app and the stand-ins, starts a headless emulator and leaves it
running. The scripts are written for Linux and also need `jq`, and Python with Pillow. The emulator image is
`system-images;android-36;default;x86_64`. A full run on one
emulator takes about 20 minutes.

`releaseTest` is the release build plus the test receiver, signed with the debug key. Do not give it to others.

| Group | Checks |
| --- | --- |
| `leave` | short videos and Stories are left; DMs and normal screens are not touched |
| `covers` | feed and Explore covers: place, and removal when you leave |
| `dms` | jump to DMs |
| `panels` | Mindful Open, full block, leaving from under them, large font |
| `scroll` | Anti-Scroll |
| `browser` | website panel |
| `lift` | pause, breaks, settings changes |
| `navigation` | gestures and buttons in three rotations |
| `split` | split screen and freeform |
| `service` | service killed, switched off and on; what it listens to when idle |
| `screens` | the app's own screens: onboarding, app options, adding apps, pause, password, settings, stats |
| `tile` | the Quick Settings tile: off, pause, password |

`E2E_CLEAN=1` uninstalls first. Screenshots go to `build/screenshots/e2e`; set `E2E_SHOTS` to change that.
Pictures of the app's own screens go to `build/screenshots/app`; set `APP_SHOTS_DIR` to change that.

[test-lib.sh](../scripts/test-lib.sh) tests the check helpers themselves, without an emulator.

### Stand-in apps

[fixture/](../fixture/README.md) builds small fake apps with the package names and view ids of the real ones,
and a fake Chrome. They prove our handling of the structure we assume, not that the real apps have it.
**Never install them on a phone.**

### How the tests talk to the app

The `debug` and `releaseTest` builds have a receiver that sets settings and returns counters and the state of our windows. Only
`adb shell` may use it. The release build does not contain it.

## The guard that keeps scripts off real phones

[guard.sh](../scripts/guard.sh) is loaded by every device script. It:

- uses its own adb server, not the default one, with network discovery off;
- has two fixed slots: `UNCOOKED_SLOT=1` (default; `emulator-5580`, adb server 5038) and `2` (`emulator-5582`,
  adb server 5039), so two checkouts can test at once;
- refuses another `ANDROID_SERIAL`;
- checks that the device reports itself as an emulator before anything installs or sends input.

[emu.sh](../scripts/emu.sh) stops only the emulator and adb server it started. Send every adb call in a new
script through `adbx`, and call `require_emulator` first.

## On a real phone

No script does this. Test by hand, following the safety rules in
[fixing-a-broken-rule.md](fixing-a-broken-rule.md). Do not use `uiautomator` while testing: it suspends
accessibility services.
