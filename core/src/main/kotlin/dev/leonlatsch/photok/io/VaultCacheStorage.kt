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
 * Encrypted files in the app's cache dir. Only for data that can be recreated from the vault.
 */
class VaultCacheStorage @Inject constructor(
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
        val input = FileInputStream(resolveFile(fileName, session.scope))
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
        val file = resolveFile(fileName, session.scope)
        file.parentFile?.mkdirs()
        cryptoEngine.createEncryptStream(FileOutputStream(file), session)
    } catch (e: Exception) {
        Timber.e(e)
        null
    }

    override fun deleteEncryptedFile(fileName: String): Boolean =
        deleteEncryptedFile(fileName, activeScope())

    fun deleteEncryptedFile(fileName: String, scope: VaultScope): Boolean = try {
        resolveFile(fileName, scope).delete()
    } catch (e: Exception) {
        Timber.e(e)
        false
    }

    override fun encryptedFileExists(fileName: String): Boolean =
        encryptedFileExists(fileName, activeScope())

    fun encryptedFileExists(fileName: String, scope: VaultScope): Boolean = try {
        resolveFile(fileName, scope).exists()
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
        val currentFile = resolveFile(currentFileName, scope)
        val newFile = resolveFile(newFileName, scope)
        newFile.parentFile?.mkdirs()
        currentFile.renameTo(newFile)
    } catch (e: Exception) {
        Timber.e(e)
        false
    }

    fun listFiles(dir: String): List<File> = listFiles(dir, activeScope())

    fun listFiles(dir: String, scope: VaultScope): List<File> = try {
        resolveDir(dir, scope).listFiles()?.toList().orEmpty()
    } catch (e: Exception) {
        Timber.e(e)
        emptyList()
    }

    fun deleteDir(dir: String): Boolean = deleteDir(dir, activeScope())

    fun deleteDir(dir: String, scope: VaultScope): Boolean {
        if (dir.isEmpty() && scope == VaultScope.PRIMARY) return false

        return try {
            resolveDir(dir, scope).deleteRecursively()
        } catch (e: Exception) {
            Timber.e(e)
            false
        }
    }

    fun cacheRoot(scope: VaultScope): File = VaultStoragePaths.cacheDir(app, scope)

    private fun resolveFile(fileName: String, scope: VaultScope): File {
        require(fileName.isNotEmpty()) { "Invalid cache file name" }
        val root = cacheRoot(scope).canonicalFile
        val candidate = File(root, fileName).canonicalFile
        require(candidate.path.startsWith(root.path + File.separator)) {
            "Invalid cache file name"
        }
        return candidate
    }

    private fun resolveDir(dir: String, scope: VaultScope): File {
        val root = cacheRoot(scope).canonicalFile
        if (dir.isEmpty()) return root

        val candidate = File(root, dir).canonicalFile
        require(candidate.path.startsWith(root.path + File.separator)) {
            "Invalid cache directory name"
        }
        return candidate
    }

    private fun activeScope(): VaultScope = try {
        sessionRepository.get()?.scope ?: VaultScope.PRIMARY
    } catch (e: Exception) {
        VaultScope.PRIMARY
    }
}
