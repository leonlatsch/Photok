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
import dev.leonlatsch.photok.encryption.domain.PoisonPinService
import dev.leonlatsch.photok.encryption.domain.VaultService
import dev.leonlatsch.photok.encryption.domain.models.UnlockRequest
import dev.leonlatsch.photok.encryption.domain.models.VaultSession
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
}

enum class PoisonPinMessage {
    Saved,
    Removed,
}

enum class PoisonPinError {
    WrongPassword,
    InvalidFormat,
    MatchesPassword,
    Mismatch,
    Unknown,
}

data class PoisonPinUiState(
    val configured: Boolean = false,
    val step: PoisonPinStep = PoisonPinStep.Overview,
    val currentPassword: String = "",
    val newPin: String = "",
    val confirmPin: String = "",
    val currentPasswordError: PoisonPinError? = null,
    val newPinError: PoisonPinError? = null,
    val confirmPinError: PoisonPinError? = null,
    val generalError: PoisonPinError? = null,
    val loading: Boolean = false,
    val message: PoisonPinMessage? = null,
) {
    val canSubmitPin: Boolean
        get() = !loading && currentPassword.isNotEmpty() && newPin.isNotEmpty() && confirmPin.isNotEmpty()

    val canSubmitRemove: Boolean
        get() = !loading && currentPassword.isNotEmpty()
}

sealed interface PoisonPinUiEvent {
    data class CurrentPasswordChanged(val value: String) : PoisonPinUiEvent
    data class NewPinChanged(val value: String) : PoisonPinUiEvent
    data class ConfirmPinChanged(val value: String) : PoisonPinUiEvent
    data object StartSet : PoisonPinUiEvent
    data object StartRemove : PoisonPinUiEvent
    data object Back : PoisonPinUiEvent
    data object SavePin : PoisonPinUiEvent
    data object RemovePin : PoisonPinUiEvent
    data object MessageShown : PoisonPinUiEvent
}

@HiltViewModel
class PoisonPinViewModel @Inject constructor(
    private val poisonPinService: PoisonPinService,
    private val vaultService: VaultService,
    private val config: Config,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        PoisonPinUiState(configured = poisonPinService.isConfigured)
    )
    val uiState = _uiState.asStateFlow()

    fun handleUiEvent(event: PoisonPinUiEvent) {
        when (event) {
            is PoisonPinUiEvent.CurrentPasswordChanged -> _uiState.update {
                it.copy(
                    currentPassword = event.value,
                    currentPasswordError = null,
                    generalError = null,
                )
            }

            is PoisonPinUiEvent.NewPinChanged -> _uiState.update {
                it.copy(
                    newPin = event.value.digits().take(PoisonPinService.MAX_PIN_LENGTH),
                    newPinError = null,
                    confirmPinError = null,
                    generalError = null,
                )
            }

            is PoisonPinUiEvent.ConfirmPinChanged -> _uiState.update {
                it.copy(
                    confirmPin = event.value.digits().take(PoisonPinService.MAX_PIN_LENGTH),
                    confirmPinError = null,
                    generalError = null,
                )
            }

            PoisonPinUiEvent.StartSet -> _uiState.update {
                PoisonPinUiState(configured = it.configured, step = PoisonPinStep.Set)
            }

            PoisonPinUiEvent.StartRemove -> _uiState.update {
                PoisonPinUiState(configured = it.configured, step = PoisonPinStep.Remove)
            }

            PoisonPinUiEvent.Back -> _uiState.update {
                PoisonPinUiState(configured = it.configured)
            }

            PoisonPinUiEvent.SavePin -> savePin()
            PoisonPinUiEvent.RemovePin -> removePin()
            PoisonPinUiEvent.MessageShown -> _uiState.update { it.copy(message = null) }
        }
    }

    private fun String.digits(): String = filter { it in '0'..'9' }

    private fun savePin() {
        val state = _uiState.value

        if (!poisonPinService.isValidPin(state.newPin)) {
            _uiState.update { it.copy(newPinError = PoisonPinError.InvalidFormat) }
            return
        }

        if (state.newPin != state.confirmPin) {
            _uiState.update { it.copy(confirmPinError = PoisonPinError.Mismatch) }
            return
        }

        if (state.newPin == state.currentPassword) {
            _uiState.update { it.copy(newPinError = PoisonPinError.MatchesPassword) }
            return
        }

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
                    runCatching { poisonPinService.setPin(state.newPin) }
                        .onSuccess {
                            _uiState.update {
                                PoisonPinUiState(
                                    configured = true,
                                    message = PoisonPinMessage.Saved,
                                )
                            }
                        }
                        .onFailure { error ->
                            Timber.e(error, "Could not save emergency PIN")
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

    private fun removePin() {
        val state = _uiState.value

        if (state.currentPassword.isEmpty()) {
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
                    runCatching { poisonPinService.clearPin() }
                        .onSuccess {
                            _uiState.update {
                                PoisonPinUiState(
                                    configured = false,
                                    message = PoisonPinMessage.Removed,
                                )
                            }
                        }
                        .onFailure { error ->
                            Timber.e(error, "Could not remove emergency PIN")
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

    /**
     * Confirms the main password without changing the recorded unlock method, so confirming
     * here cannot affect flows such as changing a password after a recovery phrase unlock.
     */
    private suspend fun verifyCurrentPassword(password: String): Result<VaultSession> {
        val lastUsedUnlockMethod = config.lastUsedUnlockMethod
        return vaultService.unlock(UnlockRequest.Password(password))
            .onSuccess { config.lastUsedUnlockMethod = lastUsedUnlockMethod }
    }
}
