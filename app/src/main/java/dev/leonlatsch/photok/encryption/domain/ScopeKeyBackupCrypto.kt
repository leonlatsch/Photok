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

import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import javax.inject.Inject
import kotlin.io.encoding.Base64

/**
 * Wraps secondary scope VMKs with the primary VMK using AES-256-GCM.
 *
 * Only a user who holds the unlocked primary vault master key can unwrap a secondary VMK backup.
 * The plaintext key is never stored in preferences.
 */
class ScopeKeyBackupCrypto @Inject constructor() {

    fun wrap(vmk: SecretKey, primaryVmk: SecretKey): String {
        val iv = ByteArray(IV_SIZE).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance(TRANSFORMATION).apply {
            init(Cipher.ENCRYPT_MODE, SecretKeySpec(primaryVmk.encoded, "AES"), GCMParameterSpec(TAG_BITS, iv))
        }
        val ciphertext = cipher.doFinal(vmk.encoded)
        return "$VERSION_PREFIX${Base64.encode(iv)}:${Base64.encode(ciphertext)}"
    }

    fun unwrap(encoded: String, primaryVmk: SecretKey): Result<SecretKey> = runCatching {
        require(encoded.startsWith(VERSION_PREFIX)) { "Unsupported key backup format" }
        val parts = encoded.removePrefix(VERSION_PREFIX).split(":")
        require(parts.size == 2) { "Malformed key backup" }

        val iv = Base64.decode(parts[0])
        val ciphertext = Base64.decode(parts[1])
        require(iv.size == IV_SIZE) { "Malformed key backup IV" }

        val cipher = Cipher.getInstance(TRANSFORMATION).apply {
            init(Cipher.DECRYPT_MODE, SecretKeySpec(primaryVmk.encoded, "AES"), GCMParameterSpec(TAG_BITS, iv))
        }
        val vmkBytes = cipher.doFinal(ciphertext)
        require(vmkBytes.size == KEY_SIZE) { "Malformed key backup" }
        SecretKeySpec(vmkBytes, "AES")
    }

    companion object {
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val VERSION_PREFIX = "v1:"
        private const val IV_SIZE = 12
        private const val TAG_BITS = 128
        private const val KEY_SIZE = 32
    }
}
