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

package dev.leonlatsch.photok.io

import android.content.Context
import dev.leonlatsch.photok.encryption.domain.models.VaultScope
import java.io.File

/**
 * Storage roots for each [VaultScope].
 *
 * PRIMARY keeps the exact legacy roots (filesDir / cacheDir) so existing vaults are untouched.
 * Secondary scopes live in isolated `vaults/<scope>` subdirectories.
 */
object VaultStoragePaths {

    fun filesDir(app: Context, scope: VaultScope): File = scopeDir(app.filesDir, scope)

    fun cacheDir(app: Context, scope: VaultScope): File = scopeDir(app.cacheDir, scope)

    private fun scopeDir(base: File, scope: VaultScope): File = when (scope) {
        VaultScope.PRIMARY -> base
        VaultScope.DECOY, VaultScope.POISON -> File(base, "vaults/${scope.key}")
    }
}
