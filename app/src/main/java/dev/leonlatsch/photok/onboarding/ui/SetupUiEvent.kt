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

package dev.leonlatsch.photok.onboarding.ui

import android.app.Activity

sealed interface SetupUiEvent {
    data class PasswordChanged(val password: String) : SetupUiEvent
    data class ConfirmPasswordChanged(val confirmPassword: String) : SetupUiEvent
    data class Setup(val activity: Activity) : SetupUiEvent
}

sealed interface SetupNavigationEvent {
    data class SetupBiometricUnlock(val passwordStrengthScore: Int?) : SetupNavigationEvent
    data class SetupRecoveryPhrase(val passwordStrengthScore: Int?) : SetupNavigationEvent
    data object ShowError : SetupNavigationEvent
}
