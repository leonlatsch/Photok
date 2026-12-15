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

package dev.leonlatsch.photok.gallery.albums.detail.ui.compose

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import dev.leonlatsch.photok.R
import dev.leonlatsch.photok.gallery.albums.detail.ui.AlbumDetailUiEvent
import dev.leonlatsch.photok.gallery.albums.detail.ui.AlbumDetailUiState
import dev.leonlatsch.photok.gallery.components.AlbumPickerDialog
import dev.leonlatsch.photok.gallery.components.MultiSelectionState
import dev.leonlatsch.photok.gallery.components.PhotoGallery
import dev.leonlatsch.photok.gallery.components.PhotoTile
import dev.leonlatsch.photok.gallery.components.rememberMultiSelectionState
import dev.leonlatsch.photok.imageviewer.ui.ImageViewerRenameError
import dev.leonlatsch.photok.model.database.entity.PhotoType
import dev.leonlatsch.photok.ui.theme.AppTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

@Composable
fun AlbumDetailContent(
    uiState: AlbumDetailUiState,
    handleUiEvent: (AlbumDetailUiEvent) -> Unit,
    renameErrors: Flow<ImageViewerRenameError>,
    renameSuccesses: Flow<Unit>,
    multiSelectionState: MultiSelectionState,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
) {
    var showAlbumSelection by rememberSaveable(multiSelectionState.selectedItems.value) {
        mutableStateOf(false)
    }

    PhotoGallery(
        contentPadding = contentPadding,
        photos = uiState.photos,
        albumName = uiState.albumName,
        multiSelectionState = multiSelectionState,
        onOpenPhoto = { handleUiEvent(AlbumDetailUiEvent.OpenPhoto(it)) },
        onExport = { targetUri ->
            handleUiEvent(
                AlbumDetailUiEvent.OnExport(
                    multiSelectionState.selectedItems.value.toList(),
                    targetUri,
                )
            )
        },
        onRename = {
            photo, newName -> run {
                handleUiEvent(AlbumDetailUiEvent.OnRename(photo, newName))
            }
        },
        renameErrors = renameErrors,
        renameSuccesses = renameSuccesses,
        onDelete = {
            handleUiEvent(
                AlbumDetailUiEvent.OnDelete(
                    multiSelectionState.selectedItems.value.toList()
                )
            )
        },
        onImportChoice = {
            handleUiEvent(AlbumDetailUiEvent.OnImportChoice(it))
        },
        additionalMultiSelectionActions = {
            val selectedIds = multiSelectionState.selectedItems.value.toList()
            val anyPinned = selectedIds.any { it in uiState.pinnedPhotoIds }
            val anyUnpinned = selectedIds.any { it !in uiState.pinnedPhotoIds }

            HorizontalDivider()
            DropdownMenuItem(
                text = { Text(stringResource(R.string.menu_ms_remove_from_album)) },
                onClick = {
                    handleUiEvent(AlbumDetailUiEvent.RemoveFromAlbum(selectedIds))
                    multiSelectionState.dismissMore()
                    multiSelectionState.cancelSelection()
                },
                leadingIcon = {
                    Icon(
                        painterResource(R.drawable.ic_close),
                        contentDescription = stringResource(R.string.menu_ms_remove_from_album),
                    )
                }
            )
            DropdownMenuItem(
                leadingIcon = {
                    Icon(
                        painter = painterResource(R.drawable.ic_folder),
                        contentDescription = null
                    )
                },
                text = { Text(stringResource(R.string.menu_ms_add_to_album)) },
                onClick = {
                    showAlbumSelection = true
                    multiSelectionState.dismissMore()
                },
            )
            if (anyUnpinned) {
                DropdownMenuItem(
                    leadingIcon = {
                        Icon(
                            painter = painterResource(R.drawable.ic_pin),
                            contentDescription = null,
                        )
                    },
                    text = { Text(stringResource(R.string.menu_ms_pin)) },
                    onClick = {
                        handleUiEvent(AlbumDetailUiEvent.SetPinned(selectedIds, pinned = true))
                        multiSelectionState.dismissMore()
                        multiSelectionState.cancelSelection()
                    },
                )
            }
            if (anyPinned) {
                DropdownMenuItem(
                    leadingIcon = {
                        Icon(
                            painter = painterResource(R.drawable.ic_pin_off),
                            contentDescription = null,
                        )
                    },
                    text = { Text(stringResource(R.string.menu_ms_unpin)) },
                    onClick = {
                        handleUiEvent(AlbumDetailUiEvent.SetPinned(selectedIds, pinned = false))
                        multiSelectionState.dismissMore()
                        multiSelectionState.cancelSelection()
                    },
                )
            }
        },
        modifier = modifier,
    )

    AlbumPickerDialog(
        visible = showAlbumSelection,
        selectedItemIds = multiSelectionState.selectedItems.value.toList(),
        onAlbumSelected = { multiSelectionState.cancelSelection() },
        onDismissRequest = { showAlbumSelection = false }
    )
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
private fun AlbumsDetailScreenPreview() {
    AppTheme {
        AlbumDetailContent(
            uiState = AlbumDetailUiState(
                "",
                "Album Name",
                listOf(
                    PhotoTile("file1", PhotoType.JPEG, "uuid1"),
                    PhotoTile("file2", PhotoType.JPEG, "uuid2"),
                    PhotoTile("file3", PhotoType.JPEG, "uuid3"),
                    PhotoTile("file4", PhotoType.JPEG, "uuid4"),
                    PhotoTile("file5", PhotoType.JPEG, "uuid5"),
                    PhotoTile("file6", PhotoType.JPEG, "uuid6"),
                    PhotoTile("file7", PhotoType.JPEG, "uuid7"),
                    PhotoTile("file8", PhotoType.JPEG, "uuid8"),
                )
            ),
            handleUiEvent = {},
            renameErrors = flowOf(),
            renameSuccesses = flowOf(),
            multiSelectionState = rememberMultiSelectionState(items = emptyList()),
        )
    }
}
