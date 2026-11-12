# Auto-update (General / Emergency) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Tablets install feed updates for all four apps by themselves (General waits for idle, Emergency does not), and Sheet Tracker reopens where the user was after updating itself.

**Architecture:** The publisher marks urgency in the feed `manifest.json` (`minRequiredVersionCode`). `UpdateManager` reads it, classifies each pending update, and a 5-second tick from `MainActivity` decides when to run the existing silent `PackageInstaller` install. A resume file plus a `MY_PACKAGE_REPLACED` receiver relaunches and restores navigation.

**Tech Stack:** Kotlin, Jetpack Compose, navigation-compose, JUnit4 + org.json (JVM tests), PowerShell 7 test scripts.

**Spec:** `docs/superpowers/specs/2026-11-12-auto-update-design.md`

## Global Constraints

- Updated apps: Sheet Tracker plus `UpdateManager.externalApps` (Assimp, Hours Tracker, VNC Cast). Only apps already installed; never a fresh install.
- Checks only on app open and on the existing foreground rescan (`UPDATE_RESCAN_INTERVAL_MS` = 20 min). No background service, no checks while the app is closed.
- Publisher: Emergency sets `minRequiredVersionCode = versionCode`; General carries the previous entry's value forward (0 if none). `rolloutChannel` stays `stable`; `allowDowngrade` stays false.
- Tablet rule per package: installed `< minRequiredVersionCode` is Emergency; else installed `< versionCode` is General; else nothing. Manifest missing or unreadable means General with no hash check. SHA-256 is verified when the manifest entry's version equals the APK's version.
- General installs when `IdlePhase != ACTIVE`; if idle power-save is disabled, after 5 minutes (`300_000` ms) without touch. Emergency flushes saves, shows a non-dismissable "Installing emergency update" overlay for 3000 ms, then installs.
- External apps install first, Sheet Tracker last. A General batch waits as one unit.
- `resume.json` never expires. Written only right before the Sheet Tracker install, deleted if that install fails, deleted on first read, honored only when installed versionCode > stored `fromVersionCode`. Replay depth: same tab, same screen, same job/sheet/mix; fall back to tab root.
- Overlay-permission dialog: shown when `Settings.canDrawOverlays()` is false; "Not now" allowed; re-ask at most once per 24 h; never blocks updates.
- Install results append to `.appupdates\<tabletId>\install-log.ndjson` (existing per-tablet format).
- Existing manual update buttons stay.
- Repo hygiene: this checkout has unrelated uncommitted edits (mix files etc.). Stage only the files a task lists, never `git add -A`. Verify the current branch right before each commit (other sessions switch it). Ask the user before the first commit of the session.
- Edit code with Edit/Write tools; no python in Bash. Release deploy: `.\gradlew.bat assembleRelease` then `adb install -r` directly (the `adb-install-release.ps1` unicode breaks under `powershell -File`).
- JVM tests: `.\gradlew.bat :app:testDebugUnitTest --tests "<class>"`. Script tests: `pwsh -File tools\tests\<name>.ps1`.

## Review Focus

1. Syncthing partial sync: manifest ahead of or behind the APK, or an APK still being written (hash mismatch) must never be installed. Skip the cycle.
2. `manifest.json` with a UTF-8 BOM, truncated JSON, or an empty file: treated as missing (General, no hash), never a crash.
3. Tick, scan and manual button firing together must start exactly one install run.
4. An unattended install must never open the "install unknown apps" settings screen.
5. Resume file pointing at a job that no longer exists, or left behind by a failed install: land on the tab root / delete it, never crash or replay later.

---

### Task 1: Publisher `-Update` flag (this repo)

**Files:**
- Modify: `tools/publish_app_update.ps1`, `deploy_update.ps1`
- Test: `tools/tests/PublishAppUpdate.Tests.ps1`, `tools/tests/DeploymentScripts.Tests.ps1` (must still pass)

**Interfaces:**
- Produces: `publish_app_update.ps1 -Update <General|Emergency>` (default `General`, `[ValidateSet]`); `deploy_update.ps1 -Update` with the same set, forwarded in `$publish`. Manifest entry `minRequiredVersionCode` per the rule above.

- [ ] **Step 1: Add failing assertions to `PublishAppUpdate.Tests.ps1`** after the existing v3 publish: (a) first General publish on an empty manifest has `minRequiredVersionCode -eq 0`; (b) `-Update Emergency` at v4 gives `minRequiredVersionCode -eq 4`; (c) General v5 after that keeps it at `4`; (d) `-Update Bogus` throws.
- [ ] **Step 2: Run** `pwsh -File tools\tests\PublishAppUpdate.Tests.ps1`. Expected: FAIL on (a) (today it equals versionCode).
- [ ] **Step 3: Implement** in `publish_app_update.ps1`: new param; before replacing the entry, read the previous entry for this package/channel (`$active`), compute `$minRequired = if ($Update -eq 'Emergency') { $VersionCode } elseif ($active) { [long]$active[0].minRequiredVersionCode } else { 0 }`, use it in `$entry`. Forward `-Update` from `deploy_update.ps1`.
- [ ] **Step 4: Run** both script test files. Expected: PASS.
- [ ] **Step 5: Commit** `tools/publish_app_update.ps1 deploy_update.ps1 tools/tests/PublishAppUpdate.Tests.ps1` — `feat(deploy): General/Emergency update flag`.

### Task 2: Feed manifest reader and classifier

**Files:**
- Create: `app/src/main/java/com/kkc/sheettracker/update/FeedManifest.kt`
- Test: `app/src/test/java/com/kkc/sheettracker/update/FeedManifestTest.kt`

**Interfaces:**
- Produces (all `internal`, package `com.kkc.sheettracker.update`):
  - `enum class UpdateUrgency { GENERAL, EMERGENCY }`
  - `data class FeedEntry(val packageName: String, val versionCode: Long, val minRequiredVersionCode: Long, val sha256: String, val apkFile: String)`
  - `fun parseFeedManifest(text: String): Map<String, FeedEntry>` keyed by package, `stable` channel only, BOM stripped, `emptyMap()` on any parse failure.
  - `fun classifyUpdate(installedVersionCode: Long, apkVersionCode: Long, entry: FeedEntry?): UpdateUrgency?`
  - `enum class ApkVerdict { OK, UNVERIFIED, CORRUPT }` and `fun verifyApk(apkSha256: () -> String, apkVersionCode: Long, entry: FeedEntry?): ApkVerdict` (OK = versions equal and hashes equal; UNVERIFIED = no entry or versions differ; CORRUPT = versions equal, hashes differ; hash supplier is lazy so it is not computed for UNVERIFIED).

- [ ] **Step 1: Write failing tests** in `FeedManifestTest`: `parsesStableEntriesOnly`, `bomPrefixedManifestParses`, `truncatedJsonReturnsEmptyMap`, `emptyTextReturnsEmptyMap`, `installedBelowMinRequiredIsEmergency` (installed 90100, apk 90114, min 90110 → EMERGENCY), `installedAtOrAboveMinRequiredIsGeneral`, `noNewerApkIsNull`, `nullEntryIsGeneral`, `hashMismatchSameVersionIsCorrupt`, `versionDiffersFromManifestIsUnverifiedAndHashNotComputed`.
- [ ] **Step 2: Run** `--tests "com.kkc.sheettracker.update.FeedManifestTest"`. Expected: FAIL (unresolved references).
- [ ] **Step 3: Implement** the four declarations above in `FeedManifest.kt`; use `org.json.JSONObject` (already on the JVM test classpath, and Android's own at runtime).
- [ ] **Step 4: Run** the test class. Expected: PASS.
- [ ] **Step 5: Commit** both files — `feat(update): feed manifest reader and urgency classifier`.

### Task 3: Auto-install policy and idle snapshot

**Files:**
- Create: `app/src/main/java/com/kkc/sheettracker/update/AutoUpdatePolicy.kt`
- Modify: `app/src/main/java/com/kkc/sheettracker/data/IdleActivityTracker.kt`
- Test: `app/src/test/java/com/kkc/sheettracker/update/AutoUpdatePolicyTest.kt`

**Interfaces:**
- Consumes: `UpdateUrgency` (Task 2), `IdlePhase` (`com.kkc.sheettracker.data`).
- Produces:
  - `const val IDLE_FALLBACK_MS = 300_000L`
  - `data class IdleSnapshot(val phase: IdlePhase, val idleSaveEnabled: Boolean, val msSinceInteraction: Long)`
  - `fun isIdleForUpdate(s: IdleSnapshot): Boolean`
  - `fun batchUrgency(urgencies: List<UpdateUrgency>): UpdateUrgency?` (EMERGENCY if any, else GENERAL if any, else null)
  - `fun shouldInstallNow(batch: UpdateUrgency?, idle: IdleSnapshot): Boolean`
  - `class InstallInFlightGuard { fun tryStart(): Boolean; fun finish() }` (atomic)
  - `IdleActivityTracker.msSinceInteraction(): Long`

- [ ] **Step 1: Write failing tests:** `emergencyInstallsWhileActive`, `generalWaitsWhileActive`, `generalInstallsWhenDimmed`, `generalInstallsWhenSyncPaused`, `disabledIdleSaveUsesFiveMinuteFallback` (4:59 false, 5:00 true), `nullBatchNeverInstalls`, `guardAllowsOnlyOneStartUntilFinished`, `trackerMsSinceInteractionAdvancesAndResets` (fake `nowMs`).
- [ ] **Step 2: Run** `--tests "com.kkc.sheettracker.update.AutoUpdatePolicyTest"`. Expected: FAIL.
- [ ] **Step 3: Implement** the declarations; `msSinceInteraction` reads under `stateLock`.
- [ ] **Step 4: Run** the test class plus any existing `IdleActivityTracker*` tests. Expected: PASS.
- [ ] **Step 5: Commit** — `feat(update): auto-install idle policy`.

### Task 4: Pre-install flush registry and install log

**Files:**
- Create: `update/PreInstallFlush.kt`, `update/InstallLog.kt` (same package directory as above)
- Modify: `MainActivity.kt` (register flushers in `onCreate`)
- Test: `update/PreInstallFlushTest.kt`, `update/InstallLogTest.kt`

**Interfaces:**
- Produces:
  - `object PreInstallFlush { fun register(name: String, flush: () -> Unit); fun runAll(): List<String> /* names that threw */; internal fun clearForTest() }`
  - `fun formatInstallLogLine(timestampIso: String, packageName: String, result: String, versionCode: Long?, urgency: UpdateUrgency?, error: String?): String` — one-line JSON using the existing keys `timestamp`, `packageName`, `result`, `error`, plus `versionCode` and `urgency`.
  - `fun appendInstallLog(appsFeedDir: File?, tabletId: String?, line: String)` — best effort, writes `<appsFeedDir.parentFile>/<tabletId>/install-log.ndjson`, never throws.

- [ ] **Step 1: Write failing tests:** `runAllRunsEveryFlusherEvenIfOneThrows`, `runAllReturnsFailedNames`, `logLineIsSingleLineValidJson`, `logLineOmitsNullFields`, `appendCreatesFolderAndAppends`, `appendWithNullInputsDoesNothing`.
- [ ] **Step 2: Run** both classes. Expected: FAIL.
- [ ] **Step 3: Implement.** Then inventory stores with deferred or debounced writes (grep for debounce / pending-write patterns; at minimum clock-in state and PDF markup/ink) and register each one's synchronous flush in `MainActivity.onCreate`. List what was registered in the commit message.
- [ ] **Step 4: Run** both classes. Expected: PASS.
- [ ] **Step 5: Commit** — `feat(update): pre-install flush registry and install log`.

### Task 5: Resume store, route capture and replay

**Files:**
- Create: `update/ResumeStore.kt`
- Modify: `navigation/NavGraph.kt` (capture near the `LaunchedEffect(selectedTab, jobsBackStack)` at ~line 817; replay effect in the top-level composable that owns `selectedTab` and `jobsNavController`), `MainActivity.kt` (`onCreate`: consume and post)
- Test: `update/ResumeStoreTest.kt`

**Interfaces:**
- Produces:
  - `data class ResumeSnapshot(val fromVersionCode: Long, val tab: String, val route: String)`
  - `class ResumeStore(private val file: File)`: `write(s: ResumeSnapshot)` (tmp file + rename); `consume(installedVersionCode: Long): ResumeSnapshot?` (always deletes the file; returns the snapshot only when `installedVersionCode > fromVersionCode`; malformed → null); `hasPending(): Boolean`; `clear()`.
  - `object ResumeContext { fun update(tab: String, route: String); fun snapshot(fromVersionCode: Long): ResumeSnapshot }` (volatile fields; defaults to tab `dashboard`, route `dashboard`)
  - `fun fillRoute(pattern: String, argLookup: (String) -> String?): String?` — replaces `{name}` placeholders; drops optional query parts whose argument is null; returns null if a path placeholder is unresolved.
  - `object ResumeRequests { val pending: StateFlow<ResumeSnapshot?>; fun post(s: ResumeSnapshot); fun take(): ResumeSnapshot? }` mirroring `ExternalNavRequests`.

- [ ] **Step 1: Write failing tests:** `consumeReturnsSnapshotWhenVersionAdvanced`, `consumeDiscardsWhenVersionNotAdvanced` (and deletes file), `consumeDeletesFileAfterRead`, `malformedFileReturnsNullAndIsDeleted`, `oldFileStillHonoredWhenVersionAdvanced` (lastModified set years back), `fillRouteSubstitutesPathArgs`, `fillRouteReturnsNullForUnresolvedPath`, `fillRouteDropsNullQueryArgs`.
- [ ] **Step 2: Run** `--tests "com.kkc.sheettracker.update.ResumeStoreTest"`. Expected: FAIL.
- [ ] **Step 3: Implement** the pure pieces. Capture: in the NavGraph `LaunchedEffect`, call `ResumeContext.update(selectedTab.route, concreteRoute)` where `concreteRoute` is `fillRoute(jobsBackStack.destination.route, jobsBackStack.arguments::getString)` for the Jobs tab and `selectedTab.route` otherwise. Replay: a `LaunchedEffect` collecting `ResumeRequests.pending`; on a snapshot, `setSelectedTab` to the `TopLevelTab` whose `route == tab`, then for Jobs with `route != "jobs"` call `jobsNavController.navigate(route)` inside `runCatching` (failure leaves the tab root). `MainActivity.onCreate` (after nav state exists): `ResumeStore(File(filesDir, "resume.json")).consume(currentVersionCode)?.let(ResumeRequests::post)`.
- [ ] **Step 4: Run** the test class. Expected: PASS. Then `.\gradlew.bat :app:compileDebugKotlin` to confirm the NavGraph/MainActivity edits build.
- [ ] **Step 5: Commit** — `feat(resume): resume snapshot store and nav replay`.

### Task 6: UpdateManager auto-install and Emergency overlay

**Files:**
- Modify: `update/UpdateManager.kt`, `update/ExternalAppUpdates.kt` (add `urgency: UpdateUrgency = UpdateUrgency.GENERAL` to `ExternalAppUpdate`), `MainActivity.kt`
- Create: `ui/components/EmergencyUpdateOverlay.kt`
- Test: `update/AutoInstallWiringTest.kt` (source-text style like `PackageInstallerSilentUpdateWiringTest`), extend `ExternalAppUpdatesTest.kt`

**Interfaces:**
- Consumes: Tasks 2–5.
- Produces:
  - `UpdateManager.pendingSelfUrgency: UpdateUrgency?` (Compose state), `UpdateManager.emergencyInstalling: Boolean` (Compose state)
  - `fun UpdateManager.autoInstallTick(idle: IdleSnapshot)` — no-op if `!guard.tryStart()` or an Update All run is active or nothing pending; otherwise `batch = batchUrgency(self + external urgencies)`; if `shouldInstallNow` runs the batch, else `guard.finish()`.
  - `installApk(..., interactive: Boolean = true)`; when `interactive == false` and `!canRequestPackageInstalls()` it logs and returns without calling `onRequestInstallPermission`.
  - `@Composable fun EmergencyUpdateOverlay()` — full-screen scrim, swallows all touches, text "Installing emergency update…".

- [ ] **Step 1: Write failing tests.** In `AutoInstallWiringTest`: UpdateManager reads `manifest.json` and calls `parseFeedManifest`, `verifyApk` and `classifyUpdate`; `installApk` has an `interactive` parameter and the permission branch is skipped when it is false; `autoInstallTick` calls `InstallInFlightGuard.tryStart`, `PreInstallFlush.runAll`, `ResumeStore` write before the Sheet Tracker step, and `ResumeStore.clear` on a self-install failure; `MainActivity` calls `autoInstallTick` from a loop in `repeatOnLifecycle` and renders `EmergencyUpdateOverlay` when `emergencyInstalling`. In `ExternalAppUpdatesTest`: `urgencyDefaultsToGeneral`.
- [ ] **Step 2: Run** `--tests "com.kkc.sheettracker.update.AutoInstallWiringTest" --tests "com.kkc.sheettracker.update.ExternalAppUpdatesTest"`. Expected: FAIL.
- [ ] **Step 3: Implement in `UpdateManager`:**
  - `scanForUpdates`: after finding the package dir, read `<dir>.parentFile/manifest.json` (only when the parent is named `apps`), `parseFeedManifest`; for each candidate APK call `verifyApk(sha256 via MessageDigest, version, entry)` and drop `CORRUPT` ones; set urgency with `classifyUpdate`.
  - `autoInstallTick` as specified. Emergency: set `emergencyInstalling = true`, run flush and `delay 3000` on a background thread, then start the batch with `interactive = false`. General: flush, then start. Reuse the existing `UpdateAllQueue` steps; for the Sheet Tracker step call `ResumeStore.write(ResumeContext.snapshot(currentVersionCode))` immediately before `installApk`.
  - `onInstallSuccess` / `onInstallFailed` / thrown install errors: `appendInstallLog(...)`; on failure of the Sheet Tracker step `ResumeStore.clear()`; always `emergencyInstalling = false` and `guard.finish()` when the run ends.
  - `MainActivity`: in `repeatOnLifecycle(STARTED)` loop every 5 s build `IdleSnapshot(idlePhase, config.enabled, idleActivityTracker.msSinceInteraction())` and call the tick; draw the overlay last in the root `Box`.
- [ ] **Step 4: Run** the two test classes, then `.\gradlew.bat :app:testDebugUnitTest --tests "com.kkc.sheettracker.update.*"`. Expected: PASS.
- [ ] **Step 5: Commit** `UpdateManager.kt ExternalAppUpdates.kt MainActivity.kt EmergencyUpdateOverlay.kt` and the tests — `feat(update): General/Emergency auto-install`. (`UpdateManager.kt` and `AndroidManifest.xml` already hold the uncommitted silent-install work; this commit includes it and the message says so.)

### Task 7: Relaunch receiver and overlay-permission prompt

**Files:**
- Create: `update/AppUpdatedReceiver.kt`, `update/OverlayPermissionPrompt.kt`
- Modify: `AndroidManifest.xml`, `MainActivity.kt`
- Test: `update/OverlayPermissionPromptTest.kt`, extend `PackageInstallerSilentUpdateWiringTest.kt`

**Interfaces:**
- Produces:
  - `class AppUpdatedReceiver : BroadcastReceiver` handling `Intent.ACTION_MY_PACKAGE_REPLACED`: if `ResumeStore(File(filesDir,"resume.json")).hasPending()` and `Settings.canDrawOverlays(context)`, `startActivity` of `MainActivity` with `FLAG_ACTIVITY_NEW_TASK`. Does not consume the file.
  - `fun shouldAskOverlayPermission(canDraw: Boolean, lastAskedAtMs: Long?, nowMs: Long): Boolean` (false if granted; true if never asked; true after 86_400_000 ms)
  - Prompt in `MainActivity`: `AlertDialog` explaining why, "Open settings" → `Settings.ACTION_MANAGE_OVERLAY_PERMISSION` with `Uri.parse("package:$packageName")`, "Not now"; last-asked stored in `UpdateManagerPrefs` key `overlay_prompt_last_asked`.
- Manifest: `<uses-permission android:name="android.permission.SYSTEM_ALERT_WINDOW" />`; `<receiver android:name=".update.AppUpdatedReceiver" android:exported="false">` with a `MY_PACKAGE_REPLACED` intent filter.

- [ ] **Step 1: Write failing tests:** `askWhenNeverAsked`, `noAskWhenGranted`, `noAskWithinADay`, `askAfterADay`; wiring test: manifest declares `SYSTEM_ALERT_WINDOW`, the receiver and `android.intent.action.MY_PACKAGE_REPLACED`.
- [ ] **Step 2: Run** both classes. Expected: FAIL.
- [ ] **Step 3: Implement** the receiver, prompt and manifest entries; call the prompt check from `MainActivity.onStart`.
- [ ] **Step 4: Run** both classes. Expected: PASS.
- [ ] **Step 5: Commit** — `feat(update): relaunch after self-update and overlay permission prompt`.

### Task 8: Sync scripts to the other three repos

**Files (each is a copy; locate with `Get-ChildItem -Recurse -Filter publish_app_update.ps1` under `C:\Scripts`, skipping `.worktrees` and `build`):**
- `C:\Scripts\Hours Tracker\AndroidApp\tools\publish_app_update.ps1` + `deploy_release.ps1`
- `C:\Scripts\Assimp\AssimpAndroid\tools\publish_app_update.ps1` + `deploy_update.ps1`
- `C:\Scripts\VNCCast\tools\publish_app_update.ps1` + `deploy-android.ps1`

**Interfaces:** Consumes Task 1's `-Update` parameter and forwarding.

- [ ] **Step 1:** In each repo run `git status` and the current-branch check; stop and ask if the target files already have uncommitted edits.
- [ ] **Step 2:** Copy the new `publish_app_update.ps1` over each copy; add the `-Update` parameter to each repo's deploy script and forward it to the publisher the way `deploy_update.ps1` does (each script's existing splat differs; read it first).
- [ ] **Step 3:** Run `pwsh -File tools\tests\DeploymentScripts.Tests.ps1` from this repo (it exercises all four deploy scripts). Expected: PASS. Add an assertion there that each of the four published manifest entries carries `minRequiredVersionCode` 3 for `-Update Emergency` and 0 for default.
- [ ] **Step 4: Commit** in each repo, only those files — `feat(deploy): General/Emergency update flag`.

### Task 9: Docs, release build and tablet verification

**Files:**
- Modify: `CLAUDE.md` (new "Auto-update" section: feed fields, urgency rule, resume rules, bootstrap caveat, overlay permission)

- [ ] **Step 1:** Run the full unit suite `.\gradlew.bat :app:testDebugUnitTest`. Expected: only the known env-only `PdfMarkup` MotionEvent failure remains.
- [ ] **Step 2:** `.\gradlew.bat assembleRelease`; install on one connected tablet with `adb install -r` (this is the one manual bootstrap install; tablets on the old build cannot self-update to this build).
- [ ] **Step 3:** Verify on that tablet (ask the user to navigate to screens, then screenshot; do not tap through the app): overlay-permission prompt appears and its settings button opens "Appear on top"; publish a General test build, leave the tablet idle, confirm it installs and relaunches to the same screen; publish an Emergency build while the tablet is in use, confirm overlay then install then relaunch; confirm a failed install (publish an APK with a wrong hash) installs nothing and leaves no `resume.json`; confirm the `install-log.ndjson` lines.
- [ ] **Step 4:** Report what could not be verified (silent install for apps first installed by another installer; Android version of each tablet model).
- [ ] **Step 5: Commit** `CLAUDE.md` — `docs: auto-update notes`.
