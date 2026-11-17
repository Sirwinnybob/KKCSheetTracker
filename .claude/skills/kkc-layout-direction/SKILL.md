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
detail, Sheet viewer, Supply and Library. Dashboard, Jobs, Job detail, Sheet viewer and
Hardwoods job detail are built (branch `feat/ui-layout-refresh`); the rest are still mockups.
Reuse the built pieces: `KKCStatusRow` + `KKCSummaryLine` (ui/components/KKCStatusRow.kt) for
any "list of things with progress" screen (CNC materials, Hardwoods cut lists),
`StatusProgressBar` for the matching bar, `JobDetailGroupHeader` for grouped sections, `DashboardWidgetModel.SummaryBand` for summary bands, and
`ProgressCard(containerColorOverride, subtitleEmphasis, progressBarHeight, showStatusEdge)`
for open/finished card styling.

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

## Surfaces still to do (mockups exist on the canvas)

- Landscape: navbar on the right, header on the left — another agent owns this;
  coordinate before touching `AppScaffold.kt` (also mirrored in Hours Tracker).
- Supply: an Overview tab as the default (Needs attention + To order inline);
  never open on an empty tab while others have badges.
- Library: rows for usable sections; Coming soon as one line.

## Process

- Screenshot today's screen first (adb `screencap`, scale to ~900px wide).
  Self-navigating via `adb shell input tap` is fine for surveys.
- Mock up before building when the change is more than spacing.
- Keep mirrors in sync: navbar changes must be mirrored into Hours Tracker
  (`CLAUDE.md` "KKC navbar mirror").
- Verify on a tablet with a release build (`gradlew assembleRelease` + `adb install -r`).
