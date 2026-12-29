/*
 *   Copyright 2020-2026 Leon Latsch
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

package dev.leonlatsch.photok.settings.ui.decoyvault

import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.leonlatsch.photok.R
import dev.leonlatsch.photok.ui.components.DialogViewModelStoreOwner
import dev.leonlatsch.photok.ui.components.PasswordField
import dev.leonlatsch.photok.ui.theme.Dimens
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DecoyVaultSheet(
    onDismissRequest: () -> Unit,
) {
    DialogViewModelStoreOwner {
        val viewModel: DecoyVaultViewModel = hiltViewModel()

        val uiState by viewModel.uiState.collectAsStateWithLifecycle()

        SheetContent(
            uiState = uiState,
            handleUiEvent = viewModel::handleUiEvent,
            onDismissRequest = onDismissRequest,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SheetContent(
    uiState: DecoyVaultUiState,
    handleUiEvent: (DecoyVaultUiEvent) -> Unit,
    onDismissRequest: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(uiState.message) {
        val message = uiState.message ?: return@LaunchedEffect
        val text = when (message) {
            DecoyVaultMessage.Saved -> R.string.decoy_vault_saved
            DecoyVaultMessage.Removed -> R.string.decoy_vault_removed
            DecoyVaultMessage.PhotoAdded -> R.string.decoy_vault_photo_added
            DecoyVaultMessage.PhotoRemoved -> R.string.decoy_vault_photo_removed
        }
        Toast.makeText(context, text, Toast.LENGTH_SHORT).show()

        if (message == DecoyVaultMessage.Saved || message == DecoyVaultMessage.Removed) {
            scope.launch {
                sheetState.hide()
            }.invokeOnCompletion {
                onDismissRequest()
            }
        }
        handleUiEvent(DecoyVaultUiEvent.MessageShown)
    }

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Dimens.spacingLarge)
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (uiState.step != DecoyVaultStep.Overview) {
                TextButton(onClick = { handleUiEvent(DecoyVaultUiEvent.Back) }) {
                    Text(text = stringResource(R.string.common_back))
                }
            }

            Text(
                text = stringResource(R.string.settings_security_decoy_vault_title),
                style = MaterialTheme.typography.headlineSmall,
            )

            if (uiState.initialLoading) {
                Text(
                    text = stringResource(R.string.common_loading),
                    style = MaterialTheme.typography.bodyMedium,
                )
            } else {
                AnimatedContent(
                    targetState = uiState.step,
                    transitionSpec = {
                        (slideInHorizontally { it } + fadeIn()) togetherWith
                                (slideOutHorizontally { -it } + fadeOut())
                    },
                ) { step ->
                    when (step) {
                        DecoyVaultStep.Overview -> OverviewSection(
                            uiState = uiState,
                            handleUiEvent = handleUiEvent,
                        )

                        DecoyVaultStep.Set -> SetCredentialSection(
                            uiState = uiState,
                            handleUiEvent = handleUiEvent,
                        )

                        DecoyVaultStep.Remove -> RemoveCredentialSection(
                            uiState = uiState,
                            handleUiEvent = handleUiEvent,
                        )

                        DecoyVaultStep.AddPhotos -> AddPhotosSection(
                            uiState = uiState,
                            handleUiEvent = handleUiEvent,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OverviewSection(
    uiState: DecoyVaultUiState,
    handleUiEvent: (DecoyVaultUiEvent) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(
            text = stringResource(R.string.decoy_vault_description),
            style = MaterialTheme.typography.bodyMedium,
        )

        StatusCard(configured = uiState.configured)

        Text(
            text = stringResource(R.string.decoy_vault_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (uiState.configured) {
            DecoyPhotosSection(
                uiState = uiState,
                handleUiEvent = handleUiEvent,
            )
        }

        Button(
            onClick = { handleUiEvent(DecoyVaultUiEvent.StartSet) },
            enabled = !uiState.loading,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = stringResource(
                    if (uiState.configured) {
                        R.string.decoy_vault_change
                    } else {
                        R.string.decoy_vault_set
                    }
                )
            )
        }

        if (uiState.configured) {
            OutlinedButton(
                onClick = { handleUiEvent(DecoyVaultUiEvent.StartRemove) },
                enabled = !uiState.loading,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(text = stringResource(R.string.decoy_vault_remove))
            }
        }
    }
}

@Composable
private fun DecoyPhotosSection(
    uiState: DecoyVaultUiState,
    handleUiEvent: (DecoyVaultUiEvent) -> Unit,
) {
    Text(
        text = stringResource(R.string.decoy_vault_photos_title),
        style = MaterialTheme.typography.titleMedium,
    )
    Text(
        text = stringResource(R.string.decoy_vault_photos_count, uiState.decoyPhotos.size),
        style = MaterialTheme.typography.bodyMedium,
    )

    if (uiState.decoyPhotos.isEmpty()) {
        Text(
            text = stringResource(R.string.decoy_vault_photos_empty),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            uiState.decoyPhotos.forEach { photo ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = photo.fileName,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = { handleUiEvent(DecoyVaultUiEvent.RemovePhoto(photo.uuid)) },
                        enabled = !uiState.loading,
                    ) {
                        Text(text = stringResource(R.string.decoy_vault_photos_remove))
                    }
                }
            }
        }
    }

    OutlinedButton(
        onClick = { handleUiEvent(DecoyVaultUiEvent.StartAddPhotos) },
        enabled = uiState.canAddPhoto,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(text = stringResource(R.string.decoy_vault_photos_add))
    }
}

@Composable
private fun SetCredentialSection(
    uiState: DecoyVaultUiState,
    handleUiEvent: (DecoyVaultUiEvent) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PasswordField(
            value = uiState.currentPassword,
            onValueChange = { handleUiEvent(DecoyVaultUiEvent.CurrentPasswordChanged(it)) },
            label = stringResource(R.string.decoy_vault_current_password),
            error = uiState.currentPasswordError?.let { errorText(it) },
            imeAction = ImeAction.Next,
        )

        PasswordField(
            value = uiState.newCredential,
            onValueChange = { handleUiEvent(DecoyVaultUiEvent.NewCredentialChanged(it)) },
            label = stringResource(R.string.decoy_vault_new_credential),
            error = uiState.newCredentialError?.let { errorText(it) },
            imeAction = ImeAction.Next,
        )

        PasswordField(
            value = uiState.confirmCredential,
            onValueChange = { handleUiEvent(DecoyVaultUiEvent.ConfirmCredentialChanged(it)) },
            label = stringResource(R.string.decoy_vault_confirm_credential),
            error = uiState.confirmCredentialError?.let { errorText(it) },
            imeAction = ImeAction.Done,
            onDone = {
                if (uiState.canSubmitCredential) {
                    handleUiEvent(DecoyVaultUiEvent.SaveCredential)
                }
            },
        )

        uiState.generalError?.let {
            Text(
                text = errorText(it),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
            )
        }

        Button(
            onClick = { handleUiEvent(DecoyVaultUiEvent.SaveCredential) },
            enabled = uiState.canSubmitCredential,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(text = stringResource(R.string.decoy_vault_save))
        }
    }
}

@Composable
private fun RemoveCredentialSection(
    uiState: DecoyVaultUiState,
    handleUiEvent: (DecoyVaultUiEvent) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = stringResource(R.string.decoy_vault_remove_description),
            style = MaterialTheme.typography.bodyMedium,
        )

        PasswordField(
            value = uiState.currentPassword,
            onValueChange = { handleUiEvent(DecoyVaultUiEvent.CurrentPasswordChanged(it)) },
            label = stringResource(R.string.decoy_vault_current_password),
            error = uiState.currentPasswordError?.let { errorText(it) },
            imeAction = ImeAction.Done,
            onDone = {
                if (uiState.canSubmitRemove) {
                    handleUiEvent(DecoyVaultUiEvent.RemoveCredential)
                }
            },
        )

        uiState.generalError?.let {
            Text(
                text = errorText(it),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
            )
        }

        Button(
            onClick = { handleUiEvent(DecoyVaultUiEvent.RemoveCredential) },
            enabled = uiState.canSubmitRemove,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(text = stringResource(R.string.decoy_vault_remove))
        }
    }
}

@Composable
private fun AddPhotosSection(
    uiState: DecoyVaultUiState,
    handleUiEvent: (DecoyVaultUiEvent) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = stringResource(R.string.decoy_vault_photos_picker_title),
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            text = stringResource(R.string.decoy_vault_photos_count, uiState.decoyPhotos.size),
            style = MaterialTheme.typography.bodyMedium,
        )

        if (uiState.availablePhotos.isEmpty()) {
            Text(
                text = stringResource(R.string.decoy_vault_photos_picker_empty),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            uiState.availablePhotos.forEach { photo ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = photo.fileName,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedButton(
                        onClick = { handleUiEvent(DecoyVaultUiEvent.AddPhoto(photo.uuid)) },
                        enabled = uiState.canAddPhoto,
                    ) {
                        Text(text = stringResource(R.string.decoy_vault_photos_add))
                    }
                }
            }
        }

        Button(
            onClick = { handleUiEvent(DecoyVaultUiEvent.Back) },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(text = stringResource(R.string.decoy_vault_photos_done))
        }
    }
}

@Composable
private fun StatusCard(configured: Boolean) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(12.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_lock),
                contentDescription = null,
                tint = if (configured) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
            Text(
                text = stringResource(
                    if (configured) {
                        R.string.decoy_vault_status_on
                    } else {
                        R.string.decoy_vault_status_off
                    }
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun errorText(error: DecoyVaultError): String = when (error) {
    DecoyVaultError.WrongPassword -> stringResource(R.string.poison_pin_error_wrong_password)
    DecoyVaultError.InvalidFormat -> stringResource(R.string.poison_pin_error_format)
    DecoyVaultError.MatchesPassword -> stringResource(R.string.poison_pin_error_matches_password)
    DecoyVaultError.Collision -> stringResource(R.string.poison_pin_error_collision)
    DecoyVaultError.Mismatch -> stringResource(R.string.poison_pin_error_mismatch)
    DecoyVaultError.Unknown -> stringResource(R.string.common_error)
}
