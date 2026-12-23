# ADR 0028: Usability review, one family with Hoard

- **Date**: 2026-12-23
- **Status**: Accepted for the release after 0.11.0. App only: no change to what Reveal writes or reads (recipes,
  catalogue, XMP), to sync, or to any contract with Hoard or hoard-server.

## Context

Hoard went through a usability review after its first real culling session (Hoard's ADR 0026). Reveal is used next to it,
on the same photos, and still has the shapes Hoard left: icon-only bars, a framed photo grid, a sentence under every
setting. This is an audit of every Reveal screen of 0.11.0 on a phone (1080 x 2340, 450 dpi, pt-BR) and on a tablet,
against the same principles, and the design that follows.

## Findings

Screens are in `docs/screenshots/usability-review/` (`r/` below) and the goldens in `app/src/test/screenshots/` (`g/`).

| # | Where | What is wrong | See |
| --- | --- | --- | --- |
| 1 | Library, top bar | Five icons on a phone, seven on a tablet. A clock means Recent, a folder means managing folders, a struck cloud means "not paired" and is there forever for someone who never pairs | `r/library.jpg`, `g/library/tablet_home_light.png` |
| 2 | Library, grid | The photos sit in a framed card with margins on both sides | `r/library.jpg` |
| 3 | Library, ⋯ | Ten rows of four kinds: search, five sort and group choices, navigation, export, About | `r/library-menu.jpg` |
| 4 | Library, cells | In a RAW library nearly every cell says "RAW+JPG". A photo backed up, on the server or edited here can carry three more marks. "Edited" is a blue dot that nothing explains | `g/library/phone_home_syncing_light.png` |
| 5 | Selecting | The actions are icons at the top, out of the thumb's reach. The count is cut in pt-BR ("2 selecionad…"). The bar is lower than the normal one, so the grid jumps under the finger | `r/selecting.jpg` |
| 6 | Selecting, ⋯ | Export, the reason most selections exist, is the last of ten rows, with the same icon as "Export XMP" above it. Copy and Paste are listed greyed out | `r/selection-menu.jpg` |
| 7 | Selecting, gesture | Long press and drag work, sideways drags do not; Hoard's grid does both | code |
| 8 | Messages | The library's snackbar covers the bottom of the grid; the editor and the hand-offs use Android toasts, which land on the tool strip | code |
| 9 | Viewer | Two rows of controls; Info at the bottom and Versions (a stack icon) at the top. In Hoard the same screen has Info at the top and ⋯ | `r/viewer.jpg` |
| 10 | Photo information | A field the file does not have is shown as "Unknown", up to six times | `r/photo-info.jpg` |
| 11 | Editor, top bar | Six controls leave the file name "DS…20.JPG". Export is an icon only. Compare is an icon with three gestures (tap, hold, long press) that nothing tells | `r/editor.jpg` |
| 12 | Editor, tool strip | In English exactly six of the ten tools fit, so nothing shows that Detail, Optics, Masks and Heal exist | `g/editor/phone_light.png` |
| 13 | Editor, crop | Nine icons without a name in a row that scrolls; the two that turn the photo are the arrows of Undo and Redo, which are on the same screen; Done and Cancel are ✓ and ✕ | `g/editor/phone_crop.png` |
| 14 | Editor, heal and masks | "New source", "Hide spots", "Overlay" and "Invert" are icons without a name; the hint stays after the first spot | `g/editor/phone_heal.png`, `g/editor/phone_masks.png` |
| 15 | Editor, numbers | The sliders write `0.00` in pt-BR, where the numeric sheet writes `0,00` | `r/editor.jpg` |
| 16 | Copying and saving edits | Paste says "No change (pasting resets it)" under seven of nine rows, and four of those are ticked | `g/editor/phone_paste_chooser.png` |
| 17 | Export | Every option of every choice is spread out: thirty chips under eight headings, one and a half phone screens, before the Export button | `g/export/phone_editor_sheet.png` |
| 18 | Library sheets | Four different sheet shapes (eyebrow or title, radios or rows, full-width or trailing buttons); confirmations are dialogs | `g/library/phone_add_folder_backup_dark.png`, `g/library/phone_export_xmp_dark.png` |
| 19 | Settings | An intro on each page and a sentence under most rows; choices spread out as rows | `g/settings/`, `g/sync/` |

What holds and stays: the slider and its gestures, the panel and its sub-panels, the tool strip as labelled items, the
tablet layouts of ADR 0016, the empty states, the unavailable and in-trash placeholders.

## Principles

Hoard's seven, unchanged:

1. **The next step is a labelled button at the bottom.** Icon-only actions are for what is universally known (back,
   search, close, ⋯, undo, redo). A top bar has at most two icons and ⋯.
2. **Photos own the screen.** Photo grids are edge to edge. Lists and settings use grouped cards.
3. **A mark means an exception.**
4. **Nothing transient covers a control.**
5. **One gesture for selecting**, the same as in Hoard.
6. **Show the state, explain at the decision.**
7. No feature is removed. What is used rarely moves into ⋯ or a sheet.

Where editing differs:

- **The viewer and the editor are always dark** with a zero-chroma surround, whatever the theme: colour is judged there.
- **No floating navigation in the editor.** Its bottom is the tool strip, always there and docked: the hand goes back to
  it between two adjustments, and a strip that hides would move the photo.
- **Export stays at the top** in the editor. The bottom belongs to the tools, and exporting ends the work; it is a
  labelled button there.
- **A panel shows its controls, not rows with values.** Sliders are adjusted while looking at the photo; the rule "a
  choice is a row that opens a sheet" holds for Export and Settings, never for an adjustment.
- **The histogram and the compare button may lie on the photo**: they are controls of the photo, not transient, and the
  histogram can be hidden.

## Decisions

### A. Shell, library and selection

- **Navigation**: three destinations, **Photos**, **Recent**, **Folders**. On a phone in portrait they are
  `HfpsNavigationPill` with Hoard's rules (content behind it, `LocalBottomCover`, `NavigationHiding`, always there with
  TalkBack); from 600 dp wide or up to 500 dp tall, `HfpsNavigationRail`. Back from Recent or Folders goes to Photos.
  The viewer, the editor, settings and the hand-off sheets show no navigation. The three are one route with a saved
  destination, so an intent, a hand-off, the last filters and a killed process land where they did.
- **Photos**: the title is "Photos". Top bar: search, filter (with the number of active choices), ⋯;
  the search bar keeps the filter; with no photo at all there is only ⋯. The grid is edge to
  edge (`HfpsMediaScaffold`). The chips of the active filters are a row above the first photo that scrolls away with it;
  without a filter there is no row. A new filter, search or order shows the top of the grid, or the new row would be out
  of sight; a reload does not move it.
- **⋯**: Sort and group (its value under it; opens a sheet), Go to date, Open a photo, Export XMP (with the count), Settings.
  About is only in Settings; Add folder is in Folders and in the empty state.
- **Status** is a mark too: one line under the title of Photos, only while there is something to say, where it moves no
  photo when it comes or goes: a folder that is unplugged or without access (opens Folders), "Sync problem" or "Offline"
  (opens Photo server), what is being indexed (with a thin bar over the grid's edge), "Uploading 12 photos". One at a time,
  a problem first. With large fonts it takes the title's place. "Synced" and "Not paired" are said in Settings › Photo
  server.
- **Folders** is a page, not a sheet: one grouped card with a row per folder (icon of its volume, name, place and count,
  state when it is indexing, unplugged or without access), a tap shows it in Photos, ⋯ has its backup mode, Export XMP
  Remove and Rescan. "Add folder" is the labelled button at the bottom,
  pinned above the navigation (which does not hide here), with the list behind it. "Opened from other apps" and "Only on the server" are
  rows of a second group while they hold photos: they show the same filters.
- **Cell marks**: in a grid that mixes photos with and without a RAW, the kind that is the exception says so: the few
  without one their format ("JPG", "HEIF"…), or the few with one "RAW".
  One cloud mark at a time, an error first: failed or no longer readable, waiting or uploading, only on the server, only
  on another device. Backed up has no mark. Edited is a small sliders icon, not a dot. Stars, flag and the copy's name
  stay. The content description says all of it.
- **Selecting** is Hoard's `dragToSelect` (long press and drag, sideways while selecting, edge scroll, haptic ticks); the
  selected look is a tick in the top-left corner and an inset photo. The marks always sit on one dark scrim, never in the accent, so while
  selecting the accent is only the tick.
  Nothing above the grid changes height.
- **Selection bars**: at the top ✕, the count and Select all; at the bottom `HfpsActionBar` in the pill's place, or
  under the content next to a rail: **Export**, **Preset**, **Rate** (a sheet with stars, pick, reject, and clearing
  the stars or the flag), **Copy** while nothing is copied (from one photo; with more it is disabled, and TalkBack
  says why), or **Paste** once something is copied, and **More**. Labels are one word, so the bar has one height, and
  an action that does not apply for now is muted in its place: the others do not move. More is a sheet with groups:
  edits (Copy, Paste, Reset, Create virtual copy), files (Export XMP, Try again), and removals alone at the end. An
  action with nothing to act on is not listed, and what the bar shows is not repeated in More.
- **Messages** go through one host: above whatever bar is really at the bottom, one at a time; over the viewer and the
  editor a pill under the top bar (in the editor also under the histogram and Compare), a rounded rectangle of up to three
  lines when the text needs them. A short message takes the place of a short one; a long one, which says a consequence or
  what to do, is not cut off and the next waits for it. A message has one time on screen, whatever the screens. The host
  lives as long as the app, so a notice told once is not lost with an activity. Toasts remain only where no Reveal screen
  is open.

### B. Viewer and library sheets

- Viewer top bar: back, the file name with "2 of 17" (and the copy's name) under it, Info, ⋯ (Versions, Resolve
  conflict). A conflict also has its labelled button at the bottom, as today. Bottom: reject, stars, pick in one row, as in
  Hoard, and **Edit** as a full-width primary button under them.
- Photo information lists only what the file has, as a grouped card.
- Every library sheet has one shape: title, groups of rows, actions at the end (cancel, then confirm). A tap that needs no
  confirmation closes the sheet. This covers folder backup, Export XMP, Go to date, unavailable photos, conflict,
  hand-offs from the server, gallery access, versions, presets and paste.
- What deletes or forgets is confirmed in a sheet with Cancel and a red button that names what happens.
- The filter sheet lists only choices that hold photos, and the active ones. It applies as it changes, so it has no Done.
- Paste lists first the groups that carry a change; the others are under one collapsed row, "7 without changes", which says
  once that pasting them resets them. What is ticked by default, and what a paste writes, do not change.

What building it settled:

- In a short window (a phone in landscape) and from 840 dp wide (a tablet) the bottom bar is one row: the marks, with
  room between a flag and the stars, then the buttons. In between the marks and Edit stay together in the middle. A
  conflict's button is beside Edit, and above it with large fonts. The bars' veil is dense enough for "2 of 17" to
  read over a white sky.
- The marks answer before the database does, and writes go in the order of the taps, also after the viewer is left.
  Once its write has ended a mark gives way to the database, so a sync is never hidden by it.
- The information is a panel beside the photo from 840 dp; Info at the top opens and closes it. With large fonts a
  value goes under its label.
- **No sheet opens over another.** One that leads to a second gives it its place and comes back after it: the date
  range of the filters, renaming or deleting a version, typing a preset's strength. What nobody asked for (the gallery
  access offer, the notice of a hand-off, a preset link) waits until no sheet is open
  in its window.
- Whatever deletes or forgets asks, also what used to act at once: Remove from library, Delete conflict copies, and
  Remove from Reveal for a photo without edits. The text says what is lost and what stays, as the code does it: Remove
  from Reveal forgets a photo another app sent, and only hides a folder's or the server's; Delete from server may
  delete the last copy; Remove from library cannot be undone in Reveal.
- The conflict sheet is a choice and its own confirmation: a tap picks the version to keep, the red button deletes the
  other. Nothing is picked beforehand. When another device resolved it meanwhile, nothing changes and a message says so.
- In Versions, a copy's Rename and Delete are in its ⋯.
- The filters are chips with their counts, as in Hoard, not rows: there are too many short choices for rows. "Custom
  range…" has no count and is always there. A camera, lens or date appears once its count is known.
- A sheet whose rows act on tap has no Cancel. Export XMP says in the sheet, which stays open, when the picked folder
  is not the photos': a message would be behind it.

### C. Editor

- **Top bar on a phone**: back, the file name (without its extension when it does not fit), undo, redo, ⋯ and **Export** as
  a labelled button. On a tablet the filmstrip toggle moves to ⋯. The name is what gives way: at a font size where not
  even `DSC01234` fits, the bar has none and ⋯ has it as its title. In a mode Export is neutral: Done is the primary button.
- **Compare** is a button on the photo's top corner, opposite the histogram: hold shows the original, a tap toggles the last
  compare view. The views (split, side by side) are a labelled choice in ⋯ › Compare. Holding the photo still shows the
  original. "Before" and "After" are labelled as a pair under it. While
  cropping, the frame's handles own the corners: Compare, held for the original, is at the end of the Crop | Transform row.
- **⋯** is a sheet: History, Versions (Save snapshot, Create virtual copy), Edits (Copy, Paste, Previous, Reset), View (Compare,
  Histogram, clipping, Filmstrip).
- **Tool strip**: on a phone the items are sized so that the last visible one is cut in half, in every language, whenever
  more follow; the active tool is scrolled into view. Crop's, Heal's and a mask's labelled actions are the same strip.
- **Crop and Heal end with words**: "Cancel" and "Done" at the bottom. Crop's actions have labels under their icons in the
  row that scrolls; the most used come first (rotate, flip, straighten line), and the turn icons do not look like Undo and
  Redo. Heal's "Hide spots", "New source" and "Delete" and a mask's "Show mask" and "Invert" are labelled. Heal's hint
  shows until there is a spot, the number of spots only after that.
- **Numbers** follow the app's language everywhere, with a real minus sign.
- **Editor sheets** (presets, mask chooser, paste, snapshot, create preset) take the shape of B in the editor's colours.

### D. Export

- The sheet leads with the presets, then one grouped card of rows with their values: Format ("JPEG, quality 92"), Size ("Full,
  6024 × 4024"), Colour space, Output sharpening, Metadata ("All, without location"), Destination ("Gallery"), File name
  ("DSC01234-edit.jpg"). A row opens its options in the same sheet, with back; options apply as they change.
- "Export", with the number of photos and the estimated size, is the button at the bottom, always visible.
- Only a problem is said on the first page (a photo that does not fit 4:5, a format this device cannot encode, no folder
  chosen). What Display P3 or a metadata choice means is next to its options.
- The remembered options, the presets and what an export writes do not change.

What building it settled:

- The button stays under the option pages too, so the estimate moves while the quality or the size does. A page is at
  least as tall as the first one: the button keeps its place. It gives way while the keyboard is open.
- "Save as preset" is a row under the card, not there while a built-in preset is exactly what is set; with a user's
  preset picked, the row is that preset ("Prints A3, changed") and opens Update, Save as a new preset, Rename and Delete. Deleting is asked in the sheet.
- The slider's numeric input is a page of the sheet as well (`RevealSlider(onTypeValue)`): no sheet opens over another.
- For a selection, the size row gives the choice's own number ("3000 px on the long edge"), since the photos differ,
  and the file name row the pattern's name; its page shows the first photo's as an example. Sizes are named by their
  numbers; "Instagram 4:5" and "Web 2048" are presets.
- The note of each metadata choice follows the switches: it lists what goes into the file.
- A preset whose format this device cannot write, or whose folder is not here, falls back as before (ADR 0025) and the
  first page says so. "No folder chosen" cannot happen: Folder becomes the destination once one is picked.
- The sheet, with its page, is still there after going to Settings for the author, and after turning the device.

### E. Settings

Hoard's rules (its ADR 0026 E): a row is a title and its value; a choice is one row that opens a sheet; no intros and no
subtitles; a sentence stays only for a loss, an exposure or something broken; headings only where two groups need telling
apart. Theme is a segmented control. From 840 dp the list and the page are side by side, the first page selected.

| Page | On the page |
| --- | --- |
| Settings | Photo server (its name or "Not paired"), Backup and sync (what waits, "No originals" or "Up to date"), Folders and access, Cache and storage (size); Appearance and language (theme), Editing and XMP; About (version) |
| Photo server | Server (a sheet with its version and what it holds of this device), Last sync, Sync now; Address (with plain HTTP's sentence under it); This phone; Pair with a new code; Unpair alone at the end with its one sentence. Plain HTTP and a failed sync each have a sentence. Unpaired: one line on what the server does, and "Pair" |
| Backup and sync | The switches, by name; hand-offs as a choice; what is waiting, only when something is |
| Folders and access | A row per folder with its backup mode as the value (a sheet explains the modes); Gallery access (Allowed / Partial / Not allowed) |
| Cache and storage | In use: one row per store with its size, empty ones not listed; a tap says what it holds. What to keep: the limit, the library's thumbnails (switch). Clear cache (an action) alone at the end; its sheet says what clearing keeps and removes |
| Appearance and language | Theme, Language |
| Editing and XMP | Read edits from XMP, Author, Copyright (each a row with its value and a sheet to edit it) |
| About | Version, Privacy (its own page, the text as today), Source code, Licence, Open source licences |

What building it settled:

- The switches of Backup and sync have names only, and a name does not say what a smart preview is. The last row, "What
  goes to the server", opens a sheet with one paragraph per switch.
- Reading edits from XMP is a row like Author and Copyright (On / Off), so that its sheet can say what an imported edit
  becomes and that Reveal never writes `.xmp` files on its own.
- What the server holds of this device (uploaded, only there, waiting to sync) is in the server's sheet, with its version,
  asked when the sheet opens.
- A pairing goes on when its sheet is closed: the row that opens the sheet says "Pairing…", and a failure opens it again.
- Unpair says how many changes the server has not received. Where a key would travel unencrypted, "New device" is the
  primary answer.
- "Upload over Wi-Fi only" rules the originals and the edited photos, and is enabled while either goes up.
- The server's thumbnails are listed in Cache and storage even when empty: their sheet explains the switch that downloads
  them. Clear cache is an action, not a red one: all it removes can be made or downloaded again.
- This phone shows its name on the server and the apps grouped with it; joining or leaving a phone is asked in a sheet.
- Settings is one navigation destination with its own stack of pages, so that turning or folding the device keeps the page
  and what is typed in it.

This departs from the hfps kit's settings guide on purpose, as Hoard does.

## Delivery

One PR per part, in this order: E (it also brings the grouped components), A, B, D, C. Each PR has goldens of every changed
screen on phone and tablet, light and dark where both exist, pt-BR, and one at 200 % font; an emulator run of its
gestures (the editor's need a real device); both languages; and updates `docs/plan/ux.md`, ADR 0005 and CLAUDE.md to what
is then true.
