package dev.hfps.reveal.feature.settings.sync

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.hfps.reveal.data.library.LibraryRepository
import dev.hfps.reveal.designsystem.components.HfpsBottomSheet
import dev.hfps.reveal.designsystem.components.HfpsGroup
import dev.hfps.reveal.designsystem.components.HfpsListRow
import dev.hfps.reveal.designsystem.components.HfpsSwitchRow
import dev.hfps.reveal.designsystem.components.RowMark
import dev.hfps.reveal.feature.settings.R
import dev.hfps.reveal.feature.settings.SettingsPage
import dev.hfps.reveal.feature.settings.folders.BackupModeRow
import dev.hfps.reveal.sync.SyncRepository
import dev.hfps.reveal.sync.SyncStatus
import dev.hfps.reveal.sync.account.SyncOptions
import dev.hfps.reveal.sync.work.SyncScheduler
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Everything "Backup and sync" shows: what goes to the server, and when (ADR 0018). */
@Immutable
data class BackupUiState(
    val paired: Boolean = false,
    val options: SyncOptions = SyncOptions(),
    val status: SyncStatus = SyncStatus(),
    /** "Photos opened from other apps": everything (true) or only edited photos (the default, FIX/W). */
    val handoffBackup: Boolean = false,
)

/** What "Backup and sync" can ask for. */
@Immutable
data class BackupActions(
    val onBack: (() -> Unit)? = {},
    val onOptions: (SyncOptions) -> Unit = {},
    val onHandoffBackup: (Boolean) -> Unit = {},
    /** Not paired: opens "Photo server". */
    val onServer: () -> Unit = {},
)

/** Test tags of "Backup and sync" (the switches keep their [SyncTags]). */
object BackupTags {
    const val SCREEN = "backup_screen"
    const val PAIR = "backup_pair"
    const val WAITING = "backup_waiting"
    const val WHAT = "backup_what"
}

@HiltViewModel
class BackupSyncViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val sync: SyncRepository,
    private val library: LibraryRepository,
) : ViewModel() {
    val state: StateFlow<BackupUiState> = combine(
        sync.account,
        sync.options,
        sync.status,
        library.handoffBackup(),
    ) { account, options, status, handoffBackup ->
        BackupUiState(paired = account != null, options = options, status = status, handoffBackup = handoffBackup)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(STOP_MS),
        BackupUiState(paired = sync.account.value != null),
    )

    fun setOptions(options: SyncOptions) {
        sync.setOptions(options)
        SyncScheduler.blobs(context)
    }

    fun setHandoffBackup(everything: Boolean) {
        viewModelScope.launch {
            library.setHandoffBackup(everything)
            SyncScheduler.blobs(context)
        }
    }

    private companion object {
        const val STOP_MS = 5_000L
    }
}

@Composable
fun BackupSyncScreen(
    onBack: (() -> Unit)?,
    onServer: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: BackupSyncViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    BackupSyncContent(
        state = state,
        actions = BackupActions(
            onBack = onBack,
            onOptions = viewModel::setOptions,
            onHandoffBackup = viewModel::setHandoffBackup,
            onServer = onServer,
        ),
        modifier = modifier,
    )
}

/** Stateless "Backup and sync" (screenshots, tests). */
@Composable
fun BackupSyncContent(state: BackupUiState, actions: BackupActions, modifier: Modifier = Modifier) {
    SettingsPage(
        title = stringResource(R.string.backup_title),
        onBack = actions.onBack,
        tag = BackupTags.SCREEN,
        modifier = modifier,
    ) {
        if (state.paired) {
            Paired(state, actions)
        } else {
            HfpsGroup(footnote = stringResource(R.string.backup_not_paired)) {
                HfpsListRow(
                    title = stringResource(R.string.server_title),
                    value = stringResource(R.string.hub_server_off),
                    mark = RowMark.Screen,
                    onClick = actions.onServer,
                    modifier = Modifier.testTag(BackupTags.PAIR),
                )
            }
        }
    }
}

@Composable
private fun Paired(state: BackupUiState, actions: BackupActions) {
    val options = state.options
    HfpsGroup {
        HfpsSwitchRow(
            title = stringResource(R.string.sync_originals),
            checked = options.originals,
            onCheckedChange = { actions.onOptions(options.copy(originals = it)) },
            modifier = Modifier.testTag(SyncTags.ORIGINALS),
        )
        // Hand-offs: the folders' two modes; a choice only with originals on.
        BackupModeRow(
            title = stringResource(R.string.sync_handoff_backup),
            everything = state.handoffBackup,
            enabled = options.originals,
            onChange = actions.onHandoffBackup,
            tag = SyncTags.HANDOFF_BACKUP,
        )
        HfpsSwitchRow(
            title = stringResource(R.string.sync_edited_previews),
            checked = options.editedPreviews,
            onCheckedChange = { actions.onOptions(options.copy(editedPreviews = it)) },
            modifier = Modifier.testTag(SyncTags.EDITED_PREVIEWS),
        )
        // Rules both kinds of upload above; smart previews and edits go over any network.
        HfpsSwitchRow(
            title = stringResource(R.string.sync_wifi_only),
            checked = options.originalsWifiOnly,
            enabled = options.originals || options.editedPreviews,
            onCheckedChange = { actions.onOptions(options.copy(originalsWifiOnly = it)) },
            modifier = Modifier.testTag(SyncTags.WIFI_ONLY),
        )
        HfpsSwitchRow(
            title = stringResource(R.string.sync_previews),
            checked = options.previews,
            onCheckedChange = { actions.onOptions(options.copy(previews = it)) },
            modifier = Modifier.testTag(SyncTags.PREVIEWS),
        )
    }
    HfpsGroup {
        val waiting = state.status.uploadsPending
        if (waiting > 0) {
            HfpsListRow(
                title = stringResource(R.string.backup_waiting),
                value = pluralStringResource(
                    R.plurals.backup_waiting_files,
                    waiting,
                    size(LocalContext.current, state.status.uploadBytesPending),
                    waiting,
                ),
                modifier = Modifier.testTag(BackupTags.WAITING),
            )
        }
        WhatSyncsRow()
    }
}

/** What each switch above sends, in a sheet: their names alone do not say it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WhatSyncsRow() {
    var open by rememberSaveable { mutableStateOf(false) }
    val title = stringResource(R.string.sync_section_what)
    HfpsListRow(
        title = title,
        mark = RowMark.Screen,
        onClick = { open = true },
        modifier = Modifier.testTag(BackupTags.WHAT),
    )
    if (open) {
        HfpsBottomSheet(onDismissRequest = { open = false }, title = title) {
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                HfpsGroup {
                    for ((name, what) in WHAT_SYNCS) {
                        HfpsListRow(title = stringResource(name), subtitle = stringResource(what))
                    }
                }
            }
        }
    }
}

private val WHAT_SYNCS = listOf(
    R.string.backup_edits to R.string.sync_edits_always,
    R.string.backup_section_originals to R.string.sync_originals_subtitle,
    R.string.sync_edited_previews to R.string.sync_edited_previews_subtitle,
    R.string.sync_wifi_only to R.string.sync_wifi_only_subtitle,
    R.string.sync_previews to R.string.sync_previews_subtitle,
)
