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
import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

class AutoLockTimerTest {

    private val fiveMinutes = 5.minutes.inWholeMilliseconds
    private val nineMinutes = 9.minutes.inWholeMilliseconds
    private val tenMinutes = 10.minutes.inWholeMilliseconds
    private val threeHours = 3.hours.inWholeMilliseconds

    @Test
    fun `does not lock on the first start`() {
        assertFalse(timer(lockTimeout = 0).shouldLockOnForeground(now = threeHours))
    }

    @Test
    fun `locks once the timeout is reached`() {
        val timer = timer(lockTimeout = fiveMinutes.toInt())
        timer.onBackground(now = 0)

        assertFalse(timer.shouldLockOnForeground(now = fiveMinutes - 1))
        assertTrue(timer.shouldLockOnForeground(now = fiveMinutes))
    }

    @Test
    fun `never locks when the timeout is disabled`() {
        val timer = timer(lockTimeout = -1)
        timer.onExternalActivityLaunched()
        timer.onBackground(now = 0)

        assertFalse(timer.shouldLockOnForeground(now = threeHours))
    }

    @Test
    fun `picking files does not lock even with an immediate timeout`() {
        val timer = timer(lockTimeout = 0)
        timer.onExternalActivityLaunched()
        timer.onBackground(now = 0)

        assertFalse(timer.shouldLockOnForeground(now = nineMinutes))
    }

    @Test
    fun `locks when a picker was left open for too long`() {
        val timer = timer(lockTimeout = fiveMinutes.toInt())
        timer.onExternalActivityLaunched()
        timer.onBackground(now = 0)

        assertTrue(timer.shouldLockOnForeground(now = tenMinutes))
    }

    @Test
    fun `a picker only extends the timeout once`() {
        val timer = timer(lockTimeout = 0)
        timer.onExternalActivityLaunched()
        timer.onBackground(now = 0)
        timer.shouldLockOnForeground(now = 1)
        timer.onResumed()

        timer.onBackground(now = 2)

        assertTrue(timer.shouldLockOnForeground(now = 3))
    }

    @Test
    fun `a dialog that never sent the app to the background does not extend a later timeout`() {
        val timer = timer(lockTimeout = fiveMinutes.toInt())
        timer.onExternalActivityLaunched()
        timer.onResumed()

        timer.onBackground(now = 0)

        assertTrue(timer.shouldLockOnForeground(now = fiveMinutes))
    }

    private fun timer(lockTimeout: Int) = AutoLockTimer(
        config = mockk<Config> { every { securityLockTimeout } returns lockTimeout },
    )
}
