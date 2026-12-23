package dev.hfps.reveal.designsystem.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.first

/** How many [HfpsBottomSheet]s are open in the app's window: no sheet opens over another (ADR 0028 B). */
private object OpenSheets {
    var count by mutableIntStateOf(0)
}

/** Counts a sheet while it is on screen. */
@Composable
internal fun CountOpenSheet() = DisposableEffect(Unit) {
    OpenSheets.count++
    onDispose { OpenSheets.count-- }
}

/**
 * For a sheet nobody asked for (an offer, a notice of a hand-off): [content] shows once no other sheet is open, one at
 * a time, and stays until its caller removes it.
 */
@Composable
fun WaitForSheets(content: @Composable () -> Unit) {
    var turn by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (!turn) {
            snapshotFlow { OpenSheets.count }.first { it == 0 }
            // Another one may have taken the turn since.
            if (OpenSheets.count == 0) {
                OpenSheets.count++
                turn = true
            }
        }
    }
    DisposableEffect(Unit) { onDispose { if (turn) OpenSheets.count-- } }
    if (turn) content()
}
