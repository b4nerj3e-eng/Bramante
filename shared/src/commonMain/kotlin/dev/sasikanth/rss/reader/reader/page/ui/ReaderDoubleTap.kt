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

package dev.sasikanth.rss.reader.reader.page.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput

/**
 * Detects a double tap anywhere in the reader, including on top of selectable text. Events are
 * observed in the initial pass and only the second tap is consumed, so scrolling, links and long
 * press selection keep working while the double tap never reaches the text selection.
 */
internal fun Modifier.readerDoubleTap(onDoubleTap: () -> Unit): Modifier =
  pointerInput(onDoubleTap) {
    awaitEachGesture {
      val firstDown = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
      val firstUp =
        waitForUpOrCancellation(pass = PointerEventPass.Initial) ?: return@awaitEachGesture
      val slop = viewConfiguration.touchSlop
      if ((firstUp.position - firstDown.position).getDistance() > slop) return@awaitEachGesture

      val secondDown =
        withTimeoutOrNull(viewConfiguration.doubleTapTimeoutMillis) {
          awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        } ?: return@awaitEachGesture
      if ((secondDown.position - firstUp.position).getDistance() > slop * 4) {
        return@awaitEachGesture
      }
      secondDown.consume()

      val secondUp =
        waitForUpOrCancellation(pass = PointerEventPass.Initial) ?: return@awaitEachGesture
      if ((secondUp.position - secondDown.position).getDistance() > slop) return@awaitEachGesture
      secondUp.consume()
      onDoubleTap()
    }
  }
