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

package dev.leonlatsch.photok.io

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
class ZipEntryWriteTest {

    private val zip = IO(RuntimeEnvironment.getApplication()).zip

    private val content = ByteArray(20_000) { it.toByte() }

    @Test
    fun `writes the entry`() = runTest {
        val out = ByteArrayOutputStream()

        ZipOutputStream(out).use { zipOutputStream ->
            val result = zip.writeZipEntry("file", ByteArrayInputStream(content), zipOutputStream)
            assertEquals(ZipEntryResult.Written, result)
        }

        ZipInputStream(ByteArrayInputStream(out.toByteArray())).use { zipInputStream ->
            assertEquals("file", zipInputStream.nextEntry?.name)
            assertArrayEquals(content, zipInputStream.readBytes())
        }
    }

    @Test
    fun `reports a failing source as input failure`() = runTest {
        val result = zip.writeZipEntry(
            "file",
            FailingInputStream(),
            ZipOutputStream(ByteArrayOutputStream()),
        )

        assertTrue(result is ZipEntryResult.InputFailed)
    }

    @Test
    fun `reports a failing archive as output failure`() = runTest {
        val result = zip.writeZipEntry(
            "file",
            ByteArrayInputStream(content),
            ZipOutputStream(FullDiskOutputStream()),
        )

        assertTrue(result is ZipEntryResult.OutputFailed)
    }

    private class FailingInputStream : InputStream() {
        override fun read(): Int = throw IOException("Source gone")
    }

    private class FullDiskOutputStream : OutputStream() {
        override fun write(b: Int) = throw IOException("No space left on device")
    }
}
