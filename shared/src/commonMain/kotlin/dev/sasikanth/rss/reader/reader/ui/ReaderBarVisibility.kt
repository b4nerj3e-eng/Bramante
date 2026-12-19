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
import androidx.compose.foundation.pager.PagerState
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

/** The reader's bar visibility, so pages can keep content that can't scroll out from under it. */
internal val LocalReaderBarVisibility = staticCompositionLocalOf<ReaderBarVisibility?> { null }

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

/**
 * Makes swiping between articles feel elastic: the page follows the finger less and less as it
 * moves away from its resting place, so changing article takes a deliberate pull.
 */
internal class ReaderPagerResistance(private val pagerState: PagerState) : NestedScrollConnection {

  override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
    if (source != NestedScrollSource.UserInput || available.x == 0f) return Offset.Zero
    val pull = (abs(pagerState.currentPageOffsetFraction) / MAX_PULL_FRACTION).coerceIn(0f, 1f)
    val followFactor = START_FOLLOW_FACTOR + (END_FOLLOW_FACTOR - START_FOLLOW_FACTOR) * pull
    return Offset(x = available.x * (1f - followFactor), y = 0f)
  }

  private companion object {
    const val MAX_PULL_FRACTION = 0.5f
    const val START_FOLLOW_FACTOR = 0.6f
    const val END_FOLLOW_FACTOR = 0.3f
  }
}
