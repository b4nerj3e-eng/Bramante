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

package dev.sasikanth.rss.reader.markdown

import android.annotation.SuppressLint
import android.graphics.Color
import android.view.ViewGroup
import android.webkit.WebView
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import dev.sasikanth.rss.reader.core.network.utils.UrlUtils
import dev.sasikanth.rss.reader.utils.FullscreenWebChromeClient
import dev.sasikanth.rss.reader.utils.HoldToFastForward
import dev.sasikanth.rss.reader.utils.cancelTouch

internal actual fun canPlayVideoInline(url: String): Boolean = UrlUtils.youTubeVideoId(url) != null

@SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
@Composable
internal actual fun InlineVideoPlayer(url: String, modifier: Modifier) {
  val videoId = UrlUtils.youTubeVideoId(url) ?: return

  AndroidView(
    modifier = modifier,
    factory = { context ->
      WebView(context).apply {
        layoutParams =
          ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
          )
        setBackgroundColor(Color.BLACK)
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.mediaPlaybackRequiresUserGesture = false
        val chromeClient = FullscreenWebChromeClient(context)
        webChromeClient = chromeClient
        tag = chromeClient
        // Holding the video plays it at double speed until the finger lifts. The embed is driven
        // through the YouTube player's postMessage interface (enablejsapi=1).
        val holdToFastForward =
          HoldToFastForward(
            view = this,
            onHold = { _, _, engage -> evaluateJavascript(youTubeSetRateScript(2)) { engage() } },
            onRelease = { evaluateJavascript(youTubeSetRateScript(1), null) },
          )
        chromeClient.onFullscreenTouch = holdToFastForward::onTouchEvent
        setOnTouchListener { view, event ->
          if (holdToFastForward.onTouchEvent(event)) {
            cancelTouch(view, event)
            true
          } else {
            false
          }
        }
        // YouTube rejects embeds without a Referer (error 153), so the page is loaded with an
        // https origin that identifies the app.
        loadDataWithBaseURL(
          "https://${context.packageName}",
          youTubeEmbedHtml(videoId, origin = "https://${context.packageName}"),
          "text/html",
          "utf-8",
          null,
        )
      }
    },
    onRelease = { webView ->
      (webView.tag as? FullscreenWebChromeClient)?.release()
      webView.stopLoading()
      webView.destroy()
    },
  )
}

private fun youTubeSetRateScript(rate: Int): String =
  "(function(){var f=document.getElementById('player');if(f&&f.contentWindow){" +
    "f.contentWindow.postMessage(JSON.stringify({event:'command',func:'setPlaybackRate'," +
    "args:[$rate]}),'*');}})();"

private fun youTubeEmbedHtml(videoId: String, origin: String): String =
  """
  <!DOCTYPE html>
  <html>
  <head>
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <style>html,body{margin:0;padding:0;height:100%;background:#000;overflow:hidden}iframe{position:absolute;inset:0;width:100%;height:100%;border:0}</style>
  </head>
  <body>
  <iframe id="player" src="https://www.youtube.com/embed/$videoId?autoplay=1&mute=0&playsinline=1&rel=0&enablejsapi=1&origin=$origin"
    referrerpolicy="strict-origin-when-cross-origin"
    allow="autoplay; encrypted-media; picture-in-picture; fullscreen" allowfullscreen></iframe>
  </body>
  </html>
  """
    .trimIndent()
