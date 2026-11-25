# Sheet Tracker Update Windows Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Sheet Tracker General self-updates install only inside fixed break windows, including when Sheet Tracker is not on screen; Emergency and companion-app behavior stay as they are.

**Architecture:** A pure schedule (`UpdateWindows.kt`) answers "inside a window?". The in-app 5 s auto-install tick filters each step by its own rule (Sheet Tracker General = in window, companions General = idle, Emergency = always). For the background case an inexact `AlarmManager.setWindow` alarm fires inside each window and enqueues an expedited WorkManager job that installs only Sheet Tracker, through an install core extracted from `UpdateManager`, and writes a resume file with `reopen = false` so the app does not pop up.

**Tech Stack:** Kotlin, Android (minSdk 26, targetSdk 36), PackageInstaller, AlarmManager, androidx.work, JUnit4 unit tests (`app/src/test`).

**Spec:** `docs/superpowers/specs/2026-11-24-update-windows-design.md`

## Global Constraints

- Windows, tablet local time (`ZoneId.systemDefault()`), start inclusive, end exclusive:
  Mon–Thu 09:35–09:45, 12:05–12:30, 14:35–14:45, 16:35–16:45; Fri 09:05–09:15, 11:05–11:15; Sat/Sun none.
- Sheet Tracker General: install only inside a window; inside a window NO idle/touch check; flush must succeed.
- A Sheet Tracker install never *starts* after its window's end (re-read the clock right before committing).
- Emergency (any package): unchanged. Companion General (Hours Tracker, VNC Cast, Assimp): unchanged idle rule, in-app only. Manual buttons / Update All: unchanged.
- Background path installs Sheet Tracker only, never companions; never starts an activity (no confirm dialog, no relaunch).
- Old `resume.json` without `reopen` reads as `reopen = true`.
- No new runtime permission the user must grant by hand. Only manifest additions: `RECEIVE_BOOT_COMPLETED`.
- Edit code with Edit/Write tools; no python in Bash (project feedback).
- Verify `git branch --show-current` is `feat/update-windows` before every commit (shared checkout).

## Review Focus

1. Window closes while companion installs run first: the Sheet Tracker step must be postponed, not installed late (test in Task 2).
2. Someone is touching the tablet inside a window: Sheet Tracker General still installs; a companion General in the same tick still waits for idle (test in Task 2).
3. Alarm fires inside a window and reschedules: must schedule the *next* window, not the current one again (loop) (test in Task 1).
4. Time zone / clock change or reboot: next alarm is rescheduled from the new local time (wiring test in Task 5).
5. Background run while Sheet Tracker is open, or while a self install is already in flight: worker exits without installing (test in Task 5).

---

### Task 1: Window schedule (pure)

**Files:**
- Create: `app/src/main/java/com/kkc/sheettracker/update/UpdateWindows.kt`
- Test: `app/src/test/java/com/kkc/sheettracker/update/UpdateWindowsTest.kt`

**Interfaces:**
- Produces:
  - `internal data class UpdateWindow(val start: LocalTime, val end: LocalTime)`
  - `internal val UPDATE_WINDOWS: Map<DayOfWeek, List<UpdateWindow>>` (values from Global Constraints)
  - `internal data class WindowSpan(val start: ZonedDateTime, val end: ZonedDateTime)`
  - `internal fun isInUpdateWindow(now: ZonedDateTime): Boolean`
  - `internal fun currentUpdateWindowEnd(now: ZonedDateTime): ZonedDateTime?` (null when outside)
  - `internal fun upcomingUpdateWindow(now: ZonedDateTime, includeCurrent: Boolean): WindowSpan` — `includeCurrent = true` and inside a window → `WindowSpan(now, end)`; otherwise the next window starting strictly after `now` (search up to 8 days).

- [ ] **Step 1: Write failing tests** (use `ZoneId.of("America/Los_Angeles")`, helper `at(yyyy, mm, dd, hh, min)`; 2026-11-23 is a Monday, 2026-11-27 Friday)
  - `mondayBoundaries`: 09:34 false, 09:35 true, 09:44 true, 09:45 false; 12:29 true, 12:30 false; 14:35 true; 16:35 true, 16:45 false.
  - `fridayHasOnlyTwoWindows`: Fri 09:05 true, 11:14 true, 11:15 false, 12:05 false, 14:35 false.
  - `weekendNeverInWindow`: Sat/Sun 09:35 and 12:05 false.
  - `currentEndInsideAndNullOutside`: Mon 12:10 → end 12:30 same day; Mon 12:30 → null.
  - `upcomingIncludesCurrentOnlyWhenAsked`: Mon 09:40 includeCurrent=true → `WindowSpan(09:40, 09:45)`; includeCurrent=false → start Mon 12:05.
  - `upcomingAfterLastFridaySlotIsMonday`: Fri 11:20 → Mon 2026-11-30 09:35–09:45.
  - `upcomingAtExactStartWithoutCurrentSkipsIt`: Mon 09:35 includeCurrent=false → Mon 12:05 (guards the reschedule loop).
  - `dstFallBackDay`: 2026-11-01 (Sunday) has no window; Mon 2026-11-02 09:35 local is in window (offset -08:00).
- [ ] **Step 2: Run, expect FAIL** — `.\gradlew.bat :app:testDebugUnitTest --tests "com.kkc.sheettracker.update.UpdateWindowsTest"` → unresolved references.
- [ ] **Step 3: Implement** the interfaces above in `UpdateWindows.kt` with `java.time` only.
- [ ] **Step 4: Run, expect PASS** (same command).
- [ ] **Step 5: Commit** — `feat(update): break-time update window schedule`

### Task 2: In-app per-step gating

**Files:**
- Modify: `app/src/main/java/com/kkc/sheettracker/update/AutoUpdatePolicy.kt`
- Modify: `app/src/main/java/com/kkc/sheettracker/update/UpdateManager.kt` (`autoInstallTick` ~406, `launchAutoStep` ~535, provider fields ~387)
- Modify: `app/src/main/java/com/kkc/sheettracker/MainActivity.kt` (tick loop ~359–374)
- Test: `app/src/test/java/com/kkc/sheettracker/update/AutoUpdatePolicyTest.kt`, `AutoInstallWiringTest.kt`

**Interfaces:**
- Consumes: `isInUpdateWindow(ZonedDateTime)` (Task 1).
- Produces:
  - `internal fun mayAutoInstallStep(urgency: UpdateUrgency, isSelf: Boolean, idle: IdleSnapshot, inWindow: Boolean): Boolean` — EMERGENCY → true; isSelf → inWindow; else `isIdleForUpdate(idle)`.
  - `mayInstallSelfStep(selfUrgency: UpdateUrgency, flushFailed: List<String>, inWindow: Boolean): Boolean` (replaces the `idle: IdleSnapshot?` parameter) — EMERGENCY → true; GENERAL → `flushFailed.isEmpty() && inWindow`.
  - `internal class WindowEntryDetector { fun entered(inWindow: Boolean): Boolean }` — true when `inWindow` and the previous call was not in a window (first call inside counts).
  - `UpdateManager.autoInstallTick(idle: IdleSnapshot, inWindow: Boolean)`; `UpdateManager.inWindowProvider: () -> Boolean` (default `{ isInUpdateWindow(ZonedDateTime.now()) }`), read right before the Sheet Tracker step in `launchAutoStep`.
  - `shouldInstallNow` is removed (callers use `mayAutoInstallStep`); `batchUrgency` stays (overlay).

- [ ] **Step 1: Write failing tests** in `AutoUpdatePolicyTest` (replace the `shouldInstallNow` tests with `mayAutoInstallStep` equivalents; keep the `isIdleForUpdate` tests):
  - `selfGeneralInstallsInWindowEvenWhileTouched`: `mayAutoInstallStep(GENERAL, isSelf=true, snapshot(ACTIVE), inWindow=true)` true.
  - `selfGeneralWaitsOutsideWindowEvenWhenIdle`: `(GENERAL, true, snapshot(SYNC_PAUSED, msSinceInteraction=999_999), false)` false.
  - `companionGeneralKeepsIdleRuleInWindow`: `(GENERAL, false, snapshot(ACTIVE), true)` false; `(GENERAL, false, snapshot(DIMMED), false)` true.
  - `emergencyAlwaysInstalls`: `(EMERGENCY, true, snapshot(ACTIVE), false)` and `(EMERGENCY, false, snapshot(ACTIVE), false)` true.
  - `selfStepPostponedWhenWindowClosedDuringCompanions`: `mayInstallSelfStep(GENERAL, emptyList(), inWindow=false)` false; `(GENERAL, emptyList(), true)` true; `(GENERAL, listOf("clock-in"), true)` false; `(EMERGENCY, listOf("clock-in"), false)` true.
  - `windowEntryFiresOncePerWindow`: detector calls `false,true,true,false,true` → `false,true,false,false,true`.
  - In `AutoInstallWiringTest`: assert `UpdateManager.kt` source calls `mayAutoInstallStep(` inside `autoInstallTick` and `inWindowProvider` inside `launchAutoStep`; assert `MainActivity.kt` passes `isInUpdateWindow(` to `autoInstallTick(` and calls `checkForUpdates(checkSelf = true)` when the detector reports `entered`.
- [ ] **Step 2: Run, expect FAIL** — `.\gradlew.bat :app:testDebugUnitTest --tests "com.kkc.sheettracker.update.AutoUpdatePolicyTest" --tests "com.kkc.sheettracker.update.AutoInstallWiringTest"`.
- [ ] **Step 3: Implement.** In `autoInstallTick`, filter `steps` with `mayAutoInstallStep(urgencyByPackage[pkg] ?: GENERAL, pkg == activity.packageName, idle, inWindow)` after the retry filter; return if empty; `batch = batchUrgency(remaining)`. In `launchAutoStep` use `mayInstallSelfStep(run.urgencyByPackage[selfPkg] ?: GENERAL, flushFailed, inWindowProvider())`. In MainActivity's tick loop compute `val inWindow = isInUpdateWindow(ZonedDateTime.now())`, call the detector and `updateManager.checkForUpdates(checkSelf = true)` on entry, then `autoInstallTick(currentIdleSnapshot(), inWindow)`. Update the tick comment to the new rule. Remove `idleSnapshotProvider` if nothing else reads it.
- [ ] **Step 4: Run, expect PASS** (same command) plus the whole `com.kkc.sheettracker.update.*` package.
- [ ] **Step 5: Commit** — `feat(update): Sheet Tracker General installs only in update windows`

### Task 3: Resume snapshot `reopen` flag

**Files:**
- Modify: `app/src/main/java/com/kkc/sheettracker/update/ResumeStore.kt`, `AppUpdatedReceiver.kt`
- Test: `app/src/test/java/com/kkc/sheettracker/update/ResumeStoreTest.kt`

**Interfaces:**
- Produces: `data class ResumeSnapshot(val fromVersionCode: Long, val tab: String, val route: String, val reopen: Boolean = true)`; JSON key `"reopen"` (`optBoolean(KEY_REOPEN, true)`); `shouldRelaunchAfterUpdate(snapshot, installed)` = previous rule `&& snapshot.reopen`.

- [ ] **Step 1: Write failing tests:** `reopenRoundTrips` (write `reopen=false`, peek → false); `legacyFileWithoutReopenReadsTrue` (write raw `{"fromVersionCode":1,"tab":"jobs","route":"jobs"}`, peek → `reopen == true`); `noRelaunchWhenReopenFalse` (`shouldRelaunchAfterUpdate(ResumeSnapshot(1,"jobs","jobs",reopen=false), 2)` false; same with `true` → true).
- [ ] **Step 2: Run, expect FAIL** — `--tests "com.kkc.sheettracker.update.ResumeStoreTest"`.
- [ ] **Step 3: Implement** field, key, read/write, relaunch rule. `consume` is unchanged (still restores tab/route when the user opens the app).
- [ ] **Step 4: Run, expect PASS.**
- [ ] **Step 5: Commit** — `feat(update): resume snapshot can skip the post-update relaunch`

### Task 4: Extract Context-only self feed + install core

**Files:**
- Create: `app/src/main/java/com/kkc/sheettracker/update/SelfUpdateFeed.kt`
- Create: `app/src/main/java/com/kkc/sheettracker/update/SilentInstall.kt`
- Modify: `app/src/main/java/com/kkc/sheettracker/update/UpdateManager.kt` (`resolveUpdateDir` ~834, `computeSelfUpdateApk` ~861, `getApkInfo`/`getSelfApkInfo`/`getCurrentVersionCode`/`sha256Of`/`computeSha256`, `installApk` ~1028)
- Modify: wiring tests that grep `UpdateManager.kt` source for install details (`PackageInstallerSilentUpdateWiringTest`, `UpdateManagerCacheFilenameWiringTest`) to read the new file.

**Interfaces:**
- Produces:
  - `internal class SelfUpdateFeed(context: Context)` with `fun updateDirectory(debug: Boolean): File?` (same `UpdateDirectories.find` + `UpdateManagerPrefs`/`custom_update_path` rule), `fun newestCandidate(updateDir: File): SelfUpdateCandidate` (today's `computeSelfUpdateApk` logic incl. manifest read), `fun apkInfo(file: File): ApkInfo?`, `fun sha256Of(file: File): String`, `fun installedVersionCode(): Long`. Keeps the fingerprint caches. `SelfUpdateCandidate` moves here if private today.
  - `internal sealed class CommitOutcome { data class Committed(val sessionId: Int); data class AlreadyPending(val sessionId: Int); data class Failed(val message: String) }`
  - `internal fun commitSilentInstall(context: Context, apkFile: File, targetPackage: String, interactive: Boolean, background: Boolean, onSessionCreated: (Int) -> Unit): CommitOutcome` — blocking (call off the main thread): session-conflict check, cache copy `update_<name>`, SHA-256 re-check vs manifest, `USER_ACTION_NOT_REQUIRED` session, commit with PendingIntent to `PackageInstallReceiver` carrying `PackageInstallReceiver.EXTRA_BACKGROUND = background`, `InstallSessions.noteCommitted`.
  - `UpdateManager` keeps its public API and UI callbacks; `installApk` = permission check + `Thread { commitSilentInstall(...) }` + `runOnUiThread` mapping of the outcome to `onLaunched` / `onFailed` / toast exactly as today.

- [ ] **Step 1: Update the two wiring tests** to look for `USER_ACTION_NOT_REQUIRED`, `update_${apkFile.name}`, and the SHA-256 re-check in `SilentInstall.kt`; add an assertion that `UpdateManager.kt` calls `commitSilentInstall(`.
- [ ] **Step 2: Run, expect FAIL** — `--tests "com.kkc.sheettracker.update.PackageInstallerSilentUpdateWiringTest" --tests "com.kkc.sheettracker.update.UpdateManagerCacheFilenameWiringTest"`.
- [ ] **Step 3: Move the code** (behavior-preserving; no logic changes).
- [ ] **Step 4: Run** the whole `com.kkc.sheettracker.update.*` test package and `.\gradlew.bat :app:compileDebugKotlin` → PASS.
- [ ] **Step 5: Commit** — `refactor(update): extract self feed and install core from UpdateManager`

### Task 5: Background window alarm + worker

**Files:**
- Modify: `app/build.gradle.kts` — add `implementation("androidx.work:work-runtime-ktx:2.10.5")` (any newer stable that resolves is fine).
- Create: `app/src/main/java/com/kkc/sheettracker/update/UpdateWindowScheduler.kt`
- Create: `app/src/main/java/com/kkc/sheettracker/update/UpdateWindowReceiver.kt`
- Create: `app/src/main/java/com/kkc/sheettracker/update/BackgroundSelfUpdateWorker.kt`
- Create: `app/src/main/java/com/kkc/sheettracker/update/BackgroundUpdatePolicy.kt`
- Create: `app/src/debug/java/com/kkc/sheettracker/update/DebugUpdateWindowReceiver.kt` + `app/src/debug/AndroidManifest.xml`
- Modify: `AndroidManifest.xml`, `KKCApplication.kt` (`onCreate`), `MainActivity.kt` (`onStart`/`onStop` ~766/785), `PackageInstallReceiver.kt`
- Test: `app/src/test/java/com/kkc/sheettracker/update/BackgroundUpdatePolicyTest.kt`, `BackgroundUpdateWiringTest.kt`

**Interfaces:**
- Consumes: `upcomingUpdateWindow`, `isInUpdateWindow`, `currentUpdateWindowEnd` (Task 1); `ResumeSnapshot.reopen` (Task 3); `SelfUpdateFeed`, `commitSilentInstall` (Task 4); `PreInstallFlush.runAll()`, `SelfInstallInFlight`, `ResumeContext.snapshot(...)`, `formatInstallLogLine`, `appendInstallLog`.
- Produces:
  - `object AppForeground { @Volatile var activityStarted: Boolean }` (in `BackgroundUpdatePolicy.kt`), set true/false in `MainActivity.onStart`/`onStop`.
  - `internal enum class BackgroundSkip { ACTIVITY_STARTED, INSTALL_IN_FLIGHT, OUTSIDE_WINDOW }` and `internal fun backgroundPreCheck(activityStarted: Boolean, selfInstallInFlight: Boolean, inWindow: Boolean, ignoreWindow: Boolean): BackgroundSkip?` (null = proceed; order: activity, in-flight, window).
  - `object UpdateWindowScheduler { fun scheduleNext(context: Context, includeCurrent: Boolean) }` — `AlarmManager.setWindow(RTC_WAKEUP, span.start, span.end - span.start, pi)`; one PendingIntent (request code 0, `FLAG_UPDATE_CURRENT or FLAG_IMMUTABLE`) to `UpdateWindowReceiver` with action `ACTION_UPDATE_WINDOW = "com.kkc.sheettracker.ACTION_UPDATE_WINDOW"`, so a reschedule replaces the old alarm.
  - `UpdateWindowReceiver` (exported=false): `ACTION_UPDATE_WINDOW` → `scheduleNext(includeCurrent=false)` then enqueue worker; `BOOT_COMPLETED`, `TIME_SET`, `TIMEZONE_CHANGED` → `scheduleNext(includeCurrent=true)`.
  - `BackgroundSelfUpdateWorker : CoroutineWorker`, unique name `"background-self-update"`, `ExistingWorkPolicy.KEEP`, `setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)`, input `KEY_IGNORE_WINDOW = "ignoreWindow"`; `companion fun enqueue(context: Context, ignoreWindow: Boolean = false)`. Steps: `backgroundPreCheck` → skip (AppLog only) / feed scan (`SelfUpdateFeed`, debug flag from `ApplicationInfo.FLAG_DEBUGGABLE`), nothing newer than installed → done / urgency from candidate (Emergency or General both install here) / `canRequestPackageInstalls()` false → AppLog, done / `PreInstallFlush.runAll()` non-empty → install-log `postponed`, done / re-check window (unless ignoreWindow) / `SelfInstallInFlight.markStarted()`, write `ResumeContext.snapshot(BuildConfig.VERSION_CODE.toLong()).copy(reopen = false)` / `commitSilentInstall(…, interactive = false, background = true)`; `Failed` → clear resume + flag, install-log `failed`. Always `Result.success()` (no WorkManager retries; the next window is the retry). Install-log dir/tablet id: same rule as `UpdateManager.logInstallResult` (apps dir = feed dir's parent named `apps`; tablet id = `tablet_id` from the SharedPreferences MainActivity reads it from).
  - `PackageInstallReceiver.EXTRA_BACKGROUND = "com.kkc.sheettracker.EXTRA_BACKGROUND"`: on `STATUS_PENDING_USER_ACTION` with it true → do NOT start the confirm intent; abandon the session, `SelfInstallInFlight.clear()`, clear resume file, AppLog warning, install-log `failed` ("needs user confirmation"). Without the extra: today's behavior.
  - Manifest: `RECEIVE_BOOT_COMPLETED`; `UpdateWindowReceiver` with intent-filter `BOOT_COMPLETED`, `TIME_SET`, `TIMEZONE_CHANGED` (its own action reaches it by explicit PendingIntent).
  - Debug-only exported `DebugUpdateWindowReceiver`, action `com.kkc.sheettracker.DEBUG_RUN_BACKGROUND_UPDATE` → `BackgroundSelfUpdateWorker.enqueue(context, ignoreWindow = true)`.
  - `KKCApplication.onCreate`: `UpdateWindowScheduler.scheduleNext(this, includeCurrent = true)`.

- [ ] **Step 1: Write failing tests.** `BackgroundUpdatePolicyTest`: `activityStartedWins` (`backgroundPreCheck(true, true, false, false)` = ACTIVITY_STARTED); `inFlightSkips` (`(false, true, true, false)` = INSTALL_IN_FLIGHT); `outsideWindowSkips` (`(false, false, false, false)` = OUTSIDE_WINDOW); `ignoreWindowProceeds` (`(false, false, false, true)` null); `inWindowProceeds` (`(false, false, true, false)` null). `BackgroundUpdateWiringTest` (source/manifest text checks like the existing wiring tests): manifest declares `RECEIVE_BOOT_COMPLETED` and `UpdateWindowReceiver` with `BOOT_COMPLETED`, `TIME_SET`, `TIMEZONE_CHANGED`; receiver source calls `scheduleNext(context, includeCurrent = false)` for `ACTION_UPDATE_WINDOW`; `KKCApplication.kt` calls `UpdateWindowScheduler.scheduleNext(`; worker source writes `reopen = false` and passes `background = true`; `PackageInstallReceiver.kt` checks `EXTRA_BACKGROUND` before `startActivity`; `MainActivity.kt` sets `AppForeground.activityStarted` in both `onStart` and `onStop`; debug receiver only exists under `src/debug`.
- [ ] **Step 2: Run, expect FAIL** — `--tests "com.kkc.sheettracker.update.BackgroundUpdatePolicyTest" --tests "com.kkc.sheettracker.update.BackgroundUpdateWiringTest"`.
- [ ] **Step 3: Implement** the interfaces above.
- [ ] **Step 4: Run, expect PASS**, plus `.\gradlew.bat :app:testDebugUnitTest` (whole suite; the known off-device `PdfMarkup` MotionEvent failure is env-only) and `.\gradlew.bat assembleDebug`.
- [ ] **Step 5: Commit** — `feat(update): background Sheet Tracker update in break windows`

### Task 6: On-tablet gate (human + adb)

Proves the main risk: silent self-install from a background worker on the shop tablets' Android version. Nothing ships until this passes.

- [ ] **Step 1:** `adb shell getprop ro.build.version.release` on one connected tablet; record it.
- [ ] **Step 2:** Install the Task 5 debug build (`adb install -r app\build\outputs\apk\debug\app-debug.apk`), open it once, then bump `versionCode` locally (do not commit), `assembleDebug` again, and copy that APK into the tablet's debug feed folder (`Ready Jobs/.Testing_Updates`). Revert the bump.
- [ ] **Step 3:** Open Hours Tracker (or press Home) so Sheet Tracker is in the background. Run `adb shell am broadcast -a com.kkc.sheettracker.DEBUG_RUN_BACKGROUND_UPDATE -p com.kkc.sheettracker`.
- [ ] **Step 4:** Expected: within ~1 min `adb shell dumpsys package com.kkc.sheettracker | findstr versionCode` shows the bumped code; no installer dialog and no Sheet Tracker window appeared (ask the user to watch the screen); logcat (`adb logcat -s UpdateManager BackgroundSelfUpdate PackageInstallReceiver`) shows the commit. Opening Sheet Tracker afterwards lands on the screen it was left on.
- [ ] **Step 5:** Repeat with the screen off. If either case needs user confirmation or does nothing, STOP and report to the user with the logcat lines before Task 7.

### Task 7: Docs + release build

**Files:**
- Modify: `CLAUDE.md` ("Auto-update (General / Emergency)" section)

- [ ] **Step 1:** In CLAUDE.md replace "General waits for idle (…)" for Sheet Tracker with: Sheet Tracker General installs only in update windows (list them, `UpdateWindows.kt`), no idle check inside a window, never started after a window's end; companions keep the idle rule; background path = `UpdateWindowScheduler` (`setWindow`, rescheduled on app start/boot/time/zone change) → `UpdateWindowReceiver` → `BackgroundSelfUpdateWorker` (Sheet Tracker only, resume `reopen=false`, background `PENDING_USER_ACTION` abandoned); debug trigger broadcast.
- [ ] **Step 2:** `.\gradlew.bat :app:testDebugUnitTest` and `.\gradlew.bat assembleRelease` → BUILD SUCCESSFUL (only the known env-only PdfMarkup failure allowed).
- [ ] **Step 3: Commit** — `docs: Sheet Tracker update windows`
