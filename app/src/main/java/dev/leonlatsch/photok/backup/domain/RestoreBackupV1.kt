/*
 *   Copyright 2020–2027 Leon Latsch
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

package dev.leonlatsch.photok.backup.domain

import dev.leonlatsch.photok.backup.data.BackupMetaData
import dev.leonlatsch.photok.backup.data.PhotoBackup
import dev.leonlatsch.photok.backup.data.getPhotosInOriginalOrder
import dev.leonlatsch.photok.backup.data.toDomain
import dev.leonlatsch.photok.encryption.domain.crypto.LegacyGcmCryptoEngine
import dev.leonlatsch.photok.encryption.domain.models.Session
import dev.leonlatsch.photok.io.IO
import dev.leonlatsch.photok.io.VaultFileStorage
import dev.leonlatsch.photok.model.database.entity.legacyInternalFileName
import dev.leonlatsch.photok.model.io.CreateThumbnailsUseCase
import dev.leonlatsch.photok.model.repositories.PhotoRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream
import javax.inject.Inject

/**
 * Backup Format V1
 *
 *  A ZIP archive with the following structure:
 *
 *  ┌───────────────────────────────┐
 *  │           backup.zip          │
 *  ├───────────────────────────────┤
 *  │ meta.json                     │
 *  │   {                           │
 *  │     "password": String,       │
 *  │     "photos": [PhotoBackup],  │
 *  │     "createdAt": Long,        │
 *  │     "backupVersion": Int      │
 *  │   }                           │
 *  │                               │
 *  │ <uuid>.photok                 │  ← Encrypted photo/video
 *  │ ...                           │
 *  └───────────────────────────────┘
 *
 * Notes:
 *  - `password` is used to check before decryption.
 *  - Only `photos` are tracked (no albums or albumPhotoRefs).
 *  - Media files are encrypted and stored as `<uuid>.photok`.
 *  - No thumbnails (`.tn`) or video previews (`.vp`) in this version.
 *  - `backupVersion` must equal 1 for this format.
 */
class RestoreBackupV1 @Inject constructor(
    private val legacyGcmCryptoEngine: LegacyGcmCryptoEngine,
    private val photoRepository: PhotoRepository,
    private val createThumbnails: CreateThumbnailsUseCase,
    private val io: IO,
    private val vaultFileStorage: VaultFileStorage,
) {

    fun restore(
        metaData: BackupMetaData.V1,
        stream: ZipInputStream,
        session: Session,
        duplicates: RestoreDuplicates,
    ): Flow<RestoreProgress> = channelFlow {
        val start = System.currentTimeMillis()

        val photosToRestore = metaData.photos.filterNot { duplicates.isSkipped(it.uuid) }

        val failedFiles = mutableListOf<FailedFile>()
        val restoredUuids = mutableSetOf<String>()
        val seenUuids = mutableSetOf<String>()
        val tracker = RestoreProgressTracker(metaData.photos)

        send(tracker.snapshot())

        val photosByEntryName = metaData.photos.associateBy { legacyInternalFileName(it.uuid) }

        var ze = stream.nextEntry

        while (ze != null) {
            val photoBackup = photosByEntryName[ze.name]

            if (photoBackup == null) {
                Timber.i("Skipping dead file in backup: ${ze.name}")
                ze = stream.nextEntry
                continue
            }

            if (duplicates.isSkipped(photoBackup.uuid)) {
                ze = stream.nextEntry // Track skip AFTER actually skipped
                tracker.skipFile(photoBackup)?.let { trySend(it) }
                continue
            }

            seenUuids += photoBackup.uuid

            // Dummy. Used for method that need a photo object
            val dummyPhoto = photoBackup.toDomain()
                .copy(uuid = duplicates.vaultUuid(photoBackup.uuid))

            tracker.startFile(photoBackup)

            val encryptedZipInput =
                legacyGcmCryptoEngine.createDecryptStream(stream, session)
            if (encryptedZipInput == null) {
                Timber.e("Could not open the decrypt stream for zip entry: ${ze.name}")
                failedFiles += FailedFile(photoBackup.fileName, null)
                send(tracker.finishFile())
                ze = stream.nextEntry
                continue
            }

            // V1 needs the whole photo in memory anyway, createThumbnails takes a ByteArray
            val photoBytesOutput = ByteArrayOutputStream()
            val copyResult = io.copy(encryptedZipInput, photoBytesOutput) { chunk ->
                tracker.advance(chunk)?.let { trySend(it) }
            }

            if (copyResult.isFailure) {
                val cause = copyResult.exceptionOrNull()
                Timber.e(cause, "Error restoring zip entry: ${ze.name}")
                failedFiles += FailedFile(photoBackup.fileName, cause)
                send(tracker.finishFile())
                ze = stream.nextEntry
                continue
            }

            val photoBytes = photoBytesOutput.toByteArray()
            val photoBytesInputStream = ByteArrayInputStream(photoBytes)

            val photoFileCreated =
                photoRepository.createPhotoFile(dummyPhoto, photoBytesInputStream) != -1L

            if (!photoFileCreated) {
                Timber.e("Could not create photo file for zip entry: ${ze.name}")
                failedFiles += FailedFile(photoBackup.fileName, null)
                send(tracker.finishFile())
                ze = stream.nextEntry
                continue
            }

            createThumbnails(dummyPhoto, photoBytes)
                .onFailure {
                    Timber.e(it, "Error creating thumbnails for zip entry: ${ze.name}")
                    if (failedFiles.none { failed -> failed.fileName == photoBackup.fileName }) {
                        failedFiles += FailedFile(photoBackup.fileName, it)
                    }
                }

            // The photo itself is on disk. A failed thumbnail is reported but does not cost it
            // its database row.
            restoredUuids += photoBackup.uuid

            send(tracker.finishFile())

            ze = stream.nextEntry
        }

        photosToRestore
            .filter { it.uuid !in seenUuids }
            .forEach {
                Timber.e("Photo listed in meta.json but missing from the archive: ${it.fileName}")
                failedFiles += FailedFile(it.fileName, MissingFromArchive(it.fileName))
            }

        send(tracker.snapshot())

        send(RestoreProgress.Indexing)

        metaData
            .getPhotosInOriginalOrder()
            .filter { it.uuid in restoredUuids }
            .map { it.toDomain().copy(uuid = duplicates.vaultUuid(it.uuid)) }
            .let { photoRepository.insertAll(it) }

        send(
            RestoreProgress.Finished(
                RestoreResult(
                    filesRestored = restoredUuids.size,
                    filesTotal = metaData.photos.size,
                    filesSkipped = metaData.photos.count { duplicates.isSkipped(it.uuid) },
                    albumsRestored = 0,
                    durationMillis = System.currentTimeMillis() - start,
                    failedFiles = failedFiles,
                )
            )
        )
    }.flowOn(Dispatchers.IO)

    /**
     * Deletes the files a canceled [restore] of the same [metaData] and [duplicates] left behind.
     *
     * Derived from the metadata instead of tracked during [restore], so it also works when the
     * restore was never observed to the end. Photos that already have a database row are left
     * alone, the index insert committed for them.
     */
    suspend fun abort(
        metaData: BackupMetaData.V1,
        duplicates: RestoreDuplicates,
    ) = withContext(Dispatchers.IO) {
        val indexedUuids = photoRepository.getAllUuids().toSet()

        metaData.photos
            .asSequence()
            .filterNot { duplicates.isSkipped(it.uuid) }
            .map { it.toDomain().copy(uuid = duplicates.vaultUuid(it.uuid)) }
            .filterNot { it.uuid in indexedUuids }
            .flatMap {
                listOf(
                    it.internalFileName,
                    it.internalVideoPreviewFileName,
                )
            }
            .filter { vaultFileStorage.encryptedFileExists(it) }
            .forEach { vaultFileStorage.deleteEncryptedFile(it) }
    }
}
