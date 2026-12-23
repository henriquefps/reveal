@file:Suppress("MatchingDeclarationName")

package dev.hfps.reveal.feature.library

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import dev.hfps.reveal.designsystem.components.HfpsConfirmSheet

/** Test tags of the gallery access offer. */
object GalleryAccessTags {
    const val SHEET = "gallery-access-sheet"
    const val ALLOW = "gallery-access-allow"
    const val DECLINE = "gallery-access-decline"
}

/** Which offer of the photo permission (ADR 0011 "Gallery access", "Amendment W4"); each is answered once. */
enum class GalleryOffer {
    /** A photo the gallery shared can no longer be read ("selected photos only" is fine). */
    SHARED,

    /** Hoard handed over its MediaStore copies: every photo is needed (the partial grant covers only the selected). */
    HOARD,
}

/**
 * The once-only offers of the "Photos and videos" permission (ADR 0011 "Gallery access", "Amendment W4"): [offer]
 * says which (and its text). Allowing opens the system's permission dialog; "Not now" is remembered, and Settings can
 * turn it on later. Shown by the library, and by the app over the editor for a single photo from Hoard.
 */
@Composable
fun GalleryAccessSheet(
    offer: GalleryOffer,
    partial: Boolean,
    onAllow: () -> Unit,
    onDecline: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hoard = offer == GalleryOffer.HOARD
    HfpsConfirmSheet(
        title = stringResource(
            if (hoard) R.string.library_gallery_access_hoard_title else R.string.library_gallery_access_title,
        ),
        body = stringResource(
            when {
                !hoard -> R.string.library_gallery_access_body
                partial -> R.string.library_gallery_access_hoard_body_partial
                else -> R.string.library_gallery_access_hoard_body
            },
        ),
        confirmLabel = stringResource(R.string.library_gallery_access_allow),
        cancelLabel = stringResource(R.string.library_gallery_access_decline),
        onConfirm = onAllow,
        onDismiss = onDecline,
        modifier = modifier.testTag(GalleryAccessTags.SHEET),
        confirmModifier = Modifier.testTag(GalleryAccessTags.ALLOW),
        cancelModifier = Modifier.testTag(GalleryAccessTags.DECLINE),
    )
}
