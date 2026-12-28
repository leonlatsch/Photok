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
import dev.leonlatsch.photok.encryption.domain.crypto.SALT_SIZE
import dev.leonlatsch.photok.encryption.domain.models.Kdf
import dev.leonlatsch.photok.encryption.domain.models.KekSpec
import dev.leonlatsch.photok.settings.data.Config
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.security.SecureRandom
import javax.inject.Inject
import kotlin.io.encoding.Base64

/**
 * Stores and verifies the emergency (poison pill) PIN.
 *
 * The PIN is never used to wrap the vault master key. Only a salted PBKDF2-derived verifier is
 * stored, so a short PIN cannot be used to recover the VMK even if the verifier leaks. The
 * verifier is domain-separated from the password KDF by hashing the derived key with SHA-256.
 */
class PoisonPinService @Inject constructor(
    private val config: Config,
    private val keyGen: KeyGen,
) {

    val isConfigured: Boolean
        get() = !config.securityPoisonPinSalt.isNullOrEmpty()
                && !config.securityPoisonPinVerifier.isNullOrEmpty()
                && config.securityPoisonPinKdfIterations != null

    fun isValidPin(pin: String): Boolean =
        pin.length in MIN_PIN_LENGTH..MAX_PIN_LENGTH && pin.all { it in '0'..'9' }

    suspend fun setPin(pin: String) {
        require(isValidPin(pin)) { "Emergency PIN must be $MIN_PIN_LENGTH to $MAX_PIN_LENGTH digits" }

        withContext(Dispatchers.Default) {
            val salt = ByteArray(SALT_SIZE).also { SecureRandom().nextBytes(it) }
            val iterations = KekSpec.Password.kdfIterations
            val verifier = deriveVerifier(pin, salt, iterations)

            config.setSecurityPoisonPinVerifier(
                salt = Base64.encode(salt),
                verifier = Base64.encode(verifier),
                iterations = iterations,
            )
        }
    }

    suspend fun clearPin() {
        config.clearSecurityPoisonPinVerifier()
    }

    /**
     * Returns true only if [pin] is the configured emergency PIN. Never throws on malformed
     * stored data; a broken verifier is treated as not matching.
     */
    suspend fun matches(pin: String): Boolean = withContext(Dispatchers.Default) {
        if (!isValidPin(pin)) {
            return@withContext false
        }

        val encodedSalt = config.securityPoisonPinSalt ?: return@withContext false
        val encodedVerifier = config.securityPoisonPinVerifier ?: return@withContext false
        val salt = runCatching { Base64.decode(encodedSalt) }.getOrNull()
            ?: return@withContext false
        val expected = runCatching { Base64.decode(encodedVerifier) }.getOrNull()
            ?: return@withContext false
        val iterations = config.securityPoisonPinKdfIterations

        if (salt.size != SALT_SIZE || expected.size != SHA256_SIZE || iterations == null || iterations <= 0) {
            return@withContext false
        }

        val actual = deriveVerifier(pin, salt, iterations)
        MessageDigest.isEqual(actual, expected)
    }

    private fun deriveVerifier(pin: String, salt: ByteArray, iterations: Int): ByteArray {
        val key = keyGen.derivePasswordKeyEncryptionKey(
            password = pin,
            salt = salt,
            kdf = Kdf.PBKDF2WithHmacSHA256,
            kdfIterations = iterations,
            keySize = KekSpec.Password.keySize,
        )

        return MessageDigest.getInstance("SHA-256").digest(key.encoded)
    }

    companion object {
        const val MIN_PIN_LENGTH = 4
        const val MAX_PIN_LENGTH = 8
        private const val SHA256_SIZE = 32
    }
}
