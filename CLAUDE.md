# KKCSheetTracker — Development Notes

## Project
Android app for KKC Custom Cabinets. Tracks sheet materials, jobs, and employee time.
Two shop locations connected via Omada site-to-site VPN.

## Timeclock Feature

### Architecture
- Hub server (`C:\Scripts\timeclock-hub\`) runs in Docker on TrueNAS Scale
- Polls one RTC-1000 device every 3 minutes; SQLite is the source of truth
- Android tablets talk to the hub via REST (mDNS auto-discovery or manual IP)
- Per-tablet background config stored in DataStore (`timeclock_background` prefs file)

### Frosted Glass Buttons — DO NOT use Surface + shadowElevation or semi-transparent background with shadow
Using `Surface(shadowElevation)` or `Modifier.shadow()` + `background(color.copy(alpha < 1f))` causes
the shadow to bleed through the transparent fill as a dark inner ring. This is a fundamental Android
hardware compositing issue — the compositor draws the shadow behind the layer and it shows through.

**The correct pattern for frosted semi-transparent elements:**
```kotlin
// hazeSource must be on the background layer (TimeclockBackground)
// Elements on top use hazeEffect — fills at full opacity so shadow cannot bleed through
modifier
    .shadow(elevation, shape, clip = false)   // external shadow only
    .clip(shape)
    .hazeEffect(state = hazeState, style = HazeDefaults.style(
        backgroundColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
        blurRadius = 14.dp
    ))
```

For solid-color elements (action button): use `shadow(clip = false)` + `clip()` + `background(solidColor)`.
Never use `Surface(shadowElevation)` with any semi-transparent color — same bleed issue.

### Bottom navbar Haze: Standards / Library transition regression
- Library (`StandardsHubScreen`) and Safety/SDS (`SafetyDocumentsScreen`) must each paint
  `MaterialTheme.colorScheme.background` at their root. These direct `Column` roots otherwise
  leave the Haze source incomplete and create a persistent rectangular inner band in the
  transparent bottom navbar.
- Production tablets use `LegacySingleStackNavigation` by default. Its root `NavHost` applies a
  slide/fade transition to routes. Haze 1.5.1 captures its source in a graphics layer and can
  show one stale/partial frame while a direct Standards route enters through that transition.
- Keep the navbar transparent. Do not make it opaque, change its shadow, or move the Standards
  background onto the `NavHost` modifier; those changes either hide the intended glass effect or
  reintroduce the persistent band.
- The targeted fix is route-local no-op transitions for `standards`, `standards/molding`,
  `standards/safety`, and `standards/archive` in `LegacySingleStackNavigation`:
  `EnterTransition.None` / `ExitTransition.None` for enter, exit, pop-enter, and pop-exit.
  Other app routes retain their slide/fade transitions.
- `LegacyStandardsTransitionWiringTest` guards this wiring.

### hazeState wiring
`hazeState` lives in `TimecardScreen` and is applied to `TimeclockBackground` as `.hazeSource()`.
It flows down: `TimecardScreen` → `TimecardReadyState` → `NumpadGrid` → `NumpadKey`.
DisplayCard also receives it. Do NOT re-create a local hazeState inside `TimecardReadyState`.

### Hours display
Format with `"%.2f"` (two decimal places), never `"%.1f"`. Hub rounds up to nearest 15 minutes.

### Punch business rules
- Duration rounds UP to nearest 15-minute increment (`math.ceil(minutes / 15) * 15 / 60`)
- Punches under 7 minutes are deleted silently (accidental clock-in/out)
- Hub timezone: `TZ=America/Los_Angeles` in docker-compose — handles DST automatically

### KKC navbar mirror (Hours Tracker)
- Hours Tracker (`com.example.timecard`, repo `C:\Scripts\Hours Tracker\AndroidApp`) draws a copy of
  this app's bottom navbar when KKC launches it. Copy lives in HT `app/src/main/java/com/example/timecard/kkcnav/`.
- KKC sends the resolved look as `extra_kkc_navbar_*` extras (`navigation/KkcNavBarContract.kt`, built by
  `currentKkcNavBarPayload` in `KkcNavBarPayloadBuilder.kt`). Every `launchTimecardApp(` call must pass
  `navBar = kkcNavBarPayload` (`HoursNavBarMirrorWiringTest`).
- Contract v2: the bar follows **Hours Tracker's** light/dark mode (live, via its own theme toggle), so KKC
  sends BOTH resolved color sets (`*_light` / `*_dark` extras; no single `dark` flag) — computed from the
  active tokens via `toColorScheme(false/true)` and the non-composable `kkcFrostedBaseColor/ContentColor`
  overloads in `KKCBoldChrome.kt`. HT floats the bar over full-height content (no bottom inset), like KKC.
- HT-only styling (no KKC counterpart, do NOT mirror into KKC): KKC's colors are used only for HT's standard
  theme; an equipped HT immersive theme colors the bar from that theme, and the LCARS theme replaces the bar
  with destination blocks in its LCARS frame band. HT also picks bold-mode on-glass text against its own
  canvas, so the payload's `frostedContent` is not what HT draws. See HT `AGENTS.md` "KKC navbar mirror".
- Taps come back as `extra_kkc_nav_destination` → `MainActivity.handleKkcNavIntent` → `ExternalNavRequests`
  → `ExternalNavEffect` in BOTH nav hosts, which call the same `navigateFromBar` their own navbar uses.
  `settings` (HT's landscape bars) is never a bar destination, so it goes to `openSettings`, the same action
  as the host's own gear / rail item (`LocalOnOpenSettings`).
- Landscape: HT mirrors the right rail too (HT `kkcnav/KkcNavRail.kt` + `KkcRailSystemItems.kt`; its Retro and
  LCARS themes dock to the right edge as well). HT decides landscape itself with `useLandscapeChrome`'s rule (no
  contract field). Changes to `LandscapeNavRail` (`railGlass`, `RailIconColumn`, `RailItem`, rail sizes in
  `LandscapeChrome.kt`), `SideHeaderClock` or `BatteryIndicator` must be mirrored there in the same session.
- The payload's `blurDisabled`/`shadowsDisabled` are the user's low-end settings only; KKC's own bar also
  folds in the transient `webViewBlurSuppressed` (3D pane) flag, the mirror intentionally does not.
- A return tap resets KKC's `IdleActivityTracker` (`handleKkcNavIntent`) so KKC doesn't wake up dimmed.
- Any change to `AppScaffold.kt` `MorphingNavBar`/`MorphingNavIconRow` (full state), `NavIcons.kt`,
  `IconDsl.kt`, nav entries in `Spacing.kt`, or `labelSmall` in `Type.kt` must be mirrored in HT `kkcnav/`
  in the same session. Contract changes update both `KkcNavBarContract.kt` files and both
  `KkcNavBarContractTest` CANONICAL_KEYS lists, and bump `VERSION` on both sides.

## Jobs board

### Jobs board reorder
- Admin reorder of Active jobs works in list, grid and thumbnail views via the grip handle. Admin mode no longer forces list view.
- All three views use key-based `moveActiveByKey` (`ui/components/JobDragReorder.kt`) on the shared `activeOrder`. It is built from UNFILTERED active folder names; rendering skips names filtered out by search.
- Grid/thumbnail grip is hidden while search is non-blank (`boardReorderEnabled`). List view drag is not search-gated: a drag during search still saves the full order because `saveActiveOrder` merges against all cards (`cards`, not `filteredCards`).
- Thumbnail view composes `ReorderableItem` only in admin mode (non-admin is unchanged), and its item animation honors low-end mode (`LocalLowEndMode.animationsDisabled`).
- Save only on drag stop via `saveActiveOrder` (`mergeActiveReorder` + `ProductionOrderRequestStore.writeRequest`).
- Grid and thumbnail each have their own `rememberReorderableLazyGridState`, because both can be on screen during the view-switch animation.
- Only Active cards get a grip (not Pending, pinned copies or pin-flight copies).
- The thumbnail grip sits inside the banner without changing its height.
- Guarded by `BoardGridReorderWiringTest` and `JobDragReorderTest`.

## Snowball animations

- Layer order in `MainActivity`: `CalculatorRoot` > `SnowballHost` > `ThemeEffectsHost` > navigation, so the calculator and
  snowballs draw over the theme's snow, lights and rain (`ThemeEffectsWiringTest`).
- Nothing is shipped or synced as frames (9.2.49's packs were ~17 MB at 20 fps). `ScenePictures.kt` draws the parts that never
  change (ball, sweater yarn/snowman, Oregon firs/sprigs) once on the tablet; what moves is drawn live. A new heavy static
  part belongs there, with a live fallback. Never touch shared mutable drawing state: pictures are made off the main thread.
- `SnowballHost` looks for a waiting snowball on open and every 60 s and prepares it (`upcoming`); it still lands on touch.
- During a flight `LocalThemeEffectsHeld` stops theme motion and the app is kept as one offscreen picture (not over a live 3D pane).
- Hours Tracker's `ui/snowball/` drawing files are copies (package names differ); change both in the same session. Its pause
  is `LocalSnowHeld` in `ChristmasChrome.kt`.

## Auto-update (General / Emergency)

- Feed: `Y:\Ready Jobs\.appupdates\apps\manifest.json`, `stable` entries with `packageName`, `versionCode`,
  `minRequiredVersionCode`, `sha256`, `apkFile` (`update/FeedManifest.kt`). Tablets read it plus the APK folder;
  missing/unreadable manifest = General, no hash check; an APK whose SHA-256 contradicts it is dropped.
- Urgency rule per package: installed `< minRequiredVersionCode` = Emergency; else installed `< versionCode` = General.
  `deploy_update.ps1 -Update General|Emergency` (default General): Emergency sets `minRequiredVersionCode =
  versionCode`; General carries the previous entry's value forward so a missed emergency stays urgent.
  Every published entry carries an `update` marker (`General`/`Emergency`). The floor counts only on marked entries:
  tablets read an unmarked (legacy, old publisher wrote `min == version`) entry's floor as 0, and General carries
  a floor forward only from a marked entry (else 0). So the first publish of each app after this ships is General.
- Canonical `tools\publish_app_update.ps1` + `deploy_update.ps1` live here; copies that MUST change in the same
  session: `C:\Scripts\Hours Tracker\AndroidApp\tools\publish_app_update.ps1` + `deploy_release.ps1`,
  `C:\Scripts\Assimp\AssimpAndroid\tools\publish_app_update.ps1` + `deploy_update.ps1`,
  `C:\Scripts\VNCCast\tools\publish_app_update.ps1` + `deploy-android.ps1`. `tools\tests\DeploymentScripts.Tests.ps1`
  and `PublishAppUpdate.Tests.ps1` guard them.
- Tablet (in-app): while the app is started. Scan on open + every `UPDATE_RESCAN_INTERVAL_MS` (20 min) + once when
  an update window opens (`WindowEntryDetector`); `MainActivity` calls `UpdateManager.autoInstallTick(idle, inWindow)`
  every `AUTO_INSTALL_TICK_MS` (5 s). Each pending update is gated by its own rule (`mayAutoInstallStep`):
  Emergency (any app) on the next tick; **Sheet Tracker General only inside an update window**, with NO idle check
  (windows are break time); companion General waits for idle (`IdlePhase != ACTIVE`; with idle power-save off, 5 min
  no touch, `IDLE_FALLBACK_MS`). `mayInstallSelfStep` re-reads the clock right before the Sheet Tracker step, so it
  never starts after the window ends. Companion apps first, Sheet Tracker last; a failed companion is skipped.
- Update windows (`update/UpdateWindows.kt`, tablet local time, end exclusive): Mon–Thu 9:35–9:45, 12:05–12:30,
  14:35–14:45, 16:35–16:45; Fri 9:05–9:15, 11:05–11:15; weekends none. Shop breaks are 9:30–9:45, 12:00–12:30,
  14:30–14:45. A missed window is skipped. Manual update buttons / Update All ignore windows.
- Tablet (background, Sheet Tracker not started): `UpdateWindowScheduler` keeps one inexact
  `AlarmManager.setWindow` alarm for the next window (no exact-alarm permission; re-armed from
  `KKCApplication.onCreate`, after each alarm with `includeCurrent = false`, and on boot / `TIME_SET` /
  `TIMEZONE_CHANGED` via `UpdateWindowReceiver`). The alarm enqueues `BackgroundSelfUpdateWorker` (unique, expedited
  on Android 12+): Sheet Tracker only, never companions; skips if `AppForeground.activityStarted`, a self install is
  in flight, or the window closed (`backgroundPreCheck`); flushes, writes the resume file with `reopen = false` (no
  relaunch, place restored on next open), commits through `commitSilentInstall(background = true)`. A background
  session that comes back `STATUS_PENDING_USER_ACTION` is abandoned (never a confirm dialog), logged `failed`;
  background results never reach the activity's `PackageInstallReceiver.callback` (no toast over another app).
  Worker skips below Android 12 (no silent install) and shares `processInstallGuard` with every `UpdateManager`, so
  in-app and background runs never overlap. After a no-relaunch update `AppUpdatedReceiver` restarts the clock-in
  notification service itself (`shouldRestartClockInAfterUpdate`). Process starts (app, boot, time/zone change)
  use `UpdateWindowScheduler.scheduleOnProcessStart`: the current window is re-armed only if no worker handled it
  yet (`update_windows` prefs `handled_window_start_ms`, `includeCurrentWindowOnStart`). Only the worker marks a
  window handled, once it has read the feed (nothing newer, or right before committing); skips and errors before
  that leave the window open for a retry, and a worker in an already-handled window exits (`WINDOW_HANDLED`). Background
  failure lines carry `versionCode`/`urgency` (session extras) and are written under `goAsync()`. A launch from
  Hours Tracker's navbar copy skips the resume replay (`resumeToReplay`). The worker calls
  `CpuSpikeMonitor.noteBackgroundWork` so its copy+hash isn't reported as foreground UI work.
  Shared Context-only code: `SelfUpdateFeed` (folder/manifest/APK/hash) + `SilentInstall.kt`. Debug builds only:
  `adb shell am broadcast -a com.kkc.sheettracker.DEBUG_RUN_BACKGROUND_UPDATE -p com.kkc.sheettracker` runs the
  worker now, ignoring windows. Unplugged tablets in Doze may miss a window.
  Needs install-unknown-apps permission (never opens that screen unattended). Failure: logged every time, toast
  only on the first failure of a package version; `failedAuto` (`FailedAutoInstall`, `shouldRetryAfterFailure`)
  blocks that version until `UPDATE_RESCAN_INTERVAL_MS` passes or a newer version appears; success clears it.
  Idle (`IdleActivityTracker`) is reset by touch-down (`onUserInteraction`) plus touch MOVE and key events
  (`dispatchTouchEvent`/`dispatchKeyEvent`, throttled by `InputResetThrottle` to 1/s). Input inside dialog
  windows is not seen: a dialog open for 5+ minutes counts as idle.
- Install results are matched by session: auto steps record their `PackageInstaller` session id and
  `isResultForCurrentAutoStep` ignores other sessions' results (no id: package match). Only a non-interactive
  (auto) install adopts an existing session, and only an active one this process committed (`InstallSessions`);
  committed sessions stay active while waiting for a confirm dialog, so interactive installs always create a
  fresh session. Inactive leftovers for the package are abandoned (`sessionConflictFor`). A timed-out auto step
  abandons its own session and its late result is ignored. Preparation is bounded by `AUTO_STEP_TIMEOUT_MS`; a
  stale manual Update All is dropped by the tick (`isStaleManualRun`, never while `launchOnResume` is pending).
- The APK copied into `cacheDir` is re-hashed against the manifest before the session; a mismatch fails the install.
- Emergency shows `EmergencyUpdateOverlay` (`UpdateManager.emergencyInstalling`) for `EMERGENCY_NOTICE_MS` = 3 s;
  it hides once the first install is committed, capped at `EMERGENCY_OVERLAY_MAX_MS` = 60 s; the run continues.
  The overlay is its own full-screen Compose `Dialog` window (no Back/outside dismiss), so it covers dialogs that
  were already open; it closes when `emergencyInstalling` turns false.
- `PreInstallFlush` (registry of synchronous save hooks) runs before the batch and again right before the Sheet
  Tracker step; a failed hook postpones General (logged as `result:"postponed"`), Emergency installs anyway.
  Registered: `clock-in`, `pdf-markup`, `viewer-pages` (`MainActivity`), `hardwoods-progress` (`NavGraph`, removed on dispose via
  `PreInstallFlush.unregister(name, hook)`, which only removes that same hook). New unsaved-state stores must
  register a quick hook here.
- Resume: `ResumeStore` writes `filesDir/resume.json` (`fromVersionCode`, `tab`, `route`) right before any Sheet
  Tracker self-install (auto step, update button, Update All self step; `writeSelfResumeFile`), and raises
  `SelfInstallInFlight` so an activity recreated before the process dies skips `consume`. `ResumeContext` (kept by
  the nav hosts) supplies tab/route. Never expires; instead `consume` always deletes it and honors it only if
  installed version > `fromVersionCode`; a failed install clears file and flag.
  `AppUpdatedReceiver` (MY_PACKAGE_REPLACED) reopens `MainActivity` only when the snapshot's `reopen` is true (old
  files without the key read true; the background worker writes false) and only with `SYSTEM_ALERT_WINDOW` ("Appear on top",
  asked by `OverlayPermissionPrompt`). The prompt waits until the root Compose dialogs (Syncthing key, view-only,
  sync failure, emergency overlay) are reported closed, re-checks when they close, and spends its daily slot
  (`overlay_prompt_last_asked`) only when the user answers or cancels it. `MainActivity` posts the snapshot to
  `ResumeRequests`; `navigation/ResumeReplay.kt` replays it. Same tab/screen/ids plus the sheet viewer's current page (`reportSheetViewerResumePage` -> `ResumeContext.reportLiveArgs`, rewrites `startPage` + `preferStartPage=true`; other PDF viewers keep their own saved page, committed by the `viewer-pages` flush); no zoom, scroll or drafts.
  `consume` runs before the migration-screen early return. A Jobs route whose job folder is gone under `basePath`
  (`shouldReplayJobsRoute`) lands on the tab root; the Legacy host waits for its NavHost graph first.
- Install log: `Y:\Ready Jobs\.appupdates\<tabletId>\install-log.ndjson` (`timestamp`, `packageName`, `result`
  `success`/`failed`/`postponed`, `versionCode`, `urgency`, `error`).
- Bootstrap: tablets on a build older than this feature need one manual update; after that it is automatic.
  On-tablet verification: `docs/superpowers/plans/2026-11-12-auto-update-device-checklist.md`.

## Smart mix order

- `com.kkc.sheettracker.data.mixorder` owns sheet geometry, qualification, scoring, learning records, training, and consolidation.
- Learning data is shared across jobs and tablets under `<Ready Jobs>\.metadata\mix_order_learning\`; single records live at the root, bundles in `bundles\`, and unreadable files in `bad\`. Offline records wait in `filesDir/mix_order_learning/pending`.
- Smart applies only to New mix. Strict no-fallback rule: if any draft sheet lacks qualifying dimensions, parts, or placements, keep Default order, show no Smart/Default toggle, and write no learning record. Sheets excluded because their PGMs are already in another mix do not disqualify the draft. The sheets must also cover every PGM in the draft; a continuation page with its own PGM, or a draft PGM no page explains, also turns Smart off.
- A new draft containing any locked/completed sheet also gets no Smart suggestion (Default order, no toggle), because slot-filling reorder around a locked row can split a double-sided sheet's A/Z; follow-up: block-aware reordering.
- Record/bundle v1 formats, training rules, and verify-before-delete consolidation are defined in `docs/superpowers/specs/2026-11-03-smart-mix-order-design.md`.

## Build

**Tablet deployment (release build — default for production tablets):**
```
.\adb-install-release.ps1
```
Builds release APK and installs to all connected devices with `-r` flag (preserves data).

**Local development (debug build):**
```
cd C:\Scripts\KKCSheetTracker
.\gradlew.bat assembleDebug
adb install -r app\build\outputs\apk\debug\app-debug.apk
```
