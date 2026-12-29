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

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import dev.leonlatsch.photok.encryption.domain.crypto.KeyGen
import dev.leonlatsch.photok.encryption.domain.models.CreateRequest
import dev.leonlatsch.photok.encryption.domain.models.UnlockRequest
import dev.leonlatsch.photok.encryption.domain.models.VaultProtectionType
import dev.leonlatsch.photok.encryption.domain.models.VaultScope
import dev.leonlatsch.photok.encryption.domain.models.VaultSession
import dev.leonlatsch.photok.model.database.VaultDatabaseManager
import dev.leonlatsch.photok.settings.data.Config
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import javax.crypto.SecretKey

@RunWith(RobolectricTestRunner::class)
class ScopeVaultManagerTest {

    private lateinit var config: Config
    private val vaultService = mockk<VaultService>(relaxed = true)
    private val poisonPinService = mockk<PoisonPinService>(relaxed = true)
    private val databaseManager = mockk<VaultDatabaseManager>(relaxed = true)
    private val scopeEraser = mockk<VaultScopeEraser>(relaxed = true)
    private val sessionRepository = mockk<SessionRepository>(relaxed = true)
    private val keyGen = KeyGen()
    private val crypto = ScopeKeyBackupCrypto()

    private val primaryVmk = keyGen.generateVaultMasterKey()
    private val scopeVmk = keyGen.generateVaultMasterKey()
    private val primarySession = VaultSession(primaryVmk, VaultScope.PRIMARY)

    private lateinit var manager: ScopeVaultManager

    @Before
    fun setup() {
        config = Config(ApplicationProvider.getApplicationContext<Application>())
        coEvery { poisonPinService.matches(any()) } returns false
        every { poisonPinService.isConfigured } returns false
        coEvery { vaultService.isSetup(VaultProtectionType.Password, any()) } returns false
        coEvery { vaultService.unlock(UnlockRequest.Password("master"), VaultScope.PRIMARY) } returns
            Result.success(primarySession)

        manager = ScopeVaultManager(
            vaultService = vaultService,
            config = config,
            scopeKeyBackupCrypto = crypto,
            keyGen = keyGen,
            poisonPinService = poisonPinService,
            databaseManager = databaseManager,
            scopeEraser = scopeEraser,
            sessionRepository = sessionRepository,
        )
    }

    @Test
    fun `setCredential rejects invalid and colliding credentials`() = runTest {
        val invalid = manager.setCredential(VaultScope.DECOY, "123", "master")
        assertTrue(invalid.exceptionOrNull() is InvalidCredentialException)

        val wrongPassword = run {
            coEvery { vaultService.unlock(UnlockRequest.Password("bad"), VaultScope.PRIMARY) } returns
                Result.failure(IllegalStateException())
            manager.setCredential(VaultScope.DECOY, "valid-cred", "bad")
        }
        assertTrue(wrongPassword.exceptionOrNull() is InvalidPrimaryPasswordException)

        val sameAsPrimary = manager.setCredential(VaultScope.DECOY, "master", "master")
        assertTrue(sameAsPrimary.exceptionOrNull() is CredentialCollisionException)

        every { poisonPinService.isConfigured } returns true
        coEvery { poisonPinService.matches("legacy") } returns true
        val legacyCollision = manager.setCredential(VaultScope.DECOY, "legacy", "master")
        assertTrue(legacyCollision.exceptionOrNull() is CredentialCollisionException)
    }

    @Test
    fun `setCredential rejects credential used by other secondary scope`() = runTest {
        coEvery { vaultService.isSetup(VaultProtectionType.Password, VaultScope.POISON) } returns true
        coEvery { vaultService.unlock(UnlockRequest.Password("shared-cred"), VaultScope.POISON) } returns
            Result.success(VaultSession(scopeVmk, VaultScope.POISON))

        val result = manager.setCredential(VaultScope.DECOY, "shared-cred", "master")

        assertTrue(result.exceptionOrNull() is CredentialCollisionException)
        coVerify(exactly = 0) { vaultService.create(any(), any()) }
    }

    @Test
    fun `setCredential creates scope key, persists encrypted backup and installs protection`() = runTest {
        val requestSlot = slot<CreateRequest>()
        coEvery { vaultService.create(capture(requestSlot), VaultScope.DECOY) } returns Unit

        val result = manager.setCredential(VaultScope.DECOY, "00a!Z", "master")

        assertTrue(result.isSuccess)
        val request = requestSlot.captured as CreateRequest.Password.ExistingVault
        assertEquals("00a!Z", request.password)
        assertEquals(VaultScope.DECOY, request.session.scope)

        val backup = config.securityDecoyVmkBackup
        assertNotNull(backup)
        val unwrapped = crypto.unwrap(backup!!, primaryVmk).getOrThrow()
        assertTrue(request.session.vmk.encoded.contentEquals(unwrapped.encoded))
        assertEquals(VaultScope.DECOY, request.session.scope)
        coVerify { databaseManager.databaseFor(VaultScope.DECOY) }
    }

    @Test
    fun `setCredential reuses existing scope key when changing credential`() = runTest {
        config.securityDecoyVmkBackup = crypto.wrap(scopeVmk, primaryVmk)
        val requestSlot = slot<CreateRequest>()
        coEvery { vaultService.create(capture(requestSlot), VaultScope.DECOY) } returns Unit

        val result = manager.setCredential(VaultScope.DECOY, "new-cred", "master")

        assertTrue(result.isSuccess)
        val request = requestSlot.captured as CreateRequest.Password.ExistingVault
        assertTrue(request.session.vmk.encoded.contentEquals(scopeVmk.encoded))
    }

    @Test
    fun `setting poison credential clears legacy poison pin`() = runTest {
        coEvery { vaultService.create(any(), VaultScope.POISON) } returns Unit
        coEvery { poisonPinService.clearPin() } returns Unit

        val result = manager.setCredential(VaultScope.POISON, "poison-cred", "master")

        assertTrue(result.isSuccess)
        assertNotNull(config.securityPoisonVmkBackup)
        coVerify(exactly = 1) { poisonPinService.clearPin() }
    }

    @Test
    fun `clearCredential wipes scope storage, database, protection and key backup`() = runTest {
        config.securityDecoyVmkBackup = crypto.wrap(scopeVmk, primaryVmk)

        manager.clearCredential(VaultScope.DECOY)

        coVerify { scopeEraser.eraseContent(VaultScope.DECOY) }
        coVerify { vaultService.reset(VaultProtectionType.Password, VaultScope.DECOY) }
        verify { databaseManager.delete(VaultScope.DECOY) }
        assertNull(config.securityDecoyVmkBackup)
    }

    @Test
    fun `wipeScope revokes protection and backup first and propagates erase failures`() = runTest {
        config.securityDecoyVmkBackup = crypto.wrap(scopeVmk, primaryVmk)
        coEvery { scopeEraser.eraseContent(VaultScope.DECOY) } throws IllegalStateException("disk error")

        val result = runCatching { manager.wipeScope(VaultScope.DECOY) }

        assertTrue(result.exceptionOrNull() is IllegalStateException)
        coVerify { vaultService.reset(VaultProtectionType.Password, VaultScope.DECOY) }
        assertNull(config.securityDecoyVmkBackup)
        verify(exactly = 0) { databaseManager.delete(VaultScope.DECOY) }
    }

    @Test
    fun `conflictsWithSecondaryCredential detects legacy pin and secondary unlocks`() = runTest {
        every { poisonPinService.isConfigured } returns true
        coEvery { poisonPinService.matches("pin") } returns true
        assertTrue(manager.conflictsWithSecondaryCredential("pin"))

        every { poisonPinService.isConfigured } returns false
        coEvery { vaultService.isSetup(VaultProtectionType.Password, VaultScope.DECOY) } returns true
        coEvery { vaultService.unlock(UnlockRequest.Password("decoy"), VaultScope.DECOY) } returns
            Result.success(VaultSession(scopeVmk, VaultScope.DECOY))
        coEvery { vaultService.unlock(UnlockRequest.Password("other"), VaultScope.DECOY) } returns
            Result.failure(IllegalStateException())

        assertTrue(manager.conflictsWithSecondaryCredential("decoy"))
        assertTrue(!manager.conflictsWithSecondaryCredential("other"))
    }
}
