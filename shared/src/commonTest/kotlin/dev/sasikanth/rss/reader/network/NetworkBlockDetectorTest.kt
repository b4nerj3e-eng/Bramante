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

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlinx.coroutines.test.runTest

class NetworkBlockDetectorTest {

  private var time = 0L
  private val detector =
    NetworkBlockDetector(now = { time }).apply {
      configure(enabled = true, tunnelName = "casa", disconnectAfterHours = 2)
    }

  private val resolver: suspend (String) -> List<String> = { host ->
    when (host) {
      "a.com" -> listOf("104.16.0.1")
      "ads.example" -> listOf("0.0.0.0")
      else -> listOf("192.0.2.1")
    }
  }

  @Test
  fun checksAgainstHayAhoraWhenSeveralHostsFail() = runTest {
    detector.onLoadFailed("https://a.com/1.jpg", isMainFrame = false, NetworkErrorKind.Timeout)
    detector.onLoadFailed("https://b.com/2.jpg", isMainFrame = false, NetworkErrorKind.Tls)
    assertNull(detector.pendingCheck.value)

    detector.onLoadFailed("https://c.com/3.jpg", isMainFrame = false, NetworkErrorKind.Connection)
    val check = assertNotNull(detector.pendingCheck.value)

    detector.confirm(check, blockedIps = setOf("104.16.0.1"), resolve = resolver)
    assertEquals(VpnPrompt.Connect, detector.prompt.value)
    assertNull(detector.pendingCheck.value)
  }

  @Test
  fun noPromptWhenNothingIsBlockedOrTheFailedHostsAreNotInTheList() = runTest {
    detector.onLoadFailed(
      "https://ads.example/x.js",
      isMainFrame = true,
      NetworkErrorKind.Connection,
    )
    val check = assertNotNull(detector.pendingCheck.value)

    detector.confirm(check, blockedIps = emptySet(), resolve = resolver)
    assertNull(detector.prompt.value)

    time += 4 * 60_000
    detector.onLoadFailed(
      "https://ads.example/x.js",
      isMainFrame = true,
      NetworkErrorKind.Connection,
    )
    detector.confirm(
      assertNotNull(detector.pendingCheck.value),
      blockedIps = setOf("104.16.0.1"),
      resolve = resolver,
    )
    assertNull(detector.prompt.value)
  }

  @Test
  fun ignoresOtherErrorsAndWhenVpnIsUp() {
    detector.onLoadFailed("https://a.com", isMainFrame = true, NetworkErrorKind.Other)
    assertNull(detector.pendingCheck.value)

    detector.isVpnActive = { true }
    detector.onLoadFailed("https://a.com", isMainFrame = true, NetworkErrorKind.Timeout)
    assertNull(detector.pendingCheck.value)
  }

  @Test
  fun doesNotAskAgainRightAfterBeingDismissed() = runTest {
    detector.onLoadFailed("https://a.com", isMainFrame = true, NetworkErrorKind.Timeout)
    detector.confirm(assertNotNull(detector.pendingCheck.value), setOf("104.16.0.1"), resolver)
    detector.dismiss()
    time += 5 * 60_000
    detector.onLoadFailed("https://a.com", isMainFrame = true, NetworkErrorKind.Timeout)
    assertNull(detector.pendingCheck.value)

    time += 31 * 60_000
    detector.onLoadFailed("https://a.com", isMainFrame = true, NetworkErrorKind.Timeout)
    assertNotNull(detector.pendingCheck.value)
  }

  @Test
  fun asksToDisconnectWhenTheBlockListIsEmptyAgain() {
    detector.isVpnActive = { true }
    detector.onConnected()
    time += 10 * 60_000
    detector.checkDisconnect(blockedIps = emptySet())
    assertNull(detector.prompt.value)

    time += 10 * 60_000
    detector.checkDisconnect(blockedIps = setOf("104.16.0.1"))
    assertNull(detector.prompt.value)

    detector.checkDisconnect(blockedIps = emptySet())
    assertEquals(VpnPrompt.Disconnect, detector.prompt.value)
  }

  @Test
  fun asksToDisconnectAfterTheConfiguredTime() {
    detector.isVpnActive = { true }
    detector.onConnected()
    time += 60 * 60_000
    detector.checkDisconnect()
    assertNull(detector.prompt.value)

    time += 61 * 60_000
    detector.checkDisconnect()
    assertEquals(VpnPrompt.Disconnect, detector.prompt.value)
  }

  @Test
  fun disabledDetectorNeverAsks() {
    detector.configure(enabled = false, tunnelName = "casa", disconnectAfterHours = 2)
    detector.onLoadFailed("https://a.com", isMainFrame = true, NetworkErrorKind.Timeout)
    assertNull(detector.pendingCheck.value)
  }
}
