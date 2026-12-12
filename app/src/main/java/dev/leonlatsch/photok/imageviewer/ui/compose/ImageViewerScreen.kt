/*
 *   Copyright 2020-2026 Leon Latsch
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

package dev.leonlatsch.photok.imageviewer.ui.compose

import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.EnterExitState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateSetOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import androidx.media3.common.Player.COMMAND_SET_SPEED_AND_PITCH
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import dev.leonlatsch.photok.imageviewer.ui.ImageViewerItem
import dev.leonlatsch.photok.imageviewer.ui.ImageViewerSystemBarsVisibility
import dev.leonlatsch.photok.imageviewer.ui.ImageViewerUiEvent
import dev.leonlatsch.photok.imageviewer.ui.ImageViewerUiState
import dev.leonlatsch.photok.imageviewer.ui.ImageViewerViewModel
import dev.leonlatsch.photok.model.database.entity.Photo
import dev.leonlatsch.photok.model.database.entity.PhotoType
import dev.leonlatsch.photok.navigation.LocalNavigator
import dev.leonlatsch.photok.transcoding.compose.cachedThumbnail
import dev.leonlatsch.photok.ui.findWindow
import dev.leonlatsch.photok.ui.systembars.NavigationBarBackground
import dev.leonlatsch.photok.ui.systembars.StatusBarBackground
import dev.leonlatsch.photok.ui.theme.AppTheme
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.milliseconds

@OptIn(UnstableApi::class)
@Composable
fun ImageViewerScreen(
    photoUuid: String,
    albumUuid: String?,
) {
    val window = findWindow()
    val navigator = LocalNavigator.current

    CompositionLocalProvider(
        LocalContentColor provides Color.White
    ) {
        val viewModel: ImageViewerViewModel =
            hiltViewModel<ImageViewerViewModel, ImageViewerViewModel.Factory>(
                creationCallback = { factory ->
                    factory.create(albumUuid)
                }
            )

        val uiState by viewModel.uiState.collectAsStateWithLifecycle()
        val handleUiEvent = viewModel::handleUiEvent

        val context = LocalContext.current

        val player = remember {
            ExoPlayer.Builder(context)
                .setMediaSourceFactory(viewModel.mediaSourceFactory)
                .build()
        }

        val exoPlayerState = remember {
            ExoPlayerState()
        }

        LaunchedEffect(player, uiState.loopVideos, exoPlayerState.availableCommands) {
            if (!exoPlayerState.availableCommands.contains(ExoPlayer.COMMAND_SET_REPEAT_MODE)) {
                return@LaunchedEffect
            }

            player.repeatMode = if (uiState.loopVideos) {
                ExoPlayer.REPEAT_MODE_ONE
            } else {
                ExoPlayer.REPEAT_MODE_OFF
            }
        }

        val itemsLoaded = uiState.items.isNotEmpty()
        val pagerState = key(itemsLoaded) {
            val initialPage = uiState.items.indexOfFirst { it.photo.uuid == photoUuid }
            rememberPagerState(initialPage = initialPage.coerceAtLeast(0)) { uiState.items.size }
        }
        var anchoredPhotoUuid by rememberSaveable(photoUuid) { mutableStateOf(photoUuid) }
        var pagerInitialized by rememberSaveable(photoUuid) { mutableStateOf(false) }

        val currentItem by remember(pagerState) {
            derivedStateOf {
                uiState.items.find { it.photo.uuid == anchoredPhotoUuid }
                    ?: uiState.items.getOrNull(pagerState.settledPage)
            }
        }

        LaunchedEffect(currentItem?.photo?.uuid) {
            val item = currentItem
            if (item is ImageViewerItem.Video) {
                player.apply {
                    setMediaItem(item.mediaItem)
                    prepare()
                    playWhenReady = true
                }
            } else {
                player.pause()
            }
        }

        LaunchedEffect(uiState.items, anchoredPhotoUuid) {
            val targetIndex = uiState.items.indexOfFirst { it.photo.uuid == anchoredPhotoUuid }
            if (targetIndex < 0) {
                return@LaunchedEffect
            }

            if (!pagerInitialized || pagerState.currentPage != targetIndex) {
                pagerState.scrollToPage(targetIndex)
            }

            pagerInitialized = true
        }

        LaunchedEffect(pagerState.settledPage, pagerInitialized) {
            if (!pagerInitialized) {
                return@LaunchedEffect
            }

            uiState.items.getOrNull(pagerState.settledPage)?.photo?.uuid?.let {
                anchoredPhotoUuid = it
            }
        }




        DisposableEffect(player) {
            val listener = object : Player.Listener {

                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    exoPlayerState.isPlaying = isPlaying
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    exoPlayerState.duration = player.duration.coerceAtLeast(0L)
                    exoPlayerState.playbackState = playbackState

                    if (playbackState == Player.STATE_ENDED) {
                        handleUiEvent(ImageViewerUiEvent.UpdateShowControls(true))
                    }
                }

                override fun onEvents(player: Player, events: Player.Events) {
                    if (!exoPlayerState.isScrubbing) {
                        exoPlayerState.position = player.currentPosition
                    }
                }

                override fun onAvailableCommandsChanged(availableCommands: Player.Commands) {
                    super.onAvailableCommandsChanged(availableCommands)
                    exoPlayerState.availableCommands = availableCommands
                }
            }

            player.addListener(listener)

            onDispose {
                player.removeListener(listener)
                player.release()
            }
        }

        // Stop playback when the app goes to the background.
        // Android 17 blocks background audio for apps without a while-in-use foreground service.
        val lifecycleOwner = LocalLifecycleOwner.current

        DisposableEffect(lifecycleOwner, player) {
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_STOP) {
                    player.pause()
                }
            }

            lifecycleOwner.lifecycle.addObserver(observer)

            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
            }
        }

        // Update state.position while playing
        LaunchedEffect(player, exoPlayerState.isScrubbing, exoPlayerState.isPlaying) {
            val delay = 1000L / 60 // 60 FPS controls update

            while (isActive && !exoPlayerState.isScrubbing && exoPlayerState.isPlaying) {
                exoPlayerState.position = player.currentPosition
                delay(delay)
            }
        }

        // Apply mute state to player
        LaunchedEffect(player, uiState.muteVideoPlayer) {
            if (uiState.muteVideoPlayer) {
                player.mute()
            } else {
                player.unmute()
            }
        }

        LaunchedEffect(player, uiState.videoPlaybackSpeed, exoPlayerState.availableCommands) {
            if (!exoPlayerState.availableCommands.contains(COMMAND_SET_SPEED_AND_PITCH)) {
                return@LaunchedEffect
            }

            if (uiState.videoPlaybackSpeed > 0f) {
                player.setPlaybackSpeed(uiState.videoPlaybackSpeed)
            }
        }

        // Auto hide controls after 5 seconds of playing
        LaunchedEffect(exoPlayerState.isPlaying, uiState.inputs) {
            if (exoPlayerState.isPlaying && uiState.inputs.showControls && uiState.inputs.currentDialog == null) {
                delay(5000)
                if (isActive) {
                    handleUiEvent(ImageViewerUiEvent.UpdateShowControls(false))
                }
            }
        }


        // Keep screen on while playing
        DisposableEffect(exoPlayerState.isPlaying) {
            if (exoPlayerState.isPlaying) {
                window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            } else {
                window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }

            onDispose {
                window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }

        val zoomedPhotoUuids = remember { mutableStateSetOf<String>() }

        fun updateZoomed(photoUuid: String, zoomed: Boolean) {
            if (zoomed) {
                zoomedPhotoUuids += photoUuid
            } else {
                zoomedPhotoUuids -= photoUuid
            }
        }

        val navTransition = LocalNavAnimatedContentScope.current.transition
        val isNavigating = navTransition.currentState != EnterExitState.Visible ||
                navTransition.targetState != EnterExitState.Visible

        val transitionThumbnail = cachedThumbnail(anchoredPhotoUuid)
            ?.takeIf { anchoredPhotoUuid !in zoomedPhotoUuids }
        val drawTransitionImage = transitionThumbnail != null && isNavigating

        var videoSurface by remember { mutableStateOf(VideoSurface.Texture) }
        var closing by remember { mutableStateOf(false) }

        LaunchedEffect(isNavigating) {
            if (!isNavigating && !closing) {
                videoSurface = VideoSurface.Surface
            }
        }

        LaunchedEffect(closing) {
            if (!closing) {
                return@LaunchedEffect
            }

            if (currentItem is ImageViewerItem.Video && videoSurface == VideoSurface.Surface) {
                val firstFrameRendered = CompletableDeferred<Unit>()
                val listener = object : Player.Listener {
                    override fun onRenderedFirstFrame() {
                        firstFrameRendered.complete(Unit)
                    }
                }

                player.addListener(listener)
                videoSurface = VideoSurface.Texture

                if (!player.isPlaying) {
                    player.seekTo((player.currentPosition - 1).coerceAtLeast(0))
                }

                withTimeoutOrNull(300.milliseconds) {
                    firstFrameRendered.await()
                }

                player.removeListener(listener)
            }

            navigator.goBack()
        }

        BackHandler(enabled = !closing && currentItem is ImageViewerItem.Video) {
            closing = true
        }

        HorizontalPager(
            state = pagerState,
            beyondViewportPageCount = 1,
            modifier = Modifier.alpha(if (drawTransitionImage) 0f else 1f),
        ) { pageIndex ->
            val item = uiState.items[pageIndex]

            Box {
                when (item) {
                    is ImageViewerItem.Image -> ImageViewerImagePage(
                        item = item,
                        uiState = uiState,
                        handleUiEvent = handleUiEvent,
                        onZoomedChange = { updateZoomed(item.photo.uuid, it) },
                    )

                    is ImageViewerItem.Video -> ImageViewerVideoPage(
                        item = item,
                        isCurrentItem = item.photo.uuid == currentItem?.photo?.uuid,
                        videoSurface = videoSurface,
                        exoPlayerState = exoPlayerState,
                        player = player,
                        uiState = uiState,
                        handleUiEvent = handleUiEvent,
                        onZoomedChange = { updateZoomed(item.photo.uuid, it) },
                    )
                }
            }
        }

        if (transitionThumbnail != null) {
            ImageViewerTransitionImage(
                photoUuid = anchoredPhotoUuid,
                thumbnail = transitionThumbnail,
                visible = drawTransitionImage,
            )
        }

        ImageViewerControls(
            showControls = uiState.inputs.showControls,
            currentItem = currentItem,
            handleUiEvent = handleUiEvent,
            uiState = uiState,
            onBack = { closing = true },
        )

        StatusBarBackground(Color.Black)
        NavigationBarBackground(Color.Black)
        ImageViewerSystemBarsVisibility(visible = uiState.inputs.showControls)
    }
}

@PreviewLightDark
@Composable
private fun ControlsPreview() {
    AppTheme {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Blue)
        ) {
            ImageViewerControls(
                showControls = true,
                currentItem = ImageViewerItem.Image(
                    photo = Photo(
                        fileName = "Preview File aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",
                        importedAt = System.currentTimeMillis(),
                        type = PhotoType.JPEG,
                        size = 512L,
                        lastModified = null,
                    )
                ),
                uiState = ImageViewerUiState(),
                handleUiEvent = {},
                onBack = {},
            )
        }
    }
}