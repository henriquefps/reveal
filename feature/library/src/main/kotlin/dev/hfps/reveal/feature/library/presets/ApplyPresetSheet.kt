@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package dev.hfps.reveal.feature.library.presets

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.hfps.reveal.data.preset.GroupKind
import dev.hfps.reveal.data.preset.LibraryPreset
import dev.hfps.reveal.data.preset.PresetLibrary
import dev.hfps.reveal.designsystem.components.HfpsBottomSheet
import dev.hfps.reveal.designsystem.components.HfpsChoiceRow
import dev.hfps.reveal.designsystem.components.HfpsGroup
import dev.hfps.reveal.designsystem.components.HfpsIntro
import dev.hfps.reveal.designsystem.components.HfpsSheetActions
import dev.hfps.reveal.designsystem.components.PrimaryButton
import dev.hfps.reveal.designsystem.components.SecondaryButton
import dev.hfps.reveal.designsystem.components.slider.NumericInputPage
import dev.hfps.reveal.designsystem.components.slider.RevealSlider
import dev.hfps.reveal.designsystem.components.slider.SliderSpec
import dev.hfps.reveal.feature.library.LibraryTags
import dev.hfps.reveal.feature.library.R
import kotlin.math.roundToInt

/**
 * "Apply preset" on the library selection (docs/adr/0019 "Batch"): the presets by group (favourites first), a
 * strength (0-200 %) and Apply, which queues the background batch. Each photo gets its own undoable step.
 */
@Suppress("LongMethod")
@Composable
fun ApplyPresetSheet(
    library: PresetLibrary,
    count: Int,
    onApply: (uuid: String, strength: Float) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var chosen by rememberSaveable { mutableStateOf<String?>(null) }
    var strength by rememberSaveable { mutableFloatStateOf(FULL) }
    // The strength is typed in the sheet's place, with back.
    var typing by rememberSaveable { mutableStateOf(false) }
    val scroll = rememberScrollState()
    val strengthLabel = stringResource(R.string.presets_batch_strength)
    val format = { value: Float -> "${value.roundToInt()} %" }
    HfpsBottomSheet(
        onDismiss,
        modifier,
        title = if (typing) strengthLabel else stringResource(R.string.presets_batch_title),
        subtitle = if (typing) null else pluralStringResource(R.plurals.presets_batch_for, count, count),
        onBack = if (typing) ({ typing = false }) else null,
        backContentDescription = stringResource(R.string.library_back),
    ) {
        BackHandler(enabled = typing) { typing = false }
        if (typing) {
            NumericInputPage(
                strength * PERCENT,
                SPEC,
                format,
                onDismiss = { typing = false },
                onConfirm = {
                    strength = it / PERCENT
                    typing = false
                },
            )
            return@HfpsBottomSheet
        }
        Column(Modifier.weight(1f, fill = false).verticalScroll(scroll)) {
            if (library.all.isEmpty()) {
                HfpsIntro(stringResource(R.string.presets_batch_empty), Modifier.padding(top = 8.dp))
            }
            PresetGroup(stringResource(R.string.presets_batch_favourites), library.favourites, chosen) { chosen = it }
            for (group in library.groups) {
                val name = if (group.kind == GroupKind.USER && group.name.isEmpty()) {
                    stringResource(R.string.presets_batch_default_group)
                } else {
                    group.name
                }
                PresetGroup(name, group.presets, chosen) { chosen = it }
            }
        }
        HfpsGroup {
            RevealSlider(
                label = strengthLabel,
                value = strength * PERCENT,
                spec = SPEC,
                format = format,
                onValueChange = { strength = it / PERCENT },
                onReset = { strength = FULL },
                testTag = LibraryTags.PRESET_STRENGTH,
                onTypeValue = { typing = true },
            )
        }
        HfpsSheetActions {
            SecondaryButton(stringResource(R.string.presets_batch_cancel), onDismiss)
            PrimaryButton(
                text = stringResource(R.string.presets_batch_apply),
                onClick = { chosen?.let { onApply(it, strength) } },
                enabled = chosen != null && count > 0,
                modifier = Modifier.testTag(LibraryTags.PRESET_APPLY_CONFIRM),
            )
        }
    }
}

@Composable
private fun PresetGroup(title: String, presets: List<LibraryPreset>, chosen: String?, onChoose: (String) -> Unit) {
    if (presets.isEmpty()) return
    HfpsGroup(title = title, cardModifier = Modifier.selectableGroup()) {
        for (preset in presets) {
            HfpsChoiceRow(
                label = preset.name,
                selected = chosen == preset.uuid,
                onSelect = { onChoose(preset.uuid) },
                modifier = Modifier.testTag(LibraryTags.preset(preset.uuid)),
            )
        }
    }
}

private const val FULL = 1f
private const val PERCENT = 100f
private val SPEC = SliderSpec(min = 0f, max = 200f, neutral = 100f, step = 1f, fineStep = 1f, bipolar = false)
