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

import dev.leonlatsch.photok.encryption.domain.models.VaultProtectionType
import dev.leonlatsch.photok.encryption.domain.models.VaultScope
import dev.leonlatsch.photok.settings.data.Config
import javax.inject.Inject

class ResetVaultUseCase @Inject constructor(
    private val scopeEraser: VaultScopeEraser,
    private val vaultService: VaultService,
    private val config: Config,
    private val sessionRepository: SessionRepository,
    private val poisonPinService: PoisonPinService,
    private val scopeVaultManager: ScopeVaultManager,
) {
    suspend operator fun invoke(scope: VaultScope = VaultScope.PRIMARY) {
        // Never allow a secondary session to wipe the real primary vault by accident.
        val activeScope = sessionRepository.get()?.scope
        val targetScope = if (scope == VaultScope.PRIMARY && activeScope != null && activeScope != VaultScope.PRIMARY) {
            activeScope
        } else {
            scope
        }

        if (targetScope == VaultScope.PRIMARY) {
            // Revoke all credentials first so an interrupted wipe never leaves old credentials
            // able to unlock partially erased data.
            vaultService.reset(VaultProtectionType.Password)
            vaultService.reset(VaultProtectionType.Biometric)
            vaultService.reset(VaultProtectionType.RecoveryPhrase)
            poisonPinService.clearPin()

            config.legacyPasswordHash = null
            config.legacyUserSalt = null
            config.securityPoisonActivationStage = null

            scopeEraser.eraseContent(VaultScope.PRIMARY)

            scopeVaultManager.wipeScope(VaultScope.DECOY)
            scopeVaultManager.wipeScope(VaultScope.POISON)
            scopeVaultManager.clearAllBackups()

            sessionRepository.reset()
        } else {
            scopeVaultManager.wipeScope(targetScope)
            sessionRepository.reset()
        }
    }
}

class EraseVaultDataUseCase @Inject constructor(
    private val scopeEraser: VaultScopeEraser,
) {
    suspend operator fun invoke(scope: VaultScope = VaultScope.PRIMARY) {
        scopeEraser.eraseContent(scope)
    }
}
