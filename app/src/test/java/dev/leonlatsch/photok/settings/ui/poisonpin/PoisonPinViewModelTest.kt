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

import dev.leonlatsch.photok.encryption.domain.CredentialCollisionException
import dev.leonlatsch.photok.encryption.domain.DecoyPhotoLimitException
import dev.leonlatsch.photok.encryption.domain.InvalidPrimaryPasswordException
import dev.leonlatsch.photok.encryption.domain.PoisonDecoyPhotoManager
import dev.leonlatsch.photok.encryption.domain.PoisonPinService
import dev.leonlatsch.photok.encryption.domain.ScopeVaultManager
import dev.leonlatsch.photok.encryption.domain.VaultService
import dev.leonlatsch.photok.encryption.domain.models.UnlockRequest
import dev.leonlatsch.photok.encryption.domain.models.VaultProtectionType
import dev.leonlatsch.photok.encryption.domain.models.VaultScope
import dev.leonlatsch.photok.encryption.domain.models.VaultSession
import dev.leonlatsch.photok.model.database.entity.Photo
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
class PoisonPinViewModelTest {

    private val poisonPinService = mockk<PoisonPinService>(relaxed = true)
    private val scopeVaultManager = mockk<ScopeVaultManager>(relaxed = true)
    private val decoyPhotoManager = mockk<PoisonDecoyPhotoManager>(relaxed = true)
    private val vaultService = mockk<VaultService>(relaxed = true)
    private val photoRepository = mockk<PhotoRepository>(relaxed = true)
    private val config = mockk<Config>(relaxed = true)

    private val decoyPhoto = mockk<Photo>(relaxed = true)

    @Before
    fun setup() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        every { poisonPinService.isConfigured } returns false
        coEvery { scopeVaultManager.isConfigured(VaultScope.POISON) } returns false
        coEvery { decoyPhotoManager.listDecoyPhotos() } returns emptyList()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `saving arbitrary credential keeps leading zeros and special characters`() = runTest {
        val credential = "00a!Z9 #"
        coEvery {
            scopeVaultManager.setCredential(VaultScope.POISON, credential, "password")
        } returns Result.success(Unit)
        coEvery { scopeVaultManager.isConfigured(VaultScope.POISON) } returns true

        val viewModel = createViewModel()
        viewModel.handleUiEvent(PoisonPinUiEvent.StartSet)
        viewModel.handleUiEvent(PoisonPinUiEvent.CurrentPasswordChanged("password"))
        viewModel.handleUiEvent(PoisonPinUiEvent.NewCredentialChanged(credential))
        viewModel.handleUiEvent(PoisonPinUiEvent.ConfirmCredentialChanged(credential))
        viewModel.handleUiEvent(PoisonPinUiEvent.SaveCredential)

        val state = viewModel.uiState.first { it.message == PoisonPinMessage.Saved }

        assertTrue(state.configured)
        assertEquals(PoisonPinStep.Overview, state.step)
        coVerify(exactly = 1) {
            scopeVaultManager.setCredential(VaultScope.POISON, credential, "password")
        }
    }

    @Test
    fun `mismatching credential confirmation is rejected before any crypto work`() = runTest {
        val viewModel = createViewModel()
        viewModel.handleUiEvent(PoisonPinUiEvent.StartSet)
        viewModel.handleUiEvent(PoisonPinUiEvent.CurrentPasswordChanged("password"))
        viewModel.handleUiEvent(PoisonPinUiEvent.NewCredentialChanged("abcd"))
        viewModel.handleUiEvent(PoisonPinUiEvent.ConfirmCredentialChanged("abce"))
        viewModel.handleUiEvent(PoisonPinUiEvent.SaveCredential)

        val state = viewModel.uiState.first { it.confirmCredentialError == PoisonPinError.Mismatch }

        assertEquals(PoisonPinStep.Set, state.step)
        coVerify(exactly = 0) { scopeVaultManager.setCredential(any(), any(), any()) }
    }

    @Test
    fun `short credential format is rejected`() = runTest {
        val viewModel = createViewModel()
        viewModel.handleUiEvent(PoisonPinUiEvent.StartSet)
        viewModel.handleUiEvent(PoisonPinUiEvent.CurrentPasswordChanged("password"))
        viewModel.handleUiEvent(PoisonPinUiEvent.NewCredentialChanged("12"))
        viewModel.handleUiEvent(PoisonPinUiEvent.ConfirmCredentialChanged("12"))
        viewModel.handleUiEvent(PoisonPinUiEvent.SaveCredential)

        val state = viewModel.uiState.first { it.newCredentialError == PoisonPinError.InvalidFormat }

        coVerify(exactly = 0) { scopeVaultManager.setCredential(any(), any(), any()) }
    }

    @Test
    fun `wrong current password maps to wrong password error`() = runTest {
        coEvery {
            scopeVaultManager.setCredential(VaultScope.POISON, "abcd", "bad")
        } returns Result.failure(InvalidPrimaryPasswordException())

        val viewModel = createViewModel()
        viewModel.handleUiEvent(PoisonPinUiEvent.StartSet)
        viewModel.handleUiEvent(PoisonPinUiEvent.CurrentPasswordChanged("bad"))
        viewModel.handleUiEvent(PoisonPinUiEvent.NewCredentialChanged("abcd"))
        viewModel.handleUiEvent(PoisonPinUiEvent.ConfirmCredentialChanged("abcd"))
        viewModel.handleUiEvent(PoisonPinUiEvent.SaveCredential)

        val state = viewModel.uiState.first { it.currentPasswordError == PoisonPinError.WrongPassword }

        assertFalse(state.loading)
    }

    @Test
    fun `collision with another vault credential is reported`() = runTest {
        coEvery {
            scopeVaultManager.setCredential(VaultScope.POISON, "abcd", "password")
        } returns Result.failure(CredentialCollisionException())

        val viewModel = createViewModel()
        viewModel.handleUiEvent(PoisonPinUiEvent.StartSet)
        viewModel.handleUiEvent(PoisonPinUiEvent.CurrentPasswordChanged("password"))
        viewModel.handleUiEvent(PoisonPinUiEvent.NewCredentialChanged("abcd"))
        viewModel.handleUiEvent(PoisonPinUiEvent.ConfirmCredentialChanged("abcd"))
        viewModel.handleUiEvent(PoisonPinUiEvent.SaveCredential)

        val state = viewModel.uiState.first { it.newCredentialError == PoisonPinError.Collision }

        assertFalse(state.loading)
    }

    @Test
    fun `removing poison credential confirms primary password before clearing`() = runTest {
        every { config.lastUsedUnlockMethod } returns VaultProtectionType.RecoveryPhrase
        coEvery { scopeVaultManager.isConfigured(VaultScope.POISON) } returns true
        coEvery { vaultService.unlock(UnlockRequest.Password("password"), VaultScope.PRIMARY) } returns
            Result.success(mockk<VaultSession>(relaxed = true))
        coEvery { scopeVaultManager.clearCredential(VaultScope.POISON) } returns Unit

        val viewModel = createViewModel()
        viewModel.handleUiEvent(PoisonPinUiEvent.StartRemove)
        viewModel.handleUiEvent(PoisonPinUiEvent.CurrentPasswordChanged("password"))
        viewModel.handleUiEvent(PoisonPinUiEvent.RemoveCredential)

        val state = viewModel.uiState.first { it.message == PoisonPinMessage.Removed }

        assertFalse(state.configured)
        assertEquals(PoisonPinStep.Overview, state.step)
        coVerify(exactly = 1) { scopeVaultManager.clearCredential(VaultScope.POISON) }
        verify { config.lastUsedUnlockMethod = VaultProtectionType.RecoveryPhrase }
    }

    @Test
    fun `adding decoy photo after limit reports limit message`() = runTest {
        coEvery { scopeVaultManager.isConfigured(VaultScope.POISON) } returns true
        val existing = (1..10).map { idx ->
            PoisonDecoyPhotoItem(uuid = "u$idx", fileName = "f$idx.jpg")
        }
        coEvery { decoyPhotoManager.listDecoyPhotos() } returns
            existing.map { mockk<Photo>(relaxed = true) }

        val viewModel = createViewModel()
        viewModel.handleUiEvent(PoisonPinUiEvent.AddDecoyPhoto("new-photo"))

        val state = viewModel.uiState.first { it.message == PoisonPinMessage.LimitReached }

        assertEquals(10, state.decoyPhotos.size)
        coVerify(exactly = 0) { decoyPhotoManager.addDecoyPhoto(any()) }
    }

    @Test
    fun `add decoy photo failure for limit is surfaced`() = runTest {
        coEvery { scopeVaultManager.isConfigured(VaultScope.POISON) } returns true
        coEvery { decoyPhotoManager.listDecoyPhotos() } returns listOf(decoyPhoto)
        coEvery { photoRepository.get("uuid-1") } returns decoyPhoto
        coEvery { decoyPhotoManager.addDecoyPhoto(decoyPhoto) } returns
            Result.failure(DecoyPhotoLimitException())

        val viewModel = createViewModel()
        viewModel.handleUiEvent(PoisonPinUiEvent.AddDecoyPhoto("uuid-1"))

        val state = viewModel.uiState.first { it.message == PoisonPinMessage.LimitReached }

        assertFalse(state.loading)
    }

    private fun createViewModel() = PoisonPinViewModel(
        poisonPinService = poisonPinService,
        scopeVaultManager = scopeVaultManager,
        decoyPhotoManager = decoyPhotoManager,
        vaultService = vaultService,
        photoRepository = photoRepository,
        config = config,
    )
}
