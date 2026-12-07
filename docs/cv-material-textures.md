# Cabinet Vision material textures

The sheet Code viewer, door previews, and Wing viewer use the global library at
`<Ready Jobs>/.metadata/material_texture_library/manifest.json` (schema version 2).
`tools/cv-material-sync` publishes it from CVData and the Cabinet Vision Graphics directory.
Windows Task Scheduler runs **KKC CV Material Sync** at logon and every 15 minutes on the
Cabinet Vision PC. The app reads Ready Jobs through its existing local Syncthing folder.
Door and Wing previews can also read the original CV Cutlist Query library for older material
references during the transition.

Each top-level Material Manager folder with images gets a ZIP of JPEG XL images. The manifest
includes the full folder path, material ID, and layer assignments. Images shared by materials
in one category occupy one entry. ZIP paths are versioned by their contents, so an update
publishes the affected ZIPs before replacing the manifest. Prior ZIPs remain available during
delivery. The encoder reuses verified local images when source bytes are unchanged.

The Code viewer uses `.metadata/material_mappings.json` to match CNC stock names to Cabinet Vision
names. It uses the front or back face as shown in the viewer, aligns the grain with the long edge
of the sheet, and samples in sheet coordinates so the texture stays aligned while zooming. The
viewer keeps the texture at the same scale while paging through the same material. Recesses show
solid plywood in a light or dark tone chosen for contrast with the material. Through-cuts open
to the canvas behind the sheet. Ambiguous names and
stock without an available texture use the shaded preview.

## Windows task

From the repository root, run `powershell -File tools/cv-material-sync/install-task.ps1` on the
Cabinet Vision PC. The installer defaults to the CV price sync's connection configuration and the
CV 2026 Graphics directory. Use `-Config` and `-Graphics` to select other paths. The connection
configuration remains on the PC. `Start-ScheduledTask -TaskName 'KKC CV Material Sync'` requests an
immediate refresh. Check `%LOCALAPPDATA%\KKC\CV Material Sync\sync.log` for the result.

Each run also mirrors `C:\Scripts\PGM_Sorting\material_mappings.json` to the Ready Jobs
`.metadata` directory. Use `-Mappings` to specify another PGM Sorting file. The task
publishes a changed mapping atomically and keeps the shared copy if the source is missing
or invalid. Mapping refresh can succeed even when Cabinet Vision is unavailable.

Published `parts[].materialId` joins a door component to `materials[].id`, then its face layer
(`typeId: 1`) to `textures[].id`. Legacy exports without an ID may use a unique exact material
name, ignoring case and surrounding whitespace. A published but unknown ID is not guessed by name.
Each visible member/panel uses its own component material, including multi-panel and sloped doors.

Texture entries provide the relative JXL `file`, `sha256`, `worldWidthMm`, `worldHeightMm`, and
`tile`. Paths must stay inside the library. The physical dimensions convert to inches for door
geometry and control the repeat size, independent of bitmap resolution. Stiles use lengthwise
vertical grain; rails rotate the image along their length, including sloped rails. Panel/slab grain
follows the published direction. Untiled images, or images without explicit physical dimensions,
fit the visible face rather than inventing a repeat size.

No assigned texture, an unknown/missing/unreadable image, or a texture named `Paint Grade` uses
pure white (`#FFFFFF`) without grain. The source filename `Cabinets.jpg` also enforces this rule,
case-insensitively, regardless of the catalog display name. CV's `Blank` and `No Texture` entries
mean no texture. These rules depend on the texture assignment, not the material's name or ID.
Glass retains the existing generated gradient and glints.

The UI checks the manifest and missing/replaced images every three seconds while composed.
Native JXL decoding runs serially off the main thread, samples images to a maximum 1024-pixel
edge, checks provided SHA-256 hashes, and uses a 24 MiB bitmap cache. Missing/partial sync data
stays white and recovers when valid files arrive. Other cabinet doors keep whole-door opacity at
72%; the selected door remains opaque. No source metadata or textures are written by the tablet.

Verification: `CvMaterialTexturesTest`, `DoorMaterialDrawingTest`, and the device tests
`DoorMaterialTextureTest`, `CabinetDoorTextureTest`, and `DoorPreviewFullscreenTest` cover the
contract, physical scaling/rotation, actual native decoding, white and glass rendering, sync
recovery, cabinet compositing, and inspection controls.
