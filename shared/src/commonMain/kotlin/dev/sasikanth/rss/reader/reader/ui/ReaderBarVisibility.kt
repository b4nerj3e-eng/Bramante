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
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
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

/** How far the reader's top bar has slid away, from 0 (shown) to 1 (hidden). */
internal val LocalReaderTopBarHiddenFraction = staticCompositionLocalOf<() -> Float> { { 0f } }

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

/** Where the reader's action bar sits. On the sides it is shown as a vertical column. */
enum class ReaderBarPosition(val key: String) {
  Bottom("bottom"),
  Left("left"),
  Right("right");

  companion object {
    fun fromKey(key: String?): ReaderBarPosition = entries.firstOrNull { it.key == key } ?: Bottom
  }
}

/**
 * A long press on the bar picks it up; dragging moves it and letting go drops it at the bottom or
 * against the left or right edge, depending on where it ends up. Events are watched before the
 * bar's buttons see them, so taps still work and a drag never presses a button.
 */
internal fun Modifier.readerBarDrag(
  dragOffset: MutableState<Offset>,
  dropTarget: MutableState<ReaderBarPosition?>,
  onDrop: (ReaderBarPosition) -> Unit,
): Modifier = composed {
  val coordinates = remember { arrayOfNulls<LayoutCoordinates>(1) }
  val currentOnDrop by rememberUpdatedState(onDrop)
  val hapticFeedback = LocalHapticFeedback.current
  onGloballyPositioned { coordinates[0] = it }
    .pointerInput(Unit) {
      awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        // Finishes (with true) when the finger lifts or moves first; times out on a long press.
        val cancelled =
          withTimeoutOrNull(BAR_PICK_UP_MILLIS) {
            var released = false
            while (!released) {
              val change =
                awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id }
              released =
                change == null ||
                  !change.pressed ||
                  (change.position - down.position).getDistance() > viewConfiguration.touchSlop
            }
            true
          }
        if (cancelled != null) return@awaitEachGesture

        hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
        fun targetFor(layout: LayoutCoordinates?): ReaderBarPosition? {
          if (layout == null || !layout.isAttached) return null
          val rootWidth = layout.findRootCoordinates().size.width.toFloat()
          val centerX = layout.boundsInRoot().center.x
          return when {
            rootWidth <= 0f -> null
            centerX < rootWidth / 3f -> ReaderBarPosition.Left
            centerX > rootWidth * 2f / 3f -> ReaderBarPosition.Right
            else -> ReaderBarPosition.Bottom
          }
        }
        dropTarget.value = targetFor(coordinates[0])
        while (true) {
          val change =
            awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id }
              ?: break
          if (!change.pressed) {
            change.consume()
            break
          }
          dragOffset.value += change.positionChange()
          change.consume()
          val newTarget = targetFor(coordinates[0])
          if (newTarget != dropTarget.value) {
            dropTarget.value = newTarget
            hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          }
        }

        val target = targetFor(coordinates[0])
        dropTarget.value = null
        dragOffset.value = Offset.Zero
        if (target != null) {
          hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          currentOnDrop(target)
        }
      }
    }
}

// Shorter than the system long press, so the bar is picked up before a button's tooltip shows.
private const val BAR_PICK_UP_MILLIS = 350L
