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

package dev.leonlatsch.photok.model.database.scoped

import androidx.sqlite.db.SupportSQLiteQuery
import dev.leonlatsch.photok.encryption.domain.SessionRepository
import dev.leonlatsch.photok.encryption.domain.models.VaultScope
import dev.leonlatsch.photok.model.database.VaultDatabaseManager
import dev.leonlatsch.photok.model.database.dao.AlbumDao
import dev.leonlatsch.photok.model.database.entity.AlbumTable
import dev.leonlatsch.photok.model.database.entity.Photo
import dev.leonlatsch.photok.model.database.ref.AlbumPhotoCrossRefTable
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/**
 * Routes every abstract [AlbumDao] call to the database of the currently active [VaultScope].
 * Inherited open methods compose those routed calls.
 */
class ScopedAlbumDao @Inject constructor(
    private val databaseManager: VaultDatabaseManager,
    private val sessionRepository: SessionRepository,
) : AlbumDao() {

    override suspend fun insert(album: AlbumTable): Long = currentDao().insert(album)

    override suspend fun delete(album: AlbumTable): Int = currentDao().delete(album)

    override suspend fun deleteAll() = currentDao().deleteAll()

    override suspend fun getAllAlbums(): List<AlbumTable> = currentDao().getAllAlbums()

    override fun observeAllAlbums(): Flow<List<AlbumTable>> = currentDao().observeAllAlbums()

    override fun observeAlbum(uuid: String): Flow<AlbumTable?> = currentDao().observeAlbum(uuid)

    override suspend fun getAlbum(uuid: String): AlbumTable? = currentDao().getAlbum(uuid)

    override suspend fun getLinkedAtFor(photoUUIDs: List<String>): Map<String, Long> =
        currentDao().getLinkedAtFor(photoUUIDs)

    protected override suspend fun internalLink(photoId: String, albumId: String, linkedAt: Long) {
        currentDao().insert(
            AlbumPhotoCrossRefTable(
                albumUUID = albumId,
                photoUUID = photoId,
                linkedAt = linkedAt,
            )
        )
    }

    override suspend fun updateModifiedAt(uuid: String, modifiedAt: Long) =
        currentDao().updateModifiedAt(uuid, modifiedAt)

    override suspend fun insert(ref: AlbumPhotoCrossRefTable) = currentDao().insert(ref)

    override suspend fun unlink(photoUUIDs: List<String>, albumUUID: String) =
        currentDao().unlink(photoUUIDs, albumUUID)

    override suspend fun unlink(photoUUID: String) = currentDao().unlink(photoUUID)

    override suspend fun unlinkAll() = currentDao().unlinkAll()

    override suspend fun renameAlbum(albumUUID: String, newName: String) =
        currentDao().renameAlbum(albumUUID, newName)

    override suspend fun removeAllPhotosFromAlbum(albumId: String) =
        currentDao().removeAllPhotosFromAlbum(albumId)

    override suspend fun getAllAlbumPhotoRefs(): List<AlbumPhotoCrossRefTable> =
        currentDao().getAllAlbumPhotoRefs()

    override fun observePinnedPhotoUUIDs(albumUUID: String): Flow<List<String>> =
        currentDao().observePinnedPhotoUUIDs(albumUUID)

    override suspend fun updatePinned(photoUUIDs: List<String>, albumUUID: String, pinned: Boolean) =
        currentDao().updatePinned(photoUUIDs, albumUUID, pinned)

    override fun observePhotosForAlbum(query: SupportSQLiteQuery): Flow<List<Photo>> =
        currentDao().observePhotosForAlbum(query)

    override suspend fun getPhotosForAlbum(query: SupportSQLiteQuery): List<Photo> =
        currentDao().getPhotosForAlbum(query)

    private fun currentDao(): AlbumDao {
        val scope = sessionRepository.get()?.scope ?: VaultScope.PRIMARY
        return databaseManager.databaseFor(scope).getAlbumDao()
    }
}
