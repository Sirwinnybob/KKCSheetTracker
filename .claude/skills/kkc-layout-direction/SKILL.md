---
name: kkc-layout-direction
description: >-
  Use when redesigning, re-laying-out, or adding a screen in KKCSheetTracker
  (Dashboard, Jobs board, Job detail, Sheet viewer, Supply, Library, Hardwoods,
  Assembly, Specialty, Settings, Timeclock) or when asked to "continue the new
  design", "match the mockups", or "apply the layout direction" to another
  screen. Holds the agreed layout rules from the 2026-11-17 mockup round so new
  screens stay consistent with the redesigned Dashboard and Jobs board.
---

# KKC layout direction

Agreed with the shop owner on 2026-11-17 from a mockup canvas
(https://claude.ai/artifact/VBRB6NoXmF3iZ58ikubRZV — private, owner's account).
The canvas shows today vs proposed for Dashboard, Jobs (all four modes), Job
detail, Sheet viewer, Supply and Library. Dashboard, Jobs, Job detail, Sheet viewer,
Hardwoods job detail and Supply (first tab is now "Overview": needs attention + to order
inline, updates collapse to one line) and Library (rows + one "Coming soon" line) are built (branch `feat/ui-layout-refresh`); the rest are still mockups.
Reuse the built pieces: `KKCStatusRow` + `KKCSummaryLine` (ui/components/KKCStatusRow.kt) for
any "list of things with progress" screen (CNC materials, Hardwoods cut lists),
`StatusProgressBar` for the matching bar, `JobDetailGroupHeader` for grouped sections, `DashboardWidgetModel.SummaryBand` for summary bands, and
`ProgressCard(containerColorOverride, subtitleEmphasis, progressBarHeight, showStatusEdge)`
for open/finished card styling.

Hardwoods cut list (built 2026-11-18, portrait + landscape) adds:
- `HardwoodsTallyStepper` (ui/hardwoods/HardwoodsRowActions.kt): one 48dp − | count | +
  control whose count cell fills as parts get cut. Use it for every tally (parts, doors,
  rips, board stock); `HardwoodsSkipButton` for the matching outlined / filled Skip.
- `SectionProgressHeader(inlineProgress = true)`: one-line section header, progress said once
  (bar + "done/total"), ✓ before a finished section's title.
- `KKCTabItem(sublabel = "4/10")`: tabs that show their own progress (give the strip
  `height = 56.dp, pillHeight = 48.dp`).
- Dimension text on rows: `HardwoodsRowDimensionStyle` (mono 18sp bold).
- Control sizes: `HardwoodsControlsCompact` (40dp stepper, 36dp View/Skip) on part, rip and
  board-stock rows so controls sit inline with the size and name (owner, 2026-11-18). Line 1 is
  always size + name (name ellipsizes when narrow); line 2 is the cabinets in smaller text. Door Assembly keeps `HardwoodsControlsFull`
  and `HardwoodsRowLayout(narrow)` (controls on a second line when narrow). Landscape split
  starts at 45% list / 55% PDF (`HardwoodsLandscapeListWeight`; owner: the list at 60% was too wide).

This is a **refinement**, not a new look. Keep the existing theme system
(`KKCThemeColors`, `statusColors`, theme JSONs, frosted navbar, Haze rules in
`CLAUDE.md`). Change layout, hierarchy and density only.

## Who uses it and where

Shop operators on shared Samsung tablets, **portrait, ~824dp wide**, often
gloved, glancing from a machine. Every rule below serves "see what needs doing
next in one glance, tap it once".

## Rules

1. **Never hide or reorder the Jobs board.** It doubles as the job board and the
   production order (`production_order.json`, drag-reorder). Every job, every
   tag, every mode stays visible. Show status with styling, never with position
   or collapsing.
2. **State by styling, same footprint.** Work still open in the current mode:
   white surface, raised, primary-color border, thick progress bar, an "N left"
   count in the warning tone. Finished in this mode: same size and same spot,
   quiet surface (surfaceVariant-ish), muted text, thin bar, no shadow.
3. **Position is visible.** Production-order screens show the lineup number
   (#1, #2…) as a small leading badge.
4. **Tags get their own row.** Status tags never compete with the title for one
   line. All existing tags keep their meaning and colors: Remake (purple, filled),
   Custom/misc (blue, filled), Done (green, outlined; filled when all done),
   Bad (red, outlined), Skip (orange, outlined), Renested (green, filled), admin
   job labels (their own color), Hidden in Production (error container). On
   light fills use dark text, not white.
5. **One primary action per surface.** It is the biggest filled button (e.g.
   Done in the Sheet viewer). Secondary actions are outlined or tonal and the
   same height. Mode/file switches (Red SCM / Blue SCM, CNC/HW/ASM/SPC) are
   segmented controls in the header area, never in the action bar.
6. **No duplicate numbers.** A figure appears once per screen. Merge summary
   heroes and stat tiles into one band.
7. **Empty states collapse.** A section with nothing to act on (no quality
   alerts, no updates) shrinks to a one-line chip or row; it grows into a card
   only when it has content.
8. **Lead with "working now".** Dashboards put in-progress work (materials on a
   machine, misc items, jobs in progress) above summaries.
9. **Lists over giant tiles.** Prefer 56–64dp rows (dot/icon, name, bar,
   count, chevron) and 3-column card grids over full-width cards that are
   mostly empty. Hide "Coming soon" items behind one muted line.
10. **Remove dead buttons.** The job card History button was removed on request;
    Cover lives in the card header beside the pin.
11. **Touch targets ≥ 44dp** (48 preferred), labels on nav icons stay visible.
12. **Redraw as little as possible.** Switches and segmented controls keep a fixed
    layout and only move a highlight, animated in the draw phase (`graphicsLayer`),
    never by recomposing or swapping content. Put controls that must survive a
    screen-replaces-screen jump somewhere that stays composed (e.g. the navbar
    decoration) so they draw once. Disabled options grey out in place; a control
    never hides or changes shape because one option is unavailable. Reference:
    `CncFileSwitch` (ui/components) — Red / Blue CNC file switch in the viewer's
    action bar left of Re-Nested; a CNC with nothing loaded is greyed.
14. **Vertical space is precious** on the viewer: prefer the action bar over new
    rows above the sheet.
13. **Bold glass**: on the frosted navbar, transparent/outlined controls use
    `kkcFrostedContentColor()`, never plain `onSurface` (see the viewer action bar).

## Landscape shell (built 2026-11-17, branch `claude/landscape-shell-c83bdc`)

Portrait is untouched; landscape is decided once per window (`LocalLandscapeChrome`, width > height)
in `AppNavigation`. Files: `ui/components/LandscapeChrome.kt` (policy, sizes, locals),
`SideHeader.kt` (`KKCSideHeader`, `KKCAdaptiveTopAppBar`), `AppContentScaffold.kt`
(`AppContentScaffold`, `AppHeaderColumn`, `appNavSidePadding`), `LandscapeNavRail.kt`.

- **Chrome stays minimal — the content is the point.** Landscape moves header and navbar to the
  edges because they ate vertical space; they must not eat width instead. Use the tall edge:
  stack things vertically, and turn long flat portrait buttons 90 degrees (`Modifier.rotatedVertical()`,
  reads top to bottom) so they become narrow and tall. Owner rejected a 224dp header column and a
  240dp tool card as "as bad but the other direction".
- **Header on the left: a 72dp strip.** New screens use `AppContentScaffold` (or `AppHeaderColumn`
  for a Column-with-header screen) with `KKCTopAppBar`; a screen with its own material TopAppBar
  uses `KKCAdaptiveTopAppBar`. The strip (`KKCSideHeader`): back, title, actions one under another.
  Clock ("1:35" over "PM") and battery sit at the top of the nav rail and Settings at its bottom
  (owner, every screen and mode), not in the strip. The sheet viewer moves its title ("725 - 1_4 MDF"
  + status badge) out of the strip into the free space of its chip row, between the sheet chips and
  the 2nd/Sheet/Plans/Assembly controls; the CNC notices (status pill, offline, remade parts,
  both-machines choice) follow the title there, so landscape has no reserved notice row above the
  chips (it read as an empty band at the top). Its body is side by side like the Hardwoods cut list:
  parts on the left (`HorizontalSplitLayout`, 45%, draggable), sheet preview on the right; the
  parts table goes `compact` there (no Room column, room under the name). Sheet paging (up,
  "Sheet 1/3" opening the list, down, Parts search) is `SideStripSheetPager`, pinned to the bottom
  of the left strip via `KKCSideHeader(bottomContent)` — not on the rail, not over the parts. This
  split swaps panes on rotation (same trade-off as Hardwoods: zoom/scroll reset). Job detail
  (CNC, Hardwoods) puts every button in the strip — the document pills become
  `KKCPillActionColumn` (icon over a one-word label, `KKCPillAction.shortLabel`) — and moves the
  job name and summary to the top of the content instead of the strip. Specialty does the same
  (station + document tiles). Buttons in the strip never turn their text: they use horizontal,
  abbreviated labels — `KKCStripButton` (Clock in states, `LegacyClockInButton`),
  `KKCHeaderTextButton` (Archive), a `KKCPillActionColumn` tile ("Code"). Only titles and status
  chips run turned. The strip scrolls when its buttons are taller than the screen.
- **Assembly split viewer** puts the panes side by side in landscape (~440dp each). Each pane's
  source tabs keep their labels and scroll sideways; the owner prefers a clipped "3D" with scrolling
  over icon-only tabs. `SideStripStack`
  measures each title/action once and turns anything wider than the strip and wider than tall 90
  degrees (text titles, "Manage code", chip rows); an already-vertical panel never turns. Header items adapt via `LocalKKCSideHeader`: `ModeSwitcherRow` becomes
  a 60dp vertical switcher (icon over short label, sliding highlight), branding is a small logo with
  the badge turned upright, `TopBarClock` defers to the footer clock. Actions must not use
  `fillMaxWidth` (it would measure as the strip's whole height).
- **Navbar on the right: one thin rail.** `LandscapeNavRail`: full-height frosted glass, every
  destination in a fixed 62dp slot with its label, Calc before Hours, one highlight sliding in
  `graphicsLayer`. A decoration adds a second 76dp column inside the same glass, left of the icons:
  CNC (bottom-aligned: a red "Report / N bad" button while flagged bad parts wait
  (`NavBarCncDecoration.pendingBadPartCount`; portrait keeps it in the header), vertical Red/Blue
  `CncFileSwitchVertical`, then tall ReNest, Skip and Done buttons — icon over a short horizontal
  label, Done tallest and filled — at the bottom), search (bottom-aligned: hint running down, tall field, Go, Parts, Scan), specialty
  (one square filled "+" = Add Item), pen tools (`PdfMarkupToolbar` emits a 68dp single-file column when
  `LocalInNavRail`: tools, colors greyed while erasing, finger draw, undo, ink, close). Other row
  toolbars go through `SideStripStack` (wide items turned upright).
- **Bodies reserve, never hide.** Bodies pad their right side by `appNavSidePadding()` (rail ~88dp,
  plus 77dp while a decoration shows) instead of the portrait bottom clearance
  (`appNavBottomPadding(portrait)` returns 16dp in landscape).
- **Rotation must not re-create bodies.** The activity handles orientation changes itself, so
  shells keep the body at the same composition position in both orientations (only the header
  moves). Don't wrap a body in `if (landscape) Row {…} else Column {…}`.
- Hours Tracker mirrors the rail too (HT `kkcnav/KkcNavRail.kt` + `KkcRailSystemItems.kt`, branch
  `feat/kkc-landscape-rail`): in landscape it draws the bare rail (clock + battery, destination slots,
  Settings at the bottom; no decoration column) and pads its timesheet 88dp on the right. HT's own
  Retro and LCARS themes go to the right edge too (docked Win95 taskbar; LCARS right spine). HT decides
  landscape itself with the same `useLandscapeChrome` rule, so no contract field. Changes to
  `LandscapeNavRail` (`railGlass`, `RailIconColumn`, `RailItem`, slot/width/margin sizes),
  `SideHeaderClock` or `BatteryIndicator` must be copied there in the same session, like the portrait
  `MorphingNavBar`/`MorphingNavIconRow`. Decoration-column changes need no HT change.
  HT's bottom Settings returns `settings`; `ExternalNavRequests`/`ExternalNavEffect` must open
  Settings for it (it is not in the visible destination list).

## Surfaces still to do (mockups exist on the canvas)

- None open: every mocked surface is built (portrait and the landscape shell). Mock new
  surfaces on the canvas first, then build them against these rules.

## Process

- Screenshot today's screen first (adb `screencap`, scale to ~900px wide).
  Self-navigating via `adb shell input tap` is fine for surveys.
- Mock up before building when the change is more than spacing.
- Keep mirrors in sync: navbar changes must be mirrored into Hours Tracker
  (`CLAUDE.md` "KKC navbar mirror").
- Verify on a tablet with a release build (`gradlew assembleRelease` + `adb install -r`).
