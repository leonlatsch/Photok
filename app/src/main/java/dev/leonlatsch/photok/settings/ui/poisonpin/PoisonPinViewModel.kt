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

package dev.leonlatsch.photok.settings.ui.poisonpin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.leonlatsch.photok.encryption.domain.CredentialCollisionException
import dev.leonlatsch.photok.encryption.domain.CredentialPolicy
import dev.leonlatsch.photok.encryption.domain.DecoyPhotoLimitException
import dev.leonlatsch.photok.encryption.domain.InvalidCredentialException
import dev.leonlatsch.photok.encryption.domain.InvalidPrimaryPasswordException
import dev.leonlatsch.photok.encryption.domain.PoisonDecoyPhotoManager
import dev.leonlatsch.photok.encryption.domain.PoisonPinService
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

enum class PoisonPinStep {
    Overview,
    Set,
    Remove,
    AddPhotos,
}

enum class PoisonPinMessage {
    Saved,
    Removed,
    DecoyPhotoAdded,
    DecoyPhotoRemoved,
    LimitReached,
}

enum class PoisonPinError {
    WrongPassword,
    InvalidFormat,
    MatchesPassword,
    Collision,
    Mismatch,
    Unknown,
}

data class PoisonDecoyPhotoItem(
    val uuid: String,
    val fileName: String,
)

data class PoisonPinUiState(
    val configured: Boolean = false,
    val legacyConfigured: Boolean = false,
    val step: PoisonPinStep = PoisonPinStep.Overview,
    val currentPassword: String = "",
    val newCredential: String = "",
    val confirmCredential: String = "",
    val currentPasswordError: PoisonPinError? = null,
    val newCredentialError: PoisonPinError? = null,
    val confirmCredentialError: PoisonPinError? = null,
    val generalError: PoisonPinError? = null,
    val loading: Boolean = false,
    val initialLoading: Boolean = true,
    val message: PoisonPinMessage? = null,
    val decoyPhotos: List<PoisonDecoyPhotoItem> = emptyList(),
    val availablePhotos: List<PoisonDecoyPhotoItem> = emptyList(),
) {
    val canSubmitCredential: Boolean
        get() = !loading && currentPassword.isNotEmpty() && newCredential.isNotEmpty() && confirmCredential.isNotEmpty()

    val canSubmitRemove: Boolean
        get() = !loading && currentPassword.isNotEmpty()

    val isConfiguredAny: Boolean
        get() = configured || legacyConfigured

    val canAddDecoyPhoto: Boolean
        get() = !loading && configured && decoyPhotos.size < PoisonDecoyPhotoManager.MAX_DECOY_PHOTOS
}

sealed interface PoisonPinUiEvent {
    data class CurrentPasswordChanged(val value: String) : PoisonPinUiEvent
    data class NewCredentialChanged(val value: String) : PoisonPinUiEvent
    data class ConfirmCredentialChanged(val value: String) : PoisonPinUiEvent
    data object StartSet : PoisonPinUiEvent
    data object StartRemove : PoisonPinUiEvent
    data object StartAddPhotos : PoisonPinUiEvent
    data object Back : PoisonPinUiEvent
    data object SaveCredential : PoisonPinUiEvent
    data object RemoveCredential : PoisonPinUiEvent
    data class AddDecoyPhoto(val photoUuid: String) : PoisonPinUiEvent
    data class RemoveDecoyPhoto(val photoUuid: String) : PoisonPinUiEvent
    data object MessageShown : PoisonPinUiEvent
}

@HiltViewModel
class PoisonPinViewModel @Inject constructor(
    private val poisonPinService: PoisonPinService,
    private val scopeVaultManager: ScopeVaultManager,
    private val decoyPhotoManager: PoisonDecoyPhotoManager,
    private val vaultService: VaultService,
    private val photoRepository: PhotoRepository,
    private val config: Config,
) : ViewModel() {

    private val _uiState = MutableStateFlow(PoisonPinUiState())
    val uiState = _uiState.asStateFlow()

    init {
        viewModelScope.launch { refreshStatus() }
    }

    fun handleUiEvent(event: PoisonPinUiEvent) {
        when (event) {
            is PoisonPinUiEvent.CurrentPasswordChanged -> _uiState.update {
                it.copy(
                    currentPassword = event.value,
                    currentPasswordError = null,
                    generalError = null,
                )
            }

            is PoisonPinUiEvent.NewCredentialChanged -> _uiState.update {
                it.copy(
                    newCredential = event.value,
                    newCredentialError = null,
                    confirmCredentialError = null,
                    generalError = null,
                )
            }

            is PoisonPinUiEvent.ConfirmCredentialChanged -> _uiState.update {
                it.copy(
                    confirmCredential = event.value,
                    confirmCredentialError = null,
                    generalError = null,
                )
            }

            PoisonPinUiEvent.StartSet -> _uiState.update {
                it.copy(
                    step = PoisonPinStep.Set,
                    currentPassword = "",
                    newCredential = "",
                    confirmCredential = "",
                    currentPasswordError = null,
                    newCredentialError = null,
                    confirmCredentialError = null,
                    generalError = null,
                )
            }

            PoisonPinUiEvent.StartRemove -> _uiState.update {
                it.copy(
                    step = PoisonPinStep.Remove,
                    currentPassword = "",
                    currentPasswordError = null,
                    generalError = null,
                )
            }

            PoisonPinUiEvent.StartAddPhotos -> loadAvailablePhotos()

            PoisonPinUiEvent.Back -> _uiState.update {
                it.copy(
                    step = PoisonPinStep.Overview,
                    currentPassword = "",
                    newCredential = "",
                    confirmCredential = "",
                    currentPasswordError = null,
                    newCredentialError = null,
                    confirmCredentialError = null,
                    generalError = null,
                )
            }

            PoisonPinUiEvent.SaveCredential -> saveCredential()
            PoisonPinUiEvent.RemoveCredential -> removeCredential()
            is PoisonPinUiEvent.AddDecoyPhoto -> addDecoyPhoto(event.photoUuid)
            is PoisonPinUiEvent.RemoveDecoyPhoto -> removeDecoyPhoto(event.photoUuid)
            PoisonPinUiEvent.MessageShown -> _uiState.update { it.copy(message = null) }
        }
    }

    private suspend fun refreshStatus() {
        val configured = runCatching { scopeVaultManager.isConfigured(VaultScope.POISON) }.getOrDefault(false)
        val legacy = poisonPinService.isConfigured
        val decoyPhotos = if (configured) {
            decoyPhotoManager.listDecoyPhotos().map { it.toItem() }
        } else {
            emptyList()
        }

        _uiState.update {
            it.copy(
                configured = configured,
                legacyConfigured = legacy,
                initialLoading = false,
                decoyPhotos = decoyPhotos,
            )
        }
    }

    private fun saveCredential() {
        val state = _uiState.value

        if (!CredentialPolicy.isValid(state.newCredential)) {
            _uiState.update { it.copy(newCredentialError = PoisonPinError.InvalidFormat) }
            return
        }

        if (state.newCredential != state.confirmCredential) {
            _uiState.update { it.copy(confirmCredentialError = PoisonPinError.Mismatch) }
            return
        }

        if (state.currentPassword.isEmpty()) {
            _uiState.update { it.copy(currentPasswordError = PoisonPinError.WrongPassword) }
            return
        }

        if (state.newCredential == state.currentPassword) {
            _uiState.update { it.copy(newCredentialError = PoisonPinError.MatchesPassword) }
            return
        }

        _uiState.update { it.copy(loading = true, generalError = null) }

        viewModelScope.launch {
            scopeVaultManager.setCredential(VaultScope.POISON, state.newCredential, state.currentPassword)
                .onSuccess {
                    val configured = runCatching { scopeVaultManager.isConfigured(VaultScope.POISON) }.getOrDefault(true)
                    val decoyPhotos = decoyPhotoManager.listDecoyPhotos().map { it.toItem() }
                    _uiState.update {
                        PoisonPinUiState(
                            configured = configured,
                            legacyConfigured = false,
                            initialLoading = false,
                            message = PoisonPinMessage.Saved,
                            decoyPhotos = decoyPhotos,
                        )
                    }
                }
                .onFailure { error ->
                    Timber.e(error, "Could not save emergency credential")
                    _uiState.update {
                        when (error) {
                            is InvalidPrimaryPasswordException -> it.copy(
                                loading = false,
                                currentPasswordError = PoisonPinError.WrongPassword,
                            )

                            is InvalidCredentialException -> it.copy(
                                loading = false,
                                newCredentialError = PoisonPinError.InvalidFormat,
                            )

                            is CredentialCollisionException -> it.copy(
                                loading = false,
                                newCredentialError = PoisonPinError.Collision,
                            )

                            else -> it.copy(
                                loading = false,
                                generalError = PoisonPinError.Unknown,
                            )
                        }
                    }
                }
        }
    }

    private fun removeCredential() {
        val state = _uiState.value
        if (state.currentPassword.isEmpty()) {
            _uiState.update { it.copy(currentPasswordError = PoisonPinError.WrongPassword) }
            return
        }

        _uiState.update { it.copy(loading = true, generalError = null) }

        viewModelScope.launch {
            verifyCurrentPassword(state.currentPassword)
                .onFailure {
                    _uiState.update {
                        it.copy(
                            loading = false,
                            currentPasswordError = PoisonPinError.WrongPassword,
                        )
                    }
                }
                .onSuccess {
                    runCatching { scopeVaultManager.clearCredential(VaultScope.POISON) }
                        .onSuccess {
                            _uiState.update {
                                PoisonPinUiState(
                                    configured = false,
                                    legacyConfigured = false,
                                    initialLoading = false,
                                    message = PoisonPinMessage.Removed,
                                )
                            }
                        }
                        .onFailure { error ->
                            Timber.e(error, "Could not remove emergency credential")
                            _uiState.update {
                                it.copy(
                                    loading = false,
                                    generalError = PoisonPinError.Unknown,
                                )
                            }
                        }
                }
        }
    }

    private fun loadAvailablePhotos() {
        viewModelScope.launch {
            val state = _uiState.value
            if (!state.configured) return@launch

            _uiState.update { it.copy(loading = true) }
            val photos = runCatching { photoRepository.findAllPhotosByImportDateDesc() }
                .getOrDefault(emptyList())
                .map { it.toItem() }
            _uiState.update {
                it.copy(
                    step = PoisonPinStep.AddPhotos,
                    availablePhotos = photos,
                    loading = false,
                )
            }
        }
    }

    private fun addDecoyPhoto(photoUuid: String) {
        val state = _uiState.value
        if (!state.configured) return
        if (state.decoyPhotos.size >= PoisonDecoyPhotoManager.MAX_DECOY_PHOTOS) {
            _uiState.update { it.copy(message = PoisonPinMessage.LimitReached) }
            return
        }

        _uiState.update { it.copy(loading = true) }

        viewModelScope.launch {
            val source = runCatching { photoRepository.get(photoUuid) }.getOrNull()
            if (source == null) {
                _uiState.update { it.copy(loading = false, generalError = PoisonPinError.Unknown) }
                return@launch
            }

            decoyPhotoManager.addDecoyPhoto(source)
                .onSuccess {
                    val decoys = decoyPhotoManager.listDecoyPhotos().map { it.toItem() }
                    _uiState.update {
                        it.copy(
                            loading = false,
                            decoyPhotos = decoys,
                            message = PoisonPinMessage.DecoyPhotoAdded,
                        )
                    }
                }
                .onFailure { error ->
                    Timber.e(error, "Could not add decoy photo")
                    _uiState.update {
                        if (error is DecoyPhotoLimitException) {
                            it.copy(loading = false, message = PoisonPinMessage.LimitReached)
                        } else {
                            it.copy(loading = false, generalError = PoisonPinError.Unknown)
                        }
                    }
                }
        }
    }

    private fun removeDecoyPhoto(photoUuid: String) {
        _uiState.update { it.copy(loading = true) }

        viewModelScope.launch {
            val photo = decoyPhotoManager.listDecoyPhotos().firstOrNull { it.uuid == photoUuid }
            if (photo == null) {
                _uiState.update { it.copy(loading = false) }
                return@launch
            }

            decoyPhotoManager.removeDecoyPhoto(photo)
                .onSuccess {
                    val decoys = decoyPhotoManager.listDecoyPhotos().map { it.toItem() }
                    _uiState.update {
                        it.copy(
                            loading = false,
                            decoyPhotos = decoys,
                            message = PoisonPinMessage.DecoyPhotoRemoved,
                        )
                    }
                }
                .onFailure { error ->
                    Timber.e(error, "Could not remove decoy photo")
                    _uiState.update { it.copy(loading = false, generalError = PoisonPinError.Unknown) }
                }
        }
    }

    /**
     * Confirms the main password without changing the recorded unlock method, so confirming
     * here cannot affect flows such as changing a password after a recovery phrase unlock.
     */
    private suspend fun verifyCurrentPassword(password: String): Result<VaultSession> {
        val lastUsedUnlockMethod = config.lastUsedUnlockMethod
        return vaultService.unlock(UnlockRequest.Password(password), VaultScope.PRIMARY)
            .onSuccess { config.lastUsedUnlockMethod = lastUsedUnlockMethod }
    }

    private fun Photo.toItem() = PoisonDecoyPhotoItem(uuid = uuid, fileName = fileName)
}
