package dev.hfps.reveal.designsystem.shell

import android.app.Application
import android.view.accessibility.AccessibilityManager
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import dev.hfps.reveal.designsystem.components.HfpsDestination
import dev.hfps.reveal.designsystem.components.LocalBottomCover
import dev.hfps.reveal.designsystem.icons.PhosphorFill
import dev.hfps.reveal.designsystem.icons.PhosphorRegular
import dev.hfps.reveal.designsystem.theme.RevealTheme
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** The rule of the floating navigation (ADR 0028 A), pure. */
class NavigationHidingTest {
    private val slop = 10f

    private fun NavigationHiding.by(vararg deltas: Float, canGoUp: Boolean = true, canGoDown: Boolean = true) =
        deltas.fold(this) { s, d -> s.scrolled(d, canGoUp, canGoDown, slop) }

    @Test
    fun itHidesDownTheListAndComesBackUpIt() {
        val down = NavigationHiding().by(-4f, -4f)
        assertThat(down.hidden).isFalse()
        assertThat(down.by(-4f).hidden).isTrue()
        assertThat(down.by(-40f, 6f).hidden).isTrue()
        assertThat(down.by(-40f, 6f, 6f).hidden).isFalse()
    }

    @Test
    fun aTremblingFingerDoesNothing() {
        assertThat(NavigationHiding().by(-6f, 3f, -6f, 3f, -6f, 3f).hidden).isFalse()
        assertThat(NavigationHiding(hidden = true).by(6f, -3f, 6f, -3f, 6f).hidden).isTrue()
    }

    @Test
    fun leavingAnEndStartsFromTheNavigationShown() {
        val atTheEnd = NavigationHiding().by(-40f)
        assertThat(atTheEnd.by(2f, canGoDown = false)).isEqualTo(NavigationHiding(hidden = false, travel = 2f))
        // Pulling on past the bottom does not hide it; leaving the top does.
        assertThat(atTheEnd.by(-40f, canGoDown = false).hidden).isFalse()
        assertThat(NavigationHiding().by(-40f, canGoUp = false).hidden).isTrue()
    }
}

/** What the floating navigation covers, what goes down with it, and where messages go (ADR 0028 A). */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = "w390dp-h844dp-port-xhdpi")
class FloatingNavigationTest {
    @get:Rule
    val compose = createComposeRule()

    private lateinit var toaster: Toaster
    private val list = LazyListState()
    private var selecting by mutableStateOf(false)
    private var count by mutableIntStateOf(60)
    private var selected by mutableIntStateOf(1)
    private var viewer by mutableStateOf(false)
    private var compositions = 0

    private val destinations = listOf("Photos", "Folders").map {
        HfpsDestination(it, PhosphorRegular.Folder, PhosphorFill.Folder, it)
    }

    private fun start() = compose.setContent {
        RevealTheme(darkTheme = true) {
            toaster = remember { Toaster() }
            CompositionLocalProvider(LocalToaster provides toaster) {
                Box(Modifier.fillMaxSize()) {
                    TabbedLayout(destinations, selected, { selected = it }) {
                        ScreenBottomBar(selecting) { Box(Modifier.fillMaxWidth().height(57.dp).testTag("bar")) }
                        HideNavigationWith(list)
                        LazyColumn(
                            Modifier.fillMaxSize().testTag("list"),
                            list,
                            contentPadding = PaddingValues(bottom = LocalBottomCover.current),
                        ) { items(count) { Text("Row $it", Modifier.fillMaxWidth().height(50.dp)) } }
                        if (viewer) MessagePill()
                        SideEffect { compositions++ }
                    }
                    MessageHost(toaster, Modifier.align(Alignment.BottomCenter))
                }
            }
        }
    }

    private fun top(text: String) = compose.onNodeWithText(text).getBoundsInRoot().top
    private fun bottom(text: String) = compose.onNodeWithText(text).getBoundsInRoot().bottom
    private val hidden get() = compose.onNodeWithTag("Folders").getUnclippedBoundsInRoot().top >= 844.dp

    private fun drag(dy: Float) {
        compose.onNodeWithTag("list").performTouchInput {
            down(center)
            repeat(10) { moveBy(Offset(0f, dy / 10)) }
            // Still before lifting: no fling.
            advanceEventTime(500)
            move()
            up()
        }
        compose.waitForIdle()
    }

    private fun toTheEnd() {
        compose.runOnIdle { runBlocking { list.scrollToItem(count - 1) } }
        compose.waitForIdle()
    }

    @Test
    fun scrollingDownHidesItAndScrollingUpBringsItBackWithoutComposingTheScreen() {
        start()
        compose.waitForIdle()
        assertThat(hidden).isFalse()
        val before = compositions
        drag(-600f)
        assertThat(hidden).isTrue()
        drag(200f)
        assertThat(hidden).isFalse()
        assertThat(compositions).isEqualTo(before)
    }

    @Test
    fun itIsThereAtTheEndsWhenNothingScrollsOnAnotherDestinationAndAfterASelection() {
        start()
        drag(-600f)
        assertThat(hidden).isTrue()
        toTheEnd()
        assertThat(hidden).isFalse()
        drag(600f)
        drag(-200f)
        assertThat(hidden).isTrue()
        selected = 0
        compose.waitForIdle()
        assertThat(hidden).isFalse()
        drag(-200f)
        assertThat(hidden).isTrue()
        selecting = true
        compose.waitForIdle()
        selecting = false
        compose.waitForIdle()
        assertThat(hidden).isFalse()
        drag(-200f)
        assertThat(hidden).isTrue()
        count = 3
        compose.waitForIdle()
        assertThat(hidden).isFalse()
    }

    @Test
    fun withTalkBackItNeverHides() {
        shadowOf(
            ApplicationProvider.getApplicationContext<Application>().getSystemService(AccessibilityManager::class.java),
        ).setTouchExplorationEnabled(true)
        start()
        drag(-600f)
        assertThat(hidden).isFalse()
    }

    @Test
    fun theLastRowEndsAboveItAndStaysWhereItIsWhileSelecting() {
        start()
        toTheEnd()
        val last = "Row ${count - 1}"
        assertThat(bottom(last)).isAtMost(top("Folders"))
        val at = top(last)
        selecting = true
        compose.waitForIdle()
        compose.onNodeWithText("Folders").assertDoesNotExist()
        assertThat(top(last)).isEqualTo(at)
        assertThat(bottom(last)).isAtMost(compose.onNodeWithTag("bar").getBoundsInRoot().top)
        selecting = false
        compose.waitForIdle()
        assertThat(top(last)).isEqualTo(at)
    }

    @Test
    fun aMessageIsAboveWhateverIsAtTheBottom() {
        start()
        compose.runOnIdle { toaster.show("Saved", long = true) }
        val message = bottom("Saved")
        assertThat(message).isLessThan(top("Folders"))
        drag(-600f)
        assertThat(hidden).isTrue()
        assertThat(bottom("Saved")).isGreaterThan(message)
        assertThat(bottom("Saved")).isLessThan(844.dp)
        selecting = true
        compose.waitForIdle()
        assertThat(bottom("Saved")).isLessThan(compose.onNodeWithTag("bar").getBoundsInRoot().top)
    }

    @Test
    fun overAViewerTheNextMessageReplacesThePillWhichLeavesByItself() {
        start()
        viewer = true
        compose.waitForIdle()
        compose.runOnIdle { listOf("One", "Two", "Three").forEach { toaster.show(it) } }
        compose.onNodeWithText("Three").assertExists()
        assertThat(bottom("Three")).isLessThan(100.dp)
        compose.onNodeWithText("One").assertDoesNotExist()
        compose.mainClock.advanceTimeBy(2_600)
        compose.waitForIdle()
        compose.onNodeWithTag(MESSAGE_PILL).assertDoesNotExist()
        compose.onNodeWithText("Two").assertDoesNotExist()
    }

    @Test
    fun aLongMessageIsNotCutOffAndTheNextOnesWait() {
        start()
        var told = 0
        compose.runOnIdle {
            toaster.show("Saved")
            toaster.show("No space for three photos", long = true) { told++ }
            toaster.show("Copied")
            toaster.show("Kept on the server", long = true) { told++ }
            toaster.show("Pasted")
        }
        compose.mainClock.advanceTimeBy(200)
        compose.onNodeWithText("No space for three photos").assertExists()
        assertThat(told).isEqualTo(1)
        compose.mainClock.advanceTimeBy(5_000)
        compose.onNodeWithText("No space for three photos").assertExists()
        compose.mainClock.advanceTimeBy(3_000)
        compose.onNodeWithText("Kept on the server").assertExists()
        assertThat(told).isEqualTo(2)
        compose.mainClock.advanceTimeBy(9_000)
        // Of the short ones that waited only the last is still worth saying.
        compose.onNodeWithText("Pasted").assertExists()
        compose.onNodeWithText("Copied").assertDoesNotExist()
    }

    @Test
    fun aMessageKeepsItsOneTimeOnAnotherScreen() {
        start()
        viewer = true
        compose.waitForIdle()
        compose.runOnIdle { toaster.show("No space for three photos", long = true) }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(5_000)
        compose.onNodeWithTag(MESSAGE_PILL).assertExists()
        viewer = false
        compose.waitForIdle()
        compose.onNodeWithText("No space for three photos").assertExists()
        compose.mainClock.advanceTimeBy(4_000)
        compose.onNodeWithText("No space for three photos").assertDoesNotExist()
    }

    @Test
    fun theRailIsForTabletsAndShortScreens() {
        assertThat(usesRail(390.dp, 844.dp)).isFalse()
        assertThat(usesRail(844.dp, 390.dp)).isTrue()
        assertThat(usesRail(1280.dp, 800.dp)).isTrue()
        assertThat(usesRail(600.dp, 960.dp)).isTrue()
    }
}
