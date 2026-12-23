package dev.hfps.reveal.designsystem.theme

import androidx.compose.ui.graphics.Color

/**
 * Colours for the marks that sit on a photo (grid cells): the picture decides the background, so these do not follow
 * the theme. [scrim] is a mark's background; the rest are readable on it.
 */
object HfpsMedia {
    val scrim = Color(0x99000000)

    /** Icons and text on a scrim. */
    val onScrim = Color.White

    /** Status on a scrim: caution (failed, no longer readable, a rating), positive (picked), negative (rejected). */
    val caution = Color(0xFFFFC53D)
    val positive = Color(0xFF7DD3A8)
    val negative = Color(0xFFFF8A80)
}
