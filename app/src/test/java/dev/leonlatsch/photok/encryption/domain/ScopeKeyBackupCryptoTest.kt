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

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import javax.crypto.spec.SecretKeySpec

class ScopeKeyBackupCryptoTest {

    private val crypto = ScopeKeyBackupCrypto()
    private val primaryVmk = SecretKeySpec(ByteArray(32) { 1 }, "AES")
    private val otherPrimaryVmk = SecretKeySpec(ByteArray(32) { 2 }, "AES")
    private val scopeVmk = SecretKeySpec(ByteArray(32) { 3 }, "AES")

    @Test
    fun `wrap and unwrap round trips the scope key`() {
        val backup = crypto.wrap(scopeVmk, primaryVmk)

        assertTrue(backup.startsWith("v1:"))
        val unwrapped = crypto.unwrap(backup, primaryVmk).getOrThrow()

        assertTrue(scopeVmk.encoded.contentEquals(unwrapped.encoded))
    }

    @Test
    fun `backup cannot be unwrapped with a different primary key`() {
        val backup = crypto.wrap(scopeVmk, primaryVmk)

        assertTrue(crypto.unwrap(backup, otherPrimaryVmk).isFailure)
    }

    @Test
    fun `tampered backup fails authentication`() {
        val backup = crypto.wrap(scopeVmk, primaryVmk)
        val tampered = backup.dropLast(1) + if (backup.last() == 'A') 'B' else 'A'

        assertTrue(crypto.unwrap(tampered, primaryVmk).isFailure)
        assertTrue(crypto.unwrap("not-a-backup", primaryVmk).isFailure)
        assertFalse(crypto.unwrap(backup, primaryVmk).isFailure)
    }

    @Test
    fun `each wrap uses a fresh iv`() {
        val first = crypto.wrap(scopeVmk, primaryVmk)
        val second = crypto.wrap(scopeVmk, primaryVmk)

        assertNotEquals(first, second)
    }
}
