package dev.hfps.reveal.ui.library

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import dev.hfps.image.format.PhotoMetadata
import dev.hfps.image.tiff.Rational
import dev.hfps.reveal.data.db.PhotoEntity
import dev.hfps.reveal.data.handoff.ServerIssue
import dev.hfps.reveal.data.library.DetailFile
import dev.hfps.reveal.data.library.OriginalPlace
import dev.hfps.reveal.data.library.PhotoDetail
import dev.hfps.reveal.data.library.XmpExportScope
import dev.hfps.reveal.data.model.DateFilter
import dev.hfps.reveal.data.model.FileRole
import dev.hfps.reveal.data.model.PhotoFormat
import dev.hfps.reveal.data.model.SourceState
import dev.hfps.reveal.data.preset.GroupKind
import dev.hfps.reveal.data.preset.LibraryGroup
import dev.hfps.reveal.data.preset.LibraryPreset
import dev.hfps.reveal.data.preset.PresetLibrary
import dev.hfps.reveal.data.preset.PresetOrigin
import dev.hfps.reveal.data.thumb.DisplayImage
import dev.hfps.reveal.data.thumb.RegionSource
import dev.hfps.reveal.designsystem.theme.EditorTheme
import dev.hfps.reveal.designsystem.theme.RevealTheme
import dev.hfps.reveal.feature.library.AddFolderBackupSheet
import dev.hfps.reveal.feature.library.ConflictChoice
import dev.hfps.reveal.feature.library.ConflictSheet
import dev.hfps.reveal.feature.library.ConflictTags
import dev.hfps.reveal.feature.library.DateRangeSheet
import dev.hfps.reveal.feature.library.DeleteFromServerSheet
import dev.hfps.reveal.feature.library.FilterSheet
import dev.hfps.reveal.feature.library.ForgetPrompt
import dev.hfps.reveal.feature.library.ForgetSheet
import dev.hfps.reveal.feature.library.GalleryAccessSheet
import dev.hfps.reveal.feature.library.GalleryOffer
import dev.hfps.reveal.feature.library.GoToDateSheet
import dev.hfps.reveal.feature.library.HandoffServerSheet
import dev.hfps.reveal.feature.library.LibraryActions
import dev.hfps.reveal.feature.library.LibraryContent
import dev.hfps.reveal.feature.library.LibraryTags
import dev.hfps.reveal.feature.library.PasteEditsSheet
import dev.hfps.reveal.feature.library.RemoveFolderSheet
import dev.hfps.reveal.feature.library.RemovePhotosSheet
import dev.hfps.reveal.feature.library.RemovePrompt
import dev.hfps.reveal.feature.library.UnavailableReason
import dev.hfps.reveal.feature.library.UnavailableSheet
import dev.hfps.reveal.feature.library.presets.ApplyPresetSheet
import dev.hfps.reveal.feature.library.rememberDateLabels
import dev.hfps.reveal.feature.library.viewer.InfoSheet
import dev.hfps.reveal.feature.library.viewer.VersionsActions
import dev.hfps.reveal.feature.library.viewer.VersionsSheet
import dev.hfps.reveal.feature.library.viewer.ViewerPages
import dev.hfps.reveal.feature.library.xmpexport.XmpExportSheet
import dev.hfps.reveal.pipeline.preset.Preset
import dev.hfps.reveal.pipeline.preset.PresetPatch
import dev.hfps.reveal.pipeline.recipe.Colour
import dev.hfps.reveal.pipeline.recipe.Geometry
import dev.hfps.reveal.pipeline.recipe.Light
import dev.hfps.reveal.pipeline.recipe.Recipe
import dev.hfps.reveal.pipeline.recipe.RecipePaste
import dev.hfps.reveal.sync.engine.ConflictPair
import dev.hfps.reveal.sync.engine.ConflictSide
import java.time.LocalDate
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** What the library's and the viewer's sheets show in goldens and tests. */
internal object SheetSamples {
    /** The local wall clock, so that the sheet writes the same time on every machine. */
    private val edited = java.util.Calendar.getInstance().apply {
        clear()
        set(2026, java.util.Calendar.NOVEMBER, 11, 9, 41)
    }.timeInMillis

    val conflict = ConflictChoice(
        "DSC07693.ARW",
        ConflictPair(
            7,
            ConflictSide(106, "", edited, 1, copy = false),
            ConflictSide(902, "Galaxy Tab S9 Ultra", edited + 3_600_000, 2, copy = true),
        ),
    )

    val copied = Recipe(
        light = Light(exposureEv = 0.7f, shadows = 35f),
        colour = Colour(vibrance = 20f),
        geometry = Geometry(angle = 1.5f),
    )

    val presets: PresetLibrary = PresetLibrary(
        listOf(
            group(1, "Retrato", GroupKind.BUILT_IN, "Pele suave", "Luz de janela", "Fim de tarde"),
            group(2, "", GroupKind.USER, "Praia", "Estúdio, fundo cinza", "Show, luz azul e magenta muito forte"),
        ),
    )

    private fun group(n: Int, name: String, kind: GroupKind, vararg presets: String) = LibraryGroup(
        uuid = "group-$n",
        rowId = null,
        name = name,
        kind = kind,
        presets = presets.mapIndexed { i, preset ->
            LibraryPreset(
                Preset("00000000-0000-4000-8000-0000000000$n$i", preset, PresetPatch.EMPTY),
                rowId = null,
                groupUuid = "group-$n",
                origin = PresetOrigin.USER,
                favourite = i == 1 && n == 1,
            )
        },
    )

    private val metadata = PhotoMetadata(
        make = "SONY",
        model = "ZV-E10",
        lens = "E PZ 16-50mm F3.5-5.6 OSS",
        captureTime = "2026:08:07 18:42:09",
        exposureTime = Rational(1, 250),
        fNumber = 5.6,
        iso = 200,
        focalLength = 35.0,
        focalLength35 = 52,
        width = 6000,
        height = 4000,
    )

    /** A pair with everything its camera writes ([full]), or a scan that says nothing about itself. */
    fun pages(full: Boolean = true) = object : ViewerPages {
        override suspend fun display(id: Long, versionId: Long, longEdge: Int): DisplayImage? = null

        override suspend fun developed(id: Long, versionId: Long, longEdge: Int) = null

        override suspend fun region(id: Long): RegionSource? = null

        override suspend fun detail(id: Long) = PhotoDetail(
            photo = PhotoEntity(
                id = id,
                sourceId = 1,
                folder = "",
                folderDocumentId = "",
                stemKey = "",
                name = "",
                format = PhotoFormat.JPEG,
                hasRaw = full,
                sortTime = 0,
                addedAt = 0,
                rating = if (full) 3 else 0,
            ),
            versionId = 1,
            sourceState = SourceState.AVAILABLE,
            files = if (full) {
                listOf(file("DSC07699.ARW", 24_600_000), file("DSC07699.JPG", 7_900_000))
            } else {
                listOf(file("digitalizado-do-album-da-familia-1987-01.jpg", 1_200_000))
            },
        )

        private fun file(name: String, size: Long) = DetailFile(name, size, FileRole.RENDERED, Uri.EMPTY, name)

        override suspend fun metadata(detail: PhotoDetail) = metadata.takeIf { full }

        override suspend fun originalPlace(id: Long) =
            if (full) OriginalPlace.DEVICE_AND_SERVER else OriginalPlace.HANDOFF_PREVIEW
    }
}

/**
 * Every sheet of the library and the viewer (ADR 0028 B) over its screen, as `screenshots/library/<phone|tablet>_sheet_
 * <name>_<light|dark>.png` in pt-BR, and each on a phone at 200 % font. The whole screen is captured: a sheet is a
 * window of its own.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
abstract class LibrarySheetScreenshotBase(
    private val device: String,
    private val dark: Boolean,
    private val fontScale: Float = 1f,
) {
    @get:Rule
    val composeRule = createComposeRule()

    @OptIn(ExperimentalRoborazziApi::class)
    private fun sheet(name: String, tap: String? = null, viewer: Boolean = false, content: @Composable () -> Unit) {
        RuntimeEnvironment.setFontScale(fontScale)
        composeRule.setContent {
            if (viewer) {
                EditorTheme { ViewerSample(content = content) }
            } else {
                RevealTheme(darkTheme = dark) {
                    LibraryContent(LibrarySamples.grid(), LibraryActions(), LibrarySamples.thumbnails)
                    content()
                }
            }
        }
        composeRule.waitForIdle()
        if (tap != null) {
            composeRule.onNodeWithTag(tap).performScrollTo().performClick()
            composeRule.waitForIdle()
        }
        val theme = if (fontScale > 1f) {
            "font200"
        } else if (dark) {
            "dark"
        } else {
            "light"
        }
        captureScreenRoboImage("src/test/screenshots/library/${device}_sheet_${name}_$theme.png")
    }

    /** The viewer is dark in either theme: its sheets have one golden per device. */
    private fun viewerSheet(name: String, content: @Composable () -> Unit) {
        assumeTrue(dark || fontScale > 1f)
        sheet(name, viewer = true, content = content)
    }

    private fun phoneSheet(name: String, content: @Composable () -> Unit) {
        assumeTrue(device == "phone")
        viewerSheet(name, content)
    }

    @Test fun filters() = sheet("filters") {
        FilterSheet(
            LibrarySamples.dated(query = LibrarySamples.datedQuery)
                .copy(paired = true, counts = LibrarySamples.counts.copy(inTrash = 3)),
            LibraryActions(),
        )
    }

    @Test fun goToDate() = sheet("go_to_date") {
        val index = checkNotNull(LibrarySamples.dated().dateIndex)
        GoToDateSheet(index, index.months[2], rememberDateLabels(), onPick = {}, onDismiss = {})
    }

    @Test fun dateRange() = sheet("date_range") {
        val range = DateFilter.Range(LocalDate.of(2026, 8, 7), LocalDate.of(2026, 8, 16))
        DateRangeSheet(onApply = {}, onDismiss = {}, selected = range)
    }

    @Test fun folderBackup() = sheet("folder_backup") { AddFolderBackupSheet(onChoose = {}, onDismiss = {}) }

    @Test fun removeFolder() = sheet("remove_folder") {
        RemoveFolderSheet(RemovePrompt(1, "2026-08-07 Beach day", server = true, edited = 0), {}, {})
    }

    @Test fun deleteFromServer() = sheet("delete_from_server") { DeleteFromServerSheet(3, {}, {}) }

    @Test fun exportXmp() = xmp("export_xmp", XmpExportScope(24, true, emptyList()))

    @Test fun exportXmpPick() = xmp("export_xmp_pick", XmpExportScope(8, false, listOf(3L to "Shoot 2026")), true)

    private fun xmp(name: String, scope: XmpExportScope, wrongFolder: Boolean = false) =
        sheet(name) { XmpExportSheet(scope, {}, {}, {}, {}, wrongFolder = wrongFolder) }

    @Test fun paste() = sheet("paste") {
        PasteEditsSheet(SheetSamples.copied, RecipePaste.DEFAULT_GROUPS, 4, LibraryActions())
    }

    @Test fun preset() = sheet(
        "preset",
        tap = LibraryTags.preset("00000000-0000-4000-8000-000000000020"),
    ) { ApplyPresetSheet(SheetSamples.presets, 4, onApply = { _, _ -> }, onDismiss = {}) }

    @Test fun unavailable() = sheet("unavailable") {
        UnavailableSheet(LibrarySamples.unavailableInfo.copy(gallery = true), {}, {}, {}, {}, {})
    }

    @Test fun forget() = sheet("forget") { ForgetSheet(ForgetPrompt(listOf(1, 2, 3), edited = 1), {}, {}) }

    /** Folder and Server photos are only hidden. */
    @Test fun forgetHidden() =
        sheet("forget_hidden") { ForgetSheet(ForgetPrompt(listOf(1, 2), edited = 1, sent = 0), {}, {}) }

    @Test fun removePhotos() = sheet("remove_photos") { RemovePhotosSheet(4, {}, {}) }

    @Test fun conflict() = sheet("conflict", tap = ConflictTags.KEEP_COPY) {
        ConflictSheet(
            SheetSamples.conflict,
            thumbnail = { LibrarySamples.thumbnails.cached(LibrarySamples.rows[if (it.copy) 1 else 0]) },
            onKeep = {},
            onDismiss = {},
        )
    }

    @Test fun galleryAccess() = sheet("gallery_access") { GalleryAccessSheet(GalleryOffer.HOARD, true, {}, {}) }

    @Test fun handoffNotPaired() = handoff("handoff_not_paired", ServerIssue.NotPaired(12))

    @Test fun handoffOther() = handoff("handoff_other", ServerIssue.OtherServer("Home NAS", 3), 2)

    @Test fun handoffUnreachable() = handoff("handoff_unreachable", ServerIssue.Unreachable(4))

    @Test fun handoffMissing() = handoff("handoff_missing", null, 3)

    private fun handoff(name: String, issue: ServerIssue?, notFound: Int = 0) = sheet(name) {
        HandoffServerSheet(issue, notFound, onPair = {}, onDismiss = {}, serverName = "Home NAS")
    }

    @Test fun versions() = viewerSheet("versions") { VersionsSheet(LibrarySamples.versions, VersionsActions()) }

    /** On a tablet the information is a panel: `tablet_viewer_info`. */
    @Test fun info() = phoneSheet("info") { InfoSheet(2, SheetSamples.pages(), onDismiss = {}) }

    @Test fun infoOfAScan() = phoneSheet("info_scan") { InfoSheet(2, SheetSamples.pages(full = false), onDismiss = {}) }

    /** The other reasons and offers differ only in their text. */
    @Test fun unavailableOnTheServer() = sheet("unavailable_server") {
        UnavailableSheet(
            LibrarySamples.unavailableInfo.copy(
                reason = UnavailableReason.SERVER,
                appLabel = null,
                appLaunch = null,
            ),
            {},
            {},
            {},
            {},
            {},
        )
    }
}

internal const val PHONE = "pt-rBR-w384dp-h832dp-xhdpi"
internal const val TABLET = "pt-rBR-w1495dp-h934dp-mdpi"

@Config(sdk = [35], qualifiers = PHONE)
class PhoneLightLibrarySheetScreenshotTest : LibrarySheetScreenshotBase("phone", dark = false)

@Config(sdk = [35], qualifiers = PHONE)
class PhoneDarkLibrarySheetScreenshotTest : LibrarySheetScreenshotBase("phone", dark = true)

@Config(sdk = [35], qualifiers = PHONE)
class PhoneFont200LibrarySheetScreenshotTest : LibrarySheetScreenshotBase("phone", dark = false, fontScale = 2f)

@Config(sdk = [35], qualifiers = TABLET)
class TabletLightLibrarySheetScreenshotTest : LibrarySheetScreenshotBase("tablet", dark = false)

@Config(sdk = [35], qualifiers = TABLET)
class TabletDarkLibrarySheetScreenshotTest : LibrarySheetScreenshotBase("tablet", dark = true)
