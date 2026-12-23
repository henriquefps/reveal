# Reveal: layout, visual style and interaction

Reveal is native (Kotlin + Jetpack Compose), but it must look like a sibling of the owner's web and
Capacitor apps (Hoard, Finances, the Designer), which follow the **`hfps-kit`** skill
(`~/.agents/skills/hfps-kit/react/GUIDE.md`, tokens in `brand/theme.css`; Compose: `android/GUIDE.md`). Read that skill before any
UI work and translate it to Compose with the rules below. Install Hoard 1.7.x from
`~/Documents/my-apps/hoard-release/` on an emulator to see the family look on Android.

## The hfps identity in Compose

| hfps-app-ui (web) | Reveal (Compose) |
| --- | --- |
| OKLCH tokens in `theme.css` (`--background`, `--card`, `--primary` …, light and dark) | A `RevealTheme` with the same tokens converted to sRGB (and Display P3 where it matters) as a `ColorScheme` + an extra `RevealColors` for `warning`, `muted-foreground`, borders. Convert with a script from `theme.css`, check the WCAG pairs the skill lists. |
| Brand blue `oklch(0.5 0.14 255)` light / `0.72` dark | `primary`; used for the active tool, slider fills, toggles, primary buttons, focus rings. Never for large areas. |
| Inter | Inter bundled (variable font, OFL), whole app; tabular figures for values. |
| Phosphor icons | Phosphor on Compose (a maintained Compose port, or ImageVectors generated from the Phosphor SVGs by a script; "regular" weight, "fill" for active tool states). No Material icons mixed in. |
| Type scale (12 eyebrow / 14 UI / 15-16 body / 18 titles / 20-24 numbers, nothing below 12) | Same sizes in sp; the uppercase eyebrow style only for small section labels ("LIGHT", "TONE CURVE"); sentence case everywhere else. |
| Radius 0.75rem; cards `rounded-xl`, controls `rounded-md` | Cards 16-17dp, controls 10dp, chips full. |
| Shell: fixed 56dp header on `--background`, ONE card filling the rest with a margin, content scrolls inside it | Photo grids are edge to edge on `background` under the 56dp top bar (ADR 0028); lists and settings are grouped cards on `background`. |
| Status colours: primary / warning / destructive / muted | Same; clipping warnings, failed exports, unplugged volumes use them. |
| Drawer on phones for forms (Vaul) | `ModalBottomSheet` with a drag handle for forms and choosers on phones; dialogs/side sheets on tablets. |
| Motion: short, purposeful (150-250 ms), interruptible; gestures follow the finger | Same rules (see the skill's `references/gestures.md` and `design-eng.md`): sheets and panels track the finger and fling with velocity; nothing animates that the user did not cause. |

## The editor is a darkroom

The editor screen is **always dark** (independent of the theme setting) and its photo surround is a
**neutral grey with zero chroma** (e.g. `#1c1c1e` / `#2a2a2c`, never the bluish hfps neutrals),
because tinted surroundings bias colour judgement. hfps shows up in the chrome: the blue accent,
Inter, Phosphor, radii, the raised panel card, the type scale. Panels sit on a dark neutral card
slightly lighter than the surround, with the hfps hairline border and radius.

## Phone, portrait (the main layout)

```
┌──────────────────────────────────────┐
│ ←  DSC01234     ↶   ↷   ⋯   [Export] │  top bar 56dp: back, file name (13sp mono), undo, redo,
├──────────────────────────────────────┤      more, the labelled Export
│ [histogram]              [◐ Compare] │  canvas: fit, neutral surround, pinch/double-tap zoom;
│              PHOTO                   │  hold = original; tap = hide UI
│                                      │
│                                      │
├──────────────────────────────────────┤
│ ╭──────────────────────────────────╮ │  panel card (bottom sheet with 3 snaps:
│ │ LIGHT                     Auto  ⟲│ │   collapsed = tool strip only,
│ │ Exposure            ─────●── +0.70│ │   half = panel (default),
│ │ Contrast            ───●──── −12 │ │   expanded = tall panel for curves/HSL/masks)
│ │ Highlights          ●─────── −64 │ │
│ │ …                                │ │
│ ╰──────────────────────────────────╯ │
│ Presets Auto Crop Light Colour Eff|  │  tool strip: horizontally scrolling icon + label, the last
│                                      │  one cut in half; active = primary colour + filled icon
└──────────────────────────────────────┘
```

- The photo always stays visible and as large as possible: the canvas resizes to the space above the
  panel, with a smooth transition when the panel snaps.
- **While a slider is dragged, everything else in the panel fades out** and the panel shrinks to that
  one slider, so the photo gets the room; it comes back on release.
- The panel title row: eyebrow name, a panel-level Auto where meaningful, reset (⟲). Sub-sections
  (e.g. Tone curve inside Light, Colour mixer inside Colour) are rows that open a sub-panel with a
  back arrow, not long scrolls.
- **What gives way in the top bar** (docs/adr/0028 C): the controls keep their size and Export its word. The name loses
  its extension first, then the middle of a long stem; where not even eight characters fit (a large font) the bar has no
  name. The ⋯ sheet always has it whole, as its title. In a mode, Export is neutral: Done is the one primary button.
- **⋯** is one sheet (a centred dialog on tablets): History; Versions (Save snapshot, Create virtual copy); Edits (Copy,
  Paste, Previous, the resets); View (Compare, Histogram, clipping, and the Filmstrip on tablets). An action with nothing
  to act on is not listed; the view's switches leave the sheet open.
- **The tool strip shows that there is more**: when the tools do not all fit, they get the little extra room that cuts
  the last visible one, in every language and font size; labels take two lines before a word is cut. The active tool is scrolled into view with part of its
  neighbours. The same strip holds the actions of Crop, Heal and a mask.
- Crop and Heal are **modes**: entering one swaps the tool strip for that mode's own controls (straighten dial, aspect
  chips and labelled actions for crop; kind, size and labelled actions for heal) above **Cancel** and **Done** in words;
  the canvas shows the mode's overlays. Heal's hint shows until there is a spot.
- **Numbers** are in the app's language (`+0,70` in Portuguese) with a real minus sign: sliders, the numeric sheet, the
  history and the tooltips.
- **Sheets** (presets, mask chooser, paste, snapshots, a slider's number) are `HfpsBottomSheet`s: title, groups of rows,
  actions at the end. What deletes is alone in the last group, in red, and confirmed in a sheet. Paste lists the groups
  that carry a change; the others are under one row that says pasting resets them and names the ticked ones.

## Landscape and tablets

- **Landscape phone:** photo on the left, panel as a right column (360dp), tool rail vertical on the
  far right; the same top bar.
- **Tablet / foldable unfolded (≥ 840dp):** in landscape, photo centre, panel right (320-560dp,
  resizable, 400dp by default) and the tool rail; in portrait and on a foldable's almost square inner
  screen, the photo takes the whole width and the panel is docked at the bottom (full width, its top
  edge resizes its height, 360dp by default) above the tool strip as the bottom row. Which one: the
  arrangement that shows a 3:2 photo larger (ADR 0016 "Docked panel"). A filmstrip of the current
  folder sits under the photo (hide-able) to move between photos without leaving the editor; library
  uses a two-pane layout (sources list + grid). Stylus (S Pen) works for brushes
  with pressure for size/flow; the finger pans/zooms while the pen paints (no tool switch).

## Controls

- **Sliders** are the heart of the app; get them perfect:
  - full-width row: label left (14sp), value right (tabular, 14sp, `+0.70`, `−12`, `5600 K`), the track
    below or between; bipolar controls fill from the centre, unipolar from the left; neutral = centre
    tick.
  - **relative drag** anywhere on the row (the thumb never jumps to the finger), fine control when the
    finger moves vertically away from the row (the further, the finer), velocity-independent.
  - haptic tick when crossing the neutral value and at the ends; a short snap zone at neutral.
  - double-tap = reset; tap the value = numeric input with ± stepper; long-press the label = show the
    effect isolated where that helps (sharpen mask, noise detail).
  - white balance and HSL sliders have **gradient tracks** showing the colour direction.
- **Curves:** large square editor with the histogram behind it, channel chips (RGB, R, G, B),
  parametric/point switch, add point by tap, drag to move, drag off the edge to remove, fine drag.
- **Colour wheels:** wheel with a draggable puck for hue/saturation, luminance slider below; switch
  between the 3-way view and one large wheel.
- **Masks** (as built in M4/B, docs/adr/0022 "M4/B (editor)"): a panel, not a mode (the tool strip
  stays). At its top the masks as a row of coverage thumbnails and "+" (an empty panel lists the
  choices: Subject, Sky, Background, People and its parts; linear, radial, brush; colour and
  luminance range). The selected mask: what its AI is doing (looking, or failed with "Try again"); the
  labelled Show mask, Hide effect and Invert with ⋯ (rename, duplicate, invert, move, delete); Amount;
  its parts (type and state; with several, each has ⋯ to invert or remove it, and the selected one how
  it combines; Add / Subtract / Intersect another); the selected part's controls; the local sliders grouped
  Light, Colour, Effects, Detail; "Reset this mask's adjustments". On the photo: gradient handles
  (pin, lines, radii, rotation knob, feather), the brush cursor, the eyedropper and subject taps,
  all following crop, rotation and zoom. Brush: size/feather/flow/density sliders, Paint/Erase,
  Auto mask, pen pressure → flow or size; the S Pen's eraser end and side button erase, and once a
  pen is used the finger pans/zooms. The overlay (tint or black and white) shows while drawing or
  dragging, or always with the toggle / `O`. Brush size by `[` `]` (pinch stays zoom).
- **Presets:** horizontal groups of large thumbnails rendered with the current photo, strength slider
  below the selected one, long-press for edit/rename/delete/favourite.
- **Before/after:** Compare ◐ on the photo's top corner, opposite the histogram: hold it (or the photo) for the original,
  tap it for the last compare view. The views (split, side by side) are in ⋯ › Compare. "Before" and "After" are a pair:
  on one line under the button for sides left and right, one above the other for top and bottom. Where its word does not
  fit beside the histogram the button is its icon. While cropping, the frame's handles own the corners and Compare, only
  held there, is at the end of the Crop | Transform row. It hides under the eyedropper's and the targeted hint.

## Library and other screens

- **Navigation** (ADR 0028 A, Hoard's): Photos, Recent and Folders. On a phone in portrait a floating pill, 8 dp above the
  system inset, that slides out after 16 dp of scroll down and is back after 16 dp up, at both ends of the list, on another
  destination and always with TalkBack; the content goes behind it and its last row scrolls above it. From 600 dp wide or
  up to 500 dp tall, a rail. Back from Recent or Folders goes to Photos. The viewer, the editor and Settings have none.
- **Photos**: one grid of every photo, edge to edge, newest first with date headers: this device's folders and hand-offs
  and the Server photos that open, one cell per photo. Square cells with 2 dp gaps, 3 columns on phones in portrait,
  adaptive above (min 120 dp cell). Everything else is a filter, not a place.
- **Top bar:** the title, search, filter (with the number of active choices) and ⋯: Sort and group (its value under it, a
  sheet), Go to date, Open a photo, Export XMP (with the count), Settings. The search bar keeps the
  filter. Under the title one line, only while it has something to say, a problem first: a folder that is unplugged or lost
  its access, "Sync problem", "Offline", indexing, "Uploading 12 photos"; it opens Folders or Settings › Photo server and
  moves no photo.
- **Folders** is a page: a grouped card with a row per folder (volume icon, name, place and count, its state), a tap shows
  it in Photos, ⋯ has Rescan, Export XMP, the backup mode and Remove; "Opened from other apps" and "Only on the server"
  are a second group while they hold photos; "Add folder" is pinned above the navigation, the list behind it.
- **Cell marks** are exceptions, on a dark scrim in every theme: one cloud mark at a time top-left (failed or no longer
  readable, waiting to upload, only on the server, only on another device; backed up has none), top-right the kind
  that is the exception where photos with and without a RAW mix ("JPG" or "RAW"), and a copy's name, stars bottom-left, edited (sliders) and pick/reject
  bottom-right. TalkBack reads all of it, also what has no mark.
- **Selecting** (Hoard's gesture): long press and drag, a sideways drag once something is selected, scroll at the
  edges, a haptic tick per photo. A selected cell has a tick top-left and its photo inset. The top bar shows ✕, the
  count and Select all; the action bar takes the pill's place (under the content next to a rail): Export, Preset,
  Rate, Copy or Paste, More, each always in its place (Copy is disabled with several photos). Nothing in the grid
  moves when a selection starts or ends.
- **Messages** come one at a time from one host, above whatever bar is at the bottom; over the viewer and the editor a
  pill of up to three lines under the top bar. The next one waits for a long one. Toasts only where no Reveal screen is open.
- **Combinable filters:** a removable chip (×) per active choice and "Clear all", in a row above the first photo that
  scrolls away with it. The Filters sheet (a centred dialog on tablets) has the groups Source (each folder, Opened
  from other apps, Only on the server), Culling (Picked, Starred, Rejected), Edits, Type (RAW, JPEG) and, while
  paired, Sync (Synced, Not synced), each choice with its count: only those that hold photos and those that are on.
  They apply as they change; there is no Done. OR within a group, AND across groups. The last combination is
  remembered; a new one shows the top of the grid. Unreadable photos keep their in-place "Unavailable" placeholder (no
  filter).
- **Viewer** (ADR 0028 B, always dark): at the top back, the file name with "2 of 17" (and the copy's name) under it,
  Info, ⋯ (Versions, Resolve conflict); the name is shortened in its middle before a control moves. At the bottom
  reject, the stars and pick in one row, what is set filled, and Edit across under them; with a conflict its button is
  beside Edit. A phone in
  landscape and a tablet have it in one row. A tap on the photo hides the bars, which lie on it: it does not
  move. Photo information (a sheet; a panel beside the photo from 840 dp) lists only what the files say.
- **Sheets** of the library and the viewer: title, groups of rows, actions at the end (cancel, then confirm). A tap
  that needs no confirmation closes the sheet. What deletes or forgets asks in a sheet with a red button that names
  it, and says what stays. No sheet opens over another.
- Empty states with a single clear action ("Add a folder", "Open from Hoard").
- Settings (ADR 0028 E): a list of pages (Photo server, Backup and sync, Folders and access, Cache and storage;
  Appearance and language, Editing and XMP; About), each a row with its icon and, where one value sums the page up, that
  value. A row on a page is a title and its value; a choice or a text is one row that opens a sheet, applied on tap (a
  text with Save); on/off is a switch; the theme is a segmented control. No intros and no subtitles: a sentence stays
  only for a loss (Unpair), an exposure (plain HTTP) or something broken (a failed sync); the rest is in the sheet where
  the user decides. A destructive action (Unpair) is alone at the end, in red, and confirmed in a sheet; Clear cache asks
  too, in the accent colour. Every page fits a phone without
  scrolling, except folders and licences, which grow. From 840 dp the list and the page are side by side, the first page
  selected.
- Export (ADR 0028 D): a bottom sheet on phones, a centred dialog on tablets. The first page has the presets, then a row
  per option with its value (format, size, colour space, output sharpening, metadata, destination, file name) and fits a
  phone without scrolling. A row opens its options in the same sheet, with back; they apply as they change, and what an
  option means is next to it. "Export", with the number of photos and the live estimated size, stays at the bottom.
  The first page says only what is wrong. Progress and the result (each failed photo with its reason) take the sheet's
  place; a notification follows batches.

## Accessibility and polish

- Every icon button has a content description and a tooltip on long-press; touch targets ≥ 48dp.
- Respect font scaling up to 200 % (panels scroll, values do not clip), TalkBack reads slider name,
  value and range and supports adjust actions.
- Edge-to-edge with correct insets (status bar, gesture nav, display cutouts), predictive back.
- Light/dark in the library follows the system unless overridden; the editor is always dark.
- Screenshots of every screen at 390×844-equivalent and on a tablet size, in both themes where they
  apply, go into the PRs; the orchestrator reviews them against this document and the skill.
