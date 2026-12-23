package dev.hfps.reveal.feature.library.viewer

/** Test tags of the viewer. */
object ViewerTags {
    const val PAGER = "viewer-pager"
    const val EDIT = "viewer-edit"
    const val INFO = "viewer-info"
    const val INFO_SHEET = "viewer-info-sheet"
    const val INFO_ORIGINAL = "viewer-info-original"

    /** ⋯ and its items. */
    const val MORE = "viewer-more"
    const val VERSIONS = "viewer-versions"
    const val MENU_RESOLVE = "viewer-menu-resolve"

    const val REJECT = "viewer-reject"
    const val PICK = "viewer-pick"

    /** The note of a photo in Hoard's trash (ADR 0018 "R1"). */
    const val IN_TRASH = "viewer-in-trash"

    fun star(n: Int) = "viewer-star-$n"
}
