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

package dev.leonlatsch.photok.encryption.data

import dev.leonlatsch.photok.encryption.domain.VaultProtectionRepository
import dev.leonlatsch.photok.encryption.domain.models.VaultProtection
import dev.leonlatsch.photok.encryption.domain.models.VaultProtectionType
import dev.leonlatsch.photok.encryption.domain.models.VaultScope
import dev.leonlatsch.photok.model.database.VaultDatabaseManager
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.withContext
import javax.inject.Inject

class VaultProtectionRepositoryImpl @Inject constructor(
    private val databaseManager: VaultDatabaseManager,
) : VaultProtectionRepository {

    override suspend fun getProtection(type: VaultProtectionType): VaultProtection? =
        getProtection(type, VaultScope.PRIMARY)

    override suspend fun getProtection(
        type: VaultProtectionType,
        scope: VaultScope,
    ): VaultProtection? = withContext(IO) {
        daoFor(scope).getVaultProtection(type)?.toDomain()
    }

    override suspend fun createProtection(protection: VaultProtection) =
        createProtection(protection, VaultScope.PRIMARY)

    override suspend fun createProtection(
        protection: VaultProtection,
        scope: VaultScope,
    ) = withContext(IO) {
        daoFor(scope).insert(protection.toData())
    }

    override suspend fun removeProtection(type: VaultProtectionType) =
        removeProtection(type, VaultScope.PRIMARY)

    override suspend fun removeProtection(
        type: VaultProtectionType,
        scope: VaultScope,
    ) = withContext(IO) {
        daoFor(scope).delete(type)
    }

    override suspend fun updateProtection(protection: VaultProtection) =
        updateProtection(protection, VaultScope.PRIMARY)

    override suspend fun updateProtection(
        protection: VaultProtection,
        scope: VaultScope,
    ) = withContext(IO) {
        daoFor(scope).update(protection.toData())
    }

    private fun daoFor(scope: VaultScope) =
        databaseManager.databaseFor(scope).getVaultProtectionDao()
}
