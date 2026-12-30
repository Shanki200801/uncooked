# Learn Uncooked

<img src="../docs/screenshots/icon.png" width="96" alt="Uncooked icon">

Uncooked is an Android app that blocks short videos, feeds and their websites, and leaves messages and search
usable. It works through an **accessibility service**: a part of an app that Android lets read the screen of
other apps and press buttons for the user, once the user switches it on.

## Files

| File | What is in it |
| --- | --- |
| [how-to-use.md](how-to-use.md) | Install, permissions, every option, recipes, troubleshooting |
| [how-it-works.md](how-it-works.md) | The life of an event, rules, actions, policies, websites, storage |
| [screen-sizes.md](screen-sizes.md) | Sizes, rotation, cutouts, split screen; what is tested |
| [battery-and-size.md](battery-and-size.md) | Why it is light, measured numbers |
| [quirks.md](quirks.md) | Known quirks and limits of apps and Android |
| [fixing-a-broken-rule.md](fixing-a-broken-rule.md) | What to do when an app update breaks detection |
| [testing.md](testing.md) | Unit tests, emulator tests, the guard for real phones |

## Five-minute overview

The app Android shows you is a tree of **nodes** (buttons, lists, video surfaces). Each node can have a
**view id** (the developer's name for it), a class, a label and a box on screen. Android sends the service an
**event** when something changes.

A **rule** is a small function for one app: given the screen and your settings, it returns a **verdict**.
The service then carries the verdict out.

```mermaid
flowchart LR
    E[Accessibility event] --> S[GuardService<br/>which app is in front?]
    S --> N[NodeScreen<br/>the app's window as a tree]
    N --> P{Enforcer<br/>paused, on a break,<br/>full block, Mindful Open?}
    P --> R[Rule for the app]
    R --> V{Verdict}
    V -->|None| X[take down the cover]
    V -->|Back| B[press Back, later Home]
    V -->|Cover| C[draw over part of the screen]
    V -->|Tap| T[tap a button in the app]
```

Three ideas explain most of the code:

1. **When unsure, do nothing.** A missed Reel is better than a broken DM.
2. **Ask Android for as little as possible.** Only events from apps that have something switched on.
3. **Never trap the user.** No window of ours covers the navigation bar, and Back is never pressed in a loop.

The design it was built from is in
[docs/superpowers/specs](../docs/superpowers/specs/2026-12-29-uncooked-design.md). Where the two differ, the
code is what runs.
