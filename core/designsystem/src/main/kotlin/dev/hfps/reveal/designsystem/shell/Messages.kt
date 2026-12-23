@file:Suppress("MatchingDeclarationName")

package dev.hfps.reveal.designsystem.shell

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Snackbar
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.hfps.reveal.designsystem.R
import dev.hfps.reveal.designsystem.components.RevealIconButton
import dev.hfps.reveal.designsystem.icons.PhosphorRegular
import dev.hfps.reveal.designsystem.theme.RevealTheme
import kotlinx.coroutines.delay

/*
 * Messages (ADR 0028 A): one at a time, reached from any screen, and never over a control. The activity shows them
 * above whatever is at the bottom ([MessageHost]); the viewer and the editor show them themselves under their top bar
 * ([MessagePill]).
 */

/**
 * The app's messages, one at a time: [show] from any screen ([LocalToaster]) or from the activity. It lives as long as
 * the app, so what an activity could not show any more is shown by the next one.
 *
 * A short message takes the place of a short one. A long one says a consequence or what to do: it is never cut off, the
 * next message waits for it. A message has one time on screen, wherever it is seen: another screen shows only the rest.
 */
@Stable
class Toaster {
    internal class Message(val text: String, val long: Boolean, val onShown: () -> Unit) {
        /** What is left of its time on screen (ms); null: never shown. */
        var left: Long? = null
    }

    internal var current by mutableStateOf<Message?>(null)
        private set
    private val waiting = ArrayDeque<Message>()

    /** Full-screen photos on screen that show the messages themselves. */
    internal var pills by mutableIntStateOf(0)

    /** Window tops (px) of the bars at the bottom of the screen ([keepMessagesAbove]). */
    internal val bars = mutableStateMapOf<Any, Float>()

    /** Shows [message], [long] when it is more than a few words. [onShown] once it was really on screen. */
    fun show(message: String, long: Boolean = message.length > FEW_WORDS, onShown: () -> Unit = {}) {
        val next = Message(message, long, onShown)
        val now = current
        when {
            now == null || !now.long -> current = next

            // Told already, or about to be.
            now.text == message || waiting.any { it.text == message } -> Unit

            else -> {
                waiting.removeAll { !it.long }
                waiting += next
            }
        }
    }

    internal fun done(message: Message) {
        if (current === message) current = waiting.removeFirstOrNull()
    }

    private companion object {
        const val FEW_WORDS = 40
    }
}

/** Counts [message]'s time while its host is on screen, then ends it. */
@Composable
private fun TimeOnScreen(toaster: Toaster, message: Toaster.Message, shortMs: Long) {
    val accessibility = LocalAccessibilityManager.current
    LaunchedEffect(message) {
        // Frames stop while the activity is not visible, and so does the time.
        var last = withFrameMillis { it }
        if (message.left == null) {
            val time = if (message.long) LONG_MS else shortMs
            message.left = accessibility?.calculateRecommendedTimeoutMillis(time, containsText = true) ?: time
            message.onShown()
        }
        while (true) {
            val left = message.left ?: 0
            if (left <= 0) break
            delay(minOf(left, TICK_MS))
            val now = withFrameMillis { it }
            message.left = left - (now - last).coerceAtMost(TICK_MS * 2)
            last = now
        }
        toaster.done(message)
    }
}

private const val TICK_MS = 100L
private const val LONG_MS = 7_000L

/** A short message at the bottom, which can be dismissed, and as a pill, which cannot. */
private const val SHORT_MS = 4_000L
private const val PILL_MS = 2_500L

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
        val message = toaster.current ?: return@Box
        TimeOnScreen(toaster, message, SHORT_MS)
        val lift = toaster.bars.values.minOrNull()?.let { (bottom - it).coerceAtLeast(0f) } ?: 0f
        Snackbar(
            Modifier
                .align(Alignment.BottomCenter)
                .then(
                    if (lift > 0f) {
                        Modifier.padding(bottom = with(LocalDensity.current) { lift.toDp() })
                    } else {
                        Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                    },
                )
                .padding(12.dp)
                .widthIn(max = 600.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
            dismissAction = {
                RevealIconButton(
                    PhosphorRegular.X,
                    stringResource(R.string.hfps_message_dismiss),
                    { toaster.done(message) },
                    tint = RevealTheme.colors.background,
                )
            },
            containerColor = RevealTheme.colors.foreground,
            contentColor = RevealTheme.colors.background,
        ) { Text(message.text, style = RevealTheme.typography.ui) }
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

/** Test tag of the [MessagePill]. */
const val MESSAGE_PILL = "message-pill"

/**
 * The messages over a full-screen photo (the viewer, the editor), placed directly under its top bar: a pill of one
 * line, a rounded rectangle of up to three when the text needs them. While it is on screen the activity shows none.
 */
@Composable
fun MessagePill(modifier: Modifier = Modifier) {
    val toaster = LocalToaster.current ?: return
    DisposableEffect(toaster) {
        toaster.pills++
        onDispose { toaster.pills-- }
    }
    val message = toaster.current ?: return
    TimeOnScreen(toaster, message, PILL_MS)
    Surface(
        modifier
            .fillMaxWidth()
            .wrapContentWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .widthIn(max = 480.dp)
            .testTag(MESSAGE_PILL),
        // Half the height of one line: a pill then, a rounded rectangle when taller.
        shape = RoundedCornerShape(20.dp),
        color = RevealTheme.colors.card,
        contentColor = RevealTheme.colors.cardForeground,
        border = BorderStroke(1.dp, RevealTheme.colors.hairline),
    ) {
        Text(
            message.text,
            style = RevealTheme.typography.uiMedium,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
}
