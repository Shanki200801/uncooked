# Fixing a broken rule

An app update can rename or rearrange its screens. Then a short video plays unblocked, or, worse, something
useful is blocked. Fix the second kind first: make the rule do nothing, then improve it.

## Safety and privacy rules

- **Never open a chat or a Story just to record it.** It sends a read receipt to another person.
- Never send, like, follow or post while testing.
- Record structure only. Do not keep full dumps or screenshots: they contain private text.
- Tap only a button you have positively identified. When unsure, return `None`.
- Never install the stand-in apps from `fixture/` on a phone.

## 1. Record an outline

An **outline** is the screen's structure: ids, classes, boxes and flags. It says that a text exists, not what
it is; only a short fixed list of interface words (Home, Reels, Search and so on) is named
([ScreenOutline.kt](../app/src/debug/java/io/github/shanki200801/uncooked/debug/ScreenOutline.kt)).

You need the debug build with the service switched on. Put the screen in front, then:

```bash
adb shell am broadcast -n io.github.shanki200801.uncooked/.debug.E2eReceiver --es cmd fresh
```

The answer is in `data="..."`, with `|` between lines; turn each `|` into a new line. `fresh` clears the node
cache first (Android 13 and later); `outline` reads without clearing. At most 900 nodes are written. A debug
APK is signed differently from a release, so uninstall the release first (this deletes your settings).

One line reads: depth, class, `#id`, `[left,top][right,bottom]`, flags, `=Label`. Flags: `h` hidden, `S`
scrollable, `s` selected, `f` focused, `c` clickable, `l` long-clickable, `T` has text, `D` has a
description.

Check the file before committing it. Ids and labels must not identify anyone.

## 2. Add it as a test

Save it in [app/src/test/resources/outlines/](../app/src/test/resources/outlines) and add a case to
[RecordedScreensTest.kt](../app/src/test/java/io/github/shanki200801/uncooked/core/rules/RecordedScreensTest.kt)
with the verdict you expect. Record a screen that **must not** be blocked too.

The loader ([Outline.kt](../app/src/test/java/io/github/shanki200801/uncooked/core/Outline.kt)) assumes a
1220 x 2712 screen. For a phone of another size, change it to accept a size. It knows full names for a few
classes only; add yours if a rule compares a class.

## 3. Change the rule

Rules are in [core/rules/](../app/src/main/java/io/github/shanki200801/uncooked/core/rules). Prefer, in this order:

1. a view id (cheap, stable across sizes);
2. a label (breaks in other languages);
3. shape: class, flags and percentage of the screen.

Use `showing` and `isAtLeast` so hidden copies do not count, a `Walker` for tree walks, and no pixel
numbers. If the walker is exhausted, do nothing. Credit a borrowed idea in a comment and in
[NOTICE.md](../NOTICE.md). Only GPL-3.0 compatible sources.

```bash
./gradlew :app:testDebugUnitTest
```

## 4. Check on a device

Install the build and look at the screen you fixed and at the ones near it: DMs, search, profile, the feed.
A lookup by id can find a node that an outline does not show (see Snapchat in [quirks.md](quirks.md)), so the
device is the final word. If the screen's shape changed, update the stand-in in `fixture/` too
([testing.md](testing.md)).
