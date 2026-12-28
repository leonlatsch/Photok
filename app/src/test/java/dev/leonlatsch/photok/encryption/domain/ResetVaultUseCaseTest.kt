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
import dev.leonlatsch.photok.gallery.albums.domain.AlbumRepository
import dev.leonlatsch.photok.io.VaultCacheStorage
import dev.leonlatsch.photok.model.io.ThumbnailFiles
import dev.leonlatsch.photok.model.repositories.PhotoRepository
import dev.leonlatsch.photok.settings.data.Config
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.coVerifyOrder
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ResetVaultUseCaseTest {

    private val photoRepository = mockk<PhotoRepository>(relaxed = true)
    private val albumRepository = mockk<AlbumRepository>(relaxed = true)
    private val vaultService = mockk<VaultService>(relaxed = true)
    private val config = mockk<Config>(relaxed = true)
    private val sessionRepository = mockk<SessionRepository>(relaxed = true)
    private val vaultCacheStorage = mockk<VaultCacheStorage>(relaxed = true)
    private val poisonPinService = mockk<PoisonPinService>(relaxed = true)

    private val resetVaultUseCase = ResetVaultUseCase(
        photoRepository = photoRepository,
        albumRepository = albumRepository,
        vaultService = vaultService,
        config = config,
        sessionRepository = sessionRepository,
        vaultCacheStorage = vaultCacheStorage,
        poisonPinService = poisonPinService,
    )

    @Before
    fun setup() {
        coEvery { photoRepository.findAllPhotosByImportDateDesc() } returns emptyList()
        coEvery { poisonPinService.clearPin() } returns Unit
    }

    @Test
    fun `reset clears poison pin along with vault data and protections`() = runTest {
        resetVaultUseCase()

        coVerifyOrder {
            vaultCacheStorage.deleteDir(ThumbnailFiles.DIR)
            photoRepository.deleteAll()
            albumRepository.deleteAll()
            albumRepository.unlinkAll()
            vaultService.reset(VaultProtectionType.Password)
            vaultService.reset(VaultProtectionType.Biometric)
            vaultService.reset(VaultProtectionType.RecoveryPhrase)
            poisonPinService.clearPin()
            sessionRepository.reset()
        }
    }
}
