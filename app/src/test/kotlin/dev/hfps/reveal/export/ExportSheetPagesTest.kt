package dev.hfps.reveal.export

import androidx.activity.ComponentDialog
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import dev.hfps.reveal.designsystem.components.slider.RevealSliderTags
import dev.hfps.reveal.designsystem.theme.RevealTheme
import dev.hfps.reveal.feature.export.model.ExportColour
import dev.hfps.reveal.feature.export.model.ExportDestination
import dev.hfps.reveal.feature.export.model.ExportFormat
import dev.hfps.reveal.feature.export.model.ExportOptions
import dev.hfps.reveal.feature.export.model.MetadataLevel
import dev.hfps.reveal.feature.export.model.MetadataOptions
import dev.hfps.reveal.feature.export.model.NameTemplate
import dev.hfps.reveal.feature.export.model.NamingOptions
import dev.hfps.reveal.feature.export.ui.ExportPage
import dev.hfps.reveal.feature.export.ui.ExportSheet
import dev.hfps.reveal.feature.export.ui.ExportSheetActions
import dev.hfps.reveal.feature.export.ui.ExportTags
import dev.hfps.reveal.feature.export.ui.ExportUiState
import dev.hfps.reveal.feature.export.ui.SizeChoice
import dev.hfps.reveal.pipeline.export.ExportSize
import dev.hfps.reveal.pipeline.export.OutputSharpening
import dev.hfps.reveal.pipeline.export.SharpenAmount
import dev.hfps.reveal.pipeline.export.SharpenMedium
import dev.hfps.reveal.ui.export.ExportSamples
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog

/** The export sheet's pages (ADR 0028 D): rows with values, every option reachable, back inside the sheet. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "en-w384dp-h832dp")
class ExportSheetPagesTest {
    @get:Rule
    val compose = createComposeRule()

    private var state by mutableStateOf(ExportSamples.editor.copy(options = ExportOptions()))
    private var dismissed = false
    private var authorSettings = false
    private val folder = ExportDestination.Folder("content://tree", "Client delivery")

    private fun show(start: ExportUiState = state) {
        state = start
        val actions = ExportSheetActions(
            onOptions = { state = state.copy(options = it) },
            onFormat = { state = state.copy(options = state.options.copy(format = it)) },
            onDestination = { state = state.copy(options = state.options.copy(destination = it)) },
            onRememberedFolder = { folder },
            onAuthorSettings = { authorSettings = true },
            onDeletePreset = { uuid -> state = state.copy(presets = state.presets.filter { it.key != uuid }) },
        )
        compose.setContent {
            RevealTheme(darkTheme = false) { ExportSheet(state, actions, onDismiss = { dismissed = true }) }
        }
    }

    private fun tap(tag: String) = compose.onNodeWithTag(tag).performScrollTo().performClick()

    private fun systemBack() {
        compose.runOnUiThread {
            (ShadowDialog.getLatestDialog() as ComponentDialog).onBackPressedDispatcher.onBackPressed()
        }
        compose.waitForIdle()
    }

    private fun row(page: ExportPage) = compose.onNodeWithTag(ExportTags.row(page))

    private fun SemanticsNodeInteraction.says(text: String) = assertThat(
        fetchSemanticsNode().config[SemanticsProperties.Text].map { it.text },
    ).contains(text)

    @Test
    fun aRowShowsItsNewValueAfterTheSystemsBackAndASecondBackCloses() {
        show()
        row(ExportPage.COLOUR).says("sRGB")
        tap(ExportTags.row(ExportPage.COLOUR))
        tap(ExportTags.COLOUR_P3)
        systemBack()
        assertThat(dismissed).isFalse()
        row(ExportPage.COLOUR).says("Display P3")
        systemBack()
        assertThat(dismissed).isTrue()
    }

    @Test
    fun everyOptionIsReachable() {
        show()
        val seen = mutableListOf<ExportOptions>()

        fun page(page: ExportPage, vararg tags: String) {
            tap(ExportTags.row(page))
            for (tag in tags) {
                tap(tag)
                seen += state.options
            }
            compose.onNodeWithContentDescription("Back").performClick()
        }
        page(ExportPage.SIZE, *SizeChoice.entries.map { ExportTags.size(it) }.toTypedArray())
        assertThat(seen.map { it.size }).containsExactly(
            ExportSize.Original,
            ExportSize.WEB,
            ExportSize.INSTAGRAM_PORTRAIT,
            ExportSize.LongEdge(3000),
            ExportSize.Megapixels(12f),
            ExportSize.Percent(50),
        ).inOrder()
        page(ExportPage.COLOUR, ExportTags.COLOUR_P3)
        page(
            ExportPage.SHARPENING,
            *SharpenMedium.entries.map { ExportTags.sharpen(it) }.toTypedArray(),
            *SharpenAmount.entries.map { ExportTags.sharpenAmount(it) }.toTypedArray(),
        )
        assertThat(state.options.sharpening).isEqualTo(OutputSharpening(SharpenMedium.GLOSSY, SharpenAmount.HIGH))
        page(ExportPage.METADATA, ExportTags.REMOVE_LOCATION, ExportTags.CAPTURE_TIME)
        assertThat(state.options.metadata).isEqualTo(MetadataOptions(removeLocation = true, keepCaptureTime = false))
        page(ExportPage.METADATA, *MetadataLevel.entries.map { ExportTags.metadata(it) }.toTypedArray())
        assertThat(state.options.metadata.level).isEqualTo(MetadataLevel.NONE)
        page(ExportPage.DESTINATION, ExportTags.DEST_SHARE, ExportTags.DEST_FOLDER)
        assertThat(state.options.destination).isEqualTo(folder)
        page(ExportPage.NAME, ExportTags.name(NameTemplate.DATE), ExportTags.name(NameTemplate.SEQUENCE))
        tap(ExportTags.row(ExportPage.NAME))
        compose.onNodeWithTag(ExportTags.SUFFIX).performTextReplacement("-print")
        compose.onNodeWithContentDescription("Back").performClick()
        assertThat(state.options.naming).isEqualTo(NamingOptions(NameTemplate.SEQUENCE, "-print"))
        row(ExportPage.NAME).says("DSC00002-0007-print.jpg")

        seen.clear()
        page(ExportPage.FORMAT, *ExportFormat.entries.map { ExportTags.format(it) }.toTypedArray())
        assertThat(seen.map { it.format }).containsExactlyElementsIn(ExportFormat.entries).inOrder()
        page(ExportPage.FORMAT, ExportTags.ORIGINAL_SIDECAR)
        assertThat(state.options.originalSidecar).isFalse()
        page(ExportPage.FORMAT, ExportTags.format(ExportFormat.PNG), ExportTags.depth(8), ExportTags.depth(16))
        assertThat(state.options.bitDepth).isEqualTo(16)
        assertThat(state.options.colour).isEqualTo(ExportColour.DISPLAY_P3)
    }

    /** Typing the quality is a page of the same sheet: no second one opens. */
    @Test
    fun aTypedQualityStaysInTheSheet() {
        show()
        tap(ExportTags.row(ExportPage.FORMAT))
        val sheet = ShadowDialog.getLatestDialog()
        compose.onNodeWithTag(ExportTags.QUALITY + RevealSliderTags.VALUE_SUFFIX, useUnmergedTree = true).performClick()
        compose.mainClock.advanceTimeBy(DOUBLE_TAP_MS)
        compose.onNodeWithTag(ExportTags.FIELD).performTextReplacement("71")
        compose.onNodeWithTag(ExportTags.CONFIRM).performClick()
        assertThat(ShadowDialog.getLatestDialog()).isSameInstanceAs(sheet)
        compose.onNodeWithContentDescription("Back").performClick()
        row(ExportPage.FORMAT).says("JPEG, quality 71")
    }

    @Test
    fun deletingAPresetAsksInTheSheet() {
        show(ExportSamples.presetModified)
        tap(ExportTags.PRESET)
        tap(ExportTags.PRESET_DELETE)
        assertThat(state.active).isNotNull()
        compose.onNodeWithTag(ExportTags.CONFIRM).performClick()
        assertThat(state.active).isNull()
        row(ExportPage.FORMAT).assertIsDisplayed()
    }

    @Test
    fun metadataShowsTheAuthorAndLeadsToSettings() {
        show()
        tap(ExportTags.row(ExportPage.METADATA))
        compose.onNodeWithText("Ana Example").performScrollTo().assertIsDisplayed()
        tap(ExportTags.AUTHOR)
        assertThat(authorSettings).isTrue()
    }

    @Test
    fun aFailedPhotoSaysWhichAndWhy() {
        show(ExportSamples.partial)
        compose.onNode(hasText("DSC00011.ARW") and hasText("The original can no longer be read", substring = true))
            .assertIsDisplayed()
        compose.onNodeWithText("3 of 5 photos exported").assertIsDisplayed()
        compose.onNodeWithTag(ExportTags.DONE).assertIsDisplayed()
    }

    /** What each metadata choice says it writes follows the switches. */
    @Test
    fun metadataNotesFollowTheSwitches() {
        show()
        tap(ExportTags.row(ExportPage.METADATA))
        val all = compose.onNodeWithTag(ExportTags.metadata(MetadataLevel.ALL))
        val none = compose.onNodeWithTag(ExportTags.metadata(MetadataLevel.NONE))
        all.says("Camera, exposure, lens, author, copyright, rating, location, capture date")
        none.says("Only the colour profile and the capture date")
        tap(ExportTags.REMOVE_LOCATION)
        tap(ExportTags.CAPTURE_TIME)
        all.says("Camera, exposure, lens, author, copyright, rating")
        none.says("Only the colour profile")
    }

    /** An original file never promises an XMP the gallery cannot take. */
    @Test
    fun anOriginalToTheGalleryGoesWithoutItsXmp() {
        show(ExportSamples.editor.copy(options = ExportOptions(format = ExportFormat.ORIGINAL)))
        row(ExportPage.FORMAT).says("Original file")
        compose.onNodeWithText("The XMP does not go along", substring = true).assertIsDisplayed()
        tap(ExportTags.row(ExportPage.DESTINATION))
        tap(ExportTags.DEST_SHARE)
        systemBack()
        row(ExportPage.FORMAT).says("Original file, with XMP")
    }

    @Test
    fun whatTheDeviceCannotWriteIsNotOffered() {
        show(state.copy(options = ExportOptions(format = ExportFormat.HEIF), support = ExportSamples.limitedSupport))
        tap(ExportTags.row(ExportPage.FORMAT))
        compose.onNodeWithTag(ExportTags.format(ExportFormat.HEIF)).assertExists()
        compose.onNodeWithTag(ExportTags.format(ExportFormat.AVIF)).assertDoesNotExist()
        compose.onNodeWithTag(ExportTags.depth(8)).assertExists()
        compose.onNodeWithTag(ExportTags.depth(10)).assertDoesNotExist()
    }

    /** Sync removes the preset whose delete page is open: the question never passes to the next preset picked. */
    @Test
    fun aPresetsPageGoesWithItsPreset() {
        show(ExportSamples.presetModified)
        tap(ExportTags.PRESET)
        tap(ExportTags.PRESET_DELETE)
        state = state.copy(presets = state.presets.filter { it.key != "u1" }, activePreset = "u2")
        compose.waitForIdle()
        compose.onNodeWithTag(ExportTags.CONFIRM).assertDoesNotExist()
        row(ExportPage.FORMAT).assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "pt-rBR-w384dp-h832dp")
    fun theFirstPageIsWholeOnThePhone() {
        show(ExportSamples.batch)
        val scroll = compose.onNodeWithTag(ExportTags.PRESETS).fetchSemanticsNode().parent!!
            .config[SemanticsProperties.VerticalScrollAxisRange]
        assertWithMessage("scroll left on the first page").that(scroll.maxValue()).isEqualTo(0f)
        compose.onNodeWithTag(ExportTags.START).assertIsDisplayed()
        compose.onNodeWithText("Exportar 5 fotos", substring = true).assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "pt-rBR-w832dp-h384dp")
    fun theButtonStaysVisibleOnAPhoneOnItsSide() {
        show(ExportSamples.batch)
        compose.onNodeWithTag(ExportTags.START).assertIsDisplayed()
        tap(ExportTags.row(ExportPage.FORMAT))
        compose.onNodeWithTag(ExportTags.START).assertIsDisplayed()
        assertThat(compose.onAllNodesWithTag(ExportTags.SHEET).fetchSemanticsNodes()).hasSize(1)
    }

    private companion object {
        /** A tap on a slider's value waits this long for a second one (a double-tap resets). */
        const val DOUBLE_TAP_MS = 500L
    }
}
