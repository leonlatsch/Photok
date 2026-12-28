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

package dev.leonlatsch.photok.unlock.ui

import dev.leonlatsch.photok.encryption.domain.EraseVaultDataUseCase
import dev.leonlatsch.photok.encryption.domain.LegacyEncryption
import dev.leonlatsch.photok.encryption.domain.PoisonPinService
import dev.leonlatsch.photok.encryption.domain.ResetVaultUseCase
import dev.leonlatsch.photok.encryption.domain.SessionRepository
import dev.leonlatsch.photok.encryption.domain.VaultService
import dev.leonlatsch.photok.encryption.domain.models.UnlockRequest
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
    private val resetVaultUseCase = mockk<ResetVaultUseCase>(relaxed = true)

    @Before
    fun setup() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `emergency pin wipes vault without unlocking or counting a failed attempt`() = runBlocking {
        val pin = "1234"
        coEvery { vaultService.unlock(UnlockRequest.Password(pin)) } returns
            Result.failure(IllegalStateException("not the password"))
        coEvery { poisonPinService.matches(pin) } returns true
        coEvery { resetVaultUseCase() } returns Unit

        val viewModel = createViewModel()
        viewModel.handleUiEvent(UnlockUiEvent.PasswordChanged(pin))
        viewModel.handleUiEvent(UnlockUiEvent.UnlockWithPassword)

        val state = withTimeout(5_000L) {
            viewModel.uiState.first { !it.loading && it.wrongPassword }
        }

        assertEquals(1, state.failedPasswordAttempts)
        assertTrue("Must stay on unlock screen with generic wrong-password state", state.wrongPassword)

        coVerify(exactly = 1) { resetVaultUseCase() }
        verify(exactly = 0) { passwordAttemptsUseCase.onFailedAttempt() }
        verify(exactly = 0) { passwordAttemptsUseCase.onSuccessfulUnlock() }
        coVerify(exactly = 0) { intruderWarningCaptureService.captureWrongPasswordAttempt() }
        verify(exactly = 0) { sessionRepository.set(any()) }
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
        resetVaultUseCase = resetVaultUseCase,
    )
}
