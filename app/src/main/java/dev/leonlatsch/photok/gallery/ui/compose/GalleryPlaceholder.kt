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

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import dev.leonlatsch.photok.R
import dev.leonlatsch.photok.gallery.components.ImportMenuBottomSheet
import dev.leonlatsch.photok.gallery.ui.GalleryUiEvent
import dev.leonlatsch.photok.main.ui.navigation.MainMenuFabEffect
import dev.leonlatsch.photok.ui.components.CardStackEmptyState
import dev.leonlatsch.photok.ui.components.CardStackStyle
import dev.leonlatsch.photok.ui.theme.AppTheme

@Composable
fun GalleryPlaceholder(
    handleUiEvent: (GalleryUiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize()) {

        var importMenuBottomSheetVisible by remember { mutableStateOf(false) }

        CardStackEmptyState(
            style = CardStackStyle.Photos,
            title = stringResource(R.string.gallery_placeholder),
            message = stringResource(R.string.onboarding_add_photos_subtitle),
            modifier = Modifier.align(Alignment.Center),
        )

        MainMenuFabEffect(
            label = stringResource(R.string.import_menu_fab_label),
            onClick = {
                importMenuBottomSheetVisible = true
            },
        )

        ImportMenuBottomSheet(
            open = importMenuBottomSheetVisible,
            onDismissRequest = {
                importMenuBottomSheetVisible = false
            },
            albumName = null,
            onImportChoice = {
                handleUiEvent(GalleryUiEvent.OnImportChoice(it))
            }
        )
    }
}

@PreviewLightDark
@Composable
private fun GalleryPlaceholderPreview() {
    AppTheme {
        Surface() {
            GalleryPlaceholder(
                handleUiEvent = {}
            )
        }
    }
}