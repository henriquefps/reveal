package dev.hfps.reveal.feature.library

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import dev.hfps.reveal.designsystem.components.DestructiveButton
import dev.hfps.reveal.designsystem.components.HfpsBottomSheet
import dev.hfps.reveal.designsystem.components.HfpsIntro
import dev.hfps.reveal.designsystem.components.HfpsSheetActions
import dev.hfps.reveal.designsystem.components.SecondaryButton
import dev.hfps.reveal.designsystem.icons.PhosphorFill
import dev.hfps.reveal.designsystem.theme.RevealTheme
import dev.hfps.reveal.sync.engine.ConflictPair
import dev.hfps.reveal.sync.engine.ConflictSide
import java.text.DateFormat
import java.util.Date

/** Test tags of the conflict chooser: the two versions, and the button that deletes the other one. */
object ConflictTags {
    const val SHEET = "conflict-sheet"
    const val KEEP_MAIN = "conflict-keep-main"
    const val KEEP_COPY = "conflict-keep-copy"
    const val CONFIRM = "conflict-confirm"
    const val VIEWER_RESOLVE = "viewer-resolve-conflict"
}

/** What the chooser shows: the photo's [name] and its two versions. */
@Immutable
data class ConflictChoice(val name: String, val pair: ConflictPair)

/**
 * The conflict chooser (ADR 0018 amendment FIX/W): the photo's main version and its conflict copy side by side, each
 * rendered with its own edit and named by the device and time of its last change. A tap picks the one to keep; the red
 * button deletes the other on every device. Keeping the copy makes its edit the main version's.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConflictSheet(
    choice: ConflictChoice,
    thumbnail: suspend (ConflictSide) -> ImageBitmap?,
    onKeep: (keepCopy: Boolean) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // What is picked belongs to this conflict: another one starts with nothing picked.
    var keepCopy by key(choice.pair.copy.versionId) { rememberSaveable { mutableStateOf<Boolean?>(null) } }
    HfpsBottomSheet(
        onDismiss,
        title = stringResource(R.string.conflict_title),
        subtitle = choice.name,
        modifier = modifier,
    ) {
        Column(
            Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).testTag(ConflictTags.SHEET),
        ) {
            HfpsIntro(stringResource(R.string.conflict_body), Modifier.padding(top = 8.dp, bottom = 16.dp))
            Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val main = choice.pair.main
                val copy = choice.pair.copy
                val half = Modifier.weight(1f)
                ConflictCard(main, thumbnail, keepCopy == false, { keepCopy = false }, ConflictTags.KEEP_MAIN, half)
                ConflictCard(copy, thumbnail, keepCopy == true, { keepCopy = true }, ConflictTags.KEEP_COPY, half)
            }
        }
        HfpsSheetActions {
            SecondaryButton(stringResource(R.string.library_cancel), onDismiss)
            DestructiveButton(
                stringResource(R.string.conflict_delete_other),
                { keepCopy?.let(onKeep) },
                Modifier.testTag(ConflictTags.CONFIRM),
                enabled = keepCopy != null,
            )
        }
    }
}

@Composable
private fun ConflictCard(
    side: ConflictSide,
    thumbnail: suspend (ConflictSide) -> ImageBitmap?,
    selected: Boolean,
    onSelect: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
) {
    val colors = RevealTheme.colors
    var image by remember(side.versionId, side.editTime) { mutableStateOf<ImageBitmap?>(null) }
    val load by rememberUpdatedState(thumbnail)
    LaunchedEffect(side.versionId, side.editTime) { image = load(side) }
    Column(
        modifier
            .testTag(tag)
            .clip(RevealTheme.shapes.group)
            .background(colors.card)
            .border(
                if (selected) 2.dp else 1.dp,
                if (selected) colors.primary else colors.hairline,
                RevealTheme.shapes.group,
            )
            .selectable(selected, role = Role.RadioButton, onClick = onSelect)
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                // The photo's own shape; until it is there, a common one.
                .aspectRatio(image?.let { it.width.toFloat() / it.height } ?: COMMON_SHAPE)
                .clip(RevealTheme.shapes.control)
                .background(colors.placeholder),
        ) {
            image?.let {
                Image(
                    it,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.matchParentSize(),
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
            Text(
                stringResource(if (side.copy) R.string.conflict_copy else R.string.conflict_main),
                style = RevealTheme.typography.body,
                color = colors.cardForeground,
                modifier = Modifier.weight(1f),
            )
            // Its place is kept: the text does not move when one is picked.
            Icon(
                PhosphorFill.CheckCircle,
                contentDescription = null,
                tint = if (selected) colors.primary else Color.Transparent,
                modifier = Modifier.size(20.dp),
            )
        }
        Text(deviceText(side.device), style = RevealTheme.typography.small, color = colors.mutedForeground)
        side.editedAt?.let { at ->
            val locale = LocalConfiguration.current.locales[0]
            val text = remember(at, locale) {
                DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, locale).format(Date(at))
            }
            Text(text, style = RevealTheme.typography.small, color = colors.mutedForeground)
        }
    }
}

private const val COMMON_SHAPE = 1.5f

@Composable
private fun deviceText(device: String?): String = when {
    device == null -> stringResource(R.string.conflict_device_unknown)
    device.isEmpty() -> stringResource(R.string.conflict_this_device)
    else -> device
}
