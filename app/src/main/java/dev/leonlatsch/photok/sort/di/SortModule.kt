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

package dev.leonlatsch.photok.sort.di

import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.leonlatsch.photok.encryption.domain.SessionRepository
import dev.leonlatsch.photok.model.database.VaultDatabaseManager
import dev.leonlatsch.photok.model.database.scoped.ScopedSortDao
import dev.leonlatsch.photok.sort.data.SortRepositoryImpl
import dev.leonlatsch.photok.sort.data.db.SortDao
import dev.leonlatsch.photok.sort.domain.SortRepository

@Module
@InstallIn(SingletonComponent::class)
class SortModule {

    @Provides
    fun provideSortDao(
        databaseManager: VaultDatabaseManager,
        sessionRepository: SessionRepository,
    ): SortDao = ScopedSortDao(databaseManager, sessionRepository)
}

@Module
@InstallIn(SingletonComponent::class)
interface SortBindingModule {

    @Binds
    fun bindSortRepository(impl: SortRepositoryImpl): SortRepository
}
