# How it works

## Layout of the code

| Folder | Holds | Uses Android? |
| --- | --- | --- |
| [core/](../app/src/main/java/io/github/shanki200801/uncooked/core) | settings model, policies, stats, URL matching | no |
| [core/rules/](../app/src/main/java/io/github/shanki200801/uncooked/core/rules) | one rule per app | no |
| [service/](../app/src/main/java/io/github/shanki200801/uncooked/service) | events, presence, windows we draw, actions | yes (the decision files do not) |
| [data/](../app/src/main/java/io/github/shanki200801/uncooked/data) | storage | yes |
| [ui/](../app/src/main/java/io/github/shanki200801/uncooked/ui) | the app's own screens | yes |

Rules see the screen only through the `Screen` and `UiNode` interfaces in
[UiNode.kt](../app/src/main/java/io/github/shanki200801/uncooked/core/UiNode.kt). The real one is [NodeScreen.kt](../app/src/main/java/io/github/shanki200801/uncooked/service/NodeScreen.kt); tests use a fake.
So rules run in plain unit tests.

## What a rule measures against

A rule sees one window: the guarded app's. Every percentage in a rule is of that window, not of the display. A
window that reaches every system bar counts as the whole display
([ScreenArea.kt](../app/src/main/java/io/github/shanki200801/uncooked/service/ScreenArea.kt)). Beside another app
or floating, the window is judged only if it has a title. That is how most dialogs are told apart from the app:
they have none, and are not judged. A titled `AlertDialog` does set a window title from Android 12, and is judged. See [screen-sizes.md](screen-sizes.md).

## The life of an event

1. **Android delivers it** to [GuardService](../app/src/main/java/io/github/shanki200801/uncooked/service/GuardService.kt): a window change, a content change
   or a scroll. Which apps and types are delivered is decided by [EventScope](../app/src/main/java/io/github/shanki200801/uncooked/service/EventScope.kt).
2. **Under a full-screen panel** the event is only used to tell whether you left.
3. **Scrolls** from the app in front are counted for Anti-Scroll.
4. **Timing.** A window change is checked at once. Other events are merged into one check 150 ms later.
   While there is nothing to act on and nothing of Uncooked's is up, checks are 300 ms apart.
5. **Who is in front?** [Presence.kt](../app/src/main/java/io/github/shanki200801/uncooked/service/Presence.kt) reads the active window. It answers: an app,
   the notification shade or Recents, unchanged (keyboard, status bar), or unknown (then nothing is done).
6. **Decide.** [Enforcer.evaluate](../app/src/main/java/io/github/shanki200801/uncooked/service/Enforcer.kt), in this order: waiting after our own action?
   Then pause or break (take everything down), full block, Mindful Open, the website check for browsers,
   and last the app's rule.
7. **Act** on the verdict.

The screen being off stops everything: the app is treated as left.

## Verdicts

Defined in [Verdict.kt](../app/src/main/java/io/github/shanki200801/uncooked/core/Verdict.kt).

| Verdict | Meaning | Used for |
| --- | --- | --- |
| `None` | nothing to block; a cover comes down | |
| `Back` | leave the screen | short videos, Stories, comments |
| `Cover` | draw an opaque box saying "Feed hidden" | feeds, Home Reels, Explore, TikTok's player |
| `Tap` | tap a node of the app | open DMs instead of the feed; Facebook's Home tab |

## Rules per app

| App | How the screen is recognised | Verdict |
| --- | --- | --- |
| [Instagram](../app/src/main/java/io/github/shanki200801/uncooked/core/rules/InstagramRule.kt) | view ids, in a fixed order: Stories, comments, Reel viewer, then Explore and Home | Back, Cover or Tap |
| [YouTube](../app/src/main/java/io/github/shanki200801/uncooked/core/rules/YouTubeRule.kt) | Shorts player ids, large enough | Back |
| [Facebook](../app/src/main/java/io/github/shanki200801/uncooked/core/rules/FacebookRule.kt) | English labels, or a full-screen video pager (it has no view ids) | Back, or Tap Home on the Reels tab |
| [Snapchat](../app/src/main/java/io/github/shanki200801/uncooked/core/rules/SnapchatRule.kt) | the `spotlight_container` id | Back |
| [TikTok](../app/src/main/java/io/github/shanki200801/uncooked/core/rules/TikTokRule.kt) | the `player_view` id, large enough | Cover |
| [Reddit](../app/src/main/java/io/github/shanki200801/uncooked/core/rules/RedditRule.kt) | the shape of a full-screen video pager | Back (experimental) |

A **video pager** is a large scrolling list that holds a large page with a large video surface. See
`isVideoPager` in [Rules.kt](../app/src/main/java/io/github/shanki200801/uncooked/core/rules/Rules.kt).

Where no id can be looked up directly, a rule walks the tree. One walker fetches at most 400 nodes. If it
runs out, "not found" proves nothing, and most callers then do nothing.

## Instagram lookups per look

One **look** is one check of the screen. Each id lookup in it is a call into Instagram, several looks happen
each second while you scroll, and lookups are most of a look's time. So the Instagram rule asks only what can
change the answer:

- It first works out what the screen underneath asks for. It looks for a Story viewer or comment sheet only if
  their option is on, or if the screen underneath asks for something.
- With only "Hide Reels on Home" to do and no Reel in view, nothing else is asked.
- An id is looked up once per look (`LookScreen` in
  [UiNode.kt](../app/src/main/java/io/github/shanki200801/uncooked/core/UiNode.kt)). Nothing is carried to the
  next look.

| Recorded Home screen | Id lookups per look, at most |
| --- | --- |
| Default options, no Reel in view | 4 |
| Default options, Reel row in view | 13 |
| Short-video blocking only | 1 |
| Feed cover | 12 |

[LookupCostTest.kt](../app/src/test/java/io/github/shanki200801/uncooked/core/rules/LookupCostTest.kt) holds
these ceilings. A Reel on Home is found by id, and the rule climbs from it to its post.

## Actions

**Back.** At most one step per 700 ms. After three Backs that did not leave the blocked screen, the next step
is Home. The count starts again when the blocked screen is gone or after 30 s without a step
(`BackThrottle` in [Policies.kt](../app/src/main/java/io/github/shanki200801/uncooked/core/Policies.kt)). For a Reel reached while "Allow Reels sent in DMs"
is on, the verdict must still stand after 400 ms, because the marks of a DM Reel can vanish briefly
([Gates.kt](../app/src/main/java/io/github/shanki200801/uncooked/service/Gates.kt)).

**Tap.** The node, or a clickable parent up to four levels up. At most three taps, 700 ms apart. Facebook's
tap falls back to Back if it is refused or does not work.

**Cover, site panel, panel.** Three kinds of window, owned by [OverlayHost](../app/src/main/java/io/github/shanki200801/uncooked/service/OverlayHost.kt).
Only one is up at a time.

- A **cover** lies over part of an app and takes no focus. Over a Reel on Home it lets touches through, so a
  swipe that starts on it still scrolls the feed; a tap reaches the hidden post. Other covers stop touches.
- A **site panel** lies over a browser's page and leaves the address bar row usable.
- A **full-screen panel** (Mindful Open, Anti-Scroll, full block) fills the screen except the navigation bar
  and takes focus, so the Back key does what Leave does. Its content is in
  [Panels.kt](../app/src/main/java/io/github/shanki200801/uncooked/service/Panels.kt).

**Knowing you left.** A cover or panel must not stay over another app. While one is up, or hidden for the
notification shade, the service listens to all apps. Under a full-screen panel it compares the app windows
with a snapshot taken when the panel opened, so the other half of a split screen does not count as leaving.

## Policies

The logic is in [Policies.kt](../app/src/main/java/io/github/shanki200801/uncooked/core/Policies.kt).

- **Mindful Open** asks until you continue, and again after 5 minutes away.
- **Anti-Scroll** adds up gaps of up to 15 s between scroll events. A gap of 60 s or more resets the count.
  The panel shows when the total reaches your limit.
- **Breaks** are weekday and time ranges. During one, that app is not blocked at all. A range past midnight
  belongs to the day it starts on; equal start and end mean all day.
- **Pause** lifts everything until a time, a limited number of times per day.
- **Lock.** The password guards changes and pauses in the app's screens. It is stored as a salted PBKDF2 hash
  ([LockHash.kt](../app/src/main/java/io/github/shanki200801/uncooked/core/LockHash.kt)).

There is no polling. Pause and break ends are noticed at the next event. Short delayed messages are used only
for follow-ups: the DM grace period, retrying Back or a tap, looking again after you leave or rotate.

The Mindful Open and Anti-Scroll counts live in memory. A restart of the service resets them.

## Quick Settings tile

[BlockingTile.kt](../app/src/main/java/io/github/shanki200801/uncooked/service/BlockingTile.kt) runs only while Quick Settings is open. What a tap does is decided in
[Tile.kt](../app/src/main/java/io/github/shanki200801/uncooked/core/Tile.kt). Switching off uses `disableSelf()`; there is no opposite, so a tap while it is off
opens Accessibility settings. With a password set, the tap goes to the activity, which asks for it.

## Website blocking

[BrowserBar.kt](../app/src/main/java/io/github/shanki200801/uncooked/service/BrowserBar.kt) reads the address bar by its view id. Firefox and Fennec draw the
bar in a way that has to be walked to. [UrlMatcher.kt](../app/src/main/java/io/github/shanki200801/uncooked/core/UrlMatcher.kt) then decides:

- A focused bar never matches: you are typing.
- Text with spaces is a search, not an address.
- Only http and https, and only the real host (subdomains count).
- "Short videos only" matches fixed paths, for example `/shorts` on YouTube. On TikTok it matches all paths
  except `/messages`. Reddit has no such path.

If the bar cannot be read, the site panel is removed. That keeps the tab switcher and menus usable.

## Storage

[Store.kt](../app/src/main/java/io/github/shanki200801/uncooked/data/Store.kt) keeps three JSON strings in the app's private SharedPreferences: settings,
daily counters (about the last 60 days) and the pause state. Nothing read from other apps' screens is stored.
The manifest requests no internet permission and switches cloud backup off
([AndroidManifest.xml](../app/src/main/AndroidManifest.xml)).
