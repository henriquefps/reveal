package dev.hfps.reveal.feature.library

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.hfps.reveal.data.handoff.GalleryAccess
import dev.hfps.reveal.data.handoff.GalleryAccessState
import dev.hfps.reveal.data.handoff.HandoffApps
import dev.hfps.reveal.data.library.LibraryRepository
import dev.hfps.reveal.data.model.SourceKind
import dev.hfps.reveal.data.model.SourceState
import dev.hfps.reveal.designsystem.components.HfpsBottomSheet
import dev.hfps.reveal.designsystem.components.HfpsConfirmSheet
import dev.hfps.reveal.designsystem.components.HfpsGroup
import dev.hfps.reveal.designsystem.components.HfpsIntro
import dev.hfps.reveal.designsystem.components.HfpsListRow
import dev.hfps.reveal.designsystem.components.RowMark
import dev.hfps.reveal.designsystem.components.RowTone
import dev.hfps.reveal.designsystem.icons.PhosphorRegular
import javax.inject.Inject

/** Test tags of the "unavailable photo" explanation. */
object UnavailableTags {
    const val SHEET = "unavailable-sheet"
    const val OPEN_APP = "unavailable-open-app"
    const val GALLERY = "unavailable-gallery"
    const val TRY_AGAIN = "unavailable-try-again"
    const val REMOVE = "unavailable-remove"
    const val FORGET_CONFIRM = "unavailable-forget-confirm"
    const val FORGET_CANCEL = "unavailable-forget-cancel"
    const val SELECTION_TRY_AGAIN = "library-unavailable-try-again"
    const val SELECTION_REMOVE = "library-unavailable-remove"
    const val VIEWER_DETAILS = "viewer-unavailable-details"

    fun cell(id: Long) = "library-unavailable-$id"
}

/** Why Reveal cannot show a photo (it picks the explanation's text). */
enum class UnavailableReason {
    /** An app handed it over and its temporary grant ended. */
    SENDER,

    /** A folder photo whose file is gone or moved. */
    FILE,

    /** Its folder is not mounted or its grant was lost. */
    FOLDER,

    /** A Server photo whose file the server no longer holds (deleted on the NAS, emptied from Hoard's trash, R1). */
    SERVER,
}

/** What the explanation sheet shows for one unavailable photo. */
@Immutable
data class UnavailableInfo(
    val photoId: Long,
    val name: String,
    val hasEdit: Boolean,
    val reason: UnavailableReason,
    /** The app that shared it (to open and share again), when known. */
    val appLabel: String? = null,
    val appLaunch: Intent? = null,
    /** Gallery access would make its MediaStore URI readable again. */
    val gallery: Boolean = false,
)

/** Builds [UnavailableInfo] and opens the sending app; shared by the grid's and the viewer's ViewModels. */
class UnavailableHelper @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val library: LibraryRepository,
    private val gallery: GalleryAccess,
) {
    suspend fun info(photoId: Long): UnavailableInfo? {
        val detail = library.unavailableDetail(photoId) ?: return null
        val sender = detail.uri?.let { HandoffApps.sender(context.packageManager, it, context.packageName) }
        val reason = when {
            detail.sourceKind == SourceKind.HANDOFF -> UnavailableReason.SENDER
            detail.sourceKind == SourceKind.SERVER -> UnavailableReason.SERVER
            detail.sourceState != SourceState.AVAILABLE -> UnavailableReason.FOLDER
            else -> UnavailableReason.FILE
        }
        return UnavailableInfo(
            photoId = photoId,
            name = detail.name,
            hasEdit = detail.hasEdit,
            reason = reason,
            appLabel = sender?.label,
            appLaunch = sender?.launch,
            gallery = detail.uri?.let { GalleryAccess.isMediaStore(it.toString()) } == true &&
                gallery.state.value != GalleryAccessState.FULL,
        )
    }

    /**
     * What "Remove from Reveal" of [ids] asks: a photo another app sent is forgotten with its edits and marks, any
     * other is only hidden (`LibraryRepository.forget`).
     */
    suspend fun forgetPrompt(ids: List<Long>): ForgetPrompt {
        val kinds = library.sourceKinds(ids)
        return ForgetPrompt(
            ids = ids,
            edited = library.editedCount(ids),
            sent = kinds.count { it == SourceKind.HANDOFF },
        )
    }

    /** Opens the app that shared the photo, so the owner can share it to Reveal again. */
    fun openApp(info: UnavailableInfo) {
        val launch = info.appLaunch ?: return
        runCatching { context.startActivity(Intent(launch).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
}

/** What happened to the photo and what can be done; removing it is alone at the end. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UnavailableSheet(
    info: UnavailableInfo,
    onOpenApp: () -> Unit,
    onGallery: () -> Unit,
    onTryAgain: () -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    HfpsBottomSheet(
        onDismiss,
        title = stringResource(R.string.library_unavailable_title),
        subtitle = info.name,
        modifier = modifier,
    ) {
        Column(
            Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).testTag(UnavailableTags.SHEET),
        ) {
            HfpsIntro(reasonText(info), Modifier.padding(top = 8.dp))
            HfpsIntro(stringResource(R.string.library_unavailable_keeps), Modifier.padding(top = 8.dp))
            HfpsGroup {
                if (info.appLabel != null && info.appLaunch != null) {
                    HfpsListRow(
                        stringResource(R.string.library_unavailable_open_app, info.appLabel),
                        Modifier.testTag(UnavailableTags.OPEN_APP),
                        icon = PhosphorRegular.ArrowSquareOut,
                        mark = RowMark.External,
                        onClick = onOpenApp,
                    )
                }
                if (info.gallery) {
                    HfpsListRow(
                        stringResource(R.string.library_unavailable_gallery),
                        Modifier.testTag(UnavailableTags.GALLERY),
                        icon = PhosphorRegular.Image,
                        onClick = onGallery,
                    )
                }
                HfpsListRow(
                    stringResource(R.string.library_unavailable_try_again),
                    Modifier.testTag(UnavailableTags.TRY_AGAIN),
                    icon = PhosphorRegular.ArrowsClockwise,
                    onClick = onTryAgain,
                )
            }
            HfpsGroup {
                HfpsListRow(
                    stringResource(R.string.library_unavailable_remove),
                    Modifier.testTag(UnavailableTags.REMOVE),
                    icon = PhosphorRegular.Trash,
                    tone = RowTone.Danger,
                    onClick = onRemove,
                )
            }
        }
    }
}

@Composable
private fun reasonText(info: UnavailableInfo): String = when (info.reason) {
    UnavailableReason.SENDER ->
        if (info.appLabel != null) {
            stringResource(R.string.library_unavailable_reason_sender_named, info.appLabel)
        } else {
            stringResource(R.string.library_unavailable_reason_sender)
        }

    UnavailableReason.FILE -> stringResource(R.string.library_unavailable_reason_file)

    UnavailableReason.FOLDER -> stringResource(R.string.library_unavailable_reason_folder)

    UnavailableReason.SERVER -> stringResource(R.string.library_unavailable_reason_server)
}

/**
 * The photos "Remove from Reveal" asks about: [sent] of them came from another app and are forgotten, the others are
 * only hidden; [edited] have edits.
 */
@Immutable
data class ForgetPrompt(val ids: List<Long>, val edited: Int, val sent: Int = ids.size)

/** Asked before forgetting photos: what goes with them, or that they are only hidden. */
@Composable
fun ForgetSheet(prompt: ForgetPrompt, onConfirm: () -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier) =
    HfpsConfirmSheet(
        title = pluralStringResource(R.plurals.library_forget_question, prompt.ids.size, prompt.ids.size),
        body = stringResource(
            when {
                prompt.sent == 0 -> R.string.library_forget_body_hidden
                prompt.sent < prompt.ids.size -> R.string.library_forget_body_mixed
                prompt.edited > 0 -> R.string.library_forget_body_edited
                else -> R.string.library_forget_body
            },
        ),
        confirmLabel = stringResource(R.string.library_unavailable_remove),
        cancelLabel = stringResource(R.string.library_cancel),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        confirmModifier = Modifier.testTag(UnavailableTags.FORGET_CONFIRM),
        cancelModifier = Modifier.testTag(UnavailableTags.FORGET_CANCEL),
        destructive = true,
        modifier = modifier,
    )

/** Asked before "Remove from library" hides [count] photos: what stays, and how they come back. */
@Composable
fun RemovePhotosSheet(count: Int, onConfirm: () -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier) =
    HfpsConfirmSheet(
        title = pluralStringResource(R.plurals.library_remove_photos_question, count, count),
        body = stringResource(R.string.library_remove_photos_body),
        confirmLabel = stringResource(R.string.library_action_remove),
        cancelLabel = stringResource(R.string.library_cancel),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        modifier = modifier,
        confirmModifier = Modifier.testTag(LibraryTags.REMOVE_CONFIRM),
        destructive = true,
    )

/** Asked before deleting [count] sync conflict copies: the photos and their main versions stay. */
@Composable
internal fun DeleteConflictsSheet(count: Int, onConfirm: () -> Unit, onDismiss: () -> Unit) = HfpsConfirmSheet(
    title = pluralStringResource(R.plurals.library_delete_conflicts_question, count, count),
    body = stringResource(R.string.library_delete_conflicts_body),
    confirmLabel = stringResource(R.string.library_action_delete_conflicts),
    cancelLabel = stringResource(R.string.library_cancel),
    onConfirm = onConfirm,
    onDismiss = onDismiss,
    confirmModifier = Modifier.testTag(LibraryTags.DELETE_CONFLICTS_CONFIRM),
    destructive = true,
)
