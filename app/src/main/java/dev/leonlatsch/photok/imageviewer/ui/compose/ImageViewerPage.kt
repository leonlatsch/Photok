/*
 *   Copyright 2020–2026 Leon Latsch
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

@file:OptIn(ExperimentalLayoutApi::class)

package dev.leonlatsch.photok.imageviewer.ui.compose

import android.content.res.Configuration.ORIENTATION_LANDSCAPE
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.compose.ContentFrame
import androidx.media3.ui.compose.SURFACE_TYPE_SURFACE_VIEW
import androidx.media3.ui.compose.SURFACE_TYPE_TEXTURE_VIEW
import coil.compose.AsyncImagePainter
import dev.leonlatsch.photok.R
import dev.leonlatsch.photok.imageviewer.ui.ImageViewerItem
import dev.leonlatsch.photok.imageviewer.ui.ImageViewerUiEvent
import dev.leonlatsch.photok.imageviewer.ui.ImageViewerUiState
import dev.leonlatsch.photok.model.database.entity.Photo
import dev.leonlatsch.photok.transcoding.compose.SubSampledImage
import dev.leonlatsch.photok.transcoding.compose.model.EncryptedImageRequestData
import dev.leonlatsch.photok.transcoding.compose.rememberEncryptedImagePainter
import dev.leonlatsch.photok.transcoding.compose.supportsSubSampling
import dev.leonlatsch.photok.ui.theme.Dimens
import me.saket.telephoto.zoomable.EnabledZoomGestures
import me.saket.telephoto.zoomable.ZoomSpec
import me.saket.telephoto.zoomable.ZoomableState
import me.saket.telephoto.zoomable.rememberZoomableState
import me.saket.telephoto.zoomable.zoomable
import java.util.Locale

@Composable
fun BoxScope.ImageViewerImagePage(
    item: ImageViewerItem.Image,
    uiState: ImageViewerUiState,
    handleUiEvent: (ImageViewerUiEvent) -> Unit,
    onZoomedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val photo = item.photo

    val zoomableState = rememberZoomableState(zoomSpec = ZoomSpec(maxZoomFactor = 4f))
    ReportZoomed(zoomableState, onZoomedChange)

    if (photo.type.supportsSubSampling) {
        SubSampledImage(
            photo = photo,
            zoomableState = zoomableState,
            onClick = { handleUiEvent(ImageViewerUiEvent.ToggleShowControls) },
            modifier = modifier,
        )
    } else {
        CoilImage(
            photo = photo,
            zoomableState = zoomableState,
            onClick = { handleUiEvent(ImageViewerUiEvent.ToggleShowControls) },
            modifier = modifier,
        )
    }

    TopGradient(visible = uiState.inputs.showControls)
    BottomGradient(visible = uiState.inputs.showControls)
}

@Composable
private fun CoilImage(
    photo: Photo,
    zoomableState: ZoomableState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val requestData = remember(photo) {
        EncryptedImageRequestData.VaultFile(
            internalFileName = photo.internalFileName,
            mimeType = photo.type.mimeType,
            playAnimation = true,
        )
    }

    val thumbnailRequestData = remember(photo) {
        EncryptedImageRequestData.Thumbnail(
            uuid = photo.uuid,
            type = photo.type,
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .zoomable(
                onClick = { onClick() },
                state = zoomableState,
                gestures = EnabledZoomGestures.ZoomAndPan,
            ),
    ) {
        val painter = rememberEncryptedImagePainter(
            data = requestData,
            placeholder = android.R.color.transparent,
        )

        if (painter.state !is AsyncImagePainter.State.Success) {
            Image(
                painter = rememberEncryptedImagePainter(
                    data = thumbnailRequestData,
                    placeholder = android.R.color.black,
                    placeholderMemoryCacheKey = thumbnailRequestData.memoryCacheKey,
                ),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
            )
        }

        Image(
            painter = painter,
            contentDescription = photo.fileName,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun ReportZoomed(
    zoomableState: ZoomableState,
    onZoomedChange: (Boolean) -> Unit,
) {
    val currentOnZoomedChange by rememberUpdatedState(onZoomedChange)

    LaunchedEffect(zoomableState) {
        snapshotFlow { (zoomableState.zoomFraction ?: 0f) > 0.01f }
            .collect { currentOnZoomedChange(it) }
    }

    DisposableEffect(Unit) {
        onDispose { currentOnZoomedChange(false) }
    }
}


@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun BoxScope.ImageViewerVideoPage(
    item: ImageViewerItem.Video,
    isCurrentItem: Boolean,
    videoSurface: VideoSurface,
    exoPlayerState: ExoPlayerState,
    player: Player,
    uiState: ImageViewerUiState,
    handleUiEvent: (ImageViewerUiEvent) -> Unit,
    onZoomedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val zoomableState = rememberZoomableState(zoomSpec = ZoomSpec(maxZoomFactor = 4f))
    ReportZoomed(zoomableState, onZoomedChange)

    ContentFrame(
        player = if (isCurrentItem) player else null,
        surfaceType = when (videoSurface) {
            VideoSurface.Texture -> SURFACE_TYPE_TEXTURE_VIEW
            VideoSurface.Surface -> SURFACE_TYPE_SURFACE_VIEW
        },
        shutter = {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .background(Color.Black) // Important! Otherwise last frame is background
                    .fillMaxSize()
            ) {
                val photo = item.photo

                val requestData = remember(photo) {

                    EncryptedImageRequestData.VaultFile(
                        internalFileName = photo.internalVideoPreviewFileName,
                        mimeType = photo.type.mimeType,
                        playAnimation = false,
                    )
                }

                Image(
                    painter = rememberEncryptedImagePainter(
                        data = requestData,
                        placeholder = android.R.color.black,
                    ),
                    contentDescription = photo.fileName,
                    modifier = modifier.fillMaxSize()
                )

                CircularProgressIndicator(
                    color = LocalContentColor.current,
                )
            }
        },
        modifier = modifier
            .fillMaxSize()
            .zoomable(
                onClick = {
                    handleUiEvent(ImageViewerUiEvent.ToggleShowControls)
                },
                state = zoomableState,
                gestures = EnabledZoomGestures.ZoomAndPan,
            ),
    )

    TopGradient(visible = uiState.inputs.showControls)
    BottomVideoGradient(visible = uiState.inputs.showControls)

    val sliderOffset = if (LocalConfiguration.current.orientation == ORIENTATION_LANDSCAPE) {
        20.dp
    } else {
        110.dp
    }

    AnimatedVisibility(
        visible = uiState.inputs.showControls,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .padding(
                WindowInsets.displayCutout
                    .only(WindowInsetsSides.Horizontal)
                    .asPaddingValues()
            )
            .padding(bottom = sliderOffset)
            .navigationBarsPadding()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
            ) {
                AnimatedContent(
                    targetState = exoPlayerState.isPlaying,
                    transitionSpec = {
                        fadeIn() togetherWith fadeOut()
                    },
                ) { isPlaying ->
                    val icon = if (isPlaying) {
                        R.drawable.media3_icon_pause
                    } else {
                        R.drawable.media3_icon_play
                    }
                    IconButton(
                        onClick = {
                            if (isPlaying) {
                                player.pause()
                            } else {
                                if (exoPlayerState.playbackState == Player.STATE_ENDED) {
                                    player.seekTo(0L)
                                }
                                player.play()
                            }
                        },
                        enabled = exoPlayerState.availableCommands.contains(ExoPlayer.COMMAND_PLAY_PAUSE)
                    ) {
                        Icon(
                            painter = painterResource(icon),
                            contentDescription = stringResource(
                                if (isPlaying) R.string.video_player_pause else R.string.video_player_play
                            ),
                        )
                    }
                }

                val formattedPosition = remember(exoPlayerState.position, isCurrentItem) {
                    if (isCurrentItem) {
                        exoPlayerState.position.toVideoTime()
                    } else {
                        "00:00"
                    }
                }
                val formattedDuration = remember(exoPlayerState.duration, isCurrentItem) {
                    if (isCurrentItem) {
                        exoPlayerState.duration.toVideoTime()
                    } else {
                        "00:00"
                    }
                }

                Text(
                    text = "$formattedPosition / $formattedDuration",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                AnimatedContent(
                    targetState = uiState.muteVideoPlayer,
                    transitionSpec = {
                        fadeIn() togetherWith fadeOut()
                    },
                ) { isMute ->
                    val icon = if (isMute) {
                        R.drawable.media3_icon_volume_off
                    } else {
                        R.drawable.media3_icon_volume_up
                    }
                    IconButton(
                        onClick = {
                            handleUiEvent(ImageViewerUiEvent.ToggleMuteVideoPlayer)
                        },
                        enabled = exoPlayerState.availableCommands.contains(ExoPlayer.COMMAND_SET_VOLUME)
                    ) {
                        Icon(
                            painter = painterResource(icon),
                            contentDescription = stringResource(
                                if (isMute) R.string.video_player_unmute else R.string.video_player_mute
                            )
                        )
                    }
                }
            }

            val sliderColors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = Color.White,
                inactiveTrackColor = Color.White.copy(alpha = 0.4f)
            )

            val safePosition by remember(isCurrentItem) {
                derivedStateOf {
                    if (isCurrentItem) {
                        exoPlayerState.position.coerceAtMost(exoPlayerState.duration)
                    } else {
                        0L
                    }
                }
            }

            val safeDuration by remember(isCurrentItem) {
                derivedStateOf {
                    if (isCurrentItem) {
                        exoPlayerState.duration.coerceAtLeast(minimumValue = 0L)
                    } else {
                        1L
                    }
                }
            }

            var wasPlayingWhenStartedScrubbing by remember { mutableStateOf(false) }

            Slider(
                value = safePosition.toFloat(),
                onValueChange = {
                    if (!exoPlayerState.isScrubbing) {
                        wasPlayingWhenStartedScrubbing = exoPlayerState.isPlaying
                    }

                    player.pause()
                    exoPlayerState.isScrubbing = true
                    exoPlayerState.position = it.toLong()
                },
                onValueChangeFinished = {
                    player.seekTo(exoPlayerState.position)

                    if (wasPlayingWhenStartedScrubbing) {
                        player.play()
                        wasPlayingWhenStartedScrubbing = false
                    }

                    exoPlayerState.isScrubbing = false
                },
                valueRange = 0f..safeDuration.toFloat(),
                colors = sliderColors,
                enabled = exoPlayerState.availableCommands.contains(ExoPlayer.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Dimens.spacingLarge)
            )
        }

    }

}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BoxScope.TopGradient(visible: Boolean) {
    val statusBarsHeight = WindowInsets
        .statusBarsIgnoringVisibility
        .asPaddingValues()
        .calculateTopPadding()


    val brush = remember {
        Brush.verticalGradient(
            colors = listOf(
                Color.Black.copy(alpha = 0.6f),
                Color.Transparent,
            )
        )
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.align(Alignment.TopCenter)

    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(TopAppBarDefaults.TopAppBarExpandedHeight + statusBarsHeight + 40.dp)
                .background(brush)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BoxScope.BottomGradient(visible: Boolean) {
    val navBarHeight = WindowInsets
        .navigationBarsIgnoringVisibility
        .asPaddingValues()
        .calculateBottomPadding()

    val brush = remember {
        Brush.verticalGradient(
            colors = listOf(
                Color.Transparent,
                Color.Black.copy(alpha = 0.6f),
            )
        )
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.align(Alignment.BottomCenter)

    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(80.dp + navBarHeight + 40.dp)
                .background(brush)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BoxScope.BottomVideoGradient(visible: Boolean) {
    val navBarHeight = WindowInsets
        .navigationBarsIgnoringVisibility
        .asPaddingValues()
        .calculateBottomPadding()

    val brush = remember {
        Brush.verticalGradient(
            colors = listOf(
                Color.Transparent,
                Color.Black.copy(alpha = 0.4f),
                Color.Black.copy(alpha = 0.6f),
            )
        )
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.align(Alignment.BottomCenter)

    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(80.dp + navBarHeight + 180.dp)
                .background(brush)
        )
    }
}

fun Long.toVideoTime(): String {
    val totalSeconds = this / 1_000

    val seconds = (totalSeconds % 60)
    val minutes = (totalSeconds / 60) % 60
    val hours = (totalSeconds / 3_600)

    return when {
        hours > 0 -> String.format(Locale.getDefault(), "%d:%02d:%02d", hours, minutes, seconds)
        else -> String.format(Locale.getDefault(), "%d:%02d", minutes, seconds)
    }
}

/**
 * A [VideoSurface.Surface] keeps HDR video, but it ignores the alpha that hides the pager during
 * the shared element transition, so it is only used while no transition runs.
 */
enum class VideoSurface { Texture, Surface }
