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
package dev.leonlatsch.photok.settings.ui.imprint

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import dev.leonlatsch.photok.R
import dev.leonlatsch.photok.main.ui.navigation.LocalMainMenuPadding
import dev.leonlatsch.photok.navigation.LocalNavigator
import dev.leonlatsch.photok.other.openUrl
import dev.leonlatsch.photok.settings.domain.Imprint
import dev.leonlatsch.photok.settings.ui.compose.PreferenceItemSurface
import dev.leonlatsch.photok.settings.ui.compose.PreferenceSectionView
import dev.leonlatsch.photok.settings.ui.compose.PreferenceView
import dev.leonlatsch.photok.ui.theme.AppTheme
import dev.leonlatsch.photok.ui.theme.Dimens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImprintScreen() {
    val navigator = LocalNavigator.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.imprint_title)) },
                navigationIcon = {
                    IconButton(onClick = navigator::goBack) {
                        Icon(
                            painter = painterResource(R.drawable.ic_back),
                            contentDescription = stringResource(R.string.process_close),
                        )
                    }
                },
            )
        },
    ) { contentPadding ->
        Column(
            verticalArrangement = Arrangement.spacedBy(Dimens.spacingLarge),
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(
                    top = contentPadding.calculateTopPadding(),
                    bottom = LocalMainMenuPadding.current.calculateBottomPadding(),
                )
                .padding(vertical = Dimens.spacingLarge)
        ) {
            ProviderSection()
            ContactSection()
            VatSection()
        }
    }
}

@Composable
private fun ProviderSection() {
    PreferenceSectionView(
        title = stringResource(R.string.imprint_section_provider),
        summary = null,
    ) {
        PreferenceItemSurface(index = 0, count = 1) {
            SelectionContainer {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Dimens.spacingMedium, vertical = 12.dp)
                ) {
                    Text(
                        text = Imprint.NAME,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    for (line in Imprint.addressLines) {
                        Text(
                            text = line,
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ContactSection() {
    val context = LocalContext.current

    PreferenceSectionView(
        title = stringResource(R.string.imprint_section_contact),
        summary = null,
    ) {
        PreferenceItemSurface(index = 0, count = 2) {
            PreferenceView(
                icon = painterResource(R.drawable.ic_call),
                title = stringResource(R.string.imprint_phone),
                summary = Imprint.PHONE,
                paywallSource = null,
                showProBadge = false,
                proFeaturesActive = true,
                onClick = { context.openUrl(Imprint.PHONE_URL) },
            )
        }
        PreferenceItemSurface(index = 1, count = 2) {
            PreferenceView(
                icon = painterResource(R.drawable.ic_email),
                title = stringResource(R.string.imprint_email),
                summary = Imprint.EMAIL,
                paywallSource = null,
                showProBadge = false,
                proFeaturesActive = true,
                onClick = { context.openUrl(Imprint.EMAIL_URL) },
            )
        }
    }
}

@Composable
private fun VatSection() {
    PreferenceSectionView(
        title = stringResource(R.string.imprint_section_vat),
        summary = stringResource(R.string.imprint_vat_footer),
    ) {
        PreferenceItemSurface(index = 0, count = 1) {
            SelectionContainer {
                Text(
                    text = Imprint.VAT_ID,
                    style = MaterialTheme.typography.bodyLarge,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Dimens.spacingMedium, vertical = 12.dp)
                )
            }
        }
    }
}

@PreviewLightDark
@Composable
private fun ImprintScreenPreview() {
    AppTheme {
        ImprintScreen()
    }
}
