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

package dev.sasikanth.rss.reader.utils

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.webkit.CookieManager
import android.webkit.URLUtil
import android.widget.Toast

/**
 * Videos and other files downloaded from the reader go to the public Downloads folder, inside a
 * "Bramante" folder, through the system download manager (with its progress notification).
 */
internal object MediaDownloads {

  const val FOLDER = "Bramante"

  fun enqueue(
    context: Context,
    url: String,
    userAgent: String? = null,
    contentDisposition: String? = null,
    mimeType: String? = null,
  ): Boolean {
    if (!url.startsWith("http://") && !url.startsWith("https://")) return false
    return runCatching {
        val fileName = URLUtil.guessFileName(url, contentDisposition, mimeType)
        val request =
          DownloadManager.Request(Uri.parse(url))
            .setTitle(fileName)
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "$FOLDER/$fileName")
        if (!mimeType.isNullOrBlank()) request.setMimeType(mimeType)
        if (!userAgent.isNullOrBlank()) request.addRequestHeader("User-Agent", userAgent)
        CookieManager.getInstance().getCookie(url)?.let { request.addRequestHeader("Cookie", it) }
        val manager = context.getSystemService(DownloadManager::class.java)
        manager.enqueue(request)
        Toast.makeText(context, "Descargando en Descargas/$FOLDER", Toast.LENGTH_SHORT).show()
        true
      }
      .getOrDefault(false)
  }
}
