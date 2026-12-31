/*
 * Copyright 2026 Sasikanth Miriyampalli
 *
 * Licensed under the GPL, Version 3.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.gnu.org/licenses/gpl-3.0.en.html
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 */

package dev.sasikanth.rss.reader

import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.annotation.RequiresApi
import dev.sasikanth.rss.reader.data.backup.SettingsBackupManager
import java.io.IOException
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Keeps copies of the settings in Downloads/Bramante, where they survive uninstalling the app.
 * There is one file per day with changes, and only the last ones are kept.
 */
class SettingsAutoBackup(
  private val context: Context,
  private val settingsBackupManager: SettingsBackupManager,
) {

  private val mutex = Mutex()

  suspend fun run() {
    // Before Android 10, saving to Downloads needs a permission not worth asking for this.
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
    try {
      mutex.withLock { withContext(Dispatchers.IO) { save() } }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.w("SettingsAutoBackup", "Failed to back up the settings", e)
    }
  }

  @RequiresApi(Build.VERSION_CODES.Q)
  private suspend fun save() {
    val resolver = context.contentResolver
    val savedFiles = savedFiles(resolver)
    val backup = settingsBackupManager.prepareAutoBackup(force = savedFiles.isEmpty()) ?: return

    val fileName = "$FILE_PREFIX${LocalDate.now()}.json"
    val todaysFile = savedFiles.firstOrNull { it.name == fileName }
    if (todaysFile != null) {
      write(resolver, todaysFile.uri, backup.content)
    } else {
      create(resolver, fileName, backup.content)
    }
    settingsBackupManager.autoBackupSaved(backup)

    val oldFiles = savedFiles.filter { it != todaysFile }.sortedByDescending { it.name }
    oldFiles.drop(MAX_FILES - 1).forEach { resolver.delete(it.uri, null, null) }
  }

  @RequiresApi(Build.VERSION_CODES.Q)
  private fun create(resolver: ContentResolver, fileName: String, content: String) {
    val values =
      ContentValues().apply {
        put(MediaStore.Downloads.DISPLAY_NAME, fileName)
        put(MediaStore.Downloads.MIME_TYPE, "application/json")
        put(MediaStore.Downloads.RELATIVE_PATH, FOLDER)
        put(MediaStore.Downloads.IS_PENDING, 1)
      }
    val uri =
      resolver.insert(collection(), values) ?: throw IOException("Could not create $fileName")
    try {
      write(resolver, uri, content)
      val completed = ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }
      resolver.update(uri, completed, null, null)
    } catch (e: Exception) {
      resolver.delete(uri, null, null)
      throw e
    }
  }

  private fun write(resolver: ContentResolver, uri: Uri, content: String) {
    val stream = resolver.openOutputStream(uri, "wt") ?: throw IOException("Could not open $uri")
    stream.use { it.write(content.encodeToByteArray()) }
  }

  /** Only the files saved by this installation: Android hides the ones of a previous one. */
  @RequiresApi(Build.VERSION_CODES.Q)
  private fun savedFiles(resolver: ContentResolver): List<SavedFile> {
    val files = mutableListOf<SavedFile>()
    resolver
      .query(
        collection(),
        arrayOf(MediaStore.Downloads._ID, MediaStore.Downloads.DISPLAY_NAME),
        "${MediaStore.Downloads.DISPLAY_NAME} LIKE ? AND " +
          "${MediaStore.Downloads.OWNER_PACKAGE_NAME} = ?",
        arrayOf("$FILE_PREFIX%", context.packageName),
        null,
      )
      ?.use { cursor ->
        while (cursor.moveToNext()) {
          files +=
            SavedFile(
              uri = ContentUris.withAppendedId(collection(), cursor.getLong(0)),
              name = cursor.getString(1),
            )
        }
      }
    return files
  }

  @RequiresApi(Build.VERSION_CODES.Q)
  private fun collection(): Uri =
    MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)

  private data class SavedFile(val uri: Uri, val name: String)

  private companion object {
    const val FILE_PREFIX = "bramante_ajustes_auto_"
    const val MAX_FILES = 5
    val FOLDER = "${Environment.DIRECTORY_DOWNLOADS}/Bramante"
  }
}
