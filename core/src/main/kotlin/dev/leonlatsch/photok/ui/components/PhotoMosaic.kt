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


package dev.leonlatsch.photok.ui.components

import android.os.Build
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.FloatExponentialDecaySpec
import androidx.compose.animation.core.animateDecay
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import dev.leonlatsch.photok.core.R
import dev.leonlatsch.photok.ui.theme.Dimens

private const val MOSAIC_EPSILON = 0.01f
private const val MOSAIC_SCROLL_SPEED = 16f
private val MOSAIC_GAP = 10.dp
private val MOSAIC_TOP_SCRIM_HEIGHT = 140.dp
private val MOSAIC_BLUR_RADIUS = 24.dp
private val MOSAIC_TILE_SHAPE = RoundedCornerShape(20.dp)

private val MOSAIC_PHOTOS = listOf(
    R.drawable.onboarding_photo_1,
    R.drawable.onboarding_photo_2,
    R.drawable.onboarding_photo_3,
    R.drawable.onboarding_photo_4,
    R.drawable.onboarding_photo_5,
    R.drawable.onboarding_photo_6,
    R.drawable.onboarding_photo_7,
    R.drawable.onboarding_photo_8,
    R.drawable.onboarding_photo_9,
    R.drawable.onboarding_photo_10,
    R.drawable.onboarding_photo_11,
    R.drawable.onboarding_photo_12,
    R.drawable.onboarding_photo_13,
    R.drawable.onboarding_photo_14,
    R.drawable.onboarding_photo_15,
    R.drawable.onboarding_photo_16,
)

private class MosaicTileState(
    val height: Dp,
    @DrawableRes val photo: Int,
) {
    val extent: Float get() = height.value + MOSAIC_GAP.value
}

private fun randomMosaicTile() = MosaicTileState(
    height = listOf(72.dp, 88.dp, 104.dp, 120.dp).random(),
    photo = MOSAIC_PHOTOS.random(),
)

private class MosaicColumnState(private val viewportHeight: Float) {
    val tiles = mutableStateListOf<MosaicTileState>()
    var offset by mutableFloatStateOf(0f)
        private set
    private var nextTopTile = randomMosaicTile()

    init {
        normalize()
    }

    fun scrollBy(delta: Float): Boolean {
        offset += delta
        return normalize()
    }

    suspend fun settle(velocity: Float, onTileCrossed: () -> Unit) {
        var previous = 0f
        animateDecay(initialValue = 0f, initialVelocity = velocity, animationSpec = FloatExponentialDecaySpec()) { value, _ ->
            if (scrollBy(value - previous)) {
                onTileCrossed()
            }
            previous = value
        }
    }

    private fun normalize(): Boolean {
        var tileCrossed = false
        while (offset > MOSAIC_EPSILON) {
            tiles.add(0, nextTopTile)
            offset -= nextTopTile.extent
            nextTopTile = randomMosaicTile()
            tileCrossed = true
        }
        while (tiles.isNotEmpty() && offset + tiles.first().extent <= MOSAIC_EPSILON) {
            offset += tiles.first().extent
            tiles.removeAt(0)
            tileCrossed = true
        }
        while (offset + tiles.sumOf { it.extent.toDouble() } < viewportHeight) {
            tiles.add(randomMosaicTile())
        }
        while (offset + tiles.sumOf { it.extent.toDouble() } - tiles.last().extent >= viewportHeight) {
            tiles.removeAt(tiles.lastIndex)
        }
        return tileCrossed
    }
}

@Composable
fun PhotoMosaicBackground(
    bottomScrimMaxHeight: Dp,
    bottomScrimFadeStop: Float,
    bottomScrimSolidStop: Float,
    modifier: Modifier = Modifier,
) {
    val background = MaterialTheme.colorScheme.background
    val ime = WindowInsets.ime
    val mosaicLayer = rememberGraphicsLayer()
    val blurLayer = rememberGraphicsLayer()
    val blurMaskLayer = rememberGraphicsLayer().apply {
        compositingStrategy = CompositingStrategy.Offscreen
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val viewportHeight = maxHeight
        val columnCount = if (maxWidth >= 600.dp) 5 else 3

        Row(
            horizontalArrangement = Arrangement.spacedBy(MOSAIC_GAP),
            modifier = Modifier
                .fillMaxSize()
                .drawWithContent {
                    val imeHeight = ime.getBottom(this).toFloat()
                    val topScrimHeight = MOSAIC_TOP_SCRIM_HEIGHT.toPx()
                    val bottomScrimBottom = size.height - imeHeight
                    val bottomScrimHeight = bottomScrimMaxHeight.toPx()
                        .coerceAtMost(bottomScrimBottom - topScrimHeight)
                        .coerceAtLeast(0f)
                    val bottomScrimTop = bottomScrimBottom - bottomScrimHeight

                    mosaicLayer.record { this@drawWithContent.drawContent() }
                    drawLayer(mosaicLayer)

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        val blurRadius = MOSAIC_BLUR_RADIUS.toPx()

                        blurLayer.renderEffect = BlurEffect(blurRadius, blurRadius, TileMode.Clamp)
                        blurLayer.record { drawLayer(mosaicLayer) }
                        blurMaskLayer.record {
                            drawLayer(blurLayer)
                            drawRect(
                                brush = Brush.verticalGradient(
                                    0f to Color.Black,
                                    topScrimHeight / size.height to Color.Transparent,
                                    bottomScrimTop / size.height to Color.Transparent,
                                    (bottomScrimTop + bottomScrimFadeStop * bottomScrimHeight) / size.height to Color.Black,
                                ),
                                blendMode = BlendMode.DstIn,
                            )
                        }
                        drawLayer(blurMaskLayer)
                    }

                    drawRect(
                        brush = Brush.verticalGradient(
                            0f to background.copy(alpha = 0.6f),
                            1f to background.copy(alpha = 0f),
                            endY = topScrimHeight,
                        ),
                        size = size.copy(height = topScrimHeight),
                    )
                    drawRect(
                        brush = Brush.verticalGradient(
                            0f to background.copy(alpha = 0f),
                            bottomScrimFadeStop to background.copy(alpha = 0.85f),
                            bottomScrimSolidStop to background,
                            startY = bottomScrimTop,
                            endY = bottomScrimBottom,
                        ),
                        topLeft = Offset(0f, bottomScrimTop),
                        size = size.copy(height = bottomScrimHeight),
                    )
                    drawRect(
                        color = background,
                        topLeft = Offset(0f, bottomScrimBottom),
                        size = size.copy(height = imeHeight),
                    )
                }
                .padding(horizontal = Dimens.spacingSmall),
        ) {
            repeat(columnCount) { index ->
                key(viewportHeight) {
                    MosaicColumnAutoScrolling(
                        viewportHeight = viewportHeight,
                        speed = if (index % 2 == 0) MOSAIC_SCROLL_SPEED else -MOSAIC_SCROLL_SPEED,
                    )
                }
            }
        }
    }
}

@Composable
private fun RowScope.MosaicColumnAutoScrolling(viewportHeight: Dp, speed: Float) {
    val state = remember { MosaicColumnState(viewportHeight = viewportHeight.value) }
    var dragging by remember { mutableStateOf(false) }
    var releaseVelocity by remember { mutableFloatStateOf(0f) }
    val haptics = LocalHapticFeedback.current

    LaunchedEffect(state, dragging) {
        if (dragging) return@LaunchedEffect
        state.settle(releaseVelocity) {
            haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
        }
        var previousFrameNanos = withFrameNanos { it }
        while (true) {
            withFrameNanos { frameNanos ->
                state.scrollBy(speed * (frameNanos - previousFrameNanos) / 1_000_000_000f)
                previousFrameNanos = frameNanos
            }
        }
    }

    MosaicColumn(
        state = state,
        onDragStarted = { dragging = true },
        onDragStopped = { velocity ->
            releaseVelocity = velocity
            dragging = false
        },
    )
}

@Composable
private fun RowScope.MosaicColumn(
    state: MosaicColumnState,
    onDragStarted: () -> Unit,
    onDragStopped: (velocity: Float) -> Unit,
) {
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current

    Box(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .clipToBounds()
            .draggable(
                orientation = Orientation.Vertical,
                state = rememberDraggableState { delta ->
                    if (state.scrollBy(with(density) { delta.toDp() }.value)) {
                        haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                    }
                },
                onDragStarted = { onDragStarted() },
                onDragStopped = { velocity ->
                    onDragStopped(with(density) { velocity.toDp() }.value)
                },
            ),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(MOSAIC_GAP),
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight(align = Alignment.Top, unbounded = true)
                .offset { IntOffset(0, state.offset.dp.roundToPx()) },
        ) {
            state.tiles.forEach { tile ->
                key(tile) {
                    MosaicTile(tile = tile)
                }
            }
        }
    }
}

@Composable
private fun MosaicTile(tile: MosaicTileState) {
    Image(
        painter = painterResource(tile.photo),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier
            .fillMaxWidth()
            .height(tile.height)
            .clip(MOSAIC_TILE_SHAPE),
    )
}
