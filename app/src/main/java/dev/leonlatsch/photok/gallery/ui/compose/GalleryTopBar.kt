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

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import dev.leonlatsch.photok.gallery.components.FloatingSortButton
import dev.leonlatsch.photok.gallery.components.topBarGradient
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
    TopAppBar(
        title = { AppName() },
        actions = actions,
        windowInsets = WindowInsets.statusBarsIgnoringVisibility,
        colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
        modifier = modifier
            .topBarGradient()
            .padding(bottom = 16.dp),
    )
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
