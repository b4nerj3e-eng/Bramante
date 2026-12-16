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

internal actual fun canPlayVideoInline(url: String): Boolean = UrlUtils.youTubeVideoId(url) != null

@SuppressLint("SetJavaScriptEnabled")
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
        webChromeClient = FullscreenWebChromeClient(context).also { tag = it }
        // YouTube rejects embeds without a Referer (error 153), so the page is loaded with an
        // https origin that identifies the app.
        loadDataWithBaseURL(
          "https://${context.packageName}",
          youTubeEmbedHtml(videoId),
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

private fun youTubeEmbedHtml(videoId: String): String =
  """
  <!DOCTYPE html>
  <html>
  <head>
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <style>html,body{margin:0;padding:0;height:100%;background:#000;overflow:hidden}iframe{position:absolute;inset:0;width:100%;height:100%;border:0}</style>
  </head>
  <body>
  <iframe src="https://www.youtube.com/embed/$videoId?autoplay=1&mute=0&playsinline=1&rel=0"
    referrerpolicy="strict-origin-when-cross-origin"
    allow="autoplay; encrypted-media; picture-in-picture; fullscreen" allowfullscreen></iframe>
  </body>
  </html>
  """
    .trimIndent()
