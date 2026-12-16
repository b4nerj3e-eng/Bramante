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
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.viewinterop.AndroidView
import dev.sasikanth.rss.reader.reader.ui.LocalReaderScrollReporter
import dev.sasikanth.rss.reader.utils.FullscreenWebChromeClient

internal actual val isReaderWebViewSupported: Boolean = true

@SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
@Composable
internal actual fun ReaderWebView(url: String, onDoubleTap: () -> Unit, modifier: Modifier) {
  val currentOnDoubleTap by rememberUpdatedState(onDoubleTap)
  val hapticFeedback = LocalHapticFeedback.current
  val currentScrollReporter by rememberUpdatedState(LocalReaderScrollReporter.current)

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
        settings.mediaPlaybackRequiresUserGesture = false
        webChromeClient = FullscreenWebChromeClient(context).also { tag = it }
        webViewClient =
          object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
              view: WebView,
              request: WebResourceRequest,
            ): Boolean {
              val scheme = request.url.scheme
              return scheme != "http" && scheme != "https"
            }

            override fun onPageFinished(view: WebView, url: String?) {
              view.evaluateJavascript(UNMUTE_VIDEOS_SCRIPT, null)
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
        setOnScrollChangeListener { _, _, scrollY, _, oldScrollY ->
          currentScrollReporter((scrollY - oldScrollY).toFloat())
        }
        setOnTouchListener { _, event ->
          gestureDetector.onTouchEvent(event)
          false
        }

        loadUrl(url)
      }
    },
    onRelease = { webView ->
      (webView.tag as? FullscreenWebChromeClient)?.release()
      webView.stopLoading()
      webView.destroy()
    },
  )
}

// Pages often ship their videos muted. Sound is turned on once per video, when it starts playing or
// right away for videos with controls, so the user can still mute it afterwards. Silent looping
// clips without controls (used like GIFs) are left alone.
private val UNMUTE_VIDEOS_SCRIPT =
  """
  (function() {
    if (window.__bramanteUnmute) return;
    window.__bramanteUnmute = true;
    function unmute(v) {
      if (!(v instanceof HTMLVideoElement) || v.dataset.bramanteUnmuted) return;
      if (v.loop && !v.controls) return;
      v.dataset.bramanteUnmuted = '1';
      v.defaultMuted = false;
      v.muted = false;
      v.removeAttribute('muted');
      if (v.volume === 0) v.volume = 1;
    }
    document.addEventListener('play', function(e) { unmute(e.target); }, true);
    document.querySelectorAll('video[controls]').forEach(unmute);
  })();
  """
    .trimIndent()
