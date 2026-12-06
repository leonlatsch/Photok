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

package dev.leonlatsch.photok.gallery.components

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toIntRect
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private val TopEdgeZone = 60.dp
private val BottomEdgeZone = 100.dp
private val MaxAutoScrollSpeed = 14.dp

@Composable
fun Modifier.dragToSelect(
    gridState: LazyGridState,
    keys: List<String>,
    contentPadding: PaddingValues,
    onBegan: (String) -> Unit,
    onChanged: (List<String>) -> Unit,
    onEnded: () -> Unit,
): Modifier {
    val currentKeys by rememberUpdatedState(keys)
    val currentOnBegan by rememberUpdatedState(onBegan)
    val currentOnChanged by rememberUpdatedState(onChanged)
    val currentOnEnded by rememberUpdatedState(onEnded)
    val startPadding = contentPadding.calculateStartPadding(LocalLayoutDirection.current)

    return pointerInput(gridState) {
        coroutineScope {
            val scope = this

            fun indexAt(position: Offset): Int? {
                val layoutInfo = gridState.layoutInfo
                val hitPoint = IntOffset(
                    x = (position.x - startPadding.toPx()).roundToInt(),
                    y = position.y.roundToInt() - layoutInfo.beforeContentPadding,
                )
                val item = layoutInfo.visibleItemsInfo.find {
                    it.size.toIntRect().contains(hitPoint - it.offset)
                } ?: return null
                return currentKeys.indexOf(item.key).takeIf { it >= 0 }
            }

            fun autoScrollDelta(y: Float): Float {
                val layoutInfo = gridState.layoutInfo
                val topEdgeZone = TopEdgeZone.toPx()
                val bottomEdgeZone = BottomEdgeZone.toPx()
                val maxSpeed = MaxAutoScrollSpeed.toPx()
                val top = layoutInfo.beforeContentPadding.toFloat()
                val bottom = (size.height - layoutInfo.afterContentPadding).toFloat()

                return when {
                    y < top + topEdgeZone -> -maxSpeed * min(1f, (top + topEdgeZone - y) / topEdgeZone)
                    y > bottom - bottomEdgeZone -> maxSpeed * min(1f, (y - (bottom - bottomEdgeZone)) / bottomEdgeZone)
                    else -> 0f
                }
            }

            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val longPress = awaitLongPressOrCancellation(down.id) ?: return@awaitEachGesture
                val anchorIndex = indexAt(longPress.position) ?: return@awaitEachGesture

                var currentIndex = anchorIndex
                var position = longPress.position

                fun update() {
                    val index = indexAt(position) ?: return
                    if (index == currentIndex) return
                    currentIndex = index
                    currentOnChanged(currentKeys.subList(min(anchorIndex, index), max(anchorIndex, index) + 1))
                }

                currentOnBegan(currentKeys[anchorIndex])

                val autoScroll = scope.launch {
                    while (true) {
                        withFrameNanos { }
                        val delta = autoScrollDelta(position.y)
                        if (delta != 0f && gridState.scrollBy(delta) != 0f) {
                            update()
                        }
                    }
                }

                try {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        event.changes.forEach { it.consume() }
                        val change = event.changes.firstOrNull { it.id == longPress.id }
                        if (change == null || !change.pressed) break
                        position = change.position
                        update()
                    }
                } finally {
                    autoScroll.cancel()
                    currentOnEnded()
                }
            }
        }
    }
}
