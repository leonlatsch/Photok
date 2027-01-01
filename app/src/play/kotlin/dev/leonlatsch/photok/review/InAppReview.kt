/*
 *   Copyright 2020-2027 Leon Latsch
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

package dev.leonlatsch.photok.review

import android.app.Activity
import android.content.Context
import android.widget.Toast
import com.google.android.play.core.review.ReviewManagerFactory
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.leonlatsch.photok.BuildConfig
import dev.leonlatsch.photok.settings.data.Config
import dev.leonlatsch.photok.telemetry.domain.Signal
import dev.leonlatsch.photok.telemetry.domain.TelemetryService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

class InAppReviewImpl @Inject constructor(
    private val config: Config,
    @ApplicationContext private val context: Context,
    private val appScope: CoroutineScope,
    private val telemetryService: TelemetryService,
) : InAppReview {

    override fun requestInAppReview(
        activity: Activity,
        trigger: ReviewTrigger,
        onFinished: () -> Unit,
    ) {
        if (isInOnboarding()) {
            onFinished()
            return
        }
        if (isInCooldown()) {
            onFinished()
            return
        }
        if (!trigger.meetsRequirements(context)) {
            onFinished()
            return
        }

        appScope.launch {
            delay(3.seconds)

            withContext(Dispatchers.Main) {
                if (BuildConfig.DEBUG) {
                    Toast.makeText(activity, "DEBUG Review Request", Toast.LENGTH_LONG).show()
                    onFinished()
                    return@withContext
                }

                val manager = ReviewManagerFactory.create(activity)
                val request = manager.requestReviewFlow()

                request.addOnCompleteListener { task ->
                    telemetryService.signal(
                        Signal.ReviewRequested,
                        mapOf("trigger" to trigger.name)
                    )

                    if (task.isSuccessful) {
                        manager.launchReviewFlow(activity, task.result)
                            .addOnCompleteListener {
                                config.inAppReviewLastRequestedAt = System.currentTimeMillis()
                                onFinished()
                            }
                    } else {
                        onFinished()
                    }
                }
            }
        }
    }

    private fun isInOnboarding(): Boolean = config.systemOnboardingStep != null

    private fun isInCooldown(): Boolean {
        val lastRequestedAt = config.inAppReviewLastRequestedAt ?: return false
        val elapsed = (System.currentTimeMillis() - lastRequestedAt).milliseconds
        return elapsed.isPositive() && elapsed < Config.IN_APP_REVIEW_COOLDOWN
    }
}
