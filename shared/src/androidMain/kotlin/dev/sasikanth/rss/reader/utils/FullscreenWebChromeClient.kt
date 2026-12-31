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

import android.annotation.SuppressLint
import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.os.SystemClock
import android.provider.Settings
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JsPromptResult
import android.webkit.JsResult
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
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
 *
 * The app underneath keeps the size it had when the video went fullscreen, so turning the device
 * doesn't rearrange the article and take the web view (and with it the video) off the screen.
 *
 * With [allowPopups], windows a page opens after a tap (such as the Disqus sign-in window) open in
 * a full-screen dialog instead of being dropped, and close again when the page closes them or the
 * user presses back.
 *
 * Page dialogs (alert, confirm, prompt, "leave this page?") are only shown while [allowJsDialogs]
 * returns true; otherwise they are dismissed silently, so ad-block walls and similar scripts can't
 * interrupt reading.
 */
internal class FullscreenWebChromeClient(
  context: Context,
  private val allowPopups: Boolean = false,
  private val allowJsDialogs: () -> Boolean = { true },
) : WebChromeClient() {

  /**
   * Gets every touch on a fullscreen video. The video is then in a view of its own, so the web
   * view's touch listener doesn't see them. Returns true to cancel the gesture in the video.
   */
  var onFullscreenTouch: ((MotionEvent) -> Boolean)? = null

  private val activity: Activity? = context.findActivity()
  private var customView: View? = null
  private var container: FrameLayout? = null
  private var callback: CustomViewCallback? = null
  private var previousOrientation: Int = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
  private var leftFullscreenAt = 0L
  private val popups = mutableListOf<Dialog>()
  private val backCallback =
    object : OnBackPressedCallback(false) {
      override fun handleOnBackPressed() {
        onHideCustomView()
      }
    }

  init {
    (activity as? ComponentActivity)?.onBackPressedDispatcher?.addCallback(backCallback)
  }

  /** True just after leaving fullscreen, while the app takes the size of the turned screen. */
  val recentlyLeftFullscreen: Boolean
    get() =
      leftFullscreenAt != 0L &&
        SystemClock.uptimeMillis() - leftFullscreenAt < LEFT_FULLSCREEN_WINDOW_MILLIS

  override fun onShowCustomView(view: View, callback: CustomViewCallback) {
    val activity = activity
    if (activity == null || customView != null) {
      callback.onCustomViewHidden()
      return
    }
    val decor = activity.window.decorView as ViewGroup
    val frame =
      FullscreenFrame(activity, onTouch = { onFullscreenTouch?.invoke(it) == true }).apply {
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
    AppLayoutFreeze.start(activity)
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
    leftFullscreenAt = SystemClock.uptimeMillis()
    AppLayoutFreeze.end(activity)
  }

  override fun onJsAlert(view: WebView, url: String?, message: String?, result: JsResult): Boolean =
    dismissUnlessAllowed(result)

  override fun onJsConfirm(
    view: WebView,
    url: String?,
    message: String?,
    result: JsResult,
  ): Boolean = dismissUnlessAllowed(result)

  override fun onJsPrompt(
    view: WebView,
    url: String?,
    message: String?,
    defaultValue: String?,
    result: JsPromptResult,
  ): Boolean = dismissUnlessAllowed(result)

  override fun onJsBeforeUnload(
    view: WebView,
    url: String?,
    message: String?,
    result: JsResult,
  ): Boolean = dismissUnlessAllowed(result)

  /** Returns false to let the WebView show its own dialog, or cancels it and returns true. */
  private fun dismissUnlessAllowed(result: JsResult): Boolean {
    if (allowJsDialogs()) return false
    result.cancel()
    return true
  }

  @SuppressLint("SetJavaScriptEnabled")
  override fun onCreateWindow(
    view: WebView,
    isDialog: Boolean,
    isUserGesture: Boolean,
    resultMsg: Message,
  ): Boolean {
    val activity = activity
    if (!allowPopups || !isUserGesture || activity == null) return false

    val dialog = Dialog(activity, android.R.style.Theme_DeviceDefault_NoActionBar)
    val popup =
      WebView(activity).apply {
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.javaScriptCanOpenWindowsAutomatically = true
        settings.userAgentString = view.settings.userAgentString
        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
        // Popups opened from a page (an embedded tweet, a sign-in) hand app links to the app:
        // a tweet opens in X when it's installed instead of X's web site.
        webViewClient =
          object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
              view: WebView,
              request: WebResourceRequest,
            ): Boolean {
              val url = request.url.toString()
              val scheme = request.url.scheme
              if (scheme != "http" && scheme != "https") {
                val fallback = ExternalLinks.openAppLink(activity, url)
                if (fallback != null) view.loadUrl(fallback) else dialog.dismiss()
                return true
              }
              if (ExternalLinks.isAppSite(url) && ExternalLinks.openInNativeApp(activity, url)) {
                dialog.dismiss()
                return true
              }
              return false
            }

            override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
              if (
                url != null &&
                  ExternalLinks.isAppSite(url) &&
                  ExternalLinks.openInNativeApp(activity, url)
              ) {
                view.stopLoading()
                dialog.dismiss()
              }
            }
          }
        webChromeClient =
          object : WebChromeClient() {
            override fun onCloseWindow(window: WebView) {
              dialog.dismiss()
            }
          }
      }
    dialog.setContentView(
      popup,
      ViewGroup.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.MATCH_PARENT,
      ),
    )
    dialog.setOnDismissListener {
      popups.remove(dialog)
      CookieManager.getInstance().flush()
      popup.stopLoading()
      popup.destroy()
    }
    popups.add(dialog)
    dialog.show()

    val transport = resultMsg.obj as WebView.WebViewTransport
    transport.webView = popup
    resultMsg.sendToTarget()
    return true
  }

  fun release() {
    popups.toList().forEach { it.dismiss() }
    onHideCustomView()
    backCallback.remove()
  }
}

@SuppressLint("ViewConstructor")
private class FullscreenFrame(context: Context, private val onTouch: (MotionEvent) -> Boolean) :
  FrameLayout(context) {
  override fun dispatchTouchEvent(event: MotionEvent): Boolean {
    if (!onTouch(event)) return super.dispatchTouchEvent(event)
    val cancel = MotionEvent.obtain(event).apply { action = MotionEvent.ACTION_CANCEL }
    super.dispatchTouchEvent(cancel)
    cancel.recycle()
    return true
  }
}

/** Keeps the app's content at a fixed size while a fullscreen video covers it. */
private object AppLayoutFreeze {
  private val mainHandler = Handler(Looper.getMainLooper())
  private var restore: Runnable? = null

  fun start(activity: Activity) {
    restoreNow()
    val content = activity.findViewById<ViewGroup>(android.R.id.content)?.getChildAt(0) ?: return
    if (content.width == 0 || content.height == 0) return
    val originalWidth = content.layoutParams.width
    val originalHeight = content.layoutParams.height
    content.resize(content.width, content.height)
    FullscreenVideo.isShowing = true
    restore = Runnable {
      restore = null
      content.resize(originalWidth, originalHeight)
      FullscreenVideo.isShowing = false
    }
  }

  fun end(activity: Activity) {
    val pending = restore ?: return
    // With auto-rotate off the screen turns back on its own after the video, so the layout waits
    // for that instead of passing through the sideways size.
    if (activity.isAutoRotateOff() && !activity.isDestroyed) {
      mainHandler.postDelayed(pending, TURN_BACK_MILLIS)
    } else {
      restoreNow()
    }
  }

  private fun restoreNow() {
    val pending = restore ?: return
    mainHandler.removeCallbacks(pending)
    pending.run()
  }

  private fun View.resize(width: Int, height: Int) {
    layoutParams =
      layoutParams.also {
        it.width = width
        it.height = height
      }
  }
}

private const val TURN_BACK_MILLIS = 700L
private const val LEFT_FULLSCREEN_WINDOW_MILLIS = 2000L

private fun Activity.isAutoRotateOff(): Boolean =
  Settings.System.getInt(contentResolver, Settings.System.ACCELEROMETER_ROTATION, 1) == 0

private tailrec fun Context.findActivity(): Activity? =
  when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
  }
