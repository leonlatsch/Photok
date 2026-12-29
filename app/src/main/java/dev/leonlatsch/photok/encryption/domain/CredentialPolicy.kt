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

/**
 * Validation rules for decoy and poison credentials.
 *
 * Credentials are opaque strings: numeric, alphabetic, alphanumeric and special characters are
 * all accepted. The value is never trimmed, normalized or converted to a number, so leading
 * zeros and whitespace are preserved exactly as typed.
 */
object CredentialPolicy {
    const val MIN_LENGTH = 4
    const val MAX_LENGTH = 128

    fun isValid(credential: String): Boolean = credential.length in MIN_LENGTH..MAX_LENGTH
}
