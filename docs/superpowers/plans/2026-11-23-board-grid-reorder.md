# Board Grid/Thumbnail Reorder Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Admins can drag-reorder Active jobs by a grip handle in the Jobs board's grid and thumbnail views, and admin mode no longer locks the board to list view.

**Architecture:** Both grids get a `LazyGridState` + `sh.calvin.reorderable` grid reorder state. A shared, key-based pure helper moves folder names inside the existing `activeOrder` state list; drop saves through the existing `saveActiveOrder` (`mergeActiveReorder` + `ProductionOrderRequestStore.writeRequest`). List view is untouched.

**Tech Stack:** Kotlin, Jetpack Compose, `sh.calvin.reorderable:reorderable:3.1.0`, JUnit4 source-text wiring tests.

**Spec:** `docs/superpowers/specs/2026-11-23-board-grid-reorder-design.md`

## Global Constraints
- Work on a branch from `main` in its own worktree (`feat/board-grid-reorder`). `feat/board-thumbnail-cache` also edits `JobBoardGrid.kt`; do not base on it.
- List view reorder behavior unchanged.
- Only Active (`boardSection == 0`) cards are draggable; Pending Delivery and pinned copies are not.
- Tap opens the job; thumbnail long-press still opens the cover preview.
- Grip hidden (reorder off) in grid/thumbnail views while the search query is non-blank.
- Edit code with Edit/Write tools, no python/sed. Tests: `.\gradlew.bat testDebugUnitTest --tests <class>`.

## Review Focus
1. Admin types a search, then looks for the grip in grid/thumbnail view: grip hidden, nothing written (Task 1 `boardReorderEnabled` test; Task 2/3 wiring asserts the flag gates the grip).
2. Drag hovers over a header, delivery banner, pinned copy or Pending card: no move (Task 1 helper tests).
3. Board rescans mid-drag (job count changes): `mergeActiveReorder` falls back to original order (existing `JobDragReorderTest`; no new test).
4. In admin mode, thumbnail tap still opens the job and long-press still opens the cover preview (Task 4 on-tablet check).
5. Switching views or leaving admin mode right after a drag: order saved only on drag stop, view switch never writes (Task 4 on-tablet check).

---

### Task 1: Key-based reorder helpers

**Files:**
- Modify: `app/src/main/java/com/kkc/sheettracker/ui/components/JobDragReorder.kt`
- Test: `app/src/test/java/com/kkc/sheettracker/ui/components/JobDragReorderTest.kt`

**Interfaces:**
- Produces: `fun moveActiveByKey(order: MutableList<String>, fromKey: Any, toKey: Any): Boolean` — moves `fromKey` to `toKey`'s index when both are Strings present in `order`; returns whether it moved.
- Produces: `fun boardReorderEnabled(adminMode: Boolean, query: String): Boolean` = `adminMode && query.isBlank()`.

- [ ] **Step 1: Write failing tests** in `JobDragReorderTest`:
  - `moveActiveByKey moves forward`: order `[A,B,C,D]`, from `"A"` to `"C"` → returns true, order `[B,C,A,D]`.
  - `moveActiveByKey moves backward`: `[A,B,C,D]`, from `"D"` to `"B"` → `[A,D,B,C]`.
  - `moveActiveByKey ignores non-active target`: `[A,B]`, from `"A"` to `"pinned_B"` → false, unchanged; to `"header_job_count"` → false; to `"P1"` (pending, not in order) → false.
  - `moveActiveByKey ignores non-string keys`: from `"A"` to `42` → false.
  - `boardReorderEnabled`: `(true,"")` true; `(true,"  ")` true; `(true,"530")` false; `(false,"")` false.
- [ ] **Step 2:** Run `.\gradlew.bat testDebugUnitTest --tests com.kkc.sheettracker.ui.components.JobDragReorderTest` → FAIL (unresolved references).
- [ ] **Step 3:** Implement both functions in `JobDragReorder.kt` (`order.add(toIdx, order.removeAt(fromIdx))`).
- [ ] **Step 4:** Re-run → PASS.
- [ ] **Step 5:** Commit `feat(jobs): key-based board reorder helpers` (also commit the spec + this plan in this first commit).

### Task 2: Grid view reorder + unlock admin view toggle

**Files:**
- Modify: `app/src/main/java/com/kkc/sheettracker/ui/jobs/UnifiedJobsScreen.kt` (admin `LaunchedEffect` ~237, view toggle ~562-587, grid view `LazyVerticalGrid` ~706-844)
- Modify: `app/src/main/java/com/kkc/sheettracker/ui/jobs/UnifiedJobCard.kt` (`cardControls` ~220-234)
- Test: create `app/src/test/java/com/kkc/sheettracker/ui/jobs/BoardGridReorderWiringTest.kt`

**Interfaces:**
- Consumes: `moveActiveByKey`, `boardReorderEnabled` (Task 1); existing `activeOrder`, `activeCardsByFolder`, `saveActiveOrder`.
- Produces: `UnifiedJobCard(..., showDragHandle: Boolean = adminMode)` — grip `IconButton` renders only when `adminMode && showDragHandle`. Screen-level `val boardReorderOn = boardReorderEnabled(adminMode, query.text)` used by Task 3.

- [ ] **Step 1: Write failing wiring test** `BoardGridReorderWiringTest` (read source via `File` like `DeliveryScheduleWiringTest.source`):
  - `adminModeDoesNotForceListView`: the text of the `LaunchedEffect(adminMode)` block (substring from `LaunchedEffect(adminMode)` to the next `}\n    }`) does not contain `boardView = false`; screen source does not contain `enabled = !adminMode`.
  - `gridViewUsesGridReorder`: screen contains `rememberReorderableLazyGridState(`, `moveActiveByKey(`, `boardReorderEnabled(adminMode, query.text)`; the grid view emits Active cards from `activeOrder` (contains `itemsIndexed(activeOrder` at least twice: list + grid).
  - `cardGripGatedByShowDragHandle`: `UnifiedJobCard.kt` contains `showDragHandle: Boolean = adminMode` and `adminMode && showDragHandle`.
- [ ] **Step 2:** Run the test → FAIL.
- [ ] **Step 3: Implement.**
  - Admin `LaunchedEffect`: keep `query = TextFieldValue("")`, remove `boardView = false`. Remove `enabled = !adminMode` from the toggle.
  - Add `val cardGridState = rememberLazyGridState()` and `val cardGridReorderState = rememberReorderableLazyGridState(cardGridState) { from, to -> moveActiveByKey(activeOrder, from.key, to.key) }`; pass `state = cardGridState` to the grid view `LazyVerticalGrid`.
  - Grid Active section: `itemsIndexed(activeOrder, key = { _, f -> f })`, look up `activeCardsByFolder[f]` (skip null, like list view), wrap the card in `ReorderableItem(cardGridReorderState, key = f, animateItemModifier = <gridItemMotion's spring animateItem, or Modifier when animations disabled>)` and drop `gridItemMotion` from that card's own modifier so `animateItem` is not applied twice. Pass `showDragHandle = boardReorderOn` and `dragModifier = if (boardReorderOn) Modifier.draggableHandle(onDragStopped = { saveActiveOrder() }) else Modifier`.
  - Pinned copies and Pending cards in grid view: pass `showDragHandle = false`.
  - `UnifiedJobCard`: add `showDragHandle` param; gate the grip. List view call sites keep the default (unchanged behavior).
  - Verify `ReorderableItem`'s grid overload parameter names against the 3.1.0 artifact while compiling; if `animateItemModifier` is absent, keep `gridItemMotion` on the card and note it in the commit.
- [ ] **Step 4:** Run `BoardGridReorderWiringTest`, `UnifiedJobsScreenTest`, `JobDragReorderTest`, then `.\gradlew.bat assembleDebug` → all PASS / BUILD SUCCESSFUL.
- [ ] **Step 5:** Commit `feat(jobs): admin drag-reorder in grid view`.

### Task 3: Thumbnail view reorder

**Files:**
- Modify: `app/src/main/java/com/kkc/sheettracker/ui/components/JobBoardGrid.kt` (`JobBoardGrid` ~99-187, `JobBoardCard` ~223-330)
- Modify: `app/src/main/java/com/kkc/sheettracker/ui/jobs/UnifiedJobsScreen.kt` (thumbnail branch ~661-704)
- Test: extend `BoardGridReorderWiringTest`

**Interfaces:**
- Consumes: `moveActiveByKey`, `boardReorderOn`, `activeOrder`, `activeCardsByFolder`, `saveActiveOrder`.
- Produces: `JobBoardGrid(..., gridState: LazyGridState = rememberLazyGridState(), reorderState: ReorderableLazyGridState? = null, showDragHandle: Boolean = false, onDragStopped: () -> Unit = {})`. Active items keep key `folderName`; Pending keep `"pending_$folderName"`.

- [ ] **Step 1: Extend wiring test** `thumbnailViewUsesGridReorder`: `JobBoardGrid.kt` contains `reorderState: ReorderableLazyGridState?`, `ReorderableItem(`, `draggableHandle(`, `showDragHandle`; screen thumbnail branch passes `items = activeOrder.mapNotNull` and `showDragHandle = boardReorderOn`; screen contains a second `rememberReorderableLazyGridState(` (separate state for the thumbnail grid — both grids can be on screen during the view-switch animation).
- [ ] **Step 2:** Run → FAIL.
- [ ] **Step 3: Implement.**
  - `JobBoardGrid`: pass `state = gridState`; when `reorderState != null`, wrap each Active `JobBoardCard` in `ReorderableItem(reorderState, key = item.folderName)` and give the card a grip slot: `dragHandle: (@Composable () -> Unit)?` rendering `DragGripIcon` in an `IconButton(modifier = Modifier.draggableHandle(onDragStopped = onDragStopped), onClick = {})` at the end of the banner row, only when `showDragHandle`. Banner shows when `showBanner || dragHandle != null`. Pending cards never get a grip. `combinedClickable` tap/long-press unchanged.
  - Screen: `val thumbGridState = rememberLazyGridState()`, `val thumbGridReorderState = rememberReorderableLazyGridState(thumbGridState) { from, to -> moveActiveByKey(activeOrder, from.key, to.key) }`; thumbnail branch passes `items = activeOrder.mapNotNull { activeCardsByFolder[it] }.map { JobBoardItem(...) }`, `gridState`, `reorderState`, `showDragHandle = boardReorderOn`, `onDragStopped = { saveActiveOrder() }`.
  - On merge with `feat/board-thumbnail-cache`, keep both: its cache changes and these params.
- [ ] **Step 4:** Run the wiring test class, `JobDragReorderTest`, `BoardThumbnailDiskCacheTest` if present, then `.\gradlew.bat assembleDebug` → PASS / BUILD SUCCESSFUL.
- [ ] **Step 5:** Commit `feat(jobs): admin drag-reorder in thumbnail view`.

### Task 4: Full verification and docs

**Files:**
- Modify: `CLAUDE.md` (add a short "Jobs board reorder" note: grid + thumbnail reorder via grip, key-based `moveActiveByKey`, grip hidden while searching, separate grid states per view)

- [ ] **Step 1:** Run `.\gradlew.bat testDebugUnitTest` → only the known off-device `PdfMarkup` MotionEvent failure is acceptable.
- [ ] **Step 2:** Add the CLAUDE.md note; commit `docs: note board grid/thumbnail reorder`.
- [ ] **Step 3:** On-tablet check (user navigates; release build via `gradlew assembleRelease` + `adb install -r`): admin mode stays in grid/thumbnail; grip drag moves Active cards live; order persists after leaving and re-entering Jobs; grip hidden while searching; thumbnail tap opens job and long-press opens cover; Pending and pinned cards have no grip; switching views writes nothing.
