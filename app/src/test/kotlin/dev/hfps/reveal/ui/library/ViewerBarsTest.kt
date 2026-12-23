package dev.hfps.reveal.ui.library

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import dev.hfps.reveal.data.model.PickFlag
import dev.hfps.reveal.designsystem.theme.EditorTheme
import dev.hfps.reveal.feature.library.ConflictTags
import dev.hfps.reveal.feature.library.viewer.ViewerBars
import dev.hfps.reveal.feature.library.viewer.ViewerBarsActions
import dev.hfps.reveal.feature.library.viewer.ViewerTags
import dev.hfps.reveal.feature.library.viewer.ZoomState
import dev.hfps.reveal.feature.library.viewer.ZoomableImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** The viewer's bars as one uses them (ADR 0028 B): everything in reach, the marks, and the photo under them. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = PHONE)
class ViewerBarsTest {
    @get:Rule
    val compose = createComposeRule()

    private var state by mutableStateOf(ViewerSampleState.copy(rating = 0, flag = PickFlag.NONE))
    private var visible by mutableStateOf(true)
    private val asked = mutableListOf<String>()

    private fun start(fontScale: Float = 1f) {
        RuntimeEnvironment.setFontScale(fontScale)
        val actions = ViewerBarsActions(
            onInfo = { asked += "info" },
            onVersions = { asked += "versions" },
            onResolve = { asked += "resolve" },
            onRate = { state = state.copy(rating = it) },
            onFlag = { state = state.copy(flag = it) },
            onEdit = { asked += "edit" },
        )
        compose.setContent { EditorTheme { ViewerSample(state, actions, visible) } }
        compose.waitForIdle()
    }

    private fun click(tag: String) {
        compose.onNodeWithTag(tag).performClick()
        compose.waitForIdle()
    }

    /** Each control is whole on the screen, at least 44 dp each way, and does its thing. */
    private fun everyControlWorks() {
        val screen = compose.onRoot().getUnclippedBoundsInRoot()
        val tags = listOf(ViewerTags.INFO, ViewerTags.MORE, ViewerTags.REJECT, ViewerTags.PICK, ViewerTags.EDIT) +
            ConflictTags.VIEWER_RESOLVE + (1..5).map(ViewerTags::star)
        for (tag in tags) {
            val b = compose.onNodeWithTag(tag).getUnclippedBoundsInRoot()
            assertThat(b.left >= 0.dp && b.right <= screen.right && b.bottom <= screen.bottom).isTrue()
            assertThat(minOf(b.width, b.height)).isAtLeast(44.dp)
        }
        click(ViewerTags.INFO)
        click(ViewerTags.EDIT)
        click(ConflictTags.VIEWER_RESOLVE)
        click(ViewerTags.MORE)
        click(ViewerTags.VERSIONS)
        click(ViewerTags.MORE)
        click(ViewerTags.MENU_RESOLVE)
        assertThat(asked).containsExactly("info", "edit", "resolve", "versions", "resolve").inOrder()
    }

    private fun longNameWithConflict() {
        state = state.copy(name = "IMG_20260807_184209_praia-do-forte_editada_final.jpg", conflict = true)
    }

    @Test
    fun aLongNameLeavesEveryControlInReachOnAPhone() {
        longNameWithConflict()
        start()
        everyControlWorks()
    }

    @Test
    fun aLongNameLeavesEveryControlInReachWithLargeFonts() {
        longNameWithConflict()
        start(fontScale = 2f)
        everyControlWorks()
    }

    @Test
    @Config(qualifiers = "pt-rBR-w832dp-h384dp-xhdpi")
    fun aLongNameLeavesEveryControlInReachOnAPhoneInLandscape() {
        longNameWithConflict()
        start(fontScale = 2f)
        everyControlWorks()
    }

    private fun assertOn(tag: String) =
        compose.onNode(isSelected() and hasAnyAncestor(hasTestTag(tag))).assertIsSelected()

    @Test
    fun theMarksSayWhatIsSetAndTheSameTapClearsIt() {
        start()
        click(ViewerTags.star(3))
        assertThat(state.rating).isEqualTo(3)
        assertOn(ViewerTags.star(3))
        click(ViewerTags.star(3))
        assertThat(state.rating).isEqualTo(0)
        click(ViewerTags.PICK)
        assertOn(ViewerTags.PICK)
        click(ViewerTags.REJECT)
        assertThat(state.flag).isEqualTo(PickFlag.REJECT)
        assertOn(ViewerTags.REJECT)
        click(ViewerTags.REJECT)
        assertThat(state.flag).isEqualTo(PickFlag.NONE)
    }

    @Test
    fun hidingTheBarsDoesNotMoveThePhoto() {
        start()
        val before = compose.onNodeWithTag("photo").getUnclippedBoundsInRoot()
        visible = false
        compose.waitForIdle()
        compose.onNodeWithTag(ViewerTags.EDIT).assertDoesNotExist()
        compose.onNodeWithTag(ViewerTags.INFO).assertDoesNotExist()
        assertThat(compose.onNodeWithTag("photo").getUnclippedBoundsInRoot()).isEqualTo(before)
    }

    /** The bars lie over the photo: its own gestures still reach it. */
    @Test
    fun aTapHidesTheBarsAndADoubleTapAndAPinchZoom() {
        val zoom = ZoomState()
        val photo = checkNotNull(LibrarySamples.thumbnails.cached(LibrarySamples.rows[1]))
        compose.setContent {
            EditorTheme {
                ViewerBars(state, ViewerBarsActions(), visible = visible) {
                    ZoomableImage(
                        photo,
                        IntSize(6000, 4000),
                        zoom,
                        detail = null,
                        onTap = { visible = !visible },
                        modifier = Modifier.testTag("photo"),
                    )
                }
            }
        }
        fun touch(block: TouchInjectionScope.() -> Unit) {
            compose.onNodeWithTag("photo").performTouchInput(block)
            compose.mainClock.advanceTimeBy(DOUBLE_TAP_MS)
            compose.waitForIdle()
        }
        touch { click(center) }
        assertThat(visible).isFalse()
        touch { click(center) }
        assertThat(visible).isTrue()
        touch { doubleClick(center) }
        assertThat(zoom.zoomed).isTrue()
        touch { doubleClick(center) }
        assertThat(zoom.zoomed).isFalse()
        touch {
            pinch(
                center - Offset(40f, 0f),
                center - Offset(200f, 0f),
                center + Offset(40f, 0f),
                center + Offset(200f, 0f),
            )
        }
        assertThat(zoom.zoomed).isTrue()
        assertThat(visible).isTrue()
    }

    @Test
    fun aPhotoInHoardsTrashCannotBeEdited() {
        state = state.copy(canEdit = false)
        start()
        compose.onNodeWithTag(ViewerTags.EDIT).assertDoesNotExist()
        compose.onNodeWithTag(ViewerTags.star(1)).assertExists()
    }

    private companion object {
        const val DOUBLE_TAP_MS = 500L
    }
}
