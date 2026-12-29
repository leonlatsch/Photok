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
import org.junit.Assert.assertTrue
import org.junit.Test

class CredentialPolicyTest {

    @Test
    fun `accepts numeric, alphabetic, alphanumeric and special credentials`() {
        assertTrue(CredentialPolicy.isValid("0000"))
        assertTrue(CredentialPolicy.isValid("0042"))
        assertTrue(CredentialPolicy.isValid("abcd"))
        assertTrue(CredentialPolicy.isValid("a1B2c3"))
        assertTrue(CredentialPolicy.isValid("p@ss!#\$%"))
        assertTrue(CredentialPolicy.isValid("  leading and trailing  "))
        assertTrue(CredentialPolicy.isValid("a".repeat(128)))
    }

    @Test
    fun `rejects credentials outside length bounds`() {
        assertFalse(CredentialPolicy.isValid(""))
        assertFalse(CredentialPolicy.isValid("123"))
        assertFalse(CredentialPolicy.isValid("abc"))
        assertFalse(CredentialPolicy.isValid("a".repeat(129)))
    }
}
