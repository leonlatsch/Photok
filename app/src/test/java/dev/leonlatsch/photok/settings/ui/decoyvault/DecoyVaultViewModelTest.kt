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

import dev.leonlatsch.photok.encryption.domain.CredentialCollisionException
import dev.leonlatsch.photok.encryption.domain.DecoyVaultContentManager
import dev.leonlatsch.photok.encryption.domain.InvalidPrimaryPasswordException
import dev.leonlatsch.photok.encryption.domain.ScopeVaultManager
import dev.leonlatsch.photok.encryption.domain.VaultService
import dev.leonlatsch.photok.encryption.domain.models.UnlockRequest
import dev.leonlatsch.photok.encryption.domain.models.VaultProtectionType
import dev.leonlatsch.photok.encryption.domain.models.VaultScope
import dev.leonlatsch.photok.encryption.domain.models.VaultSession
import dev.leonlatsch.photok.model.repositories.PhotoRepository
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
class DecoyVaultViewModelTest {

    private val scopeVaultManager = mockk<ScopeVaultManager>(relaxed = true)
    private val contentManager = mockk<DecoyVaultContentManager>(relaxed = true)
    private val vaultService = mockk<VaultService>(relaxed = true)
    private val photoRepository = mockk<PhotoRepository>(relaxed = true)
    private val config = mockk<Config>(relaxed = true)

    @Before
    fun setup() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        coEvery { scopeVaultManager.isConfigured(VaultScope.DECOY) } returns false
        coEvery { contentManager.listPhotos() } returns emptyList()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `saving arbitrary decoy credential preserves leading zeros`() = runTest {
        val credential = "0012!a"
        coEvery {
            scopeVaultManager.setCredential(VaultScope.DECOY, credential, "master")
        } returns Result.success(Unit)
        coEvery { scopeVaultManager.isConfigured(VaultScope.DECOY) } returns true

        val viewModel = createViewModel()
        viewModel.handleUiEvent(DecoyVaultUiEvent.StartSet)
        viewModel.handleUiEvent(DecoyVaultUiEvent.CurrentPasswordChanged("master"))
        viewModel.handleUiEvent(DecoyVaultUiEvent.NewCredentialChanged(credential))
        viewModel.handleUiEvent(DecoyVaultUiEvent.ConfirmCredentialChanged(credential))
        viewModel.handleUiEvent(DecoyVaultUiEvent.SaveCredential)

        val state = viewModel.uiState.first { it.message == DecoyVaultMessage.Saved }

        assertTrue(state.configured)
        assertEquals(DecoyVaultStep.Overview, state.step)
        coVerify(exactly = 1) {
            scopeVaultManager.setCredential(VaultScope.DECOY, credential, "master")
        }
    }

    @Test
    fun `mismatching decoy credential is rejected before crypto work`() = runTest {
        val viewModel = createViewModel()
        viewModel.handleUiEvent(DecoyVaultUiEvent.StartSet)
        viewModel.handleUiEvent(DecoyVaultUiEvent.CurrentPasswordChanged("master"))
        viewModel.handleUiEvent(DecoyVaultUiEvent.NewCredentialChanged("abcd"))
        viewModel.handleUiEvent(DecoyVaultUiEvent.ConfirmCredentialChanged("abce"))
        viewModel.handleUiEvent(DecoyVaultUiEvent.SaveCredential)

        val state = viewModel.uiState.first { it.confirmCredentialError == DecoyVaultError.Mismatch }

        coVerify(exactly = 0) { scopeVaultManager.setCredential(any(), any(), any()) }
    }

    @Test
    fun `short decoy credential format is rejected`() = runTest {
        val viewModel = createViewModel()
        viewModel.handleUiEvent(DecoyVaultUiEvent.StartSet)
        viewModel.handleUiEvent(DecoyVaultUiEvent.CurrentPasswordChanged("master"))
        viewModel.handleUiEvent(DecoyVaultUiEvent.NewCredentialChanged("123"))
        viewModel.handleUiEvent(DecoyVaultUiEvent.ConfirmCredentialChanged("123"))
        viewModel.handleUiEvent(DecoyVaultUiEvent.SaveCredential)

        val state = viewModel.uiState.first { it.newCredentialError == DecoyVaultError.InvalidFormat }

        coVerify(exactly = 0) { scopeVaultManager.setCredential(any(), any(), any()) }
    }

    @Test
    fun `wrong primary password maps to error`() = runTest {
        coEvery {
            scopeVaultManager.setCredential(VaultScope.DECOY, "abcd", "bad")
        } returns Result.failure(InvalidPrimaryPasswordException())

        val viewModel = createViewModel()
        viewModel.handleUiEvent(DecoyVaultUiEvent.StartSet)
        viewModel.handleUiEvent(DecoyVaultUiEvent.CurrentPasswordChanged("bad"))
        viewModel.handleUiEvent(DecoyVaultUiEvent.NewCredentialChanged("abcd"))
        viewModel.handleUiEvent(DecoyVaultUiEvent.ConfirmCredentialChanged("abcd"))
        viewModel.handleUiEvent(DecoyVaultUiEvent.SaveCredential)

        val state = viewModel.uiState.first { it.currentPasswordError == DecoyVaultError.WrongPassword }

        assertFalse(state.loading)
    }

    @Test
    fun `collision with another vault credential is reported`() = runTest {
        coEvery {
            scopeVaultManager.setCredential(VaultScope.DECOY, "abcd", "master")
        } returns Result.failure(CredentialCollisionException())

        val viewModel = createViewModel()
        viewModel.handleUiEvent(DecoyVaultUiEvent.StartSet)
        viewModel.handleUiEvent(DecoyVaultUiEvent.CurrentPasswordChanged("master"))
        viewModel.handleUiEvent(DecoyVaultUiEvent.NewCredentialChanged("abcd"))
        viewModel.handleUiEvent(DecoyVaultUiEvent.ConfirmCredentialChanged("abcd"))
        viewModel.handleUiEvent(DecoyVaultUiEvent.SaveCredential)

        val state = viewModel.uiState.first { it.newCredentialError == DecoyVaultError.Collision }

        assertFalse(state.loading)
    }

    @Test
    fun `removing decoy vault confirms primary password before clearing`() = runTest {
        every { config.lastUsedUnlockMethod } returns VaultProtectionType.RecoveryPhrase
        coEvery { scopeVaultManager.isConfigured(VaultScope.DECOY) } returns true
        coEvery { vaultService.unlock(UnlockRequest.Password("master"), VaultScope.PRIMARY) } returns
            Result.success(mockk<VaultSession>(relaxed = true))
        coEvery { scopeVaultManager.clearCredential(VaultScope.DECOY) } returns Unit

        val viewModel = createViewModel()
        viewModel.handleUiEvent(DecoyVaultUiEvent.StartRemove)
        viewModel.handleUiEvent(DecoyVaultUiEvent.CurrentPasswordChanged("master"))
        viewModel.handleUiEvent(DecoyVaultUiEvent.RemoveCredential)

        val state = viewModel.uiState.first { it.message == DecoyVaultMessage.Removed }

        assertFalse(state.configured)
        coVerify(exactly = 1) { scopeVaultManager.clearCredential(VaultScope.DECOY) }
        verify { config.lastUsedUnlockMethod = VaultProtectionType.RecoveryPhrase }
    }

    private fun createViewModel() = DecoyVaultViewModel(
        scopeVaultManager = scopeVaultManager,
        decoyVaultContentManager = contentManager,
        vaultService = vaultService,
        photoRepository = photoRepository,
        config = config,
    )
}
