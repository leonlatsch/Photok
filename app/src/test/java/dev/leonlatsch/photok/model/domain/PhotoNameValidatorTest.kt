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

package dev.leonlatsch.photok.model.domain

import dev.leonlatsch.photok.model.database.entity.PhotoType
import dev.leonlatsch.photok.model.database.entity.fileExtension
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoNameValidatorTest {

    @Test
    fun `accepts names with spaces and unicode characters`() {
        assertTrue(PhotoNameValidator.isValidBaseName("a"))
        assertTrue(PhotoNameValidator.isValidBaseName("abc123"))
        assertTrue(PhotoNameValidator.isValidBaseName("my-photo_1"))
        assertTrue(PhotoNameValidator.isValidBaseName("1234567890123456789"))
        assertTrue(PhotoNameValidator.isValidBaseName("My Photo"))
        assertTrue(PhotoNameValidator.isValidBaseName("foto-äöü"))
        assertTrue(PhotoNameValidator.isValidBaseName("صورة"))
        assertTrue(PhotoNameValidator.isValidBaseName("照片"))
    }

    @Test
    fun `rejects empty names`() {
        assertFalse(PhotoNameValidator.isValidBaseName(""))
    }

    @Test
    fun `rejects name containing slash`() {
        assertFalse(PhotoNameValidator.isValidBaseName("a/b"))
        assertFalse(PhotoNameValidator.isValidBaseName("a/"))
    }

    @Test
    fun `sanitizeBaseName trims and preserves case`() {
        assertEquals("My Photo", PhotoNameValidator.sanitizeBaseName("  My Photo  "))
    }

    @Test
    fun `maps photo types to file extensions`() {
        assertEquals("jpg", PhotoType.JPEG.fileExtension)
        assertEquals("png", PhotoType.PNG.fileExtension)
        assertEquals("gif", PhotoType.GIF.fileExtension)
        assertEquals("mp4", PhotoType.MP4.fileExtension)
        assertEquals("mpeg", PhotoType.MPEG.fileExtension)
        assertEquals("webm", PhotoType.WEBM.fileExtension)
        assertEquals("mov", PhotoType.MOV.fileExtension)
        assertEquals("webp", PhotoType.WEBP.fileExtension)
        assertEquals("mkv", PhotoType.MKV.fileExtension)
        assertEquals("heic", PhotoType.HEIC.fileExtension)
        assertEquals("", PhotoType.UNDEFINED.fileExtension)
    }
}
