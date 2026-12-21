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

package dev.sasikanth.rss.reader.network

import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class NetworkErrorKind {
  Timeout,
  Connection,
  Tls,
  Other,
}

enum class VpnPrompt {
  Connect,
  Disconnect,
}

/**
 * Watches for the failures that ISP blocks leave behind (during football matches in Spain whole IP
 * ranges stop answering: connections time out, are reset or fail the TLS handshake) and asks
 * whether to turn on a WireGuard tunnel. Once the app turned it on, it later asks whether to turn
 * it off again. Nothing is ever switched without the user's answer.
 */
class NetworkBlockDetector(
  private val now: () -> Long = { Clock.System.now().toEpochMilliseconds() }
) {

  private data class Failure(val host: String, val at: Long)

  private val failures = ArrayDeque<Failure>()
  private var lastConnectPromptAt: Long? = null
  private var connectedByAppAt: Long? = null
  private var disconnectSnoozedUntil = 0L

  private val _prompt = MutableStateFlow<VpnPrompt?>(null)
  val prompt: StateFlow<VpnPrompt?> = _prompt.asStateFlow()

  var enabled: Boolean = false
    private set

  var tunnelName: String = ""
    private set

  var disconnectAfterHours: Int = 2
    private set

  /** Set by the platform: whether any VPN is up right now. */
  var isVpnActive: () -> Boolean = { false }

  fun configure(enabled: Boolean, tunnelName: String, disconnectAfterHours: Int) {
    this.enabled = enabled
    this.tunnelName = tunnelName
    this.disconnectAfterHours = disconnectAfterHours.coerceAtLeast(1)
    if (!enabled) {
      failures.clear()
      _prompt.value = null
    }
  }

  fun onLoadFailed(url: String, isMainFrame: Boolean, kind: NetworkErrorKind) {
    if (!enabled || tunnelName.isBlank() || kind == NetworkErrorKind.Other) return
    if (_prompt.value != null || isVpnActive()) return
    val time = now()
    val host = hostOf(url) ?: return
    failures.addLast(Failure(host, time))
    while (failures.isNotEmpty() && time - failures.first().at > FAILURE_WINDOW_MILLIS) {
      failures.removeFirst()
    }
    if (failures.size > MAX_FAILURES) failures.removeFirst()

    val distinctHosts = failures.distinctBy { it.host }.size
    val looksBlocked = isMainFrame || distinctHosts >= MIN_FAILED_HOSTS
    val lastPrompt = lastConnectPromptAt
    if (looksBlocked && (lastPrompt == null || time - lastPrompt > PROMPT_COOLDOWN_MILLIS)) {
      lastConnectPromptAt = time
      _prompt.value = VpnPrompt.Connect
    }
  }

  /** Called every so often while the app is open, to suggest turning the tunnel off. */
  fun checkDisconnect() {
    val connectedAt = connectedByAppAt ?: return
    if (!isVpnActive()) {
      connectedByAppAt = null
      if (_prompt.value == VpnPrompt.Disconnect) _prompt.value = null
      return
    }
    val time = now()
    if (
      _prompt.value == null &&
        time - connectedAt >= disconnectAfterHours.hours.inWholeMilliseconds &&
        time >= disconnectSnoozedUntil
    ) {
      _prompt.value = VpnPrompt.Disconnect
    }
  }

  fun onConnected() {
    connectedByAppAt = now()
    disconnectSnoozedUntil = 0L
    failures.clear()
    _prompt.value = null
  }

  fun onDisconnected() {
    connectedByAppAt = null
    failures.clear()
    _prompt.value = null
  }

  fun dismiss() {
    if (_prompt.value == VpnPrompt.Disconnect) {
      disconnectSnoozedUntil = now() + DISCONNECT_SNOOZE_MILLIS
    }
    _prompt.value = null
  }

  private fun hostOf(url: String): String? =
    url
      .substringAfter("://", "")
      .substringBefore('/')
      .substringBefore('?')
      .substringBefore(':')
      .ifBlank { null }

  companion object {
    private val FAILURE_WINDOW_MILLIS: Long = 60.seconds.inWholeMilliseconds
    private val PROMPT_COOLDOWN_MILLIS: Long = 30.minutes.inWholeMilliseconds
    private val DISCONNECT_SNOOZE_MILLIS: Long = 30.minutes.inWholeMilliseconds
    private const val MIN_FAILED_HOSTS = 3
    private const val MAX_FAILURES = 50

    /** Guesses the kind of a network failure from the exception thrown by the HTTP stack. */
    fun kindOf(throwable: Throwable): NetworkErrorKind {
      var current: Throwable? = throwable
      var depth = 0
      while (current != null && depth < 8) {
        val name = current::class.simpleName.orEmpty()
        when {
          name.contains("Timeout", ignoreCase = true) -> return NetworkErrorKind.Timeout
          name.contains("SSL", ignoreCase = true) || name.contains("Tls", ignoreCase = true) ->
            return NetworkErrorKind.Tls
          name.contains("Connect", ignoreCase = true) ||
            name.contains("SocketException", ignoreCase = true) ->
            return NetworkErrorKind.Connection
        }
        current = current.cause
        depth++
      }
      return NetworkErrorKind.Other
    }
  }
}

/** One detector for the whole app: the web view, image loading and the prompt share it. */
val networkBlockDetector = NetworkBlockDetector()
