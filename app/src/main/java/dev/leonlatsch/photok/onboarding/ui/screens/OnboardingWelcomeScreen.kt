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

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.leonlatsch.photok.BuildConfig
import dev.leonlatsch.photok.R
import dev.leonlatsch.photok.navigation.LocalNavigator
import dev.leonlatsch.photok.onboarding.ui.OnboardingRoute
import dev.leonlatsch.photok.onboarding.ui.OnboardingUiEvent
import dev.leonlatsch.photok.onboarding.ui.components.OnboardingNexButtonBar
import dev.leonlatsch.photok.ui.components.PhotoMosaicBackground
import dev.leonlatsch.photok.ui.theme.AppTheme
import dev.leonlatsch.photok.ui.theme.Dimens
import dev.leonlatsch.photok.ui.uicomponents.AppName

@Composable
fun OnboardingWelcomeScreen(
    handleUiEvent: (OnboardingUiEvent) -> Unit,
) {
    val navigator = LocalNavigator.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        PhotoMosaicBackground(
            bottomScrimMaxHeight = 500.dp,
            bottomScrimFadeStop = 0.35f,
            bottomScrimSolidStop = 0.6f,
        )

        Column(
            verticalArrangement = Arrangement.spacedBy(Dimens.spacingXLarge),
            modifier = Modifier.fillMaxSize(),
        ) {
            Spacer(Modifier.weight(1f))

            Column(
                modifier = Modifier.padding(horizontal = Dimens.spacingLarge),
            ) {
                AppName(
                    fontSize = 64.sp,
                    modifier = Modifier.clickable(BuildConfig.DEBUG) {
                        handleUiEvent(OnboardingUiEvent.SetupTestVault)
                    }
                )
                Spacer(Modifier.height(Dimens.spacingXSmall))
                Text(
                    text = stringResource(R.string.onboarding_welcome_tagline),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 20.sp,
                        lineHeight = 25.sp,
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(Dimens.spacingMedium),
                modifier = Modifier.padding(horizontal = Dimens.spacingLarge),
            ) {
                FeatureRow(
                    icon = R.drawable.ic_lock,
                    text = stringResource(R.string.onboarding_welcome_feature_encrypted),
                )
                FeatureRow(
                    icon = R.drawable.ic_eye_closed,
                    text = stringResource(R.string.onboarding_welcome_feature_hidden),
                )
                FeatureRow(
                    icon = R.drawable.ic_cloud_off,
                    text = stringResource(R.string.onboarding_welcome_feature_offline),
                )
            }

            OnboardingNexButtonBar(text = stringResource(R.string.onboarding_welcome_get_started)) {
                handleUiEvent(OnboardingUiEvent.GetStartedClicked)
                navigator.navigate(OnboardingRoute.SetupPassword)
            }
        }
    }
}

@Composable
private fun FeatureRow(
    @DrawableRes icon: Int,
    text: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.spacingMedium),
    ) {
        Surface(
            color = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            shape = CircleShape,
        ) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                modifier = Modifier
                    .padding(10.dp)
                    .size(20.dp),
            )
        }

        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontSize = 17.sp,
                lineHeight = 22.sp,
                letterSpacing = 0.sp,
            ),
            fontWeight = FontWeight.Medium,
        )
    }
}

@PreviewLightDark
@Composable
private fun OnboardingWelcomeScreenPreview() {
    AppTheme {
        OnboardingWelcomeScreen(
            handleUiEvent = {}
        )
    }
}
