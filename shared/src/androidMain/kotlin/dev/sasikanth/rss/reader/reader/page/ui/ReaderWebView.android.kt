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

import android.annotation.SuppressLint
import android.os.SystemClock
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.viewinterop.AndroidView
import dev.sasikanth.rss.reader.reader.ui.ImageClickEvent
import dev.sasikanth.rss.reader.reader.ui.LocalOnImageClick
import dev.sasikanth.rss.reader.reader.ui.LocalReaderScrollReporter
import dev.sasikanth.rss.reader.utils.FullscreenWebChromeClient
import kotlin.math.abs

internal actual val isReaderWebViewSupported: Boolean = true

@SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
@Composable
internal actual fun ReaderWebView(
  url: String,
  onDoubleTap: () -> Unit,
  active: Boolean,
  modifier: Modifier,
) {
  val currentOnDoubleTap by rememberUpdatedState(onDoubleTap)
  val hapticFeedback = LocalHapticFeedback.current
  val currentScrollReporter by rememberUpdatedState(LocalReaderScrollReporter.current)
  val currentOnMediaLongPress by rememberUpdatedState(LocalOnMediaLongPress.current)
  val currentOnImageClick by rememberUpdatedState(LocalOnImageClick.current)
  var webViewRef by remember { mutableStateOf<WebView?>(null) }

  LaunchedEffect(webViewRef, active) {
    val webView = webViewRef ?: return@LaunchedEffect
    if (active) {
      webView.onResume()
    } else {
      webView.evaluateJavascript(PAUSE_MEDIA_SCRIPT, null)
      webView.onPause()
    }
  }

  AndroidView(
    modifier = modifier,
    factory = { context ->
      WebView(context).apply {
        layoutParams =
          ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
          )
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.loadWithOverviewMode = true
        settings.useWideViewPort = true
        settings.builtInZoomControls = true
        settings.displayZoomControls = false
        // Comment systems such as Disqus sign in through a popup window and keep the session in
        // third-party cookies, so both are allowed here. Cookies persist across app restarts.
        settings.javaScriptCanOpenWindowsAutomatically = true
        settings.setSupportMultipleWindows(true)
        val cookieManager = CookieManager.getInstance()
        cookieManager.setAcceptCookie(true)
        cookieManager.setAcceptThirdPartyCookies(this, true)
        // Time of the user's last touch on the page, and of the moment the current page first
        // showed content. Used to tell what the user did from what the page does on its own.
        var lastUserTouchAt = 0L
        var pageVisibleAt = 0L
        fun touchedRecently() =
          SystemClock.uptimeMillis() - lastUserTouchAt < USER_ACTION_WINDOW_MILLIS
        webChromeClient =
          FullscreenWebChromeClient(
              context,
              allowPopups = true,
              allowJsDialogs = { touchedRecently() },
            )
            .also { tag = it }
        webViewClient =
          object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
              view: WebView,
              request: WebResourceRequest,
            ): Boolean {
              val scheme = request.url.scheme
              if (scheme != "http" && scheme != "https") return true
              // Some sites (ad-block walls, "you have been redirected" scripts) send the page to
              // another site a few seconds after it has loaded, without the user doing anything.
              // Once the article is on screen, such jumps to a different site are ignored.
              // Server redirects and redirects while the page is still loading are kept, so
              // shortened and tracking links still lead to the article.
              if (
                request.isForMainFrame &&
                  !request.isRedirect &&
                  !request.hasGesture() &&
                  !touchedRecently() &&
                  pageVisibleAt != 0L &&
                  SystemClock.uptimeMillis() - pageVisibleAt > SETTLED_PAGE_MILLIS &&
                  !isSameSite(view.url, request.url.host)
              ) {
                return true
              }
              return false
            }

            override fun onPageStarted(
              view: WebView,
              url: String?,
              favicon: android.graphics.Bitmap?,
            ) {
              pageVisibleAt = 0L
            }

            override fun onPageCommitVisible(view: WebView, url: String?) {
              if (pageVisibleAt == 0L) pageVisibleAt = SystemClock.uptimeMillis()
              view.evaluateJavascript(MEDIA_POLICY_SCRIPT, null)
              view.evaluateJavascript(IMAGE_TAP_SCRIPT, null)
            }

            override fun onPageFinished(view: WebView, url: String?) {
              view.evaluateJavascript(MEDIA_POLICY_SCRIPT, null)
              view.evaluateJavascript(IMAGE_TAP_SCRIPT, null)
            }
          }

        val gestureDetector =
          GestureDetector(
            context,
            object : GestureDetector.SimpleOnGestureListener() {
              override fun onDoubleTap(e: MotionEvent): Boolean {
                hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                currentOnDoubleTap()
                return true
              }
            },
          )
        // A tap on an image opens it in the app's image viewer (full width, pinch to zoom)
        // instead of the site's own lightbox.
        addJavascriptInterface(
          object {
            @JavascriptInterface
            fun openImage(url: String) {
              if (!url.startsWith("http://") && !url.startsWith("https://")) return
              post { currentOnImageClick(ImageClickEvent(imageUrl = url)) }
            }
          },
          IMAGE_TAP_INTERFACE,
        )

        // Long press on an image or a video opens the same menu as in the RSS view (save, share,
        // copy link). Images are found by the WebView itself; videos are looked up in the page.
        val verticalLockSlop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
        var lastTouchX = 0f
        var lastTouchY = 0f
        var lastMoveY = 0f
        var lastMoveScrollY = 0
        setOnLongClickListener { view ->
          val onMediaLongPress = currentOnMediaLongPress ?: return@setOnLongClickListener false
          val webView = view as WebView
          val hit = webView.hitTestResult
          val imageUrl =
            hit.extra?.takeIf {
              (hit.type == WebView.HitTestResult.IMAGE_TYPE ||
                hit.type == WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE) &&
                (it.startsWith("http://") || it.startsWith("https://"))
            }
          if (imageUrl != null) {
            onMediaLongPress(ReaderMedia.Image(imageUrl))
            return@setOnLongClickListener true
          }
          val density = webView.resources.displayMetrics.density
          val x = lastTouchX / density
          val y = lastTouchY / density
          webView.evaluateJavascript(videoAtPointScript(x, y)) { result ->
            val videoUrl = result?.trim('"')?.takeIf { it.startsWith("http") }
            if (videoUrl != null) onMediaLongPress(ReaderMedia.Video(videoUrl))
          }
          false
        }
        setOnScrollChangeListener { _, _, scrollY, _, oldScrollY ->
          currentScrollReporter((scrollY - oldScrollY).toFloat())
        }
        setOnTouchListener { view, event ->
          gestureDetector.onTouchEvent(event)
          // While pinching, or while the page is zoomed in, keep the gesture in the page so the
          // pager doesn't slide towards the previous or next article.
          if (event.pointerCount >= 2 || (view as WebView).canZoomOut()) {
            view.parent?.requestDisallowInterceptTouchEvent(true)
          }
          if (
            event.actionMasked == MotionEvent.ACTION_DOWN ||
              event.actionMasked == MotionEvent.ACTION_UP
          ) {
            lastUserTouchAt = SystemClock.uptimeMillis()
          }
          if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            lastTouchX = event.x
            lastTouchY = event.y
            lastMoveY = event.y
            lastMoveScrollY = view.scrollY
          }
          // Swipes that don't scroll the page itself (a cookie banner or a dialog that locks the
          // page, or a box with its own scroll) still hide and show the reader's bar, so whatever
          // the page fixes at the bottom can be reached by swiping up on it.
          if (event.actionMasked == MotionEvent.ACTION_MOVE && event.pointerCount == 1) {
            if (view.scrollY == lastMoveScrollY) {
              currentScrollReporter(lastMoveY - event.y)
            }
            lastMoveY = event.y
            lastMoveScrollY = view.scrollY
          }
          // Once the finger has clearly moved up or down, the gesture is a scroll of the page:
          // keep it here so a slight sideways drift doesn't switch article.
          if (event.actionMasked == MotionEvent.ACTION_MOVE) {
            val dx = abs(event.x - lastTouchX)
            val dy = abs(event.y - lastTouchY)
            if (dy > verticalLockSlop && dy > dx) {
              view.parent?.requestDisallowInterceptTouchEvent(true)
            }
          }
          // Tell the page about the touch from here as well: some sites stop touch events before
          // they reach the media script, which would then take the user's tap on play for
          // autoplay and pause the video.
          if (
            event.actionMasked == MotionEvent.ACTION_DOWN ||
              event.actionMasked == MotionEvent.ACTION_UP
          ) {
            (view as WebView).evaluateJavascript(NATIVE_TOUCH_SCRIPT, null)
          }
          false
        }

        loadUrl(url)
        webViewRef = this
      }
    },
    onRelease = { webView ->
      (webView.tag as? FullscreenWebChromeClient)?.release()
      CookieManager.getInstance().flush()
      webView.stopLoading()
      webView.destroy()
    },
  )
}

// How long after a touch a navigation or a page dialog still counts as the user's doing.
private const val USER_ACTION_WINDOW_MILLIS = 3_000L

// How long the page has been on screen before it stops being allowed to send itself elsewhere.
private const val SETTLED_PAGE_MILLIS = 1_500L

/** Whether [host] belongs to the same site as [currentUrl] (e.g. m.example.com and example.com). */
private fun isSameSite(currentUrl: String?, host: String?): Boolean {
  val currentHost = currentUrl?.let { android.net.Uri.parse(it).host } ?: return true
  if (host == null) return true
  return siteOf(currentHost) == siteOf(host)
}

// Rough registrable domain: the last two labels, or three for country domains with a short second
// level such as bbc.co.uk or abc.com.au.
private fun siteOf(host: String): String {
  val labels = host.lowercase().removePrefix("www.").split('.').filter { it.isNotEmpty() }
  if (labels.size <= 2) return labels.joinToString(".")
  val takeThree = labels.last().length == 2 && labels[labels.size - 2].length <= 3
  return labels.takeLast(if (takeThree) 3 else 2).joinToString(".")
}

private fun videoAtPointScript(x: Float, y: Float): String =
  """
  (function() {
    var el = document.elementFromPoint($x, $y);
    var v = null;
    for (var n = el; n && !v; n = n.parentElement) {
      if (n instanceof HTMLVideoElement) v = n;
      else if (n.querySelector) v = n.querySelector('video');
    }
    if (!v) return '';
    var src = v.currentSrc || v.src;
    if (!src) { var s = v.querySelector('source[src]'); if (s) src = s.src; }
    return src && /^https?:/.test(src) ? src : '';
  })();
  """
    .trimIndent()

private const val IMAGE_TAP_INTERFACE = "BramanteImages"

// Taps on images go to the app's image viewer. An image inside a link only does when the link
// points to an image (usually the full-size version, which is then opened) or to the image itself,
// so links to other pages keep working. Tiny images such as icons are left alone.
private val IMAGE_TAP_SCRIPT =
  """
  (function() {
    if (window.__bramanteImages || !window.$IMAGE_TAP_INTERFACE) return;
    window.__bramanteImages = true;
    var IMAGE_URL = /\.(jpe?g|png|gif|webp|avif|bmp)(\?|#|$)/i;
    window.addEventListener('click', function(e) {
      var img = e.target;
      if (!(img instanceof HTMLImageElement)) return;
      if (img.naturalWidth && img.naturalWidth < 64) return;
      var url = img.currentSrc || img.src;
      var link = img.closest('a[href]');
      if (link) {
        if (IMAGE_URL.test(link.href)) url = link.href;
        else if (link.href !== url) return;
      }
      if (!/^https?:/.test(url)) return;
      e.preventDefault();
      e.stopImmediatePropagation();
      $IMAGE_TAP_INTERFACE.openImage(url);
    }, true);
  })();
  """
    .trimIndent()

private const val NATIVE_TOUCH_SCRIPT = "window.__bramanteNativeTouch = Date.now();"

private const val PAUSE_MEDIA_SCRIPT =
  "document.querySelectorAll('video,audio').forEach(function(m){try{m.pause();}catch(e){}});"

// Nothing plays on its own: a video that starts without a recent tap is paused, except silent
// looping clips without controls (used like GIFs). Videos the user starts are unmuted once, so the
// user can still mute them afterwards.
private val MEDIA_POLICY_SCRIPT =
  """
  (function() {
    if (window.__bramanteMedia) return;
    window.__bramanteMedia = true;
    var lastTouch = 0;
    function touched() { lastTouch = Date.now(); }
    ['pointerdown', 'touchstart', 'touchend', 'click'].forEach(function(t) {
      window.addEventListener(t, touched, true);
    });
    function sinceTouch() {
      return Date.now() - Math.max(lastTouch, window.__bramanteNativeTouch || 0);
    }
    function isGifLike(v) { return v.loop && !v.controls && v.muted; }
    document.addEventListener('play', function(e) {
      var v = e.target;
      if (!(v instanceof HTMLMediaElement)) return;
      if (sinceTouch() > 2000) {
        if (!(v instanceof HTMLVideoElement && isGifLike(v))) v.pause();
        return;
      }
      if (v instanceof HTMLVideoElement && !v.dataset.bramanteUnmuted && !isGifLike(v)) {
        v.dataset.bramanteUnmuted = '1';
        v.muted = false;
        if (v.volume === 0) v.volume = 1;
      }
    }, true);
    document.querySelectorAll('video,audio').forEach(function(m) {
      if (!m.paused && !(m instanceof HTMLVideoElement && isGifLike(m))) m.pause();
    });
  })();
  """
    .trimIndent()
