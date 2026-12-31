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

package dev.sasikanth.rss.reader.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import co.touchlab.kermit.Logger
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import twine.shared.generated.resources.Res
import twine.shared.generated.resources.appUpdateDownloading
import twine.shared.generated.resources.appUpdateFailed
import twine.shared.generated.resources.appUpdateInstall
import twine.shared.generated.resources.appUpdateMessage
import twine.shared.generated.resources.appUpdateTitle
import twine.shared.generated.resources.buttonCancel
import twine.shared.generated.resources.vpnNotNow

@Composable
internal actual fun AppUpdateHost(checker: AppUpdateChecker) {
  val update = checker.prompt.collectAsState().value ?: return
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()
  val failedMessage = stringResource(Res.string.appUpdateFailed)
  var download by remember(update) { mutableStateOf<Job?>(null) }
  var progress by remember(update) { mutableStateOf(0f) }
  val isDownloading = download != null

  fun install() {
    download =
      coroutineScope.launch {
        try {
          val apk = downloadApk(context, update.apkUrl) { progress = it }
          installApk(context, apk)
        } catch (e: CancellationException) {
          throw e
        } catch (e: Exception) {
          Logger.w(e) { "Failed to install the new version" }
          Toast.makeText(context, failedMessage, Toast.LENGTH_LONG).show()
          runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(update.pageUrl)))
          }
        }
        checker.promptHandled()
      }
  }

  AlertDialog(
    // Touching outside must not lose a download that is under way.
    onDismissRequest = { if (!isDownloading) coroutineScope.launch { checker.dismiss() } },
    title = { Text(stringResource(Res.string.appUpdateTitle)) },
    text = {
      if (isDownloading) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
          Text(stringResource(Res.string.appUpdateDownloading, update.versionName))
          LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
        }
      } else {
        Text(stringResource(Res.string.appUpdateMessage, update.versionName))
      }
    },
    confirmButton = {
      if (!isDownloading) {
        TextButton(onClick = ::install) { Text(stringResource(Res.string.appUpdateInstall)) }
      }
    },
    dismissButton = {
      if (isDownloading) {
        TextButton(
          onClick = {
            download?.cancel()
            download = null
            progress = 0f
          }
        ) {
          Text(stringResource(Res.string.buttonCancel))
        }
      } else {
        TextButton(onClick = { coroutineScope.launch { checker.dismiss() } }) {
          Text(stringResource(Res.string.vpnNotNow))
        }
      }
    },
  )
}

private suspend fun downloadApk(context: Context, url: String, onProgress: (Float) -> Unit): File =
  withContext(Dispatchers.IO) {
    val directory = File(context.cacheDir, "updates").apply { mkdirs() }
    val apk = File(directory, "bramante.apk")
    val connection = URL(url).openConnection() as HttpURLConnection
    connection.connectTimeout = 15_000
    connection.readTimeout = 30_000
    connection.setRequestProperty("User-Agent", "Bramante RSS reader")
    try {
      if (connection.responseCode != HttpURLConnection.HTTP_OK) {
        throw IOException("The download answered ${connection.responseCode}")
      }
      val size = connection.contentLengthLong
      var downloaded = 0L
      connection.inputStream.use { input ->
        apk.outputStream().use { output ->
          val buffer = ByteArray(64 * 1024)
          while (true) {
            ensureActive()
            val count = input.read(buffer)
            if (count < 0) break
            output.write(buffer, 0, count)
            downloaded += count
            if (size > 0) onProgress(downloaded.toFloat() / size)
          }
        }
      }
      if (size > 0 && downloaded != size) throw IOException("The download was cut off")
    } finally {
      connection.disconnect()
    }
    apk
  }

/** Android asks for confirmation, and rejects the file if it isn't signed with the same key. */
private fun installApk(context: Context, apk: File) {
  val uri = FileProvider.getUriForFile(context, "${context.packageName}.bramante.fileprovider", apk)
  context.startActivity(
    Intent(Intent.ACTION_VIEW)
      .setDataAndType(uri, "application/vnd.android.package-archive")
      .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
  )
}
