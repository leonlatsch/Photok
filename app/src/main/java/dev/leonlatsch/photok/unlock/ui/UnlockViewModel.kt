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

package dev.leonlatsch.photok.unlock.ui

import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.leonlatsch.photok.encryption.domain.EraseVaultDataUseCase
import dev.leonlatsch.photok.encryption.domain.LegacyEncryption
import dev.leonlatsch.photok.encryption.domain.PoisonActivationService
import dev.leonlatsch.photok.encryption.domain.PoisonPinService
import dev.leonlatsch.photok.encryption.domain.ResetVaultUseCase
import dev.leonlatsch.photok.encryption.domain.SessionRepository
import dev.leonlatsch.photok.encryption.domain.VaultService
import dev.leonlatsch.photok.encryption.domain.crypto.Bip39WordCount
import dev.leonlatsch.photok.encryption.domain.models.CreateRequest
import dev.leonlatsch.photok.encryption.domain.models.UnlockRequest
import dev.leonlatsch.photok.encryption.domain.models.VaultProtectionType
import dev.leonlatsch.photok.encryption.domain.models.VaultScope
import dev.leonlatsch.photok.encryption.domain.models.VaultSession
import dev.leonlatsch.photok.encryption.migration.LegacyEncryptionMigrator
import dev.leonlatsch.photok.encryption.ui.BiometricAuthenticationFailedException
import dev.leonlatsch.photok.encryption.ui.UserCanceledBiometricsException
import dev.leonlatsch.photok.pro.domain.PasswordAttemptsResult
import dev.leonlatsch.photok.pro.domain.PasswordAttemptsUseCase
import dev.leonlatsch.photok.pro.intruderwarnings.domain.IntruderWarningCaptureService
import dev.leonlatsch.photok.settings.data.Config
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds

/**
 * ViewModel for unlocking the safe.
 * Handles state, password validation and initializing the encryption.
 * Just like the setup.
 *
 * Three independent outcomes are resolved from the same entered credential:
 *  - primary password -> real vault
 *  - decoy credential -> isolated decoy vault
 *  - poison credential -> silent emergency activation (real vault wiped, decoy photos promoted)
 *
 * @since 1.0.0
 * @author Leon Latsch
 */
@HiltViewModel
class UnlockViewModel @Inject constructor(
    private val config: Config,
    private val vaultService: VaultService,
    private val sessionRepository: SessionRepository,
    private val legacyEncryptionMigrator: LegacyEncryptionMigrator,
    private val legacyEncryption: LegacyEncryption,
    private val passwordAttemptsUseCase: PasswordAttemptsUseCase,
    private val intruderWarningCaptureService: IntruderWarningCaptureService,
    private val eraseVaultDataUseCase: EraseVaultDataUseCase,
    private val poisonPinService: PoisonPinService,
    private val poisonActivationService: PoisonActivationService,
    private val resetVaultUseCase: ResetVaultUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        UnlockUiState(password = "")
    )
    val uiState = _uiState.asStateFlow()

    private val navigationEventsChannel = Channel<UnlockNavigationEvent>(Channel.UNLIMITED)
    val navigationEvents = navigationEventsChannel.receiveAsFlow()

    private var lockoutJob: Job? = null

    init {
        val lockedUntil = passwordAttemptsUseCase.currentLockout()
        if (lockedUntil > System.currentTimeMillis()) {
            lockUntil(lockedUntil)
        }

        viewModelScope.launch {
            val available = vaultService.isSetup(VaultProtectionType.Biometric) ||
                    vaultService.canMigrate(VaultProtectionType.Biometric)

            _uiState.update { it.copy(biometricAvailable = available) }
        }

        viewModelScope.launch {
            val available = vaultService.isSetup(VaultProtectionType.RecoveryPhrase)

            _uiState.update { it.copy(recoveryPhraseAvailable = available) }
        }
    }

    fun handleUiEvent(event: UnlockUiEvent) {
        when (event) {
            is UnlockUiEvent.PasswordChanged -> _uiState.update {
                it.copy(password = event.password, wrongPassword = false, biometricUnlockFailed = false)
            }

            UnlockUiEvent.UnlockWithPassword -> unlockWithPassword()

            is UnlockUiEvent.UnlockWithBiometric -> unlockWithBiometric(event.activity)

            UnlockUiEvent.ForgotPassword -> {
                navigationEventsChannel.trySend(UnlockNavigationEvent.ShowRecoveryPhraseRestore)
            }
        }
    }

    /**
     * Enters the lockout state and leaves it again once [lockedUntil] has passed.
     */
    private fun lockUntil(lockedUntil: Long) {
        _uiState.update { it.copy(lockedUntil = lockedUntil, loading = false) }

        lockoutJob?.cancel()
        lockoutJob = viewModelScope.launch {
            while (System.currentTimeMillis() < lockedUntil) {
                delay(1.seconds)
            }
            dismissLockout()
        }
    }

    private fun dismissLockout() {
        passwordAttemptsUseCase.onSuccessfulUnlock()
        _uiState.update { it.copy(lockedUntil = null) }
    }

    /**
     * Resolves the entered credential against primary, poison and decoy scopes.
     */
    private fun unlockWithPassword() {
        val state = _uiState.value
        if (state.loading || state.lockedUntil != null) return
        val password = state.password
        _uiState.update { it.copy(loading = true, wrongPassword = false, biometricUnlockFailed = false) }

        viewModelScope.launch(Dispatchers.IO) {
            try {
                val primaryResult = vaultService.unlock(UnlockRequest.Password(password))
                if (primaryResult.isSuccess) {
                    val session = primaryResult.getOrThrow()
                    poisonActivationService.finalizeIfNeeded()
                    poisonActivationService.clearStaleWipingMarker()
                    handlePrimaryUnlocked(password, session)
                    return@launch
                }

                val poisonSession = unlockSecondaryIfConfigured(VaultScope.POISON, password)
                if (poisonSession != null) {
                    activatePoison(password, poisonSession)
                    return@launch
                }

                val isLegacyPoison = withContext(NonCancellable) {
                    poisonPinService.matches(password)
                }
                if (isLegacyPoison) {
                    activateLegacyPoison(password)
                    return@launch
                }

                val decoySession = unlockSecondaryIfConfigured(VaultScope.DECOY, password)
                if (decoySession != null) {
                    handleDecoyUnlocked(decoySession)
                    return@launch
                }

                handleWrongPassword()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e)
                _uiState.update { it.copy(loading = false) }
                navigationEventsChannel.trySend(UnlockNavigationEvent.ShowError)
            }
        }
    }

    private suspend fun unlockSecondaryIfConfigured(
        scope: VaultScope,
        credential: String,
    ): VaultSession? {
        if (!vaultService.isSetup(VaultProtectionType.Password, scope)) return null
        return vaultService.unlock(UnlockRequest.Password(credential), scope).getOrNull()
    }

    private suspend fun handlePrimaryUnlocked(password: String, session: VaultSession) {
        passwordAttemptsUseCase.onSuccessfulUnlock()
        sessionRepository.set(session)

        if (legacyEncryptionMigrator.migrationNeeded() || config.legacyCurrentlyMigrating) {
            val legacySession = legacyEncryption.obtainSession(password)
            legacyEncryptionMigrator.initialize(legacySession)

            _uiState.update { it.copy(loading = false) }
            navigationEventsChannel.trySend(UnlockNavigationEvent.StartLegacyMigration)
        } else {
            createMissingRecoveryPhrase(session)
            vaultService.upgradePasswordProtectionIfOutdated(password, session.vmk)

            _uiState.update { it.copy(loading = false) }
            sendUnlockedEvent()
        }
    }

    private suspend fun handleDecoyUnlocked(decoySession: VaultSession) {
        passwordAttemptsUseCase.onSuccessfulUnlock()
        sessionRepository.set(decoySession)
        _uiState.update { it.copy(loading = false, lockedUntil = null) }
        lockoutJob?.cancel()
        // Never run primary-only onboarding/migration/security flows for the decoy vault.
        navigationEventsChannel.trySend(UnlockNavigationEvent.Unlocked)
    }

    private suspend fun activatePoison(credential: String, poisonSession: VaultSession) {
        poisonActivationService.activate(credential, poisonSession)
            .onSuccess { newSession ->
                passwordAttemptsUseCase.onSuccessfulUnlock()
                sessionRepository.set(newSession)

                _uiState.update { it.copy(loading = false, lockedUntil = null) }
                lockoutJob?.cancel()
                navigationEventsChannel.trySend(UnlockNavigationEvent.Unlocked)
            }
            .onFailure { error ->
                Timber.e(error, "Failed to activate poison credential")
                _uiState.update { it.copy(loading = false) }
                navigationEventsChannel.trySend(UnlockNavigationEvent.ShowError)
            }
    }

    private suspend fun activateLegacyPoison(credential: String) {
        poisonActivationService.activateLegacy(credential)
            .onSuccess { newSession ->
                passwordAttemptsUseCase.onSuccessfulUnlock()
                sessionRepository.set(newSession)

                _uiState.update { it.copy(loading = false, lockedUntil = null) }
                lockoutJob?.cancel()
                navigationEventsChannel.trySend(UnlockNavigationEvent.Unlocked)
            }
            .onFailure { error ->
                Timber.e(error, "Failed to activate legacy poison PIN")
                _uiState.update { it.copy(loading = false) }
                navigationEventsChannel.trySend(UnlockNavigationEvent.ShowError)
            }
    }

    private suspend fun handleWrongPassword() {
        viewModelScope.launch {
            intruderWarningCaptureService.captureWrongPasswordAttempt()
                .onFailure { error ->
                    Timber.e(error, "Failed to capture intruder warning")
                }
        }

        when (val result = passwordAttemptsUseCase.onFailedAttempt()) {
            is PasswordAttemptsResult.Locked -> lockUntil(result.lockedUntil)
            PasswordAttemptsResult.None -> _uiState.update {
                it.copy(
                    loading = false,
                    wrongPassword = true,
                    failedPasswordAttempts = it.failedPasswordAttempts + 1,
                )
            }

            PasswordAttemptsResult.Erased -> {
                viewModelScope.launch {
                    eraseVaultDataUseCase()
                }
                _uiState.update {
                    it.copy(
                        loading = false,
                        wrongPassword = true,
                        failedPasswordAttempts = it.failedPasswordAttempts + 1,
                    )
                }
            }
        }
    }

    private fun unlockWithBiometric(activity: FragmentActivity) {
        // A bruteforce lockout must not be skippable by falling back to biometrics, and an
        // in-flight password/biometric attempt must not run concurrently.
        val state = _uiState.value
        if (state.lockedUntil != null || state.loading) return

        viewModelScope.launch {
            vaultService.unlock(UnlockRequest.Biometric(activity))
                .onSuccess { session ->
                    poisonActivationService.finalizeIfNeeded()
                    poisonActivationService.clearStaleWipingMarker()
                    passwordAttemptsUseCase.onSuccessfulUnlock()
                    sessionRepository.set(session)
                    createMissingRecoveryPhrase(session)
                    sendUnlockedEvent()
                }
                .onFailure {
                    if (it !is UserCanceledBiometricsException) {
                        Timber.e(it)

                        if (it is BiometricAuthenticationFailedException) {
                            intruderWarningCaptureService.captureWrongBiometrics()
                                .onFailure { error ->
                                    Timber.e(error, "Failed to capture intruder warning")
                                }
                        }

                        _uiState.update { state ->
                            state.copy(wrongPassword = false, biometricUnlockFailed = true)
                        }
                    }
                }
        }
    }

    private suspend fun createMissingRecoveryPhrase(session: VaultSession) = withContext(Dispatchers.IO) {
        if (vaultService.isSetup(VaultProtectionType.RecoveryPhrase)) return@withContext

        vaultService.create(CreateRequest.RecoveryPhrase(session, Bip39WordCount.Twelve))

        // Show sheet if we already done with onboarding
        if (config.systemOnboardingStep == null) {
            config.systemShowRecoveryPhraseSheet = true
        }
    }

    private fun sendUnlockedEvent() {
        if (config.systemOnboardingStep != null) {
            navigationEventsChannel.trySend(UnlockNavigationEvent.ContinueOnboarding)
        } else {
            navigationEventsChannel.trySend(UnlockNavigationEvent.Unlocked)
        }
    }
}
