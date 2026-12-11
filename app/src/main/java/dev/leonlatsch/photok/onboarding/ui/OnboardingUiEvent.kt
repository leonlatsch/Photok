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

package dev.leonlatsch.photok.onboarding.ui

import androidx.navigation3.runtime.NavKey
import dev.leonlatsch.photok.encryption.domain.crypto.Bip39WordCount
import dev.leonlatsch.photok.recovery.ui.RecoveryPhraseSavedTo

sealed interface OnboardingUiEvent {
    data class StepChanged(val route: NavKey) : OnboardingUiEvent
    data class PasswordSet(val strengthScore: Int?) : OnboardingUiEvent
    data object BiometricEnableButtonClicked : OnboardingUiEvent
    data object BiometricGlyphClicked : OnboardingUiEvent
    data class RecoveryPhraseConfirmed(
        val savedTo: RecoveryPhraseSavedTo?,
        val wordCount: Bip39WordCount,
    ) : OnboardingUiEvent
    data object ImportClicked : OnboardingUiEvent
    data object SetupTestVault : OnboardingUiEvent
    data object Finish : OnboardingUiEvent
}

sealed interface OnboardingNavigationEvent {
    data object Finished : OnboardingNavigationEvent
}
