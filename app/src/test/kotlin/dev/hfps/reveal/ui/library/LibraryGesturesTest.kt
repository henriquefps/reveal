package dev.hfps.reveal.ui.library

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.WindowInsets
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.WindowInsetsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import dev.hfps.reveal.data.model.CullingFilter
import dev.hfps.reveal.data.model.PhotoFilters
import dev.hfps.reveal.data.model.PhotoQuery
import dev.hfps.reveal.designsystem.components.SelectionTags
import dev.hfps.reveal.designsystem.theme.RevealTheme
import dev.hfps.reveal.feature.library.GridEntry
import dev.hfps.reveal.feature.library.LibraryActions
import dev.hfps.reveal.feature.library.LibraryContent
import dev.hfps.reveal.feature.library.LibraryTab
import dev.hfps.reveal.feature.library.LibraryTags
import dev.hfps.reveal.feature.library.LibraryUiState
import dev.hfps.reveal.feature.library.SyncBadge
import dev.hfps.reveal.feature.library.buildGrid
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Selecting by drag, the hiding navigation and what stays in place, over the real library grid (ADR 0028 A). */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = "w390dp-h844dp-port-xhdpi")
class LibraryGesturesTest {
    @get:Rule
    val compose = createComposeRule()

    private var state by mutableStateOf(LibrarySamples.dated().let { it.copy(entriesQuery = it.query) })
    private var opened: Long? = null
    private var syncOpened = 0

    /** Every photo's version, in grid order. */
    private val order = state.versionIds

    private fun start() {
        // A real device's gesture bar: what is under it moves with the bars at the bottom.
        val insets = WindowInsetsCompat.Builder()
            .setInsets(WindowInsetsCompat.Type.systemBars(), Insets.of(0, 0, 0, GESTURE_BAR_PX)).build()
        compose.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.WindowInsets(insets)) {
                RevealTheme(darkTheme = false) {
                    LibraryContent(
                        state,
                        LibraryActions(
                            onSelectionChange = { state = state.copy(selected = it) },
                            onOpen = { opened = it.versionId },
                            onSync = { syncOpened++ },
                            onTab = { state = state.copy(tab = it) },
                        ),
                        LibrarySamples.thumbnails,
                    )
                }
            }
        }
        compose.waitForIdle()
    }

    private fun tag(n: Int) = LibraryTags.cell((state.entries.filterIsInstance<GridEntry.Photo>()[n]).row.id)

    private fun bounds(n: Int): DpRect = compose.onNodeWithTag(tag(n)).getUnclippedBoundsInRoot()

    /** The middle of the [n]th photo, in the grid. */
    private fun at(n: Int): Offset {
        val cell = compose.onNodeWithTag(tag(n)).fetchSemanticsNode()
        val grid = compose.onNodeWithTag(LibraryTags.GRID).fetchSemanticsNode()
        return cell.positionInRoot - grid.positionInRoot + Offset(cell.size.width / 2f, cell.size.height / 2f)
    }

    private fun touch(block: TouchInjectionScope.() -> Unit) {
        compose.onNodeWithTag(LibraryTags.GRID).performTouchInput(block)
        compose.waitForIdle()
    }

    private fun TouchInjectionScope.longPress(p: Offset) {
        down(p)
        advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100)
        move()
    }

    /** A drag that is still before it lifts: no fling. */
    private fun scroll(dy: Float) = touch {
        down(center)
        repeat(10) { moveBy(Offset(0f, dy / 10)) }
        advanceEventTime(500)
        move()
        up()
    }

    private fun firstPhotoShown(): Int = compose.onAllNodes(
        SemanticsMatcher("a cell") {
            it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith(LibraryTags.cell(0).dropLast(1)) == true
        },
    ).fetchSemanticsNodes().minOf { node ->
        val tag = node.config[SemanticsProperties.TestTag]
        state.entries.filterIsInstance<GridEntry.Photo>().indexOfFirst { LibraryTags.cell(it.row.id) == tag }
    }

    @Test
    fun aLongPressSelectsAndTheDragExtendsAndShrinks() {
        start()
        val (from, far, back) = Triple(at(1), at(8), at(4))
        touch { longPress(from) }
        assertThat(state.selected).containsExactly(order[1])
        touch { moveTo(far) }
        assertThat(state.selected).containsExactlyElementsIn(order.subList(1, 9))
        touch { moveTo(back) }
        assertThat(state.selected).containsExactlyElementsIn(order.subList(1, 5))
        touch { up() }
        assertThat(state.selected).containsExactlyElementsIn(order.subList(1, 5))
        assertThat(opened).isNull()
    }

    /** The release must not count as a tap, which would toggle the photo off again. */
    @Test
    fun aLongPressWithoutMovingStaysSelectedAfterTheFingerLifts() {
        start()
        val p = at(1)
        touch {
            longPress(p)
            up()
        }
        assertThat(state.selected).containsExactly(order[1])
        assertThat(opened).isNull()
    }

    @Test
    fun aSidewaysDragSelectsOrClearsOnlyWhileSelecting() {
        start()
        val (a, b, c) = Triple(at(0), at(1), at(2))
        fun swipe(from: Offset, to: Offset) = touch {
            down(from)
            repeat(8) { moveBy((to - from) / 8f) }
            up()
        }
        // The sample's first day may hold two photos: a and b share a row, c is in reading order after them.
        val end = if (a.y == c.y) c else b
        val last = if (a.y == c.y) 2 else 1
        swipe(a, end)
        assertThat(state.selected).isEmpty()
        state = state.copy(selected = setOf(order[9]))
        compose.waitForIdle()
        swipe(a, end)
        assertThat(state.selected).containsExactlyElementsIn(order.subList(0, last + 1) + order[9])
        swipe(b, end + Offset(20f, 0f))
        assertThat(state.selected).contains(order[0])
        assertThat(state.selected).doesNotContain(order[1])
    }

    @Test
    fun aVerticalDragStillScrollsWhileSelectingAndATapToggles() {
        start()
        state = state.copy(selected = setOf(order[0]))
        compose.waitForIdle()
        scroll(-900f)
        assertThat(firstPhotoShown()).isGreaterThan(0)
        assertThat(state.selected).containsExactly(order[0])
        val shown = firstPhotoShown() + 4
        compose.onNodeWithTag(tag(shown)).performClick()
        assertThat(state.selected).containsExactly(order[0], order[shown])
        assertThat(opened).isNull()
    }

    @Test
    fun nearTheEdgeTheGridScrollsAndTheRangeGrows() {
        start()
        val from = at(0)
        // The grid never rests while the finger is at the edge.
        compose.mainClock.autoAdvance = false
        compose.onNodeWithTag(LibraryTags.GRID).performTouchInput {
            longPress(from)
            moveTo(Offset(center.x, height - 4f))
        }
        val onScreen = state.selected.size
        compose.mainClock.advanceTimeBy(1500)
        assertThat(state.selected.size).isGreaterThan(onScreen)
        assertThat(state.selected).containsExactlyElementsIn(order.subList(0, state.selected.size))
        compose.onNodeWithTag(LibraryTags.GRID).performTouchInput { up() }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        val stopped = firstPhotoShown()
        assertThat(stopped).isGreaterThan(0)
        compose.mainClock.advanceTimeBy(500)
        assertThat(firstPhotoShown()).isEqualTo(stopped)
    }

    /** A sync adds photos above while the finger is down: the range ends at the finger, not as many cells further. */
    @Test
    fun photosThatArriveDuringADragAreNotSelected() {
        start()
        touch { longPress(at(1)) }
        val old = state.entries
        val newest = LibrarySamples.datedRows.take(5).map {
            it.copy(id = it.id + 5_000, versionId = it.versionId + 5_000, sortTime = it.sortTime + 40L * 86_400_000)
        }
        val grid = buildGrid(newest + LibrarySamples.datedRows, state.query)
        assertThat(grid.entries.size).isGreaterThan(old.size)
        state = state.copy(entries = grid.entries, dateIndex = grid.dateIndex)
        compose.waitForIdle()
        // The photos the finger sees are where they were; the sixth of the old ones is now the eleventh.
        val finger = at(newest.size + 5)
        touch { moveTo(finger) }
        assertThat(state.selected).containsExactlyElementsIn(order.subList(1, 6))
        touch { up() }
        assertThat(state.selected).containsExactlyElementsIn(order.subList(1, 6))
    }

    @Test
    fun theActionBarKeepsItsPlacesWhenASecondPhotoIsSelected() {
        start()
        val tags = listOf(LibraryTags.EXPORT, LibraryTags.APPLY_PRESET, LibraryTags.RATE, SelectionTags.MORE)
        state = state.copy(selected = setOf(order[0]))
        compose.waitForIdle()
        val one = tags.map { compose.onNodeWithTag(it).getBoundsInRoot() }
        compose.onNodeWithTag(LibraryTags.COPY_EDITS).assertExists()
        state = state.copy(selected = setOf(order[0], order[1]))
        compose.waitForIdle()
        compose.onNodeWithTag(LibraryTags.COPY_EDITS).assertDoesNotExist()
        assertThat(tags.map { compose.onNodeWithTag(it).getBoundsInRoot() }).isEqualTo(one)
    }

    /** A sync takes the last selected photo while its sheet is open. */
    @Test
    fun aSheetOfASelectionThatIsGoneDoesNotOpenWithTheNextOne() {
        start()
        state = state.copy(selected = setOf(order[0]))
        compose.waitForIdle()
        compose.onNodeWithTag(LibraryTags.RATE).performClick()
        compose.onNodeWithTag(LibraryTags.RATE_SHEET).assertExists()
        state = state.copy(selected = emptySet())
        compose.waitForIdle()
        state = state.copy(selected = setOf(order[1]))
        compose.waitForIdle()
        compose.onNodeWithTag(LibraryTags.RATE_SHEET).assertDoesNotExist()
    }

    @Test
    fun aSourceTappedInFoldersShowsItsTopAlsoWhenItIsTheOneOnShow() {
        start()
        scroll(-1200f)
        assertThat(firstPhotoShown()).isGreaterThan(0)
        state = state.copy(tab = LibraryTab.Folders)
        compose.waitForIdle()
        state = state.copy(tab = LibraryTab.Photos, toTop = state.toTop + 1)
        compose.waitForIdle()
        assertThat(firstPhotoShown()).isEqualTo(0)
    }

    /** Next to a rail the bar takes height from the grid instead of the pill's place. */
    @Test
    @Config(qualifiers = "w1280dp-h800dp-land-hdpi")
    fun aSelectionMovesNothingAtTheEndOfTheGridNextToARail() {
        start()
        compose.onNodeWithTag(LibraryTags.GRID).performScrollToIndex(state.entries.lastIndex)
        val first = firstPhotoShown()
        val before = bounds(first)
        state = state.copy(selected = setOf(order[first]))
        compose.waitForIdle()
        assertThat(bounds(first)).isEqualTo(before)
        state = state.copy(selected = emptySet())
        compose.waitForIdle()
        assertThat(bounds(first)).isEqualTo(before)
    }

    @Test
    fun aSelectionMovesNothingInTheGridAlsoAtItsEnd() {
        start()
        fun check(n: Int) {
            val before = bounds(n)
            state = state.copy(selected = setOf(order[n]))
            compose.waitForIdle()
            assertThat(bounds(n)).isEqualTo(before)
            assertThat(before.bottom).isAtMost(compose.onNodeWithTag(SelectionTags.MORE).getBoundsInRoot().top)
            state = state.copy(selected = emptySet())
            compose.waitForIdle()
            assertThat(bounds(n)).isEqualTo(before)
        }
        check(1)
        compose.onNodeWithTag(LibraryTags.GRID).performScrollToIndex(state.entries.lastIndex)
        // The last photo ends above the navigation.
        assertThat(bounds(order.lastIndex).bottom)
            .isAtMost(compose.onNodeWithTag(LibraryTags.PHOTOS).getBoundsInRoot().top)
        check(order.lastIndex)
    }

    @Test
    fun theNavigationHidesDownTheGridAndEachDestinationKeepsItsPlace() {
        start()
        fun hidden() = compose.onNodeWithTag(LibraryTags.PHOTOS).getUnclippedBoundsInRoot().top >= 844.dp
        assertThat(hidden()).isFalse()
        scroll(-1200f)
        assertThat(hidden()).isTrue()
        val shown = firstPhotoShown()
        scroll(120f)
        assertThat(hidden()).isFalse()
        compose.onNodeWithTag(LibraryTags.FOLDERS).performClick()
        compose.waitForIdle()
        assertThat(state.tab).isEqualTo(LibraryTab.Folders)
        compose.onNodeWithTag(LibraryTags.ADD_FOLDER).assertExists()
        compose.onNodeWithTag(LibraryTags.PHOTOS).performClick()
        compose.waitForIdle()
        assertThat(firstPhotoShown()).isAtLeast(shown - 6)
        assertThat(firstPhotoShown()).isGreaterThan(0)
    }

    /** Without the jump, the chips' row (new, above the first photo) would stay out of sight. */
    @Test
    fun aNewFilterShowsTheTopWithItsChipAndAReloadDoesNot() {
        start()
        scroll(-1200f)
        val before = firstPhotoShown()
        assertThat(before).isGreaterThan(0)
        // The same query again (indexing): the grid stays.
        state = state.copy(entries = state.entries.toList())
        compose.waitForIdle()
        assertThat(firstPhotoShown()).isEqualTo(before)
        val query = PhotoQuery(filters = PhotoFilters(culling = setOf(CullingFilter.PICKED)))
        val filtered: LibraryUiState = LibrarySamples.dated(query = query)
        state = filtered.copy(entriesQuery = query)
        compose.waitForIdle()
        assertThat(firstPhotoShown()).isEqualTo(0)
        val chip = compose.onNodeWithTag(LibraryTags.activeFilter("c:PICKED")).getBoundsInRoot()
        assertThat(chip.bottom).isAtMost(bounds(0).top)
    }

    @Test
    fun theSyncSpeaksOnlyWhenItHasSomethingToSay() {
        start()
        val before = bounds(1)
        listOf(SyncBadge.NotPaired, SyncBadge.Synced, SyncBadge.Syncing, SyncBadge.Waiting(3)).forEach {
            state = state.copy(syncBadge = it)
            compose.onNodeWithTag(LibraryTags.SYNC_STATUS).assertDoesNotExist()
        }
        listOf(SyncBadge.Uploading(12), SyncBadge.Offline, SyncBadge.Problem).forEach {
            state = state.copy(syncBadge = it)
            compose.onNodeWithTag(LibraryTags.SYNC_STATUS).performClick()
            // It takes no room from the photos.
            assertThat(bounds(1)).isEqualTo(before)
        }
        assertThat(syncOpened).isEqualTo(3)
    }

    private companion object {
        const val GESTURE_BAR_PX = 48
    }
}
