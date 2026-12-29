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

package dev.leonlatsch.photok.model.database

import android.content.Context
import androidx.room.Room
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.leonlatsch.photok.encryption.domain.models.VaultScope
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Provides the Room database for a [VaultScope].
 *
 * PRIMARY uses the existing injected database file (`photok.db`) with its original schema and
 * migrations. Secondary scopes use separate database files built lazily with the same schema.
 */
@Singleton
class VaultDatabaseManager @Inject constructor(
    @ApplicationContext private val app: Context,
    private val primaryDatabase: PhotokDatabase,
) {

    private val lock = Any()
    private val secondaryDatabases = mutableMapOf<VaultScope, PhotokDatabase>()

    fun databaseFor(scope: VaultScope): PhotokDatabase {
        if (scope == VaultScope.PRIMARY) return primaryDatabase

        return synchronized(lock) {
            secondaryDatabases[scope] ?: Room.databaseBuilder(
                app,
                PhotokDatabase::class.java,
                databaseName(scope),
            ).build().also { secondaryDatabases[scope] = it }
        }
    }

    fun close(scope: VaultScope) {
        if (scope == VaultScope.PRIMARY) {
            Timber.w("Refusing to close primary vault database through VaultDatabaseManager")
            return
        }

        synchronized(lock) {
            secondaryDatabases.remove(scope)?.close()
        }
    }

    fun delete(scope: VaultScope) {
        if (scope == VaultScope.PRIMARY) {
            Timber.w("Refusing to delete primary vault database")
            return
        }

        synchronized(lock) {
            secondaryDatabases.remove(scope)?.close()
            app.deleteDatabase(databaseName(scope))
        }
    }

    private fun databaseName(scope: VaultScope): String = when (scope) {
        VaultScope.PRIMARY -> DATABASE_NAME
        VaultScope.DECOY -> "photok_decoy.db"
        VaultScope.POISON -> "photok_poison.db"
    }
}
