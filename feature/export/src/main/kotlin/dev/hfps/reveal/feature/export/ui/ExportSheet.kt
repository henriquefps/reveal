package dev.hfps.reveal.feature.export.ui

import android.Manifest
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.hfps.reveal.designsystem.components.Eyebrow
import dev.hfps.reveal.designsystem.components.HfpsBottomSheet
import dev.hfps.reveal.designsystem.components.HfpsFootnote
import dev.hfps.reveal.designsystem.components.HfpsGroup
import dev.hfps.reveal.designsystem.components.HfpsIntro
import dev.hfps.reveal.designsystem.components.HfpsListRow
import dev.hfps.reveal.designsystem.components.HfpsSheetActions
import dev.hfps.reveal.designsystem.components.PrimaryButton
import dev.hfps.reveal.designsystem.components.RevealChip
import dev.hfps.reveal.designsystem.components.RowMark
import dev.hfps.reveal.designsystem.components.RowTone
import dev.hfps.reveal.designsystem.components.SecondaryButton
import dev.hfps.reveal.designsystem.icons.PhosphorRegular
import dev.hfps.reveal.designsystem.theme.RevealTheme
import dev.hfps.reveal.feature.export.R
import dev.hfps.reveal.feature.export.destination.ShareCache
import dev.hfps.reveal.feature.export.engine.ExportFailure
import dev.hfps.reveal.feature.export.model.ExportDestination
import dev.hfps.reveal.feature.export.model.ExportFormat
import dev.hfps.reveal.feature.export.model.ExportOptions
import dev.hfps.reveal.feature.export.model.ExportPreset
import dev.hfps.reveal.feature.export.model.MetadataLevel
import dev.hfps.reveal.feature.export.model.NameTemplate
import dev.hfps.reveal.pipeline.export.SharpenAmount
import dev.hfps.reveal.pipeline.export.SharpenMedium

/** Test tags of the export sheet (instrumented tests are locale-independent). */
object ExportTags {
    const val SHEET = "export_sheet"
    const val START = "export_start"
    const val CANCEL = "export_cancel"
    const val DONE = "export_done"
    const val SHARE_RESULTS = "export_share_results"
    const val PROGRESS = "export_progress"
    const val COLOUR_SRGB = "export_colour_srgb"
    const val COLOUR_P3 = "export_colour_p3"
    const val ORIGINAL_SIDECAR = "export_original_sidecar"
    const val SHARPEN_OFF = "export_sharpen_off"
    const val DEST_PICTURES = "export_dest_pictures"
    const val DEST_FOLDER = "export_dest_folder"
    const val DEST_SHARE = "export_dest_share"
    const val DEST_CHANGE = "export_dest_change"
    const val QUALITY = "export_quality"
    const val SIZE_NUMBER = "export_size_number"
    const val REMOVE_LOCATION = "export_remove_location"
    const val CAPTURE_TIME = "export_capture_time"
    const val AUTHOR = "export_author"
    const val COPYRIGHT = "export_copyright"
    const val SUFFIX = "export_name_suffix"
    const val PRESETS = "export_presets"

    /** The picked user preset's row: opens its page (update, rename, delete). */
    const val PRESET = "export_preset"
    const val PRESET_SAVE = "export_preset_save"
    const val PRESET_RENAME = "export_preset_rename"
    const val PRESET_UPDATE = "export_preset_update"
    const val PRESET_DELETE = "export_preset_delete"

    /** The field and the button of the pages that ask (a number, a preset's name, its removal). */
    const val FIELD = "export_field"
    const val CONFIRM = "export_confirm"

    /** The row of the first page that opens [page]. */
    fun row(page: ExportPage) = "export_row_${page.name.lowercase()}"

    /** The chip of the preset [key] (`builtin:instagram`, `builtin:web`, `builtin:full` or a user preset's uuid). */
    fun preset(key: String) = "export_preset_$key"

    /** The option of bit depth [bits]. */
    fun depth(bits: Int) = "export_depth_$bits"

    fun format(format: ExportFormat) = "export_format_${format.name.lowercase()}"

    fun metadata(level: MetadataLevel) = "export_metadata_${level.name.lowercase()}"

    fun name(template: NameTemplate) = "export_name_${template.name.lowercase()}"

    fun size(choice: SizeChoice) = "export_size_${choice.name.lowercase()}"

    /** The option of sharpening medium [medium] / level [amount]. */
    fun sharpen(medium: SharpenMedium) = "export_sharpen_${medium.name.lowercase()}"

    fun sharpenAmount(amount: SharpenAmount) = "export_sharpen_amount_${amount.name.lowercase()}"
}

/**
 * Hosts the export sheet for [request] (null = closed): presets, a row per option with its value, and the Export button
 * with the live estimate; then progress (the job runs in the background: closing the sheet does not stop it) and the
 * result. Share hands the files to the system share sheet and deletes them when it returns. [onAuthorSettings] opens
 * Settings › Editing and XMP; the sheet, its page included, is still there when the user comes back or turns the
 * device.
 */
@Composable
fun ExportSheetHost(
    request: ExportRequest?,
    onDismiss: () -> Unit,
    onAuthorSettings: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ExportViewModel = hiltViewModel(),
) {
    // The caller's request does not outlive its screen; the view model's does.
    var open by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(request) {
        if (request != null) {
            viewModel.open(request)
            open = true
        }
    }
    val state by viewModel.state.collectAsStateWithLifecycle()
    if (!open || state.request == null) return
    val context = LocalContext.current
    val shareLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        // The share sheet returned: the receiving app has read the files.
        ShareCache.clear(context)
    }
    // Sharing files already saved (Pictures/Reveal, a folder): nothing to clean up when the sheet returns.
    val shareResultsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {}
    LaunchedEffect(state.share) {
        if (state.share.isEmpty()) return@LaunchedEffect
        shareLauncher.launch(Intent.createChooser(shareIntent(state.share, state.options.format.mimeType), null))
        viewModel.onShareLaunched()
    }
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) viewModel.setFolder(uri, folderName(uri))
    }
    val notifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        viewModel.start()
    }
    val actions = ExportSheetActions(
        onOptions = viewModel::setOptions,
        onFormat = viewModel::setFormat,
        onDestination = viewModel::setDestination,
        onPickFolder = { folderPicker.launch(null) },
        onRememberedFolder = viewModel::rememberedFolder,
        onStart = {
            val ask = needsNotifications(context)
            if (ask) notifications.launch(Manifest.permission.POST_NOTIFICATIONS) else viewModel.start()
        },
        onCancel = viewModel::cancel,
        onPreset = viewModel::pickPreset,
        onSavePreset = viewModel::savePreset,
        onRenamePreset = viewModel::renamePreset,
        onUpdatePreset = viewModel::updatePreset,
        onDeletePreset = viewModel::deletePreset,
        onShareResults = { uris ->
            shareResultsLauncher.launch(Intent.createChooser(shareIntent(uris, state.options.format.mimeType), null))
        },
        onAuthorSettings = onAuthorSettings,
    )
    ExportSheet(
        state,
        actions,
        onDismiss = {
            open = false
            viewModel.dismissRun()
            onDismiss()
        },
        modifier = modifier,
    )
}

private fun needsNotifications(context: Context): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
    PackageManager.PERMISSION_GRANTED

/** Everything the sheet content can ask for (stateless sheet for screenshots). */
class ExportSheetActions(
    val onOptions: (ExportOptions) -> Unit = {},
    /** A format or a destination chosen by the user, even the one already set. */
    val onFormat: (ExportFormat) -> Unit = {},
    val onDestination: (ExportDestination) -> Unit = {},
    val onPickFolder: () -> Unit = {},
    val onRememberedFolder: () -> ExportDestination.Folder? = { null },
    val onStart: () -> Unit = {},
    val onCancel: () -> Unit = {},
    /** Share the files the finished run saved ([ExportRun.results]) through the system share sheet. */
    val onShareResults: (List<Uri>) -> Unit = {},
    /** Settings › Editing and XMP, where the author and copyright are. */
    val onAuthorSettings: () -> Unit = {},
    /** Export presets (docs/adr/0025): pick one, save the current options as one, rename, update, delete. */
    val onPreset: (ExportPreset) -> Unit = {},
    val onSavePreset: (name: String) -> Unit = {},
    val onRenamePreset: (uuid: String, name: String) -> Unit = { _, _ -> },
    val onUpdatePreset: (uuid: String) -> Unit = {},
    val onDeletePreset: (uuid: String) -> Unit = {},
)

/**
 * The export sheet (ADR 0028 D): a bottom sheet on phones, a centred dialog on tablets. A row of the first page opens
 * its options ([ExportPage]) in the same sheet, with back; the Export button stays under both. An option page is at
 * least as tall as the first one, so the button does not move under the finger.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ExportSheet(
    state: ExportUiState,
    actions: ExportSheetActions,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var opened by rememberSaveable { mutableStateOf<ExportPage?>(null) }
    // The preset a preset's page is about: the page goes with it, it never turns into another preset's.
    var openedPreset by rememberSaveable { mutableStateOf<String?>(null) }
    val valid = opened?.takeIf {
        !it.ofPreset || (state.active is ExportPreset.User && state.activePreset == openedPreset)
    }
    LaunchedEffect(valid) { if (valid == null) opened = null }
    val open = { to: ExportPage? ->
        opened = to
        openedPreset = state.activePreset
    }
    val page = valid?.takeIf { state.run == null }
    val firstScroll = rememberScrollState()
    var firstHeight by remember { mutableIntStateOf(0) }
    val back = { open(page?.back(state)) }
    HfpsBottomSheet(
        onDismissRequest = onDismiss,
        modifier = modifier.testTag(ExportTags.SHEET),
        title = state.run?.title() ?: page?.title(state) ?: stringResource(R.string.export_title),
        onBack = back.takeIf { page != null },
        backContentDescription = stringResource(R.string.export_back),
    ) {
        val run = state.run
        // On a phone on its side the keyboard leaves room for the field only.
        val typing = WindowInsets.isImeVisible
        when {
            run != null -> RunSection(run, actions, onDismiss)

            page == null -> {
                Column(
                    Modifier
                        .weight(1f, fill = false)
                        .onSizeChanged { firstHeight = it.height }
                        .verticalScroll(firstScroll),
                ) { FirstPage(state, actions, open) }
                if (!typing) StartButton(state, actions)
            }

            else -> {
                BackHandler(onBack = back)
                val height = with(LocalDensity.current) { if (page.exports) firstHeight.toDp() else 0.dp }
                key(page) {
                    PageContent(page, state, actions, open, Modifier.heightIn(min = height))
                }
                if (page.exports && !typing) StartButton(state, actions)
            }
        }
    }
}

/** The presets, a row per option with its value, what to know about them, and the user's preset. */
@Composable
private fun ColumnScope.FirstPage(state: ExportUiState, actions: ExportSheetActions, onOpen: (ExportPage) -> Unit) {
    Eyebrow(stringResource(R.string.export_presets), Modifier.padding(start = 2.dp, top = 12.dp, bottom = 2.dp))
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.testTag(ExportTags.PRESETS),
    ) {
        for (preset in state.presets) {
            RevealChip(
                preset.label(),
                preset.key == state.activePreset,
                { actions.onPreset(preset) },
                Modifier.testTag(ExportTags.preset(preset.key)),
            )
        }
    }
    val rows = if (state.options.format.rendered) RENDERED_ROWS else ORIGINAL_ROWS
    HfpsGroup {
        for (page in rows) {
            HfpsListRow(
                title = page.title(state),
                value = page.value(state),
                mark = RowMark.Screen,
                onClick = { onOpen(page) },
                modifier = Modifier.testTag(ExportTags.row(page)),
            )
        }
    }
    for (problem in problems(state)) HfpsFootnote(problem, color = RevealTheme.colors.warning)
    sizeNote(state)?.let { HfpsFootnote(it) }
    if (!state.options.format.rendered) HfpsFootnote(stringResource(R.string.export_original_no_edit))
    PresetRow(state, onOpen)
}

/** "Save as preset", or the user's picked preset. Nothing while a built-in one is what is set. */
@Composable
private fun PresetRow(state: ExportUiState, onOpen: (ExportPage) -> Unit) {
    when (val active = state.active) {
        is ExportPreset.BuiltIn -> Unit

        is ExportPreset.User -> HfpsGroup {
            HfpsListRow(
                title = stringResource(R.string.export_preset),
                value = if (state.presetModified) {
                    stringResource(R.string.export_preset_modified, active.name)
                } else {
                    active.name
                },
                mark = RowMark.Screen,
                onClick = { onOpen(ExportPage.PRESET) },
                modifier = Modifier.testTag(ExportTags.PRESET),
            )
        }

        null -> HfpsGroup {
            HfpsListRow(
                title = stringResource(R.string.export_preset_save),
                icon = PhosphorRegular.Plus,
                tone = RowTone.Action,
                iconTint = RevealTheme.colors.primary,
                onClick = { onOpen(ExportPage.PRESET_SAVE) },
                modifier = Modifier.testTag(ExportTags.PRESET_SAVE),
            )
        }
    }
}

/** One short sentence each. */
@Composable
private fun problems(state: ExportUiState): List<String> = buildList {
    state.lostFormat?.let { add(stringResource(R.string.export_lost_format, it.label(), state.options.format.label())) }
    state.lostFolder?.let { folder ->
        val name = folder.ifBlank { stringResource(R.string.export_destination_folder) }
        add(stringResource(R.string.export_lost_folder, name))
    }
    sidecarProblem(state.options)?.let { add(it) }
    if (state.previewOnly > 0) {
        add(pluralStringResource(R.plurals.export_preview_only, state.previewOnly, state.previewOnly))
    }
}

/** "Export 5 photos · about 410 kB each"; without the size until it is known. */
@Composable
private fun StartButton(state: ExportUiState, actions: ExportSheetActions) {
    PrimaryButton(
        text = startLabel(state),
        onClick = actions.onStart,
        enabled = state.request != null,
        modifier = Modifier.fillMaxWidth().padding(top = 16.dp).testTag(ExportTags.START),
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun ExportRun.title(): String = when {
    !finished -> stringResource(R.string.export_progress, minOf(done + 1, total), total)
    cancelled -> pluralStringResource(R.plurals.export_result_cancelled, exported, exported)
    exported in 1..<total -> pluralStringResource(R.plurals.export_result_partial, total, exported, total)
    exported > 0 -> pluralStringResource(R.plurals.export_result_done, exported, exported)
    waiting > 0 -> pluralStringResource(R.plurals.export_notification_waiting, waiting, waiting)
    else -> stringResource(R.string.export_result_none)
}

/** Progress, then the result: what failed, each with its reason, and what waits for its original. */
@Composable
private fun ColumnScope.RunSection(run: ExportRun, actions: ExportSheetActions, onDone: () -> Unit) {
    if (!run.finished) {
        LinearProgressIndicator(
            progress = { run.fraction.coerceIn(0f, 1f) },
            color = RevealTheme.colors.primary,
            trackColor = RevealTheme.colors.input,
            drawStopIndicator = {},
            modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp).testTag(ExportTags.PROGRESS),
        )
        HfpsIntro(stringResource(R.string.export_progress_background))
        HfpsSheetActions {
            SecondaryButton(
                stringResource(R.string.export_cancel),
                actions.onCancel,
                Modifier.testTag(ExportTags.CANCEL),
            )
        }
        return
    }
    Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
        if (run.failures.isNotEmpty()) {
            HfpsGroup(title = stringResource(R.string.export_result_failed)) {
                for ((name, failure) in run.failures) {
                    HfpsListRow(
                        title = name,
                        supporting = {
                            Text(
                                stringResource(failure.label()),
                                style = RevealTheme.typography.small,
                                color = RevealTheme.colors.warning,
                            )
                        },
                    )
                }
            }
        }
        if (run.waiting > 0) {
            HfpsIntro(
                pluralStringResource(R.plurals.export_result_waiting, run.waiting, run.waiting),
                Modifier.padding(top = 12.dp),
            )
        }
    }
    HfpsSheetActions {
        if (run.results.isNotEmpty()) {
            SecondaryButton(
                stringResource(R.string.export_share_results),
                { actions.onShareResults(run.results) },
                Modifier.testTag(ExportTags.SHARE_RESULTS),
            )
        }
        PrimaryButton(stringResource(R.string.export_done), onDone, Modifier.testTag(ExportTags.DONE))
    }
}

/** Why an item failed, and what to do when there is something to do. */
fun ExportFailure.label(): Int = when (this) {
    ExportFailure.SOURCE_MISSING -> R.string.export_failure_source
    ExportFailure.UNSUPPORTED -> R.string.export_failure_unsupported
    ExportFailure.DESTINATION_UNAVAILABLE -> R.string.export_failure_destination
    ExportFailure.LOW_STORAGE -> R.string.export_failure_storage
    ExportFailure.OUT_OF_MEMORY -> R.string.export_failure_memory
    ExportFailure.GPU_UNSUPPORTED -> R.string.export_failure_gpu
    ExportFailure.ORIGINAL_ELSEWHERE -> R.string.export_failure_elsewhere
    ExportFailure.FAILED -> R.string.export_failure_other
}

/**
 * `ACTION_SEND` (one file) or `ACTION_SEND_MULTIPLE` with the [uris] in `EXTRA_STREAM` and the `ClipData` (which
 * carries the read grant to the receiving app), typed [mimeType].
 */
fun shareIntent(uris: List<Uri>, mimeType: String): Intent {
    val intent = if (uris.size == 1) {
        Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uris.first())
    } else {
        Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
    }
    intent.type = mimeType
    intent.clipData =
        ClipData.newRawUri(null, uris.first()).apply { uris.drop(1).forEach { addItem(ClipData.Item(it)) } }
    intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    return intent
}

private fun folderName(tree: Uri): String =
    runCatching { DocumentsContract.getTreeDocumentId(tree).substringAfterLast(':').substringAfterLast('/') }
        .getOrNull().orEmpty()

private val RENDERED_ROWS = listOf(
    ExportPage.FORMAT,
    ExportPage.SIZE,
    ExportPage.COLOUR,
    ExportPage.SHARPENING,
    ExportPage.METADATA,
    ExportPage.DESTINATION,
    ExportPage.NAME,
)

/** The original copy has no size, colour or metadata of its own, and keeps the original's name. */
private val ORIGINAL_ROWS = listOf(ExportPage.FORMAT, ExportPage.DESTINATION)
