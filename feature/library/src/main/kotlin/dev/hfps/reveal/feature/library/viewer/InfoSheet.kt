package dev.hfps.reveal.feature.library.viewer

import android.text.format.Formatter
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.hfps.image.format.ExifTime
import dev.hfps.image.format.PhotoMetadata
import dev.hfps.reveal.data.library.OriginalPlace
import dev.hfps.reveal.data.library.PhotoDetail
import dev.hfps.reveal.designsystem.components.HfpsBottomSheet
import dev.hfps.reveal.designsystem.components.HfpsGroup
import dev.hfps.reveal.designsystem.components.HfpsListRow
import dev.hfps.reveal.designsystem.components.LARGE_FONT_SCALE
import dev.hfps.reveal.designsystem.components.RevealIconButton
import dev.hfps.reveal.designsystem.components.RowPadding
import dev.hfps.reveal.designsystem.components.TopBarHeight
import dev.hfps.reveal.designsystem.icons.PhosphorRegular
import dev.hfps.reveal.designsystem.theme.RevealTheme
import dev.hfps.reveal.feature.library.R
import java.text.DateFormat
import java.util.Date
import java.util.TimeZone

/** The photo's details read from its files: camera, lens, exposure, date, dimensions, file names and sizes. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InfoSheet(photoId: Long, pages: ViewerPages, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val info = loadInfo(photoId, pages)
    HfpsBottomSheet(onDismiss, modifier, title = stringResource(R.string.info_title)) {
        Column(
            Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).testTag(ViewerTags.INFO_SHEET),
        ) { InfoContent(info) }
    }
}

/**
 * The same details as a side panel beside the photo on wide windows (tablets, unfolded foldables): it follows the
 * page shown, and [onClose] hides it.
 */
@Composable
fun InfoPanel(photoId: Long, pages: ViewerPages, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val info = loadInfo(photoId, pages)
    val colors = RevealTheme.colors
    Row(modifier.background(colors.background)) {
        VerticalDivider(color = colors.hairline)
        Column(
            Modifier
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical + WindowInsetsSides.End))
                .testTag(ViewerTags.INFO_SHEET),
        ) {
            Row(
                Modifier.heightIn(min = TopBarHeight).padding(start = 18.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.info_title),
                    style = RevealTheme.typography.sheetTitle,
                    color = colors.foreground,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                RevealIconButton(
                    icon = PhosphorRegular.X,
                    contentDescription = stringResource(R.string.viewer_info_close),
                    onClick = onClose,
                )
            }
            Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
                InfoContent(info)
            }
        }
    }
}

private class LoadedInfo(val detail: PhotoDetail, val metadata: PhotoMetadata?, val place: OriginalPlace?)

@Composable
private fun loadInfo(photoId: Long, pages: ViewerPages): LoadedInfo? = produceState<LoadedInfo?>(null, photoId) {
    value = pages.detail(photoId)?.let { LoadedInfo(it, pages.metadata(it), pages.originalPlace(photoId)) }
}.value

/** What the files say, and only that; then where the original is (ADR 0011 "Fallbacks") and the files. */
@Suppress("CyclomaticComplexMethod")
@Composable
private fun InfoContent(info: LoadedInfo?) {
    if (info == null) return
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val m = info.metadata
    val stars = info.detail.photo.rating
    val rows = listOf(
        R.string.info_camera to
            listOfNotNull(m?.make?.trim(), m?.model?.trim()).filter { it.isNotEmpty() }.joinToString(" "),
        R.string.info_lens to m?.lens?.trim(),
        R.string.info_shutter to m?.exposureLabel?.let { stringResource(R.string.info_shutter_value, it) },
        R.string.info_aperture to m?.fNumber?.let { "f/" + String.format(locale, "%.1f", it) },
        R.string.info_iso to m?.iso?.toString(),
        R.string.info_focal_length to focal(m),
        R.string.info_date to date(m),
        R.string.info_dimensions to dimensions(m),
        R.string.info_rating to if (stars > 0) pluralStringResource(R.plurals.library_stars, stars, stars) else null,
    ).filter { !it.second.isNullOrEmpty() }
    if (rows.isNotEmpty()) {
        HfpsGroup { for ((label, value) in rows) InfoRow(stringResource(label), value.orEmpty()) }
    }
    info.place?.let {
        HfpsGroup {
            HfpsListRow(
                stringResource(R.string.info_original),
                Modifier.testTag(ViewerTags.INFO_ORIGINAL),
                subtitle = stringResource(it.meaning()),
            )
        }
    }
    HfpsGroup(title = stringResource(R.string.info_files)) {
        for (file in info.detail.files) {
            HfpsListRow(
                file.name,
                value = Formatter.formatShortFileSize(context, file.size),
            )
        }
    }
}

@Composable
private fun focal(m: PhotoMetadata?): String? {
    val focal = m?.focalLength ?: return null
    val locale = LocalConfiguration.current.locales[0]
    val value = if (focal % 1.0 == 0.0) focal.toInt().toString() else String.format(locale, "%.1f", focal)
    val equivalent = m.focalLength35
    return if (equivalent != null && equivalent != focal.toInt()) {
        stringResource(R.string.info_focal_value_35, value, equivalent)
    } else {
        stringResource(R.string.info_focal_value, value)
    }
}

private fun date(m: PhotoMetadata?): String? {
    val millis = m?.captureSortMillis ?: return null
    val format = DateFormat.getDateTimeInstance(DateFormat.LONG, DateFormat.MEDIUM).apply {
        timeZone =
            TimeZone.getTimeZone("UTC")
    }
    val sub = ExifTime.subSecondMillis(m.subSecond)
    val text = format.format(Date(millis))
    return if (sub > 0) "$text (.${sub.toString().padStart(MILLIS_DIGITS, '0')})" else text
}

@Composable
private fun dimensions(m: PhotoMetadata?): String? {
    val w = m?.width
    val h = m?.height
    if (w == null || h == null) return null
    val (uw, uh) = if (m.isTransposed) h to w else w to h
    val mp = String.format(LocalConfiguration.current.locales[0], "%.1f", uw.toLong() * uh / PIXELS_PER_MEGAPIXEL)
    return stringResource(R.string.info_dimensions_value, uw, uh, mp)
}

private const val MILLIS_DIGITS = 3
private const val PIXELS_PER_MEGAPIXEL = 1_000_000.0

/** What each place means for the owner: where the original is, and what opens and exports. */
private fun OriginalPlace.meaning(): Int = when (this) {
    OriginalPlace.DEVICE -> R.string.info_original_device
    OriginalPlace.DEVICE_AND_SERVER -> R.string.info_original_backed_up
    OriginalPlace.SERVER -> R.string.info_original_server
    OriginalPlace.ELSEWHERE -> R.string.info_original_elsewhere
    OriginalPlace.HANDOFF_SERVER -> R.string.info_original_handoff_server
    OriginalPlace.HANDOFF_PREVIEW -> R.string.info_original_handoff_preview
    OriginalPlace.HANDOFF_UNREADABLE -> R.string.info_original_handoff_unreadable
}

/** A detail: its value wraps, never cut; with large fonts it goes under its label. */
@Composable
private fun InfoRow(label: String, value: String) {
    val row = Modifier.fillMaxWidth().padding(horizontal = RowPadding, vertical = 10.dp)
    val style = RevealTheme.typography.body
    if (LocalDensity.current.fontScale > LARGE_FONT_SCALE) {
        Column(row) {
            Text(label, style = style, color = RevealTheme.colors.mutedForeground)
            Text(value, style = style, color = RevealTheme.colors.cardForeground)
        }
        return
    }
    Row(row, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(label, style = style, color = RevealTheme.colors.mutedForeground)
        Text(
            value,
            style = style,
            color = RevealTheme.colors.cardForeground,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f),
        )
    }
}
