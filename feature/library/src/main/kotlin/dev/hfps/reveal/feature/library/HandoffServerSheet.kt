@file:Suppress("MatchingDeclarationName")

package dev.hfps.reveal.feature.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.hfps.reveal.data.handoff.ServerIssue
import dev.hfps.reveal.designsystem.components.HfpsBottomSheet
import dev.hfps.reveal.designsystem.components.HfpsIntro
import dev.hfps.reveal.designsystem.components.HfpsSheetActions
import dev.hfps.reveal.designsystem.components.PrimaryButton
import dev.hfps.reveal.designsystem.components.SecondaryButton

/** Test tags of the server-reference hand-off notice (ADR 0011 "Amendment W3/H"). */
object HandoffServerTags {
    const val SHEET = "handoff-server-sheet"
    const val PAIR = "handoff-server-pair"
    const val CANCEL = "handoff-server-cancel"
    const val OK = "handoff-server-ok"
}

/**
 * What a hand-off of server references could not do: not paired (offer to pair), paired with another server (name
 * it), the server not answering, and/or [notFound] items the paired one ([serverName]) does not have.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HandoffServerSheet(
    issue: ServerIssue?,
    notFound: Int,
    onPair: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    serverName: String? = null,
) {
    val title = stringResource(
        when (issue) {
            is ServerIssue.NotPaired -> R.string.handoff_server_title_not_paired
            is ServerIssue.OtherServer -> R.string.handoff_server_title_other
            is ServerIssue.Unreachable -> R.string.handoff_server_title_unreachable
            null -> R.string.handoff_server_title_missing
        },
    )
    HfpsBottomSheet(onDismiss, title = title, modifier = modifier) {
        Column(
            Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
                .padding(top = 8.dp)
                .testTag(HandoffServerTags.SHEET),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            when (issue) {
                is ServerIssue.NotPaired -> HfpsIntro(stringResource(R.string.handoff_server_not_paired))

                is ServerIssue.OtherServer ->
                    HfpsIntro(stringResource(R.string.handoff_server_other, issue.serverName.ifBlank { "?" }))

                is ServerIssue.Unreachable -> HfpsIntro(stringResource(R.string.handoff_server_unreachable))

                null -> Unit
            }
            if (notFound > 0) {
                val server = serverName?.ifBlank { null } ?: stringResource(R.string.handoff_server_name)
                HfpsIntro(pluralStringResource(R.plurals.handoff_server_missing, notFound, notFound, server))
            }
        }
        HfpsSheetActions {
            if (issue is ServerIssue.NotPaired) {
                SecondaryButton(
                    stringResource(R.string.handoff_server_cancel),
                    onDismiss,
                    Modifier.testTag(HandoffServerTags.CANCEL),
                )
                PrimaryButton(
                    stringResource(R.string.handoff_server_pair),
                    onPair,
                    Modifier.testTag(HandoffServerTags.PAIR),
                )
            } else {
                PrimaryButton(
                    stringResource(R.string.handoff_server_ok),
                    onDismiss,
                    Modifier.testTag(HandoffServerTags.OK),
                )
            }
        }
    }
}
