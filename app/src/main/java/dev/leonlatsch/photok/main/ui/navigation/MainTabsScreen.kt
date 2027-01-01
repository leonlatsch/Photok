/*
 *   Copyright 2020-2027 Leon Latsch
 *
 *   Licensed under the Apache License, Version 2.0 (the "License");
 *   you may not use this file except in compliance with the License.
 *   You may obtain a copy of the License at
 *
 *        http://www.apache.org/licenses/LICENSE-2.0
 *
 *   Unless required by applicable law or agreed to in writing, software
 *   distributed under the License is distributed on an "AS IS" BASIS,
 *   WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *   See the License for the specific language governing permissions and
 *   limitations under the License.
 */

package dev.leonlatsch.photok.main.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import dev.leonlatsch.photok.BuildConfig
import dev.leonlatsch.photok.backup.ui.restore.RestoreBackupScreen
import dev.leonlatsch.photok.devsettings.ui.compose.DevSettingsScreen
import dev.leonlatsch.photok.devsettings.ui.compose.PreferencesEditorScreen
import dev.leonlatsch.photok.gallery.albums.detail.ui.compose.AlbumDetailScreen
import dev.leonlatsch.photok.gallery.albums.ui.compose.AlbumsScreen
import dev.leonlatsch.photok.gallery.ui.compose.GalleryScreen
import dev.leonlatsch.photok.imageviewer.ui.compose.ImageViewerScreen
import dev.leonlatsch.photok.navigation.LocalNavigator
import dev.leonlatsch.photok.pro.navigation.proEntries
import dev.leonlatsch.photok.settings.ui.acknowledgements.AcknowledgementsScreen
import dev.leonlatsch.photok.settings.ui.compose.SettingsScreen
import dev.leonlatsch.photok.settings.ui.hideapp.HideAppScreen
import dev.leonlatsch.photok.settings.ui.imprint.ImprintScreen
import dev.leonlatsch.photok.settings.ui.thirdparty.OssLicensesScreen
import dev.leonlatsch.photok.ui.animation.fadeInOver
import dev.leonlatsch.photok.ui.animation.fadeOutReveal
import dev.leonlatsch.photok.ui.animation.slideBackward
import dev.leonlatsch.photok.ui.animation.slideForward
import kotlinx.coroutines.flow.MutableSharedFlow

private val RoutesWithMenu = listOfNotNull(
    AppRoute.Gallery,
    AppRoute.Albums,
    AppRoute.Settings,
    AppRoute.DevSettings.takeIf { BuildConfig.DEBUG },

    AppRoute.HideApp,
    AppRoute.Acknowledgements,
    AppRoute.Imprint,
)

private val MenuTransformOrigin = TransformOrigin(0.5f, 1f)

@Composable
fun MainTabsScreen(homeTab: MainTab) {
    val rootNavigator = LocalNavigator.current

    var selectedTab by rememberSaveable { mutableStateOf(homeTab) }

    val galleryBackStack = rememberNavBackStack(MainTab.Gallery.rootRoute)
    val albumsBackStack = rememberNavBackStack(MainTab.Albums.rootRoute)
    val settingsBackStack = rememberNavBackStack(MainTab.Settings.rootRoute)

    val galleryEntries = rememberDecoratedNavEntries(
        backStack = galleryBackStack,
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator(),
        ),
        entryProvider = { key -> tabEntry(MainTab.Gallery, key) },
    )
    val albumsEntries = rememberDecoratedNavEntries(
        backStack = albumsBackStack,
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator(),
        ),
        entryProvider = { key -> tabEntry(MainTab.Albums, key) },
    )
    val settingsEntries = rememberDecoratedNavEntries(
        backStack = settingsBackStack,
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator(),
        ),
        entryProvider = { key -> tabEntry(MainTab.Settings, key) },
    )

    val selectedBackStack = when (selectedTab) {
        MainTab.Gallery -> galleryBackStack
        MainTab.Albums -> albumsBackStack
        MainTab.Settings -> settingsBackStack
    }
    val selectedEntries = when (selectedTab) {
        MainTab.Gallery -> galleryEntries
        MainTab.Albums -> albumsEntries
        MainTab.Settings -> settingsEntries
    }
    val tabNavigator = remember(selectedBackStack, rootNavigator) {
        TabNavigator(selectedBackStack, rootNavigator)
    }
    val currentRoute = selectedBackStack.lastOrNull()
    val routeHasMenu = currentRoute in RoutesWithMenu || currentRoute is AppRoute.AlbumDetail

    BackHandler(enabled = selectedTab != homeTab && selectedBackStack.size == 1) {
        selectedTab = homeTab
    }

    ExitConfirmationBackHandler(enabled = selectedTab == homeTab && selectedBackStack.size == 1)

    val density = LocalDensity.current
    val motionScheme = MaterialTheme.motionScheme
    var mainMenuHeight by remember { mutableStateOf(0.dp) }
    val mainMenuState = remember { MainMenuState() }
    val scrollToTopRequests = remember { MutableSharedFlow<Unit>(extraBufferCapacity = 1) }

    CompositionLocalProvider(
        LocalNavigator provides tabNavigator,
        LocalMainMenuPadding provides PaddingValues(bottom = mainMenuHeight),
        LocalMainMenuState provides mainMenuState,
        LocalScrollToTopRequests provides scrollToTopRequests,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            key(selectedTab) {
                SharedTransitionLayout(modifier = Modifier.fillMaxSize()) {
                    CompositionLocalProvider(LocalSharedTransitionScope provides this) {
                        NavDisplay(
                            entries = selectedEntries,
                            onBack = tabNavigator::goBack,
                            modifier = Modifier.fillMaxSize(),
                            transitionSpec = { slideForward() },
                            popTransitionSpec = { slideBackward() },
                            predictivePopTransitionSpec = { slideBackward() },
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = routeHasMenu && mainMenuState.isVisible,
                enter = slideInVertically(motionScheme.defaultSpatialSpec()) { it / 2 } +
                    scaleIn(
                        animationSpec = motionScheme.defaultSpatialSpec(),
                        initialScale = 0.7f,
                        transformOrigin = MenuTransformOrigin,
                    ) +
                    fadeIn(motionScheme.defaultEffectsSpec()),
                exit = slideOutVertically(motionScheme.defaultSpatialSpec()) { it / 2 } +
                    scaleOut(
                        animationSpec = motionScheme.defaultSpatialSpec(),
                        targetScale = 0.7f,
                        transformOrigin = MenuTransformOrigin,
                    ) +
                    fadeOut(motionScheme.fastEffectsSpec()),
                modifier = Modifier.align(Alignment.BottomCenter),
            ) {
                MainMenu(
                    selectedTab = selectedTab,
                    fab = mainMenuState.fab,
                    onTabClicked = { tab ->
                        if (tab == selectedTab && selectedBackStack.size > 1) {
                            popToRoot(selectedBackStack)
                        } else if (tab == selectedTab) {
                            scrollToTopRequests.tryEmit(Unit)
                        } else {
                            selectedTab = tab
                        }
                    },
                    modifier = Modifier.onSizeChanged { size ->
                        mainMenuHeight = with(density) { size.height.toDp() }
                    },
                )
            }
        }
    }
}

private fun popToRoot(backStack: NavBackStack<NavKey>) {
    while (backStack.size > 1) {
        backStack.removeAt(backStack.lastIndex)
    }
}

private fun tabEntry(tab: MainTab, key: NavKey): NavEntry<NavKey> {
    val entry = tabEntryProvider(key)
    return NavEntry(
        key = key,
        contentKey = "${tab.name}:${entry.contentKey}",
        metadata = entry.metadata,
        content = { entry.Content() },
    )
}

private val tabEntryProvider = entryProvider<NavKey> {
    entry<AppRoute.Gallery> {
        GalleryScreen()
    }
    entry<AppRoute.Albums> {
        AlbumsScreen()
    }
    entry<AppRoute.AlbumDetail> { route ->
        AlbumDetailScreen(albumUuid = route.albumUuid)
    }
    entry<AppRoute.ImageViewer>(
        metadata = NavDisplay.transitionSpec { fadeInOver() } +
            NavDisplay.popTransitionSpec { fadeOutReveal() } +
            NavDisplay.predictivePopTransitionSpec { fadeOutReveal() },
    ) { route ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            ImageViewerScreen(
                photoUuid = route.photoUuid,
                albumUuid = route.albumUuid,
            )
        }
    }
    entry<AppRoute.Settings> {
        SettingsScreen()
    }
    entry<AppRoute.Acknowledgements> {
        AcknowledgementsScreen()
    }
    entry<AppRoute.Imprint> {
        ImprintScreen()
    }
    entry<AppRoute.HideApp> {
        HideAppScreen()
    }
    entry<AppRoute.OssLicenses> {
        OssLicensesScreen()
    }
    entry<AppRoute.DevSettings> {
        DevSettingsScreen()
    }
    if (BuildConfig.DEBUG) {
        entry<AppRoute.PreferencesEditor> {
            PreferencesEditorScreen()
        }
    }
    entry<AppRoute.RestoreBackup> { route ->
        RestoreBackupScreen(backupUri = route.backupUri.toUri())
    }
    proEntries()
}
