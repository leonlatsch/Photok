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

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.leonlatsch.photok.R
import dev.leonlatsch.photok.sort.domain.Sort
import dev.leonlatsch.photok.sort.domain.SortConfig

@Composable
fun Modifier.topBarGradient(): Modifier {
    val background = MaterialTheme.colorScheme.background

    return drawBehind {
        drawRect(
            Brush.verticalGradient(
                0f to background.copy(alpha = 0.95f),
                0.4f to background.copy(alpha = 0.88f),
                0.6f to background.copy(alpha = 0.74f),
                0.75f to background.copy(alpha = 0.5f),
                0.88f to background.copy(alpha = 0.2f),
                1f to background.copy(alpha = 0f),
            )
        )
    }
}

@Composable
fun FloatingTopBarButton(
    onClick: () -> Unit,
    painter: Painter,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    FloatingButton(
        onClick = onClick,
        painter = painter,
        contentDescription = contentDescription,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        iconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier,
    )
}

@Composable
fun FloatingSortButton(
    sort: Sort,
    config: SortConfig,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val colorSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Color>()
    val isSortChanged = sort != config.default

    val containerColor by animateColorAsState(
        targetValue = if (isSortChanged) colorScheme.primary else colorScheme.surfaceContainerHigh,
        animationSpec = colorSpec,
    )
    val iconColor by animateColorAsState(
        targetValue = if (isSortChanged) colorScheme.onPrimary else colorScheme.onSurfaceVariant,
        animationSpec = colorSpec,
    )

    FloatingButton(
        onClick = onClick,
        painter = painterResource(R.drawable.ic_sort),
        contentDescription = stringResource(R.string.sorting_sort),
        containerColor = containerColor,
        iconColor = iconColor,
        modifier = modifier,
    )
}

@Composable
private fun FloatingButton(
    onClick: () -> Unit,
    painter: Painter,
    contentDescription: String,
    containerColor: Color,
    iconColor: Color,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier) {
        Surface(
            shape = CircleShape,
            color = containerColor,
            shadowElevation = 6.dp,
            modifier = Modifier
                .matchParentSize()
                .padding(4.dp),
            content = {},
        )
        IconButton(
            onClick = onClick,
            colors = IconButtonDefaults.iconButtonColors(contentColor = iconColor),
        ) {
            Icon(
                painter = painter,
                contentDescription = contentDescription,
            )
        }
    }
}
