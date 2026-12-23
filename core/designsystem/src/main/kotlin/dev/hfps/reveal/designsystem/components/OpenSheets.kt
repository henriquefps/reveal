package dev.hfps.reveal.designsystem.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalContext
import java.util.WeakHashMap
import kotlinx.coroutines.flow.first

/** How many [HfpsBottomSheet]s one activity has open: no sheet opens over another (ADR 0028 B). */
private class OpenSheets {
    var count by mutableIntStateOf(0)
}

/** One count per activity: Hoard starts Reveal in its own task, so two windows of the app may be there at once. */
private val openSheets = WeakHashMap<Context, OpenSheets>()

@Composable
private fun rememberOpenSheets(): OpenSheets {
    val context = LocalContext.current
    return remember(context) {
        var activity = context
        while (activity is ContextWrapper && activity !is Activity) activity = activity.baseContext
        openSheets.getOrPut(activity) { OpenSheets() }
    }
}

/** Counts a sheet while it is on screen. */
@Composable
internal fun CountOpenSheet() {
    val sheets = rememberOpenSheets()
    DisposableEffect(sheets) {
        sheets.count++
        onDispose { sheets.count-- }
    }
}

/**
 * For a sheet nobody asked for (an offer, a notice of a hand-off): [content] shows once this activity has no other
 * sheet open, one at a time, and stays until its caller removes it.
 */
@Composable
fun WaitForSheets(content: @Composable () -> Unit) {
    val sheets = rememberOpenSheets()
    var turn by remember { mutableStateOf(false) }
    LaunchedEffect(sheets) {
        while (!turn) {
            snapshotFlow { sheets.count }.first { it == 0 }
            // Another one may have taken the turn since.
            if (sheets.count == 0) {
                sheets.count++
                turn = true
            }
        }
    }
    DisposableEffect(sheets) { onDispose { if (turn) sheets.count-- } }
    if (turn) content()
}
