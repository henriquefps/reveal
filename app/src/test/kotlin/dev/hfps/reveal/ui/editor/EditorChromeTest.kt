package dev.hfps.reveal.ui.editor

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties.StateDescription
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.center
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.toSize
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import dev.hfps.reveal.designsystem.theme.EditorTheme
import dev.hfps.reveal.feature.editor.EditState
import dev.hfps.reveal.feature.editor.EditorActions
import dev.hfps.reveal.feature.editor.EditorContent
import dev.hfps.reveal.feature.editor.EditorPhase
import dev.hfps.reveal.feature.editor.EditorTags
import dev.hfps.reveal.feature.editor.EditorUiState
import dev.hfps.reveal.feature.editor.tools.EditorTools
import dev.hfps.reveal.feature.editor.tools.ToolId
import dev.hfps.reveal.pipeline.gl.CompareMode
import dev.hfps.reveal.pipeline.recipe.EditHistory
import dev.hfps.reveal.pipeline.recipe.Light
import dev.hfps.reveal.pipeline.recipe.Recipe
import kotlin.math.max
import kotlin.math.min
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The editor's chrome on the owner's phone size (docs/adr/0028 C): what the goldens' tolerance would let through. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "pt-rBR-w384dp-h832dp-xhdpi")
class EditorChromeTest {
    @get:Rule
    val compose = createComposeRule()

    private val edited = Recipe(light = Light(exposureEv = 0.7f))
    private val compared = mutableListOf<CompareMode>()
    private val original = mutableListOf<Boolean>()

    private fun editor(
        tool: ToolId = ToolId.LIGHT,
        fontScale: Float = 1f,
        history: EditHistory = EditHistory(),
        mode: ToolId? = null,
    ) = compose.setContent {
        val density = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
            EditorTheme {
                EditorContent(
                    state = EditorUiState(
                        fileName = "DSC01234.ARW",
                        phase = EditorPhase.Ready(null, 480, 320, 1f),
                        developed = true,
                        edit = EditState(recipe = edited, history = history),
                    ),
                    actions = EditorActions(
                        onBack = {},
                        onCompare = { compared += it },
                        onShowOriginal = { original += it },
                    ),
                    initialTool = tool,
                    initialMode = mode,
                )
            }
        }
    }

    private fun bounds(tag: String): Rect =
        compose.onNodeWithTag(tag).fetchSemanticsNode().let { Rect(it.positionInRoot, it.size.toSize()) }

    /** The share of each tool that is on screen. */
    private fun visibleShares(): List<Float> {
        val strip = bounds(EditorTags.TOOL_STRIP)
        return EditorTools.all.map {
            val tool = bounds(EditorTags.tool(it.id))
            max(0f, min(tool.right, strip.right) - max(tool.left, strip.left)) / tool.width
        }
    }

    private fun assertACutToolAtTheEnd() {
        val shares = visibleShares()
        assertThat(shares.last { it > 0f }).isWithin(0.21f).of(0.5f)
        assertThat(shares.last()).isEqualTo(0f)
    }

    @Test
    fun theStripEndsInACutToolWhileMoreFollow() {
        editor(tool = ToolId.PRESETS)
        assertACutToolAtTheEnd()
    }

    @Test
    fun theStripEndsInACutToolAt200Percent() {
        editor(tool = ToolId.PRESETS, fontScale = 2f)
        assertACutToolAtTheEnd()
    }

    @Config(qualifiers = "en-w384dp-h832dp-xhdpi")
    @Test
    fun theStripEndsInACutToolInEnglish() {
        editor(tool = ToolId.PRESETS)
        assertACutToolAtTheEnd()
    }

    @Test
    fun theOpenToolIsScrolledIntoView() {
        editor(tool = ToolId.OPTICS)
        compose.waitForIdle()
        assertThat(visibleShares()[EditorTools.all.indexOfFirst { it.id == ToolId.OPTICS }]).isEqualTo(1f)
    }

    @Test
    fun theTopBarShowsTheWholeNameAndExportInWords() {
        editor()
        val bar = hasAnyAncestor(hasTestTag(EditorTags.TOP_BAR))
        compose.onNode(hasText("DSC01234") and bar, useUnmergedTree = true).assertIsDisplayed()
        compose.onNode(hasText("Exportar") and bar, useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun at200PercentTheNameGivesWayToTheControls() {
        editor(fontScale = 2f)
        compose.onNodeWithText("DSC01234", substring = true).assertDoesNotExist()
        assertThat(bounds(EditorTags.EXPORT).right).isAtMost(bounds(EditorTags.TOP_BAR).right)
    }

    /** The side column is lower than the crop's controls there: the last action is reached by scrolling. */
    @Config(qualifiers = "pt-rBR-w832dp-h384dp-xhdpi")
    @Test
    fun everyCropActionIsReachableOnALandscapePhone() {
        editor(mode = ToolId.CROP)
        compose.onNodeWithTag(EditorTags.CROP_RESET).performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag(EditorTags.MODE_DONE).assertIsDisplayed()
    }

    @Test
    fun compareIsATapOrAHold() {
        editor()
        compose.onNodeWithTag(EditorTags.COMPARE).performClick()
        compose.waitForIdle()
        assertThat(compared).containsExactly(CompareMode.Split())
        original.clear()
        compose.onNodeWithTag(EditorTags.COMPARE).performTouchInput { down(center) }
        compose.mainClock.advanceTimeBy(600)
        assertThat(original).containsExactly(true)
        compose.onNodeWithTag(EditorTags.COMPARE).performTouchInput { up() }
        compose.waitForIdle()
        assertThat(original).containsExactly(true, false).inOrder()
        assertThat(compared).hasSize(1)
    }

    /** A back swipe or palm rejection cancels the touch: the view must not change. */
    @Test
    fun aCancelledTouchOnCompareIsNotATap() {
        editor()
        compose.onNodeWithTag(EditorTags.COMPARE).performTouchInput {
            down(center)
            cancel()
        }
        compose.waitForIdle()
        assertThat(original).containsExactly(true, false).inOrder()
        assertThat(compared).isEmpty()
    }

    /** The button takes its own touches only: a tap just under it still hides the chrome. */
    @Test
    fun aTapNextToCompareReachesThePhoto() {
        editor()
        val button = bounds(EditorTags.COMPARE)
        val photo = bounds(EditorTags.CANVAS)
        compose.onNodeWithTag(EditorTags.CANVAS).performTouchInput {
            down(Offset(button.center.x - photo.left, button.bottom - photo.top + 8f))
            up()
        }
        compose.mainClock.advanceTimeBy(1_000)
        compose.waitForIdle()
        compose.onNodeWithTag(EditorTags.TOP_BAR).assertDoesNotExist()
        assertThat(compared).isEmpty()
    }

    @Test
    fun numbersAreInTheAppsLanguage() {
        editor()
        val state = compose.onNodeWithTag(EditorTags.EXPOSURE).fetchSemanticsNode().config[StateDescription]
        assertThat(state).startsWith("+0,70, ")
    }

    @Test
    fun historyStepsAreInTheAppsLanguage() {
        editor(tool = ToolId.HISTORY, history = checkNotNull(EditHistory().commit(edited)))
        compose.onNodeWithText("Exposição +0,70").assertIsDisplayed()
    }
}
