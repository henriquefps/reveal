package dev.hfps.reveal.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.MutableWindowInsets
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.onConsumedWindowInsetsChanged
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.hfps.reveal.designsystem.theme.RevealTheme

/**
 * How much of the bottom of the content the bars floating over it cover (the phone's navigation pill). The content goes
 * behind them, and a list adds this to the end of its padding, so its last item scrolls to above them.
 */
@Suppress("CompositionLocalAllowlist")
val LocalBottomCover = compositionLocalOf { 0.dp }

/**
 * The shell of a photo grid: the fixed [topBar], then [content] edge to edge on `background`, with no card and no
 * margin. The padding given to [content] is what is left of the system's bottom inset (none over a bottom bar) and
 * [LocalBottomCover]: a grid takes it as `contentPadding`, so photos scroll under the gesture bar and the navigation.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HfpsMediaScaffold(
    topBar: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.(PaddingValues) -> Unit,
) {
    val bottom = WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)
    val left = remember(bottom) { MutableWindowInsets(bottom) }
    Column(
        modifier
            .fillMaxSize()
            .background(RevealTheme.colors.background)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
            .onConsumedWindowInsetsChanged { left.insets = bottom.exclude(it) },
    ) {
        Box(Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))) { topBar() }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            content(
                PaddingValues(bottom = left.asPaddingValues().calculateBottomPadding() + LocalBottomCover.current),
            )
        }
    }
}
