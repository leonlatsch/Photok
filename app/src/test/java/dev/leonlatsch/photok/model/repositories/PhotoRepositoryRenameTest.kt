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

package dev.leonlatsch.photok.model.repositories

import android.app.Application
import coil.memory.MemoryCache
import dev.leonlatsch.photok.io.IO
import dev.leonlatsch.photok.io.VaultCacheStorage
import dev.leonlatsch.photok.io.VaultFileStorage
import dev.leonlatsch.photok.model.database.dao.AlbumDao
import dev.leonlatsch.photok.model.database.dao.PhotoDao
import dev.leonlatsch.photok.model.database.entity.Photo
import dev.leonlatsch.photok.model.database.entity.PhotoType
import dev.leonlatsch.photok.model.io.CreateThumbnailsUseCase
import dev.leonlatsch.photok.settings.data.Config
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test

class PhotoRepositoryRenameTest {

    private val photoDao: PhotoDao = mockk()
    private val albumDao: AlbumDao = mockk()
    private val vaultFileStorage: VaultFileStorage = mockk()
    private val vaultCacheStorage: VaultCacheStorage = mockk()
    private val createThumbnailsUseCase: CreateThumbnailsUseCase = mockk()
    private val app: Application = mockk()
    private val config: Config = mockk()
    private val io: IO = mockk()
    private val memoryCache: MemoryCache = mockk()

    private val repository = PhotoRepository(
        photoDao,
        albumDao,
        vaultFileStorage,
        vaultCacheStorage,
        createThumbnailsUseCase,
        app,
        config,
        io,
        memoryCache,
    )

    private val photo = Photo(
        fileName = "my_photo",
        importedAt = 1000L,
        type = PhotoType.PNG,
        size = 1L,
        lastModified = 1000L,
    )

    @Before
    fun stubUpdateFileName() {
        coEvery { photoDao.updateFileName(any(), any()) } returns Unit
    }

    @Test
    fun `rename persists name with extension`() = runTest {
        repository.rename(photo, baseName = "NEW_Photo")

        coVerify { photoDao.updateFileName(photo.uuid, "NEW_Photo.png") }
    }

    @Test
    fun `rename trims surrounding whitespace`() = runTest {
        repository.rename(photo, baseName = "  new_photo  ")

        coVerify { photoDao.updateFileName(photo.uuid, "new_photo.png") }
    }

    @Test
    fun `rename preserves spaces and non ascii characters`() = runTest {
        repository.rename(photo, baseName = "Mein Foto äöü 照片")

        coVerify { photoDao.updateFileName(photo.uuid, "Mein Foto äöü 照片.png") }
    }

    @Test
    fun `rename truncates base name so full name stays within max length`() = runTest {
        val longBaseName = "a".repeat(Photo.MAX_FILENAME_LENGTH)

        repository.rename(photo, baseName = longBaseName)

        val expectedBaseName = "a".repeat(Photo.MAX_FILENAME_LENGTH - ".png".length)
        coVerify { photoDao.updateFileName(photo.uuid, "$expectedBaseName.png") }
    }
}
