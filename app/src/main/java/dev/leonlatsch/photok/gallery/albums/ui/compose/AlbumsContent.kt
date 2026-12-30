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

package dev.leonlatsch.photok.gallery.albums.ui.compose

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import dev.leonlatsch.photok.R
import dev.leonlatsch.photok.gallery.albums.domain.DisplayMode
import dev.leonlatsch.photok.gallery.albums.ui.AlbumsUiEvent
import dev.leonlatsch.photok.gallery.components.AlbumsGrid
import dev.leonlatsch.photok.gallery.components.AlbumsList
import dev.leonlatsch.photok.ui.components.MagicFab

@Composable
fun AlbumsContent(
    content: AlbumsUiState.Content,
    handleUiEvent: (AlbumsUiEvent) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    gridState: LazyGridState = rememberLazyGridState(),
    listState: LazyListState = rememberLazyListState(),
) {
    Box(
        modifier = modifier.fillMaxSize(),
    ) {
        AlbumsGridOrList(
            albums = content.albums,
            onAlbumClicked = { handleUiEvent(AlbumsUiEvent.OpenAlbum(it)) },
            displayMode = content.displayMode,
            contentPadding = contentPadding,
            gridState = gridState,
            listState = listState,
        )

        MagicFab(
            label = stringResource(R.string.magic_fab_new_album_label),
            onClick = {
                handleUiEvent(AlbumsUiEvent.ShowCreateDialog)
            },
            modifier = Modifier.padding(bottom = contentPadding.calculateBottomPadding()),
        )
    }
}

@Composable
fun AlbumsGridOrList(
    albums: List<AlbumItem>,
    onAlbumClicked: (String) -> Unit,
    displayMode: DisplayMode,
    contentPadding: PaddingValues = PaddingValues(),
    gridState: LazyGridState = rememberLazyGridState(),
    listState: LazyListState = rememberLazyListState(),
) {
    RevealCreatedAlbumEffect(
        albums = albums,
        displayMode = displayMode,
        gridState = gridState,
        listState = listState,
    )

    Crossfade(displayMode) {
        when (it) {
            DisplayMode.Grid -> {
                AlbumsGrid(
                    albums = albums,
                    onAlbumClicked = onAlbumClicked,
                    contentPadding = contentPadding,
                    gridState = gridState,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            DisplayMode.List -> {
                AlbumsList(
                    albums = albums,
                    onAlbumClicked = onAlbumClicked,
                    contentPadding = contentPadding,
                    listState = listState,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun RevealCreatedAlbumEffect(
    albums: List<AlbumItem>,
    displayMode: DisplayMode,
    gridState: LazyGridState,
    listState: LazyListState,
) {
    val firstAlbumId = albums.firstOrNull()?.id
    var knownAlbumIds by remember { mutableStateOf(albums.map { it.id }.toSet()) }

    LaunchedEffect(firstAlbumId) {
        val firstAlbumIsNew = firstAlbumId != null && firstAlbumId !in knownAlbumIds
        knownAlbumIds = albums.map { it.id }.toSet()

        if (firstAlbumIsNew) {
            when (displayMode) {
                DisplayMode.Grid -> gridState.animateScrollToItem(0)
                DisplayMode.List -> listState.animateScrollToItem(0)
            }
        }
    }
}
