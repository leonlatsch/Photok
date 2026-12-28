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

import dev.leonlatsch.photok.encryption.domain.PoisonPinService
import dev.leonlatsch.photok.encryption.domain.VaultService
import dev.leonlatsch.photok.encryption.domain.models.UnlockRequest
import dev.leonlatsch.photok.encryption.domain.models.VaultProtectionType
import dev.leonlatsch.photok.encryption.domain.models.VaultSession
import dev.leonlatsch.photok.settings.data.Config
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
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
class PoisonPinViewModelTest {

    private val poisonPinService = mockk<PoisonPinService>(relaxed = true)
    private val vaultService = mockk<VaultService>(relaxed = true)
    private val config = mockk<Config>(relaxed = true)

    @Before
    fun setup() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        every { poisonPinService.isConfigured } returns false
        every { poisonPinService.isValidPin(any()) } returns true
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `saving valid pin confirms password and preserves unlock method`() = runTest {
        every { config.lastUsedUnlockMethod } returns VaultProtectionType.RecoveryPhrase
        coEvery { vaultService.unlock(UnlockRequest.Password("password")) } returns
            Result.success(mockk<VaultSession>(relaxed = true))
        coEvery { poisonPinService.setPin("1234") } returns Unit

        val viewModel = createViewModel()
        viewModel.handleUiEvent(PoisonPinUiEvent.StartSet)
        viewModel.handleUiEvent(PoisonPinUiEvent.CurrentPasswordChanged("password"))
        viewModel.handleUiEvent(PoisonPinUiEvent.NewPinChanged("1234"))
        viewModel.handleUiEvent(PoisonPinUiEvent.ConfirmPinChanged("1234"))
        viewModel.handleUiEvent(PoisonPinUiEvent.SavePin)

        val state = viewModel.uiState.first { it.message == PoisonPinMessage.Saved }

        assertTrue(state.configured)
        assertEquals(PoisonPinStep.Overview, state.step)
        coVerify(exactly = 1) { poisonPinService.setPin("1234") }
        verify { config.lastUsedUnlockMethod = VaultProtectionType.RecoveryPhrase }
    }

    @Test
    fun `mismatching pin confirmation is rejected before password check`() = runTest {
        val viewModel = createViewModel()
        viewModel.handleUiEvent(PoisonPinUiEvent.StartSet)
        viewModel.handleUiEvent(PoisonPinUiEvent.CurrentPasswordChanged("password"))
        viewModel.handleUiEvent(PoisonPinUiEvent.NewPinChanged("1234"))
        viewModel.handleUiEvent(PoisonPinUiEvent.ConfirmPinChanged("1235"))
        viewModel.handleUiEvent(PoisonPinUiEvent.SavePin)

        val state = viewModel.uiState.first { it.confirmPinError == PoisonPinError.Mismatch }

        assertEquals(PoisonPinStep.Set, state.step)
        coVerify(exactly = 0) { vaultService.unlock(any()) }
        coVerify(exactly = 0) { poisonPinService.setPin(any()) }
    }

    @Test
    fun `short pin format is rejected`() = runTest {
        every { poisonPinService.isValidPin("12") } returns false
        val viewModel = createViewModel()
        viewModel.handleUiEvent(PoisonPinUiEvent.StartSet)
        viewModel.handleUiEvent(PoisonPinUiEvent.CurrentPasswordChanged("password"))
        viewModel.handleUiEvent(PoisonPinUiEvent.NewPinChanged("12"))
        viewModel.handleUiEvent(PoisonPinUiEvent.ConfirmPinChanged("12"))
        viewModel.handleUiEvent(PoisonPinUiEvent.SavePin)

        val state = viewModel.uiState.first { it.newPinError == PoisonPinError.InvalidFormat }

        coVerify(exactly = 0) { vaultService.unlock(any()) }
        coVerify(exactly = 0) { poisonPinService.setPin(any()) }
    }

    @Test
    fun `wrong current password blocks saving pin`() = runTest {
        coEvery { vaultService.unlock(UnlockRequest.Password("bad")) } returns
            Result.failure(IllegalStateException("wrong password"))

        val viewModel = createViewModel()
        viewModel.handleUiEvent(PoisonPinUiEvent.StartSet)
        viewModel.handleUiEvent(PoisonPinUiEvent.CurrentPasswordChanged("bad"))
        viewModel.handleUiEvent(PoisonPinUiEvent.NewPinChanged("1234"))
        viewModel.handleUiEvent(PoisonPinUiEvent.ConfirmPinChanged("1234"))
        viewModel.handleUiEvent(PoisonPinUiEvent.SavePin)

        val state = viewModel.uiState.first { it.currentPasswordError == PoisonPinError.WrongPassword }

        assertFalse(state.loading)
        coVerify(exactly = 0) { poisonPinService.setPin(any()) }
    }

    @Test
    fun `removing pin confirms password before clearing`() = runTest {
        every { poisonPinService.isConfigured } returns true
        coEvery { vaultService.unlock(UnlockRequest.Password("password")) } returns
            Result.success(mockk<VaultSession>(relaxed = true))
        coEvery { poisonPinService.clearPin() } returns Unit

        val viewModel = createViewModel()
        viewModel.handleUiEvent(PoisonPinUiEvent.StartRemove)
        viewModel.handleUiEvent(PoisonPinUiEvent.CurrentPasswordChanged("password"))
        viewModel.handleUiEvent(PoisonPinUiEvent.RemovePin)

        val state = viewModel.uiState.first { it.message == PoisonPinMessage.Removed }

        assertFalse(state.configured)
        assertEquals(PoisonPinStep.Overview, state.step)
        coVerify(exactly = 1) { poisonPinService.clearPin() }
    }

    private fun createViewModel() = PoisonPinViewModel(
        poisonPinService = poisonPinService,
        vaultService = vaultService,
        config = config,
    )
}
