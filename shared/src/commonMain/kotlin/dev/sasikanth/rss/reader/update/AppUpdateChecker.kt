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

import co.touchlab.kermit.Logger
import dev.sasikanth.rss.reader.app.AppInfo
import dev.sasikanth.rss.reader.app.AppPlatform
import dev.sasikanth.rss.reader.data.repository.SettingsRepository
import dev.sasikanth.rss.reader.di.scopes.AppScope
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import me.tatarka.inject.annotations.Inject

data class AppUpdate(
  val versionCode: Int,
  val versionName: String,
  val apkUrl: String,
  val pageUrl: String,
)

sealed interface AppUpdateStatus {
  data object Idle : AppUpdateStatus

  data object Checking : AppUpdateStatus

  data object UpToDate : AppUpdateStatus

  data class Available(val update: AppUpdate) : AppUpdateStatus

  data object Failed : AppUpdateStatus
}

/** Looks for a newer Bramante among the releases of its repository. */
@Inject
@AppScope
class AppUpdateChecker(
  private val httpClient: HttpClient,
  private val settingsRepository: SettingsRepository,
  private val appInfo: AppInfo,
) {

  private val mutex = Mutex()

  private val _status = MutableStateFlow<AppUpdateStatus>(AppUpdateStatus.Idle)
  val status: StateFlow<AppUpdateStatus> = _status

  private val _prompt = MutableStateFlow<AppUpdate?>(null)
  /** The update to offer to the user now. */
  val prompt: StateFlow<AppUpdate?> = _prompt

  /** Checks twice a day at most, and doesn't insist on a version the user has turned down. */
  suspend fun checkIfDue() {
    if (!settingsRepository.checkUpdates.first()) return
    val lastCheck = settingsRepository.lastUpdateCheck()
    if (lastCheck != null && Clock.System.now() - lastCheck < CHECK_INTERVAL) return
    val update = check() ?: return
    if (update.versionCode > settingsRepository.dismissedUpdate()) _prompt.value = update
  }

  suspend fun checkNow() {
    check()?.let { _prompt.value = it }
  }

  suspend fun dismiss() {
    val update = _prompt.value ?: return
    _prompt.value = null
    settingsRepository.dismissUpdate(update.versionCode)
  }

  /** Hides the question without giving up on the version, once its installation has started. */
  fun promptHandled() {
    _prompt.value = null
  }

  private suspend fun check(): AppUpdate? {
    if (appInfo.platform != AppPlatform.Android || !mutex.tryLock()) return null
    _status.value = AppUpdateStatus.Checking
    try {
      val response =
        httpClient.get(LATEST_RELEASE_URL) {
          header(HttpHeaders.Accept, "application/vnd.github+json")
          header(HttpHeaders.UserAgent, "Bramante RSS reader")
        }
      check(response.status.isSuccess()) { "GitHub answered ${response.status}" }
      val update = parseAppUpdate(response.bodyAsText())
      settingsRepository.updateLastUpdateCheck(Clock.System.now())
      val newerUpdate = update?.takeIf { it.versionCode > appInfo.versionCode }
      _status.value = newerUpdate?.let(AppUpdateStatus::Available) ?: AppUpdateStatus.UpToDate
      return newerUpdate
    } catch (e: CancellationException) {
      _status.value = AppUpdateStatus.Idle
      throw e
    } catch (e: Exception) {
      Logger.w(e) { "Failed to look for a new version" }
      _status.value = AppUpdateStatus.Failed
      return null
    } finally {
      mutex.unlock()
    }
  }

  private companion object {
    const val LATEST_RELEASE_URL =
      "https://api.github.com/repos/b4nerj3e-eng/Bramante/releases/latest"
    val CHECK_INTERVAL = 12.hours
  }
}

private val ReleaseJson = Json { ignoreUnknownKeys = true }

@Serializable
private class GitHubRelease(
  @SerialName("tag_name") val tagName: String,
  @SerialName("html_url") val htmlUrl: String,
  val assets: List<GitHubAsset> = emptyList(),
)

@Serializable
private class GitHubAsset(
  val name: String,
  @SerialName("browser_download_url") val downloadUrl: String,
)

/** Releases are tagged v0.1.123, where the last number is the version code of their APK. */
internal fun parseAppUpdate(releaseJson: String): AppUpdate? {
  val release = ReleaseJson.decodeFromString<GitHubRelease>(releaseJson)
  val versionCode = release.tagName.substringAfterLast('.').toIntOrNull() ?: return null
  val apk = release.assets.firstOrNull { it.name.endsWith(".apk") } ?: return null
  if (!apk.downloadUrl.startsWith("https://github.com/")) return null
  return AppUpdate(
    versionCode = versionCode,
    versionName = release.tagName.removePrefix("v"),
    apkUrl = apk.downloadUrl,
    pageUrl = release.htmlUrl,
  )
}
