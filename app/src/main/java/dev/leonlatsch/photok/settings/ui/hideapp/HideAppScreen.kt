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
package dev.leonlatsch.photok.settings.ui.hideapp

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.fragment.app.FragmentActivity
import dev.leonlatsch.photok.R
import dev.leonlatsch.photok.main.ui.navigation.LocalMainMenuPadding
import dev.leonlatsch.photok.navigation.LocalNavigator
import dev.leonlatsch.photok.other.extensions.show
import dev.leonlatsch.photok.settings.ui.compose.PreferenceItemSurface
import dev.leonlatsch.photok.settings.ui.compose.PreferenceView
import dev.leonlatsch.photok.ui.theme.Dimens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HideAppScreen() {
    val navigator = LocalNavigator.current
    val activity = LocalActivity.current as? FragmentActivity
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    var showSecretLaunchCodeDialog by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        topBar = {
            LargeTopAppBar(
                title = { Text(stringResource(R.string.settings_security_hide_app_title)) },
                navigationIcon = {
                    IconButton(onClick = navigator::goBack) {
                        Icon(
                            painter = painterResource(R.drawable.ic_back),
                            contentDescription = stringResource(R.string.process_close),
                        )
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { contentPadding ->
        Column(
            verticalArrangement = Arrangement.spacedBy(Dimens.spacingLarge),
            modifier = Modifier
                .nestedScroll(scrollBehavior.nestedScrollConnection)
                .verticalScroll(rememberScrollState())
                .padding(
                    top = contentPadding.calculateTopPadding(),
                    bottom = LocalMainMenuPadding.current.calculateBottomPadding(),
                )
                .padding(vertical = Dimens.spacingLarge)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = Dimens.spacingMedium)
            ) {
                PreferenceItemSurface(index = 0, count = 2) {
                    PreferenceView(
                        icon = painterResource(R.drawable.ic_app_blocking),
                        title = stringResource(R.string.settings_security_hide_app_title),
                        summary = stringResource(R.string.settings_security_hide_app_summary),
                        paywallSource = null,
                        showProBadge = false,
                        proFeaturesActive = true,
                        onClick = {
                            activity ?: return@PreferenceView
                            ToggleAppVisibilityDialog().show(activity.supportFragmentManager)
                        },
                    )
                }
                PreferenceItemSurface(index = 1, count = 2) {
                    PreferenceView(
                        icon = painterResource(R.drawable.ic_dialpad),
                        title = stringResource(R.string.settings_security_launch_code_title),
                        summary = stringResource(R.string.settings_security_launch_code_summary),
                        paywallSource = null,
                        showProBadge = false,
                        proFeaturesActive = true,
                        onClick = { showSecretLaunchCodeDialog = true },
                    )
                }
            }
        }
    }

    SecretLaunchCodeDialog(
        show = showSecretLaunchCodeDialog,
        onDismissRequest = { showSecretLaunchCodeDialog = false },
    )
}
