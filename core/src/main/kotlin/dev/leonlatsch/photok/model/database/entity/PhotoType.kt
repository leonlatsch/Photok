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

package dev.leonlatsch.photok.model.database.entity

import dev.leonlatsch.photok.other.extensions.empty

enum class PhotoType(
    val value: Int,
    val mimeType: String)
{
    UNDEFINED(0, String.empty),
    PNG(1, "image/png"),
    JPEG(2, "image/jpeg"),
    GIF(3, "image/gif"),
    MP4(4, "video/mp4"),
    MPEG(5, "video/mpeg"),
    WEBM(6, "video/webm"),
    MOV(7, "video/quicktime"),
    WEBP(8, "image/webp"),
    MKV(9, "video/x-matroska"),
    HEIC(10, "image/heic"),
    JXL(11, "image/jxl");

    val isVideo: Boolean
        get() = when (value) {
            4, 5, 6, 7, 9 -> true
            else -> false
        }

    companion object {
        fun fromValue(value: Int) = entries.firstOrNull { it.value == value } ?: UNDEFINED

        fun fromMimeType(mimeType: String?): PhotoType = when (mimeType) {
            PNG.mimeType -> PNG
            JPEG.mimeType -> JPEG
            GIF.mimeType -> GIF
            MP4.mimeType -> MP4
            MPEG.mimeType -> MPEG
            WEBM.mimeType -> WEBM
            MOV.mimeType -> MOV
            WEBP.mimeType -> WEBP
            MKV.mimeType -> MKV
            HEIC.mimeType -> HEIC
            JXL.mimeType -> JXL
            else -> UNDEFINED
        }

        fun fromFileName(fileName: String?): PhotoType = when (
            fileName?.substringAfterLast('.', missingDelimiterValue = "")?.lowercase()
        ) {
            "png" -> PNG
            "jpg", "jpeg" -> JPEG
            "gif" -> GIF
            "mp4" -> MP4
            "mpeg", "mpg" -> MPEG
            "webm" -> WEBM
            "mov" -> MOV
            "webp" -> WEBP
            "mkv" -> MKV
            "heic", "heif" -> HEIC
            "jxl" -> JXL
            else -> UNDEFINED
        }
    }
}
