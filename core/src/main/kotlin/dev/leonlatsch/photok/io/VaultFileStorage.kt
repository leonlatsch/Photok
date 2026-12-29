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

import android.app.Application
import dev.leonlatsch.photok.encryption.domain.SessionRepository
import dev.leonlatsch.photok.encryption.domain.crypto.CryptoEngine
import dev.leonlatsch.photok.encryption.domain.models.VaultScope
import dev.leonlatsch.photok.encryption.domain.models.VaultSession
import timber.log.Timber
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import javax.crypto.CipherInputStream
import javax.crypto.CipherOutputStream
import javax.inject.Inject

/**
 * Encrypted files in the app's files dir. This is the vault itself.
 *
 * PRIMARY lives directly in `filesDir`; secondary scopes live in isolated subdirectories.
 */
class VaultFileStorage @Inject constructor(
    private val sessionRepository: SessionRepository,
    private val cryptoEngine: CryptoEngine,
    private val app: Application,
) : EncryptedStorage {

    override fun openEncryptedInput(fileName: String): CipherInputStream? = try {
        val session = requireNotNull(sessionRepository.get())
        openEncryptedInput(fileName, session)
    } catch (e: Exception) {
        Timber.e(e)
        null
    }

    fun openEncryptedInput(fileName: String, session: VaultSession): CipherInputStream? = try {
        val input = FileInputStream(fileFor(fileName, session.scope))
        cryptoEngine.createDecryptStream(input, session)
    } catch (e: Exception) {
        Timber.e(e)
        null
    }

    override fun openEncryptedOutput(fileName: String): CipherOutputStream? = try {
        val session = requireNotNull(sessionRepository.get())
        openEncryptedOutput(fileName, session)
    } catch (e: Exception) {
        Timber.e(e)
        null
    }

    fun openEncryptedOutput(fileName: String, session: VaultSession): CipherOutputStream? = try {
        val file = fileFor(fileName, session.scope)
        file.parentFile?.mkdirs()
        val output = FileOutputStream(file)
        cryptoEngine.createEncryptStream(output, session)
    } catch (e: Exception) {
        Timber.e(e)
        null
    }

    override fun deleteEncryptedFile(fileName: String): Boolean =
        deleteEncryptedFile(fileName, activeScope())

    fun deleteEncryptedFile(fileName: String, scope: VaultScope): Boolean {
        val success = try {
            fileFor(fileName, scope).delete()
        } catch (e: Exception) {
            Timber.e(e)
            false
        }
        if (!success) {
            Timber.e("Error deleting internal file: $fileName")
        }

        return success
    }

    override fun encryptedFileExists(fileName: String): Boolean =
        encryptedFileExists(fileName, activeScope())

    fun encryptedFileExists(fileName: String, scope: VaultScope): Boolean = try {
        fileFor(fileName, scope).exists()
    } catch (e: Exception) {
        Timber.e(e)
        false
    }

    override fun renameEncryptedFile(currentFileName: String, newFileName: String): Boolean =
        renameEncryptedFile(currentFileName, newFileName, activeScope())

    fun renameEncryptedFile(
        currentFileName: String,
        newFileName: String,
        scope: VaultScope,
    ): Boolean = try {
        val currentFile = fileFor(currentFileName, scope)
        val newFile = fileFor(newFileName, scope)
        newFile.parentFile?.mkdirs()
        currentFile.renameTo(newFile)
    } catch (e: Exception) {
        Timber.e(e)
        false
    }

    fun listFiles(): List<String> = listFiles(activeScope())

    fun listFiles(scope: VaultScope): List<String> {
        val root = VaultStoragePaths.filesDir(app, scope)
        return root.listFiles()?.filter { it.isFile }?.map { it.name }.orEmpty()
    }

    fun fileFor(fileName: String): File = fileFor(fileName, activeScope())

    fun fileFor(fileName: String, scope: VaultScope): File {
        val root = VaultStoragePaths.filesDir(app, scope).canonicalFile
        val candidate = File(root, fileName).canonicalFile
        require(candidate.path.startsWith(root.path + File.separator)) {
            "Invalid vault file name"
        }
        return candidate
    }

    /**
     * Deletes all files of a secondary scope. Guarded for PRIMARY so the app's main files dir
     * (which also contains secondary scope directories) can never be removed recursively.
     */
    fun deleteAllFiles(scope: VaultScope): Boolean {
        if (scope == VaultScope.PRIMARY) return false

        return try {
            VaultStoragePaths.filesDir(app, scope).deleteRecursively()
        } catch (e: Exception) {
            Timber.e(e)
            false
        }
    }

    private fun activeScope(): VaultScope = try {
        sessionRepository.get()?.scope ?: VaultScope.PRIMARY
    } catch (e: Exception) {
        VaultScope.PRIMARY
    }
}
