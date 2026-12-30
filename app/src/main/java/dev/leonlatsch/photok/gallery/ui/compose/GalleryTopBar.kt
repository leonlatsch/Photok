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

package dev.leonlatsch.photok.gallery.ui.compose

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import dev.leonlatsch.photok.R
import dev.leonlatsch.photok.sort.domain.Sort
import dev.leonlatsch.photok.sort.domain.SortConfig
import dev.leonlatsch.photok.ui.theme.AppTheme
import dev.leonlatsch.photok.ui.uicomponents.AppName

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun GalleryTopBar(
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit,
) {
    val background = MaterialTheme.colorScheme.background

    TopAppBar(
        title = { AppName() },
        actions = actions,
        windowInsets = WindowInsets.statusBarsIgnoringVisibility,
        colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
        modifier = modifier
            .drawBehind {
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
            .padding(bottom = 16.dp),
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
                painter = painterResource(R.drawable.ic_sort),
                contentDescription = stringResource(R.string.sorting_sort),
            )
        }
    }
}

@PreviewLightDark
@Composable
private fun GalleryTopBarPreview() {
    AppTheme {
        GalleryTopBar {
            FloatingSortButton(
                sort = SortConfig.Gallery.default,
                config = SortConfig.Gallery,
                onClick = {},
                modifier = Modifier.padding(end = 8.dp),
            )
        }
    }
}

@PreviewLightDark
@Composable
private fun GalleryTopBarSortChangedPreview() {
    AppTheme {
        GalleryTopBar {
            FloatingSortButton(
                sort = SortConfig.Gallery.default.copy(field = Sort.Field.Size),
                config = SortConfig.Gallery,
                onClick = {},
                modifier = Modifier.padding(end = 8.dp),
            )
        }
    }
}
