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

import dev.leonlatsch.photok.encryption.domain.EraseVaultDataUseCase
import dev.leonlatsch.photok.encryption.domain.LegacyEncryption
import dev.leonlatsch.photok.encryption.domain.PoisonActivationService
import dev.leonlatsch.photok.encryption.domain.PoisonPinService
import dev.leonlatsch.photok.encryption.domain.ResetVaultUseCase
import dev.leonlatsch.photok.encryption.domain.SessionRepository
import dev.leonlatsch.photok.encryption.domain.VaultService
import dev.leonlatsch.photok.encryption.domain.models.UnlockRequest
import dev.leonlatsch.photok.encryption.domain.models.VaultProtectionType
import dev.leonlatsch.photok.encryption.domain.models.VaultScope
import dev.leonlatsch.photok.encryption.domain.models.VaultSession
import dev.leonlatsch.photok.encryption.migration.LegacyEncryptionMigrator
import dev.leonlatsch.photok.pro.domain.PasswordAttemptsResult
import dev.leonlatsch.photok.pro.domain.PasswordAttemptsUseCase
import dev.leonlatsch.photok.pro.intruderwarnings.domain.IntruderWarningCaptureService
import dev.leonlatsch.photok.settings.data.Config
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class UnlockViewModelTest {

    private val config = mockk<Config>(relaxed = true)
    private val vaultService = mockk<VaultService>(relaxed = true)
    private val sessionRepository = mockk<SessionRepository>(relaxed = true)
    private val legacyEncryptionMigrator = mockk<LegacyEncryptionMigrator>(relaxed = true)
    private val legacyEncryption = mockk<LegacyEncryption>(relaxed = true)
    private val passwordAttemptsUseCase = mockk<PasswordAttemptsUseCase>(relaxed = true)
    private val intruderWarningCaptureService = mockk<IntruderWarningCaptureService>(relaxed = true)
    private val eraseVaultDataUseCase = mockk<EraseVaultDataUseCase>(relaxed = true)
    private val poisonPinService = mockk<PoisonPinService>(relaxed = true)
    private val poisonActivationService = mockk<PoisonActivationService>(relaxed = true)
    private val resetVaultUseCase = mockk<ResetVaultUseCase>(relaxed = true)

    @Before
    fun setup() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        every { config.systemOnboardingStep } returns null
        every { config.legacyCurrentlyMigrating } returns false
        coEvery { poisonPinService.matches(any()) } returns false
        coEvery { poisonActivationService.activate(any(), any()) } returns
            Result.failure(IllegalStateException("not stubbed"))
        coEvery { poisonActivationService.activateLegacy(any()) } returns
            Result.failure(IllegalStateException("not stubbed"))
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `poison credential activates emergency flow without wrong password or failed attempt`() = runBlocking {
        val poisonCredential = "00a!Z9"
        val poisonSession = VaultSession(mockk(relaxed = true), VaultScope.POISON)
        val primarySession = VaultSession(mockk(relaxed = true), VaultScope.PRIMARY)

        coEvery { vaultService.unlock(UnlockRequest.Password(poisonCredential)) } returns
            Result.failure(IllegalStateException("not the password"))
        coEvery { vaultService.isSetup(VaultProtectionType.Password, VaultScope.POISON) } returns true
        coEvery { vaultService.unlock(UnlockRequest.Password(poisonCredential), VaultScope.POISON) } returns
            Result.success(poisonSession)
        coEvery { poisonActivationService.activate(poisonCredential, poisonSession) } returns
            Result.success(primarySession)

        val viewModel = createViewModel()
        viewModel.handleUiEvent(UnlockUiEvent.PasswordChanged(poisonCredential))
        viewModel.handleUiEvent(UnlockUiEvent.UnlockWithPassword)

        val event = withTimeout(5_000L) { viewModel.navigationEvents.first() }

        assertEquals(UnlockNavigationEvent.Unlocked, event)
        coVerify(exactly = 1) { poisonActivationService.activate(poisonCredential, poisonSession) }
        verify(exactly = 1) { sessionRepository.set(primarySession) }
        verify(exactly = 0) { passwordAttemptsUseCase.onFailedAttempt() }
        coVerify(exactly = 0) { intruderWarningCaptureService.captureWrongPasswordAttempt() }
        coVerify(exactly = 0) { resetVaultUseCase() }
    }

    @Test
    fun `legacy emergency pin promotes pin and does not show wrong password`() = runBlocking {
        val pin = "4321"
        val newSession = VaultSession(mockk(relaxed = true), VaultScope.PRIMARY)

        coEvery { vaultService.unlock(UnlockRequest.Password(pin)) } returns
            Result.failure(IllegalStateException("not the password"))
        coEvery { vaultService.isSetup(VaultProtectionType.Password, VaultScope.POISON) } returns false
        coEvery { vaultService.isSetup(VaultProtectionType.Password, VaultScope.DECOY) } returns false
        coEvery { poisonPinService.matches(pin) } returns true
        coEvery { poisonActivationService.activateLegacy(pin) } returns Result.success(newSession)

        val viewModel = createViewModel()
        viewModel.handleUiEvent(UnlockUiEvent.PasswordChanged(pin))
        viewModel.handleUiEvent(UnlockUiEvent.UnlockWithPassword)

        val event = withTimeout(5_000L) { viewModel.navigationEvents.first() }

        assertEquals(UnlockNavigationEvent.Unlocked, event)
        coVerify(exactly = 1) { poisonActivationService.activateLegacy(pin) }
        verify(exactly = 1) { sessionRepository.set(newSession) }
        verify(exactly = 0) { passwordAttemptsUseCase.onFailedAttempt() }
    }

    @Test
    fun `decoy credential opens isolated decoy vault without primary onboarding`() = runBlocking {
        val decoyCredential = "Decoy#123"
        val decoySession = VaultSession(mockk(relaxed = true), VaultScope.DECOY)

        coEvery { vaultService.unlock(UnlockRequest.Password(decoyCredential)) } returns
            Result.failure(IllegalStateException("not the password"))
        coEvery { vaultService.isSetup(VaultProtectionType.Password, VaultScope.POISON) } returns false
        coEvery { vaultService.isSetup(VaultProtectionType.Password, VaultScope.DECOY) } returns true
        coEvery { vaultService.unlock(UnlockRequest.Password(decoyCredential), VaultScope.DECOY) } returns
            Result.success(decoySession)

        val viewModel = createViewModel()
        viewModel.handleUiEvent(UnlockUiEvent.PasswordChanged(decoyCredential))
        viewModel.handleUiEvent(UnlockUiEvent.UnlockWithPassword)

        val event = withTimeout(5_000L) { viewModel.navigationEvents.first() }

        assertEquals(UnlockNavigationEvent.Unlocked, event)
        verify(exactly = 1) { sessionRepository.set(decoySession) }
        verify(exactly = 0) { passwordAttemptsUseCase.onFailedAttempt() }
        coVerify(exactly = 0) { poisonActivationService.activate(any(), any()) }
    }

    @Test
    fun `primary password unlocks real vault and finalizes pending poison cleanup`() = runBlocking {
        val password = "correct-password"
        val primarySession = VaultSession(mockk(relaxed = true), VaultScope.PRIMARY)

        coEvery { vaultService.unlock(UnlockRequest.Password(password)) } returns
            Result.success(primarySession)

        val viewModel = createViewModel()
        viewModel.handleUiEvent(UnlockUiEvent.PasswordChanged(password))
        viewModel.handleUiEvent(UnlockUiEvent.UnlockWithPassword)

        val event = withTimeout(5_000L) { viewModel.navigationEvents.first() }

        assertEquals(UnlockNavigationEvent.Unlocked, event)
        coVerify(exactly = 1) { poisonActivationService.finalizeIfNeeded() }
        verify(exactly = 1) { sessionRepository.set(primarySession) }
        verify(exactly = 0) { passwordAttemptsUseCase.onFailedAttempt() }
    }

    @Test
    fun `wrong password does not wipe vault`() = runBlocking {
        val wrongPassword = "wrong-password"
        coEvery { vaultService.unlock(UnlockRequest.Password(wrongPassword)) } returns
            Result.failure(IllegalStateException("wrong password"))
        coEvery { poisonPinService.matches(wrongPassword) } returns false
        coEvery { intruderWarningCaptureService.captureWrongPasswordAttempt() } returns Result.success(Unit)
        every { passwordAttemptsUseCase.onFailedAttempt() } returns PasswordAttemptsResult.None

        val viewModel = createViewModel()
        viewModel.handleUiEvent(UnlockUiEvent.PasswordChanged(wrongPassword))
        viewModel.handleUiEvent(UnlockUiEvent.UnlockWithPassword)

        val state = withTimeout(5_000L) {
            viewModel.uiState.first { !it.loading && it.wrongPassword }
        }

        assertFalse(state.loading)
        assertNotNull(state.wrongPassword)
        assertTrue(state.wrongPassword)
        verify(exactly = 0) { sessionRepository.set(any()) }
        coVerify(exactly = 0) { resetVaultUseCase() }
        verify(exactly = 1) { passwordAttemptsUseCase.onFailedAttempt() }
    }

    private fun createViewModel() = UnlockViewModel(
        config = config,
        vaultService = vaultService,
        sessionRepository = sessionRepository,
        legacyEncryptionMigrator = legacyEncryptionMigrator,
        legacyEncryption = legacyEncryption,
        passwordAttemptsUseCase = passwordAttemptsUseCase,
        intruderWarningCaptureService = intruderWarningCaptureService,
        eraseVaultDataUseCase = eraseVaultDataUseCase,
        poisonPinService = poisonPinService,
        poisonActivationService = poisonActivationService,
        resetVaultUseCase = resetVaultUseCase,
    )
}
