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

package dev.leonlatsch.photok.model.repositories

import android.net.Uri
import dev.leonlatsch.photok.io.IO
import dev.leonlatsch.photok.io.VaultCacheStorage
import dev.leonlatsch.photok.io.VaultFileStorage
import dev.leonlatsch.photok.model.database.dao.AlbumDao
import dev.leonlatsch.photok.model.database.dao.PhotoDao
import dev.leonlatsch.photok.model.database.entity.Photo
import dev.leonlatsch.photok.model.database.entity.PhotoType
import dev.leonlatsch.photok.model.database.entity.internalFileName
import dev.leonlatsch.photok.settings.data.Config
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import javax.crypto.CipherInputStream
import javax.crypto.CipherOutputStream
import javax.crypto.NullCipher

@RunWith(RobolectricTestRunner::class)
class PhotoRepositoryStreamsTest {

    private val target = Uri.parse("content://test/export")
    private val photo = Photo(
        fileName = "holiday.jpg",
        importedAt = 0,
        type = PhotoType.JPEG,
        size = 0,
        lastModified = null,
        uuid = "uuid-holiday",
    )
    private val content = ByteArray(10_000) { it.toByte() }

    private val mockPhotoDao = mockk<PhotoDao>(relaxed = true)
    private val mockVaultFileStorage = mockk<VaultFileStorage>(relaxed = true)
    private val mockConfig = mockk<Config>()
    private val mockIO = mockk<IO>()

    private lateinit var repository: PhotoRepository

    @Before
    fun setup() {
        every { mockConfig.deleteExportedFiles } returns true
        every { mockVaultFileStorage.openEncryptedInput(photo.internalFileName) } answers {
            CipherInputStream(ByteArrayInputStream(content), NullCipher())
        }
        coEvery { mockPhotoDao.delete(photo) } returns 1

        repository = PhotoRepository(
            photoDao = mockPhotoDao,
            albumDao = mockk(relaxed = true),
            vaultFileStorage = mockVaultFileStorage,
            vaultCacheStorage = mockk<VaultCacheStorage>(relaxed = true),
            createThumbnail = mockk(relaxed = true),
            app = RuntimeEnvironment.getApplication(),
            config = mockConfig,
            io = mockIO,
            encryptedImageMemoryCache = mockk(relaxed = true),
        )
    }

    @Test
    fun `import writes and closes the vault file before it returns`() {
        val destination = TrackingOutputStream()
        every { mockVaultFileStorage.openEncryptedOutput(photo.internalFileName) } returns
            CipherOutputStream(destination, NullCipher())

        val length = repository.createPhotoFile(photo, ByteArrayInputStream(content))

        assertEquals(content.size.toLong(), length)
        assertTrue(destination.closed)
        assertArrayEquals(content, destination.toByteArray())
    }

    @Test
    fun `import fails when the vault file can not be closed`() {
        every { mockVaultFileStorage.openEncryptedOutput(photo.internalFileName) } returns
            CipherOutputStream(TrackingOutputStream(failOnClose = true), NullCipher())

        val length = repository.createPhotoFile(photo, ByteArrayInputStream(content))

        assertEquals(-1L, length)
    }

    @Test
    fun `export deletes the photo only after the exported file is closed`() = runTest {
        val output = TrackingOutputStream()
        every { mockIO.openFileOutput(any(), photo.fileName, photo.type.mimeType, target) } returns output
        coEvery { mockPhotoDao.delete(photo) } answers {
            assertTrue("The vault copy was deleted before the export was closed", output.closed)
            1
        }

        val exported = repository.exportPhoto(photo, target)

        assertTrue(exported)
        assertArrayEquals(content, output.toByteArray())
        coVerify { mockPhotoDao.delete(photo) }
    }

    @Test
    fun `export keeps the photo when the exported file can not be closed`() = runTest {
        every { mockIO.openFileOutput(any(), photo.fileName, photo.type.mimeType, target) } returns
            TrackingOutputStream(failOnClose = true)

        val exported = repository.exportPhoto(photo, target)

        assertFalse(exported)
        coVerify(exactly = 0) { mockPhotoDao.delete(any()) }
    }

    private class TrackingOutputStream(
        private val failOnClose: Boolean = false,
    ) : ByteArrayOutputStream() {
        var closed = false
            private set

        override fun close() {
            if (failOnClose) throw IOException("No space left on device")
            closed = true
        }
    }
}
