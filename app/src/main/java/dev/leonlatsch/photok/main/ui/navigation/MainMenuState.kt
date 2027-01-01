/*
 *   Copyright 2020–2027 Leon Latsch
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

package dev.leonlatsch.photok.main.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf

class MainMenuFab(
    val label: String,
    val onClick: () -> Unit,
)

class MainMenuState {
    var isVisible by mutableStateOf(true)
        private set

    // Two screens are composed during a navigation transition, so both can hold a fab.
    private val fabs = mutableStateListOf<MainMenuFab>()

    val fab: MainMenuFab?
        get() = fabs.lastOrNull()

    fun show() {
        isVisible = true
    }

    fun hide() {
        isVisible = false
    }

    fun addFab(fab: MainMenuFab) {
        fabs.add(fab)
    }

    fun removeFab(fab: MainMenuFab) {
        fabs.remove(fab)
    }
}

val LocalMainMenuState = staticCompositionLocalOf { MainMenuState() }

@Composable
fun HideMainMenuEffect() {
    val mainMenuState = LocalMainMenuState.current

    DisposableEffect(mainMenuState) {
        mainMenuState.hide()
        onDispose { mainMenuState.show() }
    }
}

@Composable
fun MainMenuFabEffect(
    label: String,
    onClick: () -> Unit,
) {
    val mainMenuState = LocalMainMenuState.current
    val currentOnClick by rememberUpdatedState(onClick)

    DisposableEffect(mainMenuState, label) {
        val fab = MainMenuFab(
            label = label,
            onClick = { currentOnClick() },
        )
        mainMenuState.addFab(fab)
        onDispose { mainMenuState.removeFab(fab) }
    }
}
