package dev.hfps.reveal.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.hfps.reveal.designsystem.icons.PhosphorRegular
import dev.hfps.reveal.designsystem.theme.RevealTheme

/**
 * hfps bottom sheet for choosers, action menus and confirmations on phones (Orca Agents' sheet): a 36x4 handle,
 * 16dp top radius, the `background` surface with 16dp sides, an optional [title] (17sp semibold) and muted
 * [subtitle], then the [content]: [HfpsGroup]s of rows (a destructive one last, alone) or an [HfpsIntro] and
 * [HfpsSheetActions]. Material's sheet tracks the finger and flings with velocity; dismiss by drag, scrim tap or back.
 *
 * The sheet itself does not scroll: content that can be taller than the window scrolls in a
 * `Modifier.weight(1f, fill = false).verticalScroll(...)` (or a lazy list), with [HfpsSheetActions] under it.
 *
 * It opens fully expanded, with no half-height stop (`skipPartiallyExpanded`), so **one back always closes it**.
 * With a half-height stop, Material's sheet takes back from the expanded state as "collapse to half" whenever the
 * content is taller than half the window: a sheet whose content grows after it opened (details that load after it
 * opens)
 * gains that stop while expanded, and on a shorter window (a phone at 450 dpi, a larger font) back only collapsed it.
 *
 * A sheet whose rows open their options inside it (Export) passes [onBack] while one is open: an arrow named
 * [backContentDescription] before the [title]. The system's back is the caller's `BackHandler` in the [content].
 *
 * On wide windows (tablets, unfolded foldables, >= [DialogMinWidth]) the same content opens as a centred dialog
 * (docs/plan/ux.md: "dialogs/side sheets on tablets"): a bottom drawer across a 1280dp screen is far from the hand
 * and stretches the form.
 *
 * No sheet opens over another (ADR 0028 B): one that leads to a second gives it its place, and one that nobody asked
 * for waits in [WaitForSheets].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HfpsBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    backContentDescription: String = "",
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    content: @Composable ColumnScope.() -> Unit,
) {
    CountOpenSheet()
    val body: @Composable ColumnScope.() -> Unit = {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
            if (title != null) SheetTitle(title, onBack, backContentDescription)
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = RevealTheme.typography.small,
                    color = RevealTheme.colors.mutedForeground,
                    modifier = Modifier.padding(start = 2.dp, end = 2.dp, top = 2.dp),
                )
            }
            content()
        }
    }
    val density = LocalDensity.current
    val wide = with(density) { LocalWindowInfo.current.containerSize.width.toDp() } >= DialogMinWidth
    if (wide) {
        Dialog(onDismissRequest = onDismissRequest, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(
                shape = RevealTheme.shapes.card,
                color = RevealTheme.colors.background,
                contentColor = RevealTheme.colors.cardForeground,
                modifier = modifier
                    .widthIn(max = DialogMaxWidth)
                    .padding(24.dp),
            ) {
                Column(Modifier.padding(top = 16.dp), content = body)
            }
        }
        return
    }
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        sheetState = sheetState,
        shape = RevealTheme.shapes.sheet,
        scrimColor = MaterialTheme.colorScheme.scrim.copy(alpha = SCRIM_ALPHA),
        containerColor = RevealTheme.colors.background,
        contentColor = RevealTheme.colors.cardForeground,
        dragHandle = {
            val c = RevealTheme.colors
            Box(Modifier.fillMaxWidth().sheetEdge(c.hairline), Alignment.Center) {
                Box(
                    Modifier
                        .padding(top = 10.dp, bottom = 8.dp)
                        .size(36.dp, 4.dp)
                        .background(lerp(c.card, c.mutedForeground, HANDLE_MIX), RoundedCornerShape(2.dp)),
                )
            }
        },
        content = body,
    )
}

@Composable
private fun SheetTitle(title: String, onBack: (() -> Unit)?, backContentDescription: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) {
            // The arrow's 24dp icon, not its 48dp target, lines up with the groups.
            RevealIconButton(
                icon = PhosphorRegular.ArrowLeft,
                contentDescription = backContentDescription,
                onClick = onBack,
                modifier = Modifier.offset(x = (-10).dp),
            )
        }
        Text(
            title,
            style = RevealTheme.typography.sheetTitle,
            color = RevealTheme.colors.foreground,
            modifier = Modifier
                .then(if (onBack != null) Modifier.offset(x = (-8).dp) else Modifier.padding(top = 4.dp))
                .padding(horizontal = 2.dp)
                .semantics { heading() },
        )
    }
}

/**
 * A sheet's buttons, at its end: the cancel ([SecondaryButton]) first, the confirm last. When they do not fit side by
 * side with each text on one line (large fonts), one under the other across the sheet.
 */
@Composable
fun HfpsSheetActions(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Layout(content, modifier.fillMaxWidth().padding(top = 16.dp)) { buttons, constraints ->
        val gap = 8.dp.roundToPx()
        val width = constraints.maxWidth
        val gaps = gap * (buttons.size - 1).coerceAtLeast(0)
        val beside = buttons.sumOf { it.maxIntrinsicWidth(Constraints.Infinity) } + gaps <= width
        val each = if (beside) Constraints(maxWidth = width) else Constraints.fixedWidth(width)
        val placed = buttons.map { it.measure(each) }
        val height = if (beside) placed.maxOfOrNull { it.height } ?: 0 else placed.sumOf { it.height } + gaps
        layout(width, height) {
            var x = if (beside) width - placed.sumOf { it.width } - gaps else 0
            var y = 0
            for (button in placed) {
                button.placeRelative(x, y)
                if (beside) x += button.width + gap else y += button.height + gap
            }
        }
    }
}

/**
 * A question as a sheet: [title], the [body] that says what happens, [cancelLabel] and the [confirmLabel] button, red
 * when [destructive]. Confirming does not dismiss: [onConfirm] closes it. The cancel button
 * calls [onCancel], for a "no" that is an answer of its own. [extra] goes under the body.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HfpsConfirmSheet(
    title: String,
    body: String,
    confirmLabel: String,
    cancelLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    confirmModifier: Modifier = Modifier,
    cancelModifier: Modifier = Modifier,
    destructive: Boolean = false,
    onCancel: () -> Unit = onDismiss,
    extra: @Composable ColumnScope.() -> Unit = {},
) {
    HfpsBottomSheet(onDismissRequest = onDismiss, title = title, modifier = modifier) {
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(top = 8.dp)) {
            HfpsIntro(body)
            extra()
        }
        HfpsSheetActions {
            SecondaryButton(cancelLabel, onCancel, cancelModifier)
            if (destructive) {
                DestructiveButton(confirmLabel, onConfirm, confirmModifier)
            } else {
                PrimaryButton(confirmLabel, onConfirm, confirmModifier)
            }
        }
    }
}

/**
 * The sheet's outline, from its first row: the page behind has the sheet's own colour, and Material moves the sheet
 * inside its modifier, so the edge is drawn in it. The sheet clips it to its shape: half of the stroke, one hairline.
 */
private fun Modifier.sheetEdge(color: Color) = drawBehind {
    drawRoundRect(
        color,
        size = Size(size.width, BELOW_ANY_WINDOW),
        cornerRadius = CornerRadius(SHEET_RADIUS.toPx()),
        style = Stroke(2.dp.toPx()),
    )
}

private val SHEET_RADIUS = 16.dp
private const val BELOW_ANY_WINDOW = 100_000f

/** Behind a phone's sheet, in both themes. */
private const val SCRIM_ALPHA = 0.5f

/** From this window width the sheet is a dialog (the editor's and library's tablet layouts start here too). */
val DialogMinWidth = 840.dp
private val DialogMaxWidth = 560.dp

/** The handle's colour: between the card and the muted text (the switch's off track too). */
internal const val HANDLE_MIX = 0.45f
