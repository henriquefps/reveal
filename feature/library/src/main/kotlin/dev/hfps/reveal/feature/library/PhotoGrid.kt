package dev.hfps.reveal.feature.library

import android.content.res.Resources
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import dev.hfps.reveal.data.db.PhotoRow
import dev.hfps.reveal.data.model.PhotoFormat
import dev.hfps.reveal.data.model.PickFlag
import dev.hfps.reveal.designsystem.components.Eyebrow
import dev.hfps.reveal.designsystem.components.UnavailablePlaceholder
import dev.hfps.reveal.designsystem.icons.PhosphorFill
import dev.hfps.reveal.designsystem.icons.PhosphorRegular
import dev.hfps.reveal.designsystem.shell.HideNavigationWith
import dev.hfps.reveal.designsystem.shell.dragCells
import dev.hfps.reveal.designsystem.shell.dragToSelect
import dev.hfps.reveal.designsystem.theme.HfpsMedia
import dev.hfps.reveal.designsystem.theme.RevealTheme
import java.text.DateFormat
import java.util.Date
import kotlin.math.max
import kotlin.math.roundToInt

/** Loads grid thumbnails; the app uses the thumbnail cache, screenshots use generated images. */
interface ThumbnailSource {
    /** Already in memory: drawn in the same frame. */
    fun cached(row: PhotoRow): ImageBitmap?

    suspend fun load(row: PhotoRow): ImageBitmap?

    /** [cached] for a cell [edge] px wide: a source may keep a smaller thumbnail for small cells (W2/P). */
    fun cached(row: PhotoRow, edge: Int): ImageBitmap? = cached(row)

    /** [load] for a cell [edge] px wide. */
    suspend fun load(row: PhotoRow, edge: Int): ImageBitmap? = load(row)

    /**
     * The edited thumbnail once its AI masks are ready (docs/adr/0022 "M4/F"), after [load] showed it without them;
     * suspends while they are made, null when there is nothing to add.
     */
    suspend fun upgrade(row: PhotoRow): ImageBitmap? = null
}

/** Test tags of the library. */
object LibraryTags {
    const val GRID = "library-grid"
    const val SOURCES = "library-sources"

    /** The navigation's destinations (the pill or the rail). */
    const val PHOTOS = "library-photos"
    const val RECENT = "library-recent"
    const val FOLDERS = "library-folders"

    /** The line under the title of Photos, only while it has something to say: the sync, or a folder. */
    const val SOURCE_STATUS = "library-source-status"
    const val SYNC_STATUS = "library-sync-status"

    /** The top bar: search, filter, and Settings in ⋯ ([MENU]). */
    const val SEARCH = "library-search-open"
    const val SETTINGS = "library-settings"
    const val FILTERS = "library-filters"
    const val FILTERS_CLEAR = "library-filters-clear"
    const val FILTER_SHEET = "library-filter-sheet"
    const val FILTER_SHEET_CLEAR = "library-filter-sheet-clear"
    const val FOLDERS_PAGE = "library-folders-page"
    const val FROM_APPS = "library-from-apps"
    const val SERVER_ONLY = "library-server-only"

    /** A choice in the filter sheet, by its `PhotoListCodec` token (`c:PICKED`, `f:12`, `apps`, ...). */
    fun filterChoice(token: String) = "library-filter-$token"

    /** An active filter's chip above the grid (a tap removes it). */
    fun activeFilter(token: String) = "library-active-$token"

    /** A folder's ⋯ in Folders, and its items. */
    fun folderMenu(id: Long) = "library-folder-menu-$id"
    const val FOLDER_REMOVE = "library-folder-remove"
    const val FOLDER_BACKUP_EVERYTHING = "library-folder-backup-everything"
    const val FOLDER_BACKUP_EDITED = "library-folder-backup-edited"
    const val FOLDER_BACKED_UP_BY_HOARD = "library-folder-backed-up-by-hoard"
    const val ADD_FOLDER = "library-add-folder"
    const val EXPORT = "library-export"

    /** The selection's Rate sheet and its choices, and the sheet of More. */
    const val RATE = "library-rate"
    const val RATE_SHEET = "library-rate-sheet"

    fun rate(stars: Int) = "library-rate-$stars"
    const val PICK = "library-pick"
    const val REJECT = "library-reject"
    const val UNFLAG = "library-unflag"
    const val MORE_SHEET = "library-more-sheet"
    const val REMOVE = "library-remove"
    const val REMOVE_CONFIRM = "library-remove-confirm"
    const val APPLY_PRESET = "library-apply-preset"
    const val EXPORT_XMP = "library-export-xmp"
    const val MENU_EXPORT_XMP = "library-menu-export-xmp"
    const val FOLDER_EXPORT_XMP = "library-folder-export-xmp"
    const val XMP_SHEET = "library-xmp-sheet"
    const val XMP_NEXT = "library-xmp-next"
    const val XMP_NEXT_PICK = "library-xmp-next-pick"
    const val XMP_CHOOSE = "library-xmp-choose"
    const val PRESET_STRENGTH = "library-preset-strength"
    const val PRESET_APPLY_CONFIRM = "library-preset-apply"

    /** A preset row of the "Apply preset" chooser. */
    fun preset(uuid: String): String = "library-preset-$uuid"
    const val MENU = "library-menu"
    const val EMPTY = "library-empty"
    const val SEARCH_FIELD = "library-search"
    const val COPY_EDITS = "library-copy-edits"
    const val PASTE_EDITS = "library-paste-edits"
    const val PASTE_CHOOSER = "library-paste"
    const val PASTE_UNCHANGED = "library-paste-unchanged"
    const val RESET_EDITS = "library-reset-edits"

    const val DELETE_CONFLICTS = "library-delete-conflicts"
    const val DELETE_CONFLICTS_CONFIRM = "library-delete-conflicts-confirm"

    fun cell(id: Long) = "library-cell-$id"

    /** The placeholder of a photo in Hoard's trash (ADR 0018 "R1"). */
    fun trashed(id: Long) = "library-trashed-$id"

    /** The cloud badge of cell [id], by `CloudState` name. */
    fun cloudBadge(id: Long, state: String) = "library-cloud-$id-$state"

    /** A photo's later version (a virtual copy or a sync conflict copy) in the grid. */
    fun copy(versionId: Long) = "library-copy-$versionId"

    /** The name badge of a later version's cell. */
    fun copyBadge(versionId: Long) = "library-copy-badge-$versionId"
    const val CREATE_COPY = "library-create-copy"
    const val DELETE_COPIES = "library-delete-copies"

    fun source(id: Long) = "library-source-$id"

    /** W3/D: the sticky month, the fast scroller and its bubble, "Go to date", grouping, the custom range. */
    const val STICKY_MONTH = "library-sticky-month"
    const val SCROLLER = "library-scroller"
    const val SCROLLER_BUBBLE = "library-scroller-bubble"
    const val GO_TO_DATE = "library-go-to-date"
    const val GO_TO_DATE_SHEET = "library-go-to-date-sheet"
    const val SORT = "library-sort"
    const val SORT_SHEET = "library-sort-sheet"
    const val GROUP_BY_MONTH = "library-group-month"
    const val GROUP_BY_DAY = "library-group-day"
    const val DATE_RANGE_SHEET = "library-date-range"
    const val DATE_RANGE_APPLY = "library-date-range-apply"

    /** A month by its `DateIndex` key: `2026-11`, or `nodate`. */
    fun monthKey(month: Int): String = if (month == DateIndex.NO_DATE) {
        "nodate"
    } else {
        "%04d-%02d".format(java.util.Locale.ROOT, DateIndex.year(month), DateIndex.monthOfYear(month))
    }

    /** A month's cell in "Go to date". */
    fun month(month: Int) = "library-month-${monthKey(month)}"

    /** A month's header in the grid. */
    fun monthHeader(month: Int) = "library-month-header-${monthKey(month)}"
}

/** Grid columns: 3 on a portrait phone (whatever its width), adaptive with a 120 dp minimum cell above. */
internal fun gridColumns(widthDp: Dp, portraitPhone: Boolean): Int =
    if (portraitPhone) PHONE_COLUMNS else max(PHONE_COLUMNS, (widthDp / MIN_CELL).toInt())

private const val PHONE_COLUMNS = 3
private val MIN_CELL = 120.dp
private val GAP = 2.dp
private val PhoneMaxWidth = 600.dp

/**
 * The photo grid, edge to edge: square cells with 2 dp gaps, date headers in eyebrow style, marks on the exceptions.
 * Tap opens (or toggles while selecting); long press and drag, or a sideways drag while selecting, selects
 * ([dragToSelect]). [contentPadding] is what floats over its end.
 */
@Suppress("LongMethod")
@Composable
fun PhotoGrid(
    entries: List<GridEntry>,
    /** Selected cells by version id. */
    selected: Set<Long>,
    thumbnails: ThumbnailSource,
    onOpen: (PhotoRow) -> Unit,
    onSelectionChange: (Set<Long>) -> Unit,
    modifier: Modifier = Modifier,
    state: LazyGridState = rememberLazyGridState(),
    contentPadding: PaddingValues = PaddingValues(),
    /** The kind the cells say ([GridModel.kindMark]). */
    kindMark: KindMark? = null,
    onDraw: (Int) -> Unit = {},
    /** Where each month starts (W3/D): month headers, the sticky month and the scroller's dates; null = no dates. */
    dateIndex: DateIndex? = null,
    /** A tap on the sticky month: "Go to date". */
    onMonthClick: () -> Unit = {},
    /** The row of [GridEntry.Filters]. */
    filters: @Composable () -> Unit = {},
) {
    val window = LocalWindowInfo.current.containerSize
    val windowWidth = with(LocalDensity.current) { window.width.toDp() }
    val portraitPhone = windowWidth < PhoneMaxWidth && window.height > window.width
    val currentSelected by rememberUpdatedState(selected)
    val currentEntries by rememberUpdatedState(entries)
    val currentOnDraw by rememberUpdatedState(onDraw)
    val labels = rememberDateLabels()
    val scroller = remember { DateScrollerState() }
    val hoverEdge = with(LocalDensity.current) { SCROLLER_HOVER_EDGE.toPx() }
    HideNavigationWith(state)
    BoxWithConstraints(modifier.dateScrollerHover(scroller, hoverEdge)) {
        val columns = gridColumns(maxWidth, portraitPhone)
        val shortDays = rememberShortDays(labels, maxWidth - HEADER_PADDING * 2)
        // The cells' width in pixels: the thumbnails are decoded no larger than they are drawn.
        val cellPx = with(LocalDensity.current) { ((maxWidth - GAP * (columns - 1)) / columns).roundToPx() }
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            state = state,
            // On the grid itself: the scroller's thumb and the sticky month, over it, keep their touches.
            modifier = Modifier
                .fillMaxSize()
                .testTag(LibraryTags.GRID)
                .dragToSelect(
                    state = state,
                    cells = { state.dragCells { entries.getOrNull(it) is GridEntry.Photo } },
                    // Version ids (docs/adr/0025): a virtual copy's cell is selected on its own.
                    keyAt = { (entries.getOrNull(it) as? GridEntry.Photo)?.row?.versionId },
                    indexOf = { id -> entries.indexOfFirst { (it as? GridEntry.Photo)?.row?.versionId == id } },
                    selected = selected,
                    onSelect = onSelectionChange,
                ),
            horizontalArrangement = Arrangement.spacedBy(GAP),
            verticalArrangement = Arrangement.spacedBy(GAP),
            contentPadding = contentPadding,
        ) {
            photoItems(
                entries = entries,
                selected = selected,
                thumbnails = thumbnails,
                labels = labels,
                cellPx = cellPx,
                kindMark = kindMark,
                shortDays = shortDays,
                filters = filters,
                onLongClick = { row -> onSelectionChange(currentSelected + row.versionId) },
            ) { row ->
                if (currentSelected.isEmpty()) onOpen(row) else onSelectionChange(currentSelected.toggle(row.versionId))
            }
        }
        if (dateIndex != null) StickyMonthHeader(state, dateIndex, labels, onMonthClick)
        DateScroller(
            state = state,
            index = dateIndex,
            labelAt = { at -> scrollerLabel(currentEntries, dateIndex, labels, at) },
            scroller = scroller,
            modifier = Modifier.padding(contentPadding),
        )
    }
    LaunchedEffect(entries.isNotEmpty()) {
        if (entries.isNotEmpty()) {
            withFrameNanos { }
            currentOnDraw(entries.count { it is GridEntry.Photo })
        }
    }
}

/** The scroller's bubble at entry [at]: its month in a date order, else the photo name's first letter. */
@Suppress("ReturnCount")
private fun scrollerLabel(entries: List<GridEntry>, index: DateIndex?, labels: DateLabels, at: Int): String? {
    if (index != null) return index.monthAt(at)?.let(labels::monthShort)
    val row = (entries.getOrNull(at) as? GridEntry.Photo)?.row ?: return null
    return row.name.firstOrNull()?.uppercaseChar()?.toString()
}

private val SCROLLER_HOVER_EDGE = 48.dp

/** The grid's cells: date headers span the row; [onClick] opens or toggles; long-press adds to the selection. */
@Suppress("LongParameterList")
private fun LazyGridScope.photoItems(
    entries: List<GridEntry>,
    selected: Set<Long>,
    thumbnails: ThumbnailSource,
    labels: DateLabels,
    cellPx: Int,
    kindMark: KindMark?,
    shortDays: Boolean,
    filters: @Composable () -> Unit,
    onLongClick: (PhotoRow) -> Unit,
    onClick: (PhotoRow) -> Unit,
) {
    items(
        items = entries,
        key = { it.key },
        span = { if (it is GridEntry.Photo) GridItemSpan(1) else GridItemSpan(maxLineSpan) },
        contentType = {
            when (it) {
                is GridEntry.Photo -> 1
                is GridEntry.Month -> 2
                GridEntry.Filters -> 3
                else -> 0
            }
        },
    ) { entry ->
        when (entry) {
            GridEntry.Filters -> filters()

            is GridEntry.Month -> GridMonthHeader(entry, labels)

            is GridEntry.Header -> DateHeader(entry, labels, shortDays)

            is GridEntry.Group -> GroupHeader(entry)

            is GridEntry.Photo -> PhotoCell(
                row = entry.row,
                selected = entry.row.versionId in selected,
                format = kindMark?.let { formatMark(it, entry.row) },
                thumbnails = thumbnails,
                cellPx = cellPx,
                onClick = { onClick(entry.row) },
                onLongClick = { onLongClick(entry.row) },
            )
        }
    }
}

private fun Set<Long>.toggle(id: Long): Set<Long> = if (id in this) this - id else this + id

private val HEADER_PADDING = 12.dp

/** Whether the longest day of the year does not fit [width]: every header of the grid takes the short form then. */
@Composable
private fun rememberShortDays(labels: DateLabels, width: Dp): Boolean {
    val measurer = rememberTextMeasurer()
    val style = RevealTheme.typography.eyebrow
    val density = LocalDensity.current
    return remember(labels, width, density, style) {
        val longest = labels.longestDay.uppercase()
        with(density) { measurer.measure(longest, style, softWrap = false).size.width.toDp() } > width
    }
}

/** A day sub-header under its month (W3/D): weekday, day and month, in the camera's date. */
@Composable
private fun DateHeader(header: GridEntry.Header, labels: DateLabels, short: Boolean, modifier: Modifier = Modifier) {
    val text = remember(header.day, labels, short) { labels.day(header.time, short) }
    Eyebrow(
        text = text,
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, top = 16.dp, bottom = 6.dp),
    )
}

/** A hand-off batch: the sender's title, else when it arrived (local time). */
@Composable
private fun GroupHeader(group: GridEntry.Group, modifier: Modifier = Modifier) {
    val text = group.title ?: remember(group.at) {
        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(group.at))
    }
    Eyebrow(
        text = text,
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, top = 16.dp, bottom = 6.dp),
    )
}

@Suppress("CyclomaticComplexMethod", "LongMethod")
@Composable
private fun PhotoCell(
    row: PhotoRow,
    selected: Boolean,
    /** The format to say (a string), null for none. */
    format: Int?,
    thumbnails: ThumbnailSource,
    cellPx: Int,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = RevealTheme.colors
    var image by remember(row.versionId, row.editTime, cellPx) { mutableStateOf(thumbnails.cached(row, cellPx)) }
    val placeholder = row.inTrash || row.unavailable
    LaunchedEffect(row.versionId, row.editTime, placeholder, cellPx) {
        if (image == null && !placeholder) image = thumbnails.load(row, cellPx)
        if (image != null && row.editTime != null) thumbnails.upgrade(row)?.let { image = it }
    }
    // The description is built only when the semantics are read (TalkBack, tests), not for every cell composed.
    val resources = LocalResources.current
    val selectLabel = stringResource(R.string.library_cell_select)
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .background(colors.placeholder)
            .testTag(if (row.versionPosition == 0) LibraryTags.cell(row.id) else LibraryTags.copy(row.versionId))
            .clickable(onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = cellDescription(resources, row)
                this.selected = selected
                // A finger's long press is the grid's ([dragToSelect]); this one is for accessibility services.
                onLongClick(label = selectLabel) {
                    onLongClick()
                    true
                }
            },
    ) {
        val bitmap = image
        // A selected photo steps back inside its cell (a placeholder has no room to); the tick takes the corner of the
        // cloud mark.
        val inset = if (selected &&
            !placeholder
        ) {
            Modifier.padding(SELECTED_INSET).clip(RevealTheme.shapes.control)
        } else {
            Modifier
        }
        if (placeholder) {
            CellPlaceholder(row)
        } else if (bitmap != null) {
            // Drawn by the cell itself, not an Image node: a tablet row composes and measures 13 cells at once while
            // the grid flings (W2/P).
            Box(
                Modifier.fillMaxSize().then(inset)
                    .cropImage(bitmap, if (row.flag == PickFlag.REJECT) REJECT_ALPHA else 1f),
            )
        }
        if (hasMarks(row, format)) {
            // Marks are small labels on the photo; their text grows with the font scale only up to 130 % (TalkBack
            // reads the full description of the cell instead), so a 200 % scale does not cover the photo or clip them.
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(MAX_MARK_SCALE)),
            ) {
                Marks(row, format, selected, Modifier.fillMaxSize().then(inset))
            }
        }
        if (selected) {
            Icon(
                PhosphorFill.CheckCircle,
                contentDescription = null,
                Modifier
                    .align(Alignment.TopStart)
                    .padding(2.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(colors.primaryForeground),
                tint = colors.primary,
            )
        }
    }
}

private val SELECTED_INSET = 10.dp
private const val REJECT_ALPHA = 0.4f
private const val MAX_MARK_SCALE = 1.3f

/** [bitmap] scaled to cover the node, centred and clipped (what `Image(contentScale = Crop)` draws). */
private fun Modifier.cropImage(bitmap: ImageBitmap, alpha: Float): Modifier = drawWithCache {
    val scale = max(size.width / bitmap.width, size.height / bitmap.height)
    val width = (bitmap.width * scale).roundToInt()
    val height = (bitmap.height * scale).roundToInt()
    val offset = IntOffset(((size.width - width) / 2f).roundToInt(), ((size.height - height) / 2f).roundToInt())
    val dstSize = IntSize(width, height)
    onDrawBehind { clipRect { drawImage(bitmap, dstOffset = offset, dstSize = dstSize, alpha = alpha) } }
}

/**
 * A cell nothing can show: a photo in Hoard's trash (R1: it opens to a note, never to the editor), or an unavailable
 * one (FIX/U: never an empty square, the cell says so).
 */
@Composable
private fun CellPlaceholder(row: PhotoRow) {
    if (row.inTrash) {
        UnavailablePlaceholder(
            name = row.name,
            label = stringResource(R.string.library_in_trash_label),
            modifier = Modifier.testTag(LibraryTags.trashed(row.id)),
        )
    } else {
        UnavailablePlaceholder(
            name = row.name,
            label = stringResource(R.string.library_unavailable_label),
            modifier = Modifier.testTag(UnavailableTags.cell(row.id)),
        )
    }
}

/** Whether [Marks] would draw anything for [row] (most cells have none: they skip the layer entirely). */
internal fun hasMarks(row: PhotoRow, format: Int?): Boolean = format != null || row.versionPosition > 0 ||
    cloudIcon(cloudState(row)) != null || row.edited || row.rating > 0 || row.flag != PickFlag.NONE

/**
 * The cell's marks, each an exception, on a scrim: the cloud mark (top-left, where a selected cell has its tick), the
 * format and a copy's name (top-right), stars (bottom-left), edited and pick/reject (bottom-right).
 */
@Composable
private fun Marks(row: PhotoRow, format: Int?, selected: Boolean, modifier: Modifier = Modifier) {
    Box(modifier.padding(3.dp)) {
        val cloud = cloudState(row)
        cloudIcon(cloud)?.takeIf { !selected }?.let { icon ->
            Mark(
                icon,
                Modifier.align(Alignment.TopStart).testTag(LibraryTags.cloudBadge(row.id, cloud.name)),
                tint = if (cloud.problem) HfpsMedia.caution else HfpsMedia.onScrim,
            )
        }
        Column(
            Modifier.align(Alignment.TopEnd),
            verticalArrangement = Arrangement.spacedBy(2.dp),
            horizontalAlignment = Alignment.End,
        ) {
            if (format != null) TextMark(stringResource(format))
            if (row.versionPosition > 0) {
                TextMark(
                    when {
                        row.conflict -> stringResource(R.string.library_badge_conflict)

                        // A virtual copy shows its name ("Copy 1", or what the user called it, docs/adr/0025).
                        else -> row.versionName ?: stringResource(R.string.library_badge_copy)
                    },
                    color = if (row.conflict) HfpsMedia.caution else HfpsMedia.onScrim,
                    modifier = Modifier.testTag(LibraryTags.copyBadge(row.versionId)),
                )
            }
        }
        if (row.rating > 0) {
            Row(
                Modifier
                    .align(Alignment.BottomStart)
                    .clip(MarkShape)
                    .background(HfpsMedia.scrim)
                    .padding(horizontal = 4.dp, vertical = 1.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(PhosphorFill.Star, contentDescription = null, Modifier.size(11.dp), tint = HfpsMedia.caution)
                Text(
                    row.rating.toString(),
                    style = RevealTheme.typography.eyebrow,
                    color = HfpsMedia.onScrim,
                    modifier = Modifier.padding(start = 2.dp),
                )
            }
        }
        Row(Modifier.align(Alignment.BottomEnd), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            if (row.edited) Mark(PhosphorRegular.SlidersHorizontal)
            when (row.flag) {
                PickFlag.PICK -> Mark(PhosphorFill.CheckCircle, tint = HfpsMedia.positive)
                PickFlag.REJECT -> Mark(PhosphorFill.XCircle, tint = HfpsMedia.negative)
                PickFlag.NONE -> Unit
            }
        }
    }
}

private val MarkShape = RoundedCornerShape(6.dp)

@Composable
private fun Mark(icon: ImageVector, modifier: Modifier = Modifier, tint: Color = HfpsMedia.onScrim) {
    Box(
        modifier.size(20.dp).clip(CircleShape).background(HfpsMedia.scrim),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, contentDescription = null, Modifier.size(13.dp), tint = tint) }
}

@Composable
private fun TextMark(text: String, modifier: Modifier = Modifier, color: Color = HfpsMedia.onScrim) {
    Text(
        text,
        style = RevealTheme.typography.eyebrow,
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.clip(MarkShape).background(HfpsMedia.scrim).padding(horizontal = 5.dp, vertical = 1.dp),
    )
}

/** Where a photo's original is, for the cell's one cloud mark (ADR 0018 "Cloud states"). */
internal enum class CloudState(val problem: Boolean = false) {
    /** On this device only (or sync is off): no badge. */
    LOCAL,

    /** On this device, and the server has the original too (NAS or backup): no mark. */
    BACKED_UP,

    /** On this device only: its upload was given up. */
    FAILED(problem = true),

    /** On this device, and its original (or smart preview) waits to go up: the pending badge (FIX/L). */
    UPLOADING,

    /** Only the server has it; the original opens by range from there. */
    CLOUD,

    /** Only another device has the original; this one has its smart preview. */
    PREVIEW,

    /**
     * Only another device has the original and the server has no smart preview of it (only edited photos get one,
     * ADR 0018 "Smart previews"): its ratings and labels are here, its pixels are not.
     */
    ELSEWHERE,

    /**
     * Another app handed it over and Reveal can no longer read it (its grant ended, ADR 0011): it shows and edits its
     * local preview.
     */
    LOCAL_PREVIEW(problem = true),
}

@Suppress("CyclomaticComplexMethod")
internal fun cloudState(row: PhotoRow): CloudState = when {
    // Nothing shows it: the placeholder says so, a cloud badge would only repeat it badly.
    row.unavailable || row.inTrash -> CloudState.LOCAL

    // A hand-off Reveal can no longer read whose original the server has opens from there (ADR 0011 "Fallbacks").
    row.unreadable && row.cloudOriginal -> CloudState.CLOUD

    row.unreadable -> CloudState.LOCAL_PREVIEW

    row.remote && row.cloudOriginal -> CloudState.CLOUD

    row.remote && row.cloudPreview -> CloudState.PREVIEW

    row.remote -> CloudState.ELSEWHERE

    row.cloudOriginal -> CloudState.BACKED_UP

    row.uploading -> CloudState.UPLOADING

    row.uploadFailed && !row.cloudPreview -> CloudState.FAILED

    else -> CloudState.LOCAL
}

private fun cloudIcon(state: CloudState): ImageVector? = when (state) {
    CloudState.LOCAL, CloudState.BACKED_UP -> null
    CloudState.FAILED, CloudState.LOCAL_PREVIEW -> PhosphorRegular.Warning
    CloudState.UPLOADING -> PhosphorRegular.CloudArrowUp
    CloudState.CLOUD -> PhosphorRegular.Cloud
    CloudState.PREVIEW, CloudState.ELSEWHERE -> PhosphorRegular.DeviceMobile
}

/** What [row] says of its kind where the grid marks [mark]: null on the kind that most have. */
internal fun formatMark(mark: KindMark, row: PhotoRow): Int? = when {
    row.hasRaw -> R.string.library_format_raw.takeIf { mark == KindMark.RAW }
    mark == KindMark.RAW -> null
    row.format == PhotoFormat.JPEG -> R.string.library_badge_jpg
    else -> formatName(row.format)
}

/** What TalkBack reads for a cell: name, format, stars, flag, edited, copy, and where its original is. */
internal fun cellDescription(resources: Resources, row: PhotoRow): String {
    val parts = mutableListOf(row.name, resources.getString(formatName(row.format)))
    if (row.unavailable) parts += resources.getString(R.string.library_unavailable_cell)
    if (row.inTrash) parts += resources.getString(R.string.library_in_trash_cell)
    if (row.rating > 0) parts += resources.getQuantityString(R.plurals.library_stars, row.rating, row.rating)
    when (row.flag) {
        PickFlag.PICK -> parts += resources.getString(R.string.library_flag_picked)
        PickFlag.REJECT -> parts += resources.getString(R.string.library_flag_rejected)
        PickFlag.NONE -> Unit
    }
    if (row.edited) parts += resources.getString(R.string.library_edited)
    if (row.versionPosition > 0) {
        parts += if (row.conflict) {
            resources.getString(R.string.library_conflict_copy_from, row.copyDevice.orEmpty())
        } else {
            row.versionName ?: resources.getString(R.string.library_badge_copy)
        }
    }
    cloudDescription(cloudState(row))?.let { parts += resources.getString(it) }
    return parts.joinToString(", ")
}

/** What a cell says about its original (also when it has no mark for it); null when it is only on this device. */
internal fun cloudDescription(state: CloudState): Int? = when (state) {
    CloudState.LOCAL -> null
    CloudState.BACKED_UP -> R.string.library_cloud_backed_up
    CloudState.UPLOADING -> R.string.library_cloud_uploading
    CloudState.FAILED -> R.string.library_cloud_failed
    CloudState.CLOUD -> R.string.library_cloud_only
    CloudState.PREVIEW -> R.string.library_cloud_preview
    CloudState.ELSEWHERE -> R.string.library_cloud_elsewhere
    CloudState.LOCAL_PREVIEW -> R.string.library_local_preview
}

internal fun formatName(format: PhotoFormat): Int = when (format) {
    PhotoFormat.RAW_PAIR -> R.string.library_format_raw_pair
    PhotoFormat.RAW -> R.string.library_format_raw
    PhotoFormat.JPEG -> R.string.library_format_jpeg
    PhotoFormat.HEIF -> R.string.library_format_heif
    PhotoFormat.PNG -> R.string.library_format_png
    PhotoFormat.WEBP -> R.string.library_format_webp
    PhotoFormat.GIF -> R.string.library_format_gif
}
