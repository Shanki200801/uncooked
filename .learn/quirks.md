# Quirks and limits

Each entry: what you see, why, and what Uncooked does about it. Rules break when an app changes its layout;
see [fixing-a-broken-rule.md](fixing-a-broken-rule.md).

## Checked against the real apps

On one phone (see [screen-sizes.md](screen-sizes.md)), with Instagram 460: the Reels tab is left; the feed
cover leaves Stories and tabs free; the Explore cover; jumping to DMs; DMs, search and profile untouched.
YouTube 21.47: the Shorts tab is left. Facebook 591: Home scrolling is not blocked; reopening on Reels lands
on Home. Snapchat 14.29: Spotlight is left, camera and chat untouched. In a Chromium-based browser: the site
panel, with the address bar free.

**Not checked on a real app:** Reels sent in DMs, Instagram comments and Stories, the covered row of Reels on
Instagram Home (only checked on a recorded screen), Reddit's video player, TikTok, Chrome and Firefox, and any
Android version other than 17.

## Instagram

- **Instagram can open or restore on the Reels tab.** Back from there leaves the app, and the next start is on
  Reels again, so DMs could not be reached. While the Reels tab is the selected one, the Home tab is tapped
  instead, or the DMs tab if there is no Home tab. A Reel with the marks of a DM plays whatever tab is selected. A
  Reel viewer without a selected Reels tab (from a DM, a profile or Explore) is left with Back. There is no recording
  of the real app's DM Reel viewer, so which tabs it shows has not been checked.

- **A video posted as a normal post is not hidden.** Photo and video posts share the same view id, so there is
  no reliable way to tell them apart. Only rows and posts carrying a Reel id are covered.
- **A Reel with its comments open is not blocked** when comments are allowed. The comment sheet hides the ids
  that show whether the Reel came from a DM. Blocking resumes when the sheet closes.
- **The DM marks blink** while the keyboard moves or the Reel loads. The rule waits 400 ms before Back.
- **A sent Reel plays, the next one is blocked.** A Reel you swipe to is told apart by a "suggested" title.
  This has been tested only on stand-ins.
- **Some view ids contain account numbers.** The debug outline replaces long digit runs with `N`.
- **A covered Stories row** can happen on a layout where the row is not found: the feed is covered anyway.
- **Home Reels may be missed** on unusual layouts: the rule covers nothing rather than blank the whole feed.

## Facebook

- **No view ids.** Reels are known by labels and by shape.
- **Facebook can reopen on its Reels tab.** Back from there leaves Facebook, so you could never get past it.
  The rule taps the Home tab instead, found by its label, because tab order differs.
- **The labels are English** ("Reels,", "Home"). In another language the Reels tab may not be recognised.
- **Landscape videos** in the full-screen viewer may be under 75% of the window's height and be missed.

## Snapchat

- **View names are mostly obfuscated** (replaced by meaningless ones). A dumped tree of the Spotlight screen
  shows no `spotlight_container`, yet looking it up by id works on the tested version. Do not conclude a rule
  is dead from an outline alone.

## TikTok and Reddit

- TikTok's player is covered, not left. Not tried on the real app.
- Reddit's video player has no stable ids. The rule goes by shape and is experimental.

## Split screen and floating windows

- **Most dialogs are not judged.** A window without a title, in part of the display, is taken for a dialog. An
  app whose own window has no title would not be judged there either. A dialog that has a title is judged, and a
  titled `AlertDialog` sets one from Android 12.
- **Reddit's and Facebook's video pager** is recognised in a part window only if the window is at least 1.7
  times as high as wide. In a top or bottom half it is not, because a square or tall feed video would match.
- **Titles were only seen on the stand-in apps**, not checked with the real ones.

## Browsers

- A hidden address bar (scrolled away, full screen) means a blocked page is noticed late.
- While you type in the bar, the page under it is visible.
- Moving from one blocked site straight to another is counted once.
- Browsers built into other apps are not covered.

## Android

- **Android 12 is the oldest supported.** Up to Android 11, `setServiceInfo` with `packageNames = null` does not
  clear the package set, so the service cannot widen what it hears again, and a cover could stay over another app.

- **"Restricted settings".** On Android 13 and later, an app installed from a file cannot be switched on as an
  accessibility service until you allow it; see [how-to-use.md](how-to-use.md).
- **Payment and bank apps** may refuse to run while a service from outside the Play Store is on. `isAccessibilityTool`
  stays `false`: Uncooked is not a tool for people with disabilities. The tile switches the service off instead.
- **Stale trees.** For apps outside the service's list, the node copy can be out of date. Guarded apps are
  fresh. The debug command `fresh` clears the cache before reading (Android 13 and later).
- **`uiautomator` suspends accessibility services** while it runs. The test scripts do not use it.
- **A full-screen panel lies above the notification shade.** The shade opens underneath, and nothing in it can
  be tapped until you leave the panel.
- **The shade hides a cover.** It returns when the shade closes.
- **Recents.** On some phones it is a System UI window, on others a launcher's. Both take covers and panels
  down. Tested on the emulator's launcher only.
- **A cover can linger** about 100 to 200 ms over the next app.
- **Covered nodes can be reported invisible.** Nodes wholly under our cover are treated as visible, or the
  cover would remove its own reason to exist.
- **Several home apps.** A phone can use one app for Home and another for Recents, so all of them count.
  Settings is excluded. The list is refreshed when the service connects or settings change.
- **Vendor battery managers** and pop-up window modes have not been tested.

## Mindful Open and taps

- If you jump from the app to another through a notification, the 5 minutes may start late, so it asks less
  often.
- A jump-to-DMs tap that does nothing and causes no event is not retried until the next event.

## Emulator

- In 3-button landscape the emulator's taskbar sometimes draws buttons that do not respond to taps. It happens
  without Uncooked. The tests turn the screen again.
- A rotation set while the launcher is in front does not last. The tests rotate with Settings in front.
- A long-running emulator once stopped drawing correctly. If many checks fail at once, stop it and rerun.
