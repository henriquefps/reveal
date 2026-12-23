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
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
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
import dev.hfps.reveal.designsystem.components.DestructiveButton
import dev.hfps.reveal.designsystem.components.HfpsBottomSheet
import dev.hfps.reveal.designsystem.components.HfpsGroup
import dev.hfps.reveal.designsystem.components.HfpsIntro
import dev.hfps.reveal.designsystem.components.HfpsListRow
import dev.hfps.reveal.designsystem.components.HfpsSheetActions
import dev.hfps.reveal.designsystem.components.PrimaryButton
import dev.hfps.reveal.designsystem.components.RowMark
import dev.hfps.reveal.designsystem.components.RowPadding
import dev.hfps.reveal.designsystem.components.RowTone
import dev.hfps.reveal.designsystem.components.SecondaryButton
import dev.hfps.reveal.designsystem.icons.PhosphorRegular
import dev.hfps.reveal.designsystem.theme.RevealTheme
import dev.hfps.reveal.feature.settings.GroupTextField
import dev.hfps.reveal.feature.settings.R
import dev.hfps.reveal.feature.settings.SettingsPage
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
import java.net.URI
import javax.inject.Inject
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
)

/** What the Photo server screen can ask for. */
@Immutable
data class SyncActions(
    val onBack: () -> Unit = {},
    val onScan: () -> Unit = {},
    val onScanned: (String) -> Unit = {},
    val onCancelScan: () -> Unit = {},
    val onPaste: (String) -> Unit = {},
    val onSyncNow: () -> Unit = {},
    val onUnpair: () -> Unit = {},
    val onThisDevice: () -> Unit = {},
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
    const val STATUS = "sync_status"
    const val PREVIEWS = "sync_previews"
    const val ORIGINALS = "sync_originals"
    const val EDITED_PREVIEWS = "sync_edited_previews"
    const val WIFI_ONLY = "sync_wifi_only"
    const val SYNC_NOW = "sync_now"
    const val UNPAIR = "sync_unpair"
    const val UNPAIR_SHEET = "sync_unpair_sheet"
    const val UNPAIR_CONFIRM = "sync_unpair_confirm"

    const val HANDOFF_BACKUP = "sync_handoff_backup"
    const val THIS_DEVICE = "sync_this_device"
    const val SAME_PHONE = "sync_same_phone"
    const val SAME_PHONE_YES = "sync_same_phone_yes"
    const val SAME_PHONE_NO = "sync_same_phone_no"
    const val PAIR_AGAIN = "sync_pair_again"
    const val PAIR_AGAIN_SHEET = "sync_pair_again_sheet"
    const val KEY_REUSE = "sync_key_reuse"
    const val KEY_REUSE_YES = "sync_key_reuse_yes"
    const val KEY_REUSE_NO = "sync_key_reuse_no"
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

    val state: StateFlow<SyncUiState> = combine(
        sync.account,
        sync.status,
        pairing,
        sync.pairCandidates,
    ) { account, status, pairingState, samePhone ->
        SyncUiState(account = account, status = status, pairing = pairingState, samePhone = samePhone)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), SyncUiState())

    fun scan() = pairing.update { PairingState.Scanning }

    fun cancelScan() = pairing.update { PairingState.Idle }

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
    onBack: () -> Unit,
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
            onPaste = viewModel::pair,
            onSyncNow = viewModel::syncNow,
            onUnpair = viewModel::unpair,
            onThisDevice = onThisDevice,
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

/**
 * Stateless Photo server screen (screenshots, tests). [now] formats "last sync" (fixed in screenshots);
 * [confirmUnpair] and [pairAgainOpen] open it with that sheet shown.
 */
@Suppress("LongMethod", "CyclomaticComplexMethod")
@Composable
fun PhotoServerContent(
    state: SyncUiState,
    actions: SyncActions,
    modifier: Modifier = Modifier,
    now: Long = System.currentTimeMillis(),
    confirmUnpair: Boolean = false,
    pairAgainOpen: Boolean = false,
) {
    val account = state.account
    val pairing = state.pairing
    var unpair by rememberSaveable { mutableStateOf(confirmUnpair) }
    // The Unpair confirmation opened by "Switch server": confirming it also pairs with the other server's code.
    var switchServer by rememberSaveable { mutableStateOf(false) }
    // "Pair with a new code" (the same server at a new address, ADR 0018 "W5 (f)"): closes once the account changes.
    var pairAgain by rememberSaveable(account?.url, account?.deviceId) { mutableStateOf(pairAgainOpen) }
    var busy by remember { mutableStateOf(false) }
    LaunchedEffect(pairing) {
        // A pairing that went through closes the sheet; a failure keeps it open with its error.
        if (busy && pairing == PairingState.Idle) pairAgain = false
        busy = pairing == PairingState.Working
    }
    SettingsPage(
        title = stringResource(R.string.server_title),
        intro = stringResource(if (account == null) R.string.sync_intro else R.string.server_intro_paired),
        onBack = actions.onBack,
        tag = SyncTags.SCREEN,
        modifier = modifier,
    ) {
        if (account == null) {
            PairControls(pairing, actions)
        } else {
            Paired(
                account = account,
                status = state.status,
                actions = actions,
                now = now,
                onPairAgain = { pairAgain = true },
                onUnpair = {
                    switchServer = false
                    unpair = true
                },
            )
        }
    }
    if (account != null) {
        val asking = pairing is PairingState.ConfirmKeyReuse || pairing is PairingState.ConfirmSwitch
        if (pairAgain && !unpair && !asking) {
            PairAgainSheet(
                pairing = pairing,
                actions = actions,
                onSwitchServer = {
                    switchServer = true
                    unpair = true
                },
                onDismiss = {
                    pairAgain = false
                    if (pairing == PairingState.Scanning) actions.onCancelScan()
                },
            )
        }
        if (unpair) {
            UnpairSheet(
                onConfirm = {
                    unpair = false
                    if (switchServer) {
                        pairAgain = false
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
        KeyReuseSheet(pairing, onAnswer = actions.onKeyReuse, onDismiss = actions.onKeyReuseCancel)
    }
}

/**
 * Scan or paste a pairing link (unpaired, or pairing again with a new code): two groups, then the error.
 * [onSwitchServer] offers "Switch server" when the code is for another server (only while paired).
 */
@Suppress("LongMethod")
@Composable
private fun PairControls(pairing: PairingState, actions: SyncActions, onSwitchServer: (() -> Unit)? = null) {
    var link by rememberSaveable { mutableStateOf("") }
    val busy = pairing == PairingState.Working || pairing is PairingState.ConfirmKeyReuse ||
        pairing is PairingState.ConfirmSwitch
    HfpsGroup(
        title = stringResource(R.string.sync_section_pair),
        footnote = stringResource(R.string.sync_intro_server),
    ) {
        if (pairing == PairingState.Scanning) {
            PairingScanner(onLink = actions.onScanned, onClose = actions.onCancelScan)
        } else {
            HfpsListRow(
                title = stringResource(R.string.sync_scan),
                subtitle = stringResource(R.string.sync_scan_subtitle),
                icon = PhosphorRegular.QrCode,
                tone = RowTone.Action,
                onClick = actions.onScan,
                enabled = !busy,
                modifier = Modifier.testTag(SyncTags.SCAN),
            )
        }
    }
    HfpsGroup(title = stringResource(R.string.sync_section_link)) {
        Column(Modifier.padding(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            GroupTextField(
                label = stringResource(R.string.sync_link_label),
                value = link,
                onChange = { link = it.take(MAX_LINK) },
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
    if (pairing is PairingState.Failed) {
        Text(
            stringResource(pairing.problem.text()),
            style = RevealTheme.typography.small,
            color = RevealTheme.colors.destructive,
            modifier = Modifier.padding(start = RowPadding, end = RowPadding, top = 8.dp).testTag(SyncTags.PAIR_ERROR),
        )
        if (pairing.problem == PairProblem.PAIRED_ELSEWHERE && onSwitchServer != null) {
            HfpsGroup {
                HfpsListRow(
                    title = stringResource(R.string.sync_switch_server),
                    icon = PhosphorRegular.Swap,
                    tone = RowTone.Action,
                    onClick = onSwitchServer,
                    modifier = Modifier.testTag(SyncTags.SWITCH_SERVER),
                )
            }
        }
    }
}

@Suppress("LongParameterList", "LongMethod")
@Composable
private fun Paired(
    account: SyncAccount,
    status: SyncStatus,
    actions: SyncActions,
    now: Long,
    onPairAgain: () -> Unit,
    onUnpair: () -> Unit,
) {
    HfpsGroup(
        title = stringResource(R.string.sync_section_server),
        footnote = if (account.url.startsWith("http://", ignoreCase = true)) {
            stringResource(R.string.sync_cleartext)
        } else {
            null
        },
        footnoteColor = RevealTheme.colors.warning,
    ) {
        HfpsListRow(
            title = account.serverName.ifBlank { stringResource(R.string.sync_server_unnamed) },
            subtitle = host(account.url),
            modifier = Modifier.testTag(SyncTags.SERVER),
        )
        HfpsListRow(
            title = statusTitle(status, now),
            subtitle = statusSubtitle(status),
            icon = when {
                status.problem != null -> PhosphorRegular.CloudSlash
                status.pending > 0 || status.running -> PhosphorRegular.CloudArrowUp
                else -> PhosphorRegular.CloudCheck
            },
            iconTint = if (status.problem != null) RevealTheme.colors.warning else null,
            modifier = Modifier.testTag(SyncTags.STATUS),
        )
        HfpsListRow(
            title = stringResource(R.string.sync_now),
            subtitle = stringResource(R.string.sync_now_subtitle),
            icon = PhosphorRegular.ArrowsClockwise,
            tone = RowTone.Action,
            onClick = actions.onSyncNow,
            enabled = !status.running,
            modifier = Modifier.testTag(SyncTags.SYNC_NOW),
        )
    }
    HfpsGroup(title = stringResource(R.string.sync_section_device)) {
        HfpsListRow(
            title = stringResource(R.string.device_title),
            subtitle = stringResource(R.string.device_row_subtitle),
            icon = PhosphorRegular.DeviceMobile,
            mark = RowMark.Screen,
            onClick = actions.onThisDevice,
            modifier = Modifier.testTag(SyncTags.THIS_DEVICE),
        )
        HfpsListRow(
            title = stringResource(R.string.sync_pair_again),
            subtitle = stringResource(R.string.sync_pair_again_subtitle),
            icon = PhosphorRegular.QrCode,
            onClick = onPairAgain,
            modifier = Modifier.testTag(SyncTags.PAIR_AGAIN),
        )
    }
    HfpsGroup(
        title = stringResource(R.string.sync_section_unpair),
        footnote = stringResource(R.string.sync_unpair_body),
    ) {
        HfpsListRow(
            title = stringResource(R.string.sync_unpair),
            icon = PhosphorRegular.LinkBreak,
            tone = RowTone.Danger,
            onClick = onUnpair,
            modifier = Modifier.testTag(SyncTags.UNPAIR),
        )
    }
}

/** "Pair with a new code": the same server at a new address keeps this device's history (ADR 0018 "W5 (f)"). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PairAgainSheet(
    pairing: PairingState,
    actions: SyncActions,
    onSwitchServer: () -> Unit,
    onDismiss: () -> Unit,
) {
    HfpsBottomSheet(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.sync_pair_again),
        subtitle = stringResource(R.string.sync_pair_again_hint),
        modifier = Modifier.testTag(SyncTags.PAIR_AGAIN_SHEET),
    ) {
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            PairControls(pairing, actions, onSwitchServer)
        }
    }
}

/** Unpair, confirmed: what Reveal forgets and what stays. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UnpairSheet(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    HfpsBottomSheet(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.sync_unpair_title),
        subtitle = stringResource(R.string.sync_unpair_body),
        modifier = Modifier.testTag(SyncTags.UNPAIR_SHEET),
    ) {
        HfpsSheetActions {
            SecondaryButton(stringResource(R.string.sync_cancel), onDismiss)
            DestructiveButton(
                text = stringResource(R.string.sync_unpair),
                onClick = onConfirm,
                icon = PhosphorRegular.LinkBreak,
                modifier = Modifier.testTag(SyncTags.UNPAIR_CONFIRM),
            )
        }
    }
}

@Composable
internal fun statusTitle(status: SyncStatus, now: Long): String {
    val last = status.lastSyncAt
    val locale = LocalConfiguration.current.locales[0]
    return when {
        status.running -> stringResource(R.string.sync_running)

        last == null -> stringResource(R.string.sync_never)

        else -> {
            val relative = DateUtils.getRelativeTimeSpanString(last, now, DateUtils.MINUTE_IN_MILLIS).toString()
            // Mid-sentence: "Última sincronização há 2 minutos" (Android capitalises "Há"). Within a week the span is a
            // phrase ("2 minutes ago", "Ontem"), never a date whose month name keeps its capital.
            val phrase = if (now - last < DateUtils.WEEK_IN_MILLIS) {
                relative.replaceFirstChar { it.lowercase(locale) }
            } else {
                relative
            }
            stringResource(R.string.sync_last, phrase)
        }
    }
}

@Composable
internal fun statusSubtitle(status: SyncStatus): String = status.problem?.let { stringResource(it.text()) }
    ?: if (status.pending > 0) {
        pluralStringResource(R.plurals.sync_pending, status.pending, status.pending)
    } else {
        stringResource(R.string.sync_up_to_date)
    }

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

private fun host(url: String): String = runCatching {
    URI(url).let { uri ->
        uri.host +
            (if (uri.port > 0) ":${uri.port}" else "")
    }
}
    .getOrDefault(url)

internal fun size(context: Context, bytes: Long): String = Formatter.formatShortFileSize(context, bytes)

private const val MAX_LINK = 2000

/** "Same server at <host>?": reuse this device's key at another host (a warning when not https nor private). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun KeyReuseSheet(question: PairingState.ConfirmKeyReuse, onAnswer: (Boolean) -> Unit, onDismiss: () -> Unit) {
    HfpsBottomSheet(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.sync_key_reuse_title, question.host),
        subtitle = stringResource(R.string.sync_key_reuse_body),
        modifier = Modifier.testTag(SyncTags.KEY_REUSE),
    ) {
        if (!question.protected) {
            Text(
                stringResource(R.string.sync_key_reuse_cleartext),
                style = RevealTheme.typography.small,
                color = RevealTheme.colors.warning,
                modifier = Modifier.padding(start = 2.dp, end = 2.dp, top = 8.dp),
            )
        }
        HfpsSheetActions {
            SecondaryButton(
                text = stringResource(R.string.sync_key_reuse_no),
                onClick = { onAnswer(false) },
                modifier = Modifier.testTag(SyncTags.KEY_REUSE_NO),
            )
            PrimaryButton(
                text = stringResource(R.string.sync_key_reuse_yes),
                onClick = { onAnswer(true) },
                modifier = Modifier.testTag(SyncTags.KEY_REUSE_YES),
            )
        }
    }
}

/**
 * "This code is for another server": a code without `server=` paired with another server while paired (ADR 0018
 * "W5 (g)"). Switch = forget this server's sync state and keep the new pairing; Cancel = keep the paired server (the
 * device the other server registered stays there: the sheet says so).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwitchServerSheet(question: PairingState.ConfirmSwitch, account: SyncAccount, onAnswer: (Boolean) -> Unit) {
    val unnamed = stringResource(R.string.sync_server_unnamed)
    val current = account.serverName.ifBlank { unnamed }
    val other = question.serverName.ifBlank { unnamed }
    HfpsBottomSheet(
        onDismissRequest = { onAnswer(false) },
        title = stringResource(R.string.sync_switch_title),
        subtitle = stringResource(R.string.sync_switch_body, other, current),
        modifier = Modifier.testTag(SyncTags.SWITCH),
    ) {
        HfpsIntro(
            stringResource(R.string.sync_switch_registered, question.deviceName, other),
            Modifier.padding(top = 8.dp),
        )
        HfpsSheetActions {
            SecondaryButton(
                text = stringResource(R.string.sync_cancel),
                onClick = { onAnswer(false) },
                modifier = Modifier.testTag(SyncTags.SWITCH_NO),
            )
            PrimaryButton(
                text = stringResource(R.string.sync_switch_yes),
                onClick = { onAnswer(true) },
                icon = PhosphorRegular.Swap,
                modifier = Modifier.testTag(SyncTags.SWITCH_YES),
            )
        }
    }
}
