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

package dev.leonlatsch.photok.backup.domain

import android.content.Context
import com.google.gson.Gson
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.leonlatsch.photok.backup.data.BackupMetaData
import dev.leonlatsch.photok.io.IO
import dev.leonlatsch.photok.io.ZipEntryResult
import dev.leonlatsch.photok.model.database.entity.Photo
import dev.leonlatsch.photok.model.database.entity.legacyInternalFileName
import dev.leonlatsch.photok.model.database.entity.legacyInternalThumbnailFileName
import dev.leonlatsch.photok.model.database.entity.legacyInternalVideoPreviewFileName
import timber.log.Timber
import java.io.ByteArrayInputStream
import java.util.zip.ZipOutputStream
import javax.inject.Inject

class LegacyBackupStrategyImpl @Inject constructor(
    private val dumpDatabaseUseCase: DumpDatabaseUseCase,
    private val io: IO,
    private val gson: Gson,
    @ApplicationContext private val context: Context,
) : BackupStrategy {

    override suspend fun writePhotoToBackup(
        photo: Photo,
        zipOutputStream: ZipOutputStream
    ): ZipEntryResult {
        val fileNames = listOf(
            legacyInternalFileName(photo.uuid),
            legacyInternalThumbnailFileName(photo.uuid),
            legacyInternalVideoPreviewFileName(photo.uuid),
        )

        for (fileName in fileNames) {
            if (!context.getFileStreamPath(fileName).exists()) continue

            val inputStream = try {
                context.openFileInput(fileName)
            } catch (e: Exception) {
                Timber.e(e, "Could not open internal file $fileName")
                return ZipEntryResult.InputFailed(e)
            }

            when (val result = io.zip.writeZipEntry(fileName, inputStream, zipOutputStream)) {
                ZipEntryResult.Written -> Unit
                is ZipEntryResult.InputFailed -> return result
                is ZipEntryResult.OutputFailed -> return result
            }
        }

        return ZipEntryResult.Written
    }

    override suspend fun createMetaFileInBackup(zipOutputStream: ZipOutputStream): ZipEntryResult {
        val metaBytes = try {
            gson.toJson(dumpDatabaseUseCase(BackupMetaData.LEGACY_BACKUP_VERSION)).toByteArray()
        } catch (e: Exception) {
            Timber.e(e, "Could not dump the database for the backup")
            return ZipEntryResult.InputFailed(e)
        }

        return io.zip.writeZipEntry(
            BackupMetaData.FILE_NAME,
            ByteArrayInputStream(metaBytes),
            zipOutputStream,
        )
    }
}
