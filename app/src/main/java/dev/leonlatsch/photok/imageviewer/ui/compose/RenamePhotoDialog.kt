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

package dev.leonlatsch.photok.imageviewer.ui.compose

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import dev.leonlatsch.photok.R
import dev.leonlatsch.photok.model.domain.PhotoNameValidator
import dev.leonlatsch.photok.ui.theme.AppTheme

@Composable
fun RenamePhotoDialog(
    show: Boolean,
    currentName: String,
    onDismissRequest: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    val focusRequester = remember { FocusRequester() }

    if (show) {
        LaunchedEffect(Unit) {
            focusRequester.requestFocus()
        }

        Dialog(onDismissRequest = onDismissRequest) {
            Card(
                shape = MaterialTheme.shapes.extraLarge,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(16.dp),
                ) {
                    var baseName by remember { mutableStateOf(currentName) }

                    Text(
                        stringResource(R.string.view_photo_rename_title),
                        style = MaterialTheme.typography.headlineSmall,
                    )

                    OutlinedTextField(
                        value = baseName,
                        onValueChange = { baseName = it },
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Words,
                            autoCorrect = true,
                            keyboardType = KeyboardType.Text,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                val trimmed = baseName.trim()
                                if (PhotoNameValidator.isValidBaseName(trimmed)) {
                                    onDismissRequest()
                                    onConfirm(trimmed)
                                }
                            }
                        ),
                        maxLines = 1,
                        modifier = Modifier.focusRequester(focusRequester),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        TextButton(onClick = onDismissRequest) {
                            Text(stringResource(R.string.common_cancel))
                        }
                        Button(
                            onClick = {
                                val trimmed = baseName.trim()
                                onDismissRequest()
                                onConfirm(trimmed)
                            },
                            enabled = PhotoNameValidator.isValidBaseName(baseName.trim()),
                        ) {
                            Text(stringResource(R.string.common_rename))
                        }
                    }
                }
            }
        }
    }
}

@Preview
@Composable
private fun RenamePhotoDialogPreview() {
    AppTheme {
        RenamePhotoDialog(
            show = true,
            currentName = "my photo",
            onDismissRequest = {},
            onConfirm = {},
        )
    }
}
