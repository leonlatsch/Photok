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

package dev.leonlatsch.photok.encryption.domain

import dev.leonlatsch.photok.settings.data.Config
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.minutes

private const val TIMEOUT_NEVER = -1
private val EXTERNAL_ACTIVITY_TIMEOUT = 10.minutes

@Singleton
class AutoLockTimer @Inject constructor(
    private val config: Config,
) {

    private var wentToBackgroundAt: Long? = null
    private var externalActivityLaunched = false

    fun onExternalActivityLaunched() {
        externalActivityLaunched = true
    }

    fun onBackground(now: Long) {
        wentToBackgroundAt = now
    }

    fun shouldLockOnForeground(now: Long): Boolean {
        val backgroundedAt = wentToBackgroundAt ?: return false
        val lockTimeout = config.securityLockTimeout

        if (lockTimeout == TIMEOUT_NEVER) return false

        val timeout = if (externalActivityLaunched) {
            maxOf(lockTimeout.toLong(), EXTERNAL_ACTIVITY_TIMEOUT.inWholeMilliseconds)
        } else {
            lockTimeout.toLong()
        }

        return now - backgroundedAt >= timeout
    }

    fun onResumed() {
        externalActivityLaunched = false
    }
}
