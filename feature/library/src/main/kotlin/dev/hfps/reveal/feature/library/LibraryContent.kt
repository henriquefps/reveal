package dev.hfps.reveal.feature.library

import androidx.activity.compose.ReportDrawnWhen
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.hfps.reveal.data.db.PhotoRow
import dev.hfps.reveal.data.index.IndexPhase
import dev.hfps.reveal.data.library.SourceItem
import dev.hfps.reveal.data.model.LibraryScope
import dev.hfps.reveal.data.model.PhotoFilters
import dev.hfps.reveal.data.model.PhotoQuery
import dev.hfps.reveal.data.model.PhotoSort
import dev.hfps.reveal.data.model.SourceState
import dev.hfps.reveal.designsystem.components.GhostButton
import dev.hfps.reveal.designsystem.components.HfpsBottomSheet
import dev.hfps.reveal.designsystem.components.HfpsChoiceRow
import dev.hfps.reveal.designsystem.components.HfpsDestination
import dev.hfps.reveal.designsystem.components.HfpsGroup
import dev.hfps.reveal.designsystem.components.HfpsMediaScaffold
import dev.hfps.reveal.designsystem.components.HfpsSelectionBar
import dev.hfps.reveal.designsystem.components.RevealIconButton
import dev.hfps.reveal.designsystem.components.RevealTopBar
import dev.hfps.reveal.designsystem.icons.PhosphorFill
import dev.hfps.reveal.designsystem.icons.PhosphorRegular
import dev.hfps.reveal.designsystem.shell.ScreenBottomBar
import dev.hfps.reveal.designsystem.shell.TabbedLayout
import dev.hfps.reveal.designsystem.theme.RevealTheme
import java.text.NumberFormat
import kotlinx.coroutines.launch

/** Width from which the viewer shows its information in a side panel; sheets become centred dialogs there too. */
val TwoPaneMinWidth: Dp = 840.dp

/** The sheets this screen opens itself, over its state. */
private enum class LibrarySheet { Sort, Rate, More }

/**
 * The library screen without its ViewModel (screenshots, tests): Photos, Recent and Folders in the app's navigation
 * (ADR 0028 A), the bars of a selection, and the sheets that open over them.
 */
@Suppress("LongMethod")
@Composable
fun LibraryContent(
    state: LibraryUiState,
    actions: LibraryActions,
    thumbnails: ThumbnailSource,
    modifier: Modifier = Modifier,
    onGridDraw: (Int) -> Unit = {},
) {
    var sheet by rememberSaveable { mutableStateOf<LibrarySheet?>(null) }
    // Hoisted: each grid keeps its place while another destination shows.
    val photosGrid = rememberLazyGridState()
    val recentGrid = rememberLazyGridState()
    TopOnNewQuery(state, photosGrid)
    // The start is drawn once the grid's first rows (or the empty state) show: Macrobenchmark's time to full display.
    ReportDrawnWhen { state.photosLoaded }
    TabbedLayout(
        destinations = listOf(
            HfpsDestination(
                stringResource(R.string.library_tab_photos),
                PhosphorRegular.Images,
                PhosphorFill.Images,
                LibraryTags.PHOTOS,
            ),
            HfpsDestination(
                stringResource(R.string.library_recent),
                PhosphorRegular.ClockCounterClockwise,
                PhosphorFill.ClockCounterClockwise,
                LibraryTags.RECENT,
            ),
            HfpsDestination(
                stringResource(R.string.library_tab_folders),
                PhosphorRegular.Folder,
                PhosphorFill.Folder,
                LibraryTags.FOLDERS,
            ),
        ),
        selected = state.tab.ordinal,
        onSelect = { actions.onTab(LibraryTab.entries[it]) },
        modifier = modifier,
    ) {
        ScreenBottomBar(state.selecting) {
            SelectionActionBar(
                state,
                actions,
                onRate = { sheet = LibrarySheet.Rate },
                onMore = { sheet = LibrarySheet.More },
            )
        }
        HfpsMediaScaffold(topBar = {
            LibraryTopBar(state, actions, onSort = { sheet = LibrarySheet.Sort })
        }) { padding ->
            when {
                state.tab == LibraryTab.Folders -> FoldersPage(state, actions, contentPadding = padding)

                !state.sourcesLoaded -> Unit

                state.libraryEmpty && !state.recent -> EmptyLibrary(actions, Modifier.padding(padding))

                else -> GridPane(
                    state,
                    actions,
                    thumbnails,
                    grid = if (state.recent) recentGrid else photosGrid,
                    padding,
                    onGridDraw,
                )
            }
        }
    }
    LibrarySheets(state, actions)
    val close = { sheet = null }
    when (sheet) {
        LibrarySheet.Sort -> SortSheet(state, actions, close)
        LibrarySheet.Rate -> if (state.selecting) RateSheet(state.selected.size, actions, close)
        LibrarySheet.More -> if (state.selecting) MoreSheet(state, actions, close)
        null -> Unit
    }
}

/** Photos shows the top again when what it lists changes (a filter, the search, the sort), never when it reloads. */
@Composable
private fun TopOnNewQuery(state: LibraryUiState, grid: LazyGridState) {
    val listed = state.entriesQuery?.takeIf { it.scope == LibraryScope.All }
    var shown by remember { mutableStateOf(listed) }
    if (listed != null && listed != shown) {
        SideEffect {
            if (shown != null) grid.requestScrollToItem(0)
            shown = listed
        }
    }
}

/** The sheets the state opens. */
@Composable
private fun LibrarySheets(state: LibraryUiState, actions: LibraryActions) {
    val pasteGroups = state.pasteChooser
    val copied = state.clipboard
    if (pasteGroups != null && copied != null) PasteEditsSheet(copied, pasteGroups, state.selected.size, actions)
    if (state.filtersOpen) FilterSheet(state, actions)
    if (state.dateRangeOpen) {
        DateRangeSheet(
            onApply = { range ->
                actions.onDateRangeOpen(false)
                if (range !in state.filters.dates) actions.onFilters(state.filters.toggle(range))
            },
            onDismiss = { actions.onDateRangeOpen(false) },
        )
    }
}

// ---------------------------------------------------------------------- top bars

@Composable
private fun LibraryTopBar(state: LibraryUiState, actions: LibraryActions, onSort: () -> Unit) {
    val photos = state.tab == LibraryTab.Photos
    when {
        state.selecting -> HfpsSelectionBar(
            title = pluralStringResource(R.plurals.library_selected, state.selected.size, state.selected.size),
            onClear = { actions.onSelectionChange(emptySet()) },
            onSelectAll = { actions.onSelectionChange(state.versionIds.toSet()) },
        )

        photos && state.searchOpen -> SearchTopBar(state.query, actions)

        else -> RevealTopBar(
            title = stringResource(
                when (state.tab) {
                    LibraryTab.Photos -> R.string.library_tab_photos
                    LibraryTab.Recent -> R.string.library_recent
                    LibraryTab.Folders -> R.string.library_tab_folders
                },
            ),
            actions = {
                if (photos) {
                    RevealIconButton(
                        icon = PhosphorRegular.MagnifyingGlass,
                        contentDescription = stringResource(R.string.library_search),
                        onClick = { actions.onSearchOpen(true) },
                        modifier = Modifier.testTag(LibraryTags.SEARCH),
                    )
                    FilterButton(state.filters.count) { actions.onFiltersOpen(true) }
                }
                OverflowMenu(state, actions, onSort)
            },
        )
    }
}

/** The filter button, with the number of active choices. */
@Composable
private fun FilterButton(count: Int, onClick: () -> Unit) {
    val on = count > 0
    Box {
        RevealIconButton(
            icon = if (on) PhosphorFill.Funnel else PhosphorRegular.Funnel,
            contentDescription = if (on) {
                stringResource(R.string.library_filters_count, count)
            } else {
                stringResource(R.string.library_filters)
            },
            onClick = onClick,
            active = on,
            modifier = Modifier.testTag(LibraryTags.FILTERS),
        )
        if (on) {
            Text(
                count.toString(),
                // One size at every font scale, so that it does not cover the icon; the button says it too.
                style = with(LocalDensity.current) {
                    RevealTheme.typography.eyebrow.copy(fontSize = 12.dp.toSp(), lineHeight = 16.dp.toSp())
                },
                color = RevealTheme.colors.primaryForeground,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 4.dp, end = 4.dp)
                    .clip(CircleShape)
                    .background(RevealTheme.colors.primary)
                    .padding(horizontal = 5.dp)
                    .clearAndSetSemantics {},
            )
        }
    }
}

/** ⋯: what is used now and then; an item that does not apply is not listed. */
@Suppress("LongMethod")
@Composable
private fun OverflowMenu(state: LibraryUiState, actions: LibraryActions, onSort: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        RevealIconButton(
            icon = PhosphorRegular.DotsThree,
            contentDescription = stringResource(R.string.library_menu),
            onClick = { open = true },
            modifier = Modifier.testTag(LibraryTags.MENU),
        )
        DropdownMenu(
            open,
            { open = false },
            containerColor = RevealTheme.colors.card,
            shape = RevealTheme.shapes.control,
        ) {
            if (state.tab == LibraryTab.Photos) {
                TaggedMenuItem(
                    PhosphorRegular.SortAscending,
                    stringResource(R.string.library_sort_and_group),
                    LibraryTags.SORT,
                    value = sortValue(state),
                ) {
                    open = false
                    onSort()
                }
                if (state.dateIndex != null) {
                    TaggedMenuItem(
                        PhosphorRegular.CalendarBlank,
                        stringResource(R.string.library_go_to_date),
                        LibraryTags.GO_TO_DATE,
                    ) {
                        open = false
                        actions.onDateJumpOpen(true)
                    }
                }
            }
            MenuItem(PhosphorRegular.Image, stringResource(R.string.library_menu_open_photo)) {
                open = false
                actions.onOpenPhoto()
            }
            val shown = if (state.tab == LibraryTab.Folders) 0 else state.photoIds.size
            if (shown > 0) {
                TaggedMenuItem(
                    PhosphorRegular.Export,
                    pluralStringResource(R.plurals.library_menu_export_xmp, shown, shown),
                    LibraryTags.MENU_EXPORT_XMP,
                ) {
                    open = false
                    actions.onExportXmp(XmpExportRequest.Results)
                }
            }
            TaggedMenuItem(
                PhosphorRegular.Gear,
                stringResource(R.string.library_menu_settings),
                LibraryTags.SETTINGS,
            ) {
                open = false
                actions.onSettings()
            }
        }
    }
}

/** A [MenuItem] with a test tag (instrumented tests find it in any language). */
@Composable
private fun TaggedMenuItem(icon: ImageVector, text: String, tag: String, value: String? = null, onClick: () -> Unit) {
    Box(Modifier.testTag(tag)) { MenuItem(icon, text, value = value, onClick = onClick) }
}

private fun sortLabel(sort: PhotoSort): Int = when (sort) {
    PhotoSort.CAPTURE_NEWEST -> R.string.library_sort_newest
    PhotoSort.CAPTURE_OLDEST -> R.string.library_sort_oldest
    PhotoSort.NAME -> R.string.library_sort_name
}

/** "Newest first, by day"; the name order has no groups. */
@Composable
private fun sortValue(state: LibraryUiState): String {
    val sort = stringResource(sortLabel(state.query.sort))
    if (state.query.sort == PhotoSort.NAME) return sort
    val by = when (state.grouping) {
        DateGrouping.MONTH -> R.string.library_sort_by_month
        DateGrouping.DAY -> R.string.library_sort_by_day
    }
    return stringResource(by, sort)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SortSheet(state: LibraryUiState, actions: LibraryActions, onDismiss: () -> Unit) {
    HfpsBottomSheet(onDismiss, title = stringResource(R.string.library_sort_and_group)) {
        SortChoices(state, actions, onDismiss, Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()))
    }
}

/** The three orders and, in a date order, the grouping (W3/D); a tap applies and closes. */
@Composable
fun SortChoices(state: LibraryUiState, actions: LibraryActions, onDone: () -> Unit, modifier: Modifier = Modifier) {
    val query = state.query
    Column(modifier.testTag(LibraryTags.SORT_SHEET)) {
        HfpsGroup(cardModifier = Modifier.selectableGroup()) {
            PhotoSort.entries.forEach { sort ->
                HfpsChoiceRow(
                    stringResource(sortLabel(sort)),
                    selected = query.sort == sort,
                    onSelect = {
                        onDone()
                        actions.onQuery(query.copy(sort = sort))
                    },
                )
            }
        }
        if (query.sort != PhotoSort.NAME) {
            HfpsGroup(cardModifier = Modifier.selectableGroup()) {
                listOf(
                    Triple(DateGrouping.MONTH, R.string.library_group_by_month, LibraryTags.GROUP_BY_MONTH),
                    Triple(DateGrouping.DAY, R.string.library_group_by_day, LibraryTags.GROUP_BY_DAY),
                ).forEach { (grouping, label, tag) ->
                    HfpsChoiceRow(
                        stringResource(label),
                        selected = state.grouping == grouping,
                        onSelect = {
                            onDone()
                            actions.onGrouping(grouping)
                        },
                        modifier = Modifier.testTag(tag),
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchTopBar(query: PhotoQuery, actions: LibraryActions) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RevealIconButton(
            icon = PhosphorRegular.ArrowLeft,
            contentDescription = stringResource(R.string.library_search_close),
            onClick = { actions.onSearchOpen(false) },
        )
        TextField(
            value = query.search,
            onValueChange = { actions.onQuery(query.copy(search = it)) },
            singleLine = true,
            placeholder = { Text(stringResource(R.string.library_search_hint), style = RevealTheme.typography.body) },
            textStyle = RevealTheme.typography.body.copy(color = RevealTheme.colors.foreground),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent,
                focusedIndicatorColor = RevealTheme.colors.primary,
                unfocusedIndicatorColor = RevealTheme.colors.input,
                cursorColor = RevealTheme.colors.primary,
                focusedPlaceholderColor = RevealTheme.colors.mutedForeground,
                unfocusedPlaceholderColor = RevealTheme.colors.mutedForeground,
            ),
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
                .focusRequester(focus)
                .testTag(LibraryTags.SEARCH_FIELD),
        )
    }
}

// ---------------------------------------------------------------------- grid pane

/** The grid's empty states: nothing matches, Recent empty, a folder indexing or empty, nothing handed over yet. */
@Composable
private fun EmptyGrid(state: LibraryUiState, actions: LibraryActions, modifier: Modifier = Modifier) {
    val filters = state.filters
    val plain = state.query.search.isBlank() && filters.count == 1
    when {
        state.recent -> EmptyState(
            PhosphorRegular.ClockCounterClockwise,
            stringResource(R.string.library_recent_empty_title),
            stringResource(R.string.library_recent_empty_body),
            modifier,
        )

        plain && state.currentSource?.indexing != null -> EmptyState(
            PhosphorRegular.MagnifyingGlass,
            stringResource(R.string.library_folder_indexing_title),
            stringResource(R.string.library_source_indexing),
            modifier,
        )

        plain && filters.singleFolder != null -> EmptyState(
            PhosphorRegular.Images,
            stringResource(R.string.library_folder_empty_title),
            stringResource(R.string.library_folder_empty_body),
            modifier,
        )

        plain && filters.onlyFromApps -> EmptyState(
            PhosphorRegular.ArrowSquareIn,
            stringResource(R.string.library_from_apps_empty_title),
            stringResource(R.string.library_from_apps_empty_body),
            modifier,
        )

        state.filtered -> EmptyState(
            PhosphorRegular.FunnelSimple,
            stringResource(R.string.library_no_match_title),
            stringResource(R.string.library_no_match_body),
            modifier,
        ) {
            GhostButton(stringResource(R.string.library_clear_filters), {
                actions.onFilters(PhotoFilters.NONE)
                actions.onSearchOpen(false)
            })
        }

        else -> EmptyState(
            PhosphorRegular.Images,
            stringResource(R.string.library_home_empty_title),
            stringResource(R.string.library_home_empty_body),
            modifier,
        )
    }
}

@Composable
private fun GridPane(
    state: LibraryUiState,
    actions: LibraryActions,
    thumbnails: ThumbnailSource,
    grid: LazyGridState,
    contentPadding: PaddingValues,
    onGridDraw: (Int) -> Unit,
) {
    // Reads the state where the chips are drawn: other updates (sync, counts) must not recompose the grid.
    val current by rememberUpdatedState(state)
    val chips: @Composable () -> Unit = remember(actions) { { FilterChips(current, actions) } }
    // The narrowed-to folder's banner; on the unfiltered home, the folder being indexed.
    val banner = state.currentSource ?: state.sources.firstOrNull { it.indexing != null }.takeIf { !state.recent }
    Column(Modifier.fillMaxSize()) {
        banner?.let { SourceBanner(it) }
        if (!state.recent) SyncLine(state.syncBadge, actions.onSync)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                !state.photosLoaded -> Unit

                state.photoCount == 0 -> Column {
                    if (!state.recent && !state.filters.isEmpty) FilterChips(state, actions)
                    EmptyGrid(state, actions, Modifier.padding(contentPadding))
                }

                else -> PhotoGrid(
                    entries = state.entries,
                    selected = state.selected,
                    thumbnails = thumbnails,
                    onOpen = { row -> open(row, actions) },
                    onSelectionChange = actions.onSelectionChange,
                    state = grid,
                    contentPadding = contentPadding,
                    mixed = state.mixed,
                    onDraw = onGridDraw,
                    dateIndex = state.dateIndex,
                    onMonthClick = { actions.onDateJumpOpen(true) },
                    filters = chips,
                )
            }
        }
    }
    val index = state.dateIndex
    if (state.dateJumpOpen && index != null) {
        val scope = rememberCoroutineScope()
        GoToDateSheet(
            index = index,
            current = remember { derivedStateOf { index.monthAt(grid.firstVisibleItemIndex) } }.value,
            labels = rememberDateLabels(),
            onPick = { month ->
                actions.onDateJumpOpen(false)
                index.startOf(month)?.let { start -> scope.launch { grid.scrollToItem(start) } }
            },
            onDismiss = { actions.onDateJumpOpen(false) },
        )
    }
}

/** What the sync has to say, in one line that opens the Photo server screen; nothing while all is well. */
@Composable
private fun SyncLine(badge: SyncBadge, onClick: () -> Unit) {
    val colors = RevealTheme.colors
    val (text, icon, tint) = when (badge) {
        is SyncBadge.Uploading -> Triple(
            stringResource(R.string.library_sync_uploading, NumberFormat.getIntegerInstance().format(badge.count)),
            PhosphorRegular.CloudArrowUp,
            colors.primary,
        )

        SyncBadge.Offline ->
            Triple(stringResource(R.string.library_sync_offline), PhosphorRegular.CloudSlash, colors.warning)

        SyncBadge.Problem ->
            Triple(stringResource(R.string.library_sync_problem), PhosphorRegular.WarningCircle, colors.destructive)

        else -> return
    }
    Row(
        Modifier
            .fillMaxWidth()
            .testTag(LibraryTags.SYNC_STATUS)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        Text(
            text,
            style = RevealTheme.typography.ui,
            color = colors.foreground,
            modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
        )
        Icon(
            PhosphorRegular.CaretRight,
            contentDescription = null,
            tint = colors.mutedForeground,
            modifier = Modifier.size(16.dp),
        )
    }
}

/** Indexing progress, unplugged or lost access: one line above the grid. */
@Composable
private fun SourceBanner(source: SourceItem) {
    val colors = RevealTheme.colors
    val indexing = source.indexing
    when {
        source.state == SourceState.UNPLUGGED -> BannerText(
            stringResource(
                R.string.library_unplugged_banner,
                source.volumeName ?: stringResource(R.string.library_unplugged_volume),
            ),
            colors.warning,
        )

        source.state == SourceState.PERMISSION_LOST -> BannerText(
            stringResource(R.string.library_permission_banner),
            colors.destructive,
        )

        indexing != null -> Column(Modifier.fillMaxWidth()) {
            val format = NumberFormat.getIntegerInstance()
            val text = if (indexing.phase == IndexPhase.METADATA) {
                stringResource(
                    R.string.library_indexing_metadata,
                    format.format(indexing.done),
                    format.format(indexing.total),
                )
            } else {
                stringResource(R.string.library_indexing, format.format(indexing.done))
            }
            if (indexing.total > 0) {
                LinearProgressIndicator(
                    progress = { indexing.done.toFloat() / indexing.total },
                    modifier = Modifier.fillMaxWidth(),
                    color = colors.primary,
                    trackColor = colors.muted,
                    drawStopIndicator = {},
                )
            } else {
                LinearProgressIndicator(Modifier.fillMaxWidth(), color = colors.primary, trackColor = colors.muted)
            }
            Text(
                text,
                style = RevealTheme.typography.ui,
                color = colors.mutedForeground,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
private fun BannerText(text: String, tint: Color) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(PhosphorRegular.Warning, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        Text(
            text,
            style = RevealTheme.typography.ui,
            color = RevealTheme.colors.foreground,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}

/** A grid tap: an unavailable photo explains itself, a conflict copy opens the chooser, anything else the viewer. */
private fun open(row: PhotoRow, actions: LibraryActions) = when {
    row.unavailable -> actions.onOpenUnavailable(row)
    row.conflict -> actions.onOpenConflict(row)
    else -> actions.onOpen(row)
}
