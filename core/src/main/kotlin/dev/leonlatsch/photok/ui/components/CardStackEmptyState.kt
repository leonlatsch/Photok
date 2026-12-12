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

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector2D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import dev.leonlatsch.photok.core.R
import dev.leonlatsch.photok.ui.theme.AppTheme
import dev.leonlatsch.photok.ui.theme.Dimens
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

enum class CardStackStyle {
    Photos,
    Albums,
}

@Composable
fun CardStackEmptyState(
    style: CardStackStyle,
    title: String,
    message: String?,
    modifier: Modifier = Modifier,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .widthIn(max = 420.dp)
            .padding(horizontal = Dimens.spacingXxLarge),
    ) {
        BoxWithConstraints(
            contentAlignment = Alignment.Center,
            modifier = Modifier.weight(1f, fill = false),
        ) {
            if (maxHeight >= CARD_STACK_HEIGHT + CARD_STACK_SPACING) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CardStack(style = style)
                    Spacer(modifier = Modifier.height(CARD_STACK_SPACING))
                }
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Dimens.spacingXSmall),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )
            if (message != null) {
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

private val CARD_STACK_PHOTOS = listOf(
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

private val FAN_ROTATIONS = listOf(-12f, 10f, 0f)
private val FAN_OFFSETS = listOf(
    DpOffset((-46).dp, 10.dp),
    DpOffset(46.dp, 8.dp),
    DpOffset(0.dp, 0.dp),
)
private val CARD_STACK_WIDTH = 200.dp
private val CARD_STACK_HEIGHT = 150.dp
private val CARD_STACK_SPACING = Dimens.spacingXLarge + Dimens.spacingSmall
private val THROW_DISTANCE = 70.dp
private val FLOAT_DISTANCE = 6.dp

private val GLASS_BORDER = Brush.linearGradient(
    listOf(
        Color.White.copy(alpha = 0.6f),
        Color.White.copy(alpha = 0.05f),
        Color.White.copy(alpha = 0.3f),
    )
)

@Composable
private fun CardStack(style: CardStackStyle) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    var photos by rememberSaveable { mutableStateOf(CARD_STACK_PHOTOS.shuffled().take(3)) }
    val dragOffsets = remember { mutableMapOf<Int, Animatable<Offset, AnimationVector2D>>() }
    var draggedPhoto by remember { mutableStateOf<Int?>(null) }
    var liveDrag by remember { mutableStateOf(Offset.Zero) }
    var isFanned by rememberSaveable { mutableStateOf(false) }

    val fan by animateFloatAsState(
        targetValue = if (isFanned) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessLow),
        label = "fan",
    )

    val floatProgress by rememberInfiniteTransition(label = "float").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "floatProgress",
    )

    LaunchedEffect(Unit) {
        delay(150.milliseconds)
        isFanned = true
    }

    fun dragOffsetOf(photo: Int): Animatable<Offset, AnimationVector2D> =
        dragOffsets.getOrPut(photo) { Animatable(Offset.Zero, Offset.VectorConverter) }

    fun releaseDrag(photo: Int) {
        val releasedAt = liveDrag
        draggedPhoto = null
        liveDrag = Offset.Zero
        scope.launch {
            val dragOffset = dragOffsetOf(photo)
            dragOffset.snapTo(dragOffset.value + releasedAt)
            dragOffset.animateTo(
                targetValue = Offset.Zero,
                animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow),
            )
        }
    }

    fun sendTopCardToBack() {
        val top = photos.last()
        photos = listOf(top) + photos.dropLast(1)
        releaseDrag(top)
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(width = CARD_STACK_WIDTH, height = CARD_STACK_HEIGHT)
            .graphicsLayer {
                translationY = -FLOAT_DISTANCE.toPx() * floatProgress
            }
            .pointerInput(Unit) {
                detectTapGestures {
                    haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
                    sendTopCardToBack()
                }
            },
    ) {
        photos.forEachIndexed { index, photo ->
            key(photo) {
                val isTop = index == photos.lastIndex
                val dragOffset = dragOffsetOf(photo)

                val rotation by animateFloatAsState(
                    targetValue = FAN_ROTATIONS[index],
                    animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow),
                    label = "rotation",
                )
                val offsetX by animateFloatAsState(
                    targetValue = FAN_OFFSETS[index].x.value,
                    animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow),
                    label = "offsetX",
                )
                val offsetY by animateFloatAsState(
                    targetValue = FAN_OFFSETS[index].y.value,
                    animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow),
                    label = "offsetY",
                )
                val scale by animateFloatAsState(
                    targetValue = if (draggedPhoto == photo) 1.08f else 1f,
                    animationSpec = spring(dampingRatio = 0.6f),
                    label = "scale",
                )

                val dragModifier = if (isTop) {
                    Modifier.pointerInput(photo) {
                        awaitEachGesture {
                            val down = awaitFirstDown()
                            val slopChange = awaitTouchSlopOrCancellation(down.id) { change, _ ->
                                change.consume()
                            } ?: return@awaitEachGesture

                            draggedPhoto = photo
                            liveDrag = slopChange.position - down.position
                            haptic.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)

                            val completed = drag(slopChange.id) { change ->
                                liveDrag = change.position - down.position
                                change.consume()
                            }

                            if (completed && liveDrag.getDistance() > THROW_DISTANCE.toPx()) {
                                haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
                                sendTopCardToBack()
                            } else {
                                haptic.performHapticFeedback(HapticFeedbackType.GestureEnd)
                                releaseDrag(photo)
                            }
                        }
                    }
                } else {
                    Modifier
                }

                Box(
                    modifier = Modifier
                        .then(dragModifier)
                        .graphicsLayer {
                            val drag = dragOffset.value + if (draggedPhoto == photo) liveDrag else Offset.Zero
                            translationX = offsetX.dp.toPx() * fan + drag.x
                            translationY = offsetY.dp.toPx() * fan + drag.y
                            rotationZ = rotation * fan + with(density) { drag.x.toDp().value } / 10f
                            scaleX = scale
                            scaleY = scale
                        }
                ) {
                    when (style) {
                        CardStackStyle.Photos -> PhotoCard(photo = photo)
                        CardStackStyle.Albums -> AlbumCard(photo = photo)
                    }
                }
            }
        }
    }
}

@Composable
private fun CardFrame(
    cornerRadius: Dp,
    content: @Composable () -> Unit,
) {
    val padding = 4.dp

    val shape = RoundedCornerShape(cornerRadius + padding)

    Box(
        modifier = Modifier
            .dropShadow(
                shape = shape,
                shadow = Shadow(
                    radius = 12.dp,
                    color = Color.Black.copy(alpha = 0.18f),
                    offset = DpOffset(0.dp, 6.dp),
                ),
            )
            .background(MaterialTheme.colorScheme.surfaceContainerHighest, shape)
            .padding(4.dp)
    ) {
        content()
    }
}

@Composable
private fun PhotoCard(@DrawableRes photo: Int) {
    val cornerRadius = 12.dp

    CardFrame(cornerRadius = cornerRadius) {
        Image(
            painter = painterResource(photo),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(width = 100.dp, height = 128.dp)
                .clip(RoundedCornerShape(cornerRadius)),
        )
    }
}

@Composable
private fun AlbumCard(@DrawableRes photo: Int) {
    val cornerRadius = 12.dp

    CardFrame(cornerRadius = cornerRadius) {
        Box(
            modifier = Modifier
                .size(112.dp)
                .clip(RoundedCornerShape(cornerRadius)),
        ) {
            Image(
                painter = painterResource(photo),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(112.dp),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(44.dp)
                    .background(
                        Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.6f)))
                    )
            )
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 54.dp, height = 7.dp)
                        .background(Color.White.copy(alpha = 0.95f), CircleShape)
                )
                Box(
                    modifier = Modifier
                        .size(width = 28.dp, height = 5.dp)
                        .background(Color.White.copy(alpha = 0.6f), CircleShape)
                )
            }
        }
    }
}

@PreviewLightDark
@Composable
private fun CardStackEmptyStatePhotosPreview() {
    AppTheme {
        Surface {
            CardStackEmptyState(
                style = CardStackStyle.Photos,
                title = "There are no files in your safe",
                message = "Everything you import is encrypted right away. Add more whenever you like.",
            )
        }
    }
}

@PreviewLightDark
@Composable
private fun CardStackEmptyStateAlbumsPreview() {
    AppTheme {
        Surface {
            CardStackEmptyState(
                style = CardStackStyle.Albums,
                title = "Bring order to your safe",
                message = "Group your photos and videos into albums to find them faster.",
            )
        }
    }
}
