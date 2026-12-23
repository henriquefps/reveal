package dev.hfps.reveal.feature.export.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import dev.hfps.reveal.data.export.ExportPresetRepository
import dev.hfps.reveal.designsystem.R as DesignR
import dev.hfps.reveal.designsystem.components.DestructiveButton
import dev.hfps.reveal.designsystem.components.HfpsChoiceRow
import dev.hfps.reveal.designsystem.components.HfpsFootnote
import dev.hfps.reveal.designsystem.components.HfpsGroup
import dev.hfps.reveal.designsystem.components.HfpsIntro
import dev.hfps.reveal.designsystem.components.HfpsListRow
import dev.hfps.reveal.designsystem.components.HfpsSheetActions
import dev.hfps.reveal.designsystem.components.HfpsSwitchRow
import dev.hfps.reveal.designsystem.components.PrimaryButton
import dev.hfps.reveal.designsystem.components.RowMark
import dev.hfps.reveal.designsystem.components.RowTone
import dev.hfps.reveal.designsystem.components.SecondaryButton
import dev.hfps.reveal.designsystem.components.slider.NumericInput
import dev.hfps.reveal.designsystem.components.slider.RevealSlider
import dev.hfps.reveal.designsystem.icons.PhosphorRegular
import dev.hfps.reveal.designsystem.theme.RevealTheme
import dev.hfps.reveal.feature.export.R
import dev.hfps.reveal.feature.export.encode.EncoderSupport
import dev.hfps.reveal.feature.export.model.ExportColour
import dev.hfps.reveal.feature.export.model.ExportDestination
import dev.hfps.reveal.feature.export.model.ExportFormat
import dev.hfps.reveal.feature.export.model.ExportOptions
import dev.hfps.reveal.feature.export.model.ExportPreset
import dev.hfps.reveal.feature.export.model.ExportPresets
import dev.hfps.reveal.feature.export.model.MetadataLevel
import dev.hfps.reveal.feature.export.model.NameTemplate
import dev.hfps.reveal.pipeline.export.OutputSharpening
import dev.hfps.reveal.pipeline.export.SharpenAmount
import dev.hfps.reveal.pipeline.export.SharpenMedium

/** A page of the export sheet, opened over its first one; back goes to [parent] (null = the first page). */
enum class ExportPage(val parent: ExportPage? = null) {
    FORMAT,
    SIZE,
    COLOUR,
    SHARPENING,
    METADATA,
    DESTINATION,
    NAME,

    /** The numeric input of the quality and of a size. */
    QUALITY_INPUT(FORMAT),
    SIZE_INPUT(SIZE),
    PRESET,
    PRESET_SAVE,
    PRESET_RENAME(PRESET),
    PRESET_DELETE(PRESET),
}

/** The option pages keep the Export button; a preset's pages and the numeric inputs have buttons of their own. */
internal val ExportPage.exports: Boolean get() = ordinal <= ExportPage.NAME.ordinal

/** The page is about the picked user preset, and goes with it. */
internal val ExportPage.ofPreset: Boolean
    get() = this == ExportPage.PRESET || parent == ExportPage.PRESET

/** Where back goes: a changed preset saved as a new one was asked from the preset's page. */
internal fun ExportPage.back(state: ExportUiState): ExportPage? =
    if (this == ExportPage.PRESET_SAVE && state.active is ExportPreset.User) ExportPage.PRESET else parent

@Composable
internal fun ExportPage.title(state: ExportUiState): String {
    val preset = (state.active as? ExportPreset.User)?.name.orEmpty()
    return when (this) {
        ExportPage.FORMAT -> stringResource(R.string.export_format)
        ExportPage.SIZE -> stringResource(R.string.export_size)
        ExportPage.COLOUR -> stringResource(R.string.export_colour)
        ExportPage.SHARPENING -> stringResource(R.string.export_sharpening)
        ExportPage.METADATA -> stringResource(R.string.export_metadata)
        ExportPage.DESTINATION -> stringResource(R.string.export_destination)
        ExportPage.NAME -> stringResource(R.string.export_name)
        ExportPage.QUALITY_INPUT -> stringResource(R.string.export_quality)
        ExportPage.SIZE_INPUT -> stringResource(state.options.size.choice().label)
        ExportPage.PRESET -> preset
        ExportPage.PRESET_SAVE -> stringResource(R.string.export_preset_save)
        ExportPage.PRESET_RENAME -> stringResource(R.string.export_preset_rename_title)
        ExportPage.PRESET_DELETE -> stringResource(R.string.export_preset_delete_title, preset)
    }
}

/** The options of [page]; they apply as they change. [onOpen] goes to another page (null = the first one). */
@Composable
internal fun ColumnScope.PageContent(
    page: ExportPage,
    state: ExportUiState,
    actions: ExportSheetActions,
    onOpen: (ExportPage?) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (page.exports || page == ExportPage.PRESET) {
        Column(modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            Options(page, state, actions, onOpen)
        }
    } else {
        // The buttons scroll with the field: with the keyboard open on a phone on its side there is room for one.
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            Question(page, state, actions, onOpen)
        }
    }
}

@Composable
private fun ColumnScope.Options(
    page: ExportPage,
    state: ExportUiState,
    actions: ExportSheetActions,
    onOpen: (ExportPage?) -> Unit,
) {
    val set = actions.onOptions
    when (page) {
        ExportPage.FORMAT -> FormatPage(state, actions, onOpen)
        ExportPage.SIZE -> SizePage(state, set, onOpen)
        ExportPage.COLOUR -> ColourPage(state, set)
        ExportPage.SHARPENING -> SharpeningPage(state.options, set)
        ExportPage.METADATA -> MetadataPage(state, actions)
        ExportPage.DESTINATION -> DestinationPage(state.options, actions)
        ExportPage.NAME -> NamePage(state, set)
        else -> (state.active as? ExportPreset.User)?.let { PresetPage(it, state.presetModified, actions, onOpen) }
    }
}

/** The pages that end with their own buttons: a number, a preset's name, its removal. */
@Composable
private fun ColumnScope.Question(
    page: ExportPage,
    state: ExportUiState,
    actions: ExportSheetActions,
    onOpen: (ExportPage?) -> Unit,
) {
    val set = actions.onOptions
    val preset = state.active as? ExportPreset.User
    val back = { onOpen(page.back(state)) }
    when (page) {
        ExportPage.QUALITY_INPUT -> NumberInput(qualityNumber(state.options, set), back)

        ExportPage.SIZE_INPUT -> sizeNumber(state, set)?.let { NumberInput(it, back) }

        ExportPage.PRESET_SAVE -> PresetName("", R.string.export_preset_save_confirm, back) {
            actions.onSavePreset(it)
            onOpen(null)
        }

        ExportPage.PRESET_RENAME -> if (preset != null) {
            PresetName(preset.name, R.string.export_preset_rename, back) {
                actions.onRenamePreset(preset.uuid, it)
                onOpen(null)
            }
        }

        else -> if (preset != null) {
            HfpsIntro(stringResource(R.string.export_preset_delete_body), Modifier.padding(top = 8.dp))
            HfpsSheetActions {
                SecondaryButton(stringResource(R.string.export_cancel), back)
                DestructiveButton(
                    stringResource(R.string.export_preset_delete),
                    {
                        actions.onDeletePreset(preset.uuid)
                        onOpen(null)
                    },
                    Modifier.testTag(ExportTags.CONFIRM),
                )
            }
        }
    }
}

/** A group of options of which one is chosen. */
@Composable
private fun <T> Choices(
    options: List<T>,
    selected: T?,
    label: @Composable (T) -> String,
    tag: (T) -> String,
    onSelect: (T) -> Unit,
    title: String? = null,
    detail: @Composable (T) -> String? = { null },
) {
    HfpsGroup(title = title, cardModifier = Modifier.selectableGroup()) {
        for (option in options) {
            HfpsChoiceRow(
                label = label(option),
                detail = detail(option),
                selected = option == selected,
                onSelect = { onSelect(option) },
                modifier = Modifier.testTag(tag(option)),
            )
        }
    }
}

@Composable
private fun NumberSlider(number: NumberOption, tag: String, onType: () -> Unit) {
    HfpsGroup {
        RevealSlider(
            label = number.label,
            value = number.value,
            spec = number.spec,
            format = number.format,
            onValueChange = number.onValue,
            onReset = number.onReset,
            testTag = tag,
            onTypeValue = onType,
        )
    }
}

/** The number typed, in the range of its slider. */
@Composable
private fun ColumnScope.NumberInput(number: NumberOption, onBack: () -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    val spec = number.spec
    FieldPage(
        label = stringResource(DesignR.string.slider_range, number.format(spec.min), number.format(spec.max)),
        initial = NumericInput.format(number.value, spec.decimals, locale),
        confirm = R.string.export_done,
        keyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
        valid = { NumericInput.parse(it, locale) != null },
        onCancel = onBack,
        onConfirm = { text ->
            NumericInput.parse(text, locale)?.let { number.onValue(spec.snap(it, spec.fineStep)) }
            onBack()
        },
    )
}

/** The formats the device can write (HEIF and AVIF only with an encoder), the quality and the bit depth. */
@Composable
private fun ColumnScope.FormatPage(state: ExportUiState, actions: ExportSheetActions, onOpen: (ExportPage?) -> Unit) {
    val set = actions.onOptions
    val options = state.options
    val support = state.support
    Choices(
        options = offeredFormats(support),
        selected = options.format,
        label = { it.label() },
        tag = { ExportTags.format(it) },
        onSelect = actions.onFormat,
        detail = { stringResource(formatDetail(it)) },
    )
    if (support != null && !support.heif) HfpsFootnote(stringResource(R.string.export_heif_unsupported))
    if (options.format.hasQuality) {
        NumberSlider(qualityNumber(options, set), ExportTags.QUALITY) { onOpen(ExportPage.QUALITY_INPUT) }
    }
    if (options.format.rendered && options.format.showsDepth) {
        val depths = support?.depths(options.format, options.colour) ?: options.format.depths
        Choices(
            options = depths,
            selected = options.effectiveDepth,
            label = { stringResource(R.string.export_depth_bits, it) },
            tag = { ExportTags.depth(it) },
            onSelect = { set(options.copy(bitDepth = it)) },
            title = stringResource(R.string.export_depth),
        )
        if (depths.size < options.format.depths.size) {
            HfpsFootnote(stringResource(R.string.export_depth_unsupported, options.format.depths.max()))
        }
    }
    if (!options.format.rendered) {
        HfpsGroup {
            HfpsSwitchRow(
                title = stringResource(R.string.export_original_sidecar),
                checked = options.originalSidecar,
                onCheckedChange = { set(options.copy(originalSidecar = it)) },
                modifier = Modifier.testTag(ExportTags.ORIGINAL_SIDECAR),
            )
        }
        sidecarProblem(options)?.let { HfpsFootnote(it, color = RevealTheme.colors.warning) }
    }
}

private fun offeredFormats(support: EncoderSupport?): List<ExportFormat> = ExportFormat.entries.filter {
    if (support == null) it != ExportFormat.HEIF && it != ExportFormat.AVIF else support.offers(it)
}

private fun formatDetail(format: ExportFormat): Int = when (format) {
    ExportFormat.JPEG -> R.string.export_jpeg_note
    ExportFormat.HEIF -> R.string.export_heif_note
    ExportFormat.AVIF -> R.string.export_avif_note
    ExportFormat.PNG -> R.string.export_png_note
    ExportFormat.TIFF -> R.string.export_tiff_note
    ExportFormat.ORIGINAL -> R.string.export_original_note
}

@Composable
private fun ColumnScope.SizePage(state: ExportUiState, set: (ExportOptions) -> Unit, onOpen: (ExportPage?) -> Unit) {
    val full = state.fullSize
    Choices(
        options = SizeChoice.entries,
        selected = state.options.size.choice(),
        label = { stringResource(it.label) },
        tag = { ExportTags.size(it) },
        onSelect = { set(state.options.copy(size = state.sizeOf(it))) },
        detail = {
            full?.takeIf { _ -> it == SizeChoice.FULL && !state.batch }
                ?.let { size -> stringResource(R.string.export_size_pixels, size.width, size.height) }
        },
    )
    sizeNumber(state, set)?.let { NumberSlider(it, ExportTags.SIZE_NUMBER) { onOpen(ExportPage.SIZE_INPUT) } }
    val out = state.outputSize
    if (out != null && !state.batch) HfpsFootnote(stringResource(R.string.export_output_size, out.width, out.height))
    sizeNote(state)?.let { HfpsFootnote(it) }
}

/** The colour spaces the format can carry on this device; every rendered file embeds its profile. */
@Composable
private fun ColourPage(state: ExportUiState, set: (ExportOptions) -> Unit) {
    val options = state.options
    val support = state.support
    Choices(
        options = ExportColour.entries.filter {
            it == ExportColour.SRGB || support == null || support.depths(options.format, it).isNotEmpty()
        },
        selected = options.colour,
        label = { it.label() },
        tag = { if (it == ExportColour.SRGB) ExportTags.COLOUR_SRGB else ExportTags.COLOUR_P3 },
        onSelect = { set(ExportPresets.usable(options.copy(colour = it), support)) },
        detail = {
            stringResource(
                if (it == ExportColour.SRGB) R.string.export_colour_srgb_note else R.string.export_colour_p3_note,
            )
        },
    )
}

/** Output sharpening (docs/adr/0009): off, or a medium and a level; applied at the export's size. */
@Composable
private fun ColumnScope.SharpeningPage(options: ExportOptions, set: (ExportOptions) -> Unit) {
    val sharpening = options.sharpening
    Choices(
        options = listOf(null) + SharpenMedium.entries,
        selected = sharpening?.medium,
        label = { stringResource(it?.label ?: R.string.export_sharpening_off) },
        tag = { medium -> medium?.let { ExportTags.sharpen(it) } ?: ExportTags.SHARPEN_OFF },
        onSelect = { medium ->
            val amount = sharpening?.amount ?: SharpenAmount.STANDARD
            set(options.copy(sharpening = medium?.let { OutputSharpening(it, amount) }))
        },
    )
    HfpsFootnote(stringResource(R.string.export_sharpening_note))
    if (sharpening != null) {
        Choices(
            options = SharpenAmount.entries,
            selected = sharpening.amount,
            label = { stringResource(it.label) },
            tag = { ExportTags.sharpenAmount(it) },
            onSelect = { set(options.copy(sharpening = sharpening.copy(amount = it))) },
            title = stringResource(R.string.export_sharpening_amount),
        )
    }
}

@Composable
private fun ColumnScope.MetadataPage(state: ExportUiState, actions: ExportSheetActions) {
    val options = state.options
    val metadata = options.metadata
    val set = actions.onOptions
    Choices(
        options = MetadataLevel.entries,
        selected = metadata.level,
        label = { stringResource(it.label) },
        tag = { ExportTags.metadata(it) },
        onSelect = { set(options.copy(metadata = metadata.copy(level = it))) },
        detail = { metadataNote(it, metadata) },
    )
    HfpsGroup {
        HfpsSwitchRow(
            title = stringResource(R.string.export_metadata_remove_location),
            // The other levels never write it.
            checked = metadata.removeLocation || metadata.level != MetadataLevel.ALL,
            onCheckedChange = { set(options.copy(metadata = metadata.copy(removeLocation = it))) },
            enabled = metadata.level == MetadataLevel.ALL,
            modifier = Modifier.testTag(ExportTags.REMOVE_LOCATION),
        )
        HfpsSwitchRow(
            title = stringResource(R.string.export_metadata_capture_time),
            checked = metadata.keepCaptureTime,
            onCheckedChange = { set(options.copy(metadata = metadata.copy(keepCaptureTime = it))) },
            modifier = Modifier.testTag(ExportTags.CAPTURE_TIME),
        )
    }
    if (metadata.level != MetadataLevel.NONE) {
        val unset = stringResource(R.string.export_metadata_unset)
        HfpsGroup {
            HfpsListRow(
                title = stringResource(R.string.export_metadata_author),
                value = state.authorship.author.ifBlank { unset },
                mark = RowMark.Screen,
                onClick = actions.onAuthorSettings,
                modifier = Modifier.testTag(ExportTags.AUTHOR),
            )
            HfpsListRow(
                title = stringResource(R.string.export_metadata_rights),
                value = state.authorship.copyright.ifBlank { unset },
                mark = RowMark.Screen,
                onClick = actions.onAuthorSettings,
                modifier = Modifier.testTag(ExportTags.COPYRIGHT),
            )
        }
    }
}

private enum class DestinationChoice(val label: Int, val tag: String) {
    PICTURES(R.string.export_destination_pictures, ExportTags.DEST_PICTURES),
    FOLDER(R.string.export_destination_folder, ExportTags.DEST_FOLDER),
    SHARE(R.string.export_destination_share, ExportTags.DEST_SHARE),
}

@Composable
private fun ColumnScope.DestinationPage(options: ExportOptions, actions: ExportSheetActions) {
    val set = actions.onDestination
    val destination = options.destination
    Choices(
        options = DestinationChoice.entries,
        selected = when (destination) {
            ExportDestination.Pictures -> DestinationChoice.PICTURES
            is ExportDestination.Folder -> DestinationChoice.FOLDER
            ExportDestination.Share -> DestinationChoice.SHARE
        },
        label = { stringResource(it.label) },
        tag = { it.tag },
        onSelect = {
            when (it) {
                DestinationChoice.PICTURES -> set(ExportDestination.Pictures)
                DestinationChoice.SHARE -> set(ExportDestination.Share)
                DestinationChoice.FOLDER -> actions.onRememberedFolder()?.let(set) ?: actions.onPickFolder()
            }
        },
        detail = {
            when (it) {
                DestinationChoice.PICTURES -> stringResource(R.string.export_destination_pictures_note)
                DestinationChoice.FOLDER -> (destination as? ExportDestination.Folder)?.name?.ifBlank { null }
                DestinationChoice.SHARE -> stringResource(R.string.export_destination_share_note)
            }
        },
    )
    if (destination is ExportDestination.Folder) {
        HfpsGroup {
            HfpsListRow(
                title = stringResource(R.string.export_destination_change),
                tone = RowTone.Action,
                onClick = actions.onPickFolder,
                modifier = Modifier.testTag(ExportTags.DEST_CHANGE),
            )
        }
    }
}

/** The name patterns, each with what it makes, and the suffix. */
@Composable
private fun ColumnScope.NamePage(state: ExportUiState, set: (ExportOptions) -> Unit) {
    val options = state.options
    val naming = options.naming
    Choices(
        options = NameTemplate.entries,
        selected = naming.template,
        label = { stringResource(it.label) },
        tag = { ExportTags.name(it) },
        onSelect = { set(options.copy(naming = naming.copy(template = it))) },
        detail = { exampleName(state, it) },
    )
    HfpsGroup {
        var text by rememberSaveable(stateSaver = TextFieldValue.Saver) {
            mutableStateOf(TextFieldValue(naming.suffix))
        }
        SheetTextField(
            label = stringResource(R.string.export_name_suffix),
            value = text,
            onChange = {
                text = it.copy(text = it.text.take(MAX_SUFFIX))
                set(options.copy(naming = naming.copy(suffix = text.text)))
            },
            tag = ExportTags.SUFFIX,
            icon = PhosphorRegular.PencilSimple,
        )
    }
}

/** The user's picked preset: once something changed, update it or save a new one; rename it, delete it. */
@Composable
private fun ColumnScope.PresetPage(
    preset: ExportPreset.User,
    modified: Boolean,
    actions: ExportSheetActions,
    onOpen: (ExportPage?) -> Unit,
) {
    HfpsGroup {
        if (modified) {
            HfpsListRow(
                title = stringResource(R.string.export_preset_update),
                subtitle = stringResource(R.string.export_preset_update_note),
                onClick = {
                    actions.onUpdatePreset(preset.uuid)
                    onOpen(null)
                },
                modifier = Modifier.testTag(ExportTags.PRESET_UPDATE),
            )
            HfpsListRow(
                title = stringResource(R.string.export_preset_save_new),
                mark = RowMark.Screen,
                onClick = { onOpen(ExportPage.PRESET_SAVE) },
                modifier = Modifier.testTag(ExportTags.PRESET_SAVE),
            )
        }
        HfpsListRow(
            title = stringResource(R.string.export_preset_rename),
            mark = RowMark.Screen,
            onClick = { onOpen(ExportPage.PRESET_RENAME) },
            modifier = Modifier.testTag(ExportTags.PRESET_RENAME),
        )
    }
    HfpsGroup {
        HfpsListRow(
            title = stringResource(R.string.export_preset_delete),
            tone = RowTone.Danger,
            onClick = { onOpen(ExportPage.PRESET_DELETE) },
            modifier = Modifier.testTag(ExportTags.PRESET_DELETE),
        )
    }
}

/** A preset's name, starting at [initial]; [onConfirm] gets it trimmed. */
@Composable
private fun ColumnScope.PresetName(initial: String, confirm: Int, onCancel: () -> Unit, onConfirm: (String) -> Unit) =
    FieldPage(
        label = stringResource(R.string.export_preset_name),
        initial = initial,
        confirm = confirm,
        keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
        valid = { it.isNotEmpty() },
        onCancel = onCancel,
        onConfirm = onConfirm,
    )

/** One field, starting at [initial] (selected, so typing replaces it), and its buttons. */
@Composable
private fun ColumnScope.FieldPage(
    label: String,
    initial: String,
    confirm: Int,
    keyboard: KeyboardOptions,
    valid: (String) -> Boolean,
    onCancel: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var value by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(initial, TextRange(0, initial.length)))
    }
    val text = value.text.trim()
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    HfpsGroup {
        SheetTextField(
            label = label,
            value = value,
            onChange = { value = it.copy(text = it.text.take(ExportPresetRepository.MAX_NAME)) },
            tag = ExportTags.FIELD,
            modifier = Modifier.focusRequester(focus),
            keyboard = keyboard,
            onDone = { if (valid(text)) onConfirm(text) },
        )
    }
    HfpsSheetActions {
        SecondaryButton(stringResource(R.string.export_cancel), onCancel)
        PrimaryButton(
            stringResource(confirm),
            { onConfirm(text) },
            Modifier.testTag(ExportTags.CONFIRM),
            enabled = valid(text),
        )
    }
}

/** A text field in a group's card: no box, the hairline underneath. */
@Composable
private fun SheetTextField(
    label: String,
    value: TextFieldValue,
    onChange: (TextFieldValue) -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
    keyboard: KeyboardOptions = KeyboardOptions.Default,
    icon: ImageVector? = null,
    onDone: () -> Unit = {},
) {
    val c = RevealTheme.colors
    TextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        label = { Text(label, style = RevealTheme.typography.ui) },
        textStyle = RevealTheme.typography.body.copy(color = c.foreground),
        trailingIcon = icon?.let {
            { Icon(it, contentDescription = null, tint = c.mutedForeground, modifier = Modifier.size(18.dp)) }
        },
        keyboardOptions = keyboard,
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = Color.Transparent,
            unfocusedContainerColor = Color.Transparent,
            focusedIndicatorColor = c.primary,
            unfocusedIndicatorColor = c.input,
            cursorColor = c.primary,
            focusedLabelColor = c.mutedForeground,
            unfocusedLabelColor = c.mutedForeground,
        ),
        modifier = modifier.fillMaxWidth().testTag(tag),
    )
}

private const val MAX_SUFFIX = 40
