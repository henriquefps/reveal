package dev.hfps.reveal.ui.sync

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import dev.hfps.reveal.data.db.PhotoRow
import dev.hfps.reveal.data.model.PhotoQuery
import dev.hfps.reveal.designsystem.theme.RevealTheme
import dev.hfps.reveal.feature.library.LibraryActions
import dev.hfps.reveal.feature.library.LibraryContent
import dev.hfps.reveal.feature.library.buildGridEntries
import dev.hfps.reveal.feature.settings.sync.PairingState
import dev.hfps.reveal.feature.settings.sync.PhotoServerContent
import dev.hfps.reveal.feature.settings.sync.SyncActions
import dev.hfps.reveal.feature.settings.sync.SyncTags
import dev.hfps.reveal.feature.settings.sync.SyncUiState
import dev.hfps.reveal.sync.PairProblem
import dev.hfps.reveal.sync.SyncProblem
import dev.hfps.reveal.sync.SyncStatus
import dev.hfps.reveal.sync.account.SyncAccount
import dev.hfps.reveal.ui.library.LibrarySamples
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Sync goldens (ADR 0018) under `screenshots/sync/`: Settings -> Photo server unpaired, paired and with a problem, its
 * dialogs, and the library's Server entry with cloud badges and a conflict copy. Fictional server and folder names.
 * The other settings screens: `SettingsScreenshotTest`.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w390dp-h1100dp-xhdpi")
class SyncScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val now = 1_762_851_600_000L
    private val account = SyncAccount("https://photos.example.org", "858e1b9d", "Home server", "d1", now - 86_400_000)
    private val paired = SyncUiState(
        account = account,
        status = SyncStatus(
            lastSyncAt = now - 120_000,
            pending = 3,
            uploadsPending = 4,
            uploadBytesPending = 96_000_000,
            uploadedBytes = 1_850_000_000,
            serverPhotos = 2481,
        ),
    )

    @Test fun pairFailed() = shootScreen("phone_pair_failed_dark", tap = SyncTags.PAIR_OPEN) {
        RevealTheme(darkTheme = true) {
            PhotoServerContent(
                SyncUiState(pairing = PairingState.Failed(PairProblem.INVALID_TOKEN)),
                SyncActions(),
                now = now,
            )
        }
    }

    @Test fun pairedProblemDark() = shoot("phone_paired_problem_dark") {
        RevealTheme(darkTheme = true) {
            PhotoServerContent(
                paired.copy(status = paired.status.copy(problem = SyncProblem.OFFLINE)),
                SyncActions(),
                now = now,
            )
        }
    }

    @Test fun pairedElsewhereLight() = shootScreen("phone_paired_elsewhere_light", tap = SyncTags.PAIR_AGAIN) {
        RevealTheme(darkTheme = false) {
            PhotoServerContent(
                paired.copy(pairing = PairingState.Failed(PairProblem.PAIRED_ELSEWHERE)),
                SyncActions(),
                now = now,
            )
        }
    }

    @Test fun serverGrid() = shoot("phone_library_server_light") {
        val rows: List<PhotoRow> = LibrarySamples.rows.take(9).mapIndexed { i, row ->
            row.copy(remote = true, cloudOriginal = i % 3 != 2, cloudPreview = true)
        } + LibrarySamples.rows[1].copy(
            remote = true,
            cloudOriginal = true,
            versionId = 999,
            versionPosition = 1,
            conflict = true,
            copyDevice = "Tablet",
        )
        val sorted = rows.sortedWith(compareByDescending<PhotoRow> { it.sortTime }.thenBy { it.versionPosition })
        val query = PhotoQuery.SERVER_ONLY
        val state = LibrarySamples.grid(query, paired = true).copy(
            entries = buildGridEntries(sorted, query),
            photoCount = sorted.size,
        )
        RevealTheme(darkTheme = false) { LibraryContent(state, LibraryActions(), LibrarySamples.thumbnails) }
    }

    @Test fun backedUpGrid() = shoot("phone_library_backed_up_dark") {
        val rows = LibrarySamples.rows.take(12).mapIndexed { i, row -> row.copy(cloudOriginal = i % 2 == 0) }
        val state = LibrarySamples.grid(PhotoQuery.ofSource(1), paired = true).copy(
            entries = buildGridEntries(rows, PhotoQuery.ofSource(1)),
            photoCount = rows.size,
        )
        RevealTheme(darkTheme = true) { LibraryContent(state, LibraryActions(), LibrarySamples.thumbnails) }
    }

    /** With the sheet that [tap] opens: the whole screen (the sheet is its own window). */
    @OptIn(ExperimentalRoborazziApi::class)
    private fun shootScreen(name: String, tap: String, content: @Composable () -> Unit) {
        composeRule.setContent(content)
        composeRule.onNodeWithTag(tap).performClick()
        composeRule.waitForIdle()
        captureScreenRoboImage("src/test/screenshots/sync/$name.png")
    }

    private fun shoot(name: String, content: @Composable () -> Unit) {
        composeRule.setContent(content)
        composeRule.onRoot().captureRoboImage("src/test/screenshots/sync/$name.png")
    }
}
