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

package dev.leonlatsch.photok

import android.app.Application
import android.content.Intent
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import coil.memory.MemoryCache
import dagger.hilt.android.HiltAndroidApp
import dev.leonlatsch.photok.encryption.domain.SessionRepository
import dev.leonlatsch.photok.main.ui.MainActivity
import dev.leonlatsch.photok.model.io.ThumbnailMaintainer
import dev.leonlatsch.photok.model.repositories.CleanupDeadFilesUseCase
import dev.leonlatsch.photok.other.setAppDesign
import dev.leonlatsch.photok.pro.ProFeaturesLifecycle
import dev.leonlatsch.photok.pro.purchases.PurchaseService
import dev.leonlatsch.photok.recovery.ui.RecoveryPhraseExporter
import dev.leonlatsch.photok.settings.data.Config
import dev.leonlatsch.photok.settings.domain.models.SystemDesignEnum
import dev.leonlatsch.photok.telemetry.domain.TelemetryService
import dev.leonlatsch.photok.transcoding.di.EncryptedImageMemoryCache
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

/**
 * Base Application class.
 *
 * @since 1.0.0
 * @author Leon Latsch
 */
@HiltAndroidApp
class BaseApplication : Application(), DefaultLifecycleObserver {

    @Inject
    lateinit var purchaseService: PurchaseService

    @Inject
    lateinit var appScope: CoroutineScope

    @Inject
    lateinit var config: Config

    @Inject
    lateinit var sessionRepository: SessionRepository

    @Inject
    lateinit var cleanupDeadFilesUseCase: CleanupDeadFilesUseCase

    @Inject
    lateinit var thumbnailMaintainer: ThumbnailMaintainer

    @Inject
    lateinit var telemetryService: TelemetryService

    @Inject
    lateinit var proFeaturesLifecycle: ProFeaturesLifecycle

    @Inject
    lateinit var recoveryPhraseExporter: RecoveryPhraseExporter

    @EncryptedImageMemoryCache
    @Inject
    lateinit var encryptedImageMemoryCache: MemoryCache


    private var wentToBackgroundAt = 0L
    private var ignoreNextTimeout = false

    override fun onCreate() {
        super<Application>.onCreate()

        ProcessLifecycleOwner.get().lifecycle.addObserver(this)
        proFeaturesLifecycle.register(ProcessLifecycleOwner.get().lifecycle)

        telemetryService.setup()

        if (BuildConfig.DEBUG) {
            Timber.plant(Timber.DebugTree())
        }

        if (config.systemInstallDate == null) {
            config.systemInstallDate = System.currentTimeMillis()
        }
        if (config.systemInstallVersionCode == null) {
            config.systemInstallVersionCode = BuildConfig.VERSION_CODE
        }

        setAppDesign(SystemDesignEnum.fromValue(config.systemDesign))
        cleanupDeadFilesUseCase()
        thumbnailMaintainer.start()
        appScope.launch(Dispatchers.IO) { recoveryPhraseExporter.clearShareCache() }

        appScope.launch {
            var session = sessionRepository.get()

            sessionRepository.observe().collectLatest { newSession ->
                if (newSession == null && session != null) {
                    restartApp()
                }

                if (newSession != session || newSession == null) {
                    encryptedImageMemoryCache.clear()
                }

                session = newSession
            }
        }
    }

    override fun onDestroy(owner: LifecycleOwner) {
        super.onDestroy(owner)
        appScope.cancel()
        ProcessLifecycleOwner.get().lifecycle.removeObserver(this)
    }

    override fun onStart(owner: LifecycleOwner) {
        super.onStart(owner)

        if (ignoreNextTimeout) {
            ignoreNextTimeout = false
            return
        }

        if (config.securityLockTimeout != -1
            && wentToBackgroundAt != 0L
            && System.currentTimeMillis() - wentToBackgroundAt >= config.securityLockTimeout
        ) {
            sessionRepository.reset()
        }
    }

    override fun onStop(owner: LifecycleOwner) {
        super.onStop(owner)

        wentToBackgroundAt = System.currentTimeMillis()
    }

    /**
     * Ignore next check for lock timeout.
     */
    fun ignoreNextTimeout() {
        ignoreNextTimeout = true
    }

    /**
     * Reset the [EncryptionManager], set [applicationState] to [ApplicationState.LOCKED] and start [MainActivity] with NEW_TESK.
     */
    private fun restartApp() {
        val intent = Intent(this, MainActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
    }
}