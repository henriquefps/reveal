# ADR 0009: Export

Status: accepted (M1, Export). Date: 2026-11-11. Amended by W2/E (2026-11-14, "W2/E" below: formats, colour
management, output sharpening, original copy), ADR 0012 (the Detail apron of every tile) and ADR 0014 (the Effects pre-pass, texture's apron, the post-crop vignette and grain in the output pass). Builds on ADR 0002 (tiles seam, output transforms, dither,
sampling), 0004 (full decode, memory), 0006 (versions and recipes), 0007 (Light operators' grid), 0008 (profiles).

Export renders the photo with the same shaders as the preview at full resolution, in tiles, encodes it to JPEG or
HEIF with its metadata, and writes it to the gallery, a SAF folder or the share sheet, always in a background
WorkManager job. Code: `:core:pipeline` `gl/TiledRenderer`, `gl/ExportShaders`, `export/` (sizes, tile plan),
`cpu/LanczosResampleOp`, `input/TileSource` (geometry: `GeometryMapping`/`GeometryOp` of slot 13); `:core:image` `format/ExifSnapshot`; `:core:data` `export/ExportPreferences`,
`LibraryRepository.exportTarget`; `:feature:export` (engine, encoders, metadata, destinations, worker, sheet);
`:feature:settings` (author and copyright).

## Full-resolution rendering in tiles

**Own GL context.** `TiledRenderer` has its own `HandlerThread` and EGL context (never the editor's): an export in
the worker runs while the editor renders, and everything is released on `close()`.

**Input.** A `TileSource` is "a linear image read in pieces", upright, in the `PipelineInput` encoding:
`NativeRawTileSource` over the full-size `NativeLinearImage` (LibRaw's own buffer, ADR 0004; the orientation is applied
while reading), `BitmapTileSource` over a standard image decoded once as an `ARGB_8888` bitmap in its own colour space
(native memory) and linearised per tile with the decoder's table, `PipelineInputTileSource` for in-memory images
(tests). Regions are uploaded into an RGBA16F texture in 64-row bands (2 MB staging whatever the tile size), the
same float -> half conversion as the preview's upload.

**The shaders are the preview's.** The only change to them is a `uOrigin` uniform (0 for the preview, so preview
output is bit-identical to before): the scene and develop stages read their tile textures at the local position and
the Light grids at the image position; the two grid row passes read their source at `image position - uOrigin`.
`LightPasses` gained `reconstructRows` / `reconstructFinish` and `guideRows` / `guideFinish`; `reconstruct()` and
`guide()` are those two steps over the whole image, as before.

**Grid pre-passes, once for the whole image (consistency across tiles).** The Light operators' only full-resolution
neighbourhood is one grid cell (ADR 0007), so:

1. *Highlight reconstruction*: for every pre-pass tile (cell-aligned squares of at most the tile size covering the
   **whole** image, not just the crop, as the preview's grid does), upload the source and draw its chroma row
   segments into the image-wide rows target; then the cell means, push and pull run once. Whether reconstruction
   runs at all is decided from the full-resolution pixels while uploading (`HighlightReconstructionOp.needed`).
2. *Local tone guide*: for every pre-pass tile, upload, run the scene stage (with the finished chroma grid), draw
   the guide row segments; then the cell moments, box means and coefficients run once.

Cell-aligned tiles keep every row segment of a cell inside one tile, and the sums run in the same order as a
whole-image render: the grids are **bit-identical** to an untiled render's. A tile never computes its own grid
(which would differ at every tile edge).

**Main pass per output tile:** upload the tile's input region, scene stage, develop stage, the **geometry operator**
(slot 13, ADR 0002 "Geometry": crop, straighten, quarter turns, flips; `GeometryOp` line for line in
`ExportShaders.GEOMETRY_FRAG`: an exact texel copy without straightening, Catmull-Rom with it, black in empty
corners) when the recipe has geometry, then (when the size changes) the two Lanczos passes, then the export output pass (working space -> output matrix, clamp, sRGB OETF,
8-bit with the dither of the **output** pixel position `uOrigin + p`, the same hash as `OutputTransformOp` and the
on-screen pass). Read back in 128-row bands into a `TileSink`. A `high = true` render writes the encoded value
unquantised (RGBA32F) for 10/16-bit encoders (PNG/TIFF 16-bit in M5; tested against the 8-bit output).

**Overlap.** The Light group needs none (ADR 0007). After the grids, two operators read neighbourhoods, and the plan
(`ExportPlan`, three spaces: image -> geometry output -> final output) chains their reach backwards: an output tile's
**geometry box** is what its Lanczos taps reach (plus one pixel on each side: a GPU whose `ceil`/`floor` lands one tap
further reads inside, that tap's weight being 0); its **input region** is what the geometry operator reads for that
box (`GeometryMapping.sourceRegion`, Catmull-Rom margin included; null in an empty corner, then the tile is black).
Tiles are sized so the input region fits the tile (the box edge divided by sqrt 2 when straightened). The geometry and
Lanczos passes reuse the two RGBA32F targets, no extra texture. JVM-tested. Since M2 the Detail operator (slot 11)
reads a neighbourhood: every input region grows by its reach (at most 72 px) and the geometry pass always runs to cut
that apron off (ADR 0012, "Detail in export tiles").

**Tile size and memory.** Default 2048: three RGBA16F `tile²` textures (source, scene, working, 32 MB each), two
RGBA32F resampling targets and the output target, about 150 MB of GPU memory, plus the image-wide rows target
(`gridWidth x height` RGBA32F, 16 MB at 24 MP). `TiledRenderer.create` halves the tile (down to 256) while the driver
reports `GL_OUT_OF_MEMORY`; the plan is built with the size actually allocated.

**Tested** (`TiledRendererTest`, emulator): tiles of 256 stitch **bit-identically** to one 1024 tile, sRGB and Display
P3, on an 1100x740 RAW-like image with clipped highlights and every Light slider (both pre-passes run); the untiled
export render equals the preview renderer's `renderOutput` (**0 values differ**); the resampled tiled export equals
the CPU reference (`CpuDevelop` + `LanczosResampleOp` + `OutputTransformOp`) within **1 level** (mean 0.05); the
high-depth output quantises to the 8-bit output; cancellation stops between tiles. With geometry (crop + quarter turn +
flip; crop + 7.3 deg; -31.7 deg + quarter turn, unconstrained with empty corners): tiles bit-identical to one tile;
against the preview renderer (which runs the same operator in its output pass) **0 levels** without straightening and
at most **1 level on 10-24 values** with it; against `CpuDevelop.render` at most 2 levels.

## Resampling (size)

`LanczosResampleOp`: separable Lanczos-3 on linear light in the working space, before the output transform (slot 13
of ADR 0002, where the geometry operators will share the same resampling), kernel stretched by the scale (low-pass at
the output Nyquist frequency, no aliasing), taps clamped to the image (a crop reads real pixels beyond its border),
normalised weights. CPU reference with golden tests (flat stays flat, a ramp keeps its slope, a 0.4 cycle/pixel sine
disappears at 4x); GLSL line for line. Lanczos rings by a few percent at hard edges; it is clamped only by the output
transform, like every operator. Exports never upscale.

Sizes (`ExportSize`): original, long edge, megapixels, percentage, and the presets "Full", "Web 2048" (long edge
2048) and "Instagram 4:5" (fit inside 1080x1350). A photo that is not 4:5 is **not** cropped: it fits inside the box
and the sheet says so (the crop tool owns cropping). `geometry.crop` of the recipe is respected (rounded to whole
pixels) through the geometry operator, so the export is the picture the editor shows (cropped, straightened, turned,
flipped); sizes apply to that picture.

## Preview = export

`ExportFlowTest.arwToJpegInPicturesMatchesThePreview` (public ZV-E10 ARW, a Light edit): the editor's proxy (2400 px
from the half-size decode, `ProxyBuilder`) through the preview renderer, against the export at the proxy size (the
export's own Lanczos, JPEG quality 100), in 8-bit sRGB levels:

| Comparison | Mean | p99 | Tolerance (test) |
| --- | --- | --- | --- |
| Per pixel | 2.88 | 14 | mean <= 3.5, p99 <= 16 |
| 8x8 block means (tone and colour) | 0.55 | 4 | mean <= 1.0, p99 <= 6 |
| Full-size export decoded at 1/2 and scaled bilinearly (informative) | 2.99 | 16 | - |

The tone and colour agree to about half a level. The per-pixel residual is fine detail: the editor's proxy is a
2x2-binned half-size decode (no demosaic) averaged down, the export a full AHD demosaic downscaled with Lanczos, so
edges and noise differ. The pipeline itself is not the source: on the same input the export render equals the
preview renderer exactly (above). If the proxy ever switches to a full demosaic, tighten the per-pixel tolerance.

## JPEG encoder: the platform's (`Bitmap.compress`)

Options evaluated: `Bitmap.compress` (Skia, libjpeg-turbo inside the platform), libjpeg-turbo vendored through the
NDK, `ImageWriter`/`HardwareBuffer` paths (the HEIC/JPEG encoders of the camera stack, not available for arbitrary
images on every device).

Measured on the exported files (exiftool on the Mac): `Bitmap.compress` on a bitmap whose `ColorSpace` is sRGB or
Display P3 **embeds the matching ICC profile** ("sRGB", "Display P3 Gamut with sRGB Transfer"), contrary to the
assumption that it lacks ICC control; quality 1-100 maps to libjpeg quality; chroma is 4:2:0. A 24 MP JPEG encodes in
about 0.2 s on the emulator. EXIF and XMP are spliced in afterwards by streaming the encoder's output once
(`JpegSegments`: SOI, EXIF APP1, XMP APP1, the encoder's segments without its JFIF APP0 and APP1, the scan unchanged).

Chosen: the platform encoder. Vendoring libjpeg-turbo would add 4:4:4 chroma at high quality and streaming encode
(no full-size output bitmap: about 96 MB at 24 MP, 244 MB at 61 MP), at the cost of a second native library, its
SIMD build and its licence/maintenance. Revisit if 4:2:0 shows on saturated edges in the owner's photos or if the
output bitmap becomes the memory limit; the encoder is behind `ImageEncoder`, so it is a drop-in change.

## HEIF

`androidx.heifwriter` 1.1.0 `HeifWriter` (bitmap input; the HEIC tile codec when the device has one, else the HEVC
video encoder in 512 px grid tiles), EXIF in its `Exif` item (`addExifData`). **8-bit sRGB in M1**:

- MediaCodec signals colour through `KEY_COLOR_STANDARD` (BT.601, BT.709, BT.2020 only): there is no Display P3, and
  the muxer writes no ICC, so a P3 HEIF would be mislabelled. The sheet offers P3 for JPEG only.
- The only 10-bit path in the platform and in androidx (`AvifWriter`'s high bit depth, HeifWriter's encoder base) is
  BT.2020 PQ, i.e. HDR. 10-bit HEIF therefore belongs with the HDR output transform (Rec.2020 PQ, ADR 0002 slot 14,
  later), not with SDR P3.
- `EncoderSupport.detect()` reports whether an HEVC/HEIC encoder exists (HEIF is hidden otherwise, with a note), the
  HEIC codec, and HEVC Main10 support (kept for that later HDR work). The sheet states "HEIF is saved as 8-bit sRGB".

XMP is not written into HEIF (the writer cannot); the rating goes to EXIF `Rating` (0x4746) in both formats.

## Metadata: a small Kotlin EXIF writer

Options: exiv2 via the NDK (complete, but a large C++ dependency with its own licence, for writing ~30 tags),
`androidx.exifinterface` (writes JPEG and reads HEIF, but cannot write HEIF and rewrites whole files), a small
Kotlin writer. Chosen: **Kotlin** (`ExifWriter`, `XmpPacket`, `JpegSegments`), JVM-tested and checked with exiftool
(`-validate`: no errors, one minor "non-standard tag" warning for `Rating`, which Windows and Lightroom read):

- `ExifSnapshot` (`:core:image`) copies a whitelist of the original's fields (IFD0 camera/author, EXIF exposure, lens
  and capture time, the whole GPS IFD) from JPEG APP1 and TIFF-based RAWs, values normalised to big-endian; CR3/RAF
  fall back to the inspected `PhotoMetadata`; a RAW's paired JPEG fills gaps. Maker notes, thumbnails, offsets into
  the original, serial numbers and the original's orientation and size are never copied.
- Levels: **All** (camera, exposure, lens, location unless "Remove location", author, copyright, rating, software),
  **Copyright only** (author, copyright, software), **None** (nothing). "Keep capture time" (DateTime, DateTimeOriginal,
  Digitized, offsets, sub-seconds) is independent of the level.
- Always written when EXIF is written: orientation 1 (the pixels are upright), pixel dimensions, `ColorSpace` (1 for
  sRGB, uncalibrated for P3, the EXIF convention with an ICC profile), `ExifVersion` 0232, `ComponentsConfiguration`,
  `YCbCrPositioning`. EXIF is ASCII: `©` becomes `(C)`; XMP `dc:rights` / `dc:creator` keep UTF-8.
- Author and copyright come from Settings (`ExportPreferences`); when empty, level All keeps the original's.
- The ICC profile is colour, not metadata: always embedded (JPEG).

## Destinations and file names

- **Gallery**: MediaStore `Pictures/Reveal`, `IS_PENDING = 1` while writing (scoped storage, no permission).
- **Folder**: a SAF tree picked once, its grant persisted and remembered (`ExportPreferences`); a new document per
  export. A removed SD card or revoked grant fails that item with "the destination is unavailable" (tested with a
  missing folder of the debug provider).
- **Share**: the file goes to `cache/share/<slot>/` and is offered through a `FileProvider`
  (`${applicationId}.exports`); the files are deleted when the share sheet returns, and anything left (the app was
  killed meanwhile) at the next start (`RevealApplication`). Tested: the share URI reads through the provider and the
  cache is empty afterwards. An app that keeps reading after the share sheet returned would lose the file: the usual
  receivers (messaging, Instagram, Drive) copy it on receipt.
- Files are encoded into `cache/export/` first and copied to the destination (a half-written destination only exists
  during the copy, and is deleted on failure or resume).
- Names (`ExportNaming`): original name, capture date (`20260807-143012`), or original name + running number
  (`DSC01234-0007`, the number persisted so names do not repeat), plus a suffix (default `-edit`). The destination
  de-duplicates (MediaStore and SAF append " (1)").

## Background batch (WorkManager)

Every export, one photo or many, is a job run by `ExportWorker` (`CoroutineWorker`, foreground with a `dataSync`
notification: progress, Cancel; a summary notification at the end), in a unique APPEND chain so jobs run one at a
time. The job (items: library version ids, or a URI with the editor's recipe JSON; options; first sequence number)
and each item's state live in `files/export-jobs/` (`ExportJobStore`, atomic writes): WorkManager input is capped at
10 KB, and its output is merged into the next chained work's input, so the job id is read from the work's own tag.

Idempotent per photo: an item is `PENDING`, `DONE` (URI, name) or `FAILED` (reason); the destination URI is recorded
before the first byte (`partialUri`). After the process is killed WorkManager runs the work again: done items are
skipped and a partial file is deleted before the item is exported again. Failures are per item with a clear reason:
source gone, unsupported file or camera, destination unavailable, low storage (pre-checked: twice a 2 bytes/pixel
upper bound plus 32 MB, in the cache and for the gallery on shared storage), out of memory, no GPU.

Tested on the emulator: a batch of five cancelled after two (state `CANCELLED`, 2 done, the rest pending, no partial
file); a batch of five whose process was killed after the first item: the second run started at
`[DONE, PENDING x4]` and finished five distinct files.

Where the recipe comes from: library items read the committed recipe through `EditRepository.recipe` (history is
not touched); the editor passes the recipe on screen.

## The sheet

`:feature:export` `ExportSheetHost` -> `ExportSheet`: a bottom sheet on phones, a centred dialog from 840 dp (ADR 0028
D). Presets, a row per option with its value, and the options of each as a page of the same sheet (`ExportPage`); the
Export button carries the number of photos and the **live estimate**: a 768 px proxy developed once on the CPU
(`SizeEstimator`), encoded with the sheet's format, quality and colour on every change (debounced, a few hundred ms), bytes per pixel times the export's pixels,
times 0.6 when the export is more than twice the proxy's pixels (fine detail compresses better at full resolution;
measured on the ZV-E10 sample, 9.1 MB actual). For a selection the estimate is the first photo's, "per photo".
Progress and the result (with each failure's reason) replace the options; the job goes on when the sheet closes.
Wired: Export in the editor's top bar, Export in the library's selection menu; Settings (library overflow) holds the
author and copyright. Options are remembered between exports.

## Measurements (emulator, host GPU Apple M4 Pro via the translator; re-measure on the phone)

| Export | Decode | Render (tiles) | Encode + write | File | Peak native |
| --- | --- | --- | --- | --- | --- |
| ZV-E10 ARW 24 MP -> JPEG q95 full, Light edit | 532 ms | 298 ms (6 + 6 tiles; reconstruction 74, guide 74, main 125, uploads 205) | 198 ms | 9.1 MB | 348 MB |
| same -> HEIF q90 full | 582 ms | 255-323 ms | 1.5-1.9 s | 13.2 MB | - |
| same -> JPEG P3, Web 2048 | 624 ms | 280-446 ms | 20 ms | 0.44 MB | - |
| Sony A7R IV ARW 61 MP (9568x6376) -> JPEG q92 full | 2.8 s | 2.6 s (20 + 20 tiles) | 0.47 s | 9.4 MB | 830 MB |

Peak native memory is LibRaw's full decode (about 240 MB at 24 MP, 600 MB at 61 MP while demosaicing) plus the output
bitmap (96 / 244 MB); the source is closed as soon as the render ends, before encoding. No OOM at 61 MP on the
emulator (192 MB Java heap limit: nothing large is on the Java heap). A 6 GB phone has the room; the remaining risk
is the low-memory killer while the app is in the background with a 60 MP export, which the per-item resume covers.
The numbers on a busy host (other builds running) were 2-4x higher; the phone decides.

## W2/E: formats, colour management, output sharpening, original copy

### Formats

| Format | Depth | Colour | Written by | Metadata |
| --- | --- | --- | --- | --- |
| JPEG | 8 | sRGB / P3 (ICC by the platform) | `Bitmap.compress` (unchanged) | EXIF, XMP |
| HEIF | 8 sRGB | `nclx` by the codec | `HeifWriter` (unchanged) | EXIF |
| HEIF | 8 P3, 10 | `nclx` + ICC | `TileCodecEncoder` (HEVC) + `HeifContainer` | EXIF, XMP |
| AVIF | 8, 10 | `nclx` + ICC | `TileCodecEncoder` (AV1) + `HeifContainer` | EXIF, XMP |
| PNG | 8, 16 | ICC (`iCCP`) | `PngWriter` | `eXIf`, XMP (`iTXt`) |
| TIFF | 16 | ICC (tag 34675) | `TiffWriter` (Deflate + predictor 2) | IFD0 + EXIF/GPS IFDs, XMP (tag 700) |
| Original | as is | as is | a byte copy | the file's own; optional XMP sidecar |

Writers live in `:core:image` `write/` (pure Kotlin, JVM-tested: `ImageWritersTest`, `HeifContainerTest`,
`YuvTilesTest`); no native library was added. Options evaluated for TIFF: libtiff via the NDK (complete, a large C
library to build and maintain for one baseline layout) and TwelveMonkeys / Apache Commons Imaging (JVM, but
`java.awt`-based or heavy); a 300-line writer of the one layout we need (chunky RGB, strips, Deflate) was chosen, read
back by a strict test decoder. PNG likewise (the platform's encoder writes 8 bits only and no `eXIf`/XMP).

**HEIF and AVIF: our own container.** The platform cannot label Display P3 (MediaCodec's `KEY_COLOR_STANDARD` has
BT.601/709/2020 only, the muxer writes no ICC) and its only 10-bit path is HDR (BT.2020 PQ). Reveal therefore encodes
tiles itself and writes the ISOBMFF file: `TileCodecEncoder` converts each 512 x 512 tile to Y'CbCr 4:2:0 with
**BT.709 coefficients, full range** (`YuvTiles`, 8 bits or 10 as P010), one intra frame per tile, constant-quality mode
when the encoder has one; `HeifContainer` writes a `grid` item over the tiles with `hvcC`/`av1C` (built from the
encoder's parameter sets / sequence header: `HevcConfig`, `Av1Config`), `ispe`, `pixi` and **two `colr` boxes**:
`nclx` (primaries 1 or 12 = P3-D65, transfer 13 = sRGB, matrix 1, full range) and `prof` (the ICC profile), plus the
Exif item and the XMP `mime` item. Checked on the host: libavif (`avifdec --info`) reads the primaries, transfer,
matrix, range, ICC, XMP and Exif; ffmpeg 9 decodes the HEIC tile grid (`yuv420p10le(pc, bt709/smpte432/iec61966-2-1)`).
HEIF 8-bit sRGB keeps `HeifWriter` (the HEIC tile codec, unchanged output).

**Feature detection** (`EncoderSupport`): HEIF P3 needs an HEVC encoder taking 512 px YUV420Flexible frames; 10-bit
HEIF needs Main10 *and* P010 input; AVIF needs an AV1 encoder (8: YUV420Flexible, 10: Main10 + P010). The sheet hides
what is false, presets fall back (`ExportPresets.usable`). On the Galaxy Tab S9 (Snapdragon 8 Gen 2, Android 16)
everything is offered: HEIF tiles at 8 and 10 bits through `c2.qti.hevc.encoder.cq` (constant quality, 512 px, P010 for
10 bits) and AVIF at 8 and 10 bits through the platform's software `c2.android.av1.encoder` (Android 14+, CQ). A device
without P010 HEVC input hides the 10-bit chip and says so.

**The Exif item** is a 4-byte offset to the TIFF header followed by the payload: HEIC as Apple and Android write it
(`Exif\0\0` + TIFF, offset 6), AVIF as libavif writes it (TIFF first, offset 0), because libavif hands everything after
the offset field to applications (`avifdec` copied `Exif\0\0` into a PNG `eXIf` chunk that ffmpeg then refused).
exiftool `-validate` reports OK for both.

### Colour management end to end

The develop stays in linear Rec.2020 (ADR 0002); the output pass converts to the output's primaries (sRGB or Display
P3), clamps and applies the sRGB transfer, then writes 8-bit dithered values or (`high`) unquantised floats read back
as RGBA32F and stored as 16-bit levels in a memory-mapped raster (`RgbRaster`, page cache, never the Java heap; 144 MB
at 24 MP). Each file then says exactly that: the ICC profile of its space (`IccProfiles`: ICC v4.4 matrix/TRC, Bradford
D65 -> D50 colorants, `para` sRGB curve, MD5 id; JVM-tested against the JDK's CMM) and, in HEIF/AVIF, the matching
`nclx`. `ExportFormatsTest` decodes every format exported in Display P3 with the platform decoder into sRGB and
compares it with the lossless sRGB export (tolerances and results below).

### Output sharpening

`OutputSharpenOp` (CPU reference, `ExportShaders.SHARPEN_FRAG` line for line): an unsharp mask on the cube-root
luminance of the linear working RGB (the halo is the same size in dark and light tones), the pixel scaled by
`(L'/L)^3` (lightness only, hue and saturation kept), the change limited to 0.06 in cube-root units (halos at hard
edges). Gaussian sigma by medium: screen 0.6, glossy 0.9, matte 1.2 output pixels (radius `ceil(2.5 sigma)`, at most
3); amount: medium base 0.9 / 1.2 / 1.5 times 0.55 / 1 / 1.6 for low / standard / high. It runs **at the output size,
after the Lanczos passes and before the post-crop vignette and grain** (so grain is not sharpened) and the output
transform. Tiles: `ExportPlan(outputMargin = radius)` grows each tile's resampled box by the radius (clamped to the
output, `OutputTile.source`) and shrinks the tile edge by twice that; the sharpen pass writes the core into rowsTex.
Tested: tiles stitch bit-identically to one tile, and the GPU matches the CPU reference (`TiledRendererTest
#sharpenedTilesStitchAndMatchTheCpuReference`, max 3 levels, mean 0.1, resampled and full size); JVM goldens in
`OutputSharpenOpTest`. Fixed pixel radii (no ppi): print sharpening for a given print size is a later refinement.

### Original copy

`ExportFormat.ORIGINAL`: the original's bytes (from the device, or downloaded from the sync server first like any
export; never a smart preview), under its own name, MIME type by extension (`OriginalCopy`). With `originalSidecar`,
`SidecarSync.exportSidecar(versionId, recipe)` builds `<stem>.xmp`: the photo's own sidecar merged (another app's
fields kept, a malformed one replaced by a fresh one; the original sidecar is never touched), the culling fields and
the version's edit (ADR 0026 `reveal:` + `crs:`). The sidecar goes to folders and the share sheet; MediaStore's
`Pictures/` accepts image types only, so the gallery gets the file alone (the sheet says so).

### Measurements (Galaxy Tab S9 Ultra, Adreno 740, Android 16)

`ExportFormatsTest#fullSizeArwInEveryFormat`, the CC0 ZV-E10 ARW (6024 x 4024) with a Light edit, full size:

| Export | Decode | Render | Encode | File |
| --- | --- | --- | --- | --- |
| JPEG q92 P3 | 1.4 s | 1.3 s | 0.3 s | 5.2 MB |
| JPEG q92 sRGB + glossy/standard sharpening | 1.4 s | 1.4 s | 0.3 s | 7.4 MB |
| PNG 16-bit P3 | 1.4 s | 2.2 s | 11.0 s | 125 MB |
| TIFF 16-bit P3 | 1.5 s | 2.2 s | 5.3 s | 126 MB |
| HEIF q90 sRGB 8-bit (`HeifWriter`) | 1.5 s | 1.2 s | 0.5 s | 15.1 MB |
| HEIF q90 P3 8-bit (tiles, CQ 90) | 1.5 s | 2.2 s | 3.6 s | 4.4 MB |
| HEIF q90 P3 10-bit (tiles, CQ 90) | 1.4 s | 2.1 s | 3.8 s | 8.0 MB |
| AVIF q95 P3 8-bit (software AV1, CQ 95) | 1.4 s | 2.1 s | 3.4 s | 1.8 MB |
| AVIF q85 P3 10-bit (software AV1, CQ 85) | 1.4 s | 2.1 s | 3.6 s | 1.3 MB |

The high-depth render (RGBA32F readback into the 16-bit raster) costs about 0.9 s more than the 8-bit one (bulk row
copies; per-sample buffer calls made it 6.5 s). Quality against the 16-bit P3 PNG (ffmpeg / libavif decodes, PSNR in
dB, R G B): JPEG q92 32.4 / 38.9 / 34.2; HEIF P3 8-bit 32.3 / 42.3 / 35.2; HEIF P3 10-bit 33.1 / 44.3 / 37.0; AVIF q95
30.6 / 42.2 / 33.9. The tile encoders match or beat JPEG on luma (green) at a fraction of its size; the software AV1
encoder spends least on chroma (red). Exported with exiftool 13.63: every file carries its ICC profile (Display P3 /
sRGB), the camera EXIF, author, copyright, rating and XMP; HEIF/AVIF show `ColorPrimaries SMPTE EG 432-1`, `sRGB`
transfer, `BT.709` matrix, full range.

Colour round trip (`ExportFormatsTest#displayP3ExportsRoundTripToTheSrgbExport`, 1200 x 800 synthetic patches, each
P3 export decoded by the platform into sRGB vs the lossless sRGB export, 8-bit levels): PNG 16 mean 0.03 / max 1;
PNG 8 mean 0.37 / max 6; JPEG mean 0.79 / p99 7; HEIF 8 0.74 / 8; HEIF 10 0.92 / 8; AVIF 8 0.82 / 10; AVIF 10
1.04 / 12 (tolerances: lossless max 3 and 8, lossy mean 2-2.5, p99 16). Every file decodes labelled Display P3.
Output sharpening GPU vs CPU (`TiledRendererTest`): max 1 level resampled, 2 at full size, mean <= 0.06.

## Limits and follow-ups

- 10-bit HEIF needs an HEVC encoder with P010 input (feature-detected); HDR output (Rec.2020 PQ) later.
- TIFF uses Adobe Deflate (compression 8, Adobe's TIFF supplement): Photoshop, Lightroom, darktable and libtiff read
  it; exiftool's baseline-TIFF validation calls it "invalid" (its only remaining TIFF warning besides `Rating`).
- PNG 16-bit encodes in about 10 s at 24 MP (adaptive filters + Deflate in Kotlin, 125 MB): fine for a background
  export, a native zlib/filter path would be the next step if it matters.
- JPEG chroma is 4:2:0 (platform encoder).
- The estimate for a selection uses the first photo; lossless and AVIF/HEIF-tile estimates run the real writer on the
  768 px proxy.
- Output sharpening uses fixed pixel radii per medium (no print size / ppi input).
