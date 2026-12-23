package dev.hfps.reveal.ui.library

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import dev.hfps.reveal.data.edit.VersionInfo
import dev.hfps.reveal.data.model.CullingFilter
import dev.hfps.reveal.data.model.PhotoFilters
import dev.hfps.reveal.data.model.PhotoQuery
import dev.hfps.reveal.data.model.SyncFilter
import dev.hfps.reveal.designsystem.components.HfpsBottomSheet
import dev.hfps.reveal.designsystem.components.WaitForSheets
import dev.hfps.reveal.designsystem.components.slider.NumericInputTags
import dev.hfps.reveal.designsystem.components.slider.RevealSliderTags
import dev.hfps.reveal.designsystem.theme.RevealTheme
import dev.hfps.reveal.feature.library.ConflictSheet
import dev.hfps.reveal.feature.library.ConflictTags
import dev.hfps.reveal.feature.library.GalleryAccessSheet
import dev.hfps.reveal.feature.library.GalleryAccessTags
import dev.hfps.reveal.feature.library.GalleryOffer
import dev.hfps.reveal.feature.library.HandoffServerSheet
import dev.hfps.reveal.feature.library.HandoffServerTags
import dev.hfps.reveal.feature.library.LibraryActions
import dev.hfps.reveal.feature.library.LibraryContent
import dev.hfps.reveal.feature.library.LibraryTags
import dev.hfps.reveal.feature.library.presets.ApplyPresetSheet
import dev.hfps.reveal.feature.library.viewer.VersionsActions
import dev.hfps.reveal.feature.library.viewer.VersionsSheet
import dev.hfps.reveal.feature.library.viewer.VersionsTags
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** What the library's sheets do when one uses them (ADR 0028 B). */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = PHONE)
class LibrarySheetsTest {
    @get:Rule
    val compose = createComposeRule()

    private var state by mutableStateOf(LibrarySamples.grid(paired = true))

    private fun library() = show {
        LibraryContent(
            state,
            LibraryActions(
                onFilters = { state = state.copy(query = state.query.copy(filters = it)) },
                onFiltersOpen = { state = state.copy(filtersOpen = it) },
                onDateRangeOpen = { state = state.copy(dateRangeOpen = it) },
            ),
            LibrarySamples.thumbnails,
        )
    }

    private fun show(content: @Composable () -> Unit) {
        compose.setContent { RevealTheme(darkTheme = true, content = content) }
        compose.waitForIdle()
    }

    private fun click(tag: String) {
        compose.onNodeWithTag(tag).performClick()
        compose.waitForIdle()
    }

    private fun shown(tag: String) = compose.onNodeWithTag(tag).assertExists()

    private fun gone(tag: String) = compose.onNodeWithTag(tag).assertDoesNotExist()

    @Test
    fun filtersListWhatHoldsPhotosAndKeepAnActiveChoiceThatEmpties() {
        val picked = LibraryTags.filterChoice("c:PICKED")
        val counts = checkNotNull(state.counts)
        state = state.copy(counts = counts.copy(rejected = 0, jpeg = 0))
        library()
        click(LibraryTags.FILTERS)
        gone(LibraryTags.filterChoice("c:REJECTED"))
        gone(LibraryTags.filterChoice("t:JPEG"))
        compose.onNodeWithTag(picked).performScrollTo().performClick()
        // Applied at once, with the sheet still open.
        assertThat(state.filters).isEqualTo(PhotoFilters(culling = setOf(CullingFilter.PICKED)))
        // The last picked photo loses its flag meanwhile.
        state = state.copy(counts = counts.copy(picked = 0))
        compose.waitForIdle()
        compose.onNodeWithTag(picked).performScrollTo().performClick()
        compose.waitForIdle()
        assertThat(state.filters.isEmpty).isTrue()
        gone(picked)
        Espresso.pressBack()
        compose.waitForIdle()
        gone(LibraryTags.FILTER_SHEET)
    }

    @Test
    fun theDateRangeTakesThePlaceOfTheFiltersAndGivesItBack() {
        library()
        click(LibraryTags.FILTERS)
        compose.onNodeWithTag(LibraryTags.filterChoice("d:custom")).performScrollTo().performClick()
        compose.waitForIdle()
        shown(LibraryTags.DATE_RANGE_SHEET)
        gone(LibraryTags.FILTER_SHEET)
        Espresso.pressBack()
        compose.waitForIdle()
        gone(LibraryTags.DATE_RANGE_SHEET)
        shown(LibraryTags.FILTER_SHEET)
    }

    @Test
    fun anActiveSyncChoiceWithoutPhotosCanBeTurnedOff() {
        state =
            LibrarySamples.grid(PhotoQuery(filters = PhotoFilters(sync = setOf(SyncFilter.IN_TRASH))), paired = true)
        library()
        click(LibraryTags.FILTERS)
        compose.onNodeWithTag(LibraryTags.filterChoice("s:IN_TRASH")).performScrollTo().performClick()
        assertThat(state.filters.isEmpty).isTrue()
    }

    /** With several photos the place of Copy stays, muted, and TalkBack says why. */
    @Test
    fun copyIsThereButDisabledWithSeveralPhotos() {
        state = LibrarySamples.grid(selected = setOf(2L))
        library()
        compose.onNodeWithTag(LibraryTags.COPY_EDITS).assertIsEnabled()
        state = LibrarySamples.grid(selected = setOf(2L, 3L))
        compose.waitForIdle()
        compose.onNodeWithTag(LibraryTags.COPY_EDITS).assertIsNotEnabled().assert(
            SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Copia de uma foto só"),
        )
    }

    @Test
    fun nothingIsDeletedInAConflictUntilOneIsPickedAndTheRedButtonTapped() {
        val kept = mutableListOf<Boolean>()
        show { ConflictSheet(SheetSamples.conflict, { null }, onKeep = { kept += it }, onDismiss = {}) }
        compose.onNodeWithTag(ConflictTags.CONFIRM).assertIsNotEnabled()
        click(ConflictTags.KEEP_MAIN)
        click(ConflictTags.KEEP_COPY)
        assertThat(kept).isEmpty()
        click(ConflictTags.CONFIRM)
        assertThat(kept).containsExactly(true)
    }

    @Test
    fun deletingAndRenamingACopyAskInTheSheetsPlace() {
        val deleted = mutableListOf<VersionInfo>()
        val renamed = mutableListOf<String>()
        val copy = LibrarySamples.versions.versions[1]
        show {
            VersionsSheet(
                LibrarySamples.versions,
                VersionsActions(onDelete = { deleted += it }, onRename = { _, name -> renamed += name }),
            )
        }
        click(VersionsTags.menu(copy.id))
        click(VersionsTags.delete(copy.id))
        gone(VersionsTags.SHEET)
        assertThat(deleted).isEmpty()
        Espresso.pressBack()
        compose.waitForIdle()
        shown(VersionsTags.SHEET)
        click(VersionsTags.menu(copy.id))
        click(VersionsTags.rename(copy.id))
        gone(VersionsTags.SHEET)
        compose.onNodeWithTag(VersionsTags.NAME).performTextReplacement(" Preto e branco ")
        click(VersionsTags.NAME + "-confirm")
        assertThat(renamed).containsExactly("Preto e branco")
        click(VersionsTags.menu(copy.id))
        click(VersionsTags.delete(copy.id))
        click(VersionsTags.DELETE_CONFIRM)
        assertThat(deleted).containsExactly(copy)
    }

    @Test
    fun aTypedStrengthComesBackToTheChosenPreset() {
        val applied = mutableListOf<Pair<String, Float>>()
        val preset = SheetSamples.presets.groups[1].presets[0].uuid
        show { ApplyPresetSheet(SheetSamples.presets, 4, { uuid, by -> applied += uuid to by }, onDismiss = {}) }
        compose.onNodeWithTag(LibraryTags.PRESET_APPLY_CONFIRM).assertIsNotEnabled()
        compose.onNodeWithTag(LibraryTags.preset(preset)).performScrollTo().performClick()
        compose.onNodeWithTag(LibraryTags.PRESET_STRENGTH + RevealSliderTags.VALUE_SUFFIX, useUnmergedTree = true)
            .performClick()
        // A tap counts once no second one can follow (that would reset the slider).
        compose.mainClock.advanceTimeBy(500)
        compose.waitForIdle()
        gone(LibraryTags.PRESET_APPLY_CONFIRM)
        compose.onNodeWithTag(NumericInputTags.FIELD).performTextReplacement("150")
        click(NumericInputTags.DONE)
        compose.onNodeWithTag(LibraryTags.preset(preset)).assertIsSelected()
        click(LibraryTags.PRESET_APPLY_CONFIRM)
        assertThat(applied).containsExactly(preset to 1.5f)
    }

    /** The name typed for one copy must not wait for the next one, also when the device is turned in between. */
    @Test
    fun aNameTypedForOneCopyIsNotOfferedForAnother() {
        val (first, second) = LibrarySamples.versions.versions.filter { it.isCopy }
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            RevealTheme(darkTheme = true) { VersionsSheet(LibrarySamples.versions, VersionsActions()) }
        }
        fun rename(copy: VersionInfo) {
            click(VersionsTags.menu(copy.id))
            click(VersionsTags.rename(copy.id))
        }
        rename(first)
        compose.onNodeWithTag(VersionsTags.NAME).performTextReplacement("Typed for the first")
        restoration.emulateSavedInstanceStateRestore()
        rename(second)
        compose.onNodeWithTag(VersionsTags.NAME).assertTextContains(checkNotNull(second.name))
    }

    /** A hand-off from Hoard may bring a notice and an offer while a sheet is open: one after the other. */
    @OptIn(ExperimentalMaterial3Api::class)
    @Test
    fun whatNobodyAskedForWaitsUntilNoSheetIsOpen() {
        var own by mutableStateOf(true)
        var notice by mutableStateOf(true)
        show {
            if (own) HfpsBottomSheet({ own = false }) { Text("own", Modifier.testTag("own")) }
            if (notice) WaitForSheets { HandoffServerSheet(null, 2, onPair = {}, onDismiss = { notice = false }) }
            WaitForSheets { GalleryAccessSheet(GalleryOffer.HOARD, false, {}, {}) }
        }
        shown("own")
        gone(HandoffServerTags.OK)
        gone(GalleryAccessTags.ALLOW)
        own = false
        compose.waitForIdle()
        shown(HandoffServerTags.OK)
        gone(GalleryAccessTags.ALLOW)
        click(HandoffServerTags.OK)
        gone(HandoffServerTags.OK)
        shown(GalleryAccessTags.ALLOW)
    }
}
