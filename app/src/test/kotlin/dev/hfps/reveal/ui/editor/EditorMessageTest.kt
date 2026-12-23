package dev.hfps.reveal.ui.editor

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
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
    fun message() = message("message", "Edições copiadas")

    /** What to do is in the last words: they are never cut off. */
    @Test
    fun longMessage() = message(
        "message_long",
        "Este arquivo foi feito por um Reveal mais novo. Atualize o app para importar.",
    )

    private fun message(name: String, text: String) {
        lateinit var toaster: Toaster
        composeRule.setContent {
            toaster = remember { Toaster() }
            CompositionLocalProvider(LocalToaster provides toaster) { Editor() }
        }
        composeRule.runOnIdle { toaster.show(text) }
        composeRule.waitForIdle()
        val pill = composeRule.onNodeWithTag(MESSAGE_PILL).getBoundsInRoot()
        assertThat(pill.top).isAtLeast(composeRule.onNodeWithTag(EditorTags.COMPARE).getBoundsInRoot().bottom)
        assertThat(pill.top).isAtLeast(composeRule.onNodeWithTag(EditorTags.HISTOGRAM).getBoundsInRoot().bottom)
        assertThat(pill.bottom).isLessThan(composeRule.onNodeWithTag(EditorTags.CANVAS).getBoundsInRoot().bottom)
        capture(name)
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
