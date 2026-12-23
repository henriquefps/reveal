package dev.hfps.reveal.feature.settings

import kotlinx.serialization.Serializable

/**
 * Settings: the list of its pages ([SettingsEntry]), or [page] (an entry's name) opened directly. One destination holds
 * the list and the pages, so that a wide window shows them side by side and turning the device loses nothing.
 */
@Serializable
data class SettingsRoute(val page: String? = null)

/**
 * The places outside Settings that open one of its pages directly. [page] is where each lands; a new door names the
 * page here, never a route of its own.
 */
enum class SettingsLink(val page: SettingsEntry) {
    /** The library's sync status badge. */
    SYNC_STATUS(SettingsEntry.SERVER),

    /** "Pair" in the hand-off sheet for server photos (ADR 0011 "Amendment W3/H"). */
    PAIR(SettingsEntry.SERVER),

    /** About in the library's menu. */
    ABOUT(SettingsEntry.ABOUT),

    /** The author and copyright an export writes (the export sheet's Metadata). */
    AUTHOR(SettingsEntry.EDITING),
    ;

    val route: SettingsRoute get() = SettingsRoute(page.name)
}
