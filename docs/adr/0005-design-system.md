# ADR 0005: Design system (hfps identity in Compose)

Status: accepted (M0). Date: 2026-11-10.

## Decision

`:core:designsystem` (package `dev.hfps.reveal.designsystem`) holds the whole hfps look: tokens, typography, shapes,
Phosphor icons and the shell components. Features depend on it, never on Material icons or raw colours. It is a
leaf module (no project dependencies), so `:app` and every `:feature:*` can use it.

## Tokens: generated from `theme.css`

`scripts/theme/convert_theme.py <theme.css>` reads the `:root` (light) and `.dark` blocks, converts OKLCH to sRGB
(OKLab matrices, 8-bit rounding) and writes `RevealTokens.kt` (header "generated, do not edit"). Display P3
variants (`primaryP3`, `ringP3`, plus any token outside sRGB, today `warning` in light) use
`Color(r, g, b, a, ColorSpaces.DisplayP3)`; `RevealTheme` picks them when `Configuration.isScreenWideColorGamut`.
`--check` fails if the committed file is stale. The script also fails when a WCAG pair regresses (pairs below).

`RevealTheme(darkTheme)` maps the tokens to a Material 3 `ColorScheme` (surface = card, background = background,
outline = input, outlineVariant = border, error = destructive) and provides `RevealColors` (adds `warning`,
`mutedForeground`, `border`, `hairline`, `ring`, ...), `RevealTypography` and `RevealShapes`.
`ThemeMode { System, Light, Dark }` lives in the module; `:app` keeps it in `ThemeModeStore` (in memory; settings
swaps in DataStore later).

### WCAG contrast (measured by the script, sRGB after 8-bit rounding)

| Pair | Light | Dark | Min |
| --- | --- | --- | --- |
| foreground on background | 17.74 | 18.90 | 4.5 |
| muted-foreground on background / card / muted | 4.98 / 5.50 / 4.98 | 8.43 / 7.30 / 6.17 | 4.5 |
| destructive on background / card / muted | 5.14 / 5.68 / 5.14 | 6.78 / 5.88 / 4.97 | 4.5 |
| primary on background / card | 5.47 / 6.05 | 7.90 / 6.84 | 4.5 |
| primary-foreground on primary | 5.83 | 7.90 | 4.5 |
| warning on background / card | 4.55 / 5.03 | 11.38 / 9.86 | 3.0 |

## The editor darkroom (`EditorTheme`)

Always dark, independent of `ThemeMode`. Every neutral has zero chroma (R = G = B, asserted by
`EditorNeutralsTest`); only the accent (blue, from the dark tokens) and status colours have hue. Note: the plan's
example `#1c1c1e` has a blue offset, so it is not zero chroma and is not used.

| Role | Value |
| --- | --- |
| Photo surround (`background`) | `#1C1C1C` |
| Panel card (`card`) | `#262626` |
| Raised fill (`secondary`, `muted`, `accent`) | `#333333` |
| Text | `#F2F2F2` |
| Secondary text | `#A6A6A6` (>= 4.5:1 on all three surfaces, tested) |
| Hairline / input border | white 10 % / 15 % |
| Accent, destructive, warning | dark-token blue `#65A7FA`, red, yellow |

## Typography

Inter 4.1 variable font (SIL OFL; licence file in `core/designsystem/fonts`, row in `docs/licences.md`) bundled as
`res/font/inter_variable.ttf` (880 KB), weights through `FontVariation.weight`. Scale in sp: eyebrow 12 medium +0.08em,
UI 14, small 13/18 (a row's second line, footnotes, a sheet's subtitle), body 15, body-large 16, title 18 semibold, numbers 20/24 semibold, values 14; all numeric styles use
`fontFeatureSettings = "tnum"`; mono is the system monospace at 13/12. Every Material 3 style is mapped onto the
scale so stock components never fall under 12sp (M3's default `labelSmall` is 11sp). Uppercase happens only in the
`Eyebrow` composable.

## Shapes

Cards 16 dp (0.75rem base, rounded-xl), groups of rows 12 dp, controls 10 dp, chips fully round, sheets 16 dp top corners.

## Icons: generator, not a Compose port

Evaluated: the community Compose ports of Phosphor (for example `phosphor-icon` by adamglin, Compose Multiplatform).
They are MIT and cover all weights, but ship thousands of generated icons per weight (a large AAR that relies on R8
to prune, and every Kotlin/Compose bump depends on a single maintainer rebuilding it), and we use about 30 icons
in two weights. Decision: `scripts/icons/generate_icons.py` (Python 3, no dependencies) downloads the pinned
`@phosphor-icons/core` 2.1.1 (MIT) from the npm registry at generation time (never at build time) and writes
`PhosphorRegular.kt` and `PhosphorFill.kt` with only the icons listed in `scripts/icons/icons.txt`. Each icon is an
`ImageVector` over a 256-unit viewport, built lazily from the SVG path data. Add an icon: append its name to
`icons.txt`, run the script, commit. `--check` verifies the committed files. No Material icons anywhere (not even
`Icons.Default.*`).

## Shell components

`RevealScaffold` (top bar on `background` + ONE card, 8 dp side/bottom margins, 16 dp radius, hairline border,
edge-to-edge insets via `safeDrawing`), `RevealTopBar` (56 dp, no bottom border), `RevealIconButton` (48 dp target,
content description + long-press tooltip), `PrimaryButton`/`SecondaryButton`/`GhostButton` (44 dp min, 10 dp radius),
`RevealChip`, `RevealListRow` (56 dp min), `Eyebrow` (`maxLines`), `RevealBottomSheet` (Material modal sheet with drag
handle and hfps radius). Motion: `RevealMotion` (150 / 200 / 250 ms, ease-out `tween`s, so every change is interruptible).

Hoard's shell pieces, under its names (ADR 0028 A):

- `HfpsMediaScaffold(topBar) { padding -> }`: a photo grid edge to edge on `background`; the padding is what is left of
  the bottom inset and `LocalBottomCover` (what floats over the content), for the list's `contentPadding`.
- `HfpsNavigationPill` / `HfpsNavigationRail` over `HfpsDestination`s, on `HfpsFloatingSurface` (opaque `card`, hairline, soft
  shadow). Reveal's tabs are 12 dp from their edges with 6 dp between icon and label, so that three fit a phone.
- `HfpsActionBar(actions, onMore)`: up to four labelled actions and "More", which opens a sheet; `HfpsSelectionBar` at the
  top, as tall as `RevealTopBar`. All labels of a bar have one size, which goes down before a word is broken (never under
  12 dp).
- `HfpsMedia`: the scrim of the marks on a photo and what is readable on it; it does not follow the theme.
- `shell/`: `TabbedLayout` (the pill or rail around the content), `HideNavigationWith(list)`, `ScreenBottomBar`,
  `Modifier.dragToSelect` over a pure model, and the messages (`Toaster`, `MessageHost`, `MessagePill`,
  `Modifier.keepMessagesAbove`).

## Grouped structure (lists, settings, sheets)

Every list page, settings page and bottom sheet uses the grouped structure of the owner's Orca Agents phone app
(hfps-kit `settings/GUIDE.md`), with the Compose components ported from Murmur's `core/designsystem` under the same
names, on Reveal's theme objects:

- `HfpsGroupedScaffold(topBar, intro)`: one scrolling column on `background` (16 dp sides, at most 640 dp wide,
  centred on tablets) that opens with `HfpsIntro`, a short line saying what the page is for, then its groups.
- `HfpsGroup(title, footnote, cardModifier)`: an eyebrow heading (uppercase 12, tracking 0.08em), one `card` of rows
  with a hairline border and the `group` radius (12 dp), and an optional `HfpsFootnote` (13/18, muted; `footnoteColor` `warning` when it warns, `footnoteModifier`
  for a test tag) under it. The
  group draws the dividers between its rows, inset to where each row's text starts (`DividerInset`).
- Rows, at least 48 dp with 8 dp vertical padding, subtitles wrap: `HfpsListRow` (leading icon or `leading`, title,
  subtitle, `value` muted at the end, `RowMark.Screen` chevron or `RowMark.External`, `RowTone.Action` in the accent or
  `RowTone.Danger` in red, `trailing`, `enabled`: false mutes the row and announces it disabled, for a busy action
  or a setting that does not apply; a row without `onClick` is one TalkBack item); `HfpsSwitchRow` (`enabled` greys
  the switch) (title, subtitle, switch; the whole row toggles, no icon);
  `HfpsChoiceRow` (title, subtitle, a check mark at the end of the chosen one; put the options in their own group with
  `cardModifier = Modifier.selectableGroup()`; no radio buttons, no dropdowns). A navigation row has an icon, its
  current value and a chevron; info rows (Version) and choice and switch rows have no icon.
- A destructive action sits alone in the last group, with its own eyebrow and a footnote saying what it does. It is
  confirmed in an `HfpsBottomSheet(title, subtitle)` with `HfpsSheetActions { SecondaryButton(Cancel);
  DestructiveButton(…) }`; a confirmation that is not destructive uses a `PrimaryButton`.
- `HfpsBottomSheet`: a 36 x 4 handle, 16 dp top radius, its body on `background` with 16 dp sides, the title (17
  semibold) and a muted subtitle, then grouped rows (one line under each action, the destructive one in its own group
  below) or `HfpsSheetActions`. It opens fully expanded and scrolls when taller than the window; from `DialogMinWidth`
  (840 dp) it is a centred dialog, like `RevealBottomSheet`.

Settings (`:feature:settings`, About) moved first (Grouped structure 1/3); the library's sheets and confirmations
(2/3) and the editor's sheets (3/3) follow, and 3/3 removes `RevealListRow`, `RevealRowDivider` and the other old
pieces once nothing calls them. `RevealDropdown` is gone: a single choice is a group of `HfpsChoiceRow`s. Component
goldens: `:core:designsystem` `gallery/GroupedScreenshots.kt` (`phone_grouped*`, `tablet_grouped*`).

## RevealSlider (M1)

`components/slider/`: the editor slider of `docs/plan/ux.md`. `SliderSpec` mirrors a recipe `ControlRange` (this
module cannot depend on `:core:pipeline`); `SliderDrag` is the pure relative-drag maths (JVM-tested): the value moves
by `dx / trackWidth * span * fineFactor`, an internal raw value is clamped (reversing at an end responds at once),
the emitted value snaps to `step` (or `fineStep` in fine mode, anchored at neutral so neutral is exact) and is held at
neutral inside an 8 dp snap zone. Fine control (`FineControl`) depends only on how far the finger is vertically from
where the drag started: full speed within 40 dp, then the speed halves every 80 dp, never below 1/20; velocity plays
no part. Haptics: `SegmentTick` crossing neutral, `SegmentFrequentTick` at the ends. Double-tap resets, a tap on the
value opens `NumericInputSheet` (locale decimal separator, tolerant `NumericInput.parse`, ± by `step`). TalkBack:
label, "value, range" state, `setProgress`, custom actions for step / fine step / reset / type a value. Gradient
tracks: `SliderGradients` (content colours, like `HistogramColors`).

## Verification

Roborazzi goldens for the gallery (`app/src/test/screenshots/gallery`): phone 390x844 dp and tablet 1280x800 dp,
light / dark / editor, phone at 200 % font scale. The gallery is the start destination until the library (M1).
