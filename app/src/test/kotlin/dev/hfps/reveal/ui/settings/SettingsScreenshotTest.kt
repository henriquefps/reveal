package dev.hfps.reveal.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import dev.hfps.reveal.data.handoff.GalleryAccessState
import dev.hfps.reveal.designsystem.theme.RevealTheme
import dev.hfps.reveal.designsystem.theme.ThemeMode
import dev.hfps.reveal.feature.settings.SettingsContent
import dev.hfps.reveal.feature.settings.SettingsHubState
import dev.hfps.reveal.feature.settings.appearance.AppearanceActions
import dev.hfps.reveal.feature.settings.appearance.AppearanceContent
import dev.hfps.reveal.feature.settings.appearance.AppearanceUiState
import dev.hfps.reveal.feature.settings.appearance.LanguageChoice
import dev.hfps.reveal.feature.settings.editing.EditingContent
import dev.hfps.reveal.feature.settings.folders.BackupFolder
import dev.hfps.reveal.feature.settings.folders.FoldersAccessContent
import dev.hfps.reveal.feature.settings.folders.FoldersActions
import dev.hfps.reveal.feature.settings.folders.FoldersUiState
import dev.hfps.reveal.feature.settings.storage.StorageContent
import dev.hfps.reveal.feature.settings.sync.BackupActions
import dev.hfps.reveal.feature.settings.sync.BackupSyncContent
import dev.hfps.reveal.feature.settings.sync.BackupUiState
import dev.hfps.reveal.feature.settings.sync.PairingState
import dev.hfps.reveal.feature.settings.sync.PhotoServerContent
import dev.hfps.reveal.feature.settings.sync.SyncActions
import dev.hfps.reveal.feature.settings.sync.SyncUiState
import dev.hfps.reveal.feature.settings.sync.ThisDeviceActions
import dev.hfps.reveal.feature.settings.sync.ThisDeviceContent
import dev.hfps.reveal.feature.settings.sync.ThisDeviceState
import dev.hfps.reveal.sync.ClaimProblem
import dev.hfps.reveal.sync.SyncProblem
import dev.hfps.reveal.sync.SyncStatus
import dev.hfps.reveal.sync.account.SyncAccount
import dev.hfps.reveal.sync.account.SyncOptions
import dev.hfps.reveal.ui.about.AboutContent
import dev.hfps.reveal.ui.about.LicenceEntry
import dev.hfps.reveal.ui.sync.DeviceSamples
import dev.hfps.reveal.ui.sync.PolishSamples
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Fictional server, folders and people for the settings goldens. */
internal object SettingsSamples {
    const val NOW = 1_762_851_600_000L
    val account = SyncAccount("https://photos.example.org", "858e1b9d", "Home server", "d1", NOW - 86_400_000)
    val status = SyncStatus(
        lastSyncAt = NOW - 120_000,
        uploadsPending = 4,
        uploadBytesPending = 96_000_000,
        uploadedBytes = 1_850_000_000,
        serverPhotos = 2481,
    )
    val hub = SettingsHubState(
        server = "Home server",
        status = status,
        storageBytes = 2_278_000_000,
    )
    val server = SyncUiState(account = account, status = status)
    val backup = BackupUiState(paired = true, options = SyncOptions(), status = status, handoffBackup = false)
    val folders = FoldersUiState(
        paired = true,
        originals = true,
        folders = listOf(
            BackupFolder(1, "Camera", backup = true, coveredByHoard = true),
            BackupFolder(2, "Beach day", backup = false),
            BackupFolder(3, "Studio", backup = true),
        ),
        gallery = GalleryAccessState.PARTIAL,
    )
    val licences = listOf(
        LicenceEntry("LibRaw 0.22.3", "LGPL-2.1 (chosen from LGPL-2.1 / CDDL-1.0)"),
        LicenceEntry("lensfun lens database (converted, commit 52cf1a7)", "CC BY-SA 3.0"),
        LicenceEntry("MediaPipe BlazeFace face detection model", "Apache-2.0"),
        LicenceEntry("Inter 4.1, Rasmus Andersson", "SIL Open Font License 1.1"),
        LicenceEntry("Phosphor Icons 2.1.1", "MIT"),
    )
}

/**
 * Settings goldens under `screenshots/settings/`: the hub, every screen and every confirmation sheet in pt-BR (the
 * owner's language), `<phone|tablet>_<screen>_<light|dark>.png`. The phone is the owner's S24 Ultra in dp (384 dp
 * wide), taller than the screen so a whole page fits; the tablet is a Galaxy Tab S9 (1495 x 934 dp), where sheets are
 * centred dialogs. The whole screen is captured, so sheets and dialogs show over their page.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
abstract class SettingsScreenshotBase(private val device: String, private val dark: Boolean) {
    @get:Rule
    val composeRule = createComposeRule()

    private val now = SettingsSamples.NOW

    @Test fun hub() = shot("settings") { SettingsContent(SettingsSamples.hub, {}, {}) }

    @Test fun hubNotPaired() = shot("settings_unpaired") { SettingsContent(SettingsHubState(), {}, {}) }

    @Test fun server() = shot("server") { PhotoServerContent(SettingsSamples.server, SyncActions(), now = now) }

    @Test fun serverNotPaired() = shot("server_unpaired") {
        PhotoServerContent(SyncUiState(), SyncActions(), now = now)
    }

    @Test fun unpairSheet() = shot("server_unpair") {
        PhotoServerContent(SettingsSamples.server, SyncActions(), now = now, confirmUnpair = true)
    }

    @Test fun pairAgainSheet() = shot("server_pair_again") {
        PhotoServerContent(SettingsSamples.server, SyncActions(), now = now, pairAgainOpen = true)
    }

    @Test fun keyReuseSheet() = shot("server_key_reuse") {
        PhotoServerContent(
            SettingsSamples.server.copy(pairing = PairingState.ConfirmKeyReuse("203.0.113.7")),
            SyncActions(),
            now = now,
        )
    }

    @Test fun switchSheet() = shot("server_switch") {
        PhotoServerContent(
            SettingsSamples.server.copy(pairing = PairingState.ConfirmSwitch("Studio NAS", "Pixel 8")),
            SyncActions(),
            now = now,
        )
    }

    @Test fun samePhoneSheet() = shot("server_same_phone") {
        PhotoServerContent(SettingsSamples.server.copy(samePhone = DeviceSamples.samePhone), SyncActions(), now = now)
    }

    @Test fun thisDevice() = shot("this_device") {
        ThisDeviceContent(ThisDeviceState.Loaded(DeviceSamples.grouped), ThisDeviceActions())
    }

    @Test fun claimFailedSheet() = shot("this_device_claim_failed") {
        ThisDeviceContent(
            ThisDeviceState.Loaded(DeviceSamples.grouped, problem = ClaimProblem.SAME_APP),
            ThisDeviceActions(),
        )
    }

    @Test fun backup() = shot("backup") { BackupSyncContent(SettingsSamples.backup, BackupActions()) }

    @Test fun backupNotPaired() = shot("backup_unpaired") { BackupSyncContent(BackupUiState(), BackupActions()) }

    @Test fun folders() = shot("folders") { FoldersAccessContent(SettingsSamples.folders, FoldersActions()) }

    @Test fun storage() = shot("storage") { StorageContent(PolishSamples.storage, {}, {}, {}) }

    @Test fun clearCacheSheet() = shot("storage_clear") {
        StorageContent(PolishSamples.storage, {}, {}, {}, confirmClear = true)
    }

    @Test fun appearance() = shot("appearance") {
        AppearanceContent(AppearanceUiState(ThemeMode.Dark, LanguageChoice.SYSTEM), AppearanceActions())
    }

    @Test fun editing() = shot("editing") {
        EditingContent(readEdits = true, author = "Ana Example", copyright = "© 2026 Ana Example", onBack = {})
    }

    @Test fun about() = shot("about") {
        AboutContent(version = "0.11.0 (1100)", licences = SettingsSamples.licences, onBack = {})
    }

    protected fun shot(name: String, content: @Composable () -> Unit) =
        shoot("${device}_${name}_${if (dark) "dark" else "light"}", content)

    @OptIn(ExperimentalRoborazziApi::class)
    protected fun shoot(file: String, content: @Composable () -> Unit) {
        composeRule.setContent { RevealTheme(darkTheme = dark) { content() } }
        composeRule.waitForIdle()
        captureScreenRoboImage("src/test/screenshots/settings/$file.png")
    }
}

private const val PHONE = "pt-rBR-w384dp-h1200dp-xhdpi"
private const val TABLET = "pt-rBR-w1495dp-h934dp-mdpi"

@Config(sdk = [35], qualifiers = PHONE)
class SettingsPhoneLightScreenshotTest : SettingsScreenshotBase("phone", dark = false) {
    /** Back up originals off: the switches that depend on it are disabled. */
    @Test
    fun backupOriginalsOff() = shoot("phone_backup_originals_off_light") {
        BackupSyncContent(
            SettingsSamples.backup.copy(options = SyncOptions(originals = false)),
            BackupActions(),
        )
    }

    /** The hub in English (the other locale). */
    @Config(qualifiers = "en-w384dp-h1200dp-xhdpi")
    @Test
    fun hubEnglish() = shoot("phone_settings_en_light") {
        SettingsContent(SettingsSamples.hub, {}, {})
    }

    @Test fun foldersNotPaired() = shoot("phone_folders_unpaired_light") {
        FoldersAccessContent(FoldersUiState(gallery = GalleryAccessState.FULL), FoldersActions())
    }
}

@Config(sdk = [35], qualifiers = PHONE)
class SettingsPhoneDarkScreenshotTest : SettingsScreenshotBase("phone", dark = true) {
    /** A sync running (Sync now disabled) after a problem (the status row's warning icon). */
    @Test
    fun serverSyncingWithProblem() = shoot("phone_server_problem_dark") {
        PhotoServerContent(
            SettingsSamples.server.copy(
                account = SettingsSamples.account.copy(url = "http://192.168.1.20:3471"),
                status = SettingsSamples.status.copy(running = true, problem = SyncProblem.OFFLINE),
            ),
            SyncActions(),
            now = SettingsSamples.NOW,
        )
    }

    @Test fun foldersOriginalsOff() = shoot("phone_folders_originals_off_dark") {
        FoldersAccessContent(SettingsSamples.folders.copy(originals = false), FoldersActions())
    }

    @Test fun storageFreed() = shoot("phone_storage_freed_dark") {
        StorageContent(PolishSamples.storage.copy(freed = 1_336_000_000), {}, {}, {})
    }
}

@Config(sdk = [35], qualifiers = TABLET)
class SettingsTabletLightScreenshotTest : SettingsScreenshotBase("tablet", dark = false)

@Config(sdk = [35], qualifiers = TABLET)
class SettingsTabletDarkScreenshotTest : SettingsScreenshotBase("tablet", dark = true)
