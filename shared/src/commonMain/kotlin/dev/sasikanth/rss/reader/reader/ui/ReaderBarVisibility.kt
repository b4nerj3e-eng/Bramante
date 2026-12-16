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

package dev.sasikanth.rss.reader.reader.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.TargetedFlingBehavior
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import kotlin.math.abs

/**
 * Hides the reader's bottom bar while reading forward and brings it back when scrolling up. Fed by
 * the nested scroll of the reader pages and by the web view, which doesn't take part in it.
 */
@Stable
internal class ReaderBarVisibility(private val thresholdPx: Float) {
  var isVisible by mutableStateOf(true)
    private set

  private var accumulated = 0f

  /** [delta] is positive when the content moves forward (the reader scrolls down the page). */
  fun onContentScroll(delta: Float) {
    if (delta == 0f) return
    if (accumulated != 0f && (delta > 0f) != (accumulated > 0f)) accumulated = 0f
    accumulated += delta
    if (abs(accumulated) < thresholdPx) return

    isVisible = accumulated < 0f
    accumulated = 0f
  }

  fun show() {
    accumulated = 0f
    isVisible = true
  }

  val nestedScrollConnection =
    object : NestedScrollConnection {
      override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource,
      ): Offset {
        onContentScroll(-consumed.y)
        return Offset.Zero
      }
    }
}

internal val LocalReaderScrollReporter = staticCompositionLocalOf<(Float) -> Unit> { {} }

/** Scales down fling velocity so a quick flick needs more intent to change the article. */
@OptIn(ExperimentalFoundationApi::class)
internal class DampedFlingBehavior(
  private val base: TargetedFlingBehavior,
  private val velocityFactor: Float,
) : TargetedFlingBehavior {
  override suspend fun ScrollScope.performFling(
    initialVelocity: Float,
    onRemainingDistanceUpdated: (Float) -> Unit,
  ): Float =
    with(base) { performFling(initialVelocity * velocityFactor, onRemainingDistanceUpdated) }
}
