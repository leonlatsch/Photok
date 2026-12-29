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

package dev.leonlatsch.photok.settings.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import dev.leonlatsch.photok.encryption.domain.models.VaultProtectionType
import dev.leonlatsch.photok.telemetry.domain.TelemetryEnabledByDefault
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlin.time.Duration.Companion.days


/**
 * Manages reading and writing with the config file.
 *
 * @since 1.0.0
 * @author Leon Latsch
 */
class Config(context: Context) {

    private val preferences: SharedPreferences = context.getSharedPreferences(FILE_NAME, MODE)

    val values: Map<String, *>
        get() = preferences.all

    val valuesFlow: Flow<Map<String, *>> = callbackFlow {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { sharedPreferences, _ ->
            trySend(sharedPreferences.all)
        }
        preferences.registerOnSharedPreferenceChangeListener(listener)

        trySend(preferences.all)

        awaitClose {
            preferences.unregisterOnSharedPreferenceChangeListener(listener)
        }
    }

    /**
     * Determines if the app has started before.
     */
    var systemFirstStart: Boolean
        get() = getBoolean(SYSTEM_FIRST_START, SYSTEM_FIRST_START_DEFAULT)
        set(value) = putBoolean(SYSTEM_FIRST_START, value)

    /**
     * The onboarding step to resume at. Null if no onboarding is in progress.
     */
    var systemOnboardingStep: String?
        get() = getString(SYSTEM_ONBOARDING_STEP, null)
        set(value) = putString(SYSTEM_ONBOARDING_STEP, value)

    /**
     * Telemetry values collected during the onboarding, kept so a resumed onboarding still reports them.
     */
    var systemOnboardingPasswordStrengthScore: Int?
        get() = getIntOrNull(SYSTEM_ONBOARDING_PASSWORD_STRENGTH_SCORE)
        set(value) = putIntOrNull(SYSTEM_ONBOARDING_PASSWORD_STRENGTH_SCORE, value)

    var systemOnboardingBiometricEnabledVia: String?
        get() = getString(SYSTEM_ONBOARDING_BIOMETRIC_ENABLED_VIA, null)
        set(value) = putString(SYSTEM_ONBOARDING_BIOMETRIC_ENABLED_VIA, value)

    var systemOnboardingRecoveryPhraseSavedTo: String?
        get() = getString(SYSTEM_ONBOARDING_RECOVERY_PHRASE_SAVED_TO, null)
        set(value) = putString(SYSTEM_ONBOARDING_RECOVERY_PHRASE_SAVED_TO, value)

    var systemOnboardingRecoveryPhraseWordCount: Int?
        get() = getIntOrNull(SYSTEM_ONBOARDING_RECOVERY_PHRASE_WORD_COUNT)
        set(value) = putIntOrNull(SYSTEM_ONBOARDING_RECOVERY_PHRASE_WORD_COUNT, value)

    var systemOnboardingImportClicked: Boolean
        get() = getBoolean(SYSTEM_ONBOARDING_IMPORT_CLICKED, SYSTEM_ONBOARDING_IMPORT_CLICKED_DEFAULT)
        set(value) = putBoolean(SYSTEM_ONBOARDING_IMPORT_CLICKED, value)

    /**
     * True if a recovery phrase was created for an existing vault and has not been shown to the user yet.
     */
    var systemShowRecoveryPhraseSheet: Boolean
        get() = getBoolean(SYSTEM_SHOW_RECOVERY_PHRASE_SHEET, SYSTEM_SHOW_RECOVERY_PHRASE_SHEET_DEFAULT)
        set(value) = putBoolean(SYSTEM_SHOW_RECOVERY_PHRASE_SHEET, value)

    /**
     * The version code of the last app version.
     * Updates after showing new features.
     */
    var systemLastFeatureVersionCode: Int
        get() = getInt(SYSTEM_LAST_FEATURE_VERSION_CODE, SYSTEM_LAST_FEATURE_VERSION_CODE_DEFAULT)
        set(value) = putInt(SYSTEM_LAST_FEATURE_VERSION_CODE, value)

    /**
     * Timestamp of the first app start. Null if not set yet.
     */
    var systemInstallDate: Long?
        get() = getLongOrNull(SYSTEM_INSTALL_DATE)
        set(value) = putLongOrNull(SYSTEM_INSTALL_DATE, value)

    /**
     * Version code of the app at the first app start. Null if not set yet.
     */
    var systemInstallVersionCode: Int?
        get() = getIntOrNull(SYSTEM_INSTALL_VERSION_CODE)
        set(value) = putIntOrNull(SYSTEM_INSTALL_VERSION_CODE, value)

    /*
     * Sets the app design to "light", "dark" or "system"
     */
    var systemDesign: String
        get() = getString(SYSTEM_DESIGN, SYSTEM_DESIGN_DEFAULT) ?: SYSTEM_DESIGN_DEFAULT
        set(value) = putString(SYSTEM_DESIGN, value)

    /**
     * Determines the start page of the gallery.
     */
    var galleryStartPage: String
        get() = getString(GALLERY_START_PAGE, GALLERY_START_PAGE_DEFAULT) ?: GALLERY_START_PAGE_DEFAULT
        set(value) = putString(GALLERY_START_PAGE, value)

    /**
     * Determines how albums are displayed in the albums screen.
     */
    var galleryAlbumsDisplayMode: String
        get() = getString(GALLERY_ALBUMS_DISPLAY_MODE, GALLERY_ALBUMS_DISPLAY_MODE_DEFAULT) ?: GALLERY_ALBUMS_DISPLAY_MODE_DEFAULT
        set(value) = putString(GALLERY_ALBUMS_DISPLAY_MODE, value)

    /**
     * Determines if screenshots should be allowed.
     */
    var securityAllowScreenshots: Boolean
        get() = getBoolean(SECURITY_ALLOW_SCREENSHOTS, SECURITY_ALLOW_SCREENSHOTS_DEFAULT)
        set(value) = putBoolean(SECURITY_ALLOW_SCREENSHOTS, value)

    /**
     * Timeout to auto lock when in background.
     */
    var securityLockTimeout: Int
        get() = getIntFromString(SECURITY_LOCK_TIMEOUT, SECURITY_LOCK_TIMEOUT_DEFAULT)
        set(value) = putString(SECURITY_LOCK_TIMEOUT, value.toString())

    /**
     * Launch code to launch from phone dialer.
     */
    var securityDialLaunchCode: String?
        get() = getString(SECURITY_DIAL_LAUNCH_CODE, SECURITY_DIAL_LAUNCH_CODE_DEFAULT)
        set(value) = putString(SECURITY_DIAL_LAUNCH_CODE, value!!)

    var securityPanicLock: String
        get() = getString(SECURITY_PANIC_LOCK, SECURITY_PANIC_LOCK_DEFAULT) ?: SECURITY_PANIC_LOCK_DEFAULT
        set(value) = putString(SECURITY_PANIC_LOCK, value)

    /**
     * Base64-encoded salt for the emergency (poison pill) PIN verifier. Null if none is set.
     */
    var securityPoisonPinSalt: String?
        get() = getString(SECURITY_POISON_PIN_SALT, null)
        set(value) = putString(SECURITY_POISON_PIN_SALT, value)

    /**
     * Base64-encoded SHA-256 verifier derived from the emergency PIN. Null if none is set.
     */
    var securityPoisonPinVerifier: String?
        get() = getString(SECURITY_POISON_PIN_VERIFIER, null)
        set(value) = putString(SECURITY_POISON_PIN_VERIFIER, value)

    /**
     * PBKDF2 iteration count used for the stored emergency PIN verifier.
     */
    var securityPoisonPinKdfIterations: Int?
        get() = getIntOrNull(SECURITY_POISON_PIN_KDF_ITERATIONS)
        set(value) = putIntOrNull(SECURITY_POISON_PIN_KDF_ITERATIONS, value)

    /**
     * Decoy scope VMK backup, encrypted under the primary VMK. Null if no decoy vault is set up.
     */
    var securityDecoyVmkBackup: String?
        get() = getString(SECURITY_DECOY_VMK_BACKUP, null)
        set(value) = preferences.edit(commit = true) { putString(SECURITY_DECOY_VMK_BACKUP, value) }

    /**
     * Poison scope VMK backup, encrypted under the primary VMK. Null if no poison credential is set up.
     */
    var securityPoisonVmkBackup: String?
        get() = getString(SECURITY_POISON_VMK_BACKUP, null)
        set(value) = preferences.edit(commit = true) { putString(SECURITY_POISON_VMK_BACKUP, value) }

    /**
     * Durable stage marker set while a poison activation/promotion is running, so it can be
     * resumed or finalized after a crash. Null, "wiping" or "installed".
     */
    var securityPoisonActivationStage: String?
        get() = getString(SECURITY_POISON_ACTIVATION_STAGE, null)
        set(value) = preferences.edit(commit = true) { putString(SECURITY_POISON_ACTIVATION_STAGE, value) }

    /**
     * Determines if files should be deleted after importing them.
     */
    var deleteImportedFiles: Boolean
        get() = getBoolean(ADVANCED_DELETE_IMPORTED_FILES, ADVANCED_DELETE_IMPORTED_FILES_DEFAULT)
        set(value) = putBoolean(ADVANCED_DELETE_IMPORTED_FILES, value)

    /**
     * Determines if files should be deleted after exporting them.
     */
    var deleteExportedFiles: Boolean
        get() = getBoolean(ADVANCED_DELETE_EXPORTED_FILES, ADVANCED_DELETE_EXPORTED_FILES_DEFAULT)
        set(value) = putBoolean(ADVANCED_DELETE_EXPORTED_FILES, value)

    var timestampLastRecoveryStart: Long
        get() = getLong(TIMESTAMP_LAST_RECOVERY_START, TIMESTAMP_LAST_RECOVERY_START_DEFAULT)
        set(value) = putLong(TIMESTAMP_LAST_RECOVERY_START, value)

    var biometricAuthenticationEnabled: Boolean
        get() = getBoolean(SECURITY_BIOMETRIC_AUTHENTICATION_ENABLED, SECURITY_BIOMETRIC_AUTHENTICATION_ENABLED_DEFAULT)
        set(value) = putBoolean(SECURITY_BIOMETRIC_AUTHENTICATION_ENABLED, value)

    var imageViewerLoopVideos: Boolean
        get() = getBoolean(IMAGE_VIEWER_LOOP_VIDEO, IMAGE_VIEWER_LOOP_VIDEO_DEFAULT)
        set(value) = putBoolean(IMAGE_VIEWER_LOOP_VIDEO, value)

    var imageViewerMuteVideoPlayer: Boolean
        get() = getBoolean(IMAGE_VIEWER_MUTE_VIDEO_PLAYER, IMAGE_VIEWER_MUTE_VIDEO_PLAYER_DEFAULT)
        set(value) = putBoolean(IMAGE_VIEWER_MUTE_VIDEO_PLAYER, value)

    var imageViewerPlaybackSpeed: Float
        get() = getFloat(IMAGE_VIEWER_PLAYBACK_SPEED, IMAGE_VIEWER_PLAYBACK_SPEED_DEFAULT)
        set(value) = putFloat(IMAGE_VIEWER_PLAYBACK_SPEED, value)

    var telemetryEnabled: Boolean
        get() = getBoolean(TELEMETRY_ENABLED, TelemetryEnabledByDefault)
        set(value) = putBoolean(TELEMETRY_ENABLED, value)

    var telemetryAskedForOptIn: Boolean
        get() = getBoolean(TELEMETRY_ASSSKED_FOR_OPT_IN, TELEMETRY_ASKED_FOR_OPT_IN_DEFAULT)
        set(value) = putBoolean(TELEMETRY_ASSSKED_FOR_OPT_IN, value)

    var inAppReviewLastRequestedAt: Long?
        get() {
            val lastRequestedAt = getLongOrNull(IN_APP_REVIEW_LAST_REQUESTED_AT)
            if (lastRequestedAt != null || !getBoolean(LEGACY_IN_APP_REVIEW_REQUESTED, false)) {
                return lastRequestedAt
            }

            val migratedLastRequestedAt = System.currentTimeMillis() -
                (IN_APP_REVIEW_COOLDOWN - 30.days).inWholeMilliseconds
            putLong(IN_APP_REVIEW_LAST_REQUESTED_AT, migratedLastRequestedAt)
            return migratedLastRequestedAt
        }
        set(value) = putLongOrNull(IN_APP_REVIEW_LAST_REQUESTED_AT, value)

    var proBannerDismissed: Boolean
        get() = getBoolean(PRO_BANNER_DISMISSED, PRO_BANNER_DISMISSED_DEFAULT)
        set(value) = putBoolean(PRO_BANNER_DISMISSED, value)

    // In memory flags
    var justFinishedSetup: Boolean = false
    var lastUsedUnlockMethod: VaultProtectionType? = null


    // --- Legacy

    var legacyCurrentlyMigrating: Boolean
        get() = getBoolean("legacy^currentlyMigrating", false)
        set(value) = putBoolean("legacy^currentlyMigrating", value)

    /**
     * Password hash to check when unlocking.
     */
    @Deprecated("Only needed for migration")
    var legacyPasswordHash: String?
        get() = getString(SECURITY_PASSWORD, SECURITY_PASSWORD_DEFAULT)
        set(value) = putString(SECURITY_PASSWORD, value)


    @Deprecated("Only needed for migration")
    var legacyUserSalt: String?
        get() = getString("user^salt", null)
        set(value) = putString("user^salt", value)

    // --- helpers

    fun setSecurityPoisonPinVerifier(salt: String, verifier: String, iterations: Int) {
        preferences.edit {
            putString(SECURITY_POISON_PIN_SALT, salt)
            putString(SECURITY_POISON_PIN_VERIFIER, verifier)
            putInt(SECURITY_POISON_PIN_KDF_ITERATIONS, iterations)
        }
    }

    fun clearSecurityPoisonPinVerifier() {
        preferences.edit {
            remove(SECURITY_POISON_PIN_SALT)
            remove(SECURITY_POISON_PIN_VERIFIER)
            remove(SECURITY_POISON_PIN_KDF_ITERATIONS)
        }
    }

    fun getString(key: String, default: String?) = preferences.getString(key, default)

    fun getInt(key: String, default: Int) = preferences.getInt(key, default)

    fun getIntFromString(key: String, default: Int): Int {
        val stringValue = preferences.getString(key, default.toString())
        return stringValue?.toInt() ?: default
    }

    fun getIntOrNull(key: String): Int? =
        if (preferences.contains(key)) preferences.getInt(key, 0) else null

    fun getLong(key: String, default: Long): Long = preferences.getLong(key, default)

    fun getLongOrNull(key: String): Long? =
        if (preferences.contains(key)) preferences.getLong(key, 0L) else null

    fun getBoolean(key: String, default: Boolean) = preferences.getBoolean(key, default)

    fun getFloat(key: String, default: Float) = preferences.getFloat(key, default)

    fun putString(key: String, value: String?) {
        preferences.edit {
            putString(key, value)
        }
    }

    fun putInt(key: String, value: Int) {
        preferences.edit {
            putInt(key, value)
        }
    }

    fun putIntOrNull(key: String, value: Int?) {
        preferences.edit {
            if (value == null) remove(key) else putInt(key, value)
        }
    }

    fun putBoolean(key: String, value: Boolean) {
        preferences.edit {
            putBoolean(key, value)
        }
    }

    fun putLong(key: String, value: Long) {
        preferences.edit {
            putLong(key, value)
        }
    }

    fun putLongOrNull(key: String, value: Long?) {
        preferences.edit {
            if (value == null) remove(key) else putLong(key, value)
        }
    }

    fun putFloat(key: String, value: Float) {
        preferences.edit {
            putFloat(key, value)
        }
    }

    // Single source of truth for config keys and defaults. Always use these constants
    companion object {
        /**
         * The filename used to store the preferences.
         */
        const val FILE_NAME = "dev.leonlatsch.photok_preferences"

        /**
         * Always use private mode to open preferences.
         */
        const val MODE = Context.MODE_PRIVATE

        const val SYSTEM_FIRST_START = "system^firstStart"
        const val SYSTEM_FIRST_START_DEFAULT = true

        const val SYSTEM_ONBOARDING_STEP = "system^onboardingStep"
        const val SYSTEM_ONBOARDING_PASSWORD_STRENGTH_SCORE = "system^onboardingPasswordStrengthScore"
        const val SYSTEM_ONBOARDING_BIOMETRIC_ENABLED_VIA = "system^onboardingBiometricEnabledVia"
        const val SYSTEM_ONBOARDING_RECOVERY_PHRASE_SAVED_TO = "system^onboardingRecoveryPhraseSavedTo"
        const val SYSTEM_ONBOARDING_RECOVERY_PHRASE_WORD_COUNT = "system^onboardingRecoveryPhraseWordCount"
        const val SYSTEM_ONBOARDING_IMPORT_CLICKED = "system^onboardingImportClicked"
        const val SYSTEM_ONBOARDING_IMPORT_CLICKED_DEFAULT = false

        const val SYSTEM_SHOW_RECOVERY_PHRASE_SHEET = "system^showRecoveryPhraseSheet"
        const val SYSTEM_SHOW_RECOVERY_PHRASE_SHEET_DEFAULT = false

        const val SYSTEM_LAST_FEATURE_VERSION_CODE = "system^lastFeatureVersionCode"
        const val SYSTEM_LAST_FEATURE_VERSION_CODE_DEFAULT = 0

        const val SYSTEM_INSTALL_DATE = "system^installDate"

        const val SYSTEM_INSTALL_VERSION_CODE = "system^installVersionCode"

        const val SYSTEM_DESIGN = "system^design"
        const val SYSTEM_DESIGN_DEFAULT = "system"

        const val GALLERY_START_PAGE = "gallery^startPage"
        const val GALLERY_START_PAGE_DEFAULT = "all_files"

        const val GALLERY_ALBUMS_DISPLAY_MODE = "gallery^albumsDisplayMode"
        const val GALLERY_ALBUMS_DISPLAY_MODE_DEFAULT = "grid"

        const val SECURITY_ALLOW_SCREENSHOTS = "security^allowScreenshots"
        const val SECURITY_ALLOW_SCREENSHOTS_DEFAULT = false

        const val SECURITY_PASSWORD = "security^password"
        const val SECURITY_PASSWORD_DEFAULT = ""

        const val SECURITY_LOCK_TIMEOUT = "security^lockTimeout"
        const val SECURITY_LOCK_TIMEOUT_DEFAULT = 300000

        const val SECURITY_DIAL_LAUNCH_CODE = "security^dialLaunchCode"
        const val SECURITY_DIAL_LAUNCH_CODE_DEFAULT = "1337"

        const val ADVANCED_DELETE_IMPORTED_FILES = "advanced^deleteImportedFiles"
        const val ADVANCED_DELETE_IMPORTED_FILES_DEFAULT = false

        const val ADVANCED_DELETE_EXPORTED_FILES = "advanced^deleteExportedFiles"
        const val ADVANCED_DELETE_EXPORTED_FILES_DEFAULT = false

        const val TIMESTAMP_LAST_RECOVERY_START = "internal^timestampLastRecoveryStart"
        const val TIMESTAMP_LAST_RECOVERY_START_DEFAULT = 0L

        const val SECURITY_BIOMETRIC_AUTHENTICATION_ENABLED = "security^biometricAuthenticationEnabled"
        const val SECURITY_BIOMETRIC_AUTHENTICATION_ENABLED_DEFAULT = false

        const val SECURITY_PANIC_LOCK = "security^panicLock"
        const val SECURITY_PANIC_LOCK_DEFAULT = "none"

        const val SECURITY_POISON_PIN_SALT = "security^poisonPinSalt"
        const val SECURITY_POISON_PIN_VERIFIER = "security^poisonPinVerifier"
        const val SECURITY_POISON_PIN_KDF_ITERATIONS = "security^poisonPinKdfIterations"

        const val SECURITY_DECOY_VMK_BACKUP = "security^decoyVmkBackup"
        const val SECURITY_POISON_VMK_BACKUP = "security^poisonVmkBackup"
        const val SECURITY_POISON_ACTIVATION_STAGE = "security^poisonActivationStage"


        const val IMAGE_VIEWER_LOOP_VIDEO = "imageViewer^loopVideo"
        const val IMAGE_VIEWER_LOOP_VIDEO_DEFAULT = false

        const val IMAGE_VIEWER_MUTE_VIDEO_PLAYER = "imageViewer^muteVideoPlayer"
        const val IMAGE_VIEWER_MUTE_VIDEO_PLAYER_DEFAULT = false

        const val IMAGE_VIEWER_PLAYBACK_SPEED = "imageViewer^playbackSpeed"
        const val IMAGE_VIEWER_PLAYBACK_SPEED_DEFAULT = 1f

        const val TELEMETRY_ENABLED = "telemetry^enabled"

        const val TELEMETRY_ASSSKED_FOR_OPT_IN = "telemetry^askedForOptIn"
        const val TELEMETRY_ASKED_FOR_OPT_IN_DEFAULT = false

        const val LEGACY_IN_APP_REVIEW_REQUESTED = "internal^inAppReviewRequested"
        const val IN_APP_REVIEW_LAST_REQUESTED_AT = "internal^inAppReviewLastRequestedAt"
        val IN_APP_REVIEW_COOLDOWN = 90.days

        const val PRO_BANNER_DISMISSED = "internal^proBannerDismissed"
        const val PRO_BANNER_DISMISSED_DEFAULT = false
    }
}
