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
import android.net.Uri
import coil.memory.MemoryCache
import dev.leonlatsch.photok.io.IO
import dev.leonlatsch.photok.io.VaultCacheStorage
import dev.leonlatsch.photok.io.VaultFileStorage
import dev.leonlatsch.photok.model.database.dao.AlbumDao
import dev.leonlatsch.photok.model.database.dao.PhotoDao
import dev.leonlatsch.photok.model.database.entity.Photo
import dev.leonlatsch.photok.model.database.entity.PhotoType
import dev.leonlatsch.photok.model.database.entity.dotFileExtension
import dev.leonlatsch.photok.model.domain.PhotoNameValidator
import dev.leonlatsch.photok.model.io.CreateThumbnailsUseCase
import dev.leonlatsch.photok.model.io.ThumbnailFiles
import dev.leonlatsch.photok.other.extensions.empty
import dev.leonlatsch.photok.other.extensions.lazyClose
import dev.leonlatsch.photok.other.getMetadataFor
import dev.leonlatsch.photok.settings.data.Config
import dev.leonlatsch.photok.sort.domain.Sort
import dev.leonlatsch.photok.transcoding.compose.model.EncryptedImageRequestData
import dev.leonlatsch.photok.transcoding.di.EncryptedImageMemoryCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.security.SecureRandom
import java.util.UUID
import javax.inject.Inject
import kotlin.coroutines.resume


sealed interface PhotoRenameResult {
    data object Success : PhotoRenameResult
    data object InvalidName : PhotoRenameResult
    data object DuplicateName : PhotoRenameResult
}

/**
 * Repository for [Photo].
 * Uses [PhotoDao] and accesses the filesystem to read and write encrypted photos.
 *
 * @since 1.0.0
 * @author Leon Latsch
 */
class PhotoRepository @Inject constructor(
    private val photoDao: PhotoDao,
    private val albumDao: AlbumDao,
    private val vaultFileStorage: VaultFileStorage,
    private val vaultCacheStorage: VaultCacheStorage,
    private val createThumbnail: CreateThumbnailsUseCase,
    private val app: Application,
    private val config: Config,
    private val io: IO,
    @EncryptedImageMemoryCache private val encryptedImageMemoryCache: MemoryCache,
) {

    // region DATABASE

    /**
     * @see PhotoDao.insert
     */
    suspend fun insert(photo: Photo) = photoDao.insert(photo.withCappedFileName())

    suspend fun insertAll(photos: List<Photo>) = photoDao.insertAll(
        photos.map { it.withCappedFileName() }
    )

    /**
     * @see PhotoDao.delete
     */
    private suspend fun delete(photo: Photo) = photoDao.delete(photo)

    /**
     * @see PhotoDao.deleteAll
     */
    suspend fun deleteAll() = photoDao.deleteAll()

    suspend fun get(uuid: String) = photoDao.get(uuid)

    suspend fun get(uuids: List<String>): List<Photo> {
        val photos = mutableListOf<Photo>()

        uuids.chunked(900).forEach {
            photos.addAll(photoDao.get(it))
        }

        return photos
    }

    /**
     * @see PhotoDao.findAllPhotosByImportDateDesc
     */
    suspend fun findAllPhotosByImportDateDesc() = photoDao.findAllPhotosByImportDateDesc()

    fun observeAll(sort: Sort) = photoDao.observeAllSorted(sort)

    /**
     * @see PhotoDao.countAll
     */
    suspend fun countAll() = photoDao.countAll()

    fun observeCount() = photoDao.observeCount()

    suspend fun getAllUuids() = photoDao.getAllUuids()

    suspend fun rename(photo: Photo, baseName: String): PhotoRenameResult {
        val base = PhotoNameValidator.sanitizeBaseName(baseName)
        if (!PhotoNameValidator.isValidBaseName(base)) {
            return PhotoRenameResult.InvalidName
        }

        val extension = photo.type.dotFileExtension
        val newFileName = (base + extension)
            .take(Photo.MAX_FILENAME_LENGTH)

        if (photoDao.countByFileNameIgnoreCase(newFileName, photo.uuid, photo.type) > 0) {
            return PhotoRenameResult.DuplicateName
        }

        photoDao.updateFileName(photo.uuid, newFileName)
        return PhotoRenameResult.Success
    }

    suspend fun suggestUniqueBaseName(photoType: PhotoType): String {
        val extension = photoType.dotFileExtension
        while (true) {
            val candidate = randomBaseName()
            if (photoDao.countByFileNameIgnoreCase(candidate + extension, "", photoType) == 0) {
                return candidate
            }
        }
    }

    private fun randomBaseName(): String {
        val alphabet = RENAME_ALPHABET
        val random = SecureRandom()

        return buildString(RENAME_LENGTH) {
            repeat(RENAME_LENGTH) {
                append(alphabet[random.nextInt(alphabet.length)])
            }
        }
    }

    // endregion

    // region IO

    // region WRITE

    /**
     * Import a photo from a url.
     *
     * Collects meta data and calls [safeCreatePhoto].
     * Returns re created uuid
     */
    suspend fun safeImportPhoto(sourceUri: Uri, importSource: ImportSource): String {
        val metaData = app.contentResolver.getMetadataFor(sourceUri)

        val type = PhotoType.fromMimeType(metaData.mimeType)
        if (type == PhotoType.UNDEFINED) return String.empty


        val inputStream = io.openFileInput(sourceUri)
        val photo = Photo(
            fileName = metaData.fileName ?: UUID.randomUUID().toString(),
            importedAt = System.currentTimeMillis(),
            lastModified = metaData.lastModified,
            type = type,
            size = metaData.size ?: 0,
        )

        val created = safeCreatePhoto(photo, inputStream, sourceUri)
        inputStream?.lazyClose()

        if (!created) {
            return String.empty
        }

        if (!config.deleteImportedFiles || importSource == ImportSource.Share) {
            return photo.uuid
        }

        val deleted = io.deleteFile(sourceUri)
        return if (deleted == true) photo.uuid else String.empty
    }

    /**
     * Import a photo from a [file] in app internal storage.
     *
     * Encrypts the file into the vault and creates thumbnails.
     * Does not modify or delete [file].
     *
     * @return the created uuid, or [String.empty] on failure
     */
    suspend fun safeImportPhotoFile(file: File, fileName: String, type: PhotoType): String {
        val photo = Photo(
            fileName = fileName,
            importedAt = System.currentTimeMillis(),
            lastModified = file.lastModified(),
            type = type,
            size = file.length(),
        )

        val inputStream = try {
            file.inputStream()
        } catch (e: IOException) {
            Timber.e("Error opening file for import: $e")
            return String.empty
        }

        val created = safeCreatePhoto(photo, inputStream, file)
        inputStream.lazyClose()

        return if (created) photo.uuid else String.empty
    }

    /**
     * Writes and encrypts the [source] into internal storage.
     * Saves the [photo] afterwords.
     * It is up to the caller to close the [source].
     * Does create a thumbnail, IF [thumbnailSource] is specified.
     * [thumbnailSource] may be anything coil can load, e.g. a system [Uri] or a [File].
     *
     * @return true, if everything worked
     */
    private suspend fun safeCreatePhoto(
        photo: Photo,
        source: InputStream?,
        thumbnailSource: Any? = null
    ): Boolean {
        val fileLen = createPhotoFile(photo, source)
        var success = fileLen != -1L

        if (success) {
            photo.size = fileLen

            if (thumbnailSource != null) {
                createThumbnail(photo, thumbnailSource)
            }

            val photoId = insert(photo)
            success = photoId != -1L
        }

        if (!success) {
            deleteInternalPhotoData(photo)
        }

        return success
    }

    /**
     * Create the internal file for a photo.
     */
    fun createPhotoFile(photo: Photo, source: InputStream?): Long {
        try {
            val encryptedDestination = vaultFileStorage.openEncryptedOutput(photo.internalFileName)

            source ?: return -1L
            encryptedDestination ?: return -1L

            val fileLen = source.copyTo(encryptedDestination)
            encryptedDestination.lazyClose()

            return fileLen
        } catch (e: IOException) {
            Timber.e("Error while writing file: $e")
            return -1L
        }
    }

    // endregion

    // region DELETE

    /**
     * Delete a photo from the filesystem. On success, delete it in the database.
     *
     * @return true, if the photo was successfully deleted on disk and in db.
     */
    suspend fun safeDeletePhoto(photo: Photo): Boolean {
        val deletedElements = delete(photo)
        val success = deletedElements != -1

        if (success) {
            deleteInternalPhotoData(photo)
            albumDao.unlink(photo.uuid)
        }

        return success
    }

    /**
     * Delete a photos bytes, video preview and thumbnail on the filesystem.
     *
     * @param photo the photo to delete
     *
     * @return true, if photo and video preview could be deleted
     */
    fun deleteInternalPhotoData(photo: Photo): Boolean {
        vaultCacheStorage.deleteEncryptedFile(ThumbnailFiles.path(photo.uuid))
        removeThumbnailFromMemoryCache(photo)

        return vaultFileStorage.deleteEncryptedFile(photo.internalFileName)
                && (!photo.type.isVideo || vaultFileStorage.deleteEncryptedFile(photo.internalVideoPreviewFileName))
    }


    private fun removeThumbnailFromMemoryCache(photo: Photo) {
        val key = EncryptedImageRequestData.Thumbnail(photo.uuid, photo.type).memoryCacheKey
        encryptedImageMemoryCache.keys
            .filter { it.key == key }
            .forEach { encryptedImageMemoryCache.remove(it) }
    }

    // endregion

    // region EXPORT

    /**
     * Export a photo to a specific directory.
     *
     * @param photo The Photo to be saved
     */
    suspend fun exportPhoto(photo: Photo, target: Uri): Boolean = withContext(Dispatchers.IO) {
        try {
            val inputStream =
                vaultFileStorage.openEncryptedInput(photo.internalFileName)
            inputStream ?: return@withContext false

            val outputStream = createExternalOutputStream(photo, target)
            outputStream ?: return@withContext false

            val wrote = suspendCancellableCoroutine { continuation ->
                val wrote = inputStream.copyTo(outputStream)
                continuation.resume(wrote)
            }

            outputStream.lazyClose()

            var deleted = true
            if (config.deleteExportedFiles) {
                deleted = safeDeletePhoto(photo)
            }

            wrote != -1L && deleted
        } catch (e: IOException) {
            Timber.d("Error exporting file: ${photo.fileName} $e")
            false
        }
    }

    private fun createExternalOutputStream(photo: Photo, uri: Uri): OutputStream? {
        val fileName = photo.fileName
        val mimeType = photo.type.mimeType

        return io.openFileOutput(
            app.contentResolver,
            fileName,
            mimeType,
            uri,
        )
    }

    // endregion
    // endregion
}

private fun Photo.withCappedFileName() = copy(fileName = fileName.take(Photo.MAX_FILENAME_LENGTH))

private const val RENAME_ALPHABET = "abcdefghijklmnopqrstuvwxyz0123456789-_"
private const val RENAME_LENGTH = 8