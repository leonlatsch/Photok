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

package dev.leonlatsch.photok.encryption.domain

import dev.leonlatsch.photok.encryption.domain.crypto.KeyGen
import dev.leonlatsch.photok.encryption.domain.models.KekSpec
import dev.leonlatsch.photok.settings.data.Config
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.util.Base64

@RunWith(RobolectricTestRunner::class)
class PoisonPinServiceTest {

    private val config = Config(RuntimeEnvironment.getApplication())
    private val service = PoisonPinService(config, KeyGen())

    @Before
    fun setup() {
        config.clearSecurityPoisonPinVerifier()
    }

    @Test
    fun `configured pin matches only the exact pin`() = runTest {
        assertFalse(service.isConfigured)
        assertFalse(service.matches("1234"))

        service.setPin("1234")

        assertTrue(service.isConfigured)
        assertTrue(service.matches("1234"))
        assertFalse(service.matches("1235"))
        assertFalse(service.matches("00001234"))
    }

    @Test
    fun `stored verifier is salted, derived and not the pin itself`() = runTest {
        service.setPin("1234")

        val salt = config.securityPoisonPinSalt
        val verifier = config.securityPoisonPinVerifier
        assertTrue(salt != null && salt.isNotEmpty())
        assertTrue(verifier != null && verifier.isNotEmpty())
        assertNotEquals("1234", salt)
        assertNotEquals("1234", verifier)
        assertEquals(KekSpec.Password.kdfIterations, config.securityPoisonPinKdfIterations)
    }

    @Test
    fun `changing pin invalidates old pin and stores a new salt`() = runTest {
        service.setPin("1234")
        val firstSalt = config.securityPoisonPinSalt

        service.setPin("5678")

        assertTrue(service.matches("5678"))
        assertFalse(service.matches("1234"))
        assertNotEquals(firstSalt, config.securityPoisonPinSalt)
    }

    @Test
    fun `clear pin removes all verifier data and stops matching`() = runTest {
        service.setPin("1234")

        service.clearPin()

        assertFalse(service.isConfigured)
        assertNull(config.securityPoisonPinSalt)
        assertNull(config.securityPoisonPinVerifier)
        assertNull(config.securityPoisonPinKdfIterations)
        assertFalse(service.matches("1234"))
    }

    @Test
    fun `invalid pin formats never match`() = runTest {
        service.setPin("1234")

        assertFalse(service.matches(""))
        assertFalse(service.matches("123"))
        assertFalse(service.matches("123456789"))
        assertFalse(service.matches("12a4"))
        assertFalse(service.matches("١٢٣٤"))
    }

    @Test
    fun `set pin rejects invalid formats`() = runTest {
        val invalidPins = listOf("", "123", "123456789", "12a4", "١٢٣٤")

        for (pin in invalidPins) {
            val error = runCatching { service.setPin(pin) }.exceptionOrNull()
            assertTrue("Expected invalid pin '$pin' to be rejected", error is IllegalArgumentException)
        }
        assertFalse(service.isConfigured)
    }

    @Test
    fun `malformed stored verifier never matches and does not throw`() = runTest {
        val wrongSizeSalt = Base64.getEncoder().encodeToString(ByteArray(4))
        val wrongSizeVerifier = Base64.getEncoder().encodeToString(ByteArray(16))
        config.setSecurityPoisonPinVerifier(wrongSizeSalt, wrongSizeVerifier, KekSpec.Password.kdfIterations)

        assertFalse(service.matches("1234"))

        config.setSecurityPoisonPinVerifier("not-base64", "not-base64", KekSpec.Password.kdfIterations)

        assertFalse(service.matches("1234"))
    }
}
