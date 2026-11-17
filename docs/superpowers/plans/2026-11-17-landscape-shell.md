# Landscape Shell Plan

**Goal:** Landscape puts the screen header in a column on the LEFT and the navbar as a rail on the RIGHT.
Portrait stays exactly as it is.

**History:** A first pass (Codex, branch `codex/landscape-shell`, uncommitted) kept the header on top and
hid navbar decorations behind a popup toggle in the rail. The owner rated it low quality. This pass
(branch `claude/landscape-shell-c83bdc`, on top of `feat/ui-layout-refresh`) keeps that pass's mechanical
work (Scaffold -> `AppContentScaffold`, `appNavBottomPadding`, `standards/archive` no-op transitions,
policy tests) and rebuilds the shell:

- [x] Window policy `useLandscapeChrome` / `LocalLandscapeChrome` provided once in `AppNavigation`.
- [x] Left header: `KKCSideHeader` (224dp column; back, title, wrapping actions, clock/date + battery +
      settings at the bottom). `KKCTopAppBar` switches to it via `LocalKKCSideHeader`; viewers with their
      own TopAppBar use `KKCAdaptiveTopAppBar` (sheet viewer: hand-built side title with chips underneath).
      `AppContentScaffold` / `AppHeaderColumn` place it, keeping the body's composition position stable
      across rotation (activity handles orientation changes).
- [x] Header items adapt: branded title stacks, `ModeSwitcherRow` -> full-width vertical sliding switcher
      (48dp rows, full names), `TopBarClock` defers to the footer clock.
- [x] Right rail `LandscapeNavRail`: full-height frosted glass (shadow -> clip -> haze), fixed 64dp slots
      with labels, Calc before Hours, one highlight sliding in `graphicsLayer`. Separate composable from the
      portrait `MorphingNavBar`, so Hours Tracker's mirror needs no change.
- [x] Tool card docked left of the rail for decorations: search, CNC actions (Done = 76dp primary),
      specialty Add Item, pen tools (`PdfMarkupToolbar` stacked layout via `LocalInNavRail`), extended
      controls (FlowRow). Bodies reserve `appNavSidePadding()` so nothing hides under it.
- [x] Unit tests: policy, slot order, tool-card priority, popup position. androidTest updated (no toggle).
- [ ] Owner review on the tablet in landscape; Classic cut list (hardwoods) pen controls only wrap
      generically in the card (no hand-made stacked layout yet).
