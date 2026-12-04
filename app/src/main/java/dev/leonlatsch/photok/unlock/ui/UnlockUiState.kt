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

package dev.leonlatsch.photok.unlock.ui

/**
 * State of the unlock screen.
 *
 * @since 1.0.0
 * @author Leon Latsch
 */
data class UnlockUiState(
    val password: String = "",
    val loading: Boolean = false,
    val wrongPassword: Boolean = false,
    val failedPasswordAttempts: Int = 0,
    val biometricUnlockFailed: Boolean = false,
    val biometricAvailable: Boolean = false,
    val recoveryPhraseAvailable: Boolean = false,
    val lockedUntil: Long? = null,
)
