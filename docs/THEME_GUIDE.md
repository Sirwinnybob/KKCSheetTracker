# Making a KKCSheetTracker Theme

A theme is one JSON file. The app loads every `*.json` file in `<Ready Jobs>\.metadata\themes\`
(except `active_theme.json`), so a theme dropped there syncs to the tablets like any other
metadata. Invalid files are skipped and reported in Settings; the built-in `kkc-default` theme is
always available.

Authoritative source: `parseThemeFile` in
`app/src/main/java/com/kkc/sheettracker/ui/theme/KKCThemeRepository.kt`. If this guide and that
function disagree, the code wins.

Related files:

- Skill (agent-facing version of this guide): `.claude/skills/kkc-theme-generator/SKILL.md`
  (mirrored in `.agents/skills/`)
- Validator: `.claude/skills/kkc-theme-generator/scripts/validate_theme.py`
- Design background: `docs/superpowers/specs/2026-09-15-theme-parity-and-generator-design.md`

## Minimal theme

Only `id`, `light` and `dark` are required. Everything else falls back to the built-in,
already-validated defaults.

```json
{
  "id": "nfl-chiefs",
  "name": "Kansas City Chiefs",
  "version": 1,
  "category": "nfl",
  "light": { "primary": "#E31837", "background": "#FFFFFF", "surface": "#FFFFFF" },
  "dark":  { "primary": "#E31837", "background": "#000000", "surface": "#162438" },
  "header": { "badgeText": "CHIEFS" }
}
```

## Schema

Colors are `#RRGGBB` or `#AARRGGBB`. A malformed color is treated as missing (falls back to the
default), except the three required palette colors, which make the whole file invalid.

| Key | Required | Notes |
|---|---|---|
| `id` | yes | kebab-case, unique. Duplicate ids: first file (by filename) wins. |
| `name` | no | Display name. Defaults to `id`. |
| `version` | no | Integer, defaults to 1. |
| `category` | no | Picker grouping, defaults to `"custom"`. Use `"nfl"` etc. for team themes. |
| `boldMode` | no | Boolean, default `false`. |
| `light`, `dark` | yes | Each needs `primary`, `background`, `surface`; optional `secondary`. |
| `status` | no | Status colors, shared by light and dark (see below). |
| `surface` | no | `cardAlpha`, `headerTintAlpha` (numbers), and `glass` for frosted glass cards (see below). |
| `header` | no | `badgeText`, `badgeLogoPath`, `background`, `backgroundDark`, `alpha` (0-1), `contentScale`. |
| `frosted` | no | `backgroundAlpha`, `blurDp`. |
| `shape` | no | `smallDp`, `mediumDp`, `largeDp` corner radii. |
| `spacingScale` | no | Number, global spacing multiplier. |
| `effects` | no | Decorative animations: `snow`, `stringLights`, `sparkles`, `rain`, the night-sky pieces `snowCaps`, `icicles`, `stars`, `guidingStar`, and the extras `sleigh`, `countdown`, `finishBurst`, `tapLights`, `shakeFlurry` (see below). |

### `status`

Keys: `complete`, `completeBg`, `completeBgRow`, `completeBorder`, `bad`, `badBg`, `skip`,
`skipBg`, `skipBgRow`, `skipBorder`, `inProgress`, `inProgressBorder`, `notStarted`, `remakeBg`,
`miscBg`, `progressGradientStart`, `progressGradientEnd`, and `widthBand` (array of hex colors).

Each derived `*Bg` / `*Border` key reads its own value first, then the base key (`complete`,
`bad`, `skip`, `inProgress`), then the built-in default. So setting only `complete` colors all
its variants; add `completeBorder` only when you want a distinct shade.

### `header`

- `badgeText` replaces the default "KKC Dashboard" header title, drawn in `primary`.
- `backgroundDark` (optional, `.svg`) is used instead of `background` in dark mode; leave it out and
  `background` serves both modes.
- `badgeLogoPath` is `.svg`, `.png`, `.jpg` or `.jpeg`; `background` is `.svg` only. Both are
  paths relative to the themes folder and must stay inside it. A missing or bad file is ignored
  with a message and the default is used.
- `contentScale`: `crop` (default), `fit`, or `fillWidth`.

### `surface.glass`

Turns the cards into frosted glass: cards blur and tint whatever is behind them, and a backdrop
picture is painted under every screen so there is something to blur. Leave `glass` out and cards
stay solid, exactly as before. An empty `{}` uses the defaults.

| Key | Default | Limits / notes |
|---|---|---|
| `tintAlpha` | 0.62 | 0-1. How much of `surface` tints the glass; higher is easier to read. |
| `blurDp` | 20 | 0-40. Blur radius. |
| `backdropLight` / `backdropDark` | none | `.svg` paths relative to the themes folder, drawn cropped and pinned to the bottom of the screen. If only one is set it serves both modes. A missing or bad file is ignored with a message and the glass blurs the plain background. |
| `backdropAlpha` | 1 | 0-1. |
| `sheen` | true | A soft light along each card's top edge and a thin bright rim. |

Glass is off on a tablet whose Low-end mode turns blur off, and dialogs keep solid cards. Screens
that paint their own background (Library, Safety, mixes, file viewers) show no backdrop, and board
columns and job board grid tiles stay solid so status colors read the same.

Code: `ui/theme/KKCThemeTokens.kt` (`KKCThemeGlassTokens`), `ui/components/KKCGlass.kt`.

### `effects`

Optional animations drawn on top of every screen. Each one is on when its key holds an object
(an empty `{}` uses the defaults) and off when it's missing. Numbers outside the limits are
clamped, and a malformed effect is ignored without failing the theme.

| Effect | Key | Default | Limits / notes |
|---|---|---|---|
| `snow` | `amount` | 0.5 | 0-1; 1 is about 120 flakes on a 10" portrait tablet. |
| | `speed` | 1.0 | 0.2-3, fall-speed multiplier. |
| | `wind` | 0.2 | -1 to 1, sideways drift (positive blows right). |
| | `sizeDp` | 3 | 1-8, radius of the nearest flakes. |
| | `lightColor` / `darkColor` | `#A0BADA` / `#FFFFFF` | Flake color in light / dark mode (white vanishes on white). |
| | `pileOnNavBar` | true | Snow slowly builds up on the bottom navbar, slides off its rounded ends, and tumbles off when the screen changes. |
| | `maxPileDp` | 10 | 0-18, tallest the navbar pile grows. |
| `stringLights` | `colors` | red, green, gold, blue, white | Up to 12 bulb colors, used in order. |
| | `spacingDp` | 38 | 20-120, distance between bulbs hanging from the header's bottom edge. |
| | `twinkle` | true | Bulbs glow brighter and dimmer; false keeps them steady. |
| `sparkles` | `count` | 20 | 0-60 small glinting stars. |
| | `lightColor` / `darkColor` | `#78AADC` / `#FFFFFF` | |
| `rain` | `amount` | 0.6 | 0-1. Slow, quiet rain falling below the header. Water beads up along the header's bottom edge and the tops of cards and the navbar, runs to the low end, drips, and trickles down the card sides. Streaks pass behind cards; drops run over them but never over PDFs. |
| | `wind` | 0.12 | -0.5 to 0.5, slant of the rain (positive blows right). |
| `sleigh` | `everySec` | 90 | 20-1800. Santa's sleigh and reindeer fly across the header about this often while snow is falling, with a gold sparkle trail. The first flight comes sooner. |
| `countdown` | `fromDay` | 1 | 1-24. A tag beside the header title from this day of December: "12 sleeps till Christmas", then "Merry Christmas!" on the 25th. Hidden the rest of the year. On its own it starts no animation. |
| | `style` | `sleeps` | `sleeps` or `nights` ("11 nights until Christmas"). |
| `snowCaps` | `maxDp` | 7 | 0-14. Snow slowly builds up on the top edge of each card while snow is falling, and stays put while resting. Needs `snow`. |
| | `fillSec` | 60 | 5-600, seconds of snowfall to reach full height. |
| `icicles` | `lengthDp` | 14 | 4-30. A band of ice with icicles of different lengths along the header's bottom edge (beside the side strip in landscape). They don't move. |
| `stars` | `count` | 70 | 0-150, on a 10" portrait tablet (scaled to the screen). Stars twinkle in the open sky between and around cards, never over a card, the header or the navbar. |
| | `color` | `#FFF6DA` | Color of the brightest stars' glints. |
| | `showInLight` | false | Dark mode only unless true. |
| `guidingStar` | `scale` | 1 | 0.5-2. A star beside the header badge (above the logo in the landscape strip) that glows, sways a little and casts a long ray down. Still when animations are off. |
| | `color` | `#FFF6DA` | |
| `finishBurst` | `flakes` | 36 | 1-80. Marking a sheet complete throws up a puff of snow where you tapped. |
| `tapLights` | `sound` | true | Tapping a bulb makes it flash, the flash runs down the string, and it twinkles; `sound` plays a short sleigh bell. Needs `stringLights`. |
| `shakeFlurry` | `seconds` | 4 | 1-10. Shaking the tablet sets off a short, heavy flurry. The motion sensor is only read while snow is running. |

```json
"effects": {
  "snow": { "amount": 0.55, "wind": 0.35 },
  "stringLights": { "colors": ["#E53935", "#43A047", "#FFC107"] },
  "sleigh": {},
  "countdown": {},
  "finishBurst": {},
  "tapLights": { "sound": true },
  "shakeFlurry": {}
}
```

`themes/generated/silent-night.json` shows the night-sky pieces with glass cards, a night village
backdrop and separate light and dark header art.

When they run: effects never block touches (a tap still reaches the button under it; tap-a-light
only watches where it landed) and never sit under status colors' meaning. They are
off when the tablet's Settings > Look and feel > Theme animations switch is off, when Low-end mode
turns animations off, while the screen is dimmed for idle, and while a 3D pane is on screen. Frames
are capped at 60 fps. After 2 minutes without a touch the snow stops (flakes in the air finish
falling, then nothing redraws) and it starts again on the next tap. The CPU spike monitor doesn't
log effect frames as idle redrawing; sustained high CPU is still logged. String lights, the sleigh and the
navbar pile appear in portrait only (landscape has a side header and a nav rail). Bursts,
flurries, the sleigh and tapped lights follow the same switches, cap and idle stop.

Code: `ui/theme/KKCThemeEffects.kt` (tokens), `ui/effects/` (policy, simulation, overlay).

## Rules that keep themes usable

**Status colors are hue-locked.** A shop worker learns the colors once, and they must mean the
same thing in every theme. Only saturation and lightness may follow the brand.

| Status | Locked hue | Meaning |
|---|---|---|
| `complete` | 90-150 deg (green) | complete |
| `bad` | 345-360 or 0-15 deg (red) | bad parts |
| `skip` | 20-45 deg (orange) | skipped |
| `inProgress` | 200-230 deg (blue) | in progress |
| `remakeBg` | 265-300 deg (purple) | remake |
| `miscBg` | 200-230 deg (lighter blue) | misc |
| `notStarted` | any hue, saturation <= 0.17 | not started (gray) |

`inProgress` and `miscBg` share a band on purpose: misc reads as a lighter relative of in
progress.

**Seed colors drive `primary` and the decorative fields** (`widthBand`, `progressGradientStart`,
`progressGradientEnd`), never `background` or `surface` directly. The base color scheme fixes
`onBackground` / `onSurface` text colors independent of the theme, so a vivid background breaks
contrast. Keep backgrounds near-white (light) and near-black (dark), lightly tinted toward the
brand hue.

## Workflow

1. Pick an id (kebab-case, e.g. `nfl-chiefs`) and 1-2 seed colors.
2. Write the JSON. Start from the minimal theme above and add `status` overrides only when the
   brand needs them (inside the locked hue bands).
3. Validate:

   ```powershell
   python .claude/skills/kkc-theme-generator/scripts/validate_theme.py themes/generated/nfl-chiefs.json
   ```

   It checks hue bands, pairwise color distance between statuses, and background/surface contrast
   against the fixed text colors. Fix violations by changing saturation/lightness inside the band,
   never the band itself, and re-run until it prints `PASS`.
4. Save generated themes to `themes/generated/<id>.json`.
5. Deploy by copying the file (and any art folder it points to, such as
   `themes/generated/christmas/` or `themes/generated/oregon-rain/`) into `<Ready Jobs>\.metadata\themes\`. The tablets pick it up
   through sync. To make it the shop default, `active_theme.json` in the same folder holds
   `{ "themeId": "<id>" }`; a tablet's own picker choice overrides it.
6. Shop themes: Oregon Rain (`oregon-rain`) and Silent Night (`silent-night`) show up locked in
   the picker until the signed-in employee has bought them in the Hours Tracker Shop
   (`accent_oregonrain`, `accent_silentnight`). The list is `SHOP_THEME_ITEMS` in
   `ui/theme/ShopThemeAccess.kt`; a shop theme set as the shop default is never locked.

You can also ask Claude to do steps 1-4 with the `kkc-theme-generator` skill ("make a theme for
the Kansas City Chiefs").
