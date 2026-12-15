package dev.hfps.reveal.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import dev.hfps.reveal.designsystem.theme.RevealTheme
import dev.hfps.reveal.designsystem.theme.ThemeMode
import dev.hfps.reveal.feature.settings.SettingsContent
import dev.hfps.reveal.feature.settings.SettingsEntry
import dev.hfps.reveal.feature.settings.SettingsHubState
import dev.hfps.reveal.feature.settings.appearance.AppearanceActions
import dev.hfps.reveal.feature.settings.appearance.AppearanceContent
import dev.hfps.reveal.feature.settings.appearance.AppearanceTags
import dev.hfps.reveal.feature.settings.appearance.AppearanceUiState
import dev.hfps.reveal.feature.settings.appearance.LanguageChoice
import dev.hfps.reveal.feature.settings.storage.StorageContent
import dev.hfps.reveal.feature.settings.storage.StorageTags
import dev.hfps.reveal.feature.settings.storage.StorageUiState
import dev.hfps.reveal.feature.settings.sync.BackupActions
import dev.hfps.reveal.feature.settings.sync.BackupSyncContent
import dev.hfps.reveal.feature.settings.sync.BackupUiState
import dev.hfps.reveal.feature.settings.sync.PairingState
import dev.hfps.reveal.feature.settings.sync.PhotoServerContent
import dev.hfps.reveal.feature.settings.sync.SyncActions
import dev.hfps.reveal.feature.settings.sync.SyncTags
import dev.hfps.reveal.feature.settings.sync.SyncUiState
import dev.hfps.reveal.sync.PairProblem
import dev.hfps.reveal.sync.account.SyncAccount
import dev.hfps.reveal.sync.account.SyncOptions
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * The grouped Settings pages keep every behaviour of the old ones: the hub's values, choice rows instead of dropdowns,
 * switch rows, and the destructive actions confirmed in sheets (ADR 0005 "Grouped structure").
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = "en-w384dp-h1200dp")
class GroupedSettingsTest {
    @get:Rule
    val compose = createComposeRule()

    private val account = SyncAccount("https://photos.example.org", "k", "Home server", "d1", 0L)

    private fun show(content: @Composable () -> Unit) = compose.setContent {
        RevealTheme(darkTheme = false) { content() }
    }

    @Test
    fun hubRowsShowTheirValuesAndOpenTheirScreens() {
        val opened = mutableListOf<SettingsEntry>()
        show {
            SettingsContent(
                SettingsHubState(
                    server = "Home server",
                    storageBytes = 2_000_000,
                ),
                onBack = {},
                onEntry = { opened += it },
            )
        }
        compose.onNodeWithTag(SettingsEntry.SERVER.tag).assertExistsWithText("Home server")
        compose.onNodeWithTag(SettingsEntry.STORAGE.tag).assertExistsWithText("2.0 MB")
        for (entry in SettingsEntry.entries) compose.onNodeWithTag(entry.tag).performScrollTo().performClick()
        assertThat(opened).containsExactlyElementsIn(SettingsEntry.entries).inOrder()
    }

    @Test
    fun theHubSaysNotPairedWithoutAServer() {
        show { SettingsContent(SettingsHubState(), {}, {}) }
        compose.onNodeWithTag(SettingsEntry.SERVER.tag).assertExistsWithText("Not paired")
    }

    @Test
    fun themeAndLanguageArePickedFromChoiceRows() {
        val themes = mutableListOf<ThemeMode>()
        val languages = mutableListOf<LanguageChoice>()
        show {
            AppearanceContent(
                AppearanceUiState(ThemeMode.Dark, LanguageChoice.SYSTEM),
                AppearanceActions(onTheme = { themes += it }, onLanguage = { languages += it }),
            )
        }
        compose.onNodeWithTag(AppearanceTags.theme(ThemeMode.Dark)).assertIsSelected()
        compose.onNodeWithTag(AppearanceTags.theme(ThemeMode.Light)).assertIsNotSelected()
        compose.onNodeWithTag(AppearanceTags.language(LanguageChoice.SYSTEM)).assertIsSelected()
        // The chosen row again changes nothing (a language change recreates the activity).
        compose.onNodeWithTag(AppearanceTags.theme(ThemeMode.Dark)).performClick()
        compose.onNodeWithTag(AppearanceTags.theme(ThemeMode.Light)).performClick()
        compose.onNodeWithTag(
            AppearanceTags.language(LanguageChoice.PORTUGUESE_BRAZIL),
        ).performScrollTo().performClick()
        assertThat(themes).containsExactly(ThemeMode.Light)
        assertThat(languages).containsExactly(LanguageChoice.PORTUGUESE_BRAZIL)
    }

    @Test
    fun clearCacheAsksInASheetFirst() {
        var cleared = 0
        show { StorageContent(StorageUiState(), {}, {}, onClear = { cleared++ }) }
        compose.onNodeWithTag(StorageTags.CLEAR).performScrollTo().performClick()
        compose.onNodeWithTag(StorageTags.CLEAR_SHEET).assertExists()
        assertThat(cleared).isEqualTo(0)
        compose.onNodeWithTag(StorageTags.CLEAR_CONFIRM).performClick()
        compose.waitForIdle()
        assertThat(cleared).isEqualTo(1)
        compose.onNodeWithTag(StorageTags.CLEAR_SHEET).assertDoesNotExist()
    }

    @Test
    fun unpairAsksInASheetFirst() {
        var unpaired = 0
        show { PhotoServerContent(SyncUiState(account = account), SyncActions(onUnpair = { unpaired++ })) }
        compose.onNodeWithTag(SyncTags.UNPAIR).performScrollTo().performClick()
        compose.onNodeWithTag(SyncTags.UNPAIR_SHEET).assertExists()
        assertThat(unpaired).isEqualTo(0)
        compose.onNodeWithTag(SyncTags.UNPAIR_CONFIRM).performClick()
        compose.waitForIdle()
        assertThat(unpaired).isEqualTo(1)
    }

    @Test
    fun switchServerFromThePairAgainSheetConfirmsTheUnpairThenSwitches() {
        var switched = 0
        var unpaired = 0
        show {
            PhotoServerContent(
                SyncUiState(account = account, pairing = PairingState.Failed(PairProblem.PAIRED_ELSEWHERE)),
                SyncActions(onSwitchServer = { switched++ }, onUnpair = { unpaired++ }),
                pairAgainOpen = true,
            )
        }
        compose.onNodeWithTag(SyncTags.PAIR_AGAIN_SHEET).assertExists()
        compose.onNodeWithTag(SyncTags.SWITCH_SERVER).performScrollTo().performClick()
        compose.waitUntil { compose.onAllNodes(hasTestTag(SyncTags.UNPAIR_SHEET)).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag(SyncTags.PAIR_AGAIN_SHEET).assertDoesNotExist()
        compose.onNodeWithTag(SyncTags.UNPAIR_CONFIRM).performClick()
        compose.waitForIdle()
        assertThat(switched).isEqualTo(1)
        assertThat(unpaired).isEqualTo(0)
    }

    @Test
    fun aSwitchRowTogglesItsSetting() {
        val changes = mutableListOf<SyncOptions>()
        show {
            BackupSyncContent(
                BackupUiState(paired = true, options = SyncOptions(originals = true)),
                BackupActions(onOptions = { changes += it }),
            )
        }
        compose.onNodeWithTag(SyncTags.ORIGINALS).assertIsOn().performClick()
        assertThat(changes.single().originals).isFalse()
    }

    @Test
    fun busyActionsAndSettingsThatDoNotApplyAreDisabled() {
        var cleared = 0
        show {
            StorageContent(StorageUiState(clearing = true), {}, {}, onClear = { cleared++ })
        }
        compose.onNodeWithTag(StorageTags.CLEAR).performScrollTo().assertIsNotEnabled().performClick()
        compose.onNodeWithTag(StorageTags.CLEAR_SHEET).assertDoesNotExist()
        assertThat(cleared).isEqualTo(0)
    }

    @Test
    fun originalsOffDisablesItsDependentSwitches() {
        val changes = mutableListOf<SyncOptions>()
        show {
            BackupSyncContent(
                BackupUiState(paired = true, options = SyncOptions(originals = false)),
                BackupActions(onOptions = { changes += it }),
            )
        }
        compose.onNodeWithTag(SyncTags.WIFI_ONLY).assertIsNotEnabled().performClick()
        compose.onNodeWithTag(SyncTags.HANDOFF_BACKUP).assertIsNotEnabled()
        compose.onNodeWithTag(SyncTags.ORIGINALS).assertIsEnabled()
        assertThat(changes).isEmpty()
    }

    private fun SemanticsNodeInteraction.assertExistsWithText(text: String) = assert(hasText(text, substring = true))
}
