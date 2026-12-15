package dev.hfps.reveal.ui.about

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import dev.hfps.reveal.BuildConfig
import dev.hfps.reveal.R
import dev.hfps.reveal.designsystem.components.HfpsGroup
import dev.hfps.reveal.designsystem.components.HfpsGroupedScaffold
import dev.hfps.reveal.designsystem.components.HfpsListRow
import dev.hfps.reveal.designsystem.components.RevealTopBar

/**
 * About (Settings -> About, and the library's ⋯ menu): version, Reveal's own licence, what Reveal does with photos and
 * the network (docs/privacy.md, short) and every third-party component shipped in the app with its licence
 * (docs/licences.md). No network.
 */
@Composable
fun AboutScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    AboutContent(
        version = AboutVersion.of(BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE.toLong(), BuildConfig.BUILD_TYPE),
        licences = parseLicences(stringArrayResource(R.array.about_licences)),
        onBack = onBack,
        modifier = modifier,
    )
}

/** Test tags of About. */
object AboutTags {
    const val SCREEN = "about_screen"
    const val VERSION = "about_version"
    const val PRIVACY = "about_privacy"
}

/** Stateless About content (for screenshots). [version] is the line [AboutVersion.of] makes. */
@Composable
fun AboutContent(version: String, licences: List<LicenceEntry>, onBack: () -> Unit, modifier: Modifier = Modifier) {
    HfpsGroupedScaffold(
        modifier = modifier.testTag(AboutTags.SCREEN),
        topBar = {
            RevealTopBar(
                title = stringResource(R.string.about_title),
                onBack = onBack,
                backContentDescription = stringResource(R.string.about_back),
            )
        },
        intro = stringResource(R.string.about_intro),
    ) {
        HfpsGroup {
            HfpsListRow(
                title = stringResource(R.string.app_name),
                value = stringResource(R.string.about_version, version),
                modifier = Modifier.testTag(AboutTags.VERSION),
            )
            HfpsListRow(
                title = stringResource(R.string.about_licence),
                subtitle = stringResource(R.string.about_licence_body),
            )
        }
        HfpsGroup(title = stringResource(R.string.about_privacy)) {
            for (line in PRIVACY) {
                HfpsListRow(title = stringResource(line), modifier = Modifier.testTag(AboutTags.PRIVACY))
            }
        }
        HfpsGroup(title = stringResource(R.string.about_third_party)) {
            for (entry in licences) HfpsListRow(title = entry.component, subtitle = entry.licence)
        }
    }
}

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
