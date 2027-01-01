/*
 *   Copyright 2020–2027 Leon Latsch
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

package dev.leonlatsch.photok.gallery.albums.ui.compose

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import dev.leonlatsch.photok.R
import dev.leonlatsch.photok.gallery.albums.ui.AlbumsUiEvent
import dev.leonlatsch.photok.main.ui.navigation.MainMenuFabEffect
import dev.leonlatsch.photok.ui.components.CardStackEmptyState
import dev.leonlatsch.photok.ui.components.CardStackStyle
import dev.leonlatsch.photok.ui.theme.AppTheme


@Composable
fun AlbumsPlaceholder(
    handleUiEvent: (AlbumsUiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize()) {
        CardStackEmptyState(
            style = CardStackStyle.Albums,
            title = stringResource(R.string.albums_empty_title),
            message = stringResource(R.string.albums_empty_subtitle),
            modifier = Modifier.align(Alignment.Center),
        )

        MainMenuFabEffect(
            label = stringResource(R.string.magic_fab_new_album_label),
            onClick = {
                handleUiEvent(AlbumsUiEvent.ShowCreateDialog)
            },
        )
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
private fun AlbumsPlaceholderPreview() {
    AppTheme {
        AlbumsPlaceholder(handleUiEvent = {})
    }
}