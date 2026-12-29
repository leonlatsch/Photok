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

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.leonlatsch.photok.encryption.domain.ResetVaultUseCase
import dev.leonlatsch.photok.encryption.domain.SessionRepository
import dev.leonlatsch.photok.encryption.domain.models.VaultScope
import dev.leonlatsch.photok.pro.purchases.PurchaseService
import dev.leonlatsch.photok.settings.data.Config
import dev.leonlatsch.photok.settings.domain.Preference
import dev.leonlatsch.photok.settings.domain.PreferenceScreenConfig
import dev.leonlatsch.photok.settings.domain.PrefsScreenConfig
import dev.leonlatsch.photok.settings.domain.models.SettingsEnum
import dev.leonlatsch.photok.settings.ui.SettingsActionKeys
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Preferences hidden while the isolated decoy vault is unlocked so real security
 * configuration and cross-vault management are never exposed or modified.
 */
private val DECOY_HIDDEN_PREFERENCE_KEYS = setOf(
    SettingsActionKeys.KEY_ACTION_CHANGE_PASSWORD,
    SettingsActionKeys.KEY_ACTION_POISON_PIN,
    SettingsActionKeys.KEY_ACTION_DECOY_VAULT,
    SettingsActionKeys.KEY_ACTION_RECOVERY_PHRASE,
    SettingsActionKeys.KEY_ACTION_BACKUP,
    SettingsActionKeys.KEY_ACTION_RESET,
    SettingsActionKeys.KEY_ACTION_HIDE_APP,
    SettingsActionKeys.KEY_ACTION_BRUTEFORCE_PROTECTION,
    SettingsActionKeys.KEY_ACTION_INTRUDER_WARNINGS,
    Config.SECURITY_BIOMETRIC_AUTHENTICATION_ENABLED,
    Config.SECURITY_LOCK_TIMEOUT,
    Config.SECURITY_ALLOW_SCREENSHOTS,
)

private fun PreferenceScreenConfig.forScope(scope: VaultScope?): PreferenceScreenConfig {
    if (scope != VaultScope.DECOY) return this
    return PreferenceScreenConfig(
        sections = sections.mapNotNull { section ->
            val filtered = section.preferences.filterNot { it.key in DECOY_HIDDEN_PREFERENCE_KEYS }
            if (filtered.isEmpty()) null else section.copy(preferences = filtered)
        }
    )
}

data class SettingsUiState(
    val screenConfig: PreferenceScreenConfig = PrefsScreenConfig,
    val preferencesValues: Map<String, *> = emptyMap<String, String>(),
    val proFeaturesActive: Boolean = false,
) {
}

sealed interface SettingsUiEvent {
    data class OnPreferenceClick(val preference: Preference, val value: Any?) : SettingsUiEvent
}

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val config: Config,
    private val app: Application,
    private val resetVaultUseCase: ResetVaultUseCase,
    private val proFeaturesActive: PurchaseService,
    private val sessionRepository: SessionRepository,
) : ViewModel() {

    val uiState = combine(
        config.valuesFlow,
        proFeaturesActive.observe(),
        sessionRepository.observe(),
    ) { values, proFeaturesActive, session ->
        SettingsUiState(
            screenConfig = PrefsScreenConfig.forScope(session?.scope),
            preferencesValues = values,
            proFeaturesActive = proFeaturesActive,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(),
        initialValue = SettingsUiState(
            screenConfig = PrefsScreenConfig.forScope(sessionRepository.get()?.scope),
            preferencesValues = config.values,
            proFeaturesActive = proFeaturesActive.get(),
        ),
    )

    fun handleUiEvent(event: SettingsUiEvent) {
        when (event) {
            is SettingsUiEvent.OnPreferenceClick -> {
                val proceed = callbacks[event.preference.key]?.invoke(event.value) ?: true

                if (!proceed) {
                    return
                }

                when (event.preference) {

                    is Preference.Enum<*> -> config.putString(
                        event.preference.key,
                        (event.value as SettingsEnum).value
                    )

                    is Preference.Switch -> config.putBoolean(
                        event.preference.key,
                        event.value as Boolean
                    )

                    is Preference.Simple -> Unit
                }
            }
        }
    }


    fun registerPreferenceCallback(key: String, callback: (value: Any?) -> Boolean) {
        callbacks[key] = callback
    }

    private val callbacks: MutableMap<String, (value: Any?) -> Boolean> = mutableMapOf()

    fun resetApp() = viewModelScope.launch {
        resetVaultUseCase()
    }
}