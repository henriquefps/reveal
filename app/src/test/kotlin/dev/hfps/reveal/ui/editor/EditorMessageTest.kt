package dev.hfps.reveal.ui.editor

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import dev.hfps.reveal.designsystem.shell.LocalToaster
import dev.hfps.reveal.designsystem.shell.MESSAGE_PILL
import dev.hfps.reveal.designsystem.shell.Toaster
import dev.hfps.reveal.feature.editor.EditorTags
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A message over the editor's photo (ADR 0028 A): under the histogram and Compare, over neither, on every layout. */
abstract class EditorMessageBase(size: String) : EditorScreenshotBase(size) {
    @Test
    fun message() {
        lateinit var toaster: Toaster
        composeRule.setContent {
            val scope = rememberCoroutineScope()
            toaster = remember { Toaster(scope) }
            CompositionLocalProvider(LocalToaster provides toaster) { Editor() }
        }
        composeRule.runOnIdle { toaster.show("Edições copiadas") }
        // Not waited for: the pill leaves by itself after a moment.
        composeRule.mainClock.autoAdvance = false
        composeRule.mainClock.advanceTimeBy(FRAMES_MS)
        val pill = composeRule.onNodeWithTag(MESSAGE_PILL).getBoundsInRoot()
        assertThat(pill.top).isAtLeast(composeRule.onNodeWithTag(EditorTags.COMPARE).getBoundsInRoot().bottom)
        assertThat(pill.top).isAtLeast(composeRule.onNodeWithTag(EditorTags.HISTOGRAM).getBoundsInRoot().bottom)
        assertThat(pill.bottom).isLessThan(composeRule.onNodeWithTag(EditorTags.CANVAS).getBoundsInRoot().bottom)
        capture("message")
    }

    private companion object {
        const val FRAMES_MS = 300L
    }
}

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "pt-rBR-w384dp-h832dp-xhdpi")
class EditorPhoneMessageTest : EditorMessageBase("phone")

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "pt-rBR-w1495dp-h934dp-mdpi")
class EditorTabletMessageTest : EditorMessageBase("tablet")
