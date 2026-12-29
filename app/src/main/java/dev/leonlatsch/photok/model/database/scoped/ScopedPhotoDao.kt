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
import dev.leonlatsch.photok.model.database.dao.PhotoDao
import dev.leonlatsch.photok.model.database.entity.Photo
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/**
 * Routes every [PhotoDao] call to the database of the currently active [VaultScope].
 */
class ScopedPhotoDao @Inject constructor(
    private val databaseManager: VaultDatabaseManager,
    private val sessionRepository: SessionRepository,
) : PhotoDao {

    override suspend fun insert(photo: Photo): Long = currentDao().insert(photo)

    override suspend fun insertAll(photos: List<Photo>) = currentDao().insertAll(photos)

    override suspend fun delete(photo: Photo): Int = currentDao().delete(photo)

    override suspend fun deleteAll() = currentDao().deleteAll()

    override suspend fun get(uuid: String): Photo = currentDao().get(uuid)

    override suspend fun get(uuids: List<String>): List<Photo> = currentDao().get(uuids)

    override suspend fun findAllPhotosByImportDateDesc(): List<Photo> =
        currentDao().findAllPhotosByImportDateDesc()

    override fun observeAll(): Flow<List<Photo>> = currentDao().observeAll()

    override suspend fun countAll(): Int = currentDao().countAll()

    override fun observeCount(): Flow<Int> = currentDao().observeCount()

    override suspend fun getAllUuids(): List<String> = currentDao().getAllUuids()

    override fun observeAll(query: SupportSQLiteQuery): Flow<List<Photo>> =
        currentDao().observeAll(query)

    private fun currentDao(): PhotoDao {
        val scope = sessionRepository.get()?.scope ?: VaultScope.PRIMARY
        return databaseManager.databaseFor(scope).getPhotoDao()
    }
}
