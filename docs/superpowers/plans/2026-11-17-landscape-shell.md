# Landscape Shell Plan

**Goal:** Landscape puts the screen header in a strip on the LEFT and the navbar as a rail on the RIGHT.
Portrait stays exactly as it is. Chrome stays minimal: content gets the width.

**History:** A first pass (Codex, branch `codex/landscape-shell`, uncommitted) kept the header on top and
hid navbar decorations behind a popup toggle in the rail. The owner rated it low quality. This pass
(branch `claude/landscape-shell-c83bdc`, on top of `feat/ui-layout-refresh`) keeps that pass's mechanical
work (Scaffold -> `AppContentScaffold`, `appNavBottomPadding`, `standards/archive` no-op transitions,
policy tests) and rebuilds the shell. A first version used a 224dp header column and a 240dp tool card;
the owner rejected it ("as bad but the other direction"), so it was rebuilt thin:

- [x] Window policy `useLandscapeChrome` / `LocalLandscapeChrome` provided once in `AppNavigation`.
- [x] Left header: `KKCSideHeader`, a 72dp strip (back, title, actions one under another; clock, battery,
      settings at the foot). `SideStripStack` turns wide flat items 90 degrees (titles, "Manage code",
      chip rows); tall items such as a stacked panel never turn. `KKCTopAppBar` switches to it via
      `LocalKKCSideHeader`; viewers with their own TopAppBar use `KKCAdaptiveTopAppBar`.
      `AppContentScaffold` / `AppHeaderColumn` place it, keeping the body's composition position stable
      across rotation (activity handles orientation changes).
- [x] Header items adapt: branded title stacks (badge upright), `ModeSwitcherRow` -> 60dp vertical
      switcher (icon over short label, sliding highlight), `TopBarClock` defers to the footer clock.
- [x] Right rail `LandscapeNavRail`: full-height frosted glass (shadow -> clip -> haze), fixed 62dp slots
      with labels, Calc before Hours, one highlight sliding in `graphicsLayer`. Separate composable from
      the portrait `MorphingNavBar`, so Hours Tracker's mirror needs no change.
- [x] Decorations: a second 76dp column inside the rail glass. CNC (sheet arrows, Sheet x/y, Parts; vertical
      Red/Blue, upright tall Re-Nested / Skip / Done, Done tallest and filled), search (tall field, Go,
      Parts, Scan), specialty (tall upright Add Item), pen tools (`PdfMarkupToolbar` single-file column via
      `LocalInNavRail`). Bodies reserve `appNavSidePadding()` so nothing hides under it.
- [x] Unit tests: policy, slot order, tool-card priority, popup position. androidTest updated (no toggle).
- [x] Tablet check (R52T602QXRE, release build): landscape Dashboard, Jobs, Job detail, Sheet viewer
      (CNC column, pen column, Assembly tab); portrait Dashboard, Jobs, Job detail, Sheet viewer unchanged.
- [ ] Not checked on the tablet: Specialty Add Item, Standards/Library, Settings, Timeclock in landscape.
      Classic cut list (hardwoods) pen controls use the generic stack (no hand-made column yet).
