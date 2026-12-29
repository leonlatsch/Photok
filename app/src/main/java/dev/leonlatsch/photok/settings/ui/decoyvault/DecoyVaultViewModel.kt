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

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.leonlatsch.photok.encryption.domain.CredentialCollisionException
import dev.leonlatsch.photok.encryption.domain.CredentialPolicy
import dev.leonlatsch.photok.encryption.domain.DecoyVaultContentManager
import dev.leonlatsch.photok.encryption.domain.InvalidCredentialException
import dev.leonlatsch.photok.encryption.domain.InvalidPrimaryPasswordException
import dev.leonlatsch.photok.encryption.domain.ScopeVaultManager
import dev.leonlatsch.photok.encryption.domain.VaultService
import dev.leonlatsch.photok.encryption.domain.models.UnlockRequest
import dev.leonlatsch.photok.encryption.domain.models.VaultScope
import dev.leonlatsch.photok.encryption.domain.models.VaultSession
import dev.leonlatsch.photok.model.database.entity.Photo
import dev.leonlatsch.photok.model.repositories.PhotoRepository
import dev.leonlatsch.photok.settings.data.Config
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

enum class DecoyVaultStep {
    Overview,
    Set,
    Remove,
    AddPhotos,
}

enum class DecoyVaultMessage {
    Saved,
    Removed,
    PhotoAdded,
    PhotoRemoved,
}

enum class DecoyVaultError {
    WrongPassword,
    InvalidFormat,
    MatchesPassword,
    Collision,
    Mismatch,
    Unknown,
}

data class DecoyVaultPhotoItem(
    val uuid: String,
    val fileName: String,
)

data class DecoyVaultUiState(
    val configured: Boolean = false,
    val step: DecoyVaultStep = DecoyVaultStep.Overview,
    val currentPassword: String = "",
    val newCredential: String = "",
    val confirmCredential: String = "",
    val currentPasswordError: DecoyVaultError? = null,
    val newCredentialError: DecoyVaultError? = null,
    val confirmCredentialError: DecoyVaultError? = null,
    val generalError: DecoyVaultError? = null,
    val loading: Boolean = false,
    val initialLoading: Boolean = true,
    val message: DecoyVaultMessage? = null,
    val decoyPhotos: List<DecoyVaultPhotoItem> = emptyList(),
    val availablePhotos: List<DecoyVaultPhotoItem> = emptyList(),
) {
    val canSubmitCredential: Boolean
        get() = !loading && currentPassword.isNotEmpty() && newCredential.isNotEmpty() && confirmCredential.isNotEmpty()

    val canSubmitRemove: Boolean
        get() = !loading && currentPassword.isNotEmpty()

    val canAddPhoto: Boolean
        get() = !loading && configured
}

sealed interface DecoyVaultUiEvent {
    data class CurrentPasswordChanged(val value: String) : DecoyVaultUiEvent
    data class NewCredentialChanged(val value: String) : DecoyVaultUiEvent
    data class ConfirmCredentialChanged(val value: String) : DecoyVaultUiEvent
    data object StartSet : DecoyVaultUiEvent
    data object StartRemove : DecoyVaultUiEvent
    data object StartAddPhotos : DecoyVaultUiEvent
    data object Back : DecoyVaultUiEvent
    data object SaveCredential : DecoyVaultUiEvent
    data object RemoveCredential : DecoyVaultUiEvent
    data class AddPhoto(val photoUuid: String) : DecoyVaultUiEvent
    data class RemovePhoto(val photoUuid: String) : DecoyVaultUiEvent
    data object MessageShown : DecoyVaultUiEvent
}

@HiltViewModel
class DecoyVaultViewModel @Inject constructor(
    private val scopeVaultManager: ScopeVaultManager,
    private val decoyVaultContentManager: DecoyVaultContentManager,
    private val vaultService: VaultService,
    private val photoRepository: PhotoRepository,
    private val config: Config,
) : ViewModel() {

    private val _uiState = MutableStateFlow(DecoyVaultUiState())
    val uiState = _uiState.asStateFlow()

    init {
        viewModelScope.launch { refreshStatus() }
    }

    fun handleUiEvent(event: DecoyVaultUiEvent) {
        when (event) {
            is DecoyVaultUiEvent.CurrentPasswordChanged -> _uiState.update {
                it.copy(currentPassword = event.value, currentPasswordError = null, generalError = null)
            }

            is DecoyVaultUiEvent.NewCredentialChanged -> _uiState.update {
                it.copy(
                    newCredential = event.value,
                    newCredentialError = null,
                    confirmCredentialError = null,
                    generalError = null,
                )
            }

            is DecoyVaultUiEvent.ConfirmCredentialChanged -> _uiState.update {
                it.copy(
                    confirmCredential = event.value,
                    confirmCredentialError = null,
                    generalError = null,
                )
            }

            DecoyVaultUiEvent.StartSet -> _uiState.update {
                it.copy(
                    step = DecoyVaultStep.Set,
                    currentPassword = "",
                    newCredential = "",
                    confirmCredential = "",
                    currentPasswordError = null,
                    newCredentialError = null,
                    confirmCredentialError = null,
                    generalError = null,
                )
            }

            DecoyVaultUiEvent.StartRemove -> _uiState.update {
                it.copy(
                    step = DecoyVaultStep.Remove,
                    currentPassword = "",
                    currentPasswordError = null,
                    generalError = null,
                )
            }

            DecoyVaultUiEvent.StartAddPhotos -> loadAvailablePhotos()

            DecoyVaultUiEvent.Back -> _uiState.update {
                it.copy(
                    step = DecoyVaultStep.Overview,
                    currentPassword = "",
                    newCredential = "",
                    confirmCredential = "",
                    currentPasswordError = null,
                    newCredentialError = null,
                    confirmCredentialError = null,
                    generalError = null,
                )
            }

            DecoyVaultUiEvent.SaveCredential -> saveCredential()
            DecoyVaultUiEvent.RemoveCredential -> removeCredential()
            is DecoyVaultUiEvent.AddPhoto -> addPhoto(event.photoUuid)
            is DecoyVaultUiEvent.RemovePhoto -> removePhoto(event.photoUuid)
            DecoyVaultUiEvent.MessageShown -> _uiState.update { it.copy(message = null) }
        }
    }

    private suspend fun refreshStatus() {
        val configured = runCatching { scopeVaultManager.isConfigured(VaultScope.DECOY) }.getOrDefault(false)
        val photos = if (configured) {
            decoyVaultContentManager.listPhotos().map { it.toItem() }
        } else {
            emptyList()
        }

        _uiState.update {
            it.copy(
                configured = configured,
                initialLoading = false,
                decoyPhotos = photos,
            )
        }
    }

    private fun saveCredential() {
        val state = _uiState.value

        if (!CredentialPolicy.isValid(state.newCredential)) {
            _uiState.update { it.copy(newCredentialError = DecoyVaultError.InvalidFormat) }
            return
        }
        if (state.newCredential != state.confirmCredential) {
            _uiState.update { it.copy(confirmCredentialError = DecoyVaultError.Mismatch) }
            return
        }
        if (state.currentPassword.isEmpty()) {
            _uiState.update { it.copy(currentPasswordError = DecoyVaultError.WrongPassword) }
            return
        }
        if (state.newCredential == state.currentPassword) {
            _uiState.update { it.copy(newCredentialError = DecoyVaultError.MatchesPassword) }
            return
        }

        _uiState.update { it.copy(loading = true, generalError = null) }

        viewModelScope.launch {
            scopeVaultManager.setCredential(VaultScope.DECOY, state.newCredential, state.currentPassword)
                .onSuccess {
                    val configured = runCatching { scopeVaultManager.isConfigured(VaultScope.DECOY) }.getOrDefault(true)
                    val photos = decoyVaultContentManager.listPhotos().map { it.toItem() }
                    _uiState.update {
                        DecoyVaultUiState(
                            configured = configured,
                            initialLoading = false,
                            message = DecoyVaultMessage.Saved,
                            decoyPhotos = photos,
                        )
                    }
                }
                .onFailure { error ->
                    Timber.e(error, "Could not save decoy vault credential")
                    _uiState.update {
                        when (error) {
                            is InvalidPrimaryPasswordException -> it.copy(
                                loading = false,
                                currentPasswordError = DecoyVaultError.WrongPassword,
                            )

                            is InvalidCredentialException -> it.copy(
                                loading = false,
                                newCredentialError = DecoyVaultError.InvalidFormat,
                            )

                            is CredentialCollisionException -> it.copy(
                                loading = false,
                                newCredentialError = DecoyVaultError.Collision,
                            )

                            else -> it.copy(loading = false, generalError = DecoyVaultError.Unknown)
                        }
                    }
                }
        }
    }

    private fun removeCredential() {
        val state = _uiState.value
        if (state.currentPassword.isEmpty()) {
            _uiState.update { it.copy(currentPasswordError = DecoyVaultError.WrongPassword) }
            return
        }

        _uiState.update { it.copy(loading = true, generalError = null) }

        viewModelScope.launch {
            verifyCurrentPassword(state.currentPassword)
                .onFailure {
                    _uiState.update {
                        it.copy(loading = false, currentPasswordError = DecoyVaultError.WrongPassword)
                    }
                }
                .onSuccess {
                    runCatching { scopeVaultManager.clearCredential(VaultScope.DECOY) }
                        .onSuccess {
                            _uiState.update {
                                DecoyVaultUiState(
                                    configured = false,
                                    initialLoading = false,
                                    message = DecoyVaultMessage.Removed,
                                )
                            }
                        }
                        .onFailure { error ->
                            Timber.e(error, "Could not remove decoy vault")
                            _uiState.update { it.copy(loading = false, generalError = DecoyVaultError.Unknown) }
                        }
                }
        }
    }

    private fun loadAvailablePhotos() {
        viewModelScope.launch {
            if (!_uiState.value.configured) return@launch
            _uiState.update { it.copy(loading = true) }
            val photos = runCatching { photoRepository.findAllPhotosByImportDateDesc() }
                .getOrDefault(emptyList())
                .map { it.toItem() }
            _uiState.update {
                it.copy(
                    step = DecoyVaultStep.AddPhotos,
                    availablePhotos = photos,
                    loading = false,
                )
            }
        }
    }

    private fun addPhoto(photoUuid: String) {
        if (!_uiState.value.configured) return
        _uiState.update { it.copy(loading = true) }

        viewModelScope.launch {
            val source = runCatching { photoRepository.get(photoUuid) }.getOrNull()
            if (source == null) {
                _uiState.update { it.copy(loading = false, generalError = DecoyVaultError.Unknown) }
                return@launch
            }

            decoyVaultContentManager.addPhotoFromPrimary(source)
                .onSuccess {
                    val photos = decoyVaultContentManager.listPhotos().map { p -> p.toItem() }
                    _uiState.update {
                        it.copy(
                            loading = false,
                            decoyPhotos = photos,
                            message = DecoyVaultMessage.PhotoAdded,
                        )
                    }
                }
                .onFailure { error ->
                    Timber.e(error, "Could not add photo to decoy vault")
                    _uiState.update { it.copy(loading = false, generalError = DecoyVaultError.Unknown) }
                }
        }
    }

    private fun removePhoto(photoUuid: String) {
        _uiState.update { it.copy(loading = true) }

        viewModelScope.launch {
            val photo = decoyVaultContentManager.listPhotos().firstOrNull { it.uuid == photoUuid }
            if (photo == null) {
                _uiState.update { it.copy(loading = false) }
                return@launch
            }

            decoyVaultContentManager.removePhoto(photo)
                .onSuccess {
                    val photos = decoyVaultContentManager.listPhotos().map { it.toItem() }
                    _uiState.update {
                        it.copy(
                            loading = false,
                            decoyPhotos = photos,
                            message = DecoyVaultMessage.PhotoRemoved,
                        )
                    }
                }
                .onFailure { error ->
                    Timber.e(error, "Could not remove photo from decoy vault")
                    _uiState.update { it.copy(loading = false, generalError = DecoyVaultError.Unknown) }
                }
        }
    }

    private suspend fun verifyCurrentPassword(password: String): Result<VaultSession> {
        val lastUsedUnlockMethod = config.lastUsedUnlockMethod
        return vaultService.unlock(UnlockRequest.Password(password), VaultScope.PRIMARY)
            .onSuccess { config.lastUsedUnlockMethod = lastUsedUnlockMethod }
    }

    private fun Photo.toItem() = DecoyVaultPhotoItem(uuid = uuid, fileName = fileName)
}
