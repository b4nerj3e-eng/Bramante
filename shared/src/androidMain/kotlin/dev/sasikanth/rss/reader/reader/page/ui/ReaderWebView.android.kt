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
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ViewGroup
import android.webkit.CookieManager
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
import dev.sasikanth.rss.reader.reader.page.LocalReaderPreferences
import dev.sasikanth.rss.reader.reader.ui.LocalReaderScrollReporter
import dev.sasikanth.rss.reader.utils.FullscreenWebChromeClient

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
  val pinchToZoom = LocalReaderPreferences.current.pinchToZoom
  val currentPinchToZoom by rememberUpdatedState(pinchToZoom)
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
        webChromeClient = FullscreenWebChromeClient(context, allowPopups = true).also { tag = it }
        webViewClient =
          object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
              view: WebView,
              request: WebResourceRequest,
            ): Boolean {
              val scheme = request.url.scheme
              return scheme != "http" && scheme != "https"
            }

            override fun onPageCommitVisible(view: WebView, url: String?) {
              view.evaluateJavascript(MEDIA_POLICY_SCRIPT, null)
              if (currentPinchToZoom) view.evaluateJavascript(ALLOW_ZOOM_SCRIPT, null)
            }

            override fun onPageFinished(view: WebView, url: String?) {
              view.evaluateJavascript(MEDIA_POLICY_SCRIPT, null)
              if (currentPinchToZoom) view.evaluateJavascript(ALLOW_ZOOM_SCRIPT, null)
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
        // Long press on an image or a video opens the same menu as in the RSS view (save, share,
        // copy link). Images are found by the WebView itself; videos are looked up in the page.
        var lastTouchX = 0f
        var lastTouchY = 0f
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
          if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            lastTouchX = event.x
            lastTouchY = event.y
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

// Lets the user pinch to zoom on sites whose viewport forbids it.
private val ALLOW_ZOOM_SCRIPT =
  """
  (function() {
    var content = 'width=device-width, initial-scale=1, minimum-scale=0.5, maximum-scale=10, user-scalable=yes';
    var metas = document.querySelectorAll('meta[name=viewport]');
    if (metas.length === 0) {
      var m = document.createElement('meta');
      m.name = 'viewport';
      (document.head || document.documentElement).appendChild(m);
      metas = [m];
    }
    for (var i = 0; i < metas.length; i++) metas[i].setAttribute('content', content);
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
