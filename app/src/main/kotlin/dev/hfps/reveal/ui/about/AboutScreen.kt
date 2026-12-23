package dev.hfps.reveal.ui.about

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.hfps.reveal.BuildConfig
import dev.hfps.reveal.R
import dev.hfps.reveal.designsystem.components.HfpsBottomSheet
import dev.hfps.reveal.designsystem.components.HfpsGroup
import dev.hfps.reveal.designsystem.components.HfpsIntro
import dev.hfps.reveal.designsystem.components.HfpsListRow
import dev.hfps.reveal.designsystem.components.RowMark
import dev.hfps.reveal.feature.settings.SettingsEntry
import dev.hfps.reveal.feature.settings.SettingsPage

/**
 * Settings -> About and the pages under it (no network): the version and Reveal's own licence; [SettingsEntry.PRIVACY],
 * what Reveal does with photos and the network (docs/privacy.md, short); [SettingsEntry.LICENCES], every third-party
 * component shipped in the app with its licence (docs/licences.md).
 */
@Composable
fun AboutPages(
    page: SettingsEntry,
    onBack: (() -> Unit)?,
    onOpen: (SettingsEntry) -> Unit,
    modifier: Modifier = Modifier,
) {
    when (page) {
        SettingsEntry.PRIVACY -> PrivacyContent(onBack, modifier)

        SettingsEntry.LICENCES ->
            LicencesContent(parseLicences(stringArrayResource(R.array.about_licences)), onBack, modifier)

        else -> AboutContent(
            AboutVersion.of(BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE.toLong(), BuildConfig.BUILD_TYPE),
            onBack,
            onOpen,
            modifier,
        )
    }
}

/** Test tags of About (its rows to Privacy and the licences are tagged with their [SettingsEntry.tag]). */
object AboutTags {
    const val SCREEN = "about_screen"
    const val VERSION = "about_version"
    const val PRIVACY = "about_privacy_screen"
    const val LICENCES = "about_licences_screen"
}

/** Stateless About (for screenshots). [version] is the line [AboutVersion.of] makes. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutContent(
    version: String,
    onBack: (() -> Unit)?,
    onOpen: (SettingsEntry) -> Unit,
    modifier: Modifier = Modifier,
) {
    val uriHandler = LocalUriHandler.current
    var licence by rememberSaveable { mutableStateOf(false) }
    SettingsPage(stringResource(SettingsEntry.ABOUT.title), onBack, AboutTags.SCREEN, modifier) {
        HfpsGroup {
            HfpsListRow(
                title = stringResource(R.string.about_version),
                value = version,
                modifier = Modifier.testTag(AboutTags.VERSION),
            )
            PageRow(SettingsEntry.PRIVACY, onOpen)
            HfpsListRow(
                title = stringResource(R.string.about_source),
                mark = RowMark.External,
                onClick = { runCatching { uriHandler.openUri(REPOSITORY) } },
            )
            HfpsListRow(
                title = stringResource(R.string.about_licence),
                value = stringResource(R.string.about_licence_name),
                mark = RowMark.Screen,
                onClick = { licence = true },
            )
            PageRow(SettingsEntry.LICENCES, onOpen)
        }
    }
    if (licence) {
        HfpsBottomSheet(onDismissRequest = { licence = false }, title = stringResource(R.string.about_licence_title)) {
            HfpsIntro(stringResource(R.string.about_licence_body), Modifier.padding(top = 8.dp))
        }
    }
}

@Composable
private fun PageRow(page: SettingsEntry, onOpen: (SettingsEntry) -> Unit) = HfpsListRow(
    title = stringResource(page.title),
    mark = RowMark.Screen,
    onClick = { onOpen(page) },
    modifier = Modifier.testTag(page.tag),
)

/** What Reveal does with photos and the network. */
@Composable
fun PrivacyContent(onBack: (() -> Unit)?, modifier: Modifier = Modifier) {
    SettingsPage(stringResource(SettingsEntry.PRIVACY.title), onBack, AboutTags.PRIVACY, modifier) {
        HfpsGroup { for (line in PRIVACY) HfpsListRow(title = stringResource(line)) }
    }
}

/** Every third-party component with its licence. */
@Composable
fun LicencesContent(licences: List<LicenceEntry>, onBack: (() -> Unit)?, modifier: Modifier = Modifier) {
    SettingsPage(stringResource(SettingsEntry.LICENCES.title), onBack, AboutTags.LICENCES, modifier) {
        HfpsGroup { for (entry in licences) HfpsListRow(title = entry.component, subtitle = entry.licence) }
    }
}

private const val REPOSITORY = "https://github.com/henriquefps/reveal"

/** The short privacy notes (docs/privacy.md), one row each. */
private val PRIVACY = listOf(
    R.string.about_privacy_none,
    R.string.about_privacy_originals,
    R.string.about_privacy_device,
    R.string.about_privacy_network,
    R.string.about_privacy_permissions,
)

/** The version line: name and code, plus the build type when it is not the release build. */
object AboutVersion {
    fun of(name: String, code: Long, buildType: String): String =
        if (buildType == "release") "$name ($code)" else "$name ($code, $buildType)"
}
