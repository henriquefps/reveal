package dev.hfps.reveal.feature.settings.sync

import android.content.Context
import android.text.format.DateUtils
import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.hfps.reveal.designsystem.components.HfpsBottomSheet
import dev.hfps.reveal.designsystem.components.HfpsConfirmSheet
import dev.hfps.reveal.designsystem.components.HfpsGroup
import dev.hfps.reveal.designsystem.components.HfpsIntro
import dev.hfps.reveal.designsystem.components.HfpsListRow
import dev.hfps.reveal.designsystem.components.RowMark
import dev.hfps.reveal.designsystem.components.RowPadding
import dev.hfps.reveal.designsystem.components.RowTone
import dev.hfps.reveal.designsystem.components.SecondaryButton
import dev.hfps.reveal.designsystem.icons.PhosphorRegular
import dev.hfps.reveal.designsystem.theme.RevealTheme
import dev.hfps.reveal.feature.settings.GroupTextField
import dev.hfps.reveal.feature.settings.InfoSheet
import dev.hfps.reveal.feature.settings.R
import dev.hfps.reveal.feature.settings.SettingsEntry
import dev.hfps.reveal.feature.settings.SettingsPage
import dev.hfps.reveal.feature.settings.SettingsWarning
import dev.hfps.reveal.sync.ClaimException
import dev.hfps.reveal.sync.PairException
import dev.hfps.reveal.sync.PairProblem
import dev.hfps.reveal.sync.ServerSwitchException
import dev.hfps.reveal.sync.SyncProblem
import dev.hfps.reveal.sync.SyncRepository
import dev.hfps.reveal.sync.SyncStatus
import dev.hfps.reveal.sync.account.PairingLink
import dev.hfps.reveal.sync.account.SyncAccount
import dev.hfps.reveal.sync.api.DeviceCandidate
import dev.hfps.reveal.sync.work.SyncScheduler
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Pairing in progress or its failure. */
sealed interface PairingState {
    data object Idle : PairingState

    data object Scanning : PairingState

    data object Working : PairingState

    data class Failed(val problem: PairProblem) : PairingState

    /**
     * The link is for the paired server at another host (ADR 0018 "W5 (f)"): reuse this device's key there only if the
     * user says it is the same server. [protected] false (neither https nor private) adds a warning.
     */
    data class ConfirmKeyReuse(val host: String, val protected: Boolean = false) : PairingState

    /**
     * A code without `server=` paired with another server while paired (ADR 0018 "W5 (g)"): switch (forget this
     * server's sync state) or cancel. A device named [deviceName] is already registered on [serverName].
     */
    data class ConfirmSwitch(val serverName: String, val deviceName: String) : PairingState
}

/** Everything the Photo server screen shows. */
@Immutable
data class SyncUiState(
    val account: SyncAccount? = null,
    val status: SyncStatus = SyncStatus(),
    val pairing: PairingState = PairingState.Idle,
    /** Right after pairing: phones of the same model another app paired from (Hoard ADR 0017's one question). */
    val samePhone: List<DeviceCandidate> = emptyList(),
    /** The server's version, asked when its sheet opens; null until it answers. */
    val serverVersion: String? = null,
)

/** What the Photo server screen can ask for. */
@Immutable
data class SyncActions(
    val onBack: (() -> Unit)? = {},
    val onScan: () -> Unit = {},
    val onScanned: (String) -> Unit = {},
    val onCancelScan: () -> Unit = {},
    /** The pairing sheet was closed: its error goes (a pairing under way goes on). */
    val onPairDismissed: () -> Unit = {},
    val onPaste: (String) -> Unit = {},
    val onSyncNow: () -> Unit = {},
    val onUnpair: () -> Unit = {},
    val onThisDevice: () -> Unit = {},
    val onServerDetails: () -> Unit = {},
    val onSamePhone: (String) -> Unit = {},
    val onNotSamePhone: () -> Unit = {},
    /** The answer to [PairingState.ConfirmKeyReuse]: true = same server, false = pair as a new device. */
    val onKeyReuse: (Boolean) -> Unit = {},
    val onKeyReuseCancel: () -> Unit = {},
    /**
     * After the Unpair confirmation opened by "Switch server" ([PairProblem.PAIRED_ELSEWHERE]): pair, and only then
     * forget the paired server.
     */
    val onSwitchServer: () -> Unit = {},
    /** The answer to [PairingState.ConfirmSwitch]: true = switch, false = keep the paired server. */
    val onConfirmSwitch: (Boolean) -> Unit = {},
)

/** Test tags of the Photo server screen (the Sync screen before the settings hub; the backup switches' tags too). */
object SyncTags {
    const val SCREEN = "sync_screen"
    const val SCAN = "sync_scan"
    const val SCANNER = "sync_scanner"
    const val LINK = "sync_link"
    const val PAIR = "sync_pair"
    const val PAIR_ERROR = "sync_pair_error"
    const val SERVER = "sync_server"
    const val SERVER_SHEET = "sync_server_sheet"
    const val ADDRESS = "sync_address"

    /** "Pair" of an unpaired phone: opens the sheet with the scanner and the link. */
    const val PAIR_OPEN = "sync_pair_open"
    const val STATUS = "sync_status"
    const val PROBLEM = "sync_problem"
    const val PREVIEWS = "sync_previews"
    const val ORIGINALS = "sync_originals"
    const val EDITED_PREVIEWS = "sync_edited_previews"
    const val WIFI_ONLY = "sync_wifi_only"
    const val SYNC_NOW = "sync_now"
    const val UNPAIR = "sync_unpair"
    const val UNPAIR_SHEET = "sync_unpair_sheet"
    const val UNPAIR_CONFIRM = "sync_unpair_confirm"

    const val HANDOFF_BACKUP = "sync_handoff_backup"
    const val SAME_PHONE = "sync_same_phone"
    const val SAME_PHONE_YES = "sync_same_phone_yes"
    const val SAME_PHONE_NO = "sync_same_phone_no"
    const val PAIR_AGAIN = "sync_pair_again"
    const val PAIR_SHEET = "sync_pair_sheet"
    const val KEY_REUSE = "sync_key_reuse"
    const val KEY_REUSE_YES = "sync_key_reuse_yes"
    const val KEY_REUSE_NO = "sync_key_reuse_no"
    const val KEY_REUSE_CANCEL = "sync_key_reuse_cancel"
    const val SWITCH_SERVER = "sync_switch_server"
    const val SWITCH = "sync_switch"
    const val SWITCH_YES = "sync_switch_yes"
    const val SWITCH_NO = "sync_switch_no"

    fun folder(id: Long) = "sync_folder_$id"
}

@HiltViewModel
class SyncSettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val sync: SyncRepository,
) : ViewModel() {
    private val pairing = MutableStateFlow<PairingState>(PairingState.Idle)
    private val serverVersion = MutableStateFlow<String?>(null)

    val state: StateFlow<SyncUiState> = combine(
        sync.account,
        sync.status,
        pairing,
        sync.pairCandidates,
        serverVersion,
    ) { account, status, pairingState, samePhone, version ->
        SyncUiState(account, status, pairingState, samePhone, version)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), SyncUiState())

    /** Asks the server its version (`GET /v1/server`), for the server's sheet; offline: none is shown. */
    fun loadServer() {
        serverVersion.value = null
        viewModelScope.launch(Dispatchers.IO) {
            serverVersion.value = runCatching { sync.api()?.server()?.version }.getOrNull()
        }
    }

    fun scan() = pairing.update { PairingState.Scanning }

    fun cancelScan() = pairing.update { PairingState.Idle }

    /** The pairing sheet was closed: an error or an open scanner goes; a pairing under way goes on. */
    fun dismissPairing() {
        if (pairing.value == PairingState.Working) return
        switching = null
        pairing.value = PairingState.Idle
    }

    /** The link waiting for the answer to [PairingState.ConfirmKeyReuse]. */
    private var confirming: PairingLink? = null

    /** The code for another server waiting for "Switch server" ([PairProblem.PAIRED_ELSEWHERE]). */
    private var switching: PairingLink? = null

    /**
     * Pairs with the link of a scanned QR or a pasted text; a link for the paired server at another host asks first
     * whether it is the same server ([PairingState.ConfirmKeyReuse]).
     */
    fun pair(text: String) {
        val link = PairingLink.parse(text)
        if (link == null) {
            pairing.update { PairingState.Failed(PairProblem.INVALID_LINK) }
            return
        }
        pairing.update { PairingState.Working }
        viewModelScope.launch {
            val question = sync.keyReuseQuestion(link)
            if (question != null) {
                confirming = link
                pairing.update { PairingState.ConfirmKeyReuse(question.host, question.protected) }
            } else {
                pair(link, SyncRepository.KeyReuse.AUTO)
            }
        }
    }

    /**
     * "Switch server", confirmed in the Unpair dialog: pair with the code, and only once that worked forget the paired
     * server. A failed pairing keeps the paired server and shows the error.
     */
    fun switchServer() {
        val link = switching ?: return
        switching = null
        pairing.update { PairingState.Working }
        viewModelScope.launch {
            try {
                sync.pairSwitching(link)
                pairing.update { PairingState.Idle }
                SyncScheduler.now(context)
            } catch (e: PairException) {
                pairing.update { PairingState.Failed(e.problem) }
            }
        }
    }

    /** The answer to [PairingState.ConfirmSwitch]: switch to the server just paired, or keep the paired one. */
    fun confirmSwitch(switch: Boolean) {
        if (!switch) {
            sync.cancelSwitch()
            pairing.update { PairingState.Idle }
            return
        }
        pairing.update { PairingState.Working }
        viewModelScope.launch {
            if (sync.switchServer() != null) {
                pairing.update { PairingState.Idle }
                SyncScheduler.now(context)
            } else {
                pairing.update { PairingState.Idle }
            }
        }
    }

    override fun onCleared() {
        // A switch nobody answered: the paired server stays, the other server's key is dropped.
        sync.cancelSwitch()
    }

    /** The user's answer: the same server (reuse the key) or not (a normal pairing as a new device). */
    fun answerKeyReuse(same: Boolean) {
        val link = confirming ?: return
        confirming = null
        pairing.update { PairingState.Working }
        viewModelScope.launch {
            pair(link, if (same) SyncRepository.KeyReuse.CONFIRMED else SyncRepository.KeyReuse.DECLINED)
        }
    }

    fun cancelKeyReuse() {
        confirming = null
        pairing.update { PairingState.Idle }
    }

    private suspend fun pair(link: PairingLink, keyReuse: SyncRepository.KeyReuse) {
        try {
            sync.pair(link, keyReuse)
            pairing.update { PairingState.Idle }
            SyncScheduler.now(context)
        } catch (e: PairException) {
            switching = link.takeIf { e.problem == PairProblem.PAIRED_ELSEWHERE }
            pairing.update { PairingState.Failed(e.problem) }
        } catch (e: ServerSwitchException) {
            pairing.update { PairingState.ConfirmSwitch(e.serverName, e.deviceName) }
        }
    }

    fun syncNow() {
        SyncScheduler.now(context)
        SyncScheduler.blobs(context)
    }

    fun unpair() {
        viewModelScope.launch { sync.unpair() }
    }

    /** "Same phone": joins the other app's phone (Hoard ADR 0017); a refusal leaves it for the This device screen. */
    fun samePhone(physicalDeviceId: String) {
        viewModelScope.launch {
            try {
                sync.claim(physicalDeviceId)
            } catch (@Suppress("SwallowedException") e: ClaimException) {
                sync.dismissCandidates()
            }
        }
    }

    fun notSamePhone() = sync.dismissCandidates()

    private companion object {
        const val STOP_MS = 5_000L
    }
}

@Composable
fun PhotoServerScreen(
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    onThisDevice: () -> Unit = {},
    viewModel: SyncSettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    PhotoServerContent(
        state = state,
        actions = SyncActions(
            onBack = onBack,
            onScan = viewModel::scan,
            onScanned = viewModel::pair,
            onCancelScan = viewModel::cancelScan,
            onPairDismissed = viewModel::dismissPairing,
            onPaste = viewModel::pair,
            onSyncNow = viewModel::syncNow,
            onUnpair = viewModel::unpair,
            onThisDevice = onThisDevice,
            onServerDetails = viewModel::loadServer,
            onSamePhone = viewModel::samePhone,
            onNotSamePhone = viewModel::notSamePhone,
            onKeyReuse = viewModel::answerKeyReuse,
            onKeyReuseCancel = viewModel::cancelKeyReuse,
            onSwitchServer = viewModel::switchServer,
            onConfirmSwitch = viewModel::confirmSwitch,
        ),
        modifier = modifier,
    )
}

/** Stateless Photo server screen (screenshots, tests). [now] formats "last sync" (fixed in screenshots). */
@Suppress("LongMethod", "CyclomaticComplexMethod")
@Composable
fun PhotoServerContent(
    state: SyncUiState,
    actions: SyncActions,
    modifier: Modifier = Modifier,
    now: Long = System.currentTimeMillis(),
) {
    val account = state.account
    val pairing = state.pairing
    var unpair by rememberSaveable { mutableStateOf(false) }
    // The Unpair confirmation opened by "Switch server": confirming it also pairs with the other server's code.
    var switchServer by rememberSaveable { mutableStateOf(false) }
    // The pairing sheet, also for a new code (the same server at a new address, ADR 0018 "W5 (f)"): closes once the
    // account changes.
    var pair by rememberSaveable(account?.url, account?.deviceId) { mutableStateOf(false) }
    // Kept out of the sheet: a question may take its place, and it is another sheet on a wide window.
    var link by rememberSaveable(account?.url, account?.deviceId) { mutableStateOf("") }
    var busy by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(pairing) {
        // A pairing that went through closes the sheet; a failure keeps it open with its error.
        if (busy && pairing == PairingState.Idle) pair = false
        busy = pairing == PairingState.Working
    }
    SettingsPage(
        title = stringResource(R.string.server_title),
        onBack = actions.onBack,
        tag = SyncTags.SCREEN,
        modifier = modifier,
    ) {
        if (account == null) {
            HfpsIntro(stringResource(R.string.sync_intro), Modifier.padding(top = 8.dp))
            HfpsGroup {
                HfpsListRow(
                    title = stringResource(R.string.sync_pair_open),
                    icon = PhosphorRegular.QrCode,
                    value = pairingValue(pairing),
                    mark = RowMark.Screen,
                    onClick = { pair = true },
                    modifier = Modifier.testTag(SyncTags.PAIR_OPEN),
                )
            }
        } else {
            Paired(
                account = account,
                state = state,
                actions = actions,
                now = now,
                onPairAgain = { pair = true },
                onUnpair = {
                    switchServer = false
                    unpair = true
                },
            )
        }
    }
    val asking = pairing is PairingState.ConfirmKeyReuse || pairing is PairingState.ConfirmSwitch
    // A failure shows its sheet even when it was closed while pairing.
    val pairSheet = pair || pairing is PairingState.Failed
    if (pairSheet && !unpair && !asking) {
        PairSheet(
            again = account != null,
            pairing = pairing,
            link = link,
            onLink = { link = it.take(MAX_LINK) },
            actions = actions,
            onSwitchServer = {
                switchServer = true
                unpair = true
            },
            onDismiss = {
                pair = false
                actions.onPairDismissed()
            },
        )
    }
    if (account != null) {
        if (unpair) {
            UnpairSheet(
                account = account,
                pending = state.status.pending,
                onConfirm = {
                    unpair = false
                    if (switchServer) {
                        // The sheet shows the switch's progress and, if it fails, why; it closes with the account.
                        pair = true
                        actions.onSwitchServer()
                    } else {
                        actions.onUnpair()
                    }
                    switchServer = false
                },
                onDismiss = { unpair = false },
            )
        }
        SamePhoneSheet(state.samePhone, onJoin = actions.onSamePhone, onDismiss = actions.onNotSamePhone)
        if (pairing is PairingState.ConfirmSwitch) {
            SwitchServerSheet(pairing, account, onAnswer = actions.onConfirmSwitch)
        }
    }
    if (pairing is PairingState.ConfirmKeyReuse) {
        KeyReuseSheet(
            pairing,
            onAnswer = {
                pair = true
                actions.onKeyReuse(it)
            },
            onDismiss = actions.onKeyReuseCancel,
        )
    }
}

/** Unpair, confirmed: what Reveal forgets, what stays, and what the server has not received yet ([pending]). */
@Composable
private fun UnpairSheet(account: SyncAccount, pending: Int, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val waiting = if (pending > 0) pluralStringResource(R.plurals.sync_unpair_pending, pending, pending) else null
    HfpsConfirmSheet(
        title = stringResource(R.string.sync_unpair_title, name(account)),
        body = listOfNotNull(stringResource(R.string.sync_unpair_body), waiting).joinToString("\n\n"),
        confirmLabel = stringResource(R.string.sync_unpair),
        cancelLabel = stringResource(R.string.sync_cancel),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        destructive = true,
        modifier = Modifier.testTag(SyncTags.UNPAIR_SHEET),
        confirmModifier = Modifier.testTag(SyncTags.UNPAIR_CONFIRM),
    )
}

@Composable
private fun name(account: SyncAccount): String =
    account.serverName.ifBlank { stringResource(R.string.sync_server_unnamed) }

/** "Pairing…" on the row that opens the pairing sheet, for when the sheet was closed meanwhile. */
@Composable
private fun pairingValue(pairing: PairingState): String? =
    if (pairing == PairingState.Working) stringResource(R.string.sync_pairing) else null

/**
 * Scan or paste a pairing link, then its error. [again]: this phone is paired already (the same server at a new address
 * keeps its history, ADR 0018 "W5 (f)"); a code for another server then offers "Switch server" ([onSwitchServer]).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PairSheet(
    again: Boolean,
    pairing: PairingState,
    link: String,
    onLink: (String) -> Unit,
    actions: SyncActions,
    onSwitchServer: () -> Unit,
    onDismiss: () -> Unit,
) {
    HfpsBottomSheet(
        onDismissRequest = onDismiss,
        title = stringResource(if (again) R.string.sync_pair_again else R.string.sync_pair_title),
        subtitle = stringResource(if (again) R.string.sync_pair_again_hint else R.string.sync_intro_server),
        modifier = Modifier.testTag(SyncTags.PAIR_SHEET),
    ) {
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            PairControls(pairing, link, onLink, actions)
            if (pairing is PairingState.Failed) {
                Text(
                    stringResource(pairing.problem.text()),
                    style = RevealTheme.typography.small,
                    color = RevealTheme.colors.destructive,
                    modifier = Modifier
                        .padding(start = RowPadding, end = RowPadding, top = 8.dp)
                        .testTag(SyncTags.PAIR_ERROR),
                )
                if (again && pairing.problem == PairProblem.PAIRED_ELSEWHERE) {
                    HfpsGroup {
                        HfpsListRow(
                            title = stringResource(R.string.sync_switch_server),
                            tone = RowTone.Action,
                            onClick = onSwitchServer,
                            modifier = Modifier.testTag(SyncTags.SWITCH_SERVER),
                        )
                    }
                }
            }
        }
    }
}

/** The scanner, and the link with its button. */
@Composable
private fun PairControls(pairing: PairingState, link: String, onLink: (String) -> Unit, actions: SyncActions) {
    val busy = pairing == PairingState.Working || pairing is PairingState.ConfirmKeyReuse ||
        pairing is PairingState.ConfirmSwitch
    HfpsGroup {
        if (pairing == PairingState.Scanning) {
            PairingScanner(onLink = actions.onScanned, onClose = actions.onCancelScan)
        } else {
            HfpsListRow(
                title = stringResource(R.string.sync_scan),
                icon = PhosphorRegular.QrCode,
                tone = RowTone.Action,
                onClick = actions.onScan,
                enabled = !busy,
                modifier = Modifier.testTag(SyncTags.SCAN),
            )
        }
    }
    HfpsGroup {
        Column(Modifier.padding(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            GroupTextField(
                label = stringResource(R.string.sync_link_label),
                value = link,
                onChange = onLink,
                tag = SyncTags.LINK,
                placeholder = stringResource(R.string.sync_link_hint),
            )
            SecondaryButton(
                text = stringResource(if (busy) R.string.sync_pairing else R.string.sync_pair),
                onClick = { actions.onPaste(link) },
                icon = PhosphorRegular.LinkSimple,
                enabled = link.isNotBlank() && !busy,
                modifier = Modifier.padding(horizontal = 12.dp).fillMaxWidth().testTag(SyncTags.PAIR),
            )
        }
    }
}

@Composable
private fun Paired(
    account: SyncAccount,
    state: SyncUiState,
    actions: SyncActions,
    now: Long,
    onPairAgain: () -> Unit,
    onUnpair: () -> Unit,
) {
    val status = state.status
    var details by rememberSaveable { mutableStateOf(false) }
    HfpsGroup {
        HfpsListRow(
            title = stringResource(R.string.sync_section_server),
            value = name(account),
            mark = RowMark.Screen,
            onClick = {
                actions.onServerDetails()
                details = true
            },
            modifier = Modifier.testTag(SyncTags.SERVER),
        )
        HfpsListRow(
            title = stringResource(R.string.sync_last),
            value = lastSync(status, now),
            modifier = Modifier.testTag(SyncTags.STATUS),
        )
        HfpsListRow(
            title = stringResource(if (status.running) R.string.sync_running else R.string.sync_now),
            tone = RowTone.Action,
            onClick = actions.onSyncNow,
            enabled = !status.running,
            modifier = Modifier.testTag(SyncTags.SYNC_NOW),
        )
    }
    status.problem?.let { SettingsWarning(stringResource(it.text()), Modifier.testTag(SyncTags.PROBLEM)) }
    Address(account)
    HfpsGroup {
        HfpsListRow(
            title = stringResource(R.string.device_title),
            mark = RowMark.Screen,
            onClick = actions.onThisDevice,
            modifier = Modifier.testTag(SettingsEntry.THIS_PHONE.tag),
        )
        HfpsListRow(
            title = stringResource(R.string.sync_pair_again),
            value = pairingValue(state.pairing),
            mark = RowMark.Screen,
            onClick = onPairAgain,
            modifier = Modifier.testTag(SyncTags.PAIR_AGAIN),
        )
    }
    HfpsGroup(footnote = stringResource(R.string.sync_unpair_note)) {
        HfpsListRow(
            title = stringResource(R.string.sync_unpair),
            tone = RowTone.Danger,
            onClick = onUnpair,
            modifier = Modifier.testTag(SyncTags.UNPAIR),
        )
    }
    if (details) ServerSheet(account, state, onDismiss = { details = false })
}

/** The server's address, with what plain HTTP exposes; its sheet has the whole address and how to change it. */
@Composable
private fun Address(account: SyncAccount) {
    var address by rememberSaveable { mutableStateOf(false) }
    HfpsGroup {
        HfpsListRow(
            title = stringResource(R.string.sync_address),
            value = account.url.removePrefix("https://"),
            mark = RowMark.Screen,
            onClick = { address = true },
            modifier = Modifier.testTag(SyncTags.ADDRESS),
        )
    }
    if (account.cleartext) SettingsWarning(stringResource(R.string.sync_cleartext))
    if (address) {
        val advice = if (account.cleartext) stringResource(R.string.sync_cleartext_advice) else null
        val change = stringResource(R.string.sync_address_change)
        InfoSheet(
            stringResource(R.string.sync_address),
            listOfNotNull(account.url, advice, change).joinToString("\n\n"),
            onDismiss = { address = false },
        )
    }
}

/** The server's version, and what it holds of this device. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ServerSheet(account: SyncAccount, state: SyncUiState, onDismiss: () -> Unit) {
    val status = state.status
    HfpsBottomSheet(
        onDismissRequest = onDismiss,
        title = name(account),
        modifier = Modifier.testTag(SyncTags.SERVER_SHEET),
    ) {
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            HfpsGroup {
                state.serverVersion?.let { HfpsListRow(title = stringResource(R.string.sync_version), value = it) }
                if (status.pending > 0) {
                    HfpsListRow(
                        title = stringResource(R.string.sync_waiting),
                        value = pluralStringResource(R.plurals.sync_pending, status.pending, status.pending),
                    )
                }
                HfpsListRow(
                    title = stringResource(R.string.backup_uploaded),
                    value = size(LocalContext.current, status.uploadedBytes),
                )
                HfpsListRow(
                    title = stringResource(R.string.backup_server_only),
                    value = pluralStringResource(R.plurals.backup_photos, status.serverPhotos, status.serverPhotos),
                )
            }
        }
    }
}

/** When the last sync was: "2 minutes ago", "Never". */
@Composable
private fun lastSync(status: SyncStatus, now: Long): String {
    val last = status.lastSyncAt
    return when {
        last == null -> stringResource(R.string.sync_never)
        now - last < DateUtils.MINUTE_IN_MILLIS -> stringResource(R.string.sync_just_now)
        else -> DateUtils.getRelativeTimeSpanString(last, now, DateUtils.MINUTE_IN_MILLIS).toString()
    }
}

private val SyncAccount.cleartext: Boolean get() = url.startsWith("http://", ignoreCase = true)

internal fun SyncProblem.text(): Int = when (this) {
    SyncProblem.OFFLINE -> R.string.sync_problem_offline
    SyncProblem.UNAUTHORIZED -> R.string.sync_problem_unauthorized
    SyncProblem.SERVER_CHANGED -> R.string.sync_problem_server_changed
    SyncProblem.STORAGE_NOT_CONFIGURED -> R.string.sync_problem_storage
    SyncProblem.SERVER_ERROR -> R.string.sync_problem_server
}

private fun PairProblem.text(): Int = when (this) {
    PairProblem.INVALID_LINK -> R.string.sync_pair_invalid_link
    PairProblem.INVALID_TOKEN -> R.string.sync_pair_invalid_token
    PairProblem.OTHER_SERVER -> R.string.sync_pair_other_server
    PairProblem.UNREACHABLE -> R.string.sync_pair_unreachable
    PairProblem.SERVER_ERROR -> R.string.sync_pair_server_error
    PairProblem.PAIRED_ELSEWHERE -> R.string.sync_pair_paired_elsewhere
}

internal fun size(context: Context, bytes: Long): String = Formatter.formatShortFileSize(context, bytes)

private const val MAX_LINK = 2000

/**
 * "Same server at <host>?": reuse this device's key at another host. Where the key would travel unencrypted (neither
 * https nor private), the safe answer is the primary button.
 */
@Composable
private fun KeyReuseSheet(question: PairingState.ConfirmKeyReuse, onAnswer: (Boolean) -> Unit, onDismiss: () -> Unit) {
    val title = stringResource(R.string.sync_key_reuse_title, question.host)
    val body = stringResource(R.string.sync_key_reuse_body)
    val same = stringResource(R.string.sync_key_reuse_yes)
    val new = stringResource(R.string.sync_key_reuse_no)
    if (question.protected) {
        HfpsConfirmSheet(
            title = title,
            body = body,
            confirmLabel = same,
            cancelLabel = new,
            onConfirm = { onAnswer(true) },
            onCancel = { onAnswer(false) },
            onDismiss = onDismiss,
            modifier = Modifier.testTag(SyncTags.KEY_REUSE),
            confirmModifier = Modifier.testTag(SyncTags.KEY_REUSE_YES),
            cancelModifier = Modifier.testTag(SyncTags.KEY_REUSE_NO),
        )
        return
    }
    HfpsConfirmSheet(
        title = title,
        body = body,
        confirmLabel = new,
        cancelLabel = stringResource(R.string.sync_cancel),
        onConfirm = { onAnswer(false) },
        onDismiss = onDismiss,
        modifier = Modifier.testTag(SyncTags.KEY_REUSE),
        confirmModifier = Modifier.testTag(SyncTags.KEY_REUSE_NO),
        cancelModifier = Modifier.testTag(SyncTags.KEY_REUSE_CANCEL),
    ) {
        HfpsGroup {
            HfpsListRow(
                title = same,
                tone = RowTone.Action,
                onClick = { onAnswer(true) },
                modifier = Modifier.testTag(SyncTags.KEY_REUSE_YES),
            )
        }
        SettingsWarning(stringResource(R.string.sync_key_reuse_cleartext))
    }
}

/**
 * "This code is for another server": a code without `server=` paired with another server while paired (ADR 0018
 * "W5 (g)"). Switch = forget this server's sync state and keep the new pairing; Cancel = keep the paired server (the
 * device the other server registered stays there: the sheet says so).
 */
@Composable
private fun SwitchServerSheet(question: PairingState.ConfirmSwitch, account: SyncAccount, onAnswer: (Boolean) -> Unit) {
    val unnamed = stringResource(R.string.sync_server_unnamed)
    val current = account.serverName.ifBlank { unnamed }
    val other = question.serverName.ifBlank { unnamed }
    HfpsConfirmSheet(
        title = stringResource(R.string.sync_switch_title),
        body = stringResource(R.string.sync_switch_body, other, current),
        confirmLabel = stringResource(R.string.sync_switch_yes),
        cancelLabel = stringResource(R.string.sync_cancel),
        onConfirm = { onAnswer(true) },
        onDismiss = { onAnswer(false) },
        modifier = Modifier.testTag(SyncTags.SWITCH),
        confirmModifier = Modifier.testTag(SyncTags.SWITCH_YES),
        cancelModifier = Modifier.testTag(SyncTags.SWITCH_NO),
    ) {
        HfpsIntro(
            stringResource(R.string.sync_switch_registered, question.deviceName, other),
            Modifier.padding(top = 8.dp),
        )
    }
}
