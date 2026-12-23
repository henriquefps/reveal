# Changelog

All notable changes to Reveal are documented here. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and the project uses
[Semantic Versioning](https://semver.org/).

## [Unreleased]

### Changed
- Photos, Recent and Folders are the three places of the app, in a floating bar at the bottom of a phone (it steps aside
  while you scroll down) and in a rail on tablets and in landscape.
- The photos fill the screen, without a frame. The bar at the top has search, filters and ⋯; the active filters are a row
  above the first photo that scrolls away with it; a line under the title speaks only while photos upload or are looked
  for, or something is wrong.
- Folders is a page: a tap on a folder shows its photos, ⋯ has its backup mode, Export XMP and Remove, and Add folder is
  at the bottom. Photos from other apps and photos only on the server are listed there too.
- Selecting: long press and drag, sideways drags once something is selected, and the grid scrolls by itself at its edges.
  The photos stay under the finger. Export, Preset, Rate and Copy or Paste edits are named buttons at the bottom; the
  rest is in More, with what removes at the end.
- Marks in the grid are exceptions: the format only on the few photos that differ (JPG among RAW, or RAW among JPG), one cloud mark at a
  time (a failed upload or a photo Reveal can no longer read first), a sliders icon on edited photos.
- Messages show above the bar at the bottom, or under the top bar in the viewer and the editor, no longer cover
  controls, and a long one is not cut off by the next.
- Sort and group have their own sheet, in ⋯. About is in Settings.
- Viewer: Info and ⋯ (Versions, Resolve conflict) are at the top, the file name can be read with "2 of 17" under it,
  and Edit is a full-width button under the flag and the stars, which answer at once. In landscape it is all one row.
- Photo information lists only what the photo's files say.
- The library's sheets have one shape: folder backup, Export XMP, Go to date, date range, unavailable photos, conflict,
  photos from the server, gallery access, versions, presets and paste.
- Filters list only the choices that hold photos and the ones that are on, and have no Done: they apply as they change.
- Remove from library, Delete conflict copies and Remove from Reveal always ask first, and every such question says
  what stays. In a conflict, pick the version to keep, then delete the other.
- With several photos selected, Copy stays in the bar, disabled.
- No sheet opens over another: an offer or a notice waits until the open one is closed.
- Export: the sheet fits one phone screen. The presets come first, then a row per option with its value; a row opens its
  options in the same sheet, with back. The Export button, with the number of photos and the estimated size, stays
  at the bottom, and what an option means is next to it.
- Export shows only problems on its first page, now also when a preset's format or folder is not available on this device.
- Export › Metadata shows the author and copyright and leads to where they are set; the sheet is still open on the way back.
- Deleting an export preset asks first, and a changed one can also be saved as a new one.
- Export › File name shows the name the photo will really have.
- Editor, top bar: the file name can be read, Export is a labelled button, and Compare moved to the photo's top corner
  (hold for the original, tap for the last view; the views are in ⋯ › Compare). ⋯ is a sheet in groups, and has the
  tablet's filmstrip switch.
- The tool strip always shows when more tools follow, and scrolls to the open one.
- Crop, Heal and Masks say what each action does, and end with "Cancel" and "Done". Heal's hint goes once there is a spot.
- The editor's numbers follow the app's language (0,70 in Portuguese): sliders, number entry and history.
- Pasting edits lists first what the copied edit changes; the rest is under one row that says what pasting resets.
- Deleting a snapshot, and removing a preset pack from the presets' ⋯, ask first.
- Settings say what is set and nothing else: each row is a name and its value, and a choice opens in a sheet, applied on
  tap, with its explanation next to it. A sentence stays on a page only where something could be lost, travels
  unencrypted or is broken. Every page fits a phone without scrolling.
- Settings on a tablet or an unfolded foldable: the list and the open page side by side.
- With large fonts, a row's value goes under its name instead of being cut.
- Theme is a three-part control; language, cache size, each folder's backup, photos from other apps and reading edits from
  XMP are one row each. Author and Copyright are edited in a sheet, with Save.
- Settings › Photo server: the address has its own row; the server's version, what waits to sync, what this device
  uploaded and what only the server has are in the sheet of the server's name. Pairing opens in a sheet, and Unpair says
  how many changes the server has not received yet.
- "Upload over Wi-Fi only" says that it rules the edited photos too, and stays on hand while either kind goes up.
- Settings › Cache and storage lists only what takes space; a tap says what it holds. Clearing the library's thumbnails is
  in their sheet.
- Settings › About: a link to the source code; Privacy and the open source licences have their own pages.
- Unpair, Clear cache and the Photo server's other questions (same server at a new address, switch server, same phone)
  open as sheets.

### Fixed
- A conflict that another device resolved while its sheet was open no longer resets the photo's edit everywhere.
- Settings › This phone shows the app and the model with an older photo server too.
- When photos of a selection fail to export, the result says which ones by name, why, and what to do.
- The export sheet no longer closes when the device is turned, nor shows the result of an earlier export again.

## [0.11.0] - 2026-11-26

### Added
- Settings › Appearance and language: choose the theme (System, Light or Dark; it applies at once, and the editor
  stays dark) and Reveal's language (the system's, English or Português (Brasil)), independently of the phone's.
- Settings › About now shows the build number and a short privacy summary next to the licences.

### Changed
- Settings is now a short list of entries, each opening its own screen: Photo server, Backup and sync, Folders and
  photo access, Cache and storage, Appearance and language, Editing and XMP, and About. The former Sync screen is split
  between Photo server (pairing, status, Sync now, This device, Unpair), Backup and sync (what goes to the server, and
  when) and Folders and photo access (what each folder backs up, gallery access). The library's sync status and the
  "Pair" button of a hand-off open Photo server directly.

### Fixed
- Photos handed over from other apps (such as Hoard) no longer stop loading for good after several of them were opened
  at once: thumbnails, the viewer, previews, the editor and exports of those photos could all wait forever until
  Reveal was restarted.

## [0.10.0] - 2026-11-16

### Added
- Hoard's trash: photos of the server's NAS folders that you move to Hoard's trash leave the library instead of
  becoming photos that fail to open. A new Sync filter, "In Hoard's trash", lists them (as placeholders; they cannot be
  opened or edited there). Restoring them in Hoard brings them back with their edits, ratings and flags.
- One backup per phone with Hoard: folders of this phone that Hoard's backup covers show "Backed up by Hoard" in
  Settings › Sync and Manage folders. Reveal leaves their originals to Hoard and uploads one itself only if, a day after
  it needed backing up, the server still does not have it. Two devices never upload the same file at the same time.
- Photos Hoard frees from the phone after backing them up stay in Reveal as server photos, with their edits, versions,
  ratings and flags.
- GIFs are photos too: they show in the library (badge "GIF") and open in the editor as their first frame.
  Screenshots, stickers and GIFs that Hoard backs up from the phone show as server photos like any other.

### Changed
- "Originals over Wi-Fi only" now says it applies to the originals Reveal still uploads itself.
- "Delete from server" tells you when a file stays on the server because it is in this phone's backup by Hoard.
- A folder photo whose file disappears no longer leaves the library at once while Reveal is paired: it waits, hidden,
  until the server says whether Hoard freed it (at most a week).

### Fixed
- An edited photo whose file was deleted from the server's NAS (or emptied from Hoard's trash) shows as unavailable,
  with "Remove from Reveal", instead of a cell that fails to open. If you removed it and its file comes back, it shows
  again.

## [0.9.0] - 2026-11-15

### Added
- Navigate a large library by date (W3/D, docs/adr/0006 "W3/D"): the grid groups photos under a header per month
  (with its photo count) and, by default, a sub-header per day; "Group by month" / "Group by day" in the sort menu
  (remembered). The current month stays pinned at the top of the grid; photos without any date close the grid in a
  "No date" group. Dates are the capture time on the camera's clock (the file's time when there is none) and follow
  the device's language ("Novembro de 2026").
- A fast scroller on the grid's edge: it shows while the grid scrolls (or while a pen hovers near the edge), and
  dragging its thumb jumps straight to any point with a bubble naming the month. TalkBack reads it as "Scroll by date"
  with the month shown and previous/next month actions.
- "Go to date" (⋯ menu, or a tap on the pinned month): every year with its twelve months and their photo counts,
  months without photos greyed; a month scrolls the grid to it.
- New filters: **Date** (this month, last 30 days, this year, on this day in earlier years, and custom ranges from a
  date range picker), **Camera** (make and model, with counts) and **Lens**. They combine with the other filters as
  before (OR within a group, AND across).

- **Export XMP** (W4, docs/adr/0026 "Amendment W4"): write `.xmp` sidecars (ratings, labels, flags and the edit) on
  demand, for the selected photos, a whole folder (Manage folders ⋯) or everything the current filter shows (⋯ menu),
  next to the photos or into a folder you choose. It runs in the background with a notification and tells you how many
  were written and how many were skipped. A folder you pick keeps its access until the export ends (so an export the
  system interrupts resumes, without writing duplicates); a folder picked for "next to the photos" must be the photos'
  folder or one above it.

### Changed
- Photos handed over by Hoard as copies in your gallery (MediaStore) now work like any other photo: Reveal asks once
  for access to all your photos so they stay openable later, keeps its own copy of the files the gallery cannot share
  (such as CR3, in Settings → Storage → "Originals from other apps", never cleared automatically), pairs a RAW in
  Downloads with its JPEG in Pictures, and no longer moves a readable local copy to the server's. Big batches (split
  in chunks of 200) arrive as one entry and are never cut by the 400-photo retention. The "Copying photos"
  notification appears only while files that need the sender's permission are copied or previewed (never for an
  ordinary gallery share with full photo access), names the sending app, stops at Android 15's time limit instead of
  crashing, and a batch interrupted by the system killing Reveal resumes from where it was.
- Reveal no longer writes `.xmp` sidecars on its own, anywhere (edits, ratings, flags, labels, hand-offs): they travel
  through the server, and Export XMP writes sidecars when you ask. The "Write edits to XMP sidecars" setting is gone.
  New folders and hand-offs are granted read access only; reading existing sidecars is unchanged.
- A sidecar another app creates later (darktable writes one star by default) no longer overrides a rating, flag or
  label you already have: the first read of a sidecar only fills what is empty; later changes in that file still win
  (the same rule as Hoard and its server).
- The database is at version 15: photos keep their camera make, model and lens. Photos indexed before read them again
  in the background (folders after their walk, hand-offs on start, Server photos within each sync's header budget),
  without marking anything for sync.
- Server photos without a capture time sort by their NAS file's time, or go to "No date", instead of the time their
  record arrived.
### Fixed
- Sync (W5, docs/adr/0018 "Amendment W5"): an edit of a photo from the server's NAS folders (or of a photo opened
  from another app) that nobody had rated, flagged or labelled never reached the other devices. The photo now goes to
  the server before its edit, an edit finds its photo on the other device by the file itself, and the first sync after
  updating sends such edits again (they then show up on the other devices). Applying a preset to hundreds of such
  photos no longer stops sync for good (the push stays within the server's limit of 500 changes).
- Pairing again with the same server (a new address, a new QR) no longer registers a new device: Reveal keeps its
  device, its place next to Hoard on the same phone and everything it had synced. When the old device was removed
  from the server, the new one keeps the sync state and rejoins Hoard's phone. A re-pair or a pairing after unpairing
  no longer turns every edited photo into a conflict copy. Reveal sends its device key only to the server it is
  paired with (a pairing code naming no server, or another one, never receives it), and on its own only when the host
  stays the same (a new port, or https; never from https down to unencrypted http on a public address): any other host
  first asks "Same server at <host>?", with a warning when the
  address is neither https nor private ("New device" pairs again without sending the key). Settings → Sync has "Pair
  with a new code" for a server that moved.
- "Pair with a new code" no longer unpairs silently when the code is for another server: a code naming another server
  is refused with "Switch server" (through the usual Unpair confirmation; it pairs first, so a failed pairing keeps
  the paired server and everything it synced), and a code naming none that turns out to be
  another server asks "This code is for another server" (Cancel keeps everything; the dialog says the other server
  already registered this device, to remove there).
- An edit held back while its photo's file was being read now goes up on its own when the server refuses that photo,
  instead of waiting forever.
- An edit of a photo whose file Reveal had not finished reading, already on the server from an earlier version, no
  longer becomes a conflict copy when it goes up again; and it goes up as soon as another device's edit names that
  photo.
- Photos from Hoard (W4): a camera's `IMG_0001.JPG` no longer pairs with a Hoard `IMG_0001.CR3` of the same name; a
  RAW and its JPEG that arrive in different parts of a big batch still become one photo; the originals Reveal keeps
  for Hoard's Downloads copies are no longer left behind (backups of photos the server holds, a failed re-copy, a
  shot that is a folder's photo); a copy that would fill the phone is refused and reported; a batch keeps going when
  the screen rotates; the parts of a big batch stay until their previews are made, so photos do not end up blank.
- The photo access offer for Hoard's photos is asked once on its own, only for Hoard's photos (also over the editor
  for a single photo), and the older offer for gallery shares has its own wording again.
- Photos from Hoard: going back to Hoard right away no longer stops the copies of its photos half-way (Reveal keeps
  access while it copies, with a short "Copying N photos from Hoard" notification), the extra parts of a big batch no
  longer stay open over Hoard, a copy that still fails is reported ("N photos could not be copied; Reveal will use
  their previews"), and two copies at once no longer delete each other's temporary files. Files at the top of
  Pictures, DCIM or Download pair only with files there.
- The photo access offer for Hoard's photos is marked answered only when it was that offer you answered.
- A preset batch or XMP export that Android stops in the background (not your Cancel) is resumed instead of dropped.
- Export XMP to a chosen folder: a photo whose own sidecar is malformed now gets a fresh sidecar there (its own file
  is still left alone).
- Export XMP: cancelling (or a failure of) the running export no longer drops the exports queued after it, and an
  export that never ran no longer keeps its folder's access forever; a sidecar write that is cancelled or refused no
  longer leaves an empty `.xmp` behind.
- A large library no longer stalls the phone at start (W3/C, docs/adr/0018 "W3/C"): with about 21,000 photos on the
  server, every grid thumbnail of a server photo and every server header opened the original through a content
  provider proxy (an appfuse mount through the storage service per photo), and the photos other apps handed over were
  all opened again at start and on every filter change. Now nothing reads files before the first frame, the server
  describes its photos (capture time, size, orientation) without any file being opened, the grid shows the server's
  thumbnails, other apps' files are opened at most four at a time, paced, and the access check of photos from other
  apps runs once in the background, skipping the photos your server holds.
- Hoard's "busy" answer (Hoard 2.0.1) is waited out instead of marking a photo from Hoard unreadable.
- Re-opening a server photo you opened or edited lately is instant: its original stays on this device (the last 50
  opened in 7 days), whole, and opens as a plain file.

### Added
- Library thumbnails: a small thumbnail of every photo on your server, kept on this device so the grid scrolls offline;
  fetched on Wi-Fi while the phone charges or is idle (Settings -> Storage -> "Keep thumbnails of the whole library", on
  by default; about 16 KB per photo, evicted last).
- Settings -> Storage lists library thumbnails and kept originals as their own rows.
- Server-reference hand-offs (W3/H): a photo the paired server holds opens from the server through Reveal's own
  pairing, never through the sending app; not paired / another server / server not answering / photos not found each
  get a clear sheet, and a batch that waited for a pairing opens after it.

### Changed
- Hand-off contract (W3/H, docs/adr/0011 "Amendment W3/H"): photos the sender's paired server holds are handed over as
  server references (`SERVER_ITEMS`) instead of content URIs, and `CULLING_VERSION` 2 adds per-field dates and authors
  for URI items (last writer wins, equal times broken by the ordinal device id).
- Photos handed over from other apps whose file your server holds become server photos (same edits, ratings, versions;
  they stay in "Opened from other apps"), so Reveal reads your server's copy rather than the other app's file.

## [0.8.0] - 2026-11-15

### Added
- Export formats (W2/E, docs/adr/0009 "W2/E"): **PNG** (8 or 16 bits), **16-bit TIFF** (Deflate, for further editing),
  **AVIF** (8 or 10 bits) and **HEIF in Display P3** (8 bits, 10 where the device's HEVC encoder takes 10-bit input),
  next to JPEG. Every format embeds its ICC profile (sRGB or Display P3); HEIF and AVIF also say their colour in the
  file's `nclx` box, PNG, TIFF, HEIF and AVIF carry EXIF and XMP. The sheet shows only what the device's encoders can
  write (on the Galaxy Tab S9: all of them, 10-bit HEIF through the Qualcomm HEVC tile encoder, AVIF through the
  platform's software AV1 encoder).
- Output sharpening (screen, matte paper, glossy paper; low, standard, high), applied at the export's size after
  resizing; off by default.
- "Original file": the original as it is, under its own name, optionally with an XMP sidecar carrying the edit and the
  rating/label/flag (to a folder or the share sheet; the gallery holds images only).
- Export presets carry the new options; the built-in presets are unchanged.

### Removed
- The "Design system" page (library menu): its component goldens now live in `:core:designsystem` tests.
- Culling syncs with Hoard through hoard-server (R0.8, docs/adr/0027): rating, pick/reject and colour label sync one
  field at a time on the server's culling records (Hoard ADR 0016), so a rating made in Reveal and a pick made in
  Hoard at the same moment both survive; decisions made offline keep their time; a label longer than the server takes
  stays on this device. Ratings Hoard (or the server's web gallery) sets appear in the library within one foreground
  sync (about 20 s on the emulator), and Reveal's go up within a few seconds. Older servers keep today's behaviour.
- Edited photos in the server's gallery (Hoard ADR 0020, hoard-server 0.9.0): once an edit settles, Reveal renders
  it (2560 px, JPEG, every tool including AI masks and Remove) and uploads it to the shot on the server, virtual copies
  as copies, so the web gallery and Hoard show the photo as finished in Reveal; an unchanged edit is never sent again,
  a rename sends no image, a reset or deleted version is removed there. Over Wi-Fi like the originals; Settings ->
  Sync -> "Edited photos for the gallery".
- Settings -> Sync -> This device (Hoard ADR 0017): how the server knows this phone, Hoard on the same phone, and a
  one-tap "Same phone?" question after pairing when Hoard is paired from a phone of the same model. Reveal reports its
  app id (with the build variant: `reveal`, `reveal-debug`, `reveal-bench`), manufacturer and model.

### Fixed
- Heal mode (FIX/D): in the landscape and tablet controls column the selected spot's New source and Delete were squeezed
  to nothing by the row they share with Visualise spots and the spot count (Delete could not be tapped); the row now
  wraps. `HealFlowTest` checks that both keep their size.
- XMP sidecars (docs/adr/0027): writing an edit no longer rewrites the rating, pick and label in the sidecar, and a
  rating or pick writes only that; a reject read from a sidecar (`xmp:Rating="-1"`) keeps the photo's stars; a changed
  sidecar re-applies only the fields that changed in it (a label changed in Lightroom no longer brings back an old
  rating). Values another app hands over that the server already has are not sent back to it.

### Changed
- Database v13 (culling and edited-preview tables). `scripts/sync/local-server.sh` pins `hoard-server:0.9.0`.
- Faster everywhere it is felt (W2/P, measured on the Galaxy Tab S9 Ultra): Detail and the local Effects run at half
  resolution while the photo is fitted (zoom, export and 100 % unchanged), so a drag of any Detail or Effects slider
  with every tool on costs 1.4-2.5 ms per frame instead of 3-6; the library grid decodes thumbnails at the size it
  draws them and builds lighter cells (flinging 10,000 photos: p90 11 ms per frame, was 18; p99 15, was 26); a RAW
  opens to its first developed frame in about 1.3 s instead of 2 (the analyses run beside the upload, not before it);
  and the app ships a Baseline Profile (cold start to the library grid 456 ms, was 547).
- Measurements: the `:benchmark` module (Macrobenchmark: cold start, library fling, editor open; Baseline Profile
  generator) drives the minified bench app, which now also serves the 10,000-photo test library
  (`scripts/bench/macrobench.sh`).
- The sync server moved to Hoard (SRV/M): it is now `hoard-server` (github.com/henriquefps/hoard, `server/`, image
  `ghcr.io/henriquefps/hoard-server`), and `sync-server/` and its workflows are gone from this repository. The protocol
  did not change (`/v1`, `rvk1_` keys, `revealsync://` pairing); the protocol of record is Hoard's ADR 0013 (ADR 0017
  is marked superseded). `scripts/sync/local-server.sh` runs the pinned `hoard-server:0.4.0` image; the fingerprint
  vectors are copied under `core/image/src/test/resources/`.

## [0.7.1] - 2026-11-14

### Fixed
- Healing (FIX/H, docs/adr/0023 "FIX/H"): dragging a spot, its source or its size moves only its outline; the repair
  is computed once on release, with the Remove progress while it runs. Healing never runs on the drawing thread any
  more (the editor no longer freezes while a Remove recomputes), and every fill that is no longer wanted (the spot
  moved again, the mode was cancelled, the photo closed) stops at once instead of running on until the app is killed:
  on the Galaxy Tab S9 a 30-frame drag of a 300 px Remove stroke on a 24 MP RAW used to queue 7.3 s of Patch fills
  (75 s with AI) after the release, now 0.28 s (2.8 s with AI).
- Remove is faster on big photos: Patch searches big holes on a crop scaled to the hole (copying the photo's own
  pixels at full resolution, so it stays sharp) and the healing code is warmed up when a photo opens; a new 300 px
  Patch stroke on a 24 MP RAW shows in 0.7 s on the Tab S9 (was 1.5 s), a moved one in 0.3 s.
- The healed photo is visible inside the Heal mode: only the selected spot shows its painted area, the others a thin
  outline, and an eye button hides the outlines.
- Library thumbnails and the viewer show every edit: a crop, a turn or a Transform made the edited thumbnail fail
  (the original was shown instead), and healing spots were missing. Remove spots use the editor's fill (kept on disk
  with the AI masks, Settings → Storage) or one made at the thumbnail's size, in the background.
- Crashes while healing a RAW: the full-resolution image could be read by the zoom and Remove at the same time, or
  after the photo closed.

## [0.7.0] - 2026-11-14

### Added
- Virtual copies (M5/V, docs/adr/0025): several independent edits of one photo, each a cell of its own in the library
  with its name on the badge ("Copy 1", renamable), its own history, snapshots, thumbnail and exports. Create one from
  the library's selection menu, the viewer's new Versions sheet (a copy of the edit on screen or of the original) or
  the editor's More ⋯ (the editor moves to the copy). The viewer pages through copies and the filmstrip steps through
  them; a copy can be renamed or deleted (never a photo's last version). Ratings and flags stay the photo's (one XMP
  sidecar per file, shared with Hoard). Copies sync like versions and stay apart from sync conflict copies.
- Snapshots: named saved states of a version's edit, at the top of the History panel and in More ⋯ ("Save
  snapshot…"); a tap applies one as a single undoable step ("Snapshot: <name>"), each can be renamed or deleted.
  Snapshots travel inside their version's sync record.
- Export presets: a Presets row in the export sheet (single and batch) with "Instagram 4:5", "Web 2048" and "Full
  quality" built in; save the current options as a preset, pick one in one tap, update it with changed options,
  rename or delete it. User presets sync (one setting record each); a folder destination another device cannot use
  falls back to Pictures/Reveal.
- XMP portability (M5/X, docs/adr/0026): each edited photo's sidecar carries its edit, in Reveal's own `reveal:`
  block (the full recipe, compact, with its ancestry) and as the Camera Raw values other apps read (exposure, the
  tone sliders, white balance, presence, sharpening and noise reduction, vignette, grain, lens switches, defringe,
  transform, curves, HSL, black & white, colour grading, crop and straighten, orientation; approximate by nature).
  Written 2 s after the last change, off the main thread, merged into the existing sidecar (other apps' fields kept).
- Edits read back from sidecars: another device's Reveal edit (no sync needed) or Lightroom's basic edit comes in as
  one "Imported from XMP" step you can undo; a sidecar older than the photo's edit is rewritten; edits changed on
  both sides become a conflict copy, chosen like a sync conflict. Lightroom's own defaults are never imported.
- Settings → XMP sidecars: "Write edits to XMP sidecars" and "Apply edits from XMP sidecars" (both on).
- Healing (M5/H, docs/adr/0023): the Heal mode next to Crop. Tap a dust spot or blemish to heal it (the source is
  picked automatically and can be dragged), paint over longer marks, or switch to Clone, Remove (content-aware fill of
  bigger objects, computed once with a progress indicator) and Red eye. Size, feather, opacity and darkness per spot;
  S Pen pressure sets the stroke size and a hovering pen shows the brush; Visualise spots shows a high-contrast view
  to find sensor dust. Every spot is one history step; Cancel returns to the spots the mode started with; the
  Healing group pastes spots (not in the default paste choice). Repairs happen on the original pixels before every
  other adjustment, the same in the preview, at 100 % and in exports. Keyboard: `H`, `[`, `]`, `V`.
- AI Remove (M5/R, ADR 0024): the Heal mode's Remove offers "AI" (new spots use it) and "Patch". AI fills the
  object with an on-device inpainting model, the same in the preview, at 100 % (with grain matched to the photo where
  the fill is enlarged) and in exports; when the phone is short of memory the spot is removed with Patch and the
  controls say so.
- AI Remove's model (M5/R, ADR 0024): big-LaMa, an on-device inpainting network (Apache-2.0), bundled with int8
  weights (53.6 MB) and run entirely on the GPU by LiteRT: 272 ms a fill on the Galaxy S24 Ultra (3.8 s to compile
  the first time; the compiled programs are kept, so later sessions start faster), 7 s on a CPU. `:core:ml`
  `InpaintService` fits a crop to the model's 512 x 512 input, paints the hole and keeps every other pixel; fills are
  cached on disk (Settings -> Storage, "AI masks and fills").
- `scripts/ml/convert_big_lama.py` (the authors' checkpoint to LiteRT, the Fourier units as DFT matrix products,
  checked against the original) and `scripts/ml/convert_int8_weights.py` (int8 convolution weights, standard
  library, pinned like a download).

### Changed
- AI masks are made once per photo and shared (M4/F): the editor, an export and the library's thumbnails find each
  other's masks in the masks cache, keyed by the file's fingerprint and the model input's size (the editor used a
  hash of its own proxy, which an export never reproduced). An export with sky and subject masks of a 24 MP RAW
  takes about 1.8 s less when the masks exist (4.6 s instead of 6.4 s on the S24 Ultra, models freed).
- Edited thumbnails with AI masks (library grid, filmstrip) and the presets' live previews now show the AI parts: the
  grid draws the thumbnail without them at once and replaces it when the masks are ready (computed one photo at a
  time in the background, or read from the cache); the presets' previews render again when a mask arrives.
- The library's selection, "Edited" filter, edited badge and filter counts go by grid cell (version), so a virtual
  copy is selected, exported, pasted onto and counted on its own. Database v12 (`snapshots`, `export_presets`).
- The About screen lists LiteRT and the bundled ML models (shipped since 0.6.0).

### Fixed
- `HandoffFallbackTest` expected the editor's "share it again" error from the grid for a hand-off with no grant and no
  preview; since 0.5.2 such a photo is unavailable and its cell opens the explanation sheet. The test now checks that.

## [0.6.0] - 2026-11-13

### Added
- Masks in the editor (M4/B): the Masks tool lists the photo's masks as coverage thumbnails with "+", and each mask's
  parts and local adjustments (Light, Colour, Effects, Detail). Create Subject, Sky, Background, People and its parts
  (hair, face skin, body skin, skin, clothes, eyes, irises, lips, teeth, eyebrows), linear and radial gradients, a
  brush, colour and luminance ranges; combine parts with add / subtract / intersect and invert; rename, duplicate,
  invert, reorder (long-press drag) and delete masks. Gradients have on-photo handles that follow crop, rotation,
  lens corrections and zoom; the brush paints live (size, feather, flow, density, erase, auto mask) with S Pen
  pressure (flow or size), the pen's eraser end and its side button; the colour range has an eyedropper, the
  luminance range a luminance map, the subject taps to add or remove. A tinted or black-and-white overlay shows the
  selected mask (`O`), automatically while drawing. Every change is one named history step; masks are pasted with
  the Masks group (replacing the photo's masks). Keyboard: `M`, `[`, `]`, `O`, `E`. Exports render AI masks too.
- Masks in the develop pipeline (no editor UI yet): linear and radial gradients, brush strokes, colour and luminance
  ranges and AI masks, combined with add / subtract / intersect and invert, each with the local adjustments
  (temperature, tint, exposure, contrast, highlights, shadows, whites, blacks, texture, clarity, dehaze, hue,
  saturation, sharpness, noise and a colour tint). The same in the preview, at 100 %, in exports and in thumbnails;
  docs/adr/0022.
- Debug builds only: a "Mask lab" in the editor's More ⋯ menu runs the candidate on-device mask models (people and
  their parts, sky, subject by tap or automatically) on the open photo and tints the mask, with edge refinement and
  timings, to judge them before M4's masks.
- `:core:ml`: on-device mask models through LiteRT, pinned model files fetched at build time, guided-filter edge
  refinement (CPU reference and GPU pass); the choice of models is in docs/adr/0021.
- M4/C, groundwork for AI masks (no editor UI yet): release builds now carry the on-device mask runtime and four
  models (people and their parts, subject, sky, face landmarks), all offline. One service makes every AI mask kind:
  subject (automatic seeds from faces or saliency, plus taps), background, sky, people, hair, face skin, body skin,
  skin, clothes, and new eyes, irises, lips, teeth and eyebrows drawn from face landmarks; masks are cached on disk
  ("AI masks" in Settings -> Storage, cleared by "Clear cache").
- The sky model is converted at build time so it runs entirely on the GPU (dilated convolutions, a single sky
  output), with the same masks as the published model; edge refinement now runs fully on the GPU too, with per-kind
  settings (finer for hair, wider for skies with branches).
- Debug builds: the mask lab offers the face parts (eyes, irises, lips, teeth, eyebrows).
- Brush strokes in the mask engine: density (the most a stroke paints), pen pressure on the flow, the size or both,
  and the auto-mask (a stroke only covers colours like the one under the brush), the same in the preview, at 100 % and
  in exports; docs/adr/0022.

### Changed
- Pasting edits and "Previous" leave masks out unless you choose them (a mask's shape belongs to its photo, like a crop).
- Masks are much faster on the GPU (measured on a Galaxy Tab S9 Ultra): painting a stroke redraws only where it
  paints and runs at the display rate, a mask's slider redraws only where the mask reaches, and global sliders with
  masks on no longer recompute the masks that do not depend on them; the output is unchanged.

## [0.5.5] - 2026-11-12

### Changed
- One library: the start screen shows all your photos in one grid, newest first: this device's folders, photos opened
  from other apps and the photos on your sync server, each once. Photos that are not on this device keep a small cloud
  badge; photos waiting to upload show it too.
- Filters you can combine: Source (each folder, Opened from other apps, Only on the server), Culling (Picked,
  Starred, Rejected), Edits, Type (RAW, JPEG) and, while paired, Sync (Synced, Not synced). Choices in the same group
  add up, groups narrow each other. Active filters show as chips above the grid (tap × to remove, or Clear all), and
  the last combination is remembered. "Rated N★ or more" became "Starred" (any rating).
- The top bar: Recent, Folders (add, remove, back up, or show one folder's photos), a compact sync status that opens
  the Sync screen, and Settings. The list of places (All photos, Opened from other apps, Server, folders) is gone.

### Fixed
- Scrolling quickly past many photos from other apps that Reveal can only show from their preview no longer runs out
  of memory: their thumbnails are made one at a time, and a thumbnail that cannot be made shows its placeholder.

## [0.5.4] - 2026-11-12

### Fixed
- Portrait photos from the "Server" place (shot with the camera held upright) no longer show stretched across a
  landscape screen: their orientation now travels with sync, and photos already synced read it again from the server.
- Opening a photo on a second device no longer makes a conflict copy or a second version of a photo edited on the
  first: the automatic lens correction a newly opened photo gets is no longer counted as an edit.

### Added
- Resolving a conflict: tapping a conflict copy (or "Resolve conflict" in the viewer) shows both versions side by
  side, with the device and time of each edit; "Keep this one" keeps it on every device (keeping the copy makes it the
  photo's main version).
- Settings → Sync: "Photos opened from other apps" backs up only the photos you edit (new default; existing installs
  switch to it) or everything. Originals already on the server stay.
- Settings → Storage: how much Reveal uses (thumbnails, server files, previews of photos from other apps, other caches,
  the library and edits), "Clear cache" (never your edits, never a preview that is a photo's only copy) and a maximum
  cache size (2 GB by default; the least recently used go first). Reveal never copies or moves your photos.

## [0.5.3] - 2026-11-12

### Changed
- The "Server" place lists only photos that open: their original (any file of the shot) or their smart preview is on
  your sync server. Photos the server only describes (ratings and edits of a photo whose file is elsewhere) are kept
  and join the photo when it shows up, but no longer fill the grid with "Unavailable" squares.
- New folders back up only the photos you edit. Adding a folder while paired asks once: "Only photos you edit"
  (preselected) or "Everything". Existing folders keep their setting; Settings → Sync shows each folder's mode.
- Removing a folder while paired asks "Also delete from the server?" (unchecked when the folder has edited photos).
  Yes: its photos, edits, backed-up originals and previews leave the server and your other devices. No: the photos
  backed up there move to this device's "Server" place with their edits and stay editable from the server copy.
  Either way, unedited photos with nothing on the server stop being listed anywhere.
- The "Unavailable" filter chip is gone; the placeholder stays for this device's own photos whose file can no longer
  be read.

### Added
- "Delete from server" in the "Server" place's selection menu (asks first; the edits go too, on every device).
- Sync server: `DELETE /v1/originals/{fingerprint}` (any paired device; kept while a live photo record names the file,
  never for NAS files), and deleting a photo record releases the smart preview it named.

### Fixed
- A photo with the cloud badge in "Server" that would not open: for a RAW + JPEG shot only the RAW is backed up, but
  the app trusted the photo's flag for the JPEG too and asked the server for a file it never had (`404`). What the
  server holds is now known per file, and a shot opens from whichever of its files is there.
- Adding a folder again (or adding on another device a folder whose photos are backed up) no longer creates a second
  photo on every device: the folder photo takes the server photo's id, edits and ratings.
- The device that removed a folder now still sees its backed-up photos under "Server" (they never came back past its
  sync cursor).
- One-off clean-up on the first sync after updating: this device's records of photos it lost come back (and show
  under "Server" when they open), duplicate records of the same file are tombstoned, and records that only described
  an unedited photo this device no longer has are deleted. Logged with counts only.

## [0.5.2] - 2026-11-12

### Added
- Photos Reveal cannot show at all (their file is unreadable and there is no server original, no preview anywhere:
  for example an old hand-off whose temporary access ended) are no longer empty squares. The grid, the filmstrip and
  the viewer show a placeholder with the file name and "Unavailable", keeping the rating, flag, edited mark and
  selection. Tapping one explains why and what to do: open the app that shared it to share it again, allow access to
  your photos (gallery), try again, or remove it from Reveal (it asks first when the photo has edits, which go too).
- An "Unavailable" filter next to "All" in every place that has such photos, so you can select them all and try
  again or remove them at once. Opening a place re-checks in the background whether they can be read again.

### Fixed
- Photos another app handed over (Hoard's picks from a network share, a gallery share) open again after that app's
  access ended. When your sync server has the original (the CloudCheck badge), the editor, the viewer, the grid and
  the export read it from the server, full quality, without asking. Otherwise the photo opens from its preview
  (local, or the one on your server): editing works, the editor says "Preview only", and the export is at preview
  size (2560 px) with the warning. If the server cannot be reached, the preview opens instead of the server's copy.
- When there is nothing to open, the error says why and names the app that shared the photo, with a button to open it
  and share the photo again (or, for a gallery photo, to allow access to your photos).
- A library without folders but with photos other apps handed over now opens on "Opened from other apps" instead of
  looking empty (it still reopens the place you left otherwise).
- Every way an app can refuse a photo (an ended grant, a document it no longer serves) now counts as "can't read it",
  in the editor, thumbnails, sync and export alike.

### Changed
- Sync backs up the original of every photo you edit, even in a folder whose backup is off (like Lightroom): turning
  a folder's backup off now means "only photos you edit are backed up". Ratings, picks and labels sync without sending
  anything else. Removing an edit later never deletes an uploaded original.
- Smart previews are only made when a photo's original cannot go to your server (Reveal can no longer read the file,
  or the originals backup is off and the photo is edited), and they are about 40-55 % of their old size (about
  3.6-5 MB instead of ~9 MB for a 24 MP RAW) with no visible difference after editing; their grid picture is 1280 px. Previews
  that are no longer needed (an edit undone, the original now backed up) are removed from the server, and older
  previews are remade in the new format a few at a time on Wi-Fi. Older versions of Reveal cannot open the new
  previews: update every device.
- A photo only another device has, with no preview on the server, shows an "only on another device" badge instead of
  "smart preview only".
- Sync server: `DELETE /v1/blobs/{sha256}` lets a device remove a smart preview it uploaded once no photo names it
  (originals are never removed). Update the server along with the app; an older server keeps those previews until
  then.
- The grid's cloud badges say what they mean to TalkBack, and the viewer's info has an "Original" line: on this
  device, backed up, only on the server, on another device, or read from the server / preview only / unreadable for a
  shared photo, with what that means for editing and export. A shared photo Reveal can no longer read whose original
  is on your server now shows the server badge, not "preview only".

## [0.5.1] - 2026-11-12

### Fixed
- A photo another app handed over (Hoard's picks, a share) that is also in one of your folders (the SD card, the camera
  folder) is now one photo, the folder's, whichever came first: the picks, ratings and labels show in the folder (its
  "Picked" filter included) and go to its XMP sidecar, edits made on either are kept (both, as versions, when both were
  edited), and other synced devices see one photo. "Opened from other apps" still lists it with its batch.
- Photos you share from the Samsung Gallery no longer become blank once Reveal is closed: while Reveal can read them it
  keeps a local preview, so they still show in the library and the viewer, can be edited, and export at preview size
  (2560 px; the export sheet says so before you start). They are marked "preview only"; sharing the photo again gives
  back the full original. Photos shared before this version have no preview yet: gallery access (below) or sharing
  them again brings them back.
- Sync no longer retries originals it cannot read every few seconds: they wait until Reveal can read them again and
  their smart preview goes to the server instead. A blob run that moves nothing forward does not start another one at
  once.
- Smart previews that failed with "IllegalArgumentException" for some photos: a document its app no longer serves is
  now treated as unreadable (not as a broken file), and previews never fail on unusual values in a photo or its lens
  profile. The log names where any remaining failure happens.

### Added
- Optional gallery access: when a photo the gallery shared can no longer be read, the library offers once to let Reveal
  read your photos (selected photos only is fine), so those photos get their full thumbnail, export and backup back.
  "Not now" is remembered; Settings → Gallery access turns it on later (docs/privacy.md).

## [0.5.0] - 2026-11-12

M3: presets. Built-in presets designed on real photos, live previews of each preset on your photo, strength,
your own presets and packs (file or link), batch apply, smart presets that correct each photo first, and a
face-aware Auto.

### Added
- Import presets from a link: paste an `https://` link in the presets panel (⋯ → Import from a link…) or share a
  link to Reveal. Reveal names the site and downloads only after you confirm, with progress and Cancel, at most
  32 MB, secure links only; the file is checked like one you open, and a pack lands on trial as usual. Nothing is
  ever fetched in the background (docs/privacy.md lists all of Reveal's network use).
- A `bench` build (minified like a release, its own app id) and `scripts/bench/release-bench.sh` to measure the
  release code on a phone or tablet: face analysis per photo and the preset grid's scrolling.

### Changed
- Finding faces and the subject is about 40 % faster (under half a second per photo on a phone), with exactly the
  same results.

### Fixed
- Applying a preset with a white balance to many photos at once now blends each photo from its own camera
  white balance ("as shot"), as the editor does, instead of jumping to the preset's value at 50 % strength. The same
  for smart presets that reset the white balance to as shot.

## [0.4.0] - 2026-11-12

MS: sync with your own server. Pair phone and tablet with the reveal-sync server by QR code; edits, ratings and
versions follow you between devices (a conflict keeps both edits), NAS photos appear under Server, and photos that
only live on a device are backed up.

### Added
- Presets (the first tool in the editor): a grid of live previews of every preset on the photo you are editing,
  groups, Favourites and Recent. Tap to apply (one undoable step; tapping another replaces it while you browse), then
  set its strength from 0 to 200 %: every setting the preset touches scales from your photo's value. "Create preset"
  saves the current edit with the settings you choose into a group; long-press a preset to favourite, rename,
  duplicate, move, reorder, export or delete it.
- Preset files: export a preset (`.revealpreset`) or a group as a pack (`.revealpack`), import either from the panel,
  by opening the file or by sharing it to Reveal. A pack shows its author, licence and link and stays on trial, so you
  can try it on your own photos before keeping it. The format is documented (ADR 0019) and strictly checked.
- Apply a preset to the library selection (strength included): runs in the background with progress and Cancel,
  one undoable step on each photo.
- Presets sync between your devices with your sync server (with their groups, packs and favourites).
- Auto sees faces and the subject: it exposes for the people in the photo (only when their faces are badly lit:
  darker and lighter skin keep their own brightness), protects bright windows without darkening faces, and its white
  balance ignores skin and keeps faces from turning green, magenta or blue. Faces are found on the device, offline,
  by an open model (MediaPipe BlazeFace, Apache-2.0) run in Reveal's own code; nothing leaves the phone. On the
  owner's test shoots Auto's brightness is now closer to the camera's (median error 4.8 → 3.4 L\*, faces 7.5 → 4.8).
- Smart presets: a correction computed from each photo (exposure from the subject and the faces, highlight and shadow
  limits, white balance with the skin guard, optional straightening) and then a style. The results are ordinary
  slider values, and a smart preset applied to many photos adapts to each one. Built-in: Natural portrait, Bright
  outdoor, Moody indoor, Clean auto.
- 36 built-in presets in nine groups (Smart, Natural, Portrait, Landscape, Black & white, Film, Matte, Warm, Cool).
- Sync with your own `reveal-sync` server (Settings → Sync): pair by scanning the server's QR code or pasting its
  link (the device key stays in the Android Keystore). Edits with their history, virtual copies, ratings, flags,
  labels and the export author follow you to every paired device, in the background and within seconds while the app
  is open; edits made elsewhere show up in the open editor. When two devices change the same photo, the other edit is
  kept as a "Conflict" copy next to it in the library (Delete conflict copies in the selection menu).
- The library's Server entry shows the photos only your server has (its NAS folders and other devices' photos);
  they open in the viewer and the editor straight from the server, read in pieces and cached. Cells show where an
  original is: also on the server, only on the server, or only as a smart preview.
- Smart previews: a developable copy (about 2560 px) of photos only this device has, so other devices can edit them;
  the editor opens it when the original is out of reach. Originals backup: photos only this device has are uploaded
  once (Wi-Fi only by default, per folder), resuming where they stopped; photos the server already has never are.
- Exporting a photo whose original is on your sync server downloads it first (with progress and Cancel); a photo
  whose original is only on another device waits instead of failing, and its export finishes by itself once that
  device backs it up. The server's NAS photos sort by capture time like your own.
- `reveal-sync`: `GET /v1/devices` names the paired devices (for "Conflict copy from <device>").

## [0.3.0] - 2026-11-12

M2: the full global toolset (tone curve, colour mixer, grading, B&W, effects, Detail at 100 %, optics,
transform and Upright), every drag at the display rate on the phone, and a real tablet editor. The sync server
ships in the repository; the app side of sync comes in 0.4.0.

### Added
- `reveal-sync`, the self-hosted sync server (`sync-server/`, ADR 0017): pairs devices by QR code (one revocable key
  per device), syncs edits, ratings and virtual copies with a change feed that never loses an edit in a conflict (the
  other edit becomes a virtual copy), backs up originals and smart previews with resumable uploads, and indexes NAS
  folders read-only so photos the server can reach are never uploaded and can be opened away from home. A setup page
  (English and Portuguese) manages devices, the backup folder and NAS folders. Docker image and static Linux
  binaries; the app side of sync comes next.
- Tone curve (Light → Tone curve): point curve for RGB and for red, green and blue separately (tap to add a point,
  drag to move, drag off to remove, double-tap to reset; Linear, Medium and Strong contrast presets) and a parametric
  curve (highlights, lights, darks, shadows with movable splits), with the photo's histogram behind the curve.
- Colour mixer (Colour → Colour mixer): hue, saturation and luminance for red, orange, yellow, green, aqua, blue,
  purple and magenta, with smooth transitions between colours, and a targeted adjustment: drag up or down on the
  photo to change the colour under your finger.
- Colour grading (Colour → Colour grading): shadows, midtones, highlights and global colour wheels with luminance,
  blending and balance; 3-way view or one large wheel.
- Black & white: a Colour / Black & white switch in the Colour panel, with a grey mix per source colour, Auto mix
  and the targeted adjustment; colour grading tones black & white photos.
- Effects panel: Texture (medium detail such as skin and foliage, negative to smooth it), Clarity (midtone local
  contrast) and Dehaze (removes or adds atmospheric haze), all edge-aware with no halos; a vignette after crop (amount,
  midpoint, roundness, feather, highlights) that follows the crop; grain (amount, size, roughness) that keeps its size
  relative to the picture and looks the same in the editor, at 100 % and in exports of any size.
- Noise reduction now knows how noisy the photo should be (ISO and camera from the RAW), so an amount means the same
  at ISO 200 and ISO 12800.

- Optics panel: lens corrections from the profile the camera writes into Sony RAW files (distortion, vignetting and
  chromatic aberration), or from the lensfun database for other cameras and for JPEGs, with distortion and vignetting
  amounts; the panel names the profile it found. New RAW photos with a profile open with the corrections on (one
  "Lens profile applied" step you can undo); photos edited before keep their look.
- Remove chromatic aberration: from the lens profile, or estimated from the photo when there is none.
- Defringe: purple and green amounts with adjustable hue ranges, for colour fringes along high-contrast edges.
- Transform (Crop → Transform): vertical and horizontal perspective, rotate, aspect, scale and offset, with the crop
  kept free of empty corners; Upright (Auto, Level, Vertical, Full) straightens buildings and horizons from the lines
  in the photo, and Guided Upright follows 2 to 4 lines you draw on the photo (with a magnifier). Upright sets the
  sliders, so you can fine-tune them after.
- Auto straighten: the Auto chip next to the angle dial levels the photo from its own lines.
- Tablets and unfolded foldables (840 dp and wider) get their own editor: the photo in the middle with a filmstrip of
  the folder (or library view) underneath, the panel on the right (drag its edge to make it wider or narrower; the
  width is remembered) and the tool rail. Tap a thumbnail, use the arrow keys or swipe the photo to move to the next
  or previous photo without leaving the editor; each photo keeps its edit. The filmstrip can be hidden from the top
  bar.
- Rotating or folding/unfolding keeps the photo, the zoom, the open panel and sub-panel and every step.
- S Pen and stylus: the pen is precise (smaller grab areas on curve points and crop handles), and while it hovers it
  highlights the point or handle under it with its value (curve in/out, crop size, guide angle, the colour under the
  targeted adjustment). Finger touches are ignored while the pen is down (palm rejection); with a pen, the targeted
  adjustment follows the pen and the finger pans and zooms.
- Keyboard shortcuts: Ctrl+Z undo, Ctrl+Shift+Z redo, `\` before/after, ← → previous/next photo, Z zoom to 100 %.
- Library on tablets: the selection bar shows copy, paste, reset and export directly; the viewer shows the photo info
  in a side panel next to the photo.

### Changed
- On tablets, sheets (export, paste, numeric input) open as centred dialogs.
- Every Detail and Effects slider now keeps up with the 120 Hz display while you drag it, even with every tool on
  (noise reduction, sharpening, texture, clarity, dehaze, vignette, grain, tone curve, colour mixer and grading):
  the photo on screen is drawn from fewer, cheaper passes, and only the photo's area of the screen is redrawn.
- Luminance noise reduction keeps edges and fine lines better at high amounts; photos edited with it look marginally
  different (pipeline version 10).
- Tablets in portrait and foldables' almost square inner screens: the photo uses the whole width and the panel is
  docked at the bottom above the tool row; drag its top edge to make it taller or shorter (remembered). Landscape
  tablets keep the panel beside the photo.
- Pipeline version 9: lens corrections, defringe and the Transform (photos without them look exactly as before).
- Detail sliders respond faster while dragging: sharpening on its own now keeps up with the 120 Hz display, and
  luminance noise reduction drags cost about a quarter less. Colour noise reduction removes slightly more colour noise.
  Photos edited with Detail look marginally different (pipeline version 8).

### Fixed
- At 100 % on some tablets (Galaxy Tab S9 Ultra), a pixel row or column could be shown twice or skipped every dozen
  rows after a double-tap; 1:1 views now land exactly on the photo's pixels on every GPU.
- On lower-density screens (tablets), tapping the far end of a slider's track no longer opens the number entry meant
  for the value next to it.

## [0.2.1] - 2026-11-11

### Added
- Export: a Share button on the result shares the photos just saved (gallery or folder) without exporting again.
- Hand-off from Hoard: ratings, pick/reject and colour labels travel with the photos (`dev.hfps.reveal.extra.CULLING`,
  ADR 0011), so culling done on read-only folders shows up in Reveal; a sidecar edited since the last hand-off wins.
- Hidden XMP sidecars (`.<name>.xmp`) are read; the normal name wins when both exist, and Reveal keeps writing the
  normal name.
- Stable ids (UUIDs) on photos and versions, ready for sync (database version 5).
- Full-resolution zoom: zooming in past 50 % now shows the photo's real pixels instead of a magnified preview. The
  original is decoded in the background after the photo opens; the visible part is developed in tiles with the same
  maths as the export (the 100 % view is the exported pixels) and fades in within a fraction of a second. While a
  slider moves the fast preview shows, and the sharp tiles come back when you let go.
- Detail panel: sharpening (amount, radius, detail, masking, with a mask overlay while you drag Masking) and noise
  reduction for luminance (amount, detail, contrast) and colour (amount, detail, smoothness). Judged at 100 %; the
  zoomed-out view shows a matching approximation, and exports apply it at full resolution.

## [0.2.0] - 2026-11-11

### Added
- Library (start screen): add folders from the phone, an SD card or a USB drive (nothing is copied); they are
  indexed in the background and kept up to date; unplugged drives keep their thumbnails and show a warning.
- Grid with RAW+JPEG pairs as one photo, date headers, badges (RAW+JPG, edited, stars, pick/reject), filters
  (edited, not edited, picked, rated, RAW, JPEG), sort, search by file name, multi-select with drag, rate, pick,
  reject and remove from library. Tablets show folders and photos side by side.
- Ratings, labels and pick/reject are read from XMP sidecars (Hoard, Lightroom, darktable) and written back to them
  when the folder allows it.
- Full-screen viewer: swipe between photos, pinch or double-tap to 100 %, photo info, rate and flag, Edit.
- Edit history: unlimited undo and redo that survive closing the app, and a history list (More ⋯ → History) with
  named steps such as "Exposure +0.70" or "Paste edits"; tap a step to go back to it.
- Copy and paste edits, in the editor and on a selection in the library, with a chooser of what to paste (light,
  colour, profile, geometry, …); "Previous" applies the last edited photo's settings; reset all, reset a panel,
  reset to as opened, and "Reset edits" for a library selection. Every one of them can be undone.
- Export from the editor (Export in the top bar) and from a library selection: JPEG (sRGB or Display P3, with the
  colour profile embedded) or HEIF, quality, size (full, Web 2048, Instagram 4:5, long edge, megapixels,
  percentage), metadata (all, copyright only or none, remove location, keep capture time), to the gallery
  (Pictures/Reveal), a folder you choose, or Share (no copy stays behind), with file name templates and a live
  size estimate. Exports render at full resolution with the same pipeline as the preview and run in the background
  with a notification: you can close the app, cancel, and an interrupted export resumes where it stopped.
- Settings: author and copyright written into exported photos.
- Auto: one tap in the tool strip sets exposure, contrast, highlights, shadows, whites, blacks and vibrance (and the
  white balance when it is on Auto) from an analysis of the photo; the Light panel's Auto sets the Light sliders
  only. The result is ordinary slider values, one undoable step, and the same every time you tap it.

### Fixed
- A photo opened from another app could open with the edits and history of a different photo that had the same file
  name (cameras repeat `DSC00001.JPG` after a counter reset; two memory cards). Photos are now recognised by their
  content: the same photo keeps its edits even when it comes through another app or under another name, and a
  different file never inherits another one's edits.
- Cancelling an export while it was rendering could crash the app.
- The photo info sheet sometimes needed two presses of back (or two back gestures) to close on phones with a shorter
  screen or a larger font; one back now closes every sheet.

## [0.1.1] - 2026-11-10

### Fixed
- Colours at sharp edges could be off by a few levels on some phones (Adreno GPUs): the photo is now sampled
  exactly at 100 % and with a fixed level of detail when zoomed out, so an unedited JPEG matches its original.

## [0.1.0] - 2026-11-10

The first preview: open a photo and see it developed on the GPU.

### Added
- Open a RAW (Sony ARW, DNG, CR2/CR3, NEF, RAF, ORF, RW2, …) or a JPEG/HEIF/PNG/WebP from the system picker
  ("Open photo") or from another app (View, Edit, Share). Originals are read in place and never changed.
- The editor (always dark, neutral surround): the camera's embedded preview appears at once, then the RAW is
  decoded and developed by Reveal's colour-managed GPU pipeline and replaces it without a flash.
- Zoomable canvas: fit, pinch zoom, double-tap fit/100 %, pan with fling, hold to see the original.
- Develop panel (preview controls): exposure, white balance temperature and tint, live while dragging, and reset.
- Clipped highlights render neutral white instead of magenta.
- Friendly error screens for a damaged file, an unsupported format or camera, lost access to the file, an
  unsupported GPU or too little memory.
- About screen with the version and every third-party licence; English and Brazilian Portuguese.

### Foundations (developers)
- Android project scaffold: Gradle Kotlin DSL with convention plugins, modules `:app`, `:core:*`
  and `:feature:*`, Hilt, Room, Navigation Compose with type-safe routes.
- Release signing from the environment (`skv run reveal -- ...`), R8 and resource shrinking.
- Quality gates: Android lint, ktlint, detekt with Compose rules, aggregate `qa` task.
- Test setup: JUnit 4 + Truth, instrumented runner, Roborazzi screenshot tests.
- GitHub Actions CI, ADR 0001 (stack and modules).
- Design system (ADR 0005), RAW/image core from Hoard with linear LibRaw decode and proxies (ADR 0004), develop
  pipeline with CPU reference, GLES 3 renderer and parity tests (ADR 0002, 0003).
