package dev.hfps.reveal.feature.library.viewer

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.hfps.image.decode.IntRect
import dev.hfps.image.decode.Sampling
import dev.hfps.reveal.data.edit.VersionInfo
import dev.hfps.reveal.data.handoff.GalleryAccess
import dev.hfps.reveal.data.model.PickFlag
import dev.hfps.reveal.data.thumb.RegionSource
import dev.hfps.reveal.designsystem.components.PrimaryButton
import dev.hfps.reveal.designsystem.components.TopBarHeight
import dev.hfps.reveal.designsystem.components.UnavailablePlaceholder
import dev.hfps.reveal.designsystem.icons.PhosphorRegular
import dev.hfps.reveal.designsystem.shell.LocalToaster
import dev.hfps.reveal.designsystem.theme.EditorTheme
import dev.hfps.reveal.designsystem.theme.RevealTheme
import dev.hfps.reveal.feature.library.ConflictSheet
import dev.hfps.reveal.feature.library.ForgetSheet
import dev.hfps.reveal.feature.library.R
import dev.hfps.reveal.feature.library.TwoPaneMinWidth
import dev.hfps.reveal.feature.library.UnavailableSheet
import dev.hfps.reveal.feature.library.UnavailableTags
import dev.hfps.reveal.feature.library.copyNamer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The full-screen viewer (always dark, zero-chroma surround like the editor): swipe between photos (pairs are one
 * page), pinch or double-tap to 100 %, tap to hide the bars ([ViewerBars]). The information is a sheet, or a panel
 * beside the photo on wide windows. One sheet at a time.
 */
@Suppress("LongMethod", "CyclomaticComplexMethod")
@Composable
fun ViewerScreen(
    onBack: () -> Unit,
    onEdit: (versionId: Long, strip: String?) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ViewerViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val pages: ViewerPages = viewModel
    var chrome by remember { mutableStateOf(true) }
    var info by rememberSaveable { mutableStateOf(false) }
    val toaster = LocalToaster.current
    val resolved = stringResource(R.string.conflict_already_resolved)
    LaunchedEffect(viewModel, resolved) { viewModel.alreadyResolved.collect { toaster?.show(resolved) } }
    BackHandler(onBack = onBack)
    // The photo whose sheet asked for the permission: the sheet is closed by the time Android answers.
    var askedFor by rememberSaveable { mutableStateOf<Long?>(null) }
    val galleryPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        askedFor?.let(viewModel::tryAgain)
        askedFor = null
    }
    EditorTheme {
        BoxWithConstraints(modifier.fillMaxSize().background(RevealTheme.colors.background)) {
            val wide = maxWidth >= TwoPaneMinWidth
            // The info side panel closes on back before the viewer does (the phone's sheet has its own window).
            BackHandler(enabled = wide && info) { info = false }
            if (!state.loaded) return@BoxWithConstraints
            val pager = rememberPagerState(initialPage = state.start) { state.pages.size }
            val currentPage = state.pages.getOrNull(pager.currentPage)
            val currentId = currentPage?.photoId
            Row(Modifier.fillMaxSize()) {
                val version by produceState<VersionInfo?>(null, currentPage, state.versions) {
                    value = currentPage?.let { viewModel.version(it.versionId) }
                }
                val photo by remember(currentId) { currentId?.let(viewModel::photo) ?: flowOf(null) }
                    .collectAsStateWithLifecycle(null)
                val conflict by produceState(false, currentId, state.conflictsResolved) {
                    value = currentId != null && viewModel.hasConflict(currentId)
                }
                val inTrash by produceState(false, currentId, state.reloads) {
                    value = currentId != null && pages.isInTrash(currentId)
                }
                LaunchedEffect(state.jumpTo) {
                    val target = state.jumpTo ?: return@LaunchedEffect
                    pager.scrollToPage(target.coerceIn(0, (state.pages.size - 1).coerceAtLeast(0)))
                    viewModel.jumped()
                }
                ViewerBars(
                    state = ViewerBarsState(
                        name = photo?.name.orEmpty(),
                        copyName = version?.takeIf { it.position > 0 }?.label(),
                        position = pager.currentPage + 1,
                        total = state.pages.size,
                        rating = photo?.rating,
                        flag = photo?.flag ?: PickFlag.NONE,
                        canEdit = !inTrash,
                        conflict = conflict,
                        infoOpen = wide && info,
                    ),
                    actions = ViewerBarsActions(
                        onBack = onBack,
                        onInfo = { info = !info },
                        onVersions = { currentPage?.let { viewModel.openVersions(it, photo?.name.orEmpty()) } },
                        onResolve = { photo?.let { viewModel.openConflict(it.id, it.name) } },
                        onRate = { stars -> photo?.let { viewModel.rate(it.id, stars) } },
                        onFlag = { flag -> photo?.let { viewModel.flag(it.id, flag) } },
                        onEdit = { currentPage?.let { onEdit(it.versionId, viewModel.strip) } },
                    ),
                    visible = chrome,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                ) {
                    var zoomed by remember { mutableStateOf(false) }
                    HorizontalPager(
                        state = pager,
                        userScrollEnabled = !zoomed,
                        // One page per version: a virtual copy is a page of its own (docs/adr/0025).
                        key = { state.pages[it].versionId },
                        beyondViewportPageCount = 1,
                        modifier = Modifier.fillMaxSize().testTag(ViewerTags.PAGER),
                    ) { page ->
                        val id = state.pages[page].photoId
                        ViewerPage(
                            id = id,
                            versionId = state.pages[page].versionId,
                            pages = pages,
                            reloads = state.reloads,
                            onExplain = { viewModel.explain(id) },
                            active = pager.currentPage == page,
                            onTap = { chrome = !chrome },
                            onZoomChange = { if (pager.currentPage == page) zoomed = it },
                        )
                    }
                }
                // It follows the page on screen.
                if (wide && info && currentId != null) {
                    InfoPanel(
                        photoId = currentId,
                        pages = pages,
                        onClose = { info = false },
                        modifier = Modifier.width(InfoPanelWidth).fillMaxHeight(),
                    )
                }
            }
            // One sheet at a time: each gives its place to the one it leads to.
            state.unavailable?.let { unavailable ->
                UnavailableSheet(
                    info = unavailable,
                    onOpenApp = viewModel::openSender,
                    onGallery = {
                        viewModel.dismissUnavailable()
                        askedFor = unavailable.photoId
                        galleryPermission.launch(GalleryAccess.permissions())
                    },
                    onTryAgain = { viewModel.tryAgain(unavailable.photoId) },
                    onRemove = { viewModel.forget(unavailable.photoId) },
                    onDismiss = viewModel::dismissUnavailable,
                )
            }
            state.conflict?.let { choice ->
                ConflictSheet(
                    choice = choice,
                    thumbnail = { side -> viewModel.conflictThumbnail(choice.pair.photoId, side) },
                    onKeep = viewModel::keepConflict,
                    onDismiss = viewModel::dismissConflict,
                )
            }
            state.versions?.let { ui ->
                val context = LocalContext.current
                VersionsSheet(
                    ui = ui,
                    actions = VersionsActions(
                        onShow = viewModel::showVersion,
                        onCreate = { source -> viewModel.createCopy(source, copyNamer(context)) },
                        onRename = viewModel::renameVersion,
                        onDelete = viewModel::deleteVersion,
                        onDismiss = viewModel::dismissVersions,
                    ),
                )
            }
            state.forgetPrompt?.let { prompt ->
                ForgetSheet(
                    prompt,
                    onConfirm = { viewModel.confirmForget(onBack) },
                    onDismiss = viewModel::dismissForget,
                )
            }
            val infoSheet = info && !wide && !state.sheetOpen
            if (infoSheet && currentId != null) InfoSheet(currentId, pages, onDismiss = { info = false })
        }
    }
}

private val InfoPanelWidth = 360.dp

/** Smallest display decode, in case the window size is not known yet. */
private const val MIN_DISPLAY_EDGE = 1080

/** One page: the screen-size image at once, full-resolution detail when zoomed past it. */
@Suppress("LongParameterList")
@Composable
private fun ViewerPage(
    id: Long,
    versionId: Long,
    pages: ViewerPages,
    reloads: Int,
    onExplain: () -> Unit,
    active: Boolean,
    onTap: () -> Unit,
    onZoomChange: (Boolean) -> Unit,
) {
    val currentOnZoomChange by rememberUpdatedState(onZoomChange)
    val window = LocalWindowInfo.current.containerSize
    val longEdge = maxOf(window.width, window.height).coerceAtLeast(MIN_DISPLAY_EDGE)
    val image by produceState<Loaded?>(null, id, versionId, reloads) {
        if (pages.isInTrash(id)) {
            value = Loaded.InTrash(pages.detail(id)?.photo?.name.orEmpty())
            return@produceState
        }
        val display = pages.display(id, versionId, longEdge)
        value = if (display == null) {
            if (pages.isUnavailable(id)) {
                Loaded.Unavailable(pages.detail(id)?.photo?.name.orEmpty())
            } else {
                Loaded.Failed
            }
        } else {
            Loaded.Image(
                display.bitmap.asImageBitmap(),
                IntSize(display.fullWidth, display.fullHeight),
                display.developed,
            )
        }
    }
    val zoom = remember(id) { ZoomState() }
    LaunchedEffect(zoom, active) { snapshotFlow { zoom.zoomed }.collect { currentOnZoomChange(it && active) } }
    if (!active) {
        LaunchedEffect(Unit) {
            zoom.scale = 1f
            zoom.offset = androidx.compose.ui.geometry.Offset.Zero
        }
    }
    when (val loaded = image) {
        null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = RevealTheme.colors.primary)
        }

        Loaded.Failed -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text(
                stringResource(R.string.viewer_unavailable),
                style = RevealTheme.typography.body,
                color = RevealTheme.colors.mutedForeground,
                textAlign = TextAlign.Center,
            )
        }

        is Loaded.Unavailable -> UnavailablePage(loaded.name, onExplain)

        is Loaded.InTrash -> InTrashPage(loaded.name)

        is Loaded.Image -> {
            val detail = rememberDetail(id, versionId, loaded, zoom, pages, active)
            ZoomableImage(
                base = loaded.bitmap,
                fullSize = loaded.fullSize,
                state = zoom,
                detail = detail,
                onTap = onTap,
            )
        }
    }
}

/** A photo nothing can show, with what happened and a way to the actions. */
@Composable
private fun UnavailablePage(name: String, onExplain: () -> Unit) {
    NotePage(
        name,
        stringResource(R.string.library_unavailable_label),
        stringResource(R.string.viewer_unavailable_title),
        stringResource(R.string.viewer_unavailable_body),
    ) {
        PrimaryButton(
            text = stringResource(R.string.viewer_unavailable_details),
            onClick = onExplain,
            icon = PhosphorRegular.Info,
            modifier = Modifier.padding(top = 16.dp).testTag(UnavailableTags.VIEWER_DETAILS),
        )
    }
}

/** A photo in Hoard's trash (ADR 0018 "R1"): what happened and how it comes back; nothing to open or edit. */
@Composable
private fun InTrashPage(name: String) {
    NotePage(
        name,
        stringResource(R.string.library_in_trash_label),
        stringResource(R.string.viewer_in_trash_title),
        stringResource(R.string.viewer_in_trash_body),
        Modifier.testTag(ViewerTags.IN_TRASH),
    )
}

/** The centred placeholder of a photo with what to say about it. It scrolls clear of the bars in a short window. */
@Composable
private fun NotePage(
    name: String,
    label: String,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    action: @Composable () -> Unit = {},
) {
    BoxWithConstraints(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val short = maxHeight < SHORT_HEIGHT
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp)
                .padding(top = TopBarHeight + 16.dp, bottom = if (short) 72.dp else 136.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.size(if (short) 96.dp else 180.dp).clip(RevealTheme.shapes.card)) {
                UnavailablePlaceholder(name, label)
            }
            Text(
                title,
                style = RevealTheme.typography.title,
                color = RevealTheme.colors.foreground,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 20.dp),
            )
            Text(
                body,
                style = RevealTheme.typography.body,
                color = RevealTheme.colors.mutedForeground,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 560.dp).padding(top = 8.dp),
            )
            action()
        }
    }
}

private sealed interface Loaded {
    data object Failed : Loaded

    /** No file, no preview: the placeholder with its explanation (FIX/U). */
    class Unavailable(val name: String) : Loaded

    /** In Hoard's trash: a note, never the image (R1). */
    class InTrash(val name: String) : Loaded

    class Image(val bitmap: ImageBitmap, val fullSize: IntSize, val developed: Boolean) : Loaded
}

/**
 * The full-resolution detail of the visible area, decoded after the gesture settles: regions of the camera
 * rendering (JPEG/HEIF), or for a RAW alone a larger develop render once.
 */
@Composable
private fun rememberDetail(
    id: Long,
    versionId: Long,
    loaded: Loaded.Image,
    zoom: ZoomState,
    pages: ViewerPages,
    active: Boolean,
): DetailTile? {
    var detail by remember(id) { mutableStateOf<DetailTile?>(null) }
    var region by remember(id) { mutableStateOf<RegionSource?>(null) }
    var regionTried by remember(id) { mutableStateOf(false) }
    androidx.compose.runtime.DisposableEffect(id) { onDispose { region?.close() } }
    LaunchedEffect(id, active) {
        if (!active) return@LaunchedEffect
        snapshotFlow { Triple(zoom.scale, zoom.offset, zoom.viewport) }.collectLatest {
            delay(SETTLE_MS)
            val baseScale = loaded.bitmap.width.toFloat() / loaded.fullSize.width.coerceAtLeast(1)
            // Detail only when the screen shows more pixels than the base image has.
            if (!zoom.zoomed || zoom.screenScale <= baseScale * DETAIL_THRESHOLD ||
                loaded.developed
            ) {
                return@collectLatest
            }
            if (!regionTried) {
                regionTried = true
                region = pages.region(id)
                if (region == null) {
                    // A RAW without its JPEG: develop it larger once (half-size decode) and use it as the detail.
                    val big = pages.developed(id, versionId, RAW_DETAIL_EDGE) ?: return@collectLatest
                    detail =
                        DetailTile(
                            big.asImageBitmap(),
                            Rect(0f, 0f, loaded.fullSize.width.toFloat(), loaded.fullSize.height.toFloat()),
                        )
                    return@collectLatest
                }
            }
            val source = region ?: return@collectLatest
            val visible = zoom.visibleImageRect()
            val rect = IntRect(
                visible.left.toInt(),
                visible.top.toInt(),
                visible.right.toInt() + 1,
                visible.bottom.toInt() + 1,
            )
            val sample = Sampling.sampleForScale(zoom.screenScale)
            val bitmap =
                withContext(Dispatchers.IO) { runCatching { source.decode(rect, sample) }.getOrNull() }
                    ?: return@collectLatest
            detail =
                DetailTile(
                    bitmap.asImageBitmap(),
                    Rect(rect.left.toFloat(), rect.top.toFloat(), rect.right.toFloat(), rect.bottom.toFloat()),
                )
        }
    }
    return detail
}

private const val SETTLE_MS = 150L
private const val DETAIL_THRESHOLD = 1.1f
private const val RAW_DETAIL_EDGE = 3200
