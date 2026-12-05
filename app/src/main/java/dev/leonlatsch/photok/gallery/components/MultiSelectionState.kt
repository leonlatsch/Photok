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

package dev.leonlatsch.photok.gallery.components

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember

@Composable
fun rememberMultiSelectionState(items: List<String>) = remember(items) {
    MultiSelectionState(items)
}

@Composable
fun MultiSelectionBackHandler(state: MultiSelectionState) {
    BackHandler(enabled = state.isActive.value) {
        state.cancelSelection()
    }
}

class MultiSelectionState(
    private val allItems: List<String>,
) {

    var isActive = mutableStateOf(false)
    var selectedItems = mutableStateOf(emptyList<String>())
    val showMore = mutableStateOf(false)

    private var dragBase: List<String>? = null
    private var dragSelects = true

    fun selectAll() {
        isActive.value = true
        selectedItems.value = allItems

    }
    fun cancelSelection() {
        isActive.value = false
        selectedItems.value = emptyList()
        dragBase = null
    }

    fun beginDrag(anchor: String) {
        isActive.value = true
        dragBase = selectedItems.value
        dragSelects = anchor !in selectedItems.value
        updateDrag(listOf(anchor))
    }

    fun updateDrag(range: List<String>) {
        val base = dragBase ?: return
        selectedItems.value = if (dragSelects) {
            base + range.filterNot { it in base }
        } else {
            base - range.toSet()
        }
    }

    fun endDrag() {
        dragBase = null
        if (selectedItems.value.isEmpty()) {
            isActive.value = false
        }
    }
    fun selectItem(uuid: String) {
        isActive.value = true
        selectedItems.value += uuid
    }
    fun deselectItem(uuid: String) {
        if (selectedItems.value.size == 1) {
            isActive.value = false
        }

        selectedItems.value -= uuid
    }

    fun showMore() {
        showMore.value = true
    }

    fun dismissMore() {
        showMore.value = false
    }
}