# Auto-update: on-tablet checklist

For the owner, on a real tablet. Nothing here was verified off-device. Spec:
`docs/superpowers/specs/2026-11-12-auto-update-design.md`. Use one test tablet first, then repeat step 8 on each model.

Feed: `Y:\Ready Jobs\.appupdates\apps`. Per-tablet log: `Y:\Ready Jobs\.appupdates\<tabletId>\install-log.ndjson`.

1. **Bootstrap (one manual install per tablet).** Tablets on the old build cannot self-update to this build.
   Build a signed release (`.\gradlew.bat :app:assembleRelease`, needs `keystore.properties`) and install it with
   `adb install -r` or the old update button. After this build every later update is automatic.

2. **"Appear on top" prompt.** Open the new build. Expect the dialog "Reopen after updates" with "Open settings" and
   "Not now". "Open settings" must land on the "Appear on top" screen for Sheet Tracker; grant it. Reopen the app:
   the dialog must not return. Separately, tap "Not now" on a tablet where it is still ungranted: the app keeps
   working and the dialog comes back no sooner than a day later. On a tablet with no Syncthing API key, the
   "Syncthing API Key Required" dialog shows first and this prompt appears only after it is closed. Swiping the
   app away while the prompt is open (no answer) must not spend the day: it asks again on the next open.

3. **Publish a General test build.** Bump `versionCode`, then `.\deploy_update.ps1 -Update General`.
   Expect `manifest.json` to show the new `versionCode` and `"update": "General"`. `minRequiredVersionCode` is 0
   when the previous entry had no `update` marker (legacy entry from the old publisher, or none), and carried
   forward unchanged only when the previous entry had the marker. Before that first publish, legacy entries
   (`min == version`, no marker) must NOT trigger an Emergency install of any companion app on this tablet:
   the first publish after this ships is General for every app.

4. **General on an idle tablet.** Leave the tablet untouched until the screen dims (idle power-save on) or for
   5 minutes (idle power-save off). Expect: no overlay, silent install, app reopens by itself on the same screen.
   Companion apps (Assimp, Hours Tracker, VNC Cast) already on the tablet update first. Note: idle detection sees
   taps, scrolling/drags and key presses in the main window, but nothing inside a dialog, so a dialog open for
   5+ minutes counts as idle.

5. **General while in use.** Publish another General build and keep using the tablet. Expect nothing to happen
   until it goes idle. Include one long continuous scroll (finger never lifted) of 5+ minutes or steady typing
   on a hardware keyboard: neither may count as idle.

6. **Publish an Emergency test build** (`.\deploy_update.ps1 -Update Emergency`; manifest `minRequiredVersionCode`
   equals `versionCode`, `"update": "Emergency"`) while the tablet is in use, ideally with a PDF open in the viewer
   with fresh markup. Expect within about 5 s a blocking "Installing emergency update" overlay for about 3 s; it
   disappears once the first install is committed (never longer than 60 s), then the install, then the relaunch.
   Confirm the markup was saved. Repeat once with an app dialog already open (e.g. a job's delivery schedule or
   the clock-out dialog): the overlay must cover that dialog too, Back and taps must do nothing, and the system
   bars must stay hidden.

7. **Relaunch lands on the same screen.** Before each update note the tab, job, sheet and mix (and any open
   viewer). After the relaunch it must be the same tab and route. Zoom, scroll, page offset and drafts are not
   restored (by design). Also confirm `resume.json` (app-private `filesDir`) is gone after the relaunch.
   - **Legacy single-stack host restores the route.** Production tablets use `LegacySingleStackNavigation` by
     default: run this check on it (not only the multi-stack host) with a deep Jobs screen open, and confirm the
     same job/sheet screen comes back.
   - **Missing job.** Open a job, let an update install, and remove/archive that job folder before the relaunch
     (for example archive it from another tablet while this one is idle). Expect the Jobs tab root, no crash; logcat `resume_job_missing`.
   - Manual self-updates (the update button and the Sheet Tracker step of Update All) also write the resume
     file once the install permission is granted: after one, the app comes back on the same screen. Rotating
     the tablet (activity recreation) during the install must not consume the file early.

8. **Android background-launch exemption.** The relaunch is a background activity start from
   `AppUpdatedReceiver`, allowed by `SYSTEM_ALERT_WINDOW`. Android 15+ narrows this. Confirm per model that the
   app reopens itself after an update: SM-T738U, SM-X800, SM-X808U (record Android version for each). If a model
   does not reopen, the update still installs and the user taps the icon; the resume file is still honored on
   that launch.

9. **install-log.ndjson.** Expect one line per attempt, for example
   `{"timestamp":"...","packageName":"com.kkc.sheettracker","result":"success","versionCode":123,"urgency":"EMERGENCY"}`.
   Failures have `"result":"failed"` and an `error`. Companion apps should log `success`. Sheet Tracker replaces
   its own process, so note whether its own success line appears. Prior-format lines (no `versionCode`/`urgency`)
   from the manual button are expected to remain. A General run postponed because a save hook failed logs
   `"result":"postponed"` with `"error":"pre-install flush failed: <hook names>"`.

10. **Failure path (wrong hash).** Publish a build, then edit that package's `sha256` in `manifest.json` to a wrong
    value (same `versionCode`). Expect: nothing installs; no new success line; no `resume.json` left behind;
    logcat shows "SHA-256 does not match manifest". Restore the correct hash and confirm the next scan installs.
    (The copy made in the app cache is hashed again before the install session, so a bad copy also fails.)
    During an Update All or auto run, a result from an older leftover install session must not advance or fail
    the current step (logcat logs and ignores it). Only an unattended (auto) install reuses a pending session,
    and only one this app process committed itself; a manual install always starts a fresh session, so a confirm
    dialog pushed to the background shows again on the next manual try. An auto step whose confirm dialog is
    left open times out after 10 minutes, abandons its session (its late "aborted" result is ignored), and the
    next run starts a fresh session with a fresh dialog.
    Also test a failed install itself if you can (for example a corrupt-signature APK or cancelling the confirm
    dialog): expect one toast, a `"result":"failed"` log line, no resume file. Then switch to Hours Tracker and
    back a few times: no retry, no overlay, no new toast. The same version is retried once per 20 minutes (each
    retry logged, no toast); publishing a newer version retries at once.

11. **Unconfirmed items to record.** Do Hours Tracker, VNC Cast and Assimp (first installed another way) install
    silently, or does the system confirm dialog appear once? Silent install needs Android 12+ and Sheet Tracker
    as installer of record. Does a missing/unreadable `manifest.json` fall back to General with no hash check?
