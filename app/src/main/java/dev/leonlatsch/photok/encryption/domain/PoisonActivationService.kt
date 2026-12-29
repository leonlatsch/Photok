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

package dev.leonlatsch.photok.encryption.domain

import androidx.room.withTransaction
import dev.leonlatsch.photok.encryption.domain.crypto.KeyGen
import dev.leonlatsch.photok.encryption.domain.models.CreateRequest
import dev.leonlatsch.photok.encryption.domain.models.VaultProtectionType
import dev.leonlatsch.photok.encryption.domain.models.VaultScope
import dev.leonlatsch.photok.encryption.domain.models.VaultSession
import dev.leonlatsch.photok.io.VaultFileStorage
import dev.leonlatsch.photok.model.database.VaultDatabaseManager
import dev.leonlatsch.photok.settings.data.Config
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import timber.log.Timber
import javax.inject.Inject

/**
 * Executes a poison activation:
 *  - destroys the decoy vault and all old primary real content/protections,
 *  - promotes the poison scope's decoy photos into the primary vault using the poison VMK as the
 *    new primary VMK,
 *  - installs the poison credential as the new primary password protection,
 *  - removes the poison scope.
 *
 * Every step is idempotent. A durable stage marker allows the operation to resume or finish
 * cleanup after an interruption without losing access to the poison completion path.
 */
class PoisonActivationService @Inject constructor(
    private val vaultService: VaultService,
    private val config: Config,
    private val scopeEraser: VaultScopeEraser,
    private val databaseManager: VaultDatabaseManager,
    private val vaultFileStorage: VaultFileStorage,
    private val scopeVaultManager: ScopeVaultManager,
    private val poisonPinService: PoisonPinService,
    private val keyGen: KeyGen,
) {

    /**
     * Activates from an unlocked poison scope session. Must only be called after the poison
     * credential has been verified against the poison scope protection.
     */
    suspend fun activate(
        poisonCredential: String,
        poisonSession: VaultSession,
    ): Result<VaultSession> = withContext(NonCancellable) {
        runCatching {
            require(poisonSession.scope == VaultScope.POISON) { "Not a poison session" }
            config.securityPoisonActivationStage = STAGE_WIPING

            // 1. Revoke all old primary credentials first. From this commit point only the
            //    poison credential can unlock the app, so an interruption can never expose a
            //    partially wiped real vault under an old password.
            removePrimaryProtectionsAndLegacySecrets()

            // 2. Wipe all real data.
            scopeEraser.eraseContent(VaultScope.PRIMARY)

            // 3. Destroy the decoy vault and its key backup.
            scopeVaultManager.wipeScope(VaultScope.DECOY)

            // 4. Copy poison scope content into the primary vault (poison scope stays intact
            //    until the new primary protection is installed, allowing a retry after crashes).
            promotePoisonContent()

            // Mark installed before writing the new primary protection so any subsequent primary
            // unlock can safely finalize leftover cleanup.
            config.securityPoisonActivationStage = STAGE_INSTALLED
            vaultService.create(
                CreateRequest.Password.ExistingVault(
                    poisonCredential,
                    VaultSession(poisonSession.vmk, VaultScope.PRIMARY),
                ),
                VaultScope.PRIMARY,
            )

            // 5. Remove leftover secondary scopes and finish configuration cleanup.
            cleanupSecondaryScopes()
            clearLegacySecrets()
            finishConfig()

            VaultSession(poisonSession.vmk, VaultScope.PRIMARY)
        }
    }

    /**
     * Activates for a legacy (verifier-only) poison PIN from older app versions. Real data and old
     * protections are wiped, the PIN becomes the new primary password protecting a fresh VMK.
     */
    suspend fun activateLegacy(credential: String): Result<VaultSession> = withContext(NonCancellable) {
        runCatching {
            config.securityPoisonActivationStage = STAGE_WIPING

            // Old primary credentials are revoked before anything is deleted. The legacy poison
            // PIN stays configured until the new primary protection exists, so an interrupted
            // activation can be resumed with the same PIN.
            removePrimaryProtectionsAndLegacySecrets()
            scopeEraser.eraseContent(VaultScope.PRIMARY)
            scopeVaultManager.wipeScope(VaultScope.DECOY)
            scopeVaultManager.wipeScope(VaultScope.POISON)

            val vmk = keyGen.generateVaultMasterKey()

            config.securityPoisonActivationStage = STAGE_INSTALLED
            vaultService.create(
                CreateRequest.Password.ExistingVault(
                    credential,
                    VaultSession(vmk, VaultScope.PRIMARY),
                ),
                VaultScope.PRIMARY,
            )

            poisonPinService.clearPin()
            clearLegacySecrets()
            finishConfig()

            VaultSession(vmk, VaultScope.PRIMARY)
        }
    }

    /**
     * Must be called after a successful primary unlock. If a previous poison activation installed
     * the new primary protection but crashed before cleanup, finish removing leftover scopes.
     */
    suspend fun finalizeIfNeeded() {
        if (config.securityPoisonActivationStage != STAGE_INSTALLED) return

        withContext(NonCancellable) {
            runCatching {
                cleanupSecondaryScopes()
                clearLegacySecrets()
                finishConfig()
            }.onFailure {
                Timber.e(it, "Failed to finalize poison activation cleanup")
            }
        }
    }

    /**
     * Called when a primary unlock succeeds while a "wiping" stage marker is present. This means a
     * previous poison attempt was interrupted before old protections were removed; the user still
     * unlocked with a valid old credential, so do not clean up the poison scope. The marker is
     * cleared and a later poison entry will start over idempotently.
     */
    fun clearStaleWipingMarker() {
        if (config.securityPoisonActivationStage == STAGE_WIPING) {
            config.securityPoisonActivationStage = null
        }
    }

    private suspend fun removePrimaryProtectionsAndLegacySecrets() {
        vaultService.reset(VaultProtectionType.Password, VaultScope.PRIMARY)
        vaultService.reset(VaultProtectionType.Biometric, VaultScope.PRIMARY)
        vaultService.reset(VaultProtectionType.RecoveryPhrase, VaultScope.PRIMARY)
        config.biometricAuthenticationEnabled = false
        config.legacyPasswordHash = null
        config.legacyUserSalt = null
    }

    private suspend fun promotePoisonContent() = withContext(Dispatchers.IO) {
        val poisonDb = databaseManager.databaseFor(VaultScope.POISON)
        val primaryDb = databaseManager.databaseFor(VaultScope.PRIMARY)

        val photos = poisonDb.getPhotoDao().findAllPhotosByImportDateDesc()
        val albums = poisonDb.getAlbumDao().getAllAlbums()
        val refs = poisonDb.getAlbumDao().getAllAlbumPhotoRefs()
        val sorts = poisonDb.getSortDao().getAllSorts()

        for (photo in photos) {
            copyRawFile(photo.internalFileName)
            if (photo.type.isVideo) {
                val previewName = photo.internalVideoPreviewFileName
                if (vaultFileStorage.encryptedFileExists(previewName, VaultScope.POISON)) {
                    copyRawFile(previewName)
                }
            }
        }

        primaryDb.withTransaction {
            primaryDb.getPhotoDao().insertAll(photos)
            albums.forEach { primaryDb.getAlbumDao().insert(it) }
            refs.forEach { primaryDb.getAlbumDao().insert(it) }
            sorts.forEach { primaryDb.getSortDao().updateSortFor(it) }
        }
    }

    private fun copyRawFile(fileName: String) {
        val source = vaultFileStorage.fileFor(fileName, VaultScope.POISON)
        if (!source.exists()) return
        val target = vaultFileStorage.fileFor(fileName, VaultScope.PRIMARY)
        target.parentFile?.mkdirs()
        source.copyTo(target, overwrite = true)
    }

    private suspend fun cleanupSecondaryScopes() {
        scopeVaultManager.wipeScope(VaultScope.DECOY)
        scopeVaultManager.wipeScope(VaultScope.POISON)
        poisonPinService.clearPin()
    }

    private fun clearLegacySecrets() {
        config.legacyPasswordHash = null
        config.legacyUserSalt = null
    }

    private fun finishConfig() {
        scopeVaultManager.clearAllBackups()
        config.securityPoisonActivationStage = null
        config.systemFirstStart = false
        config.systemOnboardingStep = null
        config.systemShowRecoveryPhraseSheet = false
        config.lastUsedUnlockMethod = VaultProtectionType.Password
    }

    companion object {
        const val STAGE_WIPING = "wiping"
        const val STAGE_INSTALLED = "installed"
    }
}
