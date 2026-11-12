# Auto-update with General / Emergency deploys — design

Date: 2026-11-12. Status: draft for approval. Nothing built yet.

## Intent

Shop tablets update themselves. Today each tablet shows an update button that someone has to press, and an
urgent fix means walking the shop and installing on every tablet by hand. The owner wants to publish with
`deploy_update.ps1`, pick **General** or **Emergency**, and have tablets do the rest. After a Sheet Tracker
update the app reopens where the user was.

## Goals

- Tablets install updates for every app in `UpdateManager.externalApps` (Assimp, Hours Tracker, VNC Cast)
  plus Sheet Tracker itself. Only apps already installed on that tablet are updated; nothing is freshly installed.
- **General:** waits until the tablet is idle, then installs. The user never sees it.
- **Emergency:** installs on the tablet's next update check regardless of activity.
- Checks happen when the app opens and on the existing foreground rescan (`UPDATE_RESCAN_INTERVAL_MS`).
  No background service, no checks while the app is closed. (Owner's call.)
- After a Sheet Tracker self-update the app relaunches by itself and returns to the previous place.
- One-time prompt asks the user to grant "Appear on top" (`SYSTEM_ALERT_WINDOW`) so relaunch works.
  It appears on the first launch of the first build that contains this feature. (Owner approved the permission.)

## Non-goals

- Silent updates while the app is closed or the tablet is asleep.
- Device-owner / MDM enrollment. The old updater agent failed with "not device owner"; this design does not revive it.
- Restoring zoom, scroll position, text drafts or unsaved ink. (My call, see below.)
- Rollback or downgrades. The publisher already refuses older versions and `allowDowngrade` stays false.
- Staged rollouts per tablet. `rolloutChannel` stays `stable`.

## Anti-goals (failure even if it "works")

- An update that silently loses PDF markup, a punch, or any unsaved edit.
- A General update that interrupts someone actively working.
- A relaunch that drops a user onto a stale screen days later (the resume file has no timer, so the version
  check and delete-on-use rules below carry this).
- Emergency flag that cannot be undone or that makes every future publish urgent.

## How urgency travels

`Y:\Ready Jobs\.appupdates\apps\manifest.json` already has one entry per package with `versionCode` and
`minRequiredVersionCode`. Today the publisher sets `minRequiredVersionCode = versionCode` on every publish and
no tablet reads the manifest (tablets scan the package folder for APKs). New meaning:

- `deploy_update.ps1` gets `-Update General|Emergency` (default `General`) and passes it to
  `tools\publish_app_update.ps1`.
- **Emergency:** `minRequiredVersionCode = versionCode`.
- **General:** `minRequiredVersionCode` is carried forward from the previous manifest entry for that package
  (or 0 if none), so an earlier unapplied emergency still counts as an emergency for tablets that missed it.
- Tablet rule, per package: installed `< minRequiredVersionCode` means Emergency; else installed `< versionCode`
  means General; else nothing.
- Tablets read the manifest in addition to scanning the folder, and check the APK's SHA-256 against it before
  installing. Manifest missing or unreadable: treat as General, skip the hash check (today's behavior).
- The publish script is canonical in this repo and copied into the other three app repos
  (Hours Tracker, VNC Cast, Assimp). All four copies get the same change in the same session.
  `deploy_update.ps1` is copied likewise.

## Tablet behavior

Runs only while Sheet Tracker is in the foreground, inside `UpdateManager`, on top of the uncommitted
`PackageInstaller` silent-install work.

1. Scan finds pending updates and classifies each as General or Emergency.
2. **Emergency present:** flush pending saves, show a non-dismissable "Installing emergency update" overlay for
   about 3 seconds, then install. (My call: the owner did not say what users should see.)
3. **General only:** install once idle. Idle means `IdleActivityTracker.phase` is not `ACTIVE`. If idle
   power-save is disabled in settings, use a 5-minute no-touch timer instead. (My call.)
4. Order: external apps first, Sheet Tracker last (existing Update All order). External app installs do not
   kill Sheet Tracker, so they need no restore. If the tablet is in the Emergency path, the whole batch goes
   immediately; a General batch waits as one unit.
5. Failures: log, toast once, retry on the next scan. Never loop faster than the scan interval.
6. Results append to the existing per-tablet `.appupdates\<tabletId>\install-log.ndjson` so the owner can see
   which tablets updated. (My call; format already exists.)

## Restore after self-update

- Before committing the Sheet Tracker install, write `resume.json` to app-private storage: the version code
  being replaced, active bottom-nav tab, and that tab's current route with its arguments (job, sheet, mix
  identifiers). The app has
  one `NavHost` per tab (`jobs`, `search`, `settings`, `standards`, `supply`, `archive`, `hours`); the builder
  decides how to capture and replay each.
- A `MY_PACKAGE_REPLACED` receiver reads it and launches `MainActivity`. Background activity start is allowed
  because the app holds `SYSTEM_ALERT_WINDOW`. Without that permission the update still installs and the user
  taps the icon; the file is still honored on that launch.
- The file never expires (owner's call). Staleness is prevented differently: the file is written only right
  before an install, deleted if that install fails, and `MainActivity` deletes it on the first launch after
  reading it. It is honored only when the installed version code is greater than the stored one, i.e. an update
  really happened. A file left over from an update that never landed is discarded, not replayed.
- Depth: same tab, same screen, same job/sheet/mix. Not zoom, scroll, page offset or drafts. (My call, cheap and
  predictable; can deepen later.)
- If an id in the file no longer exists, fall back to the tab root.

## Permission prompt

First launch of the first build with this feature, when `Settings.canDrawOverlays()` is false: dialog explaining
why, button to `ACTION_MANAGE_OVERLAY_PERMISSION`, and "Not now". Declining never blocks updates. Re-ask at most
once a day until granted. (Re-ask cadence is my call.)

## Constraints and known limits

- **Bootstrap:** tablets running today's build use the old button + system installer. The first deploy of this
  feature still needs one manual update per tablet. After that it is automatic.
- Silent install needs Android 12+ and Sheet Tracker as installer of record. Apps first installed another way
  (Hours Tracker, VNC Cast, Assimp) may show the system confirm dialog once; `PackageInstallReceiver` already
  launches it as a fallback. Verify on real tablets; unconfirmed.
- Emergency while someone is mid-task still installs. The 3-second overlay and the save flush are the only
  mitigation. That is the owner's stated trade-off.
- Existing manual buttons stay, as a fallback.

## Left to the builder

- Exact save-flush hook (viewer ink, punches, mix edits) and which stores need it.
- Manifest reader and its tolerance for malformed JSON.
- Test seams: classification rule, idle gate, resume file expiry, publish-script manifest output (the
  `tools\tests` folder exists for the script).
- Whether the overlay is a Compose dialog or a window; keep it above all screens including the viewer.
