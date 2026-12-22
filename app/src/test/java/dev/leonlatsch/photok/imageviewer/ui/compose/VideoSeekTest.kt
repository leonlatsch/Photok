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

import androidx.annotation.OptIn
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import io.mockk.Called
import io.mockk.confirmVerified
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
class VideoSeekTest {

    @Test
    fun `seeking while buffering with playWhenReady true only seeks without pausing`() {
        val state = ExoPlayerState().apply {
            duration = 60_000L
            position = 10_000L
            playbackState = Player.STATE_BUFFERING
            isPlaying = false
        }
        val player = mockk<Player>(relaxed = true).apply {
            every { playbackState } returns Player.STATE_BUFFERING
            every { isPlaying } returns false
            every { playWhenReady } returns true
        }

        var wasScrubbingDuringSeek = false
        every { player.seekTo(any<Long>()) } answers {
            wasScrubbingDuringSeek = state.isScrubbing
        }

        state.onScrubUpdate(25_000L)
        assertTrue(state.isScrubbing)
        assertEquals(25_000L, state.position)

        state.onScrubFinished(player)

        assertTrue(wasScrubbingDuringSeek)
        assertFalse(state.isScrubbing)
        assertEquals(25_000L, state.position)
        verify(exactly = 1) { player.seekTo(25_000L) }
        confirmVerified(player)
    }

    @Test
    fun `single tap during active playback seeks once and leaves playback intact`() {
        val state = ExoPlayerState().apply {
            duration = 60_000L
            position = 5_000L
            playbackState = Player.STATE_READY
            isPlaying = true
        }
        val player = mockk<Player>(relaxed = true).apply {
            every { playbackState } returns Player.STATE_READY
            every { isPlaying } returns true
            every { playWhenReady } returns true
        }

        var wasScrubbingDuringSeek = false
        every { player.seekTo(any<Long>()) } answers {
            wasScrubbingDuringSeek = state.isScrubbing
        }

        state.onScrubUpdate(30_000L)
        assertTrue(state.isScrubbing)
        assertEquals(30_000L, state.position)

        state.onScrubFinished(player)

        assertTrue(wasScrubbingDuringSeek)
        assertFalse(state.isScrubbing)
        assertEquals(30_000L, state.position)
        verify(exactly = 1) { player.seekTo(30_000L) }
        confirmVerified(player)
    }

    @Test
    fun `multi-update drag while paused seeks once to final position without resuming`() {
        val state = ExoPlayerState().apply {
            duration = 60_000L
            position = 20_000L
            playbackState = Player.STATE_READY
            isPlaying = false
        }
        val player = mockk<Player>(relaxed = true).apply {
            every { playbackState } returns Player.STATE_READY
            every { isPlaying } returns false
            every { playWhenReady } returns false
        }

        var wasScrubbingDuringSeek = false
        every { player.seekTo(any<Long>()) } answers {
            wasScrubbingDuringSeek = state.isScrubbing
        }

        state.onScrubUpdate(25_000L)
        assertTrue(state.isScrubbing)
        assertEquals(25_000L, state.position)

        state.onScrubUpdate(35_000L)
        assertTrue(state.isScrubbing)
        assertEquals(35_000L, state.position)

        state.onScrubUpdate(42_000L)
        assertTrue(state.isScrubbing)
        assertEquals(42_000L, state.position)

        verify { player wasNot Called }

        state.onScrubFinished(player)

        assertTrue(wasScrubbingDuringSeek)
        assertFalse(state.isScrubbing)
        assertEquals(42_000L, state.position)
        verify(exactly = 1) { player.seekTo(42_000L) }
        confirmVerified(player)
    }
}
