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

package dev.leonlatsch.photok.backup.data

import dev.leonlatsch.photok.encryption.domain.models.VaultProtectionParams
import dev.leonlatsch.photok.model.database.entity.PhotoType

/**
 * Model for meta.json in backups.
 *
 * @since 1.0.0
 * @author Leon Latsch
 */
sealed interface BackupMetaData {
    val photos: List<PhotoBackup>
    val albums: List<AlbumBackup>
    val albumPhotoRefs: List<AlbumPhotoRefBackup>
    val backupVersion: Int
    val createdAt: Long

    data class V1(
        override val photos: List<PhotoBackup>,
        override val albums: List<AlbumBackup>,
        override val albumPhotoRefs: List<AlbumPhotoRefBackup>,
        val password: String,
        override val createdAt: Long = System.currentTimeMillis(),
        override val backupVersion: Int,
    ) : BackupMetaData

    data class V2(
        override val photos: List<PhotoBackup>,
        override val albums: List<AlbumBackup>,
        override val albumPhotoRefs: List<AlbumPhotoRefBackup>,
        val password: String,
        override val createdAt: Long = System.currentTimeMillis(),
        override val backupVersion: Int,
    ) : BackupMetaData

    data class V3(
        override val photos: List<PhotoBackup>,
        override val albums: List<AlbumBackup>,
        override val albumPhotoRefs: List<AlbumPhotoRefBackup>,
        val password: String,
        override val createdAt: Long = System.currentTimeMillis(),
        override val backupVersion: Int,
    ) : BackupMetaData

    data class V4(
        override val photos: List<PhotoBackup>,
        override val albums: List<AlbumBackup>,
        override val albumPhotoRefs: List<AlbumPhotoRefBackup>,
        val password: String,
        override val createdAt: Long = System.currentTimeMillis(),
        override val backupVersion: Int,
    ) : BackupMetaData

    data class V5(
        override val photos: List<PhotoBackup>,
        override val albums: List<AlbumBackup>,
        override val albumPhotoRefs: List<AlbumPhotoRefBackup>,
        override val createdAt: Long = System.currentTimeMillis(),
        override val backupVersion: Int,
        val wrappedVMK: String,
        val params: VaultProtectionParams,
    ) : BackupMetaData

    data class V6(
        override val photos: List<PhotoBackup>,
        override val albums: List<AlbumBackup>,
        override val albumPhotoRefs: List<AlbumPhotoRefBackup>,
        override val createdAt: Long = System.currentTimeMillis(),
        override val backupVersion: Int,
        val wrappedVMK: String,
        val params: VaultProtectionParams,
        val platform: String?,
    ) : BackupMetaData

    companion object {
        const val FILE_NAME = "meta.json"

        /**
         * Backup version used before switching the encryption. Used for creating a backup before migrating.
         */
        const val LEGACY_BACKUP_VERSION = 3
        const val CURRENT_BACKUP_VERSION = 6
    }
}

enum class BackupPlatform(val backupName: String) {
    Android("android"),
    Ios("ios");

    companion object {
        fun fromBackupName(backupName: String?): BackupPlatform =
            entries.find { it.backupName == backupName } ?: Android
    }
}

fun BackupMetaData.getPlatform(): BackupPlatform = when (this) {
    is BackupMetaData.V1 -> BackupPlatform.Android
    is BackupMetaData.V2 -> BackupPlatform.Android
    is BackupMetaData.V3 -> BackupPlatform.Android
    is BackupMetaData.V4 -> BackupPlatform.Android
    is BackupMetaData.V5 -> BackupPlatform.Android
    is BackupMetaData.V6 -> BackupPlatform.fromBackupName(platform)
}

fun BackupMetaData.getPhotosInOriginalOrder(): List<PhotoBackup> {
    return photos.sortedBy {
        it.importedAt
    } // ASC to keep original order. Dump is created with DESC
}

data class PhotoBackup(
    val fileName: String,
    val importedAt: Long,
    val lastModified: Long?,
    val type: PhotoType,
    val size: Long,
    val uuid: String,
)

data class AlbumBackup(
    val uuid: String,
    val name: String,
    val modifiedAt: Long?,
)

data class AlbumPhotoRefBackup(
    val albumUUID: String,
    val photoUUID: String,
    val linkedAt: Long,
    val pinned: Boolean = false,
)