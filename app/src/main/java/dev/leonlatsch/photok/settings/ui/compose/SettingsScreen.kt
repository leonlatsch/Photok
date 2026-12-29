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

package dev.leonlatsch.photok.settings.ui.compose

import android.annotation.SuppressLint
import android.content.Intent
import android.content.res.Configuration.UI_MODE_NIGHT_YES
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.leonlatsch.photok.BuildConfig
import dev.leonlatsch.photok.R
import dev.leonlatsch.photok.backup.domain.BackupStrategy
import dev.leonlatsch.photok.backup.ui.BackupBottomSheetDialogFragment
import dev.leonlatsch.photok.backup.ui.ConfirmPasswordDialog
import dev.leonlatsch.photok.databinding.BindingConverters
import dev.leonlatsch.photok.encryption.ui.BiometricUnlockViewModel
import dev.leonlatsch.photok.main.ui.navigation.AppRoute
import dev.leonlatsch.photok.main.ui.navigation.LocalMainMenuPadding
import dev.leonlatsch.photok.main.ui.navigation.ScrollToTopEffect
import dev.leonlatsch.photok.navigation.LocalNavigator
import dev.leonlatsch.photok.other.extensions.launchAndIgnoreTimer
import dev.leonlatsch.photok.other.extensions.show
import dev.leonlatsch.photok.other.extensions.startActivityAndIgnoreTimer
import dev.leonlatsch.photok.other.openUrl
import dev.leonlatsch.photok.other.sendEmail
import dev.leonlatsch.photok.other.setAppDesign
import dev.leonlatsch.photok.pro.intruderwarnings.rememberIntruderWarningCount
import dev.leonlatsch.photok.pro.navigation.ProRoute
import dev.leonlatsch.photok.pro.passwordattempts.BruteforceProtectionSheet
import dev.leonlatsch.photok.pro.paywall.PaywallSource
import dev.leonlatsch.photok.pro.paywall.ui.components.ProSettingsBanner
import dev.leonlatsch.photok.recovery.ui.RecoveryPhraseSheet
import dev.leonlatsch.photok.settings.data.Config
import dev.leonlatsch.photok.settings.domain.Preference
import dev.leonlatsch.photok.settings.domain.PreferenceSection
import dev.leonlatsch.photok.settings.domain.PrefsScreenConfig
import dev.leonlatsch.photok.settings.domain.models.SettingsEnum
import dev.leonlatsch.photok.settings.domain.models.SystemDesignEnum
import dev.leonlatsch.photok.settings.ui.SettingsActionKeys
import dev.leonlatsch.photok.settings.ui.changepassword.ChangePasswordSheet
import dev.leonlatsch.photok.settings.ui.decoyvault.DecoyVaultSheet
import dev.leonlatsch.photok.settings.ui.poisonpin.PoisonPinSheet
import dev.leonlatsch.photok.telemetry.ui.TelemetryExplanationSheet
import dev.leonlatsch.photok.ui.theme.AppTheme
import dev.leonlatsch.photok.ui.theme.Dimens
import dev.leonlatsch.photok.ui.uicomponents.ShimmerProBadge

val LocalPreferencesValues: ProvidableCompositionLocal<Map<String, *>> =
    compositionLocalOf { emptyMap<String, String>() }

fun createBackupFilename(): String {
    return "photok_backup_${BindingConverters.millisToFormattedDateConverter(System.currentTimeMillis())}.zip"
}

@SuppressLint("LocalContextGetResourceValueCall")
@Composable
fun SettingsCallbacks(
    viewModel: SettingsViewModel,
    biometricUnlockViewModel: BiometricUnlockViewModel,
) {
    val context = LocalContext.current
    val activity = LocalActivity.current as? AppCompatActivity
    val navigator = LocalNavigator.current

    val backupLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
            uri ?: return@rememberLauncherForActivityResult
            activity ?: return@rememberLauncherForActivityResult

            BackupBottomSheetDialogFragment.newInstance(
                uri,
                BackupStrategy.Name.Default
            ).show(activity.supportFragmentManager)
        }

    var showUsageDataSheet by rememberSaveable { mutableStateOf(false) }
    var showRecoveryPhraseSheet by rememberSaveable { mutableStateOf(false) }
    var showChangePasswordSheet by rememberSaveable { mutableStateOf(false) }
    var showPoisonPinSheet by rememberSaveable { mutableStateOf(false) }
    var showDecoyVaultSheet by rememberSaveable { mutableStateOf(false) }
    var showConfirmPasswordDialogForBackup by rememberSaveable { mutableStateOf(false) }
    var showConfirmPasswordDialogForReset by rememberSaveable { mutableStateOf(false) }
    var showBruteforceProtectionSheet by rememberSaveable {mutableStateOf(false) }

    LaunchedEffect(Unit) {
        activity ?: return@LaunchedEffect

        viewModel.registerPreferenceCallback(Config.SYSTEM_DESIGN) {
            it as SystemDesignEnum
            setAppDesign(it)
            true
        }

        viewModel.registerPreferenceCallback(SettingsActionKeys.KEY_ACTION_CHANGE_PASSWORD) {
            showChangePasswordSheet = true
            false
        }

        viewModel.registerPreferenceCallback(SettingsActionKeys.KEY_ACTION_POISON_PIN) {
            showPoisonPinSheet = true
            false
        }

        viewModel.registerPreferenceCallback(SettingsActionKeys.KEY_ACTION_DECOY_VAULT) {
            showDecoyVaultSheet = true
            false
        }

        viewModel.registerPreferenceCallback(Config.SECURITY_BIOMETRIC_AUTHENTICATION_ENABLED) {
            if (it as Boolean) {
                biometricUnlockViewModel.enableBiometricUnlock(activity)
            } else {
                biometricUnlockViewModel.disableBiometricUnlock()
            }
            false
        }

        viewModel.registerPreferenceCallback(SettingsActionKeys.KEY_ACTION_RECOVERY_PHRASE) {
            showRecoveryPhraseSheet = true
            false
        }

        viewModel.registerPreferenceCallback(SettingsActionKeys.KEY_ACTION_BRUTEFORCE_PROTECTION) {
            showBruteforceProtectionSheet = true
            false
        }

        viewModel.registerPreferenceCallback(SettingsActionKeys.KEY_ACTION_INTRUDER_WARNINGS) {
            navigator.navigate(ProRoute.IntruderWarnings)
            false
        }

        viewModel.registerPreferenceCallback(SettingsActionKeys.KEY_ACTION_LANGUAGE) {
            if (Build.VERSION.SDK_INT > Build.VERSION_CODES.TIRAMISU) {
                val intent = Intent(
                    Settings.ACTION_APP_LOCALE_SETTINGS,
                    "package:${context.packageName}".toUri()
                )
                context.startActivityAndIgnoreTimer(intent, activity)
            }
            false
        }

        viewModel.registerPreferenceCallback(SettingsActionKeys.KEY_ACTION_HIDE_APP) {
            navigator.navigate(AppRoute.HideApp)
            false
        }

        viewModel.registerPreferenceCallback(SettingsActionKeys.KEY_ACTION_RESET) {
            showConfirmPasswordDialogForReset = true
            false
        }

        viewModel.registerPreferenceCallback(SettingsActionKeys.KEY_ACTION_BACKUP) {
            showConfirmPasswordDialogForBackup = true
            false
        }

        viewModel.registerPreferenceCallback(SettingsActionKeys.KEY_ACTION_FEEDBACK) {
            val email = context.getString(R.string.settings_other_feedback_mail_emailaddress)
            val subject =
                "${context.getString(R.string.settings_other_feedback_mail_subject)} (App ${BuildConfig.VERSION_NAME} / Android ${Build.VERSION.RELEASE})"
            val text = context.getString(R.string.settings_other_feedback_mail_body)

            context.sendEmail(
                email = email,
                subject = subject,
                text = text,
                chooserTitle = context.getString(R.string.settings_other_feedback_title)
            )
            false
        }

        viewModel.registerPreferenceCallback(SettingsActionKeys.KEY_ACTION_SOURCECODE) {
            context.openUrl(context.getString(R.string.settings_other_sourcecode_url))
            false
        }

        viewModel.registerPreferenceCallback(SettingsActionKeys.KEY_ACTION_TELEMETRY) {
            showUsageDataSheet = true
            false
        }

        viewModel.registerPreferenceCallback(SettingsActionKeys.KEY_ACTION_WEBSITE) {
            context.openUrl(context.getString(R.string.about_photok_website_url))
            false
        }

        viewModel.registerPreferenceCallback(SettingsActionKeys.KEY_ACTION_PRIVACY_POLICY) {
            context.openUrl(context.getString(R.string.about_privacy_policy_url))
            false
        }

        viewModel.registerPreferenceCallback(SettingsActionKeys.KEY_ACTION_ACKNOWLEDGEMENTS) {
            navigator.navigate(AppRoute.Acknowledgements)
            false
        }

        viewModel.registerPreferenceCallback(SettingsActionKeys.KEY_ACTION_IMPRINT) {
            navigator.navigate(AppRoute.Imprint)
            false
        }
    }

    TelemetryExplanationSheet(
        visible = showUsageDataSheet,
        onDismissRequest = { showUsageDataSheet = false },
    )

    ConfirmPasswordDialog(
        visible = showConfirmPasswordDialogForBackup,
        subtitle = stringResource(R.string.backup_confirm_password),
        onSuccess = {
            backupLauncher.launchAndIgnoreTimer(
                createBackupFilename(),
                activity = activity,
            )

            showConfirmPasswordDialogForBackup = false
        },
        onDismissRequest = {
            showConfirmPasswordDialogForBackup = false
        }
    )

    ConfirmPasswordDialog(
        visible = showConfirmPasswordDialogForReset,
        subtitle = stringResource(R.string.settings_advanced_reset_confirmation),
        onSuccess = {
            viewModel.resetApp()

            showConfirmPasswordDialogForReset = false
        },
        onDismissRequest = {
            showConfirmPasswordDialogForReset = false
        }
    )

    if (showRecoveryPhraseSheet) {
        RecoveryPhraseSheet(
            onDismissRequest = { showRecoveryPhraseSheet = false },
        )
    }

    if (showChangePasswordSheet) {
        ChangePasswordSheet(
            onDismissRequest = { showChangePasswordSheet = false },
        )
    }

    if (showPoisonPinSheet) {
        PoisonPinSheet(
            onDismissRequest = { showPoisonPinSheet = false },
        )
    }

    if (showDecoyVaultSheet) {
        DecoyVaultSheet(
            onDismissRequest = { showDecoyVaultSheet = false },
        )
    }

    if (showBruteforceProtectionSheet) {
        BruteforceProtectionSheet(
            onDismissRequest = { showBruteforceProtectionSheet = false },
        )
    }
}

@Composable
fun SettingsScreen() {
    val viewModel = hiltViewModel<SettingsViewModel>()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val navigator = LocalNavigator.current

    val biometricUnlockViewModel = hiltViewModel<BiometricUnlockViewModel>()
    val intruderWarningCount = rememberIntruderWarningCount()

    CompositionLocalProvider(
        LocalPreferencesValues provides uiState.preferencesValues
    ) {
        SettingsContent(
            uiState = uiState,
            intruderWarningCount = intruderWarningCount,
            handleUiEvent = viewModel::handleUiEvent,
            onOpenDevSettings = { navigator.navigate(AppRoute.DevSettings) },
        )
        SettingsCallbacks(viewModel, biometricUnlockViewModel)
    }
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsContent(
    uiState: SettingsUiState,
    intruderWarningCount: Int,
    handleUiEvent: (SettingsUiEvent) -> Unit,
    onOpenDevSettings: () -> Unit,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val scrollState = rememberScrollState()

    ScrollToTopEffect(scrollBehavior.state) {
        scrollState.animateScrollTo(0)
    }

    Scaffold(
        topBar = {
            LargeTopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                actions = {
                    if (BuildConfig.DEBUG) {
                        IconButton(onClick = onOpenDevSettings) {
                            Icon(
                                painter = painterResource(R.drawable.ic_code),
                                contentDescription = "Dev Settings",
                            )
                        }
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { contentPadding ->
        SettingsPreferenceSections(
            sections = uiState.screenConfig.sections,
            proFeaturesActive = uiState.proFeaturesActive,
            intruderWarningCount = intruderWarningCount,
            handleUiEvent = handleUiEvent,
            scrollBehavior = scrollBehavior,
            scrollState = scrollState,
            contentPadding = PaddingValues(
                top = contentPadding.calculateTopPadding(),
                bottom = LocalMainMenuPadding.current.calculateBottomPadding(),
            ),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsPreferenceSections(
    sections: List<PreferenceSection>,
    proFeaturesActive: Boolean,
    intruderWarningCount: Int,
    handleUiEvent: (SettingsUiEvent) -> Unit,
    scrollBehavior: TopAppBarScrollBehavior,
    scrollState: ScrollState,
    contentPadding: PaddingValues,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(Dimens.spacingLarge),
        modifier = Modifier
            .nestedScroll(scrollBehavior.nestedScrollConnection)
            .verticalScroll(scrollState)
            .padding(contentPadding)
    ) {
        if (!proFeaturesActive) {
            ProSettingsBanner(
                modifier = Modifier.padding(horizontal = Dimens.spacingMedium)
            )
        }

        for (section in sections) {
            PreferenceSectionView(
                title = stringResource(section.title),
                summary = section.summary?.let { stringResource(it) },
            ) {
                section.preferences.forEachIndexed { index, preference ->
                    Box {
                        PreferenceItemSurface(
                            index = index,
                            count = section.preferences.size,
                        ) {
                            when (preference) {
                                is Preference.Simple -> {
                                    PreferenceView(
                                        icon = painterResource(preference.icon),
                                        title = stringResource(preference.title),
                                        summary = preference.summary?.let { stringResource(it) },
                                        paywallSource = preference.paywallSource,
                                        showProBadge = preference.showProBadge,
                                        badgeCount = if (preference.key == SettingsActionKeys.KEY_ACTION_INTRUDER_WARNINGS) {
                                            intruderWarningCount
                                        } else {
                                            0
                                        },
                                        onClick = {
                                            handleUiEvent(SettingsUiEvent.OnPreferenceClick(preference, null))
                                        },
                                        proFeaturesActive = proFeaturesActive,
                                    )
                                }

                                is Preference.Switch -> {
                                    PreferenceSwitchView(
                                        preference = preference,
                                        onSwitchChange = { value ->
                                            handleUiEvent(SettingsUiEvent.OnPreferenceClick(preference, value))
                                        },
                                        proFeaturesActive = proFeaturesActive,
                                    )
                                }

                                is Preference.Enum<*> -> {
                                    PreferenceEnumView(
                                        preference = preference,
                                        onItemSelected = { value ->
                                            handleUiEvent(SettingsUiEvent.OnPreferenceClick(preference, value))
                                        },
                                        proFeaturesActive = proFeaturesActive,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        DeveloperSection()

        SettingsFooter()
    }
}

@Composable
fun PreferenceSectionView(
    title: String,
    summary: String?,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier
                .padding(
                    horizontal = Dimens.spacingXxLarge
                )
        )

        if (summary != null) {
            Text(
                text = summary,
                fontSize = 16.sp,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier
                    .padding(
                        horizontal = Dimens.spacingXxLarge
                    )
            )
        }

        Spacer(modifier = Modifier.height(Dimens.spacingSmall))

        Column(
            modifier = Modifier.padding(horizontal = Dimens.spacingMedium)
        ) {
            content()
        }

    }
}

@Composable
fun PreferenceItemSurface(
    index: Int,
    count: Int,
    content: @Composable () -> Unit,
) {
    val shape = when {
        count == 1 -> RoundedCornerShape(18.dp)
        index == 0 -> RoundedCornerShape(18.dp, 18.dp, 6.dp, 6.dp)
        index == count - 1 -> RoundedCornerShape(6.dp, 6.dp, 18.dp, 18.dp)
        else -> RoundedCornerShape(6.dp)
    }

    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.padding(bottom = Dimens.spacingXxSmall),
        content = content,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T : SettingsEnum> PreferenceEnumView(
    preference: Preference.Enum<T>,
    onItemSelected: (T) -> Unit,
    proFeaturesActive: Boolean,
    modifier: Modifier = Modifier,
) {
    val preferencesValues = LocalPreferencesValues.current

    var showDialog by remember { mutableStateOf(false) }

    val rawValue = preferencesValues[preference.key] as? String ?: preference.default.value
    val value = preference.possibleValues.find { it.value == rawValue } ?: preference.default

    PreferenceView(
        icon = painterResource(preference.icon),
        title = stringResource(preference.title),
        summary = if (!proFeaturesActive) { // has pro
            preference.explanation?.let { stringResource(it) } ?: stringResource(value.label)
        } else {
            stringResource(value.label)
        },
        paywallSource = preference.paywallSource,
        showProBadge = preference.showProBadge,
        onClick = { showDialog = true },
        proFeaturesActive = proFeaturesActive,
        modifier = modifier,
    )

    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            confirmButton = {},
            dismissButton = {
                TextButton(
                    onClick = { showDialog = false },
                ) {
                    Text(stringResource(R.string.common_cancel))
                }
            },
            title = {
                Text(
                    text = stringResource(preference.title),
                )
            },
            text = {
                Column {
                    for (v in preference.possibleValues) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable {
                                    showDialog = false
                                    onItemSelected(v)
                                }
                        ) {
                            RadioButton(
                                selected = value == v,
                                onClick = {
                                    showDialog = false
                                    onItemSelected(v)
                                },
                            )

                            Text(
                                text = stringResource(v.label),
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            },
        )
    }
}

@Composable
fun PreferenceSwitchView(
    preference: Preference.Switch,
    onSwitchChange: (Boolean) -> Unit,
    proFeaturesActive: Boolean,
    modifier: Modifier = Modifier,
) {
    val preferencesValues = LocalPreferencesValues.current

    val summary = stringResource(preference.summary)
    val value = preferencesValues[preference.key] as? Boolean ?: preference.default

    PreferenceView(
        icon = painterResource(preference.icon),
        title = stringResource(preference.title),
        summary = summary,
        paywallSource = preference.paywallSource,
        showProBadge = preference.showProBadge,
        proFeaturesActive = proFeaturesActive,
        trailing = {
            Switch(
                checked = value,
                onCheckedChange = {
                    onSwitchChange(it)
                },
            )
        },
        onClick = {
            onSwitchChange(!value)
        },
        modifier = modifier
    )
}

@Composable
fun PreferenceView(
    icon: Painter,
    title: String,
    summary: String?,
    paywallSource: PaywallSource?,
    showProBadge: Boolean,
    proFeaturesActive: Boolean,
    modifier: Modifier = Modifier,
    badgeCount: Int = 0,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val navigator = LocalNavigator.current

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.spacingMedium),
        modifier = modifier
            .clickable(enabled = onClick != null) {
                if (paywallSource != null && !proFeaturesActive) {
                    navigator.navigate(ProRoute.Paywall(paywallSource))
                } else {
                    onClick?.invoke()
                }
            }
            .fillMaxWidth()
            .padding(
                horizontal = Dimens.spacingMedium,
                vertical = 12.dp,
            )
    ) {
        Surface(
            modifier = Modifier.size(36.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary,
        ) {
            Box(
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = icon,
                    contentDescription = null,
                    modifier = Modifier.padding(8.dp)
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
            )

            if (summary != null) {
                Text(
                    text = summary,
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.outline,
                )
            }
        }

        if (badgeCount > 0) {
            Badge(modifier = modifier) {
                Text(
                    text = badgeCount.toString(),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }

        } else if (showProBadge && !proFeaturesActive) {
            ShimmerProBadge()

        } else if (trailing != null) {
            trailing()
        }
    }
}

@Preview(heightDp = 1000)
@Composable
private fun Preview() {
    val context = LocalContext.current
    CompositionLocalProvider(LocalConfig provides Config(context)) {
        AppTheme {
            SettingsContent(
                uiState = SettingsUiState(
                    screenConfig = PrefsScreenConfig,
                ),
                intruderWarningCount = 0,
                handleUiEvent = {},
                onOpenDevSettings = {},
            )
        }
    }
}

@Preview(heightDp = 1000, uiMode = UI_MODE_NIGHT_YES)
@Composable
private fun PreviewDark() {
    val context = LocalContext.current
    CompositionLocalProvider(LocalConfig provides Config(context)) {
        AppTheme {
            SettingsContent(
                uiState = SettingsUiState(
                    screenConfig = PrefsScreenConfig,
                ),
                intruderWarningCount = 0,
                handleUiEvent = {},
                onOpenDevSettings = {},
            )
        }
    }
}
