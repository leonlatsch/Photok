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
package dev.leonlatsch.photok.settings.domain

object Imprint {
    const val NAME = "Leon Latsch"
    val addressLines = listOf(
        "c/o Werneburg Internet Marketing und Publikations-Service",
        "Philipp-Kühner-Straße 2",
        "99817 Eisenach",
    )
    const val PHONE = "+49 (0) 179 1567327"
    const val PHONE_URL = "tel:+491791567327"
    const val EMAIL = "hello@photok.app"
    const val EMAIL_URL = "mailto:hello@photok.app"
    const val VAT_ID = "DE465591806"
}
