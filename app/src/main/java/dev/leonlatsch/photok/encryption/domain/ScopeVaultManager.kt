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

import dev.leonlatsch.photok.encryption.domain.crypto.KeyGen
import dev.leonlatsch.photok.encryption.domain.models.CreateRequest
import dev.leonlatsch.photok.encryption.domain.models.UnlockRequest
import dev.leonlatsch.photok.encryption.domain.models.VaultProtectionType
import dev.leonlatsch.photok.encryption.domain.models.VaultScope
import dev.leonlatsch.photok.encryption.domain.models.VaultSession
import dev.leonlatsch.photok.model.database.VaultDatabaseManager
import dev.leonlatsch.photok.settings.data.Config
import javax.inject.Inject

class InvalidCredentialException : IllegalArgumentException("Invalid credential")
class CredentialCollisionException : IllegalArgumentException("Credential is already in use")
class InvalidPrimaryPasswordException : IllegalArgumentException("Current password is incorrect")
class ScopeKeyBackupMissingException : IllegalStateException("Scope key backup missing")

/**
 * Manages credentials and key material for the secondary (decoy and poison) vault scopes.
 *
 * Each secondary scope has its own random VMK wrapped by its own password protection inside its
 * isolated Room database, plus a copy of that VMK encrypted under the primary VMK stored in
 * [Config] so that the primary session can manage the scope without storing plaintext secrets.
 */
class ScopeVaultManager @Inject constructor(
    private val vaultService: VaultService,
    private val config: Config,
    private val scopeKeyBackupCrypto: ScopeKeyBackupCrypto,
    private val keyGen: KeyGen,
    private val poisonPinService: PoisonPinService,
    private val databaseManager: VaultDatabaseManager,
    private val scopeEraser: VaultScopeEraser,
    private val sessionRepository: SessionRepository,
) {

    suspend fun isConfigured(scope: VaultScope): Boolean {
        requireSecondary(scope)
        return vaultService.isSetup(VaultProtectionType.Password, scope)
    }

    /**
     * Creates or changes the credential of a secondary scope.
     *
     * Fails with [InvalidCredentialException] for malformed credentials and
     * [CredentialCollisionException] when the credential is already used by the primary vault,
     * the other secondary scope or a legacy poison PIN.
     */
    suspend fun setCredential(
        scope: VaultScope,
        newCredential: String,
        currentPrimaryPassword: String,
    ): Result<Unit> = runCatching {
        requireSecondary(scope)
        if (!CredentialPolicy.isValid(newCredential)) throw InvalidCredentialException()

        // Re-verifies the primary password and yields the unlocked primary VMK.
        val previousUnlockMethod = config.lastUsedUnlockMethod
        val primaryResult = vaultService.unlock(
            UnlockRequest.Password(currentPrimaryPassword),
            VaultScope.PRIMARY,
        )
        if (primaryResult.isFailure) throw InvalidPrimaryPasswordException()
        // Confirm only; do not change the recorded active unlock flow (e.g. recovery phrase).
        config.lastUsedUnlockMethod = previousUnlockMethod
        val primarySession = primaryResult.getOrThrow()

        if (newCredential == currentPrimaryPassword) throw CredentialCollisionException()

        if (scope != VaultScope.POISON && poisonPinService.isConfigured && poisonPinService.matches(newCredential)) {
            throw CredentialCollisionException()
        }

        val otherScope = if (scope == VaultScope.DECOY) VaultScope.POISON else VaultScope.DECOY
        if (isConfigured(otherScope)) {
            val matchesOther = vaultService.unlock(
                UnlockRequest.Password(newCredential),
                otherScope,
            ).isSuccess
            if (matchesOther) throw CredentialCollisionException()
        }

        val existingBackup = getBackup(scope)
        val vmk = if (existingBackup != null) {
            scopeKeyBackupCrypto.unwrap(existingBackup, primarySession.vmk).getOrThrow()
        } else {
            if (isConfigured(scope)) throw ScopeKeyBackupMissingException()
            keyGen.generateVaultMasterKey()
        }

        // Persist the key backup before installing the protection so a crash cannot orphan data.
        setBackup(scope, scopeKeyBackupCrypto.wrap(vmk, primarySession.vmk))

        vaultService.create(
            CreateRequest.Password.ExistingVault(
                newCredential,
                VaultSession(vmk, scope),
            ),
            scope,
        )

        // Make sure the isolated database exists with the current schema.
        databaseManager.databaseFor(scope)

        if (scope == VaultScope.POISON) {
            // The new scope-backed credential replaces the legacy verifier-only mechanism.
            poisonPinService.clearPin()
        }
    }

    /**
     * Removes a secondary scope, wiping its content, database, protection and VMK backup.
     * The caller is responsible for authorizing the operation (primary password / session).
     */
    suspend fun clearCredential(scope: VaultScope) {
        requireSecondary(scope)
        wipeScope(scope)
        if (scope == VaultScope.POISON) {
            poisonPinService.clearPin()
        }
    }

    /**
     * Wipes a secondary scope. Every step must succeed for the wipe to report success:
     * the protection is removed and the VMK backup revoked first so the scope can never be
     * reopened, then content and database are destroyed. Failures propagate so callers can
     * surface them and retry; all steps are idempotent.
     */
    suspend fun wipeScope(scope: VaultScope) {
        requireSecondary(scope)

        vaultService.reset(VaultProtectionType.Password, scope)
        setBackup(scope, null)
        scopeEraser.eraseContent(scope)
        databaseManager.delete(scope)
    }

    /**
     * Returns an unlocked session for [scope] using the active primary session's VMK.
     */
    suspend fun sessionForScope(scope: VaultScope): Result<VaultSession> = runCatching {
        requireSecondary(scope)
        val primarySession = sessionRepository.get()
            ?: error("Primary vault is locked")
        require(primarySession.scope == VaultScope.PRIMARY) {
            "Secondary scopes can only be accessed from the primary vault"
        }

        val backup = getBackup(scope) ?: throw ScopeKeyBackupMissingException()
        val vmk = scopeKeyBackupCrypto.unwrap(backup, primarySession.vmk).getOrThrow()
        VaultSession(vmk, scope)
    }

    suspend fun unlockSecondary(scope: VaultScope, credential: String): Result<VaultSession> {
        requireSecondary(scope)
        return vaultService.unlock(UnlockRequest.Password(credential), scope)
    }

    /**
     * True if [candidate] is registered as a decoy or poison credential (or a legacy poison PIN).
     * Used to keep primary passwords distinct from secondary credentials.
     */
    suspend fun conflictsWithSecondaryCredential(candidate: String): Boolean {
        if (poisonPinService.isConfigured && poisonPinService.matches(candidate)) return true

        for (scope in listOf(VaultScope.DECOY, VaultScope.POISON)) {
            if (isConfigured(scope) && vaultService.unlock(UnlockRequest.Password(candidate), scope).isSuccess) {
                return true
            }
        }
        return false
    }

    fun hasLegacyPoisonCredentials(): Boolean = poisonPinService.isConfigured

    fun getBackup(scope: VaultScope): String? = when (scope) {
        VaultScope.PRIMARY -> null
        VaultScope.DECOY -> config.securityDecoyVmkBackup
        VaultScope.POISON -> config.securityPoisonVmkBackup
    }

    private fun setBackup(scope: VaultScope, value: String?) {
        when (scope) {
            VaultScope.PRIMARY -> Unit
            VaultScope.DECOY -> config.securityDecoyVmkBackup = value
            VaultScope.POISON -> config.securityPoisonVmkBackup = value
        }
    }

    fun clearAllBackups() {
        config.securityDecoyVmkBackup = null
        config.securityPoisonVmkBackup = null
    }

    private fun requireSecondary(scope: VaultScope) {
        require(scope != VaultScope.PRIMARY) { "Scope must be DECOY or POISON" }
    }
}
