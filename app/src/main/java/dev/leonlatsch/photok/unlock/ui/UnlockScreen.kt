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

import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.leonlatsch.photok.R
import dev.leonlatsch.photok.main.ui.navigation.RootRoute
import dev.leonlatsch.photok.navigation.LocalNavigator
import dev.leonlatsch.photok.other.extensions.hideKeyboard
import dev.leonlatsch.photok.ui.ObserveAsEvents
import dev.leonlatsch.photok.ui.components.PasswordField
import dev.leonlatsch.photok.ui.components.PhotoMosaicBackground
import dev.leonlatsch.photok.ui.theme.AppTheme
import dev.leonlatsch.photok.ui.theme.Dimens
import dev.leonlatsch.photok.ui.uicomponents.AppName
import dev.leonlatsch.photok.uicomponnets.Dialogs
import kotlin.math.PI
import kotlin.math.sin
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay

@Composable
fun UnlockScreen(viewModel: UnlockViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val navigator = LocalNavigator.current
    val activity = LocalActivity.current
    val context = LocalContext.current
    val resources = LocalResources.current

    ObserveAsEvents(viewModel.navigationEvents) { event ->
        when (event) {
            UnlockNavigationEvent.Unlocked -> {
                activity?.hideKeyboard()
                navigator.replaceAll(RootRoute.Main)
            }

            UnlockNavigationEvent.ContinueOnboarding -> {
                activity?.hideKeyboard()
                navigator.replaceAll(RootRoute.Onboarding)
            }

            UnlockNavigationEvent.StartLegacyMigration -> {
                activity?.hideKeyboard()
                navigator.replaceAll(RootRoute.EncryptionMigration)
            }

            UnlockNavigationEvent.ShowRecoveryPhraseRestore -> {
                activity?.hideKeyboard()
                navigator.navigate(RootRoute.RecoveryPhraseRestore)
            }

            UnlockNavigationEvent.ShowError -> {
                Dialogs.showLongToast(context, resources.getString(R.string.common_error))
            }
        }
    }

    UnlockScreenContent(
        uiState = uiState,
        handleUiEvent = viewModel::handleUiEvent,
    )
}

@Composable
private fun UnlockScreenContent(
    uiState: UnlockUiState,
    handleUiEvent: (UnlockUiEvent) -> Unit,
) {
    val fragmentActivity = LocalActivity.current as? FragmentActivity
    val focusManager = LocalFocusManager.current

    fun unlockWithPassword() {
        focusManager.clearFocus()
        handleUiEvent(UnlockUiEvent.UnlockWithPassword)
    }

    // Offer biometrics right away, but only once per screen so a canceled prompt stays canceled.
    var biometricPromptShown by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(uiState.biometricAvailable, uiState.lockedUntil) {
        if (biometricPromptShown || !uiState.biometricAvailable || uiState.lockedUntil != null) {
            return@LaunchedEffect
        }
        fragmentActivity ?: return@LaunchedEffect

        biometricPromptShown = true
        delay(0.5.seconds)
        handleUiEvent(UnlockUiEvent.UnlockWithBiometric(fragmentActivity))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        PhotoMosaicBackground(
            bottomScrimMaxHeight = 350.dp,
            bottomScrimFadeStop = 0.35f,
            bottomScrimSolidStop = 0.6f,
        )

        Box(
            contentAlignment = Alignment.BottomStart,
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .navigationBarsPadding(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Dimens.spacingLarge)
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(Dimens.spacingXSmall),
                ) {
                    AppName(fontSize = 64.sp)
                    UnlockSubtitle(uiState = uiState)
                }

                Spacer(Modifier.height(Dimens.spacingMedium))

                ShakingPasswordField(
                    uiState = uiState,
                    handleUiEvent = handleUiEvent,
                    onDone = { unlockWithPassword() },
                )

                Spacer(Modifier.height(Dimens.spacingMedium))

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Dimens.spacingXSmall),
                    ) {
                        Button(
                            onClick = { unlockWithPassword() },
                            enabled = !uiState.loading && uiState.password.isNotEmpty(),
                            modifier = Modifier.weight(1f),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = stringResource(R.string.unlock_button),
                                    modifier = Modifier.alpha(if (uiState.loading) 0f else 1f),
                                )
                                if (uiState.loading) {
                                    CircularProgressIndicator(
                                        strokeWidth = 2.dp,
                                        color = LocalContentColor.current,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }

                        AnimatedVisibility(
                            visible = uiState.biometricAvailable && uiState.lockedUntil == null,
                            enter = fadeIn() + expandHorizontally(),
                            exit = fadeOut() + shrinkHorizontally(),
                        ) {
                            FilledTonalIconButton(
                                onClick = {
                                    fragmentActivity ?: return@FilledTonalIconButton
                                    handleUiEvent(UnlockUiEvent.UnlockWithBiometric(fragmentActivity))
                                },
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_fingerprint),
                                    contentDescription = stringResource(R.string.biometric_unlock_hint_button),
                                )
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = uiState.recoveryPhraseAvailable && uiState.failedPasswordAttempts > 0,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically(),
                    ) {
                        TextButton(
                            onClick = { handleUiEvent(UnlockUiEvent.ForgotPassword) },
                        ) {
                            Text(stringResource(R.string.recovery_phrase_forgot_password))
                        }
                    }
                }
            }
        }

        if (uiState.lockedUntil != null) {
            LockoutContent(lockedUntil = uiState.lockedUntil)
        }
    }
}

@Composable
private fun UnlockSubtitle(uiState: UnlockUiState) {
    val showsError = uiState.wrongPassword || uiState.biometricUnlockFailed
    val text = when {
        uiState.wrongPassword -> stringResource(R.string.unlock_wrong_password)
        uiState.biometricUnlockFailed -> stringResource(R.string.biometric_unlock_error)
        else -> stringResource(R.string.unlock_title)
    }
    val color by animateColorAsState(
        targetValue = if (showsError) {
            MaterialTheme.colorScheme.error
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
    )

    AnimatedContent(
        targetState = text,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
    ) { subtitle ->
        Text(
            text = subtitle,
            style = MaterialTheme.typography.titleLarge.copy(
                fontSize = 20.sp,
                lineHeight = 25.sp,
            ),
            color = color,
            maxLines = 1,
            autoSize = TextAutoSize.StepBased(minFontSize = 12.sp, maxFontSize = 20.sp),
        )
    }
}

@Composable
private fun ShakingPasswordField(
    uiState: UnlockUiState,
    handleUiEvent: (UnlockUiEvent) -> Unit,
    onDone: () -> Unit,
) {
    val shakeProgress = remember { Animatable(0f) }
    val haptics = LocalHapticFeedback.current

    var shakenAttempts by rememberSaveable { mutableIntStateOf(uiState.failedPasswordAttempts) }

    LaunchedEffect(uiState.failedPasswordAttempts) {
        if (uiState.failedPasswordAttempts <= shakenAttempts) return@LaunchedEffect
        shakenAttempts = uiState.failedPasswordAttempts
        haptics.performHapticFeedback(HapticFeedbackType.Reject)
        shakeProgress.snapTo(0f)
        shakeProgress.animateTo(1f, tween(durationMillis = 400))
    }

    PasswordField(
        value = uiState.password,
        onValueChange = { handleUiEvent(UnlockUiEvent.PasswordChanged(it)) },
        label = stringResource(R.string.common_password),
        isError = uiState.wrongPassword,
        onDone = onDone,
        modifier = Modifier.offset {
            val translation = SHAKE_AMOUNT * sin(shakeProgress.value * PI.toFloat() * SHAKES)
            IntOffset(translation.dp.roundToPx(), 0)
        },
    )
}

private const val SHAKE_AMOUNT = 10f
private const val SHAKES = 4

@Preview(showSystemUi = true)
@Composable
private fun Preview() {
    AppTheme {
        UnlockScreenContent(
            uiState = UnlockUiState(
                password = "secret",
                biometricAvailable = true,
                recoveryPhraseAvailable = true,
            ),
            handleUiEvent = {},
        )
    }
}

@Preview(showSystemUi = true)
@Composable
private fun PreviewWrongPassword() {
    AppTheme {
        UnlockScreenContent(
            uiState = UnlockUiState(password = "secret", wrongPassword = true),
            handleUiEvent = {},
        )
    }
}
