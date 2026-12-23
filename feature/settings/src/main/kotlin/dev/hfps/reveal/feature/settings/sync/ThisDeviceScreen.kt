package dev.hfps.reveal.feature.settings.sync

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hfps.reveal.designsystem.components.HfpsBottomSheet
import dev.hfps.reveal.designsystem.components.HfpsConfirmSheet
import dev.hfps.reveal.designsystem.components.HfpsGroup
import dev.hfps.reveal.designsystem.components.HfpsListRow
import dev.hfps.reveal.designsystem.components.HfpsSheetActions
import dev.hfps.reveal.designsystem.components.PrimaryButton
import dev.hfps.reveal.designsystem.components.RowMark
import dev.hfps.reveal.designsystem.components.RowTone
import dev.hfps.reveal.designsystem.components.SecondaryButton
import dev.hfps.reveal.designsystem.icons.PhosphorRegular
import dev.hfps.reveal.feature.settings.R
import dev.hfps.reveal.feature.settings.SettingsPage
import dev.hfps.reveal.feature.settings.SettingsWarning
import dev.hfps.reveal.sync.ClaimException
import dev.hfps.reveal.sync.ClaimProblem
import dev.hfps.reveal.sync.SyncRepository
import dev.hfps.reveal.sync.ThisDevice
import dev.hfps.reveal.sync.api.DeviceCandidate
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What the This device screen shows (Hoard ADR 0017, Reveal ADR 0027). */
@Immutable
sealed interface ThisDeviceState {
    data object Loading : ThisDeviceState

    data object Unreachable : ThisDeviceState

    data class Loaded(val device: ThisDevice, val working: Boolean = false, val problem: ClaimProblem? = null) :
        ThisDeviceState
}

/** What the This device screen can ask for. */
@Immutable
data class ThisDeviceActions(
    val onBack: (() -> Unit)? = {},
    val onRetry: () -> Unit = {},
    val onJoin: (String) -> Unit = {},
    val onLeave: () -> Unit = {},
    val onDismissProblem: () -> Unit = {},
)

/** Test tags of the This device screen. */
object ThisDeviceTags {
    const val SCREEN = "this_device_screen"
    const val DEVICE = "this_device_row"
    const val CULLING = "this_device_culling"
    const val LEAVE = "this_device_leave"
    const val LEAVE_CONFIRM = "this_device_leave_confirm"
    const val RETRY = "this_device_retry"
    const val UNSUPPORTED = "this_device_unsupported"
    const val CLAIM_FAILED = "this_device_claim_failed"

    fun app(id: String) = "this_device_app_$id"

    fun candidate(id: String) = "this_device_candidate_$id"

    fun join(id: String) = "this_device_join_$id"
}

@HiltViewModel
class ThisDeviceViewModel @Inject constructor(private val sync: SyncRepository) : ViewModel() {
    private val mutable = MutableStateFlow<ThisDeviceState>(ThisDeviceState.Loading)
    val state: StateFlow<ThisDeviceState> = mutable.asStateFlow()

    fun load() {
        mutable.update { if (it is ThisDeviceState.Loaded) it.copy(working = true) else ThisDeviceState.Loading }
        viewModelScope.launch {
            val device = try {
                sync.thisDevice()
            } catch (@Suppress("SwallowedException") e: IOException) {
                null
            }
            mutable.update { if (device == null) ThisDeviceState.Unreachable else ThisDeviceState.Loaded(device) }
        }
    }

    /** Joins the phone [physicalDeviceId] (null: leaves the group for one of its own). */
    fun claim(physicalDeviceId: String?) {
        val current = mutable.value as? ThisDeviceState.Loaded ?: return
        mutable.update { current.copy(working = true, problem = null) }
        viewModelScope.launch {
            try {
                val device = sync.claim(physicalDeviceId)
                mutable.update { ThisDeviceState.Loaded(device) }
            } catch (e: ClaimException) {
                mutable.update { current.copy(working = false, problem = e.problem) }
            }
        }
    }

    fun dismissProblem() = mutable.update { (it as? ThisDeviceState.Loaded)?.copy(problem = null) ?: it }
}

@Composable
fun ThisDeviceScreen(
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    viewModel: ThisDeviceViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.load() }
    ThisDeviceContent(
        state = state,
        actions = ThisDeviceActions(
            onBack = onBack,
            onRetry = viewModel::load,
            onJoin = { viewModel.claim(it) },
            onLeave = { viewModel.claim(null) },
            onDismissProblem = viewModel::dismissProblem,
        ),
        modifier = modifier,
    )
}

/** Stateless This device screen (screenshots, tests). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThisDeviceContent(state: ThisDeviceState, actions: ThisDeviceActions, modifier: Modifier = Modifier) {
    SettingsPage(
        title = stringResource(R.string.device_title),
        onBack = actions.onBack,
        tag = ThisDeviceTags.SCREEN,
        modifier = modifier,
    ) {
        when (state) {
            ThisDeviceState.Loading -> HfpsGroup {
                HfpsListRow(title = stringResource(R.string.device_loading))
            }

            ThisDeviceState.Unreachable -> {
                HfpsGroup {
                    HfpsListRow(
                        title = stringResource(R.string.device_retry),
                        tone = RowTone.Action,
                        onClick = actions.onRetry,
                        modifier = Modifier.testTag(ThisDeviceTags.RETRY),
                    )
                }
                SettingsWarning(stringResource(R.string.device_unreachable))
            }

            is ThisDeviceState.Loaded -> Loaded(state, actions)
        }
        val problem = (state as? ThisDeviceState.Loaded)?.problem
        if (problem != null) {
            HfpsBottomSheet(
                onDismissRequest = actions.onDismissProblem,
                title = stringResource(R.string.device_claim_failed),
                subtitle = stringResource(problem.text()),
                modifier = Modifier.testTag(ThisDeviceTags.CLAIM_FAILED),
            ) {
                HfpsSheetActions { PrimaryButton(stringResource(R.string.device_close), actions.onDismissProblem) }
            }
        }
    }
}

@Composable
private fun Loaded(state: ThisDeviceState.Loaded, actions: ThisDeviceActions) {
    val device = state.device
    val others = device.others
    HfpsGroup {
        NameRow(device)
        if (device.supported && others.isEmpty()) {
            HfpsListRow(
                title = stringResource(R.string.device_section_phone),
                value = stringResource(R.string.device_alone),
            )
        }
    }
    if (!device.supported) {
        SettingsWarning(stringResource(R.string.device_unsupported), Modifier.testTag(ThisDeviceTags.UNSUPPORTED))
        return
    }
    if (others.isNotEmpty()) {
        HfpsGroup(title = stringResource(R.string.device_section_phone)) {
            for (other in others) {
                HfpsListRow(
                    title = other.app?.let { appName(it) } ?: stringResource(R.string.device_app_unknown),
                    value = other.name.ifBlank { null },
                    modifier = Modifier.testTag(ThisDeviceTags.app(other.id)),
                )
            }
            LeaveRow(appNames(others.map { it.app }), enabled = !state.working, onLeave = actions.onLeave)
        }
    }
    if (device.candidates.isNotEmpty()) {
        val apps = appNames(device.candidates.flatMap { it.devices }.map { it.app })
        HfpsGroup(title = stringResource(R.string.device_section_candidates, apps)) {
            for (candidate in device.candidates) Candidate(candidate, enabled = !state.working, onJoin = actions.onJoin)
        }
    }
}

/** This installation's name on the server; its sheet has the app, the model and what syncs with the other apps. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NameRow(device: ThisDevice) {
    var open by rememberSaveable { mutableStateOf(false) }
    val name = device.name.ifBlank { stringResource(R.string.device_unnamed) }
    HfpsListRow(
        title = stringResource(R.string.device_name),
        value = name,
        mark = RowMark.Screen,
        onClick = { open = true },
        modifier = Modifier.testTag(ThisDeviceTags.DEVICE),
    )
    if (open) {
        HfpsBottomSheet(onDismissRequest = { open = false }, title = name) {
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                HfpsGroup(
                    footnote = stringResource(R.string.device_culling).takeIf { "culling" in device.features },
                    footnoteModifier = Modifier.testTag(ThisDeviceTags.CULLING),
                ) {
                    device.app?.let { HfpsListRow(title = stringResource(R.string.device_app), value = appName(it)) }
                    device.model?.let { HfpsListRow(title = stringResource(R.string.device_model), value = it) }
                }
            }
        }
    }
}

/** "Separate from Hoard" ([apps]): leaves the phone's group, confirmed in a sheet that says what changes. */
@Composable
private fun LeaveRow(apps: String, enabled: Boolean, onLeave: () -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    HfpsListRow(
        title = stringResource(R.string.device_leave, apps),
        tone = RowTone.Action,
        onClick = { open = true },
        enabled = enabled,
        modifier = Modifier.testTag(ThisDeviceTags.LEAVE),
    )
    if (open) {
        LeaveSheet(
            apps,
            onConfirm = {
                open = false
                onLeave()
            },
            onDismiss = { open = false },
        )
    }
}

/** What leaving the group does. */
@Composable
private fun LeaveSheet(apps: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    HfpsConfirmSheet(
        title = stringResource(R.string.device_leave_title, apps),
        body = stringResource(R.string.device_leave_body, apps),
        confirmLabel = stringResource(R.string.device_leave_confirm),
        cancelLabel = stringResource(R.string.sync_cancel),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        confirmModifier = Modifier.testTag(ThisDeviceTags.LEAVE_CONFIRM),
    )
}

/** A phone this one could be; its sheet asks, and says what a yes does. */
@Composable
private fun Candidate(candidate: DeviceCandidate, enabled: Boolean, onJoin: (String) -> Unit) {
    val id = candidate.physicalDeviceId
    var open by rememberSaveable(id) { mutableStateOf(false) }
    HfpsListRow(
        title = candidate.name.ifBlank { stringResource(R.string.device_unnamed) },
        subtitle = candidateSubtitle(candidate),
        mark = RowMark.Screen,
        onClick = { open = true },
        enabled = enabled,
        modifier = Modifier.testTag(ThisDeviceTags.candidate(id)),
    )
    if (open) {
        JoinSheet(
            candidate,
            onConfirm = {
                open = false
                onJoin(id)
            },
            onDismiss = { open = false },
        )
    }
}

/** Asks whether [candidate] is this phone, and says what a yes does. */
@Composable
private fun JoinSheet(candidate: DeviceCandidate, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    HfpsConfirmSheet(
        title = stringResource(R.string.device_same_phone_title),
        body = samePhoneQuestion(candidate),
        confirmLabel = stringResource(R.string.device_same_phone_yes),
        cancelLabel = stringResource(R.string.sync_cancel),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        confirmModifier = Modifier.testTag(ThisDeviceTags.join(candidate.physicalDeviceId)),
    )
}

/** 'Hoard is paired as "Pixel 8". Is that this phone?', and what a yes does. */
@Composable
private fun samePhoneQuestion(candidate: DeviceCandidate): String {
    val apps = appNames(candidate.devices.map { it.app })
    return stringResource(R.string.device_same_phone_one, apps, candidate.name) + "\n\n" +
        stringResource(R.string.device_phone_hint, apps)
}

/** The names of [apps], each once: "Hoard"; "Another app" when none is known. */
@Composable
private fun appNames(apps: List<String?>): String = apps.filterNotNull().distinct().map { appName(it) }
    .ifEmpty { listOf(stringResource(R.string.device_app_unknown)) }.joinToString(", ")

/** "Hoard · Google Pixel 8 · same model". */
@Composable
internal fun candidateSubtitle(candidate: DeviceCandidate): String {
    val apps = candidate.devices.mapNotNull { it.app }.distinct().map { appName(it) }
    val model = candidate.devices.firstNotNullOfOrNull { d ->
        listOfNotNull(d.manufacturer, d.model).joinToString(" ").takeIf { it.isNotBlank() }
    }
    val match = if (candidate.modelMatch) stringResource(R.string.device_same_model) else null
    return listOfNotNull(apps.joinToString(", ").ifBlank { null }, model, match).joinToString(" · ")
}

/** An app id as people read it: `reveal` -> Reveal, `hoard-debug` -> Hoard (debug). */
@Composable
internal fun appName(app: String): String {
    val name = app.substringBefore('-')
    val variant = app.substringAfter('-', "")
    val base = when (name) {
        "reveal" -> stringResource(R.string.device_app_reveal)
        "hoard" -> stringResource(R.string.device_app_hoard)
        else -> name
    }
    return if (variant.isEmpty()) base else stringResource(R.string.device_app_variant, base, variant)
}

private fun ClaimProblem.text(): Int = when (this) {
    ClaimProblem.SAME_APP -> R.string.device_claim_same_app
    ClaimProblem.NOT_FOUND -> R.string.device_claim_not_found
    ClaimProblem.UNREACHABLE -> R.string.device_unreachable
    ClaimProblem.SERVER_ERROR -> R.string.device_claim_error
}

/**
 * The one question of Hoard ADR 0017 right after pairing: one phone of the same model has another app (Hoard) paired
 * -> 'Hoard is paired as "Pixel 8". Is that this phone?'; several -> which one, or none.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SamePhoneSheet(
    candidates: List<DeviceCandidate>,
    onJoin: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (candidates.isEmpty()) return
    val single = candidates.singleOrNull()
    if (single != null) {
        HfpsConfirmSheet(
            title = stringResource(R.string.device_same_phone_title),
            body = samePhoneQuestion(single),
            confirmLabel = stringResource(R.string.device_same_phone_yes),
            cancelLabel = stringResource(R.string.device_same_phone_no),
            onConfirm = { onJoin(single.physicalDeviceId) },
            onDismiss = onDismiss,
            modifier = modifier.testTag(SyncTags.SAME_PHONE),
            confirmModifier = Modifier.testTag(SyncTags.SAME_PHONE_YES),
            cancelModifier = Modifier.testTag(SyncTags.SAME_PHONE_NO),
        )
        return
    }
    HfpsBottomSheet(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.device_same_phone_title),
        subtitle = stringResource(R.string.device_same_phone_many),
        modifier = modifier.testTag(SyncTags.SAME_PHONE),
    ) {
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            HfpsGroup {
                for (candidate in candidates) {
                    HfpsListRow(
                        title = candidate.name,
                        subtitle = candidateSubtitle(candidate),
                        icon = PhosphorRegular.DeviceMobile,
                        onClick = { onJoin(candidate.physicalDeviceId) },
                        modifier = Modifier.testTag(ThisDeviceTags.candidate(candidate.physicalDeviceId)),
                    )
                }
            }
        }
        HfpsSheetActions {
            SecondaryButton(
                text = stringResource(R.string.device_same_phone_none),
                onClick = onDismiss,
                modifier = Modifier.testTag(SyncTags.SAME_PHONE_NO),
            )
        }
    }
}
