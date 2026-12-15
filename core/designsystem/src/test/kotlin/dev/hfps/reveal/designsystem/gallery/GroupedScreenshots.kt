package dev.hfps.reveal.designsystem.gallery

import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import dev.hfps.reveal.designsystem.components.DestructiveButton
import dev.hfps.reveal.designsystem.components.HfpsBottomSheet
import dev.hfps.reveal.designsystem.components.HfpsChoiceRow
import dev.hfps.reveal.designsystem.components.HfpsGroup
import dev.hfps.reveal.designsystem.components.HfpsGroupedScaffold
import dev.hfps.reveal.designsystem.components.HfpsListRow
import dev.hfps.reveal.designsystem.components.HfpsSheetActions
import dev.hfps.reveal.designsystem.components.HfpsSwitchRow
import dev.hfps.reveal.designsystem.components.RevealTopBar
import dev.hfps.reveal.designsystem.components.RowMark
import dev.hfps.reveal.designsystem.components.RowTone
import dev.hfps.reveal.designsystem.components.SecondaryButton
import dev.hfps.reveal.designsystem.icons.PhosphorRegular
import dev.hfps.reveal.designsystem.theme.RevealTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Every row of the grouped structure on one page (ADR 0005 "Grouped structure"), with sample text only. */
@Suppress("LongMethod")
@Composable
internal fun GroupedSample() {
    HfpsGroupedScaffold(
        topBar = { RevealTopBar(title = "Settings", onBack = {}, backContentDescription = "Back") },
        intro = "One line saying what this page is for.",
    ) {
        HfpsGroup(title = "Navigation rows") {
            HfpsListRow(
                "Photo server",
                icon = PhosphorRegular.Lock,
                value = "Home server",
                mark = RowMark.Screen,
                onClick = {},
            )
            HfpsListRow(
                "Cache and storage",
                icon = PhosphorRegular.Database,
                value = "1.8 GB",
                mark = RowMark.Screen,
                onClick = {},
            )
            HfpsListRow(
                "Gallery access",
                icon = PhosphorRegular.Image,
                value = "Allowed",
                mark = RowMark.External,
                onClick = {},
            )
        }
        HfpsGroup(title = "Switch rows", footnote = "A footnote explains the group in one or two sentences.") {
            var on by remember { mutableStateOf(true) }
            HfpsSwitchRow(
                "Back up originals",
                checked = on,
                onCheckedChange = { on = it },
                subtitle = "What changes when it is on",
            )
            HfpsSwitchRow("Originals over Wi-Fi only", checked = false, onCheckedChange = {}, enabled = false)
        }
        HfpsGroup(title = "Choice rows", cardModifier = Modifier.selectableGroup()) {
            HfpsChoiceRow("System", selected = true, onSelect = {}, detail = "Follows the phone's light or dark mode")
            HfpsChoiceRow("Light", selected = false, onSelect = {})
            HfpsChoiceRow("Dark", selected = false, onSelect = {})
        }
        HfpsGroup(title = "Info and action rows") {
            HfpsListRow("Version", value = "0.11.0 (1100)")
            HfpsListRow(
                "Sync now",
                subtitle = "An action done in place, in the accent colour",
                icon = PhosphorRegular.ArrowsClockwise,
                tone = RowTone.Action,
                onClick = {},
            )
        }
        HfpsGroup(
            title = "Clear cache",
            footnote = "The destructive action, alone in the last group, says what it removes.",
        ) {
            HfpsListRow("Clear cache", icon = PhosphorRegular.Trash, tone = RowTone.Danger, onClick = {})
        }
    }
}

/** A destructive confirmation: title, explanation, Cancel and the red button. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ConfirmSheetSample() {
    GroupedSample()
    HfpsBottomSheet(
        onDismissRequest = {},
        title = "Clear the cache?",
        subtitle = "Thumbnails and previews are made again when you open them. Your photos and edits are not touched.",
    ) {
        HfpsSheetActions {
            SecondaryButton("Cancel", onClick = {})
            DestructiveButton("Clear cache", onClick = {}, icon = PhosphorRegular.Trash)
        }
    }
}

/** An action sheet: grouped rows with one line each, the destructive one in its own group below. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ActionSheetSample() {
    GroupedSample()
    HfpsBottomSheet(onDismissRequest = {}, title = "DSC00042.ARW", subtitle = "Camera roll · 24 MP") {
        HfpsGroup {
            HfpsListRow(
                "Create virtual copy",
                subtitle = "A second edit of the same photo",
                icon = PhosphorRegular.Copy,
                onClick = {},
            )
            HfpsListRow(
                "Export XMP",
                subtitle = "Writes the edit next to the photo",
                icon = PhosphorRegular.Export,
                onClick = {},
            )
        }
        HfpsGroup {
            HfpsListRow(
                "Remove from Reveal",
                subtitle = "The file stays where it is",
                icon = PhosphorRegular.Trash,
                tone = RowTone.Danger,
                onClick = {},
            )
        }
    }
}

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
abstract class GroupedScreenshotBase(private val size: String) {
    @get:Rule
    val composeRule = createComposeRule()

    @Test fun pageLight() = shoot("grouped_light") { GroupedSample() }

    @Test fun pageDark() = shoot("grouped_dark", dark = true) { GroupedSample() }

    @Test fun confirmLight() = shoot("grouped_confirm_light") { ConfirmSheetSample() }

    @Test fun confirmDark() = shoot("grouped_confirm_dark", dark = true) { ConfirmSheetSample() }

    @Test fun actionsDark() = shoot("grouped_actions_dark", dark = true) { ActionSheetSample() }

    @OptIn(ExperimentalRoborazziApi::class)
    protected fun shoot(name: String, dark: Boolean = false, fontScale: Float = 1f, content: @Composable () -> Unit) {
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                RevealTheme(darkTheme = dark) { content() }
            }
        }
        composeRule.waitForIdle()
        captureScreenRoboImage("src/test/screenshots/gallery/${size}_$name.png")
    }
}

/** The owner's phone in dp (S24 Ultra, 1080 x 2340 at 450 dpi = 384 x 832 dp). */
@Config(sdk = [35], qualifiers = "w384dp-h832dp-xhdpi")
class PhoneGroupedScreenshots : GroupedScreenshotBase("phone") {
    @Test fun pageLightFontScale200() = shoot("grouped_light_font200", fontScale = 2f) { GroupedSample() }
}

/** Galaxy Tab S9 (1495 x 934 dp): the sheets are centred dialogs. */
@Config(sdk = [35], qualifiers = "w1495dp-h934dp-mdpi")
class TabletGroupedScreenshots : GroupedScreenshotBase("tablet")
