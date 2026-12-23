package dev.hfps.reveal.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher.Companion.keyIsDefined
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import dev.hfps.reveal.data.storage.StorageKind
import dev.hfps.reveal.data.storage.StorageUsage
import dev.hfps.reveal.designsystem.theme.RevealTheme
import dev.hfps.reveal.designsystem.theme.ThemeMode
import dev.hfps.reveal.feature.settings.SettingsContent
import dev.hfps.reveal.feature.settings.SettingsEntry
import dev.hfps.reveal.feature.settings.SettingsHubState
import dev.hfps.reveal.feature.settings.SettingsLink
import dev.hfps.reveal.feature.settings.SettingsPanes
import dev.hfps.reveal.feature.settings.SettingsTags
import dev.hfps.reveal.feature.settings.appearance.AppearanceActions
import dev.hfps.reveal.feature.settings.appearance.AppearanceContent
import dev.hfps.reveal.feature.settings.appearance.AppearanceTags
import dev.hfps.reveal.feature.settings.appearance.AppearanceUiState
import dev.hfps.reveal.feature.settings.appearance.LanguageChoice
import dev.hfps.reveal.feature.settings.editing.EditingContent
import dev.hfps.reveal.feature.settings.editing.EditingTags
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
import dev.hfps.reveal.sync.SyncProblem
import dev.hfps.reveal.sync.SyncStatus
import dev.hfps.reveal.sync.account.SyncAccount
import dev.hfps.reveal.sync.account.SyncOptions
import dev.hfps.reveal.ui.about.AboutContent
import dev.hfps.reveal.ui.about.PrivacyContent
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Settings (ADR 0028 E): the list's values and pages, side by side on a wide window; choices and texts applied from
 * their sheets; destructive actions confirmed in theirs; every page whole on the phone.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "en-w384dp-h832dp")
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
                    theme = ThemeMode.Dark,
                    version = "1.2.3",
                ),
                onBack = {},
                onEntry = { opened += it },
            )
        }
        compose.onNodeWithTag(SettingsEntry.SERVER.tag).assertExistsWithText("Home server")
        compose.onNodeWithTag(SettingsEntry.STORAGE.tag).assertExistsWithText("2.0 MB")
        compose.onNodeWithTag(SettingsEntry.APPEARANCE.tag).assertExistsWithText("Dark")
        compose.onNodeWithTag(SettingsEntry.ABOUT.tag).assertExistsWithText("1.2.3")
        val listed = SettingsEntry.entries.filter { it.parent == null }
        for (entry in listed) compose.onNodeWithTag(entry.tag).performScrollTo().performClick()
        assertThat(opened).containsExactlyElementsIn(listed).inOrder()
    }

    @Test
    fun theHubSaysNotPairedWithoutAServer() {
        show { SettingsContent(SettingsHubState(), {}, {}) }
        compose.onNodeWithTag(SettingsEntry.SERVER.tag).assertExistsWithText("Not paired")
    }

    @Test
    fun themeAndLanguageApplyOnTap() {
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
        // The chosen one again changes nothing (a language change recreates the activity).
        compose.onNodeWithTag(AppearanceTags.theme(ThemeMode.Dark)).performClick()
        compose.onNodeWithTag(AppearanceTags.theme(ThemeMode.Light)).performClick()
        compose.onNodeWithTag(AppearanceTags.LANGUAGE).assertExistsWithText("System").performClick()
        compose.onNodeWithTag(AppearanceTags.language(LanguageChoice.SYSTEM)).assertIsSelected()
        compose.onNodeWithTag(AppearanceTags.language(LanguageChoice.PORTUGUESE_BRAZIL)).performClick()
        compose.onNodeWithTag(AppearanceTags.language(LanguageChoice.SYSTEM)).assertDoesNotExist()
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
        val state = SyncUiState(account = account, status = SyncStatus(pending = 3))
        show { PhotoServerContent(state, SyncActions(onUnpair = { unpaired++ })) }
        compose.onNodeWithTag(SyncTags.UNPAIR).performScrollTo().performClick()
        compose.onNodeWithTag(SyncTags.UNPAIR_SHEET).assertExists()
        compose.onNodeWithText("3 changes have not gone up yet", substring = true).assertExists()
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
            )
        }
        compose.onNodeWithTag(SyncTags.PAIR_SHEET).assertExists()
        compose.onNodeWithTag(SyncTags.SWITCH_SERVER).performScrollTo().performClick()
        compose.waitUntil { compose.onAllNodes(hasTestTag(SyncTags.UNPAIR_SHEET)).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag(SyncTags.PAIR_SHEET).assertDoesNotExist()
        compose.onNodeWithTag(SyncTags.UNPAIR_CONFIRM).performClick()
        compose.waitForIdle()
        assertThat(switched).isEqualTo(1)
        assertThat(unpaired).isEqualTo(0)
    }

    /** The server screen with a pairing the test drives. */
    private fun pairing(paired: SyncAccount?, actions: SyncActions = SyncActions()): MutableState<PairingState> {
        val pairing = mutableStateOf<PairingState>(PairingState.Idle)
        show { PhotoServerContent(SyncUiState(paired, pairing = pairing.value), actions) }
        return pairing
    }

    @Test
    fun aFailedSwitchOfServerShowsItsProgressAndItsError() {
        val pairing = pairing(account)
        compose.onNodeWithTag(SyncTags.PAIR_AGAIN).performClick()
        pairing.value = PairingState.Failed(PairProblem.PAIRED_ELSEWHERE)
        compose.onNodeWithTag(SyncTags.SWITCH_SERVER).performScrollTo().performClick()
        compose.onNodeWithTag(SyncTags.UNPAIR_CONFIRM).performClick()
        pairing.value = PairingState.Working
        compose.onNodeWithTag(SyncTags.PAIR).assertExistsWithText("Pairing…")
        pairing.value = PairingState.Failed(PairProblem.UNREACHABLE)
        compose.onNodeWithTag(SyncTags.PAIR_ERROR).assertExistsWithText("did not answer")
    }

    @Test
    fun aPairingThatFailsAfterItsSheetWasClosedStillSaysWhy() {
        val pairing = pairing(null)
        compose.onNodeWithTag(SyncTags.PAIR_OPEN).performClick()
        pairing.value = PairingState.Working
        compose.onNode(keyIsDefined(SemanticsActions.Dismiss)).performSemanticsAction(SemanticsActions.Dismiss)
        compose.onNodeWithTag(SyncTags.PAIR_SHEET).assertDoesNotExist()
        compose.onNodeWithTag(SyncTags.PAIR_OPEN).assertExistsWithText("Pairing…")
        pairing.value = PairingState.Failed(PairProblem.INVALID_TOKEN)
        compose.onNodeWithTag(SyncTags.PAIR_ERROR).assertExistsWithText("expired")
    }

    @Test
    fun aPastedLinkSurvivesTheQuestionThatReplacesItsSheet() {
        val pairing = pairing(account)
        compose.onNodeWithTag(SyncTags.PAIR_AGAIN).performClick()
        compose.onNodeWithTag(SyncTags.LINK).performTextReplacement("revealsync://pair?x")
        pairing.value = PairingState.ConfirmKeyReuse("203.0.113.7")
        compose.onNodeWithTag(SyncTags.LINK).assertDoesNotExist()
        pairing.value = PairingState.Idle
        compose.onNodeWithTag(SyncTags.LINK).assertExistsWithText("revealsync://pair?x")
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
    fun wifiOnlyAppliesWhileEitherUploadIsOn() {
        val options = mutableStateOf(SyncOptions(originals = false))
        show { BackupSyncContent(BackupUiState(paired = true, options = options.value), BackupActions()) }
        compose.onNodeWithTag(SyncTags.HANDOFF_BACKUP).assertIsNotEnabled()
        // The edited photos follow it too.
        compose.onNodeWithTag(SyncTags.WIFI_ONLY).assertIsEnabled()
        options.value = SyncOptions(originals = false, editedPreviews = false)
        compose.onNodeWithTag(SyncTags.WIFI_ONLY).assertIsNotEnabled()
    }

    @Test
    fun theAuthorIsSavedFromItsSheetAndCancelKeepsIt() {
        val authors = mutableListOf<String>()
        show { EditingContent(true, author = "Ana", copyright = "", onBack = {}, onAuthor = { authors += it }) }
        compose.onNodeWithTag(EditingTags.COPYRIGHT).assertExistsWithText("Not set")
        compose.onNodeWithTag(EditingTags.AUTHOR).performClick()
        compose.onNodeWithTag(SettingsTags.FIELD).performTextReplacement("Bia")
        compose.onNodeWithText("Cancel").performClick()
        assertThat(authors).isEmpty()
        compose.onNodeWithTag(EditingTags.AUTHOR).performClick()
        compose.onNodeWithTag(SettingsTags.FIELD).performTextReplacement("Bia Example ")
        compose.onNodeWithTag(SettingsTags.SAVE).performClick()
        assertThat(authors).containsExactly("Bia Example")
    }

    @Test
    fun textTypedInASheetSurvivesRotationAndAChangeOfWindowSize() {
        val size = mutableStateOf(IntSize(384, 832))
        val window = object : WindowInfo {
            override val isWindowFocused = true
            override val containerSize get() = size.value
        }
        val saved = StateRestorationTester(compose)
        saved.setContent {
            CompositionLocalProvider(LocalWindowInfo provides window) {
                RevealTheme(darkTheme = false) { EditingContent(true, author = "Ana", copyright = "", onBack = {}) }
            }
        }
        compose.onNodeWithTag(EditingTags.AUTHOR).performClick()
        compose.onNodeWithTag(SettingsTags.FIELD).performTextReplacement("Bia")
        saved.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag(SettingsTags.FIELD).assertExistsWithText("Bia")
        // From the bottom sheet to the dialog of a wide window.
        size.value = IntSize(1200, 832)
        compose.onNodeWithTag(SettingsTags.FIELD).assertExistsWithText("Bia")
    }

    @Test
    fun emptyStoresAreNotListedButTheServersThumbnailsSayWhatTheyAre() {
        val usage = StorageUsage(mapOf(StorageKind.LIBRARY to 38_000_000L), keptPreviews = 0)
        show { StorageContent(StorageUiState(usage = usage), {}, {}, {}) }
        compose.onNodeWithTag(StorageTags.kind(StorageKind.THUMBNAILS)).assertDoesNotExist()
        compose.onNodeWithTag(StorageTags.kind(StorageKind.LIBRARY_THUMBNAILS)).performClick()
        compose.onNodeWithText("the grid works offline", substring = true).assertExists()
    }

    /** Settings in a window [width] wide; its pages are their names and a count that a tap raises. */
    private fun panes(width: State<Dp>, start: SettingsEntry?, onClose: () -> Unit) = show {
        Box(Modifier.requiredWidth(width.value)) {
            SettingsPanes(SettingsHubState(), onClose, start = start) { page, back, open ->
                var count by rememberSaveable { mutableIntStateOf(0) }
                Column {
                    Text("${page.name} $count", Modifier.clickable { count++ })
                    if (back != null) Text("back", Modifier.clickable { back() })
                    Text("open phone", Modifier.clickable { open(SettingsEntry.THIS_PHONE) })
                }
            }
        }
    }

    @Test
    fun aWideWindowShowsTheListNextToThePageAndNarrowingItLosesNothing() {
        val width = mutableStateOf(1000.dp)
        var closed = 0
        panes(width, start = null) { closed++ }
        compose.onNodeWithText("SERVER 0").assertExists()
        compose.onNodeWithText("back").assertDoesNotExist()
        compose.onNodeWithTag(SettingsEntry.SERVER.tag).assertIsSelected()
        // A page under another one: its parent stays selected, back returns to it.
        compose.onNodeWithText("open phone").performClick()
        compose.onNodeWithTag(SettingsEntry.SERVER.tag).assertIsSelected()
        compose.onNodeWithText("back").performClick()
        compose.onNodeWithTag(SettingsEntry.STORAGE.tag).performClick()
        compose.onNodeWithText("STORAGE 0").performClick()

        width.value = 400.dp
        compose.onNodeWithText("STORAGE 1").assertExists()
        compose.onNodeWithTag(SettingsTags.SCREEN).assertDoesNotExist()
        width.value = 1000.dp
        compose.onNodeWithText("STORAGE 1").assertExists()
        width.value = 400.dp
        compose.onNodeWithText("back").performClick()
        compose.onNodeWithTag(SettingsTags.SCREEN).assertExists()
        assertThat(closed).isEqualTo(0)
    }

    @Test
    fun narrowingKeepsThePageShownByDefault() {
        val width = mutableStateOf(1000.dp)
        panes(width, start = null) {}
        compose.onNodeWithText("SERVER 0").performClick()
        width.value = 400.dp
        compose.onNodeWithText("SERVER 1").assertExists()
        compose.onNodeWithText("back").performClick()
        compose.onNodeWithTag(SettingsTags.SCREEN).assertExists()
    }

    @Test
    fun afterADoorAPagePickedInTheListGoesBackToTheList() {
        val width = mutableStateOf(1000.dp)
        var closed = 0
        panes(width, start = SettingsLink.PAIR.page) { closed++ }
        compose.onNodeWithTag(SettingsEntry.STORAGE.tag).performClick()
        width.value = 400.dp
        compose.onNodeWithText("back").performClick()
        compose.onNodeWithTag(SettingsTags.SCREEN).assertExists()
        assertThat(closed).isEqualTo(0)
    }

    @Test
    fun aPageOpenedByADoorGoesBackOutOfSettings() {
        var closed = 0
        panes(mutableStateOf(384.dp), start = SettingsLink.PAIR.page) { closed++ }
        compose.onNodeWithText("open phone").performClick()
        compose.onNodeWithText("back").performClick()
        compose.onNodeWithText("SERVER 0").assertExists()
        assertThat(closed).isEqualTo(0)
        compose.onNodeWithText("back").performClick()
        assertThat(closed).isEqualTo(1)
    }

    /** Every page at its fullest, in the longer language, in what the bars of a 384 x 832 dp phone leave. */
    @Config(qualifiers = "pt-rBR-w384dp-h780dp-xhdpi")
    @Test
    fun everyPageFitsThePhoneWithoutScrolling() {
        val http = account.copy(url = "http://192.0.2.20:3471")
        val syncing = SyncStatus(problem = SyncProblem.UNAUTHORIZED, uploadsPending = 4, uploadBytesPending = 9_000_000)
        val pages = listOf<@Composable () -> Unit>(
            { SettingsContent(SettingsHubState(server = "Home server", status = syncing), {}, {}) },
            { PhotoServerContent(SyncUiState(http, syncing), SyncActions()) },
            { PhotoServerContent(SyncUiState(), SyncActions()) },
            { BackupSyncContent(BackupUiState(paired = true, status = syncing), BackupActions()) },
            { StorageContent(StorageUiState(usage = everyStore, freed = 1), {}, {}, {}) },
            { AppearanceContent(AppearanceUiState(), AppearanceActions()) },
            { EditingContent(true, author = "Ana Example", copyright = "© Ana Example", onBack = {}) },
            { AboutContent("0.11.0 (1100)", {}, {}) },
            { PrivacyContent({}) },
        )
        val shown = mutableIntStateOf(0)
        show { key(shown.intValue) { pages[shown.intValue]() } }
        for (i in pages.indices) {
            shown.intValue = i
            compose.waitForIdle()
            val scroll = compose.onNode(hasScrollAction()).fetchSemanticsNode()
                .config[SemanticsProperties.VerticalScrollAxisRange]
            assertWithMessage("page $i scrolls by").that(scroll.maxValue()).isEqualTo(0f)
        }
    }

    private val everyStore = StorageUsage(StorageKind.entries.associateWith { 5_000_000L }, keptPreviews = 0)

    private fun SemanticsNodeInteraction.assertExistsWithText(text: String) = assert(hasText(text, substring = true))
}
