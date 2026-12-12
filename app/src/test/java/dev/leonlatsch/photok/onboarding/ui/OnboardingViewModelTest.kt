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

import dev.leonlatsch.photok.encryption.domain.crypto.Bip39WordCount
import dev.leonlatsch.photok.pro.navigation.ProRoute
import dev.leonlatsch.photok.recovery.ui.RecoveryPhraseSavedTo
import dev.leonlatsch.photok.settings.data.Config
import dev.leonlatsch.photok.telemetry.domain.Signal
import dev.leonlatsch.photok.telemetry.domain.TelemetryService
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class OnboardingViewModelTest {

    private val context = RuntimeEnvironment.getApplication()
    private val config = Config(context)
    private val telemetryService = mockk<TelemetryService>(relaxed = true)

    @Before
    fun setup() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `starts at welcome without a saved step`() {
        config.systemOnboardingStep = null

        assertEquals(listOf(OnboardingRoute.Welcome), createViewModel().initialBackStack)
    }

    @Test
    fun `resumes at the saved step`() {
        config.systemOnboardingStep = OnboardingRoute.AddFirstPhotos.stepKey()

        assertEquals(listOf(OnboardingRoute.AddFirstPhotos), createViewModel().initialBackStack)
    }

    @Test
    fun `resumes at the pro offer`() {
        config.systemOnboardingStep = ProRoute.OnboardingOffer.stepKey()

        assertEquals(listOf(ProRoute.OnboardingOffer), createViewModel().initialBackStack)
    }

    @Test
    fun `starts at welcome with an unknown saved step`() {
        config.systemOnboardingStep = "removedStep"

        assertEquals(listOf(OnboardingRoute.Welcome), createViewModel().initialBackStack)
    }

    @Test
    fun `persists the current step`() {
        val viewModel = createViewModel()

        viewModel.handleUiEvent(OnboardingUiEvent.StepChanged(OnboardingRoute.BiometricUnlock))

        assertEquals(OnboardingRoute.BiometricUnlock.stepKey(), config.systemOnboardingStep)
    }

    @Test
    fun `finish completes the onboarding`() = runTest {
        config.systemFirstStart = true
        config.systemOnboardingStep = OnboardingRoute.Done.stepKey()
        val viewModel = createViewModel()

        viewModel.handleUiEvent(OnboardingUiEvent.Finish)

        assertEquals(OnboardingNavigationEvent.Finished, viewModel.navigationEvents.first())
        assertFalse(config.systemFirstStart)
        assertNull(config.systemOnboardingStep)
        verify { telemetryService.signal(Signal.OnboardingFinished, any()) }
    }

    @Test
    fun `finish sends the collected decisions`() = runTest {
        config.systemOnboardingStep = null
        val viewModel = createViewModel()

        viewModel.handleUiEvent(OnboardingUiEvent.PasswordSet(strengthScore = 3))
        viewModel.handleUiEvent(OnboardingUiEvent.BiometricGlyphClicked)
        viewModel.handleUiEvent(
            OnboardingUiEvent.RecoveryPhraseConfirmed(
                savedTo = RecoveryPhraseSavedTo.Clipboard,
                wordCount = Bip39WordCount.TwentyFour,
            )
        )
        viewModel.handleUiEvent(OnboardingUiEvent.ImportClicked)
        viewModel.handleUiEvent(OnboardingUiEvent.Finish)

        verify {
            telemetryService.signal(
                Signal.OnboardingFinished,
                mapOf(
                    "resumed" to "false",
                    "passwordStrengthScore" to "3",
                    "biometricEnabledVia" to "glyph",
                    "recoveryPhraseSavedTo" to "clipboard",
                    "recoveryPhraseWordCount" to "24",
                    "importClicked" to "true",
                ),
            )
        }
    }

    @Test
    fun `finish after resume sends the decisions collected before the restart`() = runTest {
        config.systemOnboardingStep = null
        val firstViewModel = createViewModel()
        firstViewModel.handleUiEvent(OnboardingUiEvent.PasswordSet(strengthScore = 2))
        firstViewModel.handleUiEvent(OnboardingUiEvent.BiometricEnableButtonClicked)
        firstViewModel.handleUiEvent(
            OnboardingUiEvent.RecoveryPhraseConfirmed(
                savedTo = null,
                wordCount = Bip39WordCount.Twelve,
            )
        )
        firstViewModel.handleUiEvent(OnboardingUiEvent.StepChanged(OnboardingRoute.AddFirstPhotos))

        val resumedViewModel = createViewModel()
        resumedViewModel.handleUiEvent(OnboardingUiEvent.ImportClicked)
        resumedViewModel.handleUiEvent(OnboardingUiEvent.Finish)

        verify {
            telemetryService.signal(
                Signal.OnboardingFinished,
                mapOf(
                    "resumed" to "true",
                    "passwordStrengthScore" to "2",
                    "biometricEnabledVia" to "button",
                    "recoveryPhraseSavedTo" to "none",
                    "recoveryPhraseWordCount" to "12",
                    "importClicked" to "true",
                ),
            )
        }
        assertNull(config.systemOnboardingPasswordStrengthScore)
        assertNull(config.systemOnboardingBiometricEnabledVia)
        assertNull(config.systemOnboardingRecoveryPhraseSavedTo)
        assertNull(config.systemOnboardingRecoveryPhraseWordCount)
        assertFalse(config.systemOnboardingImportClicked)
    }

    @Test
    fun `finish after resume marks missing decisions as unknown`() = runTest {
        config.systemOnboardingStep = OnboardingRoute.Done.stepKey()
        val viewModel = createViewModel()

        viewModel.handleUiEvent(OnboardingUiEvent.Finish)

        verify {
            telemetryService.signal(
                Signal.OnboardingFinished,
                mapOf(
                    "resumed" to "true",
                    "passwordStrengthScore" to "unknown",
                    "biometricEnabledVia" to "none",
                    "recoveryPhraseSavedTo" to "unknown",
                    "recoveryPhraseWordCount" to "unknown",
                    "importClicked" to "false",
                ),
            )
        }
    }

    private fun createViewModel() = OnboardingViewModel(
        config = config,
        vaultService = mockk(relaxed = true),
        sessionRepository = mockk(relaxed = true),
        telemetryService = telemetryService,
    )
}
