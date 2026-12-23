package dev.hfps.reveal.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import dev.hfps.reveal.BuildConfig
import dev.hfps.reveal.feature.editor.editorScreen
import dev.hfps.reveal.feature.editor.navigateToEditor
import dev.hfps.reveal.feature.library.LibraryRoute
import dev.hfps.reveal.feature.library.libraryScreens
import dev.hfps.reveal.feature.settings.SettingsLink
import dev.hfps.reveal.feature.settings.SettingsRoute
import dev.hfps.reveal.feature.settings.navigateToSettings
import dev.hfps.reveal.feature.settings.settingsScreens
import dev.hfps.reveal.ui.about.AboutPages

/** The app's navigation: the library is the start (M1); the editor and Settings (with About) hang off it. */
@Composable
fun RevealNavHost(navController: NavHostController, onEditorBack: () -> Unit, modifier: Modifier = Modifier) {
    NavHost(navController = navController, startDestination = LibraryRoute(), modifier = modifier) {
        libraryScreens(
            navController = navController,
            onEdit = { versionId, strip -> navController.navigateToEditor(versionId, strip) },
            onOpenFile = { uri -> navController.navigateToEditor(uri.toString()) },
            onAbout = { navController.navigateToSettings(SettingsLink.ABOUT) },
            onSettings = { navController.navigate(SettingsRoute()) },
            onSync = { navController.navigateToSettings(SettingsLink.SYNC_STATUS) },
            onAuthorSettings = { navController.navigateToSettings(SettingsLink.AUTHOR) },
        )
        settingsScreens(navController, version = BuildConfig.VERSION_NAME) { page, back, open ->
            AboutPages(page, back, open)
        }
        editorScreen(
            navController = navController,
            onBack = onEditorBack,
            onAuthorSettings = { navController.navigateToSettings(SettingsLink.AUTHOR) },
        )
    }
}
