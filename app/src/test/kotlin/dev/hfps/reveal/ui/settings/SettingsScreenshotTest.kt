package dev.hfps.reveal.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import dev.hfps.reveal.data.handoff.GalleryAccessState
import dev.hfps.reveal.data.storage.StorageKind
import dev.hfps.reveal.designsystem.theme.RevealTheme
import dev.hfps.reveal.feature.settings.SettingsEntry
import dev.hfps.reveal.feature.settings.SettingsHubState
import dev.hfps.reveal.feature.settings.SettingsPanes
import dev.hfps.reveal.feature.settings.appearance.AppearanceActions
import dev.hfps.reveal.feature.settings.appearance.AppearanceContent
import dev.hfps.reveal.feature.settings.appearance.AppearanceTags
import dev.hfps.reveal.feature.settings.appearance.AppearanceUiState
import dev.hfps.reveal.feature.settings.editing.EditingContent
import dev.hfps.reveal.feature.settings.editing.EditingTags
import dev.hfps.reveal.feature.settings.folders.BackupFolder
import dev.hfps.reveal.feature.settings.folders.FoldersAccessContent
import dev.hfps.reveal.feature.settings.folders.FoldersActions
import dev.hfps.reveal.feature.settings.folders.FoldersTags
import dev.hfps.reveal.feature.settings.folders.FoldersUiState
import dev.hfps.reveal.feature.settings.storage.StorageContent
import dev.hfps.reveal.feature.settings.storage.StorageTags
import dev.hfps.reveal.feature.settings.sync.BackupActions
import dev.hfps.reveal.feature.settings.sync.BackupSyncContent
import dev.hfps.reveal.feature.settings.sync.BackupTags
import dev.hfps.reveal.feature.settings.sync.BackupUiState
import dev.hfps.reveal.feature.settings.sync.PairingState
import dev.hfps.reveal.feature.settings.sync.PhotoServerContent
import dev.hfps.reveal.feature.settings.sync.SyncActions
import dev.hfps.reveal.feature.settings.sync.SyncTags
import dev.hfps.reveal.feature.settings.sync.SyncUiState
import dev.hfps.reveal.feature.settings.sync.ThisDeviceActions
import dev.hfps.reveal.feature.settings.sync.ThisDeviceContent
import dev.hfps.reveal.feature.settings.sync.ThisDeviceState
import dev.hfps.reveal.feature.settings.sync.ThisDeviceTags
import dev.hfps.reveal.sync.ClaimProblem
import dev.hfps.reveal.sync.SyncProblem
import dev.hfps.reveal.sync.SyncStatus
import dev.hfps.reveal.sync.account.SyncAccount
import dev.hfps.reveal.sync.account.SyncOptions
import dev.hfps.reveal.ui.about.AboutContent
import dev.hfps.reveal.ui.about.LicenceEntry
import dev.hfps.reveal.ui.about.LicencesContent
import dev.hfps.reveal.ui.about.PrivacyContent
import dev.hfps.reveal.ui.sync.DeviceSamples
import dev.hfps.reveal.ui.sync.PolishSamples
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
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
        version = "0.11.0",
    )
    val unpaired = hub.copy(server = null, status = SyncStatus())
    val server = SyncUiState(account = account, status = status, serverVersion = "0.15.0")
    val http = server.copy(account = account.copy(url = "http://192.0.2.20:3471"))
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
 * Settings goldens under `screenshots/settings/`: the list, every page and every sheet in pt-BR (the owner's language),
 * `<phone|tablet>_<page>_<light|dark>.png`. The phone is the owner's S24 Ultra in dp (384 x 832); the tablet is a
 * Galaxy Tab S9 (1495 x 934 dp), where the list is next to the page and sheets are centred dialogs. The whole screen is
 * captured, so sheets show over their page.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
abstract class SettingsScreenshotBase(private val device: String, private val dark: Boolean) {
    @get:Rule
    val composeRule = createComposeRule()

    private val now = SettingsSamples.NOW

    @Test fun hub() = page("settings", null) {}

    @Test fun hubNotPaired() = page("settings_unpaired", null, hub = SettingsSamples.unpaired) {}

    private fun server(name: String, state: SyncUiState = SettingsSamples.server, tap: String? = null) =
        page(name, SettingsEntry.SERVER, tap, hub(state.account != null)) {
            PhotoServerContent(state, SyncActions(onBack = it), now = now)
        }

    /** The list next to a page that is [paired] or not. */
    private fun hub(paired: Boolean) = if (paired) SettingsSamples.hub else SettingsSamples.unpaired

    @Test fun server() = server("server")

    @Test fun serverDetails() = server("server_details", tap = SyncTags.SERVER)

    @Test fun serverNotPaired() = server("server_unpaired", SyncUiState())

    @Test fun pairSheet() = server("server_pair", SyncUiState(), tap = SyncTags.PAIR_OPEN)

    @Test fun addressSheet() = server("server_address", SettingsSamples.http, tap = SyncTags.ADDRESS)

    @Test fun unpairSheet() = server(
        "server_unpair",
        SettingsSamples.server.copy(status = SettingsSamples.status.copy(pending = 3)),
        tap = SyncTags.UNPAIR,
    )

    @Test fun pairAgainSheet() = server("server_pair_again", tap = SyncTags.PAIR_AGAIN)

    @Test fun keyReuseSheet() = server(
        "server_key_reuse",
        SettingsSamples.server.copy(pairing = PairingState.ConfirmKeyReuse("203.0.113.7")),
    )

    @Test fun switchSheet() = server(
        "server_switch",
        SettingsSamples.server.copy(pairing = PairingState.ConfirmSwitch("Studio NAS", "Pixel 8")),
    )

    @Test fun samePhoneSheet() = server(
        "server_same_phone",
        SettingsSamples.server.copy(samePhone = DeviceSamples.samePhone),
    )

    private fun thisPhone(name: String, problem: ClaimProblem? = null, tap: String? = null) =
        page(name, SettingsEntry.THIS_PHONE, tap) {
            ThisDeviceContent(
                ThisDeviceState.Loaded(DeviceSamples.grouped, problem = problem),
                ThisDeviceActions(onBack = it),
            )
        }

    @Test fun thisDevice() = thisPhone("this_device")

    @Test fun thisDeviceDetails() = thisPhone("this_device_details", tap = ThisDeviceTags.DEVICE)

    @Test fun leaveSheet() = thisPhone("this_device_leave", tap = ThisDeviceTags.LEAVE)

    @Test fun joinSheet() = thisPhone("this_device_join", tap = ThisDeviceTags.candidate("h2"))

    @Test fun claimFailedSheet() = thisPhone("this_device_claim_failed", ClaimProblem.SAME_APP)

    private fun backup(name: String, state: BackupUiState = SettingsSamples.backup, tap: String? = null) =
        page(name, SettingsEntry.BACKUP, tap, hub(state.paired)) {
            BackupSyncContent(state, BackupActions(onBack = it))
        }

    @Test fun backup() = backup("backup")

    @Test fun backupWhat() = backup("backup_what", tap = BackupTags.WHAT)

    @Test fun backupNotPaired() = backup("backup_unpaired", BackupUiState())

    private fun folders(name: String, tap: String? = null) = page(name, SettingsEntry.FOLDERS, tap) {
        FoldersAccessContent(SettingsSamples.folders, FoldersActions(onBack = it))
    }

    @Test fun folders() = folders("folders")

    @Test fun folderMode() = folders("folders_mode", tap = FoldersTags.folder(2))

    @Test fun folderByHoard() = folders("folders_by_hoard", tap = FoldersTags.folder(1))

    @Test fun galleryAccess() = folders("folders_gallery", tap = FoldersTags.GALLERY)

    private fun storage(name: String, tap: String? = null) = page(name, SettingsEntry.STORAGE, tap) {
        StorageContent(PolishSamples.storage, it, {}, {})
    }

    @Test fun storage() = storage("storage")

    @Test fun storageStore() = storage("storage_library_thumbs", tap = StorageTags.kind(StorageKind.LIBRARY_THUMBNAILS))

    @Test fun clearCacheSheet() = storage("storage_clear", tap = StorageTags.CLEAR)

    private fun appearance(name: String, tap: String? = null) = page(name, SettingsEntry.APPEARANCE, tap) {
        AppearanceContent(
            AppearanceUiState(),
            AppearanceActions(onBack = it),
        )
    }

    @Test fun appearance() = appearance("appearance")

    @Test fun languageSheet() = appearance("appearance_language", tap = AppearanceTags.LANGUAGE)

    private fun editing(name: String, tap: String? = null) = page(name, SettingsEntry.EDITING, tap) {
        EditingContent(readEdits = true, author = "Ana Example", copyright = "", onBack = it)
    }

    @Test fun editing() = editing("editing")

    @Test fun readEditsSheet() = editing("editing_xmp", tap = EditingTags.XMP_READ)

    @Test fun authorSheet() = editing("editing_author", tap = EditingTags.AUTHOR)

    @Test fun about() = page("about", SettingsEntry.ABOUT) { AboutContent("0.11.0 (1100)", it, {}) }

    @Test fun privacy() = page("about_privacy", SettingsEntry.PRIVACY) { PrivacyContent(it) }

    @Test fun licences() = page(
        "about_licences",
        SettingsEntry.LICENCES,
    ) { LicencesContent(SettingsSamples.licences, it) }

    /** [entry]'s [content] (with its back) as Settings shows it on this window, after a tap on [tap]. */
    protected fun page(
        name: String,
        entry: SettingsEntry?,
        tap: String? = null,
        hub: SettingsHubState = SettingsSamples.hub,
        file: String = "${device}_${name}_${if (dark) "dark" else "light"}",
        fontScale: Float = 1f,
        content: @Composable ((() -> Unit)?) -> Unit,
    ) {
        RuntimeEnvironment.setFontScale(fontScale)
        composeRule.setContent {
            RevealTheme(darkTheme = dark) {
                SettingsPanes(hub, onClose = {}, start = entry) { shown, back, _ ->
                    if (entry == null) {
                        PhotoServerContent(
                            if (hub.server == null) SyncUiState() else SettingsSamples.server,
                            SyncActions(onBack = back),
                            now = now,
                        )
                    } else {
                        check(shown == entry)
                        content(back)
                    }
                }
            }
        }
        if (tap != null) composeRule.onNodeWithTag(tap).performScrollTo().performClick()
        composeRule.waitForIdle()
        shoot(file)
    }

    @OptIn(ExperimentalRoborazziApi::class)
    private fun shoot(file: String) = captureScreenRoboImage("src/test/screenshots/settings/$file.png")
}

private const val PHONE = "pt-rBR-w384dp-h832dp-xhdpi"
private const val TABLET = "pt-rBR-w1495dp-h934dp-mdpi"

@Config(sdk = [35], qualifiers = PHONE)
class SettingsPhoneLightScreenshotTest : SettingsScreenshotBase("phone", dark = false) {
    /** Back up originals off: what depends on it is disabled. */
    @Test
    fun backupOriginalsOff() = page("backup_originals_off", SettingsEntry.BACKUP) {
        BackupSyncContent(
            SettingsSamples.backup.copy(options = SyncOptions(originals = false)),
            BackupActions(onBack = it),
        )
    }

    /** The list in English (the other locale). */
    @Config(qualifiers = "en-w384dp-h832dp-xhdpi")
    @Test
    fun hubEnglish() = page("settings_en", null) {}

    @Test fun foldersNotPaired() = page("folders_unpaired", SettingsEntry.FOLDERS) {
        FoldersAccessContent(FoldersUiState(gallery = GalleryAccessState.FULL), FoldersActions(onBack = it))
    }

    /** A new address where the key is safe (https). */
    @Test fun keyReuseProtected() = page("server_key_reuse_https", SettingsEntry.SERVER) {
        PhotoServerContent(
            SettingsSamples.server.copy(pairing = PairingState.ConfirmKeyReuse("nas.example.org", protected = true)),
            SyncActions(onBack = it),
            now = SettingsSamples.NOW,
        )
    }

    @Test fun hubFont200() = page("settings", null, file = "phone_settings_light_font200", fontScale = 2f) {}

    @Test fun serverFont200() = page(
        "server",
        SettingsEntry.SERVER,
        file = "phone_server_light_font200",
        fontScale = 2f,
    ) {
        PhotoServerContent(SettingsSamples.server, SyncActions(onBack = it), now = SettingsSamples.NOW)
    }

    @Test fun appearanceFont200() =
        page("appearance", SettingsEntry.APPEARANCE, file = "phone_appearance_light_font200", fontScale = 2f) {
            AppearanceContent(AppearanceUiState(), AppearanceActions(onBack = it))
        }

    @Test fun clearCacheFont200() = page(
        "storage_clear",
        SettingsEntry.STORAGE,
        tap = StorageTags.CLEAR,
        file = "phone_storage_clear_light_font200",
        fontScale = 2f,
    ) { StorageContent(PolishSamples.storage, it, {}, {}) }
}

@Config(sdk = [35], qualifiers = PHONE)
class SettingsPhoneDarkScreenshotTest : SettingsScreenshotBase("phone", dark = true) {
    /** A sync running (Sync now disabled) after a problem, over plain HTTP: both sentences. */
    @Test
    fun serverSyncingWithProblem() = page("server_problem", SettingsEntry.SERVER) {
        PhotoServerContent(
            SettingsSamples.http.copy(
                status = SettingsSamples.status.copy(running = true, problem = SyncProblem.OFFLINE),
            ),
            SyncActions(onBack = it),
            now = SettingsSamples.NOW,
        )
    }

    @Test fun foldersOriginalsOff() = page("folders_originals_off", SettingsEntry.FOLDERS) {
        FoldersAccessContent(SettingsSamples.folders.copy(originals = false), FoldersActions(onBack = it))
    }

    @Test fun storageFreed() = page("storage_freed", SettingsEntry.STORAGE) {
        StorageContent(PolishSamples.storage.copy(freed = 1_336_000_000), it, {}, {})
    }
}

@Config(sdk = [35], qualifiers = TABLET)
class SettingsTabletLightScreenshotTest : SettingsScreenshotBase("tablet", dark = false)

@Config(sdk = [35], qualifiers = TABLET)
class SettingsTabletDarkScreenshotTest : SettingsScreenshotBase("tablet", dark = true)
