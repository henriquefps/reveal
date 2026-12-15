package dev.hfps.reveal.feature.settings.sync

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hfps.reveal.designsystem.components.HfpsBottomSheet
import dev.hfps.reveal.designsystem.components.HfpsGroup
import dev.hfps.reveal.designsystem.components.HfpsListRow
import dev.hfps.reveal.designsystem.components.HfpsSheetActions
import dev.hfps.reveal.designsystem.components.PrimaryButton
import dev.hfps.reveal.designsystem.components.RowTone
import dev.hfps.reveal.designsystem.components.SecondaryButton
import dev.hfps.reveal.designsystem.icons.PhosphorRegular
import dev.hfps.reveal.feature.settings.R
import dev.hfps.reveal.feature.settings.SettingsPage
import dev.hfps.reveal.sync.ClaimException
import dev.hfps.reveal.sync.ClaimProblem
import dev.hfps.reveal.sync.SyncRepository
import dev.hfps.reveal.sync.ThisDevice
import dev.hfps.reveal.sync.api.DeviceCandidate
import dev.hfps.reveal.sync.api.DeviceEntry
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
    val onBack: () -> Unit = {},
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
    onBack: () -> Unit,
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
        intro = stringResource(R.string.device_intro),
        onBack = actions.onBack,
        tag = ThisDeviceTags.SCREEN,
        modifier = modifier,
    ) {
        when (state) {
            ThisDeviceState.Loading -> HfpsGroup {
                HfpsListRow(title = stringResource(R.string.device_loading))
            }

            ThisDeviceState.Unreachable -> HfpsGroup(footnote = stringResource(R.string.device_unreachable)) {
                HfpsListRow(
                    title = stringResource(R.string.device_retry),
                    icon = PhosphorRegular.ArrowsClockwise,
                    tone = RowTone.Action,
                    onClick = actions.onRetry,
                    modifier = Modifier.testTag(ThisDeviceTags.RETRY),
                )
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
    val note = when {
        !device.supported -> stringResource(R.string.device_unsupported)
        "culling" in device.features -> stringResource(R.string.device_culling)
        else -> null
    }
    HfpsGroup(title = stringResource(R.string.device_section_this), footnote = note) {
        HfpsListRow(
            title = device.name.ifBlank { stringResource(R.string.device_unnamed) },
            subtitle = listOfNotNull(device.app?.let { appName(it) }, device.model).joinToString(" · ")
                .ifBlank { null },
            modifier = Modifier.testTag(ThisDeviceTags.DEVICE),
        )
    }
    // Tests find the notes by tag; the group's footnote is plain text.
    if (!device.supported) {
        TagMarker(ThisDeviceTags.UNSUPPORTED)
        return
    }
    if ("culling" in device.features) TagMarker(ThisDeviceTags.CULLING)

    HfpsGroup(
        title = stringResource(R.string.device_section_phone),
        footnote = stringResource(R.string.device_phone_hint),
    ) {
        val others = device.others
        if (others.isEmpty()) {
            HfpsListRow(title = stringResource(R.string.device_alone))
        } else {
            for (other in others) OtherApp(other)
            HfpsListRow(
                title = stringResource(R.string.device_leave),
                subtitle = stringResource(R.string.device_leave_subtitle),
                icon = PhosphorRegular.LinkBreak,
                tone = RowTone.Action,
                onClick = if (state.working) null else actions.onLeave,
                modifier = Modifier.testTag(ThisDeviceTags.LEAVE),
            )
        }
    }

    if (device.candidates.isNotEmpty()) {
        HfpsGroup(
            title = stringResource(R.string.device_section_candidates),
            footnote = stringResource(R.string.device_candidates_hint),
        ) {
            for (candidate in device.candidates) Candidate(candidate, enabled = !state.working, onJoin = actions.onJoin)
        }
    }
}

/** An empty node carrying [tag]: the footnote it stands for is part of its group. */
@Composable
private fun TagMarker(tag: String, modifier: Modifier = Modifier) {
    Spacer(modifier.size(0.dp).testTag(tag))
}

@Composable
private fun OtherApp(entry: DeviceEntry) {
    HfpsListRow(
        title = entry.app?.let { appName(it) } ?: stringResource(R.string.device_app_unknown),
        subtitle = listOfNotNull(
            entry.name.takeIf { it.isNotBlank() },
            listOfNotNull(entry.manufacturer, entry.model).joinToString(" ").takeIf { it.isNotBlank() },
        ).joinToString(" · ").ifBlank { null },
        modifier = Modifier.testTag(ThisDeviceTags.app(entry.id)),
    )
}

@Composable
private fun Candidate(candidate: DeviceCandidate, enabled: Boolean, onJoin: (String) -> Unit) {
    HfpsListRow(
        title = candidate.name.ifBlank { stringResource(R.string.device_unnamed) },
        subtitle = candidateSubtitle(candidate),
        modifier = Modifier.testTag(ThisDeviceTags.candidate(candidate.physicalDeviceId)),
        trailing = {
            SecondaryButton(
                text = stringResource(R.string.device_join),
                onClick = { onJoin(candidate.physicalDeviceId) },
                enabled = enabled,
                modifier = Modifier.testTag(ThisDeviceTags.join(candidate.physicalDeviceId)),
            )
        },
    )
}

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
 * -> "Is this the same phone as Hoard on Pixel 8?"; several -> which one, or none.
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
    val question = if (single != null) {
        val apps = single.devices.mapNotNull { it.app }.distinct().map { appName(it) }
            .ifEmpty { listOf(stringResource(R.string.device_app_unknown)) }
        stringResource(R.string.device_same_phone_one, apps.joinToString(", "), single.name)
    } else {
        stringResource(R.string.device_same_phone_many)
    }
    HfpsBottomSheet(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.device_same_phone_title),
        subtitle = question,
        modifier = modifier.testTag(SyncTags.SAME_PHONE),
    ) {
        if (single == null) {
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
                text = stringResource(
                    if (single != null) R.string.device_same_phone_no else R.string.device_same_phone_none,
                ),
                onClick = onDismiss,
                modifier = Modifier.testTag(SyncTags.SAME_PHONE_NO),
            )
            if (single != null) {
                PrimaryButton(
                    text = stringResource(R.string.device_same_phone_yes),
                    onClick = { onJoin(single.physicalDeviceId) },
                    modifier = Modifier.testTag(SyncTags.SAME_PHONE_YES),
                )
            }
        }
    }
}
