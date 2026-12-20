# Phase 2.11 — Android Home and continuous native app scrolling (v0.21.0)

The previously device-verified v0.20.5 remains on `verified/phase-2.10.5`.
The master signing branch is unchanged.

- PocketLauncher remains launchable from the normal app drawer, and is eligible as Android's HOME activity.
- START → Default home app shows the current default status; Set as home requests the Android role with user consent. Home settings / Change home app uses the system picker. On older Android it opens default-home settings instead.
- System Home returns to the three-card dashboard. Back on the root dashboard stays there only when PocketLauncher is the actual default. Native games/apps and device settings still launch normally. The existing core stop/save cleanup path and session lock prevent overlapping native sessions.
- New original adaptive icon: cool blue-white controller outline, mint buttons and status mark on navy. Android 13+ has a monochrome themed-icon layer. No changes to existing dashboard/system artwork.
- Games & Apps uses its existing four-column lazy grid with a 145 ms minimum-distance scroll animation to reveal the focused row. Visible rows stay in place; holding a direction retargets from the current scroll position. L1/R1 filters, touch scrolling, wrapping and favourite/hidden settings remain intact.

## KPA physical device acceptance

- [ ] APK installs and shows new PocketLauncher icon in the Android app drawer.
- [ ] Existing library, BIOS, saves, artwork and per-platform settings remain intact.
- [ ] START → Default home app opens and accurately reports current status.
- [ ] Decline role request; current launcher remains default.
- [ ] Accept role; Home returns to PocketLauncher dashboard from native Android apps, settings, Retro and an active game.
- [ ] Back on dashboard stays at dashboard when default; switch back using Change home app.
- [ ] Return from a game and immediately launch another; no overlapping cores; battery saves survive.
- [ ] Browse Games & Apps with D-pad and analogue stick: gradual row-by-row movement, including partial rows.
- [ ] Hold Down/Up; release and reverse; no repeated page jumps and selection remains visible.
- [ ] Touch-scroll, change tabs, wrap from first/last row, open/favourite/hide an app.
- [ ] Existing Retro gameplay, shaders, quick menu and save states continue to work.

Permanent release signing is a separate deferred milestone. This development APK uses existing CI debug signing; do not uninstall an existing installation without first protecting its data.
