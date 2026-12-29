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

import dev.leonlatsch.photok.encryption.domain.handlers.VaultProtectionHandler
import dev.leonlatsch.photok.encryption.domain.models.CreateRequest
import dev.leonlatsch.photok.encryption.domain.models.KekSpec
import dev.leonlatsch.photok.encryption.domain.models.UnlockRequest
import dev.leonlatsch.photok.encryption.domain.models.VaultProtectionType
import dev.leonlatsch.photok.encryption.domain.models.VaultScope
import dev.leonlatsch.photok.encryption.domain.models.VaultSession
import dev.leonlatsch.photok.settings.data.Config
import kotlinx.coroutines.CancellationException
import timber.log.Timber
import javax.crypto.SecretKey
import javax.inject.Inject

class VaultService @Inject constructor(
    private val vaultProtectionRepository: VaultProtectionRepository,
    private val passwordProtectionHandler: VaultProtectionHandler<UnlockRequest.Password, CreateRequest.Password>,
    private val biometricProtectionHandler: VaultProtectionHandler<UnlockRequest.Biometric, CreateRequest.Biometric>,
    private val recoveryPhraseProtectionHandler: VaultProtectionHandler<UnlockRequest.RecoveryPhrase, CreateRequest.RecoveryPhrase>,
    private val config: Config,
) {
    suspend fun unlock(
        request: UnlockRequest,
        scope: VaultScope = VaultScope.PRIMARY,
    ): Result<VaultSession> {
        val type = request.protectionType

        return try {
            if (scope != VaultScope.PRIMARY) {
                require(request is UnlockRequest.Password) {
                    "Only password unlock is supported for ${scope.key} vault"
                }
            }

            var protection = if (scope == VaultScope.PRIMARY) {
                vaultProtectionRepository.getProtection(type)
            } else {
                vaultProtectionRepository.getProtection(type, scope)
            }

            val vmk = when (request) {
                is UnlockRequest.Password -> {
                    if (protection == null) {
                        if (scope == VaultScope.PRIMARY) {
                            protection = passwordProtectionHandler.migrate(request)
                            vaultProtectionRepository.createProtection(protection)
                            passwordProtectionHandler.onMigrationPersisted()
                        } else {
                            requireNotNull(protection) {
                                "No password protection configured for ${scope.key} vault"
                            }
                        }
                    }

                    passwordProtectionHandler.unlock(request, requireNotNull(protection))
                }
                is UnlockRequest.Biometric -> {
                    if (protection == null) {
                        protection = biometricProtectionHandler.migrate(request)
                        vaultProtectionRepository.createProtection(protection)
                        biometricProtectionHandler.onMigrationPersisted()
                    }

                    biometricProtectionHandler.unlock(request, requireNotNull(protection))
                }
                is UnlockRequest.RecoveryPhrase -> {
                    recoveryPhraseProtectionHandler.unlock(request, requireNotNull(protection))
                }
            }

            if (scope == VaultScope.PRIMARY) {
                config.lastUsedUnlockMethod = request.protectionType
            }

            Result.success(
                VaultSession(
                    vmk = vmk,
                    scope = scope,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun upgradePasswordProtectionIfOutdated(
        password: String,
        vmk: SecretKey,
        scope: VaultScope = VaultScope.PRIMARY,
    ) {
        val protection = if (scope == VaultScope.PRIMARY) {
            vaultProtectionRepository.getProtection(VaultProtectionType.Password)
        } else {
            vaultProtectionRepository.getProtection(VaultProtectionType.Password, scope)
        }
        protection ?: return

        if (KekSpec.Password.matches(protection.params)) return

        try {
            create(
                CreateRequest.Password.ExistingVault(password, VaultSession(vmk, scope)),
                scope,
            )
            Timber.i("Upgraded password protection to current KDF params")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "Failed to upgrade password protection, keeping old params")
        }
    }

    suspend fun create(
        request: CreateRequest,
        scope: VaultScope = VaultScope.PRIMARY,
    ) {
        val protection = if (scope == VaultScope.PRIMARY) {
            when (request) {
                is CreateRequest.Password -> passwordProtectionHandler.create(request)
                is CreateRequest.Biometric -> biometricProtectionHandler.create(request)
                is CreateRequest.RecoveryPhrase -> recoveryPhraseProtectionHandler.create(request)
            }
        } else {
            val passwordRequest = request as? CreateRequest.Password
                ?: throw IllegalArgumentException(
                    "Only password protection is supported for ${scope.key} vault"
                )
            passwordProtectionHandler.create(passwordRequest)
        }

        if (scope == VaultScope.PRIMARY) {
            vaultProtectionRepository.createProtection(protection)
        } else {
            vaultProtectionRepository.createProtection(protection, scope)
        }
    }

    suspend fun reset(
        type: VaultProtectionType,
        scope: VaultScope = VaultScope.PRIMARY,
    ) {
        if (scope != VaultScope.PRIMARY) {
            require(type == VaultProtectionType.Password) {
                "Only password protection is supported for ${scope.key} vault"
            }
            vaultProtectionRepository.removeProtection(type, scope)
            return
        }

        vaultProtectionRepository.removeProtection(type)

        when (type) {
            VaultProtectionType.Password -> passwordProtectionHandler.reset()
            VaultProtectionType.Biometric -> {
                config.biometricAuthenticationEnabled = false
                biometricProtectionHandler.reset()
            }
            VaultProtectionType.RecoveryPhrase -> recoveryPhraseProtectionHandler.reset()
        }
    }

    suspend fun isSetup(
        type: VaultProtectionType,
        scope: VaultScope = VaultScope.PRIMARY,
    ): Boolean {
        return if (scope == VaultScope.PRIMARY) {
            vaultProtectionRepository.getProtection(type) != null
        } else {
            vaultProtectionRepository.getProtection(type, scope) != null
        }
    }

    suspend fun canMigrate(
        type: VaultProtectionType,
        scope: VaultScope = VaultScope.PRIMARY,
    ): Boolean {
        if (scope != VaultScope.PRIMARY) return false

        return when (type) {
            VaultProtectionType.Password -> passwordProtectionHandler.canMigrate()
            VaultProtectionType.Biometric -> biometricProtectionHandler.canMigrate()
            VaultProtectionType.RecoveryPhrase -> recoveryPhraseProtectionHandler.canMigrate()
        }
    }

    suspend fun canUnlock(scope: VaultScope = VaultScope.PRIMARY): Boolean {
        if (scope != VaultScope.PRIMARY) {
            return isSetup(VaultProtectionType.Password, scope)
        }

        val protectionsAreSetup = isSetup(VaultProtectionType.Password) || isSetup(VaultProtectionType.Biometric)
        val canMigrate = passwordProtectionHandler.canMigrate() || biometricProtectionHandler.canMigrate()

        return protectionsAreSetup || canMigrate
    }
}
