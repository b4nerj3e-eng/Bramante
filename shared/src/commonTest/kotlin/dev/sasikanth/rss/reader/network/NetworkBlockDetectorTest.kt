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
import kotlin.test.assertNull

class NetworkBlockDetectorTest {

  private var time = 0L
  private val detector =
    NetworkBlockDetector(now = { time }).apply {
      configure(enabled = true, tunnelName = "casa", disconnectAfterHours = 2)
    }

  @Test
  fun asksToConnectWhenSeveralHostsFailLikeABlock() {
    detector.onLoadFailed("https://a.com/1.jpg", isMainFrame = false, NetworkErrorKind.Timeout)
    detector.onLoadFailed("https://b.com/2.jpg", isMainFrame = false, NetworkErrorKind.Tls)
    assertNull(detector.prompt.value)

    detector.onLoadFailed("https://c.com/3.jpg", isMainFrame = false, NetworkErrorKind.Connection)
    assertEquals(VpnPrompt.Connect, detector.prompt.value)
  }

  @Test
  fun ignoresOtherErrorsAndWhenVpnIsUp() {
    detector.onLoadFailed("https://a.com", isMainFrame = true, NetworkErrorKind.Other)
    assertNull(detector.prompt.value)

    detector.isVpnActive = { true }
    detector.onLoadFailed("https://a.com", isMainFrame = true, NetworkErrorKind.Timeout)
    assertNull(detector.prompt.value)
  }

  @Test
  fun doesNotAskAgainRightAfterBeingDismissed() {
    detector.onLoadFailed("https://a.com", isMainFrame = true, NetworkErrorKind.Timeout)
    detector.dismiss()
    time += 60_000
    detector.onLoadFailed("https://b.com", isMainFrame = true, NetworkErrorKind.Timeout)
    assertNull(detector.prompt.value)

    time += 31 * 60_000
    detector.onLoadFailed("https://b.com", isMainFrame = true, NetworkErrorKind.Timeout)
    assertEquals(VpnPrompt.Connect, detector.prompt.value)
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
    assertNull(detector.prompt.value)
  }
}
