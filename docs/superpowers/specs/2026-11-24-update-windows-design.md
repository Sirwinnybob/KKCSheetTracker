# Sheet Tracker update windows — design

Date: 2026-11-24. Status: draft for approval.

## Why

Floor workers get Sheet Tracker General updates "in their face". Today a General update installs after
5 minutes without a touch (`IDLE_FALLBACK_MS`, or the idle power-save timeout, default 300 s). A worker
reading a sheet while cutting does not touch the tablet for 5+ minutes, so the app replaces itself
mid-work. Fix: Sheet Tracker General updates install only during break windows.

## Rules

Windows, tablet local time (`ZoneId.systemDefault()`, DST handled by java.time):

| Days | Windows |
|---|---|
| Mon–Thu | 9:35–9:45, 12:05–12:30, 14:35–14:45, 16:35–16:45 |
| Fri | 9:05–9:15, 11:05–11:15 |
| Sat, Sun | none |

Breaks are 9:30–9:45, 12:00–12:30, 14:30–14:45 (user). 16:35 and the Friday slots got 10 min (my call;
user may lengthen).

- **Sheet Tracker, General:** installs only inside a window. Inside a window there is NO idle/touch
  check (it is break time). Pre-install flush must still succeed, else wait for the next window.
- **Any package, Emergency:** unchanged — installs on the next tick, any time.
- **Hours Tracker, VNC, Assimp, General:** unchanged (idle rule, only while Sheet Tracker is started).
- **Manual update button / Update All:** unchanged (a person chose it).
- A window missed entirely (tablet off, update published after it closed) is skipped; next window.
- A Sheet Tracker install never *starts* after its window's end. One already committed may finish.

## Goals / non-goals / anti-goals

- Goal: Sheet Tracker General updates happen at the listed times, also when Sheet Tracker is not the
  app on screen (behind Hours Tracker, screen off, process dead).
- Non-goals: editing the schedule in Settings; holiday calendar; background updates of companion apps;
  showing the next window in the UI.
- Anti-goals: a General update replacing Sheet Tracker outside a window; Sheet Tracker popping up over
  another app (e.g. Hours Tracker) after a background update; a per-tablet manual settings step.

## Approaches (user picked 1)

1. **Inexact windowed alarm + WorkManager job (picked).** `AlarmManager.setWindow` at each window start
   with the window's length (API 31+ stretches windows < 10 min to 10 min, which matches). Receiver
   enqueues an expedited WorkManager job that installs. No special permission. Risk: unplugged tablet in
   Doze can slip past the window; that slot is skipped.
2. Exact alarms — to the minute and Doze-proof, but needs "Alarms & reminders" granted by hand on every
   Android 14+ tablet; a missed tablet never updates.
3. Periodic WorkManager every 15 min — drifts, misses 10-min windows. Rejected.

## Design

### 1. `update/UpdateWindows.kt` (pure)
- Hard-coded schedule table (day-of-week → list of `LocalTime` start/end).
- `isInUpdateWindow(now: ZonedDateTime): Boolean` (start inclusive, end exclusive).
- `currentWindowEnd(now): ZonedDateTime?`, `nextWindowStart(now): ZonedDateTime` (searches up to 7 days).
- Unit tests: each boundary, Friday, weekend, Monday-after-Friday next window, DST change days.

### 2. Policy (`AutoUpdatePolicy.kt`, `UpdateManager.autoInstallTick`)
- The tick gets `inWindow` alongside `IdleSnapshot`.
- Steps for an auto run: companions follow today's rule; the Sheet Tracker step is included only if its
  urgency is Emergency, or it is General and `inWindow`.
- Gating becomes per-step: Emergency anything → run now; companions General → existing idle rule;
  Sheet Tracker General → `inWindow` (no idle check). Each step is filtered by its own rule, so in a
  window with someone touching the tablet the run is just the Sheet Tracker step; companions stay
  exactly as today (my call: user said they "remain as they are now").
- `mayInstallSelfStep(GENERAL, …)` = flush clean AND still in window (re-read the clock right before
  the install, since companion installs may have taken minutes). Idle no longer matters there.
- On entering a window (first tick inside it), trigger `checkForUpdates(checkSelf = true)` once so an APK
  published after the last 20-min scan is seen without waiting.

### 3. Background path (Sheet Tracker not started)
- `UpdateWindowScheduler.scheduleNext(context)`: one `setWindow(RTC_WAKEUP, start, end - start,
  PendingIntent → UpdateWindowReceiver)` for `nextWindowStart(now)`. Called from `Application.onCreate`,
  after every alarm fires, and from a receiver for `BOOT_COMPLETED`, `MY_PACKAGE_REPLACED`,
  `TIME_SET`, `TIMEZONE_CHANGED` (adds `RECEIVE_BOOT_COMPLETED`).
- `UpdateWindowReceiver`: reschedule next, then enqueue unique expedited `BackgroundSelfUpdateWorker`
  (`ExistingWorkPolicy.KEEP`, `OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST`). New dependency:
  `androidx.work:work-runtime-ktx`.
- Worker (Sheet Tracker only, never companions):
  1. If `MainActivity` is started → exit (the in-app tick owns it).
  2. Not in a window any more → exit.
  3. Scan the self feed (same `UpdateDirectories` / `readFeedManifest` / `verifyApk` / urgency rules).
     Nothing newer → exit.
  4. `canRequestPackageInstalls()` false → log, exit.
  5. Run `PreInstallFlush.runAll()` (hooks exist only if the process was alive). Failure → log
     `postponed` to install-log, exit.
  6. Re-check window, write the resume file with `reopen = false`, raise `SelfInstallInFlight`, commit a
     non-interactive session. Log result to install-log like the auto path (`urgency: General`).
- Shared install core: extract the Context-only part of `UpdateManager.installApk` (session conflict
  check, cache copy, SHA-256 re-check, `USER_ACTION_NOT_REQUIRED` session, commit) into a function both
  `UpdateManager` and the worker call. UpdateManager keeps its UI callbacks around it.
- `PackageInstallReceiver`: a background-worker session that comes back `STATUS_PENDING_USER_ACTION`
  is abandoned and logged as failed — never start the confirm activity from the background.

### 4. No pop-up after a background install
- `ResumeSnapshot` gains `reopen: Boolean` (missing in old files = `true`).
- `AppUpdatedReceiver` relaunches only when `reopen` is true. Foreground auto/manual installs write
  `true` (today's behavior); the background worker writes `false`. `consume` still restores tab/route
  when the user next opens Sheet Tracker.

### 5. Docs + tests
- `CLAUDE.md` "Auto-update" section: replace the General-idle rule for Sheet Tracker with the windows.
- Tests: `UpdateWindowsTest`; policy tests for per-step gating and `mayInstallSelfStep`; wiring tests for
  manifest receivers/permission, worker enqueue, and `reopen` handling (old resume.json without the field).

## Constraints / risks
- **Unverified:** silent self-install (`USER_ACTION_NOT_REQUIRED`) from a background worker on the shop
  tablets' Android version. First plan task verifies it on one tablet before building the rest.
- Background process start runs `Application.onCreate`; anything heavy there runs at window time too.
- Bootstrap: the build with this feature itself installs under the old idle rule.

## Left to the builder
- Exact file/class names, WorkManager wiring details, how "MainActivity is started" is exposed (a
  process-wide flag set in onStart/onStop is fine).
- Log wording.
