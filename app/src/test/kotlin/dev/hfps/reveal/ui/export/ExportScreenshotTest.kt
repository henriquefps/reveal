package dev.hfps.reveal.ui.export

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import dev.hfps.reveal.data.export.Authorship
import dev.hfps.reveal.designsystem.components.slider.RevealSliderTags
import dev.hfps.reveal.designsystem.theme.EditorTheme
import dev.hfps.reveal.designsystem.theme.RevealTheme
import dev.hfps.reveal.feature.export.encode.EncoderSupport
import dev.hfps.reveal.feature.export.engine.ExportFailure
import dev.hfps.reveal.feature.export.model.BuiltInExportPreset
import dev.hfps.reveal.feature.export.model.ExportColour
import dev.hfps.reveal.feature.export.model.ExportDestination
import dev.hfps.reveal.feature.export.model.ExportFormat
import dev.hfps.reveal.feature.export.model.ExportOptions
import dev.hfps.reveal.feature.export.model.ExportPreset
import dev.hfps.reveal.feature.export.model.ExportPresets
import dev.hfps.reveal.feature.export.model.MetadataOptions
import dev.hfps.reveal.feature.export.ui.ExportPage
import dev.hfps.reveal.feature.export.ui.ExportRequest
import dev.hfps.reveal.feature.export.ui.ExportRun
import dev.hfps.reveal.feature.export.ui.ExportSheet
import dev.hfps.reveal.feature.export.ui.ExportSheetActions
import dev.hfps.reveal.feature.export.ui.ExportTags
import dev.hfps.reveal.feature.export.ui.ExportUiState
import dev.hfps.reveal.pipeline.export.ExportSize
import dev.hfps.reveal.pipeline.export.OutputSharpening
import dev.hfps.reveal.pipeline.export.PixelSize
import dev.hfps.reveal.pipeline.export.SharpenAmount
import dev.hfps.reveal.pipeline.export.SharpenMedium
import dev.hfps.reveal.pipeline.recipe.Recipe
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The export sheet's states for the goldens and `ExportSheetPagesTest`. */
internal object ExportSamples {
    /** AV1 at both depths, HEVC tiles at 8 bits only. */
    private val support = EncoderSupport(
        heif = true,
        heicCodec = true,
        hevcMain10 = true,
        heifTiles = true,
        heif10 = false,
        avif8 = true,
        avif10 = true,
    )

    /** No AV1 encoder, HEIF at 8 bits only. */
    val limitedSupport = EncoderSupport(heif = true, heicCodec = true, hevcMain10 = true, heifTiles = true)
    private val prints = ExportPreset.User("u1", "Prints A3", ExportOptions(size = ExportSize.LongEdge(4960)))
    val editor = ExportUiState(
        request = ExportRequest.Current(null, "content://x", "DSC00002.ARW", Recipe()),
        options = ExportOptions(metadata = MetadataOptions(removeLocation = true)),
        support = support,
        authorship = Authorship("Ana Example", "© 2026 Ana Example"),
        fullSize = PixelSize(6024, 4024),
        outputSize = PixelSize(6024, 4024),
        estimateBytes = 9_100_000,
        sampleName = "DSC00002.ARW",
        captureTime = "2026:08:07 14:30:12",
        nextSequence = 7,
        presets = ExportPresets.builtIns + prints + ExportPreset.User(
            "u2",
            "Family album",
            ExportOptions(quality = 70),
        ),
    )

    /** A selection with Instagram 4:5 picked: photos of another shape are said on the first page. */
    val batch = editor.copy(
        request = ExportRequest.Versions(listOf(1, 2, 3, 4, 5)),
        options = BuiltInExportPreset.INSTAGRAM.options,
        outputSize = PixelSize(1080, 721),
        estimateBytes = 410_000,
        activePreset = "builtin:instagram",
    )

    val presetModified = editor.copy(
        options = prints.options.copy(quality = 95),
        outputSize = PixelSize(4960, 3313),
        activePreset = prints.key,
    )

    val running = batch.copy(run = ExportRun("j", 5, done = 2, fraction = 0.47f))
    val partial = batch.copy(
        run = ExportRun(
            "j",
            5,
            done = 5,
            fraction = 1f,
            finished = true,
            failures = listOf(
                "DSC00007.ARW" to ExportFailure.DESTINATION_UNAVAILABLE,
                "DSC00011.ARW" to ExportFailure.SOURCE_MISSING,
            ),
            exported = 3,
            results = (1..3).map { Uri.parse("content://media/external/images/media/$it") },
        ),
    )
}

/**
 * The export sheet over an empty screen under `screenshots/export/`, in pt-BR: `<device>_<page>_<light|dark>.png`. The
 * phone is the owner's S24 Ultra in dp (384 x 832), the tablet a Galaxy Tab S9, where the sheet is a centred dialog.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
abstract class ExportShots(private val device: String, private val dark: Boolean) {
    @get:Rule
    val composeRule = createComposeRule()

    /** [page] opened from its row, with the options changed by [change]. */
    protected fun options(name: String, page: ExportPage, change: ExportOptions.() -> ExportOptions) =
        shoot(name, ExportSamples.editor.copy(options = ExportSamples.editor.options.change()), ExportTags.row(page))

    @OptIn(ExperimentalRoborazziApi::class)
    protected fun shoot(name: String, state: ExportUiState, vararg taps: String, fontScale: Float = 1f) {
        RuntimeEnvironment.setFontScale(fontScale)
        composeRule.setContent {
            val sheet = @Composable {
                Box(Modifier.fillMaxSize().background(RevealTheme.colors.background))
                ExportSheet(state, ExportSheetActions(), onDismiss = {})
            }
            if (dark) EditorTheme(content = sheet) else RevealTheme(darkTheme = false, content = sheet)
        }
        for (tag in taps) {
            composeRule.onNodeWithTag(tag, useUnmergedTree = true).performScrollTo().performClick()
            // A tap on a slider's value waits for a second one.
            composeRule.mainClock.advanceTimeBy(500)
        }
        composeRule.waitForIdle()
        captureScreenRoboImage("src/test/screenshots/export/${device}_${name}_${if (dark) "dark" else "light"}.png")
    }
}

/** Every page and state, on each device and theme. */
abstract class ExportScreenshotBase(device: String, dark: Boolean) : ExportShots(device, dark) {
    @Test fun editor() = shoot("editor", ExportSamples.editor)

    @Test fun batch() = shoot("batch", ExportSamples.batch)

    @Test fun presetModified() = shoot("preset_modified", ExportSamples.presetModified)

    @Test fun format() = options("format", ExportPage.FORMAT) {
        copy(format = ExportFormat.AVIF, colour = ExportColour.DISPLAY_P3, bitDepth = 10)
    }

    @Test fun size() = shoot(
        "size",
        ExportSamples.editor.copy(
            options = ExportOptions(size = ExportSize.Megapixels(12f)),
            outputSize = PixelSize(4239, 2831),
        ),
        ExportTags.row(ExportPage.SIZE),
    )

    @Test fun colour() = options("colour", ExportPage.COLOUR) { copy(colour = ExportColour.DISPLAY_P3) }

    @Test fun sharpening() = options("sharpening", ExportPage.SHARPENING) {
        copy(sharpening = OutputSharpening(SharpenMedium.MATTE, SharpenAmount.HIGH))
    }

    @Test fun metadata() = options("metadata", ExportPage.METADATA) { this }

    @Test fun destination() = options("destination", ExportPage.DESTINATION) {
        copy(destination = ExportDestination.Folder("content://tree", "Client delivery"))
    }

    @Test fun name() = options("name", ExportPage.NAME) { this }

    @Test fun preset() = shoot("preset", ExportSamples.presetModified, ExportTags.PRESET)

    @Test fun presetDelete() =
        shoot("preset_delete", ExportSamples.presetModified, ExportTags.PRESET, ExportTags.PRESET_DELETE)

    @Test fun progress() = shoot("progress", ExportSamples.running)

    @Test fun result() = shoot("result", ExportSamples.partial)
}

private const val PHONE = "pt-rBR-w384dp-h832dp-xhdpi"
private const val TABLET = "pt-rBR-w1495dp-h934dp-mdpi"

@Config(sdk = [35], qualifiers = PHONE)
class ExportPhoneLightScreenshotTest : ExportScreenshotBase("phone", dark = false) {
    /** The original copy with its sidecar, to the gallery: two rows and the problem. */
    @Test fun original() = shoot(
        "original",
        ExportSamples.editor.copy(options = ExportOptions(format = ExportFormat.ORIGINAL), estimateBytes = 24_500_000),
    )

    @Test fun originalFormat() = options("format_original", ExportPage.FORMAT) { copy(format = ExportFormat.ORIGINAL) }

    /** A device without AV1 and with 8-bit HEIF only. */
    @Test fun limitedFormat() = shoot(
        "format_limited",
        ExportSamples.editor.copy(
            options = ExportOptions(format = ExportFormat.HEIF),
            support = ExportSamples.limitedSupport,
        ),
        ExportTags.row(ExportPage.FORMAT),
    )

    /** A preset from another device: a format this one cannot write and a folder that is not here. */
    @Test fun lost() = shoot(
        "lost",
        ExportSamples.editor.copy(lostFormat = ExportFormat.AVIF, lostFolder = "Client delivery", previewOnly = 1),
    )

    @Test fun qualityInput() = shoot(
        "quality_input",
        ExportSamples.editor,
        ExportTags.row(ExportPage.FORMAT),
        ExportTags.QUALITY + RevealSliderTags.VALUE_SUFFIX,
    )

    @Test fun presetName() = shoot(
        "preset_rename",
        ExportSamples.presetModified,
        ExportTags.PRESET,
        ExportTags.PRESET_RENAME,
    )

    @Test fun batchFont200() = shoot("batch_font200", ExportSamples.batch, fontScale = 2f)

    @Test fun metadataFont200() =
        shoot("metadata_font200", ExportSamples.editor, ExportTags.row(ExportPage.METADATA), fontScale = 2f)

    @Test fun resultFont200() = shoot("result_font200", ExportSamples.partial, fontScale = 2f)
}

@Config(sdk = [35], qualifiers = PHONE)
class ExportPhoneDarkScreenshotTest : ExportScreenshotBase("phone", dark = true)

@Config(sdk = [35], qualifiers = TABLET)
class ExportTabletLightScreenshotTest : ExportScreenshotBase("tablet", dark = false)

@Config(sdk = [35], qualifiers = TABLET)
class ExportTabletDarkScreenshotTest : ExportScreenshotBase("tablet", dark = true)

/** The phone on its side: a sheet as tall as the screen, its button always there. */
@Config(sdk = [35], qualifiers = "pt-rBR-w832dp-h384dp-xhdpi")
class ExportLandscapeScreenshotTest : ExportShots("landscape", dark = true) {
    @Test fun batch() = shoot("batch", ExportSamples.batch)

    @Test fun metadata() = options("metadata", ExportPage.METADATA) { this }

    @Test fun result() = shoot("result", ExportSamples.partial)
}
