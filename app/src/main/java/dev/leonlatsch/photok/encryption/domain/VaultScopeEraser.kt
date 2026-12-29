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

import androidx.room.withTransaction
import dev.leonlatsch.photok.encryption.domain.models.VaultScope
import dev.leonlatsch.photok.io.VaultCacheStorage
import dev.leonlatsch.photok.io.VaultFileStorage
import dev.leonlatsch.photok.model.database.VaultDatabaseManager
import dev.leonlatsch.photok.model.io.ThumbnailFiles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * Erases the content (photos, albums, sort config, encrypted files and thumbnails) of one scope.
 *
 * The scope's database file and VaultProtection rows are kept; removing protections is handled by
 * [ResetVaultUseCase] / scope lifecycle callers.
 */
class VaultScopeEraser @Inject constructor(
    private val databaseManager: VaultDatabaseManager,
    private val vaultFileStorage: VaultFileStorage,
    private val vaultCacheStorage: VaultCacheStorage,
) {

    suspend fun eraseContent(scope: VaultScope) = withContext(Dispatchers.IO) {
        val database = databaseManager.databaseFor(scope)
        val photos = database.getPhotoDao().findAllPhotosByImportDateDesc()

        for (photo in photos) {
            vaultFileStorage.deleteEncryptedFile(photo.internalFileName, scope)
            if (photo.type.isVideo) {
                vaultFileStorage.deleteEncryptedFile(photo.internalVideoPreviewFileName, scope)
            }
        }

        vaultCacheStorage.deleteDir(ThumbnailFiles.DIR, scope)

        if (scope != VaultScope.PRIMARY) {
            vaultCacheStorage.deleteDir("", scope)
            vaultFileStorage.deleteAllFiles(scope)
        }

        database.withTransaction {
            val albumDao = database.getAlbumDao()
            albumDao.unlinkAll()
            albumDao.deleteAll()
            database.getPhotoDao().deleteAll()
            database.getSortDao().deleteAll()
        }
    }
}
