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

package dev.leonlatsch.photok.settings.ui.acknowledgements

/**
 * State of the acknowledgements screen.
 *
 * @since 1.2.0
 * @author Leon Latsch
 */
data class AcknowledgementsUiState(
    val contributors: List<Contributor> = emptyList(),
    val iconCreditsHtml: String = "",
)

/**
 * A single contributor, ready to be displayed.
 */
data class Contributor(
    val name: String,
    val contribution: String,
    val contact: String,
    val website: String,
    val websiteUrl: String,
)
