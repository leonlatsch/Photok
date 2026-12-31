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

const val PHOTOK_FILE_EXTENSION = "crypt"
const val LEGACY_PHOTOK_FILE_EXTENSION = "photok"

const val THUMBNAIL_SUFFIX = ".tn"
const val VIDEO_PREVIEW_SUFFIX = ".vp"

fun internalFileName(uuid: String) = "${uuid}.$PHOTOK_FILE_EXTENSION"

fun internalVideoPreviewFileName(uuid: String) = "${uuid}.$PHOTOK_FILE_EXTENSION$VIDEO_PREVIEW_SUFFIX"

fun legacyInternalFileName(uuid: String) = "${uuid}.$LEGACY_PHOTOK_FILE_EXTENSION"

fun legacyInternalThumbnailFileName(uuid: String) =
    "${uuid}.$LEGACY_PHOTOK_FILE_EXTENSION$THUMBNAIL_SUFFIX"

fun legacyInternalVideoPreviewFileName(uuid: String) =
    "${uuid}.$LEGACY_PHOTOK_FILE_EXTENSION$VIDEO_PREVIEW_SUFFIX"

fun isMainFileName(fileName: String) =
    !fileName.endsWith(THUMBNAIL_SUFFIX) && !fileName.endsWith(VIDEO_PREVIEW_SUFFIX)

val PhotoType.fileExtension: String
    get() = when (this) {
        PhotoType.PNG -> "png"
        PhotoType.JPEG -> "jpg"
        PhotoType.GIF -> "gif"
        PhotoType.MP4 -> "mp4"
        PhotoType.MPEG -> "mpeg"
        PhotoType.WEBM -> "webm"
        PhotoType.MOV -> "mov"
        PhotoType.WEBP -> "webp"
        PhotoType.MKV -> "mkv"
        PhotoType.HEIC -> "heic"
        PhotoType.UNDEFINED -> ""
    }

val PhotoType.dotFileExtension: String
    get() = if (this.fileExtension.isEmpty()) {
        ""
    } else {
        "." + this.fileExtension
    }

fun PhotoType.baseName(fileName: String): String {
    val extension = dotFileExtension
    if (extension.isEmpty()) return fileName
    return if (fileName.endsWith(extension, ignoreCase = true)) {
        fileName.dropLast(extension.length)
    } else {
        fileName
    }
}
