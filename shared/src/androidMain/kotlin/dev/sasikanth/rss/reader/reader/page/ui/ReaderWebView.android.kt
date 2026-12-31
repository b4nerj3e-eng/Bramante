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
import android.content.Context
import android.graphics.Bitmap
import android.os.SystemClock
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.viewinterop.AndroidView
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import dev.sasikanth.rss.reader.network.NetworkErrorKind
import dev.sasikanth.rss.reader.network.networkBlockDetector
import dev.sasikanth.rss.reader.reader.ui.ImageClickEvent
import dev.sasikanth.rss.reader.reader.ui.LocalOnImageClick
import dev.sasikanth.rss.reader.reader.ui.LocalReaderFind
import dev.sasikanth.rss.reader.reader.ui.LocalReaderScrollReporter
import dev.sasikanth.rss.reader.reader.ui.READER_FIND_DEBOUNCE_MILLIS
import dev.sasikanth.rss.reader.translation.TranslationOutcome
import dev.sasikanth.rss.reader.translation.translateToSpanish
import dev.sasikanth.rss.reader.ui.AppTheme
import dev.sasikanth.rss.reader.utils.ExternalLinks
import dev.sasikanth.rss.reader.utils.FullscreenWebChromeClient
import dev.sasikanth.rss.reader.utils.HoldToFastForward
import dev.sasikanth.rss.reader.utils.MediaDownloads
import dev.sasikanth.rss.reader.utils.cancelTouch
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import org.jetbrains.compose.resources.getString
import org.json.JSONArray
import twine.shared.generated.resources.Res
import twine.shared.generated.resources.readerTranslationAlreadySpanish
import twine.shared.generated.resources.readerTranslationFailed
import twine.shared.generated.resources.readerTranslationUnsupported

internal actual val isReaderWebViewSupported: Boolean = true

/**
 * Everything the page's listeners call back into. The web view outlives the composition that made
 * it (see [ReaderWebViewCache]), so the composition that shows it refreshes these on every pass.
 */
private class ReaderWebCallbacks {
  var onDoubleTap: () -> Unit = {}
  var onHaptic: () -> Unit = {}
  var scrollReporter: (Float) -> Unit = {}
  var onMediaLongPress: ((ReaderMedia) -> Unit)? = null
  var onImageClick: (ImageClickEvent) -> Unit = {}
  var onHistoryChanged: (WebView) -> Unit = {}
  var onPageColor: (Int) -> Unit = {}
  var onPageLoaded: () -> Unit = {}
  var onPageVisible: () -> Unit = {}

  /** How far the page is pulled down from its top; 1 is enough to reload it. */
  var onPull: (Float) -> Unit = {}
  var onPullEnd: (reload: Boolean) -> Unit = {}
}

private class ReaderWebViewTag(
  val chromeClient: FullscreenWebChromeClient,
  val callbacks: ReaderWebCallbacks,
)

private val WebView.readerTag: ReaderWebViewTag?
  get() = tag as? ReaderWebViewTag

/**
 * Keeps the last few web views alive when they leave the screen, so coming back from the image
 * viewer or to a nearby article shows the page where it was left instead of loading it again from
 * the top.
 */
private object ReaderWebViewCache {
  private const val MAX_PARKED = 3
  private val parked = LinkedHashMap<String, WebView>()

  fun take(url: String, context: Context): WebView? {
    val webView = parked.remove(url) ?: return null
    if (webView.context !== context) {
      destroy(webView)
      return null
    }
    return webView
  }

  fun park(url: String, webView: WebView) {
    webView.readerTag?.chromeClient?.onHideCustomView()
    (webView.parent as? ViewGroup)?.removeView(webView)
    webView.evaluateJavascript(PAUSE_MEDIA_SCRIPT, null)
    webView.onPause()
    parked.remove(url)?.takeIf { it !== webView }?.let(::destroy)
    parked[url] = webView
    while (parked.size > MAX_PARKED) {
      val oldest = parked.keys.first()
      parked.remove(oldest)?.let(::destroy)
    }
  }

  private fun destroy(webView: WebView) {
    webView.readerTag?.chromeClient?.release()
    CookieManager.getInstance().flush()
    webView.stopLoading()
    webView.destroy()
  }
}

@Composable
internal actual fun ReaderWebView(
  url: String,
  onDoubleTap: () -> Unit,
  active: Boolean,
  modifier: Modifier,
) {
  val hapticFeedback = LocalHapticFeedback.current
  val scrollReporter = LocalReaderScrollReporter.current
  val onMediaLongPress = LocalOnMediaLongPress.current
  val onImageClick = LocalOnImageClick.current
  var webViewRef by remember { mutableStateOf<WebView?>(null) }
  var canGoBack by remember { mutableStateOf(false) }
  var pageLoads by remember { mutableIntStateOf(0) }
  var wasShown by remember { mutableStateOf(false) }
  var isReloading by remember { mutableStateOf(false) }
  val pullState = rememberPullToRefreshState()
  val coroutineScope = rememberCoroutineScope()

  SideEffect {
    webViewRef?.readerTag?.callbacks?.apply {
      this.onDoubleTap = onDoubleTap
      this.onHaptic = { hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress) }
      this.scrollReporter = scrollReporter
      this.onMediaLongPress = onMediaLongPress
      this.onImageClick = onImageClick
      this.onHistoryChanged = { view ->
        canGoBack = view.canGoBack()
        val current = view.url
        if (current != null && current != url) {
          ReaderWebPages.currentUrls[url] = current
        } else {
          ReaderWebPages.currentUrls.remove(url)
        }
      }
      this.onPageColor = { argb ->
        // Plain white is also what the WebView shows before the page paints, so it doesn't replace
        // a colour already found for this page.
        val previous = ReaderWebPages.pageColors[url]
        val isPlainWhite = argb == android.graphics.Color.WHITE
        if (!isPlainWhite || previous == null || previous == Color.White) {
          ReaderWebPages.pageColors[url] = Color(argb)
        }
      }
      this.onPageLoaded = {
        pageLoads++
        isReloading = false
      }
      this.onPageVisible = { isReloading = false }
      this.onPull = { fraction ->
        if (!isReloading) coroutineScope.launch { pullState.snapTo(fraction) }
      }
      this.onPullEnd = { reload ->
        if (!isReloading) {
          if (reload) {
            isReloading = true
            webViewRef?.reload()
          } else {
            coroutineScope.launch { pullState.animateToHidden() }
          }
        }
      }
    }
  }

  LaunchedEffect(isReloading) {
    if (isReloading) pullState.animateToThreshold() else pullState.animateToHidden()
  }

  // Translation of the page in place, with the phone's own translator. It runs again after
  // following a link while it's on, and puts the original text back when turned off.
  val translateWanted = ReaderWebPages.translatedPages[url] == true
  LaunchedEffect(webViewRef, translateWanted, pageLoads) {
    val webView = webViewRef ?: return@LaunchedEffect
    if (translateWanted) {
      if (!translateWebPage(webView)) ReaderWebPages.translatedPages[url] = false
    } else {
      webView.evaluateJavascript(RESTORE_TRANSLATION_SCRIPT, null)
    }
  }

  LaunchedEffect(webViewRef, active) {
    val webView = webViewRef ?: return@LaunchedEffect
    // A page that hasn't been shown yet keeps running, so it finishes loading and laying out its
    // images before the user swipes to it. A page the user leaves is paused as before: that also
    // stops videos inside frames (YouTube and the like), which the pause script can't reach.
    if (active) {
      wasShown = true
      webView.onResume()
      // Look at the header again now that the page is on screen and painted.
      delay(300)
      webView.reportPageColor()
      delay(1200)
      webView.reportPageColor()
    } else {
      webView.evaluateJavascript(PAUSE_MEDIA_SCRIPT, null)
      if (wasShown) webView.onPause() else webView.onResume()
      // A neighbouring page paints off screen: keep reading its header for a while so the top bar
      // already has its colour when the user swipes to it.
      if (!wasShown) {
        repeat(NEIGHBOUR_COLOR_CHECKS) {
          delay(NEIGHBOUR_COLOR_CHECK_MILLIS)
          webView.reportPageColor()
        }
      }
    }
  }

  // Search inside the page, with the WebView's own search: it marks the matches and scrolls to
  // them.
  val find = LocalReaderFind.current?.takeIf { active && it.isActive }
  val findQuery = find?.query.orEmpty()
  LaunchedEffect(webViewRef, find, findQuery, pageLoads) {
    val webView = webViewRef ?: return@LaunchedEffect
    if (find == null || findQuery.isBlank()) {
      webView.setFindListener(null)
      webView.clearMatches()
      find?.onResults(matchCount = 0, currentMatch = -1)
      return@LaunchedEffect
    }
    delay(READER_FIND_DEBOUNCE_MILLIS)
    webView.setFindListener { activeMatch, matchCount, isDoneCounting ->
      if (isDoneCounting && find.isActive) {
        find.onResults(
          matchCount = matchCount,
          currentMatch = if (matchCount > 0) activeMatch else -1,
        )
      }
    }
    webView.findAllAsync(findQuery)
  }
  LaunchedEffect(webViewRef, find) {
    find?.steps?.collect { forward -> webViewRef?.findNext(forward) }
  }

  // After following a link inside the page, back returns to the previous page instead of leaving
  // the article.
  NavigationBackHandler(
    state = rememberNavigationEventState(NavigationEventInfo.None),
    isBackEnabled = active && canGoBack && find == null,
  ) {
    webViewRef?.goBack()
  }

  Box(modifier = if (find != null) modifier.imePadding() else modifier) {
    AndroidView(
      modifier = Modifier.fillMaxSize(),
      factory = { context ->
        val webView =
          ReaderWebViewCache.take(url, context)
            ?: createReaderWebView(context).apply { loadUrl(url) }
        canGoBack = webView.canGoBack()
        webViewRef = webView
        webView
      },
      onRelease = { webView ->
        webViewRef = null
        ReaderWebViewCache.park(url, webView)
      },
    )

    PullToRefreshDefaults.Indicator(
      modifier = Modifier.align(Alignment.TopCenter),
      state = pullState,
      isRefreshing = isReloading,
      containerColor = AppTheme.colorScheme.surfaceContainerHigh,
      color = AppTheme.colorScheme.primary,
    )
  }
}

/**
 * WebView that reloads its page when its width changes a lot, as when a foldable is folded or
 * unfolded. Otherwise the page keeps the layout it got at the old width and, after folding, must be
 * scrolled sideways (also seen in browsers and other apps). After leaving a fullscreen video on a
 * turned screen, reloading would stop the video, so it's done only if the page doesn't fit.
 */
private class FoldAwareWebView(context: Context) : WebView(context) {
  /**
   * Whether the current touch tried to scroll past the top of the page. The page reports it only
   * when nothing inside it (a map, a box with its own scroll) used the gesture.
   */
  var pulledPastTop = false

  override fun onOverScrolled(scrollX: Int, scrollY: Int, clampedX: Boolean, clampedY: Boolean) {
    super.onOverScrolled(scrollX, scrollY, clampedX, clampedY)
    if (clampedY && scrollY <= 0) pulledPastTop = true
  }

  private val reloadIfCut = Runnable {
    if (canScrollHorizontally(1) || canScrollHorizontally(-1)) reload()
  }

  override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
    super.onSizeChanged(w, h, oldw, oldh)
    if (readerTag?.chromeClient?.recentlyLeftFullscreen == true) {
      removeCallbacks(reloadIfCut)
      postDelayed(reloadIfCut, FIT_CHECK_MILLIS)
      return
    }
    if (oldw > 0 && w > 0 && kotlin.math.abs(w - oldw) > oldw / 5 && url != null) {
      post { reload() }
    }
  }
}

@SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
private fun createReaderWebView(context: Context): WebView {
  val callbacks = ReaderWebCallbacks()
  return FoldAwareWebView(context).apply {
    layoutParams =
      ViewGroup.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.MATCH_PARENT,
      )
    settings.javaScriptEnabled = true
    settings.domStorageEnabled = true
    // Draw the page even while it's off screen, so it is already painted as it slides in.
    settings.offscreenPreRaster = true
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
    // Time of the user's last touch on the page, of their last tap (a touch that didn't scroll),
    // and of the moment the current page first showed content. Used to tell what the user did from
    // what the page does on its own.
    var lastUserTouchAt = 0L
    var lastUserTapAt = 0L
    var pageVisibleAt = 0L
    fun touchedRecently() = SystemClock.uptimeMillis() - lastUserTouchAt < USER_ACTION_WINDOW_MILLIS
    fun tappedRecently() = SystemClock.uptimeMillis() - lastUserTapAt < USER_ACTION_WINDOW_MILLIS
    val chromeClient =
      FullscreenWebChromeClient(context, allowPopups = true, allowJsDialogs = { touchedRecently() })
    webChromeClient = chromeClient
    tag = ReaderWebViewTag(chromeClient, callbacks)
    // Downloads started by the page (for example from a video's own menu) go to Downloads/Bramante.
    setDownloadListener { downloadUrl, userAgent, contentDisposition, mimeType, _ ->
      MediaDownloads.enqueue(context, downloadUrl, userAgent, contentDisposition, mimeType)
    }
    webViewClient =
      object : WebViewClient() {
        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
          val scheme = request.url.scheme
          if (scheme != "http" && scheme != "https") {
            // App links (intent://, x-app schemes) go to the installed app when the user tapped;
            // the page's own fallback web address loads otherwise.
            if (request.hasGesture() || tappedRecently()) {
              ExternalLinks.openAppLink(context, request.url.toString())?.let(view::loadUrl)
            }
            return true
          }
          // Links to X, Instagram and the like open in their app when it's installed.
          if (
            request.isForMainFrame &&
              (request.hasGesture() || tappedRecently()) &&
              ExternalLinks.isAppSite(request.url.toString()) &&
              ExternalLinks.openInNativeApp(context, request.url.toString())
          ) {
            return true
          }
          // Error pages of anti ad-block scripts (they load when their ad server is blocked by
          // DNS and send the reader away from the article). Never followed.
          if (request.isForMainFrame && isAdBlockWallHost(request.url.host)) return true
          // Some sites (ad-block walls, "you have been redirected" scripts) send the page to
          // another site a few seconds after it has loaded, without the user doing anything.
          // Once the article is on screen, such jumps to a different site are ignored unless the
          // user just tapped something. Scrolling doesn't count as a tap. Server redirects and
          // redirects while the page is still loading are kept, so shortened and tracking links
          // still lead to the article.
          if (
            request.isForMainFrame &&
              !request.isRedirect &&
              !request.hasGesture() &&
              !tappedRecently() &&
              pageVisibleAt != 0L &&
              SystemClock.uptimeMillis() - pageVisibleAt > SETTLED_PAGE_MILLIS &&
              !isSameSite(view.url, request.url.host)
          ) {
            return true
          }
          return false
        }

        override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
          pageVisibleAt = 0L
        }

        override fun onPageCommitVisible(view: WebView, url: String?) {
          if (pageVisibleAt == 0L) pageVisibleAt = SystemClock.uptimeMillis()
          callbacks.onPageVisible()
          view.evaluateJavascript(MEDIA_POLICY_SCRIPT, null)
          view.evaluateJavascript(IMAGE_TAP_SCRIPT, null)
          view.reportPageColor()
        }

        override fun onPageFinished(view: WebView, url: String?) {
          view.evaluateJavascript(MEDIA_POLICY_SCRIPT, null)
          view.evaluateJavascript(IMAGE_TAP_SCRIPT, null)
          view.reportPageColor()
          // Some headers are styled by scripts after load: look again a little later.
          view.postDelayed({ view.reportPageColor() }, PAGE_COLOR_RECHECK_MILLIS)
          view.postDelayed({ view.reportPageColor() }, PAGE_COLOR_LATE_RECHECK_MILLIS)
          callbacks.onPageLoaded()
        }

        override fun doUpdateVisitedHistory(view: WebView, url: String?, isReload: Boolean) {
          callbacks.onHistoryChanged(view)
        }

        override fun onReceivedError(
          view: WebView,
          request: WebResourceRequest,
          error: WebResourceError,
        ) {
          val kind =
            when (error.errorCode) {
              ERROR_TIMEOUT -> NetworkErrorKind.Timeout
              ERROR_CONNECT -> NetworkErrorKind.Connection
              ERROR_FAILED_SSL_HANDSHAKE -> NetworkErrorKind.Tls
              else -> NetworkErrorKind.Other
            }
          networkBlockDetector.onLoadFailed(
            url = request.url.toString(),
            isMainFrame = request.isForMainFrame,
            kind = kind,
          )
        }
      }

    // Media gestures in embedded frames (other sites) are answered from inside the frame through
    // this interface, which the WebView exposes to every frame.
    addJavascriptInterface(
      object {
        @JavascriptInterface
        fun frameResult(handled: Boolean) {
          post { pendingFrameResult?.let { it(handled) } }
        }
      },
      MEDIA_FRAME_INTERFACE,
    )
    if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
      WebViewCompat.addDocumentStartJavaScript(this, MEDIA_FRAME_SCRIPT, setOf("*"))
      WebViewCompat.addDocumentStartJavaScript(this, VIDEO_EMBED_SCRIPT, setOf("*"))
    }

    val gestureDetector =
      GestureDetector(
        context,
        object : GestureDetector.SimpleOnGestureListener() {
          override fun onDoubleTap(e: MotionEvent): Boolean {
            callbacks.onHaptic()
            // On the left or right edge of a video (also inside embeds such as X or YouTube) a
            // double tap seeks 5 seconds; anywhere else it switches between RSS and web view.
            runMediaAction("seek", e.x, e.y) { handled -> if (!handled) callbacks.onDoubleTap() }
            return true
          }
        },
      )
    // A tap on an image opens it in the app's image viewer (full width, pinch to zoom) instead of
    // the site's own lightbox.
    addJavascriptInterface(
      object {
        @JavascriptInterface
        fun openImage(url: String) {
          if (!url.startsWith("http://") && !url.startsWith("https://")) return
          post { callbacks.onImageClick(ImageClickEvent(imageUrl = url)) }
        }
      },
      IMAGE_TAP_INTERFACE,
    )

    // Holding a playing video plays it at double speed until the finger lifts.
    val density = resources.displayMetrics.density
    val holdToFastForward =
      HoldToFastForward(
        view = this,
        onHold = { x, y, engage -> runMediaAction("fast", x, y) { if (it) engage() } },
        onRelease = { evaluateJavascript(FAST_FORWARD_END_SCRIPT, null) },
      )
    chromeClient.onFullscreenTouch = holdToFastForward::onTouchEvent

    // Long press on an image or a paused video opens the same menu as in the RSS view (save,
    // share, copy link). Images are found by the WebView itself; videos are looked up in the page.
    val verticalLockSlop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
    var lastTouchX = 0f
    var lastTouchY = 0f
    var lastMoveY = 0f
    var lastMoveScrollY = 0
    var movedSinceDown = false
    // Pulling the page down from its top reloads it.
    val pullThreshold = PullToRefreshDefaults.PositionalThreshold.value * density / PULL_FOLLOW
    var startedAtTop = false
    var pullStartY: Float? = null
    setOnLongClickListener { view ->
      val onMediaLongPress = callbacks.onMediaLongPress ?: return@setOnLongClickListener false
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
      val x = lastTouchX / density
      val y = lastTouchY / density
      webView.evaluateJavascript(videoAtPointScript(x, y)) { result ->
        val videoUrl = result?.trim('"')?.takeIf { it.startsWith("http") }
        if (videoUrl != null && !holdToFastForward.isEngaged) {
          onMediaLongPress(ReaderMedia.Video(videoUrl))
        }
      }
      false
    }
    setOnScrollChangeListener { _, _, scrollY, _, oldScrollY ->
      callbacks.scrollReporter((scrollY - oldScrollY).toFloat())
    }
    setOnTouchListener { view, event ->
      if (holdToFastForward.onTouchEvent(event)) {
        cancelTouch(view, event)
        pullStartY?.let { callbacks.onPullEnd(false) }
        pullStartY = null
        return@setOnTouchListener true
      }
      pullStartY?.let { startY ->
        val pull = ((event.y - startY) / pullThreshold).coerceIn(0f, MAX_PULL)
        when (event.actionMasked) {
          MotionEvent.ACTION_MOVE -> callbacks.onPull(pull)
          MotionEvent.ACTION_UP,
          MotionEvent.ACTION_CANCEL -> {
            pullStartY = null
            callbacks.onPullEnd(event.actionMasked == MotionEvent.ACTION_UP && pull >= 1f)
          }
        }
        return@setOnTouchListener true
      }
      gestureDetector.onTouchEvent(event)
      // While pinching, or while the page is zoomed in, keep the gesture in the page so the pager
      // doesn't slide towards the previous or next article.
      if (event.pointerCount >= 2 || (view as WebView).canZoomOut()) {
        view.parent?.requestDisallowInterceptTouchEvent(true)
      }
      if (event.actionMasked == MotionEvent.ACTION_DOWN) {
        lastUserTouchAt = SystemClock.uptimeMillis()
        lastTouchX = event.x
        lastTouchY = event.y
        lastMoveY = event.rawY
        lastMoveScrollY = view.scrollY
        movedSinceDown = false
        startedAtTop = view.scrollY <= 0
        pulledPastTop = false
      }
      if (event.actionMasked == MotionEvent.ACTION_UP) {
        lastUserTouchAt = SystemClock.uptimeMillis()
        if (!movedSinceDown) lastUserTapAt = lastUserTouchAt
      }
      // Swipes that don't scroll the page itself (a cookie banner or a dialog that locks the page,
      // or a box with its own scroll) still hide and show the reader's bar, so whatever the page
      // fixes at the bottom can be reached by swiping up on it.
      if (event.actionMasked == MotionEvent.ACTION_MOVE && event.pointerCount == 1) {
        if (view.scrollY == lastMoveScrollY) {
          callbacks.scrollReporter(lastMoveY - event.rawY)
        }
        lastMoveY = event.rawY
        lastMoveScrollY = view.scrollY
      }
      // Once the finger has clearly moved up or down, the gesture is a scroll of the page: keep it
      // here so a slight sideways drift doesn't switch article.
      if (event.actionMasked == MotionEvent.ACTION_MOVE) {
        val dx = abs(event.x - lastTouchX)
        val dy = abs(event.y - lastTouchY)
        if (dx > verticalLockSlop || dy > verticalLockSlop) movedSinceDown = true
        if (dy > verticalLockSlop && dy > dx) {
          view.parent?.requestDisallowInterceptTouchEvent(true)
          if (
            startedAtTop &&
              pulledPastTop &&
              event.y > lastTouchY &&
              event.pointerCount == 1 &&
              !canZoomOut()
          ) {
            pullStartY = event.y
            cancelTouch(view, event)
            return@setOnTouchListener true
          }
        }
      }
      // Tell the page about the touch from here as well: some sites stop touch events before they
      // reach the media script, which would then take the user's tap on play for autoplay and
      // pause the video.
      if (
        event.actionMasked == MotionEvent.ACTION_DOWN || event.actionMasked == MotionEvent.ACTION_UP
      ) {
        (view as WebView).evaluateJavascript(NATIVE_TOUCH_SCRIPT, null)
      }
      false
    }
  }
}

// Hosts of the error pages that anti ad-block scripts open when their ad server can't be reached.
private val AD_BLOCK_WALL_HOSTS = setOf("error-report.com")

private fun isAdBlockWallHost(host: String?): Boolean {
  if (host == null) return false
  val site = siteOf(host)
  return site in AD_BLOCK_WALL_HOSTS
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
    if (!v || !v.paused) return '';
    var src = v.currentSrc || v.src;
    if (!src) { var s = v.querySelector('source[src]'); if (s) src = s.src; }
    return src && /^https?:/.test(src) ? src : '';
  })();
  """
    .trimIndent()

private const val MEDIA_FRAME_INTERFACE = "BramanteMedia"

private var pendingFrameResult: ((Boolean) -> Unit)? = null

/**
 * Runs a media gesture ("seek" or "fast") at a point of the WebView. The video is looked for in the
 * page and, when the point is over an embedded frame, inside that frame, which answers through
 * [MEDIA_FRAME_INTERFACE]. [onResult] gets whether a video took the gesture.
 */
private fun WebView.runMediaAction(
  action: String,
  x: Float,
  y: Float,
  onResult: (Boolean) -> Unit,
) {
  val density = resources.displayMetrics.density
  evaluateJavascript(MEDIA_FRAME_SCRIPT, null)
  evaluateJavascript(
    "(window.__bramanteMedia ? window.__bramanteMedia('$action', ${x / density}, ${y / density}) : '')"
  ) { result ->
    when (result?.trim('"')) {
      "1" -> onResult(true)
      "f" -> {
        var done = false
        val finish: (Boolean) -> Unit = { handled ->
          if (!done) {
            done = true
            pendingFrameResult = null
            onResult(handled)
          }
        }
        pendingFrameResult = finish
        postDelayed({ finish(false) }, FRAME_RESULT_TIMEOUT_MILLIS)
      }
      else -> onResult(false)
    }
  }
}

private const val FIT_CHECK_MILLIS = 800L

// How much of the finger's movement the reload indicator follows, and how far it can be pulled.
private const val PULL_FOLLOW = 0.5f
private const val MAX_PULL = 1.4f
private const val FRAME_RESULT_TIMEOUT_MILLIS = 400L

// Runs in the page and in every embedded frame. Finds the video under a point and seeks it 5 s
// (edges only) or plays it at 2x while held. Over an iframe the gesture is passed to that frame.
private val MEDIA_FRAME_SCRIPT =
  """
  (function() {
    if (window.__bramanteMedia) return;
    // The WebView's own video controls leave fullscreen when the device is turned away from the
    // video's shape (an upright video on a sideways screen). This listener is added before any
    // video exists, so it runs first and keeps the turn from reaching them.
    window.addEventListener('orientationchange', function(e) {
      var el = document.fullscreenElement;
      if (el && (el instanceof HTMLVideoElement || el.tagName.indexOf('-') > 0)) {
        e.stopImmediatePropagation();
      }
    }, true);
    function videoAt(x, y) {
      var el = document.elementFromPoint(x, y);
      if (el && el.tagName === 'IFRAME') return null;
      for (var n = el; n; n = n.parentElement) {
        if (n instanceof HTMLVideoElement) return n;
        if (n.querySelector) { var q = n.querySelector('video'); if (q) return q; }
      }
      var all = document.querySelectorAll('video');
      for (var i = 0; i < all.length; i++) {
        var r = all[i].getBoundingClientRect();
        if (x >= r.left && x <= r.right && y >= r.top && y <= r.bottom) return all[i];
      }
      return null;
    }
    function bubble(v, forward) {
      var r = v.getBoundingClientRect();
      var b = document.createElement('div');
      b.textContent = forward ? '5 s \u00bb' : '\u00ab 5 s';
      b.style.cssText = 'position:fixed;z-index:2147483647;pointer-events:none;padding:8px 14px;' +
        'border-radius:20px;background:rgba(0,0,0,.6);color:#fff;font:600 15px sans-serif;' +
        'transition:opacity .4s;top:' + (r.top + r.height / 2 - 18) + 'px;' +
        (forward ? 'left:' + (r.right - 90) : 'left:' + (r.left + 20)) + 'px';
      (document.body || document.documentElement).appendChild(b);
      setTimeout(function() { b.style.opacity = '0'; }, 450);
      setTimeout(function() { b.remove(); }, 900);
    }
    function apply(v, action, x) {
      if (action === 'seek') {
        var r = v.getBoundingClientRect();
        var rel = (x - r.left) / (r.width || 1);
        if (rel > 0.35 && rel < 0.65) return false;
        var forward = rel >= 0.65;
        var t = v.currentTime + (forward ? 5 : -5);
        if (isFinite(v.duration)) t = Math.min(t, v.duration - 0.1);
        v.currentTime = Math.max(0, t);
        bubble(v, forward);
        return true;
      }
      if (action === 'fast') {
        if (v.paused) return false;
        window.__bramanteFast = { video: v, rate: v.playbackRate || 1 };
        v.playbackRate = 2;
        return true;
      }
      return false;
    }
    function report(handled) {
      try { if (window.BramanteMedia) window.BramanteMedia.frameResult(handled); } catch (e) {}
    }
    window.__bramanteMedia = function(action, x, y, nested) {
      if (action === 'fastEnd') {
        var f = window.__bramanteFast;
        if (f) { f.video.playbackRate = f.rate; window.__bramanteFast = null; }
        var frames = document.querySelectorAll('iframe');
        for (var i = 0; i < frames.length; i++) {
          try { frames[i].contentWindow.postMessage({ bramanteMedia: 'fastEnd' }, '*'); } catch (e) {}
        }
        return '';
      }
      var v = videoAt(x, y);
      if (v) { var ok = apply(v, action, x); if (nested) report(ok); return ok ? '1' : ''; }
      var el = document.elementFromPoint(x, y);
      if (el && el.tagName === 'IFRAME' && el.contentWindow) {
        var fr = el.getBoundingClientRect();
        el.contentWindow.postMessage({ bramanteMedia: action, x: x - fr.left, y: y - fr.top }, '*');
        return 'f';
      }
      if (nested) report(false);
      return '';
    };
    window.addEventListener('message', function(e) {
      var d = e.data;
      if (d && typeof d === 'object' && d.bramanteMedia) {
        window.__bramanteMedia(d.bramanteMedia, d.x, d.y, true);
      }
    });
  })();
  """
    .trimIndent()

// Fixes for videos embedded in other sites' frames, mainly in Disqus comments. Disqus loads its
// frame without permission for fullscreen, so no video inside a comment can use it; the permission
// only counts if it's there before the frame loads. Disqus also leaves the video's thumbnail as the
// background of a box taller than the player, so part of it shows below the video.
private val VIDEO_EMBED_SCRIPT =
  """
  (function() {
    if (window.__bramanteFrames) return;
    window.__bramanteFrames = true;
    var VIDEO_HOST = /(^|\.)(disqus\.com|youtube\.com|youtube-nocookie\.com|vimeo\.com|embedly\.com)$/;
    function allow(f) {
      if (f.allowFullscreen) return;
      var host = '';
      try { host = new URL(f.src, location.href).hostname; } catch (e) {}
      if (VIDEO_HOST.test(host)) f.allowFullscreen = true;
    }
    var setAttribute = Element.prototype.setAttribute;
    HTMLIFrameElement.prototype.setAttribute = function() {
      setAttribute.apply(this, arguments);
      allow(this);
    };
    var src = Object.getOwnPropertyDescriptor(HTMLIFrameElement.prototype, 'src');
    Object.defineProperty(HTMLIFrameElement.prototype, 'src', {
      configurable: true,
      enumerable: src.enumerable,
      get: src.get,
      set: function(value) {
        src.set.call(this, value);
        allow(this);
      }
    });
    if (location.hostname === 'disqus.com') {
      document.addEventListener('DOMContentLoaded', function() {
        var style = document.createElement('style');
        style.textContent = '.media-activated .media-content-placeholder:has(iframe)' +
          '{background:none!important;min-height:0!important}';
        document.head.appendChild(style);
      });
    }
  })();
  """
    .trimIndent()

private const val FAST_FORWARD_END_SCRIPT =
  "(window.__bramanteMedia && window.__bramanteMedia('fastEnd', 0, 0));"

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

// The colour the page paints at its top (its theme-color, else the background of the header or of
// the page), as "r,g,b", so the reader's top bar can blend with it. Empty when it can't tell.
private const val PAGE_COLOR_RECHECK_MILLIS = 1500L
private const val NEIGHBOUR_COLOR_CHECKS = 10
private const val NEIGHBOUR_COLOR_CHECK_MILLIS = 800L
private const val PAGE_COLOR_LATE_RECHECK_MILLIS = 4000L

/**
 * Reports the colour at the top of the page: what is actually drawn there when the page is at the
 * top, otherwise what the page's code says. Called several times (on load, later, and when the page
 * is shown), since an early look can happen before the header is painted.
 */
private fun WebView.reportPageColor() {
  val callbacks = readerTag?.callbacks ?: return
  sampleTopColor(this)?.let {
    callbacks.onPageColor(it)
    return
  }
  evaluateJavascript(PAGE_COLOR_SCRIPT) { result ->
    val parts = result?.trim('"')?.split(",")?.mapNotNull { it.trim().toIntOrNull() }
    if (parts != null && parts.size == 3) {
      callbacks.onPageColor(android.graphics.Color.rgb(parts[0], parts[1], parts[2]))
    }
  }
}

/**
 * Most common colour in the top rows drawn by the WebView (the site's header), or null when the
 * page isn't scrolled to the top or nothing opaque is drawn there yet.
 */
private fun sampleTopColor(view: WebView): Int? {
  val width = view.width
  if (width <= 0 || view.height <= 0 || view.scrollY > 0) return null
  return runCatching {
      val rows = 6
      val bitmap = Bitmap.createBitmap(width, rows, Bitmap.Config.ARGB_8888)
      val canvas = android.graphics.Canvas(bitmap)
      canvas.translate(-view.scrollX.toFloat(), -view.scrollY.toFloat())
      view.draw(canvas)
      val counts = HashMap<Int, Int>()
      val firstSeen = HashMap<Int, Int>()
      for (y in 2 until rows) {
        for (x in 0 until width step 3) {
          val px = bitmap.getPixel(x, y)
          if (android.graphics.Color.alpha(px) < 250) continue
          // Group nearly equal colours, so gradients and anti-aliasing don't split the vote.
          val key = (px and 0xF0F0F0)
          counts[key] = (counts[key] ?: 0) + 1
          firstSeen.getOrPut(key) { px }
        }
      }
      bitmap.recycle()
      val best = counts.maxByOrNull { it.value } ?: return@runCatching null
      if (best.value < width / 3 / 4) null else firstSeen[best.key]?.or(0xFF000000.toInt())
    }
    .getOrNull()
}

private val PAGE_COLOR_SCRIPT =
  """
  (function() {
    function rgb(c) {
      var m = c && c.match(/rgba?\(([^)]+)\)/);
      if (!m) return null;
      var p = m[1].split(',').map(function(x) { return parseFloat(x); });
      if (p.length > 3 && p[3] < 0.9) return null;
      return [Math.round(p[0]), Math.round(p[1]), Math.round(p[2])];
    }
    function css(c) {
      var d = document.createElement('div');
      d.style.color = c;
      document.body.appendChild(d);
      var v = getComputedStyle(d).color;
      d.remove();
      return v;
    }
    // The colour of what is at the top of the page (usually the site's header), sampled at a few
    // points across; the site's theme-color is only a fallback, as many sites leave it white.
    // Own colour of an element: its background colour, or the first colour of a gradient
    // background (headers such as Genbeta's or Xataka's are gradients).
    function own(el) {
      var st = getComputedStyle(el);
      var c = rgb(st.backgroundColor);
      if (!c && st.backgroundImage && st.backgroundImage.indexOf('gradient') >= 0) {
        var m = st.backgroundImage.match(/rgba?\([^)]+\)/);
        if (m) c = rgb(m[0]);
      }
      return c;
    }
    // Every element stacked at the point, top first, so invisible overlays covering the page are
    // skipped and the first one with a colour wins.
    function topAt(x) {
      var els = document.elementsFromPoint ? document.elementsFromPoint(x, 2)
        : [document.elementFromPoint(x, 2)];
      for (var i = 0; i < els.length; i++) {
        var el = els[i];
        if (!el || el === document.documentElement || el === document.body) continue;
        var r = el.getBoundingClientRect();
        if (r.width < window.innerWidth * 0.5 || r.height < 8) continue;
        var c = own(el);
        if (c) return c;
      }
      return null;
    }
    var w = window.innerWidth, votes = {}, c = null, best = 0;
    [w * 0.1, w / 2, w * 0.9].forEach(function(x) {
      var t = topAt(x);
      if (!t) return;
      var k = t.join(',');
      votes[k] = (votes[k] || 0) + 1;
      if (votes[k] > best) { best = votes[k]; c = t; }
    });
    if (!c) {
      var meta = document.querySelector('meta[name="theme-color"]');
      c = meta && meta.content ? rgb(css(meta.content)) : null;
    }
    if (!c) c = rgb(getComputedStyle(document.body).backgroundColor);
    if (!c) c = rgb(getComputedStyle(document.documentElement).backgroundColor);
    if (!c) c = [255, 255, 255];
    return c.join(',');
  })();
  """
    .trimIndent()

private const val TRANSLATION_CHUNK = 40

/**
 * Translates the text of the page shown, a chunk at a time from the top so the start of the page
 * changes first. Returns false when nothing was translated (already Spanish, unknown language or
 * the translator failed), after telling the user why.
 */
private suspend fun translateWebPage(webView: WebView): Boolean {
  val raw = webView.evaluate(COLLECT_TEXT_SCRIPT) ?: return false
  val texts =
    try {
      val array = JSONArray(raw)
      List(array.length()) { array.getString(it) }
    } catch (e: Exception) {
      return false
    }
  if (texts.isEmpty()) return false
  val sample = texts.take(TRANSLATION_CHUNK).joinToString(" ")
  var start = 0
  for (chunk in texts.chunked(TRANSLATION_CHUNK)) {
    when (val outcome = translateToSpanish(texts = chunk, languageSample = sample)) {
      is TranslationOutcome.Translated -> {
        val translated = JSONArray(outcome.texts).toString()
        webView.evaluateJavascript("($APPLY_TRANSLATION_FUNCTION)($start, $translated);", null)
      }
      TranslationOutcome.AlreadyInTargetLanguage -> {
        webView.toast(getString(Res.string.readerTranslationAlreadySpanish))
        return false
      }
      TranslationOutcome.UnsupportedLanguage -> {
        webView.toast(getString(Res.string.readerTranslationUnsupported))
        return false
      }
      TranslationOutcome.Unavailable,
      is TranslationOutcome.Failed -> {
        webView.toast(getString(Res.string.readerTranslationFailed))
        return start > 0
      }
    }
    start += chunk.size
  }
  return true
}

private fun WebView.toast(message: String) {
  android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_SHORT).show()
}

private suspend fun WebView.evaluate(script: String): String? =
  suspendCancellableCoroutine { continuation ->
    evaluateJavascript(script) { result -> if (continuation.isActive) continuation.resume(result) }
  }

private const val RESTORE_TRANSLATION_FUNCTION =
  "function(){var st=window.__bramanteTr;if(!st)return;" +
    "for(var i=0;i<st.nodes.length;i++){st.nodes[i].nodeValue=st.orig[i];}" +
    "window.__bramanteTr=null;}"

private const val RESTORE_TRANSLATION_SCRIPT = "($RESTORE_TRANSLATION_FUNCTION)();"

// Text of the page in reading order, leaving out scripts, code and form fields. The nodes are kept
// with their original text so the translation can be put in place and undone.
private const val COLLECT_TEXT_SCRIPT =
  "(function(){($RESTORE_TRANSLATION_FUNCTION)();" +
    "if(!document.body)return [];" +
    "var skip=/^(SCRIPT|STYLE|NOSCRIPT|CODE|PRE|TEXTAREA|SVG)$/i;" +
    "var w=document.createTreeWalker(document.body,NodeFilter.SHOW_TEXT,{acceptNode:function(n){" +
    "var t=n.nodeValue;if(!t||!/[A-Za-z\u00C0-\u024F]{2}/.test(t))return 2;" +
    "for(var p=n.parentElement;p;p=p.parentElement){if(skip.test(p.tagName))return 2;}" +
    "return 1;}});" +
    "var nodes=[],texts=[];" +
    "while(w.nextNode()&&nodes.length<3000){nodes.push(w.currentNode);texts.push(w.currentNode.nodeValue.trim());}" +
    "window.__bramanteTr={nodes:nodes,orig:nodes.map(function(n){return n.nodeValue;})};" +
    "return texts;})();"

private const val APPLY_TRANSLATION_FUNCTION =
  "function(start,arr){var st=window.__bramanteTr;if(!st)return;" +
    "for(var i=0;i<arr.length;i++){var n=st.nodes[start+i];if(!n)continue;" +
    "var o=st.orig[start+i];n.nodeValue=o.match(/^\\s*/)[0]+arr[i]+o.match(/\\s*$/)[0];}}"

private const val NATIVE_TOUCH_SCRIPT = "window.__bramanteNativeTouch = Date.now();"

private const val PAUSE_MEDIA_SCRIPT =
  "document.querySelectorAll('video,audio').forEach(function(m){try{m.pause();}catch(e){}});"

// Nothing plays on its own: a video that starts without a recent tap is paused, except silent
// looping clips without controls (used like GIFs). Videos the user starts are unmuted once, so the
// user can still mute them afterwards.
private val MEDIA_POLICY_SCRIPT =
  """
  (function() {
    if (window.__bramantePolicy) return;
    window.__bramantePolicy = true;
    var lastTouch = 0;
    function touched() { lastTouch = Date.now(); }
    ['pointerdown', 'touchstart', 'touchend', 'click'].forEach(function(t) {
      window.addEventListener(t, touched, true);
    });
    function sinceTouch() {
      return Date.now() - Math.max(lastTouch, window.__bramanteNativeTouch || 0);
    }
    function isGifLike(v) { return v.loop && !v.controls && v.muted; }
    // The video controls' three-dot menu (download, speed, picture-in-picture) can't be closed in
    // the WebView once open, so it is emptied: the button then goes away. Download and 2x are in
    // the app's own long-press and hold gestures.
    function trimControls(v) {
      if (!(v instanceof HTMLVideoElement) || v.dataset.bramanteTrimmed) return;
      v.dataset.bramanteTrimmed = '1';
      try {
        if (v.controlsList) {
          ['nodownload', 'noplaybackrate', 'noremoteplayback'].forEach(function(t) {
            v.controlsList.add(t);
          });
        }
        v.disablePictureInPicture = true;
        v.disableRemotePlayback = true;
      } catch (e) {}
    }
    document.querySelectorAll('video').forEach(trimControls);
    ['loadedmetadata', 'play', 'pointerdown'].forEach(function(t) {
      document.addEventListener(t, function(e) { trimControls(e.target); }, true);
    });
    try {
      new MutationObserver(function(list) {
        list.forEach(function(m) {
          m.addedNodes.forEach(function(n) {
            if (n.nodeType !== 1) return;
            if (n.tagName === 'VIDEO') trimControls(n);
            else if (n.querySelectorAll) n.querySelectorAll('video').forEach(trimControls);
          });
        });
      }).observe(document.documentElement, { childList: true, subtree: true });
    } catch (e) {}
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
