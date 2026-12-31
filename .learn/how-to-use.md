# How to use

## Install

Download the APK from the [latest release](https://github.com/Shanki200801/uncooked/releases/latest) and open it, or build it (see
[testing.md](testing.md) for the tools needed). Android will ask you to allow installs from the app you opened
it with. Uncooked needs Android 12 or later.

## Turn it on

The first screen explains what is read and stored, and has the buttons you need.

1. Press **Open accessibility settings**, choose Uncooked and switch it on.
2. **Switch greyed out?** Android 13 and later restrict apps installed outside an app store. Try to switch
   Uncooked on once, so that Android shows the warning. Then press **Open App info**, tap the ⋮ menu, choose
   **Allow restricted settings** and switch it on again. The wording differs between phones.
3. Come back to the app. It should say **Blocking is on**.

Screen time is optional: on the **Stats** tab press **Grant access** and allow usage access.

## What is on by default

"Block short videos" for all six supported apps. Instagram also has "Allow Reels sent in DMs" and "Hide Reels
on Home". Everything else is off.

## Apps tab

The status card, **Pause blocking**, and **Guarded apps**: the supported apps on your phone, then the apps you
added. Tap an app for its options.

**Add app** lists every app with a launcher icon that is not listed yet. Left out: Uncooked, home screens,
Settings and the default phone app, so that you cannot lock yourself out of the phone or of emergency calls. An
added app starts with everything off. It offers Mindful Open, Anti-Scroll, Breaks and Full block, and
**Remove app** takes it off the list.

| Option | What it does |
| --- | --- |
| **Block short videos** | Leaves Reels, Shorts or Spotlight (TikTok's player is covered; Reddit's is experimental) |
| **Allow Reels sent in DMs** | A Reel someone sent you plays; swiping on to others is blocked. Shown while **Block short videos** is on |
| **Hide Reels on Home** | Covers Reels in the Instagram Home feed |
| **Block Stories** | Leaves the Story viewer |
| **Block post comments** | Leaves the comment sheet |
| **Hide Explore (search still works)** | Covers the Explore grid until you use the search field |
| **Main feed** | **Show the feed**, **Cover the feed**, or **Jump to DMs** |
| **Mindful Open**: Ask before opening | A countdown, then Continue or Leave. No repeat within 5 minutes |
| **Anti-Scroll** | A break after scrolling: **Off**, **Gentle** (10 min), **Balanced** (5), **Strict** (2) or **Custom** (1 to 60) |
| **Website** | **Off**, **Short videos only** or **Whole site**, in supported browsers. Reddit has no "Short videos only" |
| **Breaks** | Days and times when this app and its website are not blocked |
| **Full block**: Block this app | A panel over the whole app |

Stories, comments, Explore, Home Reels and Main feed are Instagram only.

Supported browsers: Chrome, Brave, Vivaldi, Edge, Vanadium, Cromite, Opera, Firefox, Fennec, Firefox Focus.

## Pause

**Pause blocking** lifts everything for 5, 15 or 30 minutes. You get 3 a day unless you change it. A pause
resets the no-pause streak.

## Settings tab

- **Countdown before Continue** (Mindful Open, 3 to 60 s, default 10).
- **Wait before "Keep going"** (5 to 300 s, default 60) and **Break message**.
- **Pauses per day** (0 to 10).
- **Quick Settings tile**: what a tap on the tile does: **Switch Uncooked off** (the default, for payment apps) or
  **Pause blocking** for 5, 15 or 30 minutes. **Add the tile** puts it in Quick Settings (Android 13 and later; on
  Android 12, add it with the pencil there). While Uncooked is off, a tap opens Accessibility settings. When it is set to
  pause, a tap during a pause ends it. With a password set, the tile asks for it.
- **Password**: asked once per visit before changing a setting or pausing. There is no recovery. To reset it
  you must clear the app's data or reinstall, which also deletes settings and counts.

## Stats tab

**Today** or **7 days**: **Blocked**, **Opens resisted**, **Scroll alerts**, **No-pause streak** with the best
of the last 60 days, and **Screen time** of guarded apps if you granted access.

The no-pause streak counts calendar days since the last pause (or since the first use). Days on which Uncooked
was switched off count too, because it cannot tell them from days on which nothing needed blocking.

## Recipes

**Instagram for DMs only.** Open Instagram in the app. Keep **Block short videos** and **Allow Reels sent in
DMs** on. Set **Main feed** to **Jump to DMs**. Turn on **Block Stories**, **Block post comments** and **Hide
Explore** if you want. Set **Website** to **Whole site** to close the browser route too.

**Instagram with friends' posts but no traps.** **Main feed**: Show the feed. **Hide Reels on Home** and
**Hide Explore** on.

**No YouTube during work.** Turn on **Full block**, then add **Breaks** for the times you are allowed it. A
break also lifts short-video blocking.

**Harder to give in.** Set a password, set **Pauses per day** to 0, and use **Mindful Open**.

Uncooked does not stop you from switching it off or uninstalling it.

## Troubleshooting

| Problem | Try |
| --- | --- |
| "Switched on, but not running" | Wait a moment; if it stays, switch Uncooked off and on in Accessibility settings |
| Nothing is blocked | Check the status card (paused?), the app's **Breaks**, and that the option is on |
| A short video is not blocked | The app may have changed, or be in split screen. See [quirks.md](quirks.md) |
| Something useful got blocked | Switch that option off, or add a break, and report it |
| A website is not blocked | Check the browser is in the list and the address bar is visible |
| A payment or bank app complains about accessibility | Switch Uncooked off while you pay, with the tile or Android's shortcut. See [the README](../README.md#payment-and-bank-apps) |
| A panel will not go | Press Home. Uncooked never covers the navigation bar |

## Uninstall

Uninstall it like any app. Settings and counts are deleted with it. You may switch the service off first.
