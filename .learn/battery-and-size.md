# Battery and size

## Why it is light

- **Scoped events.** The service asks only for events from apps with something switched on, the home screen
  apps, supported browsers if a website is blocked, and itself
  ([EventScope.kt](../app/src/main/java/io/github/shanki200801/uncooked/service/EventScope.kt)). With nothing switched on, only itself. While a cover or panel
  is up it listens to all apps, and narrows again afterwards.
- **Coalescing** (merging many events into one check). Content changes and scrolls lead to at most one check
  per 150 ms, and looks are 300 ms apart while there is nothing to act on. The service also sets Android's notification
  timeout to 100 ms.
- **Node budget.** Reading a node is a call into the other app. Direct id lookups come first; a tree walk stops
  at 400 nodes and skips branches that are hidden or too small.
- **No polling.** Nothing runs on a timer while you are not doing anything in a guarded app.
- **Small APK.** No libraries besides the Kotlin standard library.

## The accessibility cache

Android keeps a copy of the screen's nodes inside the service. Once the service has read a screen, Android
goes on sending it the events that keep that copy right, including from apps outside its list. These do not
reach the app's code but can still wake the process. For apps outside the list the copy can also be out of
date; see [quirks.md](quirks.md).

## Release APK

About 0.1 MB.

## Measured on a phone

A mid-range phone with Android 17, the release build plus the test hook (`releaseTest`).

| What | Result |
| --- | --- |
| Idle | 0 CPU ticks in 20 s |
| Swiping Instagram's Home feed non-stop (74 swipes a minute), default options, no suggested Reel on screen | 3.2 to 3.4 % of one core |
| Memory (PSS) after scrolling | 28 to 46 MB, depending on the run |

The project's own target for scrolling is 3 % of one core. **It is not quite met with the default options**, and
a suggested Reel on screen costs more: following it takes extra work, and that has not been measured on the phone.
**A full day of battery use has not been measured.**

## Measured on an emulator

**Emulator**, Android 16 (API 36) x86_64, 2026-12-30, `releaseTest`, stand-in apps, before the app's own
screens were added. CPU is the whole app process over 60 s; 100 ticks are one second of one core. The emulator
was not otherwise idle. Do not carry these CPU figures over to a phone.

| What | Result | Target |
| --- | --- | --- |
| Idle on the launcher | 0 ticks | at most 2 |
| Scrolling an unguarded app | 3 ticks just after switching on (0 and 1 in other runs), 0 after a guarded app | at most 2 |
| Guarded feed, default options, Reel covered | 8.4 % of one core | at most 3 % (missed) |
| Same feed, no suggested Reel in view | 2.7 % | at most 3 % |
| Same feed, short-video blocking only | 1.9 % | at most 3 % |
| Same feed, whole feed covered | 4.2 % | at most 3 % (missed) |
| Memory (PSS), no screen of the app open | 5.7 MB idle, 15.1 MB after scrolling | under 45 MB |

## Nodes fetched by one check

On screens recorded on the phone (limit 400). For Instagram, see the lookups per look in
[how-it-works.md](how-it-works.md).

| Screen | Nodes |
| --- | --- |
| Facebook Reels tab | 10 |
| Facebook Home | 66 to 75 |
| YouTube Shorts (found by id) | 0 |

## Not measured

- A full day of battery use.
- CPU on a phone in apps other than Instagram, or with a suggested Reel covered while scrolling.
- CPU with Anti-Scroll, website blocking or a feed cover on a phone.

## How to measure

[measure.sh](../scripts/measure.sh) checks size, permissions, CPU and memory on the emulator. By hand: get the
process id with `adb shell pidof io.github.shanki200801.uncooked`, then read user plus system time (fields 14
and 15 of `/proc/PID/stat`) before and after a fixed time.
