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

package dev.leonlatsch.photok.onboarding.ui.screens

import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.leonlatsch.photok.R
import dev.leonlatsch.photok.encryption.domain.PasswordUtils
import dev.leonlatsch.photok.encryption.domain.models.PasswordStrength
import dev.leonlatsch.photok.navigation.LocalNavigator
import dev.leonlatsch.photok.onboarding.ui.OnboardingCardWindowInsets
import dev.leonlatsch.photok.onboarding.ui.OnboardingRoute
import dev.leonlatsch.photok.onboarding.ui.OnboardingUiEvent
import dev.leonlatsch.photok.onboarding.ui.SetupNavigationEvent
import dev.leonlatsch.photok.onboarding.ui.SetupUiEvent
import dev.leonlatsch.photok.onboarding.ui.SetupUiState
import dev.leonlatsch.photok.onboarding.ui.SetupViewModel
import dev.leonlatsch.photok.onboarding.ui.components.OnboardingNexButtonBar
import dev.leonlatsch.photok.onboarding.ui.components.OnboardingPageSubtitle
import dev.leonlatsch.photok.onboarding.ui.components.OnboardingPageTitle
import dev.leonlatsch.photok.onboarding.ui.components.PasswordStrengthIndicator
import dev.leonlatsch.photok.other.extensions.hideKeyboard
import dev.leonlatsch.photok.ui.ObserveAsEvents
import dev.leonlatsch.photok.ui.components.PasswordField
import dev.leonlatsch.photok.ui.theme.AppTheme
import dev.leonlatsch.photok.ui.theme.Dimens
import dev.leonlatsch.photok.uicomponnets.Dialogs
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun OnboardingSetupPasswordScreen(
    handleOnboardingUiEvent: (OnboardingUiEvent) -> Unit,
    viewModel: SetupViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val navigator = LocalNavigator.current
    val activity = LocalActivity.current
    val context = LocalContext.current
    val resources = LocalResources.current

    ObserveAsEvents(viewModel.navigationEvents) { event ->
        when (event) {
            is SetupNavigationEvent.SetupRecoveryPhrase -> {
                handleOnboardingUiEvent(OnboardingUiEvent.PasswordSet(event.passwordStrengthScore))
                activity?.hideKeyboard()
                navigator.navigate(OnboardingRoute.RecoveryPhraseSetup)
            }

            is SetupNavigationEvent.SetupBiometricUnlock -> {
                handleOnboardingUiEvent(OnboardingUiEvent.PasswordSet(event.passwordStrengthScore))
                activity?.hideKeyboard()
                navigator.navigate(OnboardingRoute.BiometricUnlock)
            }

            SetupNavigationEvent.ShowError -> {
                Dialogs.showLongToast(context, resources.getString(R.string.common_error))
            }
        }
    }

    OnboardingSetupPasswordContent(
        uiState = uiState,
        handleUiEvent = viewModel::handleUiEvent,
    )
}

@Composable
private fun OnboardingSetupPasswordContent(
    uiState: SetupUiState,
    handleUiEvent: (SetupUiEvent) -> Unit,
) {
    val activity = LocalActivity.current
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current

    LaunchedEffect(Unit) {
        if (uiState.password.isEmpty()) {
            delay(400.milliseconds)
            focusRequester.requestFocus()
        }
    }

    Scaffold(
        contentWindowInsets = OnboardingCardWindowInsets,
        bottomBar = {
            OnboardingNexButtonBar(
                enabled = uiState.canSetup,
                loading = uiState.loading,
            ) {
                focusManager.clearFocus()
                activity?.let {
                    handleUiEvent(SetupUiEvent.Setup(it))
                }
            }
        }
    ) { contentPadding ->
        Column(
            verticalArrangement = Arrangement.spacedBy(Dimens.spacingMedium),
            modifier = Modifier
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(contentPadding)
                .padding(Dimens.spacingLarge)
        ) {
            OnboardingPageTitle(text = stringResource(R.string.onboarding_password_title))

            OnboardingPageSubtitle(
                text = stringResource(R.string.onboarding_password_subtitle)
            )

            Spacer(Modifier.height(Dimens.spacingXSmall))

            Column {
                var passwordFocused by remember { mutableStateOf(false) }

                PasswordField(
                    value = uiState.password,
                    onValueChange = { handleUiEvent(SetupUiEvent.PasswordChanged(it)) },
                    label = stringResource(R.string.common_password),
                    hint = stringResource(
                        R.string.onboarding_password_min_length,
                        PasswordUtils.PASSWORD_MIN_LENGTH,
                    ).takeIf { !uiState.showConfirmPassword },
                    imeAction = ImeAction.Next,
                    modifier = Modifier
                        .focusRequester(focusRequester)
                        .onFocusChanged { passwordFocused = it.isFocused }
                )

                var lastPasswordStrength by remember { mutableStateOf(uiState.passwordStrength) }
                uiState.passwordStrength?.let { lastPasswordStrength = it }

                val strengthBringIntoViewRequester = remember { BringIntoViewRequester() }
                val coroutineScope = rememberCoroutineScope()

                AnimatedVisibility(
                    visible = uiState.passwordStrength != null,
                    modifier = Modifier
                        .bringIntoViewRequester(strengthBringIntoViewRequester)
                        .onSizeChanged { size ->
                            if (passwordFocused && size.height > 0) {
                                coroutineScope.launch { strengthBringIntoViewRequester.bringIntoView() }
                            }
                        },
                ) {
                    lastPasswordStrength?.let {
                        PasswordStrengthIndicator(
                            strength = it,
                            showFeedback = passwordFocused,
                            modifier = Modifier.padding(top = Dimens.spacingSmall),
                        )
                    }
                }

                AnimatedVisibility(
                    visible = uiState.showConfirmPassword,
                ) {
                    PasswordField(
                        value = uiState.confirmPassword,
                        onValueChange = { handleUiEvent(SetupUiEvent.ConfirmPasswordChanged(it)) },
                        label = stringResource(R.string.onboarding_password_confirm_label),
                        error = stringResource(R.string.setup_password_match_warning).takeIf { uiState.passwordsMismatch },
                        onDone = {
                            focusManager.clearFocus()
                            if (uiState.canSetup) {
                                activity?.let {
                                    handleUiEvent(SetupUiEvent.Setup(it))
                                }
                            }
                        },
                        modifier = Modifier.padding(top = Dimens.spacingXLarge),
                    )
                }
            }
        }
    }
}

@PreviewLightDark
@Composable
private fun OnboardingSetupPasswordScreenPreview() {
    AppTheme {
        OnboardingSetupPasswordContent(
            uiState = SetupUiState(
                password = "secret",
                passwordStrength = PasswordStrength(
                    score = 2,
                    crackTimeSeconds = 2342.0,
                    warning = "This may not be a good password",
                    suggestions = listOf(
                        "Maybe think twice"
                    )
                ),
                confirmPassword = "secret",
                showConfirmPassword = true,
                canSetup = true,
            ),
            handleUiEvent = {},
        )
    }
}
