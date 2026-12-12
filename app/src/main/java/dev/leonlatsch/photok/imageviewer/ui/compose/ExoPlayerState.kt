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

package dev.leonlatsch.photok.imageviewer.ui.compose

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi

@UnstableApi
@Stable
class ExoPlayerState {
    var position by mutableLongStateOf(0L)
    var duration by mutableLongStateOf(0L)
    var playbackState by mutableIntStateOf(0)
    var isPlaying by mutableStateOf(false)
    var isScrubbing by mutableStateOf(false)
    var availableCommands by mutableStateOf(Player.Commands.Builder().build())

    fun onScrubUpdate(newPosition: Long) {
        isScrubbing = true
        position = newPosition
    }

    fun onScrubFinished(player: Player) {
        player.seekTo(position)
        isScrubbing = false
    }
}