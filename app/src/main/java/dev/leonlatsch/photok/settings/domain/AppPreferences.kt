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

import dev.leonlatsch.photok.R
import dev.leonlatsch.photok.settings.data.Config
import dev.leonlatsch.photok.settings.data.Config.Companion.GALLERY_START_PAGE
import dev.leonlatsch.photok.settings.data.Config.Companion.SECURITY_ALLOW_SCREENSHOTS
import dev.leonlatsch.photok.settings.data.Config.Companion.SECURITY_ALLOW_SCREENSHOTS_DEFAULT
import dev.leonlatsch.photok.settings.data.Config.Companion.SECURITY_BIOMETRIC_AUTHENTICATION_ENABLED
import dev.leonlatsch.photok.settings.data.Config.Companion.SECURITY_BIOMETRIC_AUTHENTICATION_ENABLED_DEFAULT
import dev.leonlatsch.photok.settings.data.Config.Companion.SYSTEM_DESIGN
import dev.leonlatsch.photok.settings.domain.models.StartPage
import dev.leonlatsch.photok.settings.domain.models.SystemDesignEnum
import dev.leonlatsch.photok.settings.ui.SettingsActionKeys
import dev.leonlatsch.photok.settings.domain.models.LockTimeout as LockTimeoutEnum

object AppPreferences {

    // App section
    val SystemDesign = Preference.Enum(
        key = SYSTEM_DESIGN,
        icon = R.drawable.ic_brush,
        title = R.string.settings_app_design_title,
        default = SystemDesignEnum.System,
        possibleValues = SystemDesignEnum.entries,
    )
    val GalleryStartPage = Preference.Enum(
        key = GALLERY_START_PAGE,
        icon = R.drawable.ic_gallery_thumbnail,
        title = R.string.settings_gallery_start_page_title,
        default = StartPage.AllFiles,
        possibleValues = StartPage.entries,
    )
    val Language = Preference.Simple(
        key = SettingsActionKeys.KEY_ACTION_LANGUAGE,
        icon = R.drawable.ic_globe,
        title = R.string.settings_app_language_title,
        summary = R.string.settings_app_language_summary,
    )
    val Screenshots = Preference.Switch(
        key = SECURITY_ALLOW_SCREENSHOTS,
        icon = R.drawable.ic_screen_lock,
        title = R.string.settings_security_allow_screenshots_title,
        summary = R.string.settings_security_allow_screenshots_summary,
        default = SECURITY_ALLOW_SCREENSHOTS_DEFAULT,
    )
    val HideApp = Preference.Simple(
        key = SettingsActionKeys.KEY_ACTION_HIDE_APP,
        icon = R.drawable.ic_app_blocking,
        title = R.string.settings_security_hide_app_title,
        summary = R.string.settings_security_hide_app_summary,
    )

    // Security section
    val ChangePassword = Preference.Simple(
        key = SettingsActionKeys.KEY_ACTION_CHANGE_PASSWORD,
        icon = R.drawable.ic_password,
        title = R.string.change_password_title,
        summary = R.string.settings_security_change_password_summary,
    )
    val PoisonPin = Preference.Simple(
        key = SettingsActionKeys.KEY_ACTION_POISON_PIN,
        icon = R.drawable.ic_lock,
        title = R.string.settings_security_poison_pin_title,
        summary = R.string.settings_security_poison_pin_summary,
    )
    val DecoyVault = Preference.Simple(
        key = SettingsActionKeys.KEY_ACTION_DECOY_VAULT,
        icon = R.drawable.ic_lock,
        title = R.string.settings_security_decoy_vault_title,
        summary = R.string.settings_security_decoy_vault_summary,
    )
    val RecoveryPhrase = Preference.Simple(
        key = SettingsActionKeys.KEY_ACTION_RECOVERY_PHRASE,
        icon = R.drawable.ic_key,
        title = R.string.settings_security_recovery_phrase_title,
        summary = R.string.settings_security_recovery_phrase_summary,
    )
    val Biometric = Preference.Switch(
        key = SECURITY_BIOMETRIC_AUTHENTICATION_ENABLED,
        icon = R.drawable.ic_fingerprint,
        title = R.string.settings_security_biometric_title,
        summary = R.string.settings_security_biometric_summary,
        default = SECURITY_BIOMETRIC_AUTHENTICATION_ENABLED_DEFAULT,
    )
    val LockTimeout = Preference.Enum(
        key = Config.SECURITY_LOCK_TIMEOUT,
        icon = R.drawable.ic_schedule,
        title = R.string.settings_security_timeout_title,
        default = LockTimeoutEnum.FiveMinute,
        possibleValues = LockTimeoutEnum.entries,
    )

    // Advanced section
    val Backup = Preference.Simple(
        key = SettingsActionKeys.KEY_ACTION_BACKUP,
        icon = R.drawable.ic_save_as,
        title = R.string.settings_advanced_backup_title,
        summary = R.string.settings_advanced_backup_summary,
    )
    val DeleteImportedFiles = Preference.Switch(
        key = Config.ADVANCED_DELETE_IMPORTED_FILES,
        icon = R.drawable.ic_delete,
        title = R.string.settings_advanced_delete_imported_title,
        summary = R.string.settings_advanced_delete_imported_summary,
        default = Config.ADVANCED_DELETE_IMPORTED_FILES_DEFAULT,
    )
    val DeleteExportedFiles = Preference.Switch(
        key = Config.ADVANCED_DELETE_EXPORTED_FILES,
        icon = R.drawable.ic_delete,
        title = R.string.settings_advanced_delete_exported_title,
        summary = R.string.settings_advanced_delete_exported_summary,
        default = Config.ADVANCED_DELETE_EXPORTED_FILES_DEFAULT,
    )
    val Reset = Preference.Simple(
        key = SettingsActionKeys.KEY_ACTION_RESET,
        icon = R.drawable.ic_warning,
        title = R.string.settings_advanced_reset_title,
        summary = R.string.settings_advanced_reset_summary,
    )

    // Support section
    val Feedback = Preference.Simple(
        key = SettingsActionKeys.KEY_ACTION_FEEDBACK,
        icon = R.drawable.ic_feedback,
        title = R.string.settings_other_feedback_title,
        summary = R.string.settings_other_feedback_summary,
    )
    val Telemetry = Preference.Simple(
        key = SettingsActionKeys.KEY_ACTION_TELEMETRY,
        icon = R.drawable.ic_bar_chart,
        title = R.string.settings_analytics_title,
        summary = R.string.settings_analytics_summary,
    )

    // About section
    val Website = Preference.Simple(
        key = SettingsActionKeys.KEY_ACTION_WEBSITE,
        icon = R.drawable.ic_web,
        title = R.string.about_website,
        summary = R.string.about_website_summary,
    )
    val SourceCode = Preference.Simple(
        key = SettingsActionKeys.KEY_ACTION_SOURCECODE,
        icon = R.drawable.ic_code,
        title = R.string.settings_other_sourcecode_title,
        summary = R.string.settings_other_sourcecode_summary,
    )
    val Acknowledgements = Preference.Simple(
        key = SettingsActionKeys.KEY_ACTION_ACKNOWLEDGEMENTS,
        icon = R.drawable.ic_favorite,
        title = R.string.about_acknowledgements,
        summary = R.string.about_acknowledgements_summary,
    )
    val PrivacyPolicy = Preference.Simple(
        key = SettingsActionKeys.KEY_ACTION_PRIVACY_POLICY,
        icon = R.drawable.ic_shield_check,
        title = R.string.about_privacy_policy,
        summary = null,
    )
    val Imprint = Preference.Simple(
        key = SettingsActionKeys.KEY_ACTION_IMPRINT,
        icon = R.drawable.ic_account_balance,
        title = R.string.imprint_title,
        summary = null,
    )
}
