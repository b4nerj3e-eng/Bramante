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

package dev.sasikanth.rss.reader.utils

import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import kotlin.math.abs

/**
 * Pressing and holding a video plays it at double speed until the finger lifts, as in the YouTube
 * app. [onHold] is called once the finger has stayed still long enough; it calls [engage] when it
 * actually sped something up (a web page may answer later, or find no playing video). [onRelease]
 * restores the speed.
 */
internal class HoldToFastForward(
  private val view: View,
  private val onHold: (x: Float, y: Float, engage: () -> Unit) -> Unit,
  private val onRelease: () -> Unit,
) {
  private val touchSlop = ViewConfiguration.get(view.context).scaledTouchSlop
  private var downX = 0f
  private var downY = 0f
  private var pending = false
  private var engaged = false

  private val holdRunnable = Runnable {
    if (!pending) return@Runnable
    pending = false
    onHold(downX, downY) {
      if (!engaged) {
        engaged = true
        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
      }
    }
  }

  /**
   * Feed every touch event of the view here. Returns true when the gesture was a hold, in which
   * case the caller should cancel it in the view instead of letting it become a tap.
   */
  fun onTouchEvent(event: MotionEvent): Boolean {
    when (event.actionMasked) {
      MotionEvent.ACTION_DOWN -> {
        downX = event.x
        downY = event.y
        pending = true
        view.postDelayed(holdRunnable, HOLD_MILLIS)
      }
      MotionEvent.ACTION_MOVE -> {
        if (pending && (abs(event.x - downX) > touchSlop || abs(event.y - downY) > touchSlop)) {
          cancelPending()
        }
      }
      MotionEvent.ACTION_POINTER_DOWN -> cancelPending()
      MotionEvent.ACTION_UP,
      MotionEvent.ACTION_CANCEL -> {
        cancelPending()
        if (engaged) {
          engaged = false
          onRelease()
          return true
        }
      }
    }
    return false
  }

  val isEngaged: Boolean
    get() = engaged

  private fun cancelPending() {
    pending = false
    view.removeCallbacks(holdRunnable)
  }

  companion object {
    const val HOLD_MILLIS = 450L
  }
}

/** Sends [view] a cancel for the current gesture, so a finished hold doesn't count as a tap. */
internal fun cancelTouch(view: View, event: MotionEvent) {
  val cancel = MotionEvent.obtain(event).apply { action = MotionEvent.ACTION_CANCEL }
  view.onTouchEvent(cancel)
  cancel.recycle()
}
