# Jobs board: admin reorder in grid and thumbnail views

Date: 2026-11-23. Size: small change.

## Intent
Admins set the production order (`production_order.json`) by dragging jobs. Today that only works in
list view. Grid and thumbnail views show more jobs at once, which makes planning the order easier, so
admins should be able to stay in those views and drag there too.

## Goals
- Admin mode no longer forces list view; the List / Grid / Thumbnail toggle works in admin mode.
- Grid view (job cards) and thumbnail view (delivery sheets) support admin drag-reorder of Active jobs.
- Same save path as list view: on drop, `mergeActiveReorder` + `ProductionOrderRequestStore.writeRequest`.

## Non-goals
- No change to list view reorder behavior.
- No reordering of Pending Delivery jobs or pinned copies (matches list view).
- No change to the hub/worker side of `production_order.json`.

## Anti-goals
- Accidental reorders while scrolling or tapping.
- Losing existing gestures: tap opens the job; thumbnail long-press still opens the cover preview.

## Approaches
- **A. Grip handle (picked).** Drag only from the grip icon. Grid cards already show the grip in admin
  mode (`UnifiedJobCard.kt` `cardControls`, `dragModifier` currently unwired in grid). Thumbnail cards
  get a grip in their colored banner, admin mode only. Matches list view, keeps tap/long-press, low risk
  of accidental moves. Trade-off: smaller target than the whole card.
- B. Long-press anywhere to drag. Big target, but steals the thumbnail cover preview and risks
  accidental pickups while scrolling. Rejected.
- C. Separate Arrange mode with Done button. No accidental moves, whole-card target, but an extra step
  every time and more UI. Rejected.

## Design
- `UnifiedJobsScreen`: remove `boardView = false` from the admin-mode `LaunchedEffect` (still clear the
  query) and drop `enabled = !adminMode` on the view toggle.
- Use `sh.calvin.reorderable` 3.1.0 grid support (`rememberReorderableLazyGridState` + `ReorderableItem`
  + `draggableHandle(onDragStopped = saveActiveOrder)`).
- Grid and thumbnail Active sections iterate the shared `activeOrder` state list (as list view does)
  so cards move live during the drag.
- Move callback is key-based, not index-based: move only when both `from.key` and `to.key` are Active
  folder names in `activeOrder`; headers, delivery banner, pinned copies and Pending cards are ignored as
  targets. Pull this into a small pure helper so it can be unit tested.
- Thumbnail view: `JobBoardGrid` gains what it needs to host the reorder (grid state / reorder state,
  admin flag, drag-stopped callback); grip shown in the banner only in admin mode.

## Calls I made (correct if wrong)
- Reorder is disabled (grip hidden) while a search filter is active in grid/thumbnail views, because the
  save path builds the order from the visible cards and a filtered list would write a partial order.
- Grip appears only on Active cards, not Pending or pinned copies.

## Left to the builder
- Exact `JobBoardGrid` parameter shape; grip icon size/placement within the thumbnail banner.
- Unit test for the key-based move helper; wiring test that both grids use `draggableHandle` and that
  admin mode no longer forces list view.

## Coordination
- `JobBoardGrid.kt` is also changed on `feat/board-thumbnail-cache` (thumbnail disk cache, not yet on
  main). Build this on a branch from main in its own worktree and expect a merge in `JobBoardGrid.kt`.
