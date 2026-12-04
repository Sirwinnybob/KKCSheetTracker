# Dashboard loaded-program preview — design

Date: 2026-12-04. Status: approved by the user in chat ("commit all work first then start").

## Intent
A Working-now dashboard card for a file loaded on a CNC should show a picture even when no sheet
thumbnail exists. The picture is the Xilog Viewer's top view of the machined material (2.5D
material layer), toolpath lines hidden. Why: unmatched loaded programs are text only today.

## Goals / non-goals
- Goals: image on (a) unmatched loaded cards (`CncDashboardRow.Unknown`) and (b) matched cards that
  have a machine pill but whose sidecar thumbnail and PDF render both fail. Small payload. Zero
  regression: any failure leaves the card exactly as it is today.
- Non-goals: gestures/taps on the image, toolpath overlay, disk cache, changing card tap behavior,
  previews for cards with no machine loaded.
- Anti-goal: a dashboard that polls multi-MB material grids on every status refresh.

## Approaches considered
- A. Tablet downloads the material depth grid and renders it (existing `XilogTopViewClient` +
  `materialTexture`). No server change, but MB payloads and CPU per card.
- B. Tablet renders to a disk-cached bitmap. More code, invalidation problems.
- C. Embed `XilogPreviewPane`. Interactive and heavy, fights the scrolling row.
- **Chosen (user): server renders a small PNG, tablet fetches it; A is the fallback** when the
  service predates the endpoint (404/405) or the PNG fails.

## Design
Three parts, one contract.

1. Renderer — `C:\Scripts\PGM_Sorting\winxiso-rs`, `xilog-viewer --top-preview-png <program> <root>
   <out.png> <maxEdge> <light|dark> [toolTable]`. Same stock computation as `--top-preview --material`,
   same shading as the tablet's `materialTexture` (upper-left hill shade, palette board/edge/through).
   Downsampled so the longest edge <= maxEdge. PNG is encoded in-crate with `flate2` (already a
   dependency of the `gui` feature); no new crates.
2. Mix Service — `C:\Scripts\PGM_BCR_Loader\mix_service`.
   - `GET /jobs/{job}/materials/{material}/pgms/{pgm}/top-preview.png?w=480&theme=light|dark`
     -> `image/png`, `ETag` = sha1(pgm mtime+size, w, theme, viewer path), `Cache-Control: no-cache`,
     honors `If-None-Match` (304). `w` is clamped to 128..1024. Uses the existing preview lock and
     12 s timeout; same error JSON/status codes as `top-preview`.
   - `GET /jobs/{job}/pgm-locate?program=NAME` -> `{ok, job, matches:[{material, pgm}]}`; matches the
     PGM stem case-insensitively across the job's materials. 404 when none.
3. Tablet — `LoadedProgramPreview` composable in the card's image slot. Flow: locate material (one
   call, cached) -> `GET top-preview.png` -> decode. On 404/405/unsupported -> fall back to
   `materialLayer=true` + `materialTexture` drawn as a static `Image`. Any other failure -> no image.
   In-memory LRU cache keyed machine+job+material+program+ETag; refetch only when the loaded program
   changes. Matched cards: job folder from the sheet ref, material from `item.materialName`, program
   from the loaded name (still located by `pgm-locate` when the material name does not match).
   Unmatched cards: job folder from the machine status path/`jobFolder`, program from the name.

## Risks
- Both CNC PCs need the new Xilog Viewer and Mix Service. Until deployed, tablets use fallback A.
  The user states CNCs may be updated while running.
- Texture orientation/back-face mirroring must match the interactive canvas. Verify against it.

## Left to the builder
PNG scale/downsample filter, LRU size, exact ETag recipe, test fixtures.
