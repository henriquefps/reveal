@file:Suppress("MatchingDeclarationName")

package dev.hfps.reveal.designsystem.shell

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.hfps.reveal.designsystem.theme.RevealTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/*
 * Messages (ADR 0028 A): one at a time, reached from any screen, and never over a control. The activity shows them
 * above whatever is at the bottom ([MessageHost]); the viewer and the editor show them themselves under their top bar
 * ([MessagePill]).
 */

/** The app's one message host: [show] from any screen ([LocalToaster]) or from the activity. */
@Stable
class Toaster(private val scope: CoroutineScope) {
    internal val host = SnackbarHostState()
    private var showing: Job? = null

    /** Full-screen photos on screen that show the messages themselves. */
    internal var pills by mutableIntStateOf(0)

    /** Window tops (px) of the bars at the bottom of the screen ([keepMessagesAbove]). */
    internal val bars = mutableStateMapOf<Any, Float>()

    /** Shows [message] now, in the place of the one on screen; [long] for more than a few words. */
    fun show(message: String, long: Boolean = false) {
        showing?.cancel()
        showing = scope.launch {
            host.showSnackbar(
                message = message,
                withDismissAction = true,
                duration = if (long) SnackbarDuration.Long else SnackbarDuration.Short,
            )
        }
    }
}

/** Null only where no activity provides it (a screenshot of one screen): nothing shows messages there. */
@Suppress("CompositionLocalAllowlist")
val LocalToaster = staticCompositionLocalOf<Toaster?> { null }

/**
 * The activity's messages, at the bottom of the window over every screen: above the bars that are there
 * ([keepMessagesAbove]: the navigation pill, going down with it, or an action bar), else above the system's.
 */
@Composable
fun MessageHost(toaster: Toaster, modifier: Modifier = Modifier) {
    if (toaster.pills > 0) return
    var bottom by remember { mutableFloatStateOf(0f) }
    Box(modifier.fillMaxWidth().onGloballyPositioned { bottom = it.positionInWindow().y + it.size.height }) {
        if (toaster.host.currentSnackbarData == null) return@Box
        val lift = toaster.bars.values.minOrNull()?.let { (bottom - it).coerceAtLeast(0f) } ?: 0f
        SnackbarHost(
            toaster.host,
            Modifier.align(Alignment.BottomCenter).then(
                if (lift > 0f) {
                    Modifier.padding(bottom = with(LocalDensity.current) { lift.toDp() })
                } else {
                    Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                },
            ),
        ) { data ->
            Snackbar(
                data,
                containerColor = RevealTheme.colors.foreground,
                contentColor = RevealTheme.colors.background,
                actionColor = RevealTheme.colors.primary,
                dismissActionContentColor = RevealTheme.colors.background,
            )
        }
    }
}

/** On a bar at the bottom of the screen: messages go above it, wherever it is and however tall it gets. */
@Composable
fun Modifier.keepMessagesAbove(): Modifier {
    val toaster = LocalToaster.current ?: return this
    val key = remember { Any() }
    DisposableEffect(toaster) { onDispose { toaster.bars.remove(key) } }
    return onGloballyPositioned { toaster.bars[key] = it.positionInWindow().y }
}

/** How long a pill stays (longer when accessibility settings ask for it). */
private const val PILL_MS = 2500L
private const val PILL_LONG_MS = 5000L

/** Test tag of the [MessagePill]. */
const val MESSAGE_PILL = "message-pill"

/**
 * The messages over a full-screen photo (the viewer, the editor), placed directly under its top bar: a one-line pill.
 * While it is on screen the activity shows no message.
 */
@Composable
fun MessagePill(modifier: Modifier = Modifier) {
    val toaster = LocalToaster.current ?: return
    DisposableEffect(toaster) {
        toaster.pills++
        onDispose { toaster.pills-- }
    }
    val data = toaster.host.currentSnackbarData ?: return
    val accessibility = LocalAccessibilityManager.current
    LaunchedEffect(data) {
        val time = if (data.visuals.duration == SnackbarDuration.Long) PILL_LONG_MS else PILL_MS
        delay(accessibility?.calculateRecommendedTimeoutMillis(time, containsText = true) ?: time)
        data.dismiss()
    }
    Surface(
        modifier
            .fillMaxWidth()
            .wrapContentWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .widthIn(max = 480.dp)
            .testTag(MESSAGE_PILL),
        shape = CircleShape,
        color = RevealTheme.colors.card,
        contentColor = RevealTheme.colors.cardForeground,
    ) {
        Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                data.visuals.message.replace("\n", " · "),
                style = RevealTheme.typography.uiMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(vertical = 10.dp).semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
}
