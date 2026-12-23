package dev.hfps.reveal.designsystem.gallery

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import dev.hfps.reveal.designsystem.components.GhostButton
import dev.hfps.reveal.designsystem.components.PrimaryButton
import dev.hfps.reveal.designsystem.components.RevealChip
import dev.hfps.reveal.designsystem.components.RevealIconButton
import dev.hfps.reveal.designsystem.components.SecondaryButton
import dev.hfps.reveal.designsystem.icons.PhosphorFill
import dev.hfps.reveal.designsystem.icons.PhosphorRegular

@OptIn(ExperimentalLayoutApi::class)
@Composable
@Suppress("MultipleEmitters", "LongMethod", "ktlint:compose:multiple-emitters-check")
internal fun ControlsPage() {
    var chip by remember { mutableIntStateOf(0) }
    Section("Buttons") {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PrimaryButton("Export", onClick = {}, icon = PhosphorRegular.Export)
            SecondaryButton("Save preset", onClick = {})
            GhostButton("Cancel", onClick = {})
            PrimaryButton("Disabled", onClick = {}, enabled = false)
        }
    }
    Section("Icon buttons") {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            RevealIconButton(PhosphorRegular.ArrowUUpLeft, "Undo", onClick = {})
            RevealIconButton(PhosphorRegular.ArrowUUpRight, "Redo", onClick = {})
            RevealIconButton(PhosphorRegular.CircleHalf, "Before and after", onClick = {})
            RevealIconButton(
                icon = PhosphorFill.SlidersHorizontal,
                contentDescription = "Adjustments",
                onClick = {},
                active = true,
            )
        }
    }
    Section("Chips") {
        val labels =
            listOf("Original", "1:1", "4:5", "16:9")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            labels.forEachIndexed { index, label ->
                RevealChip(label, selected = index == chip, onClick = { chip = index })
            }
        }
    }
}
