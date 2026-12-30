# Uncooked: design

Status: approved in conversation on 2026-12-29. Name: Uncooked. Tagline: "Your brain is cooked. This helps."

## Intent

An open-source Android app that removes the addictive parts of social apps (short videos, feeds, Stories) and keeps the useful parts (DMs, search, chosen videos). It offers everything ScrollGuard sells as Pro, for free, with very low battery use and a very small APK. Public release comes later.

## Goals

- Short-video blocking in Instagram, YouTube, Reddit, TikTok, Facebook and Snapchat.
- Instagram: hide Reels on Home, block main feed (cover it, or jump to DMs), hide Explore (search still works), block Stories, block post comments, allow Reels sent in DMs.
- Any guarded app: Mindful Open, Anti-Scroll, scheduled breaks, optional full block. Any installed launchable app can be added for these.
- Websites of the six apps blocked in supported browsers.
- Password lock on settings, limited pauses.
- Stats: blocked count today and 7 days, opens resisted, scroll alerts, no-pause streak, screen time per guarded app.
- Release APK under 1 MB. No CPU use while no guarded app is open.

## Non-goals

iOS, accounts, sync, network features, VPN filtering, uninstall prevention, modified or Lite versions of the apps, unsupported browsers.

## Anti-goals

- DMs, search or posting broken by a block. When a screen is not recognised with confidence, do nothing.
- A cover left on screen after the user leaves the app.
- Back pressed in a loop.

## Constraints

- Kotlin, native Android views, no AndroidX, no Compose, no runtime libraries besides the Kotlin standard library.
- minSdk 31 (Android 12), compileSdk and targetSdk 36. Not lower: up to Android 11, `setServiceInfo` with `packageNames = null` does not clear the package set, so the event scope cannot widen again and a cover could stay over another app.
- Permissions: accessibility service binding and PACKAGE_USAGE_STATS (optional, for screen time only). No INTERNET, SYSTEM_ALERT_WINDOW, QUERY_ALL_PACKAGES, foreground service or battery exemption.
- Nothing seen on screen is stored or logged in release builds. Only counters are kept.
- GPL-3.0-only. Detection knowledge adapted from Curbox, Scrolless and AwayDoomscrollin' is credited in NOTICE.md and at the rule. No ScrollGuard name, artwork, text or code.
- All building, emulation and testing happens on the build machine.

## Approaches considered

1. **Fork Curbox.** Most features exist, but it is about 75,000 lines, listens to all apps' events and runs a permanent foreground service. Conflicts with the battery and size goals.
2. **DNS or VPN blocking.** Covers websites everywhere, but cannot tell Reels from DMs inside an app, and a VPN costs battery.
3. **New small accessibility app, borrowing proven detection rules.** Chosen. Trade-off: rules break when an app changes its layout and need an app update.

## How it works

- **Scoped events.** The service asks Android only for events from enabled guarded apps, every installed launcher (a phone can use one for Home and another for Recents), and supported browsers if a website block is on. With nothing enabled it asks for its own package only.
- **Cover mode.** While a cover is on screen, the service also listens for window changes from all apps so the cover is removed on leaving. It returns to scoped events when the cover goes.
- **Cheap checks.** Direct view-id lookups first. Tree walks only where no id exists, limited to 400 nodes. Content-change events are coalesced to one check per 150 ms; window changes are checked at once.
- **No polling.** Breaks, pauses and day changes are computed from the clock when an event arrives. A timer exists only while an Uncooked screen is showing or a coalesced check is pending.
- **Actions.** Back (short videos, Stories, comments), cover (feeds), tap (open DMs), or a panel (full-screen for Mindful Open, Anti-Scroll and full block; over the page only for websites). Back is limited to one per 700 ms; after three in a row that did not leave the blocked screen, go Home. A gap of 30 s or leaving the screen starts the count again.

## Behaviour

- **Defaults:** all installed supported apps have short-video blocking on. Instagram also has Hide Reels on Home and Allow Reels in DMs on. Everything else is off.
- **DM Reels:** the Reel that was sent plays. Swiping to an unsent one is blocked.
- **Mindful Open:** panel with countdown (3 to 60 s, default 10), then Continue or Leave. No repeat within 5 minutes of leaving the app. Leave counts as "open resisted".
- **Anti-Scroll:** Gentle 10 min, Balanced 5 min, Strict 2 min, or custom 1 to 60 min of scrolling. Gaps up to 15 s between scrolls count as scrolling; a gap of 60 s or more resets. The panel shows the user's message, Leave now, and Keep going after a timeout (5 to 300 s, default 60).
- **Breaks:** per app, any number of weekday plus start/end ranges, including past midnight, during which that app is not blocked.
- **Pause:** all blocking off for 5, 15 or 30 minutes, at most N per day (0 to 10, default 3). A pause resets the no-pause streak.
- **Website block:** Off, Short videos only, or Whole site. The panel covers the page but not the address bar row, so the user can switch tabs or type another address. Leave goes Back, or Home if still there.
- **Lock:** with a password set, any settings change or pause needs it, once per visit to the app. No recovery; this is stated when setting it.
- **Look:** dark, near-black surfaces, white accents, large rounded cards. Tabs: Apps, Stats, Settings.

## Known risks

- No public view ids for Reddit's video player. It uses a structural rule and is labelled experimental until checked on a real phone.
- The emulator cannot run the real apps. Fixture apps with the same package names and view ids test the full path there. Real apps need a test phone.
- Sideloaded accessibility apps need "Allow restricted settings" on Android 13 and later.

## Left to the builder

Spacing, icon drawing, wording not given here, internal helper structure.
