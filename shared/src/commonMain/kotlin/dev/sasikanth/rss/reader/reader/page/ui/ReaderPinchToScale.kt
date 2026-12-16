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
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.runtime.Stable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import kotlin.math.abs
import kotlin.math.roundToInt

/** Reads and changes the reader's text size, so a pinch on the article can resize the text. */
@Stable
internal class ReaderFontScaleController(val current: () -> Float, val onChange: (Float) -> Unit)

internal val LocalReaderFontScaleController =
  staticCompositionLocalOf<ReaderFontScaleController?> { null }

private const val MIN_FONT_SCALE = 0.8f
private const val MAX_FONT_SCALE = 2f
private const val FONT_SCALE_STEP = 0.05f

/**
 * Pinching with two fingers changes the text size in steps, within the same range as the text size
 * slider. One finger gestures (scrolling, swiping between articles, taps) are left alone.
 */
internal fun Modifier.pinchToScaleText(controller: ReaderFontScaleController?): Modifier {
  if (controller == null) return this
  return pointerInput(controller) {
    awaitEachGesture {
      awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
      val base = controller.current()
      var zoom = 1f
      var last = base
      do {
        val event = awaitPointerEvent(PointerEventPass.Initial)
        if (event.changes.count { it.pressed } >= 2) {
          zoom *= event.calculateZoom()
          val target = (base * zoom).coerceIn(MIN_FONT_SCALE, MAX_FONT_SCALE)
          val stepped = (target / FONT_SCALE_STEP).roundToInt() * FONT_SCALE_STEP
          if (abs(stepped - last) >= FONT_SCALE_STEP / 2) {
            last = stepped
            controller.onChange(stepped)
          }
          event.changes.forEach { if (it.positionChanged()) it.consume() }
        }
      } while (event.changes.any { it.pressed })
    }
  }
}
