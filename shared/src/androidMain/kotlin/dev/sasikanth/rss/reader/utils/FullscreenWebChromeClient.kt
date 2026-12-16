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

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.graphics.Color
import android.view.View
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

/**
 * Lets HTML video inside a WebView go fullscreen: the video view is laid over the whole activity,
 * system bars are hidden, the screen follows the sensor so it can be turned sideways, and back
 * leaves fullscreen.
 */
internal class FullscreenWebChromeClient(context: Context) : WebChromeClient() {

  private val activity: Activity? = context.findActivity()
  private var customView: View? = null
  private var container: FrameLayout? = null
  private var callback: CustomViewCallback? = null
  private var previousOrientation: Int = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
  private val backCallback =
    object : OnBackPressedCallback(false) {
      override fun handleOnBackPressed() {
        onHideCustomView()
      }
    }

  init {
    (activity as? ComponentActivity)?.onBackPressedDispatcher?.addCallback(backCallback)
  }

  override fun onShowCustomView(view: View, callback: CustomViewCallback) {
    val activity = activity
    if (activity == null || customView != null) {
      callback.onCustomViewHidden()
      return
    }
    val decor = activity.window.decorView as ViewGroup
    val frame =
      FrameLayout(activity).apply {
        setBackgroundColor(Color.BLACK)
        addView(
          view,
          FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
          ),
        )
      }
    decor.addView(
      frame,
      ViewGroup.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.MATCH_PARENT,
      ),
    )
    customView = view
    container = frame
    this.callback = callback
    previousOrientation = activity.requestedOrientation
    activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR
    WindowCompat.getInsetsController(activity.window, decor).apply {
      systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
      hide(WindowInsetsCompat.Type.systemBars())
    }
    backCallback.isEnabled = true
  }

  override fun onHideCustomView() {
    val activity = activity ?: return
    val frame = container ?: return
    val decor = activity.window.decorView as ViewGroup
    decor.removeView(frame)
    frame.removeAllViews()
    WindowCompat.getInsetsController(activity.window, decor)
      .show(WindowInsetsCompat.Type.systemBars())
    activity.requestedOrientation = previousOrientation
    backCallback.isEnabled = false
    val currentCallback = callback
    customView = null
    container = null
    callback = null
    currentCallback?.onCustomViewHidden()
  }

  fun release() {
    onHideCustomView()
    backCallback.remove()
  }
}

private tailrec fun Context.findActivity(): Activity? =
  when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
  }
