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

package dev.leonlatsch.photok.transcoding.data

import dev.leonlatsch.photok.io.VaultFileStorage
import dev.leonlatsch.photok.model.database.entity.Photo
import me.saket.telephoto.subsamplingimage.SubSamplingImageSource
import okio.Buffer
import java.io.IOException
import javax.inject.Inject

class SubSamplingImageSourceFactory @Inject constructor(
    private val vaultFileStorage: VaultFileStorage,
) {

    fun create(photo: Photo): SubSamplingImageSource = InMemorySubSamplingImageSource(
        SubSamplingImageSource.rawSource(source = { decryptIntoMemory(photo) })
    )

    private fun decryptIntoMemory(photo: Photo): Buffer {
        if (photo.size > availableHeapBytes() - HEAP_RESERVE_BYTES) {
            throw IOException("${photo.internalFileName} is too large to decrypt into memory")
        }

        val input = vaultFileStorage.openEncryptedInput(photo.internalFileName)
            ?: throw IOException("Could not open ${photo.internalFileName}")

        return input.use {
            try {
                Buffer().readFrom(it)
            } catch (e: OutOfMemoryError) {
                // Telephoto only handles IOException; anything else crashes the app.
                throw IOException("${photo.internalFileName} is too large to decrypt into memory", e)
            }
        }
    }

    private fun availableHeapBytes(): Long {
        val runtime = Runtime.getRuntime()
        return runtime.maxMemory() - (runtime.totalMemory() - runtime.freeMemory())
    }

    private companion object {
        const val HEAP_RESERVE_BYTES = 48L * 1024 * 1024
    }
}

/**
 * Telephoto closes the source when the page leaves composition, even while it is still reading
 * the image on a background thread, which then crashes. The source is fully in memory, so closing
 * it is not needed.
 */
private class InMemorySubSamplingImageSource(
    private val delegate: SubSamplingImageSource,
) : SubSamplingImageSource by delegate {
    override fun close() = Unit
}
