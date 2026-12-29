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

import dev.leonlatsch.photok.encryption.domain.models.VaultScope
import dev.leonlatsch.photok.encryption.domain.models.VaultSession
import dev.leonlatsch.photok.io.VaultCacheStorage
import dev.leonlatsch.photok.io.VaultFileStorage
import dev.leonlatsch.photok.model.database.VaultDatabaseManager
import dev.leonlatsch.photok.model.database.entity.Photo
import dev.leonlatsch.photok.model.io.ThumbnailFiles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID
import javax.inject.Inject

class DecoyPhotoLimitException : IllegalStateException("Maximum number of decoy photos reached")

/**
 * Manages the independent decoy photo copies stored in the POISON scope.
 *
 * Photos are decrypted with the active primary VMK and re-encrypted with the poison scope VMK.
 * Deleting the original from the primary vault never touches the poison copy.
 */
class PoisonDecoyPhotoManager @Inject constructor(
    private val databaseManager: VaultDatabaseManager,
    private val vaultFileStorage: VaultFileStorage,
    private val vaultCacheStorage: VaultCacheStorage,
    private val sessionRepository: SessionRepository,
    private val scopeVaultManager: ScopeVaultManager,
    private val scopeEraser: VaultScopeEraser,
) {

    suspend fun listDecoyPhotos(): List<Photo> = withContext(Dispatchers.IO) {
        runCatching {
            databaseManager.databaseFor(VaultScope.POISON)
                .getPhotoDao()
                .findAllPhotosByImportDateDesc()
        }.getOrDefault(emptyList())
    }

    suspend fun addDecoyPhoto(source: Photo): Result<Photo> = withContext(Dispatchers.IO) {
        runCatching {
            val primarySession = sessionRepository.get()
            require(primarySession != null && primarySession.scope == VaultScope.PRIMARY) {
                "Decoy photos can only be managed from the primary vault"
            }
            val poisonSession = scopeVaultManager.sessionForScope(VaultScope.POISON).getOrThrow()
            val poisonDao = databaseManager.databaseFor(VaultScope.POISON).getPhotoDao()

            if (poisonDao.countAll() >= MAX_DECOY_PHOTOS) {
                throw DecoyPhotoLimitException()
            }

            val copy = source.copy(uuid = UUID.randomUUID().toString())
            try {
                copyEncryptedFile(
                    sourceName = source.internalFileName,
                    targetName = copy.internalFileName,
                    source = primarySession,
                    target = poisonSession,
                )
                if (source.type.isVideo) {
                    if (vaultFileStorage.encryptedFileExists(source.internalVideoPreviewFileName, VaultScope.PRIMARY)) {
                        copyEncryptedFile(
                            sourceName = source.internalVideoPreviewFileName,
                            targetName = copy.internalVideoPreviewFileName,
                            source = primarySession,
                            target = poisonSession,
                        )
                    }
                }
                poisonDao.insert(copy)
                copy
            } catch (e: Exception) {
                vaultFileStorage.deleteEncryptedFile(copy.internalFileName, VaultScope.POISON)
                vaultFileStorage.deleteEncryptedFile(copy.internalVideoPreviewFileName, VaultScope.POISON)
                throw e
            }
        }
    }

    suspend fun removeDecoyPhoto(photo: Photo): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            requirePrimarySession()
            val poisonDao = databaseManager.databaseFor(VaultScope.POISON).getPhotoDao()
            vaultFileStorage.deleteEncryptedFile(photo.internalFileName, VaultScope.POISON)
            vaultFileStorage.deleteEncryptedFile(photo.internalVideoPreviewFileName, VaultScope.POISON)
            vaultCacheStorage.deleteEncryptedFile(ThumbnailFiles.path(photo.uuid), VaultScope.POISON)
            poisonDao.delete(photo)
            Unit
        }
    }

    suspend fun clearDecoyPhotos() = withContext(Dispatchers.IO) {
        requirePrimarySession()
        scopeEraser.eraseContent(VaultScope.POISON)
    }

    private fun requirePrimarySession() {
        val session = sessionRepository.get()
        require(session != null && session.scope == VaultScope.PRIMARY) {
            "Decoy photos can only be managed from the primary vault"
        }
    }

    private fun copyEncryptedFile(
        sourceName: String,
        targetName: String,
        source: VaultSession,
        target: VaultSession,
    ) {
        val input = vaultFileStorage.openEncryptedInput(sourceName, source)
            ?: error("Could not open source file")
        val output = try {
            vaultFileStorage.openEncryptedOutput(targetName, target)
                ?: error("Could not open target file")
        } catch (e: Exception) {
            input.close()
            throw e
        }

        input.use { inputStream ->
            output.use { outputStream ->
                inputStream.copyTo(outputStream)
            }
        }
    }

    companion object {
        const val MAX_DECOY_PHOTOS = 10
    }
}
