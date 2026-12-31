# Screen sizes

## The approach

No rule uses a fixed pixel position. Three things make that work:

1. **Boxes come from the live screen.** Each node reports its own box. A cover is placed from the boxes of the
   app's own parts, for example "below the Stories row, above the bottom bar"
   ([InstagramRule.kt](../app/src/main/java/io/github/shanki200801/uncooked/core/rules/InstagramRule.kt)).
2. **Size tests are percentages of the app's window** (`isAtLeast` in
   [Rules.kt](../app/src/main/java/io/github/shanki200801/uncooked/core/rules/Rules.kt)). A window that reaches
   every system bar counts as the whole display, cutouts and bars included.
3. **Our own text and buttons use dp and sp**, Android's units that follow screen density and font size.

A node also has to be **showing**: visible and with some of its box on screen. Apps keep hidden copies of
screens in the tree.

In the table, all sizes are of the app's window, except the system window row, which is of the display.

| Check | Threshold (width, height) |
| --- | --- |
| Instagram Reel viewer, YouTube Shorts player | 90%, 70% |
| TikTok player | 90%, 60% |
| Video pager, its page and video surface (Facebook, Reddit) | 90%, 75% |
| Instagram's main post list | at least 50% of the height |
| A feed or Explore cover | at least 10% of the height, else taken as a misread |
| The notification shade or another system window | more than half the height |

## Rotation, folding, resizing

On a configuration change, [GuardService](../app/src/main/java/io/github/shanki200801/uncooked/service/GuardService.kt) removes a cover or site panel, because
its box belongs to the old shape, and looks again 300 ms later. A full-screen panel is resized in place.
Unfolding a foldable should take the same path; this has not been tried.

## Cutouts and navigation bars

[OverlayHost.kt](../app/src/main/java/io/github/shanki200801/uncooked/service/OverlayHost.kt) places windows in raw screen coordinates, so a notch or punch hole
does not shift them. [ScreenArea.kt](../app/src/main/java/io/github/shanki200801/uncooked/service/ScreenArea.kt) keeps every window off the navigation bar,
whether it is at the bottom or a side, with three buttons or gestures. The site panel also leaves the status
bar free.

The sizes of the bars are the ones Android reports.

## Large fonts

Panels scroll when the text does not fit ([Panels.kt](../app/src/main/java/io/github/shanki200801/uncooked/service/Panels.kt)). Tested at font scale 2.0 in
landscape.

At that size on a narrow screen the keyboard lies over part of the buttons in the password dialog. Close the
keyboard to reach them.

## Split screen, freeform, pop-up windows

- Each app is measured against its own window, so the Instagram Reel and YouTube Shorts rules work in a half,
  and a cover stays inside the app's window.
- A dialog in part of the display is not judged when it has no title, as Android then reports it like a floating
  window without one. A dialog that sets a title, as a titled `AlertDialog` does from Android 12, is judged.
- Reddit's and Facebook's video pager is recognised in a part window only if the window is at least 1.7 times
  as high as wide.
- While a window is changing size, nothing is decided. The service looks once more shortly after.
- Full-screen panels stay while another app is beside the guarded one, and go when a further app opens.
- Picture-in-picture windows are ignored.

Not tested: vendor pop-up windows, and real apps in split screen. A real app may lay itself out differently in
half a screen, and then a rule may miss.

## Tablets and foldables

Not tested. A layout with a side rail instead of a bottom bar, or a player narrower than 90% of a wide
screen, would not match the current rules.

## What is tested

| Where | What |
| --- | --- |
| Emulator, Android 16 (API 36), 1080 x 2340 at 440 dpi, with a punch-hole cutout | covers, panels, site panel; rotation to 90 and 270; gesture and 3-button navigation; split screen in both halves and freeform (panels, covers, Shorts, dialogs); font scale 2.0 |
| A real phone, Android 17 (API 37), 1220 x 2712 | several rules against the real apps, see [quirks.md](quirks.md) |
| Unit tests | the geometry helpers, and rules on fake and recorded screens |

The emulator runs use stand-in apps, not the real ones (see [testing.md](testing.md)). Android 12 to 15
(API 31 to 35) is supported by the build settings but has not been run. Upside-down rotation and right-to-left
layouts have not been tried.
