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

package dev.leonlatsch.photok.encryption.domain

import dev.leonlatsch.photok.encryption.domain.models.VaultProtectionType
import dev.leonlatsch.photok.encryption.domain.models.VaultScope
import dev.leonlatsch.photok.settings.data.Config
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ResetVaultUseCaseTest {

    private val scopeEraser = mockk<VaultScopeEraser>(relaxed = true)
    private val vaultService = mockk<VaultService>(relaxed = true)
    private val config = mockk<Config>(relaxed = true)
    private val sessionRepository = mockk<SessionRepository>(relaxed = true)
    private val poisonPinService = mockk<PoisonPinService>(relaxed = true)
    private val scopeVaultManager = mockk<ScopeVaultManager>(relaxed = true)

    private val resetVaultUseCase = ResetVaultUseCase(
        scopeEraser = scopeEraser,
        vaultService = vaultService,
        config = config,
        sessionRepository = sessionRepository,
        poisonPinService = poisonPinService,
        scopeVaultManager = scopeVaultManager,
    )

    @Before
    fun setup() {
        every { sessionRepository.get() } returns null
        coEvery { scopeEraser.eraseContent(VaultScope.PRIMARY) } returns Unit
        coEvery { poisonPinService.clearPin() } returns Unit
        coEvery { scopeVaultManager.wipeScope(any()) } returns Unit
    }

    @Test
    fun `reset clears poison pin along with vault data and protections`() = runTest {
        resetVaultUseCase()

        coVerify { scopeEraser.eraseContent(VaultScope.PRIMARY) }
        coVerify { vaultService.reset(VaultProtectionType.Password, VaultScope.PRIMARY) }
        coVerify { vaultService.reset(VaultProtectionType.Biometric, VaultScope.PRIMARY) }
        coVerify { vaultService.reset(VaultProtectionType.RecoveryPhrase, VaultScope.PRIMARY) }
        coVerify { poisonPinService.clearPin() }
        coVerify { scopeVaultManager.wipeScope(VaultScope.DECOY) }
        coVerify { scopeVaultManager.wipeScope(VaultScope.POISON) }
        verify { scopeVaultManager.clearAllBackups() }
        verify { sessionRepository.reset() }
    }

    @Test
    fun `reset from decoy session only wipes decoy scope`() = runTest {
        val decoySession = mockk<dev.leonlatsch.photok.encryption.domain.models.VaultSession>(relaxed = true)
        every { decoySession.scope } returns VaultScope.DECOY
        every { sessionRepository.get() } returns decoySession
        coEvery { scopeVaultManager.wipeScope(any()) } returns Unit

        resetVaultUseCase()

        coVerify(exactly = 1) { scopeVaultManager.wipeScope(VaultScope.DECOY) }
        coVerify(exactly = 0) { scopeEraser.eraseContent(any()) }
        coVerify(exactly = 0) { vaultService.reset(any(), any()) }
        coVerify(exactly = 0) { poisonPinService.clearPin() }
        verify { sessionRepository.reset() }
    }
}
