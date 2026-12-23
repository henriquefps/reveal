package dev.hfps.reveal.ui.settings

import dev.hfps.reveal.data.storage.StorageKind
import dev.hfps.reveal.data.storage.StorageUsage
import dev.hfps.reveal.feature.settings.storage.StorageUiState

/** What Cache and storage shows in the Settings goldens. */
internal object StorageSamples {
    private const val MB = 1_000_000L

    val storage = StorageUiState(
        usage = StorageUsage(
            bytes = mapOf(
                StorageKind.LIBRARY_THUMBNAILS to 214 * MB,
                StorageKind.THUMBNAILS to 182 * MB,
                StorageKind.ORIGINALS_KEPT to 410 * MB,
                StorageKind.SERVER_FILES to 1_240 * MB,
                StorageKind.MASKS to 64 * MB,
                StorageKind.HANDOFF_PREVIEWS to 96 * MB,
                StorageKind.OTHER to 14 * MB,
                StorageKind.LIBRARY to 38 * MB,
            ),
            keptPreviews = 41 * MB,
        ),
        libraryThumbs = 13_402,
        libraryPhotos = 21_000,
    )
}
