package dev.hfps.reveal.feature.export.ui

import android.text.format.Formatter
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import dev.hfps.reveal.designsystem.components.slider.NumericInput
import dev.hfps.reveal.designsystem.components.slider.SliderSpec
import dev.hfps.reveal.feature.export.R
import dev.hfps.reveal.feature.export.model.BuiltInExportPreset
import dev.hfps.reveal.feature.export.model.ExportColour
import dev.hfps.reveal.feature.export.model.ExportDestination
import dev.hfps.reveal.feature.export.model.ExportFormat
import dev.hfps.reveal.feature.export.model.ExportNaming
import dev.hfps.reveal.feature.export.model.ExportOptions
import dev.hfps.reveal.feature.export.model.ExportPreset
import dev.hfps.reveal.feature.export.model.MetadataLevel
import dev.hfps.reveal.feature.export.model.MetadataOptions
import dev.hfps.reveal.feature.export.model.NameTemplate
import dev.hfps.reveal.feature.export.model.OriginalCopy
import dev.hfps.reveal.pipeline.export.ExportSize
import dev.hfps.reveal.pipeline.export.SharpenAmount
import dev.hfps.reveal.pipeline.export.SharpenMedium
import kotlin.math.roundToInt

/*
 * What the export sheet says about its options: the value of each row, the numbers behind the sliders, the problems and
 * the button.
 */

/** The name a preset chip shows: the built-in's localised name, or the user's. */
@Composable
fun ExportPreset.label(): String = when (this) {
    is ExportPreset.User -> name

    is ExportPreset.BuiltIn -> stringResource(
        when (kind) {
            BuiltInExportPreset.INSTAGRAM -> R.string.export_preset_instagram
            BuiltInExportPreset.WEB -> R.string.export_preset_web
            BuiltInExportPreset.FULL_QUALITY -> R.string.export_preset_full
        },
    )
}

/** The value the row of this page shows. */
@Composable
internal fun ExportPage.value(state: ExportUiState): String {
    val options = state.options
    return when (this) {
        ExportPage.FORMAT -> formatValue(options)

        ExportPage.SIZE -> sizeValue(state)

        ExportPage.COLOUR -> options.colour.label()

        ExportPage.SHARPENING -> sharpeningValue(options)

        ExportPage.METADATA -> metadataValue(options.metadata)

        ExportPage.DESTINATION -> destinationValue(options.destination)

        // The names of a selection differ: the pattern says more than one of them.
        ExportPage.NAME ->
            exampleName(state, options.naming.template).takeUnless { state.batch }
                ?: stringResource(options.naming.template.label)

        else -> ""
    }
}

@Composable
internal fun ExportFormat.label(): String =
    if (this == ExportFormat.ORIGINAL) stringResource(R.string.export_format_original) else name

/** Whether the format's bit depth is worth a choice or a mention (a JPEG is always 8-bit). */
internal val ExportFormat.showsDepth: Boolean get() = depths.size > 1 || this == ExportFormat.TIFF

internal fun ExportColour.label(): String = when (this) {
    ExportColour.SRGB -> "sRGB"
    ExportColour.DISPLAY_P3 -> "Display P3"
}

@Composable
private fun formatValue(options: ExportOptions): String {
    val format = options.format
    if (!format.rendered) {
        val sidecar = options.originalSidecar && sidecarProblem(options) == null
        return if (sidecar) stringResource(R.string.export_value_sidecar) else format.label()
    }
    val name = if (format.showsDepth) {
        "${format.label()} ${stringResource(R.string.export_depth_bits, options.effectiveDepth)}"
    } else {
        format.label()
    }
    return if (format.hasQuality) stringResource(R.string.export_value_quality, name, options.quality) else name
}

/** The pixels the photo gets, or the choice's own number when the photos differ. */
@Composable
private fun sizeValue(state: ExportUiState): String {
    val choice = state.options.size.choice()
    val name = stringResource(choice.label)
    val pixels = state.outputSize?.takeUnless { state.batch }?.let {
        stringResource(R.string.export_value_pixels, it.width, it.height)
    }
    val number = sizeNumber(state) {}?.text.orEmpty()
    return when (choice) {
        SizeChoice.FULL -> pixels?.let { stringResource(R.string.export_value_full, it) } ?: name
        SizeChoice.WEB -> pixels ?: name
        SizeChoice.INSTAGRAM -> name
        SizeChoice.LONG_EDGE -> pixels ?: stringResource(R.string.export_value_long_edge, number)
        SizeChoice.MEGAPIXELS, SizeChoice.PERCENT -> listOfNotNull(number, pixels).joinToString()
    }
}

@Composable
private fun sharpeningValue(options: ExportOptions): String {
    val sharpening = options.sharpening ?: return stringResource(R.string.export_sharpening_off)
    return "${stringResource(sharpening.medium.label)}, ${stringResource(sharpening.amount.label).lowercase()}"
}

/** What goes into the file: "All, without location", "Copyright and date". */
@Composable
private fun metadataValue(metadata: MetadataOptions): String = when {
    metadata.level == MetadataLevel.ALL -> listOfNotNull(
        stringResource(metadata.level.label),
        stringResource(R.string.export_value_no_location).takeIf { metadata.removeLocation },
        stringResource(R.string.export_value_no_time).takeUnless { metadata.keepCaptureTime },
    ).joinToString()

    !metadata.keepCaptureTime -> stringResource(metadata.level.label)

    metadata.level == MetadataLevel.COPYRIGHT -> stringResource(R.string.export_value_copyright_time)

    else -> stringResource(R.string.export_value_only_time)
}

@Composable
private fun destinationValue(destination: ExportDestination): String = when (destination) {
    ExportDestination.Pictures -> stringResource(R.string.export_destination_pictures)
    ExportDestination.Share -> stringResource(R.string.export_destination_share)
    is ExportDestination.Folder -> destination.name.ifBlank { stringResource(R.string.export_destination_folder) }
}

/**
 * What [template] and the suffix make of the photo, or of the first one of a selection ("E.g. …"); null while its name
 * or its capture time is not known.
 */
@Composable
internal fun exampleName(state: ExportUiState, template: NameTemplate): String? {
    val photo = state.sampleName?.takeUnless { template == NameTemplate.DATE && state.fullSize == null } ?: return null
    val options = state.options
    val naming = options.naming.copy(template = template)
    val name = ExportNaming.fileName(photo, state.captureTime, state.nextSequence, naming, options.format)
    return if (state.batch) stringResource(R.string.export_name_example, name) else name
}

internal val NameTemplate.label: Int
    get() = when (this) {
        NameTemplate.ORIGINAL -> R.string.export_name_original
        NameTemplate.DATE -> R.string.export_name_date
        NameTemplate.SEQUENCE -> R.string.export_name_sequence
    }

/** What [level] writes into the file with these switches (`ExifWriter`). */
@Composable
internal fun metadataNote(level: MetadataLevel, metadata: MetadataOptions): String {
    val time = metadata.keepCaptureTime
    if (level == MetadataLevel.NONE) {
        return stringResource(if (time) R.string.export_metadata_none_time_note else R.string.export_metadata_none_note)
    }
    val all = level == MetadataLevel.ALL
    return listOfNotNull(
        stringResource(if (all) R.string.export_metadata_all_note else R.string.export_metadata_copyright_note),
        stringResource(R.string.export_metadata_location_note).takeIf { all && !metadata.removeLocation },
        stringResource(R.string.export_metadata_time_note).takeIf { time },
    ).joinToString()
}

@Composable
internal fun startLabel(state: ExportUiState): String {
    val count = state.request?.count ?: 1
    val export = if (count > 1) {
        pluralStringResource(R.plurals.export_start_photos, count, count)
    } else {
        stringResource(R.string.export_start)
    }
    val bytes = state.estimateBytes ?: return export
    val size = Formatter.formatShortFileSize(LocalContext.current, bytes).replace(' ', NBSP)
    return stringResource(if (count > 1) R.string.export_estimate_each else R.string.export_estimate, export, size)
}

/** What the 4:5 box does to a photo of another shape, and what to do about it. */
@Composable
internal fun sizeNote(state: ExportUiState): String? {
    val box = state.options.size as? ExportSize.FitBox
    val full = state.fullSize
    if (!state.options.format.rendered || box == null || full == null) return null
    return if (box.fitsExactly(full.width, full.height)) {
        null
    } else {
        stringResource(
            if (state.batch) R.string.export_size_instagram_fit_batch else R.string.export_size_instagram_fit,
        )
    }
}

/** The original's XMP sidecar cannot go to the gallery. */
@Composable
internal fun sidecarProblem(options: ExportOptions): String? =
    if (!options.format.rendered && options.originalSidecar && !OriginalCopy.sidecarFits(options.destination)) {
        stringResource(R.string.export_original_sidecar_gallery)
    } else {
        null
    }

internal val ExportUiState.batch: Boolean get() = (request?.count ?: 1) > 1

/** The six sizes of the sheet. */
enum class SizeChoice(internal val label: Int) {
    FULL(R.string.export_size_full),
    WEB(R.string.export_size_web),
    INSTAGRAM(R.string.export_size_instagram),
    LONG_EDGE(R.string.export_size_long_edge),
    MEGAPIXELS(R.string.export_size_megapixels),
    PERCENT(R.string.export_size_percent),
}

internal fun ExportSize.choice(): SizeChoice = when (this) {
    ExportSize.Original -> SizeChoice.FULL
    ExportSize.WEB -> SizeChoice.WEB
    ExportSize.INSTAGRAM_PORTRAIT -> SizeChoice.INSTAGRAM
    is ExportSize.LongEdge -> SizeChoice.LONG_EDGE
    is ExportSize.Megapixels -> SizeChoice.MEGAPIXELS
    is ExportSize.Percent -> SizeChoice.PERCENT
    is ExportSize.FitBox -> SizeChoice.INSTAGRAM
}

/** The size [choice] starts with, within the photo's own. */
internal fun ExportUiState.sizeOf(choice: SizeChoice): ExportSize = when (choice) {
    SizeChoice.FULL -> ExportSize.Original
    SizeChoice.WEB -> ExportSize.WEB
    SizeChoice.INSTAGRAM -> ExportSize.INSTAGRAM_PORTRAIT
    SizeChoice.LONG_EDGE -> ExportSize.LongEdge(minOf(DEFAULT_LONG_EDGE, longest))
    SizeChoice.MEGAPIXELS -> ExportSize.Megapixels(minOf(DEFAULT_MP, fullMegapixels))
    SizeChoice.PERCENT -> ExportSize.Percent(DEFAULT_PERCENT)
}

private val ExportUiState.longest: Int
    get() = fullSize?.let { maxOf(it.width, it.height) } ?: DEFAULT_LONG_EDGE_MAX

private val ExportUiState.fullMegapixels: Float
    get() = fullSize?.let { (it.pixels / MEGA).toFloat() } ?: DEFAULT_MP_MAX

/** An option that is a number: its slider and its numeric input show and set the same. */
internal class NumberOption(
    val label: String,
    val value: Float,
    val spec: SliderSpec,
    val format: (Float) -> String,
    val onReset: () -> Unit,
    val onValue: (Float) -> Unit,
) {
    val text: String get() = format(value)
}

@Composable
internal fun qualityNumber(options: ExportOptions, set: (ExportOptions) -> Unit) = NumberOption(
    label = stringResource(R.string.export_quality),
    value = options.quality.toFloat(),
    spec = QUALITY_SPEC,
    format = { it.roundToInt().toString() },
    onReset = { set(options.copy(quality = ExportOptions.DEFAULT_QUALITY)) },
    onValue = { set(options.copy(quality = it.roundToInt().coerceIn(1, ExportOptions.MAX_QUALITY))) },
)

/** The number of a long edge, megapixels or percentage size; null for the other sizes. */
@Composable
internal fun sizeNumber(state: ExportUiState, set: (ExportOptions) -> Unit): NumberOption? {
    val size = state.options.size
    val choice = size.choice()
    val px = stringResource(R.string.export_unit_px)
    val mp = stringResource(R.string.export_unit_mp)
    val locale = LocalConfiguration.current.locales[0]

    fun number(value: Float, spec: SliderSpec, label: String, format: (Float) -> String, of: (Float) -> ExportSize) =
        NumberOption(
            label = label,
            value = value,
            spec = spec,
            format = format,
            onReset = { set(state.options.copy(size = state.sizeOf(choice))) },
            onValue = { set(state.options.copy(size = of(it))) },
        )
    val label = stringResource(choice.label)
    return when {
        size is ExportSize.LongEdge && choice == SizeChoice.LONG_EDGE -> {
            val longest = state.longest.toFloat()
            val default = DEFAULT_LONG_EDGE.toFloat().coerceAtMost(longest)
            val max = longest.coerceAtLeast(MIN_LONG_EDGE + 1)
            val spec = SliderSpec(MIN_LONG_EDGE, max, default, LONG_EDGE_STEP, 1f, false)
            number(size.pixels.toFloat(), spec, label, { "${it.roundToInt()}$NBSP$px" }) {
                ExportSize.LongEdge(it.roundToInt().coerceAtLeast(1))
            }
        }

        size is ExportSize.Megapixels -> {
            val max = state.fullMegapixels.coerceAtLeast(MIN_MP + 1f)
            val spec = SliderSpec(MIN_MP, max, minOf(DEFAULT_MP, state.fullMegapixels), MP_STEP, MP_STEP, false)
            number(size.megapixels, spec, label, { "${NumericInput.format(it, 1, locale)}$NBSP$mp" }) {
                ExportSize.Megapixels(it.coerceAtLeast(MIN_MP))
            }
        }

        size is ExportSize.Percent -> {
            val spec = SliderSpec(MIN_PERCENT, FULL_PERCENT, DEFAULT_PERCENT.toFloat(), 1f, 1f, false)
            number(size.percent.toFloat(), spec, label, { "${it.roundToInt()}$NBSP%" }) {
                ExportSize.Percent(it.roundToInt().coerceIn(1, FULL_PERCENT.toInt()))
            }
        }

        else -> null
    }
}

internal val SharpenMedium.label: Int
    get() = when (this) {
        SharpenMedium.SCREEN -> R.string.export_sharpening_screen
        SharpenMedium.MATTE -> R.string.export_sharpening_matte
        SharpenMedium.GLOSSY -> R.string.export_sharpening_glossy
    }

internal val SharpenAmount.label: Int
    get() = when (this) {
        SharpenAmount.LOW -> R.string.export_sharpening_low
        SharpenAmount.STANDARD -> R.string.export_sharpening_standard
        SharpenAmount.HIGH -> R.string.export_sharpening_high
    }

internal val MetadataLevel.label: Int
    get() = when (this) {
        MetadataLevel.ALL -> R.string.export_metadata_all
        MetadataLevel.COPYRIGHT -> R.string.export_metadata_copyright
        MetadataLevel.NONE -> R.string.export_metadata_none
    }

private val QUALITY_SPEC = SliderSpec(
    min = 1f,
    max = 100f,
    neutral = ExportOptions.DEFAULT_QUALITY.toFloat(),
    step = 1f,
    fineStep = 1f,
    bipolar = false,
)
private const val FULL_PERCENT = 100f
private const val MEGA = 1_000_000.0
private const val DEFAULT_LONG_EDGE = 3000
private const val DEFAULT_LONG_EDGE_MAX = 8000
private const val DEFAULT_MP_MAX = 24f
private const val DEFAULT_MP = 12f
private const val DEFAULT_PERCENT = 50
private const val MIN_LONG_EDGE = 256f
private const val LONG_EDGE_STEP = 8f
private const val MIN_MP = 0.5f
private const val MP_STEP = 0.5f
private const val MIN_PERCENT = 5f

/** Keeps a number and its unit on one line. */
private const val NBSP = '\u00A0'
