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

package dev.leonlatsch.photok.model.repositories

import dev.leonlatsch.photok.encryption.domain.SessionRepository
import dev.leonlatsch.photok.io.VaultFileStorage
import dev.leonlatsch.photok.model.database.entity.LEGACY_PHOTOK_FILE_EXTENSION
import dev.leonlatsch.photok.model.database.entity.PHOTOK_FILE_EXTENSION
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

class CleanupDeadFilesUseCase @Inject constructor(
    private val photoRepository: PhotoRepository,
    private val vaultFileStorage: VaultFileStorage,
    private val sessionRepository: SessionRepository,
    private val appScope: CoroutineScope,
) {

    operator fun invoke() {
        appScope.launch(Dispatchers.IO) {
            val session = sessionRepository.get() ?: return@launch
            val existingUuids = photoRepository.findAllPhotosByImportDateDesc()
                .mapTo(HashSet()) { it.uuid }

            // Abort if the active vault changed while querying, to never delete another scope's files.
            if (sessionRepository.get() != session) return@launch

            val allFiles = vaultFileStorage.listFiles(session.scope).filter {
                val isLegacyVaultFile = it.contains(LEGACY_PHOTOK_FILE_EXTENSION)
                val isVaultFile = it.contains(PHOTOK_FILE_EXTENSION)

                isLegacyVaultFile || isVaultFile
            }

            for (file in allFiles) {
                val uuid = file.substringBefore(".")

                if (uuid !in existingUuids) {
                    if (sessionRepository.get() != session) return@launch
                    Timber.i("Deleting dead file: $file")
                    vaultFileStorage.deleteEncryptedFile(file, session.scope)
                }
            }
        }
    }
}