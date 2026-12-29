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

package dev.leonlatsch.photok.settings.domain

import android.os.Build
import dev.leonlatsch.photok.R

val PrefsScreenConfig = PreferenceScreenConfig(
    sections = listOf(
        PreferenceSection(
            title = R.string.settings_category_general,
            summary = null,
            preferences = listOfNotNull(
                AppPreferences.SystemDesign,
                AppPreferences.GalleryStartPage,
                AppPreferences.Language.takeIf { Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU },
                AppPreferences.Screenshots,
                ProPreferences.PanicLock,
            ),
        ),
        PreferenceSection(
            title = R.string.settings_category_security,
            summary = null,
            preferences = listOf(
                AppPreferences.ChangePassword,
                AppPreferences.PoisonPin,
                AppPreferences.DecoyVault,
                AppPreferences.RecoveryPhrase,
                AppPreferences.Biometric,
                AppPreferences.LockTimeout,
                ProPreferences.BruteforceProtection,
                ProPreferences.IntruderWarnings,
            ),
        ),
        PreferenceSection(
            title = R.string.settings_category_advanced,
            summary = R.string.settings_category_advanced_summary,
            preferences = listOf(
                AppPreferences.Backup,
                AppPreferences.HideApp,
                AppPreferences.DeleteImportedFiles,
                AppPreferences.DeleteExportedFiles,
                AppPreferences.Reset,
            ),
        ),
        PreferenceSection(
            title = R.string.settings_category_support,
            summary = null,
            preferences = listOf(
                AppPreferences.Feedback,
                AppPreferences.Telemetry,
            ),
        ),
        PreferenceSection(
            title = R.string.settings_other_about_title,
            summary = null,
            preferences = listOf(
                AppPreferences.Website,
                AppPreferences.SourceCode,
                AppPreferences.Acknowledgements,
                AppPreferences.PrivacyPolicy,
                AppPreferences.Imprint,
            ),
        ),
    ),
)
