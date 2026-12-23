package dev.hfps.reveal.ui.library

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import dev.hfps.reveal.data.model.PickFlag
import dev.hfps.reveal.designsystem.theme.EditorTheme
import dev.hfps.reveal.designsystem.theme.RevealTheme
import dev.hfps.reveal.feature.library.viewer.InfoPanel
import dev.hfps.reveal.feature.library.viewer.VersionsActions
import dev.hfps.reveal.feature.library.viewer.VersionsSheet
import dev.hfps.reveal.feature.library.viewer.ViewerBars
import dev.hfps.reveal.feature.library.viewer.ViewerBarsActions
import dev.hfps.reveal.feature.library.viewer.ViewerBarsState
import dev.hfps.reveal.feature.library.viewer.ViewerTags
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

internal val ViewerSampleState = ViewerBarsState(
    name = "DSC07699.ARW",
    position = 2,
    total = 17,
    rating = 3,
    flag = PickFlag.PICK,
)

/** The viewer over a generated photo, with its information panel when the [state] says it is open. */
@Composable
internal fun ViewerSample(
    state: ViewerBarsState = ViewerSampleState,
    actions: ViewerBarsActions = ViewerBarsActions(),
    visible: Boolean = true,
    content: @Composable () -> Unit = {},
) {
    Row(Modifier.fillMaxSize().background(RevealTheme.colors.background)) {
        ViewerBars(state, actions, Modifier.weight(1f).fillMaxHeight(), visible) {
            Image(
                checkNotNull(LibrarySamples.thumbnails.cached(LibrarySamples.rows[1])),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().testTag("photo"),
            )
        }
        if (state.infoOpen) InfoPanel(2, SheetSamples.pages(), {}, Modifier.width(360.dp).fillMaxHeight())
    }
    content()
}

/** The viewer's bars (ADR 0028 B): `screenshots/library/<device>_viewer_<state>.png`. Always dark, in pt-BR. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
abstract class ViewerScreenshotBase(private val device: String) {
    @get:Rule
    val composeRule = createComposeRule()

    protected val conflict = ViewerSampleState.copy(
        name = "IMG_20260807_184209_praia-do-forte_editada.jpg",
        copyName = "Preto e branco",
        flag = PickFlag.REJECT,
        conflict = true,
    )

    @OptIn(ExperimentalRoborazziApi::class)
    protected fun shoot(
        name: String,
        state: ViewerBarsState,
        tap: String? = null,
        fontScale: Float = 1f,
        sheet: @Composable () -> Unit = {},
    ) {
        RuntimeEnvironment.setFontScale(fontScale)
        composeRule.setContent { EditorTheme { ViewerSample(state, content = sheet) } }
        if (tap != null) composeRule.onNodeWithTag(tap).performClick()
        composeRule.waitForIdle()
        captureScreenRoboImage("src/test/screenshots/library/${device}_viewer_$name.png")
    }

    @Test fun plain() = shoot("plain", ViewerSampleState)

    @Test fun conflict() = shoot("conflict", conflict)
}

@Config(sdk = [35], qualifiers = PHONE)
class PhoneViewerScreenshotTest : ViewerScreenshotBase("phone") {
    @Test fun menu() = shoot("menu", conflict, tap = ViewerTags.MORE)

    @Test fun font200() = shoot("font200", conflict, fontScale = 2f)

    @Test fun inTrash() = shoot("in_trash", ViewerSampleState.copy(canEdit = false, rating = 0, flag = PickFlag.NONE))
}

@Config(sdk = [35], qualifiers = "pt-rBR-w832dp-h384dp-xhdpi")
class LandscapeViewerScreenshotTest : ViewerScreenshotBase("landscape") {
    /** A sheet in a short window. */
    @Test fun versions() = shoot("versions", ViewerSampleState) {
        VersionsSheet(LibrarySamples.versions, VersionsActions())
    }

    @Test fun font200() = shoot("font200", conflict, fontScale = 2f)
}

@Config(sdk = [35], qualifiers = TABLET)
class TabletViewerScreenshotTest : ViewerScreenshotBase("tablet") {
    @Test fun info() = shoot("info", ViewerSampleState.copy(infoOpen = true))
}
