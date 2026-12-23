package dev.hfps.reveal

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.hfps.reveal.feature.library.LibraryTags
import dev.hfps.reveal.feature.settings.SettingsEntry
import dev.hfps.reveal.settings.SettingsSteps.openEntry
import dev.hfps.reveal.settings.SettingsSteps.openSettings
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The app launches, Hilt builds its graph, the library is the start screen; its ⋯ reaches Settings and About. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class MainActivitySmokeTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun theLibraryIsTheStartScreen() {
        // An empty library offers "Add folder"; one with photos shows them all with the filter bar (FIX/L),
        // hand-offs and Server photos included.
        composeRule.waitUntilAtLeastOneExists(
            hasTestTag(LibraryTags.ADD_FOLDER) or hasTestTag(LibraryTags.FILTERS) or hasTestTag(LibraryTags.GRID),
            10_000,
        )
        composeRule.onNodeWithTag(LibraryTags.MENU).assertIsDisplayed()
    }

    @Test
    fun settingsReachesAbout() {
        composeRule.openSettings(SettingsEntry.ABOUT)
        composeRule.openEntry(SettingsEntry.LICENCES)
        composeRule.onNodeWithText("LibRaw 0.22.3").assertIsDisplayed()
    }
}
