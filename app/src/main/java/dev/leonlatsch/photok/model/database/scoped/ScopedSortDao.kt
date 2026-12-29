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

import dev.leonlatsch.photok.encryption.domain.SessionRepository
import dev.leonlatsch.photok.encryption.domain.models.VaultScope
import dev.leonlatsch.photok.model.database.VaultDatabaseManager
import dev.leonlatsch.photok.sort.data.db.SortDao
import dev.leonlatsch.photok.sort.data.db.model.SortTable
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/**
 * Routes every [SortDao] call to the database of the currently active [VaultScope].
 */
class ScopedSortDao @Inject constructor(
    private val databaseManager: VaultDatabaseManager,
    private val sessionRepository: SessionRepository,
) : SortDao {

    override fun observeSort(album: String?): Flow<SortTable?> = currentDao().observeSort(album)

    override fun getSortForAlbum(album: String?): SortTable? = currentDao().getSortForAlbum(album)

    override fun observeSortsForAlbums(): Flow<List<SortTable>> =
        currentDao().observeSortsForAlbums()

    override suspend fun getAllSorts(): List<SortTable> = currentDao().getAllSorts()

    override suspend fun updateSortFor(sort: SortTable) = currentDao().updateSortFor(sort)

    override suspend fun deleteSortFor(album: String?) = currentDao().deleteSortFor(album)

    override suspend fun deleteAll() = currentDao().deleteAll()

    private fun currentDao(): SortDao {
        val scope = sessionRepository.get()?.scope ?: VaultScope.PRIMARY
        return databaseManager.databaseFor(scope).getSortDao()
    }
}
