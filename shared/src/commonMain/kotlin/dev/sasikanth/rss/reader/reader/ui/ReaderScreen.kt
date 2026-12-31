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

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandIn
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RippleConfiguration
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import androidx.paging.LoadState.NotLoading
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.window.core.layout.WindowSizeClass
import com.mikepenz.markdown.compose.components.markdownComponents
import dev.sasikanth.rss.reader.app.LocalFloatingPaneBottomBarPadding
import dev.sasikanth.rss.reader.app.LocalIsFloatingPane
import dev.sasikanth.rss.reader.app.LocalSnackbarHostState
import dev.sasikanth.rss.reader.app.ReaderNavIcon
import dev.sasikanth.rss.reader.app.foldablePaneSurfaceColor
import dev.sasikanth.rss.reader.components.CircularIconButton
import dev.sasikanth.rss.reader.components.HorizontalPageIndicators
import dev.sasikanth.rss.reader.components.PageIndicatorState
import dev.sasikanth.rss.reader.core.model.local.ResolvedPost
import dev.sasikanth.rss.reader.core.model.local.ThemeVariant
import dev.sasikanth.rss.reader.core.network.utils.UrlUtils
import dev.sasikanth.rss.reader.data.repository.AppFont
import dev.sasikanth.rss.reader.markdown.ReaderMarkdownTable
import dev.sasikanth.rss.reader.markdown.SafeMarkdownCheckBox
import dev.sasikanth.rss.reader.markdown.SafeMarkdownHeader
import dev.sasikanth.rss.reader.markdown.SafeMarkdownHighlightedCodeBlock
import dev.sasikanth.rss.reader.markdown.SafeMarkdownHighlightedCodeFence
import dev.sasikanth.rss.reader.markdown.SafeMarkdownParagraph
import dev.sasikanth.rss.reader.markdown.SafeMarkdownText
import dev.sasikanth.rss.reader.markdown.safeUnescapedTextInNode
import dev.sasikanth.rss.reader.media.PlaybackState
import dev.sasikanth.rss.reader.media.SleepTimerOption
import dev.sasikanth.rss.reader.platform.LocalLinkHandler
import dev.sasikanth.rss.reader.platform.LocalVideoPlayer
import dev.sasikanth.rss.reader.reader.ReaderContentType
import dev.sasikanth.rss.reader.reader.ReaderEvent
import dev.sasikanth.rss.reader.reader.ReaderPanelContent
import dev.sasikanth.rss.reader.reader.ReaderViewModel
import dev.sasikanth.rss.reader.reader.page.ReaderPageViewModel
import dev.sasikanth.rss.reader.reader.page.ReaderTranslation
import dev.sasikanth.rss.reader.reader.page.ReaderTranslationMessage
import dev.sasikanth.rss.reader.reader.page.ui.LocalReaderTopBarHiddenFraction
import dev.sasikanth.rss.reader.reader.page.ui.MediaControls
import dev.sasikanth.rss.reader.reader.page.ui.ReaderPage
import dev.sasikanth.rss.reader.reader.page.ui.ReaderSleepTimerContent
import dev.sasikanth.rss.reader.reader.page.ui.ReaderWebPages
import dev.sasikanth.rss.reader.reader.page.ui.StatusBarDarkIcons
import dev.sasikanth.rss.reader.reader.page.ui.nextPlaybackSpeed
import dev.sasikanth.rss.reader.reader.resolveDynamicThemeSeedUrl
import dev.sasikanth.rss.reader.resources.icons.ArrowBack
import dev.sasikanth.rss.reader.resources.icons.Close
import dev.sasikanth.rss.reader.resources.icons.CollapseContent
import dev.sasikanth.rss.reader.resources.icons.ExpandContent
import dev.sasikanth.rss.reader.resources.icons.Search
import dev.sasikanth.rss.reader.resources.icons.TwineIcons
import dev.sasikanth.rss.reader.share.LocalShareHandler
import dev.sasikanth.rss.reader.ui.AmbientSourceEntry
import dev.sasikanth.rss.reader.ui.AppColorScheme
import dev.sasikanth.rss.reader.ui.AppTheme
import dev.sasikanth.rss.reader.ui.DefaultRippleAlpha
import dev.sasikanth.rss.reader.ui.FloatingBottomBarSharedTransition
import dev.sasikanth.rss.reader.ui.FloatingExitEffectSpec
import dev.sasikanth.rss.reader.ui.LocalAppAmbientBackdropController
import dev.sasikanth.rss.reader.ui.LocalAppColorScheme
import dev.sasikanth.rss.reader.ui.LocalAppFont
import dev.sasikanth.rss.reader.ui.LocalDynamicColorState
import dev.sasikanth.rss.reader.ui.LocalEdgeFadeSurfaceColor
import dev.sasikanth.rss.reader.ui.LocalIsDarkTheme
import dev.sasikanth.rss.reader.ui.LocalNavAnimatedContentScopeOrNull
import dev.sasikanth.rss.reader.ui.LocalSeedColorExtractor
import dev.sasikanth.rss.reader.ui.LocalSharedTransitionScope
import dev.sasikanth.rss.reader.ui.LocalTranslucentStyles
import dev.sasikanth.rss.reader.ui.ReaderInitialAppearance
import dev.sasikanth.rss.reader.ui.SmoothRoundedCornerShape
import dev.sasikanth.rss.reader.ui.TranslucentStyle
import dev.sasikanth.rss.reader.ui.TranslucentStyles
import dev.sasikanth.rss.reader.ui.floatingSpatialSpring
import dev.sasikanth.rss.reader.ui.floatingSurfaceDropShadow
import dev.sasikanth.rss.reader.ui.getOverriddenColorScheme
import dev.sasikanth.rss.reader.ui.horizontalStepTransform
import dev.sasikanth.rss.reader.ui.rememberDynamicColorState
import dev.sasikanth.rss.reader.ui.rememberFloatingBottomBarSharedTransition
import dev.sasikanth.rss.reader.ui.rememberReaderTopBarOverlayModifier
import dev.sasikanth.rss.reader.ui.systemDynamicColorScheme
import dev.sasikanth.rss.reader.ui.toFontFamily
import dev.sasikanth.rss.reader.ui.toSharedElementScope
import dev.sasikanth.rss.reader.ui.twineSoftPressIndication
import dev.sasikanth.rss.reader.ui.typography
import dev.sasikanth.rss.reader.utils.CollectItemTransition
import dev.sasikanth.rss.reader.utils.LocalAmoledSetting
import dev.sasikanth.rss.reader.utils.LocalBlockImage
import dev.sasikanth.rss.reader.utils.LocalWindowSizeClass
import dev.sasikanth.rss.reader.utils.ShortcutHandler
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.intellij.markdown.MarkdownTokenTypes
import org.jetbrains.compose.resources.stringResource
import twine.shared.generated.resources.Res
import twine.shared.generated.resources.buttonClose
import twine.shared.generated.resources.buttonGoBack
import twine.shared.generated.resources.readerCollapseScreen
import twine.shared.generated.resources.readerExpandScreen
import twine.shared.generated.resources.readerFind
import twine.shared.generated.resources.readerPageCount
import twine.shared.generated.resources.readerTranslationAlreadySpanish
import twine.shared.generated.resources.readerTranslationFailed
import twine.shared.generated.resources.readerTranslationUnsupported

private val ReaderActionsPanelShape = SmoothRoundedCornerShape(36.dp)
private val PanelDarkMaterialColorScheme = darkColorScheme()
private val PanelSizeTransformSpec = floatingSpatialSpring(IntSize.VisibilityThreshold)

@OptIn(ExperimentalComposeUiApi::class, FlowPreview::class)
@Composable
internal fun ReaderScreen(
  viewModel: ReaderViewModel,
  pageViewModelFactory: @Composable (ResolvedPost) -> ReaderPageViewModel,
  onBack: () -> Unit,
  openPaywall: () -> Unit,
  onImageClick: (ImageClickEvent) -> Unit,
  toggleLightStatusBar: (Boolean) -> Unit,
  toggleLightNavBar: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
  onClose: () -> Unit = onBack,
  navIcon: ReaderNavIcon = ReaderNavIcon.Back,
  isReaderPaneExpanded: Boolean = false,
  toggleReaderPaneExpanded: (() -> Unit)? = null,
  initialPost: ResolvedPost? = null,
  initialAppearance: ReaderInitialAppearance? = null,
  isTwoPane: Boolean = false,
  isAutoSelected: Boolean = false,
  promoteAutoSelectedTick: Int = 0,
  onUserInteracted: () -> Unit = {},
) {
  val coroutineScope = rememberCoroutineScope()
  val state by viewModel.state.collectAsStateWithLifecycle()
  val posts = state.posts.collectAsLazyPagingItems()
  val linkHandler = LocalLinkHandler.current
  val handleWatchVideo = rememberWatchVideoHandler(viewModel = viewModel)
  val seedColorExtractor = LocalSeedColorExtractor.current
  val appDynamicColorState = LocalDynamicColorState.current
  val ambientBackdropController = LocalAppAmbientBackdropController.current
  val isFloatingPane = LocalIsFloatingPane.current
  val isUnexpandedFloatingPane = isFloatingPane && !isReaderPaneExpanded
  val useRootAmbientLayer = !isTwoPane && !isFloatingPane && ambientBackdropController != null
  val shouldBlockImage = LocalBlockImage.current
  val podcastHeroVisibility = remember { mutableStateMapOf<String, Boolean>() }
  val pageBackdropVisibilityProviders = remember { mutableStateMapOf<String, () -> Float>() }
  val enrichedPodcastArtworkUrls = remember { mutableStateMapOf<String, String>() }

  val defaultLightValues =
    remember(appDynamicColorState) { appDynamicColorState.lightAppColorScheme.peekValues() }
  val defaultDarkValues =
    remember(appDynamicColorState) { appDynamicColorState.darkAppColorScheme.peekValues() }
  val localArticleDynamicColorState =
    rememberDynamicColorState(
      defaultLightAppColorScheme = defaultLightValues,
      defaultDarkAppColorScheme = defaultDarkValues,
    )
  val activeDynamicColorState =
    if (useRootAmbientLayer) appDynamicColorState else localArticleDynamicColorState

  val readerLinkHandler = remember {
    object : UriHandler {
      override fun openUri(uri: String) {
        coroutineScope.launch { linkHandler.openLink(uri) }
      }
    }
  }
  val initialPostIndex = remember { state.activePostIndex }
  val initialPostId = remember { state.activePostId }
  var initialPageRestored by rememberSaveable { mutableStateOf(false) }
  var initialTargetPage by rememberSaveable { mutableStateOf<Int?>(null) }
  val targetInitialPage = initialTargetPage ?: initialPostIndex
  val effectivePageCount =
    resolveEffectiveReaderPageCount(
      pagedItemCount = posts.itemCount,
      initialPostIndex = initialPostIndex,
      hasInitialPost = initialPost != null,
    )
  val pagerState = rememberPagerState(initialPage = state.activePostIndex) { effectivePageCount }
  val baseViewConfiguration = LocalViewConfiguration.current
  val pagerViewConfiguration =
    remember(baseViewConfiguration) { ReaderPagerViewConfiguration(baseViewConfiguration) }
  val barVisibilityThresholdPx = with(LocalDensity.current) { 24.dp.toPx() }
  val barVisibility =
    remember(barVisibilityThresholdPx) { ReaderBarVisibility(barVisibilityThresholdPx) }
  val find = remember { ReaderFindState() }
  LaunchedEffect(pagerState, barVisibility) {
    snapshotFlow { pagerState.settledPage }
      .collect {
        barVisibility.show()
        find.close()
      }
  }
  // In the web view the top bar stays put: the page starts below it and moving either of them
  // while scrolling looked jumpy.
  var isSettledPageWebView by remember { mutableStateOf(false) }
  val topBarHiddenFraction =
    animateFloatAsState(
      targetValue =
        if (
          barVisibility.isVisible ||
            isSettledPageWebView ||
            find.isActive ||
            state.panelContent != ReaderPanelContent.Actions
        ) {
          0f
        } else {
          1f
        },
      label = "readerTopBarHiddenFraction",
    )
  val pagerHapticFeedback = LocalHapticFeedback.current
  val isPagerDragged by pagerState.interactionSource.collectIsDraggedAsState()
  LaunchedEffect(pagerState, pagerHapticFeedback) {
    var hasTickedForSwipe = false
    var lastPage = pagerState.currentPage
    snapshotFlow {
        Triple(
          isPagerDragged,
          abs(pagerState.currentPageOffsetFraction) >= READER_PAGER_HAPTIC_THRESHOLD,
          pagerState.currentPage,
        )
      }
      .distinctUntilChanged()
      .collect { (isDragged, isPastThreshold, currentPage) ->
        val pageChanged = currentPage != lastPage
        lastPage = currentPage
        if (isDragged && !isPastThreshold && !pageChanged) hasTickedForSwipe = false
        if ((isDragged && isPastThreshold || pageChanged) && !hasTickedForSwipe) {
          hasTickedForSwipe = true
          pagerHapticFeedback.performHapticFeedback(HapticFeedbackType.SegmentTick)
        }
        if (!isDragged && !pagerState.isScrollInProgress) hasTickedForSwipe = false
      }
  }
  val pagerResistance = remember(pagerState) { ReaderPagerResistance(pagerState) }
  val exitScreen by viewModel.exitScreen.collectAsStateWithLifecycle(false)
  val navTransition = LocalNavAnimatedContentScopeOrNull.current?.transition
  val sharedTransitionScope = LocalSharedTransitionScope.current
  var hasInitialTransitionSettled by remember { mutableStateOf(false) }
  var anchoredPostId by rememberSaveable {
    mutableStateOf(initialPostId.takeIf { it.isNotBlank() })
  }
  LaunchedEffect(posts.itemCount) {
    if (!initialPageRestored && posts.itemCount > 0) {
      if (!pagerState.isScrollInProgress) {
        val targetPage =
          resolveInitialReaderPage(
            initialPostIndex = initialPostIndex,
            initialPostId = initialPostId,
            itemCount = posts.itemCount,
            peekPostId = { index -> runCatching { posts.peek(index) }.getOrNull()?.id },
          )
        initialTargetPage = targetPage
        if (pagerState.currentPage != targetPage) {
          pagerState.scrollToPage(targetPage)
        }
      } else {
        anchoredPostId = runCatching { posts.peek(pagerState.currentPage) }.getOrNull()?.id
      }
      initialPageRestored = true
    }
  }

  LaunchedEffect(
    navTransition,
    sharedTransitionScope,
    isUnexpandedFloatingPane,
    isTwoPane,
    pagerState,
  ) {
    if (!hasInitialTransitionSettled) {
      if (isUnexpandedFloatingPane || isTwoPane) {
        withTimeoutOrNull(300.milliseconds) {
          snapshotFlow { pagerState.isScrollInProgress }.first { it }
        }
      } else if (navTransition != null && navTransition.isTransitioning) {
        snapshotFlow {
            (!navTransition.isTransitioning && sharedTransitionScope?.isTransitionActive != true) ||
              pagerState.isScrollInProgress
          }
          .first { it }
      } else {
        withTimeoutOrNull(300.milliseconds) {
          snapshotFlow {
              (navTransition != null && navTransition.isTransitioning) ||
                sharedTransitionScope?.isTransitionActive == true ||
                pagerState.isScrollInProgress
            }
            .first { it }
        }
        if (
          (navTransition?.isTransitioning == true ||
            sharedTransitionScope?.isTransitionActive == true) && !pagerState.isScrollInProgress
        ) {
          snapshotFlow {
              (navTransition?.isTransitioning != true &&
                sharedTransitionScope?.isTransitionActive != true) || pagerState.isScrollInProgress
            }
            .first { it }
        }
      }
      hasInitialTransitionSettled = true
    }
  }

  SideEffect(hasInitialTransitionSettled) {
    if (hasInitialTransitionSettled) {
      viewModel.dispatch(ReaderEvent.OnInitialTransitionSettled)
    }
  }

  LaunchedEffect(pagerState, posts) {
    launch {
      snapshotFlow { pagerState.settledPage }
        .collect { page ->
          if (!initialPageRestored) return@collect
          val postAtPage = runCatching { posts.peek(page) }.getOrNull() ?: return@collect
          if (
            anchoredPostId == initialPostId &&
              page == initialTargetPage &&
              postAtPage.id != initialPostId
          ) {
            return@collect
          }
          anchoredPostId = postAtPage.id
        }
    }

    launch {
      snapshotFlow {
          val page = pagerState.currentPage
          Triple(page, posts.itemCount, runCatching { posts.peek(page) }.getOrNull()?.id)
        }
        .collect { (page, itemCount, postIdAtPage) ->
          val anchor = anchoredPostId
          if (
            !initialPageRestored ||
              anchor == null ||
              postIdAtPage == null ||
              postIdAtPage == anchor ||
              pagerState.isScrollInProgress
          ) {
            return@collect
          }

          val anchorIndex =
            posts.indexOfPostNear(postId = anchor, page = page, itemCount = itemCount)
              ?: posts.indexOfPost(postId = anchor, itemCount = itemCount)
          if (anchorIndex != null && anchorIndex != page) {
            pagerState.scrollToPage(anchorIndex)
          }
        }
    }

    // Publish the active post from the settled page rather than per-page visibility:
    // onVisibilityChanged ignores parent clipping, so in a split layout the pager's
    // beyond-viewport neighbor overlaps the list pane and falsely reports as visible.
    // The debounce keeps the initial page-restore scroll from publishing page 0.
    launch {
      snapshotFlow { pagerState.settledPage to posts.itemCount }
        .debounce(250.milliseconds)
        .collect { (page, itemCount) ->
          if (page in 0 until itemCount) {
            val readerPost = runCatching { posts.peek(page) }.getOrNull()
            if (readerPost != null) {
              viewModel.dispatch(ReaderEvent.PostPageChanged(page, readerPost))
            }
          }
        }
    }
  }

  val effectiveThemeVariant =
    if (state.hasLoadedAppearanceSettings || initialAppearance == null) {
      state.selectedThemeVariant
    } else {
      initialAppearance.themeVariant
    }
  val effectiveAppFont =
    if (state.hasLoadedAppearanceSettings || initialAppearance == null) {
      state.appFont
    } else {
      initialAppearance.appFont
    }
  val effectiveReaderFont: AppFont? =
    if (state.hasLoadedAppearanceSettings || initialAppearance == null) {
      state.selectedReaderFont
    } else {
      initialAppearance.readerFont
    }
  val effectiveFontScaleFactor =
    if (state.hasLoadedAppearanceSettings || initialAppearance == null) {
      state.readerFontScaleFactor
    } else {
      initialAppearance.fontScaleFactor
    }
  val effectiveLineHeightScaleFactor =
    if (state.hasLoadedAppearanceSettings || initialAppearance == null) {
      state.readerLineHeightScaleFactor
    } else {
      initialAppearance.lineHeightScaleFactor
    }

  val currentOnUserInteracted by rememberUpdatedState(onUserInteracted)
  var hasPromotedAutoSelected by remember(initialPostId) { mutableStateOf(!isAutoSelected) }
  val promoteAutoSelected = {
    if (!hasPromotedAutoSelected) {
      hasPromotedAutoSelected = true
      viewModel.dispatch(ReaderEvent.OnUserInteracted)
      currentOnUserInteracted()
    }
  }

  LaunchedEffect(promoteAutoSelectedTick, isAutoSelected) {
    if (isAutoSelected && promoteAutoSelectedTick > 0) {
      promoteAutoSelected()
    }
  }

  LaunchedEffect(pagerState.currentPage, targetInitialPage, initialPageRestored, isAutoSelected) {
    if (isAutoSelected && initialPageRestored && pagerState.currentPage != targetInitialPage) {
      promoteAutoSelected()
    }
  }

  // In a split layout the list pane keeps the app theme, so article-based dynamic colors
  // in the reader pane would clash with it.
  val isDynamicColorEnabled =
    effectiveThemeVariant == ThemeVariant.Dynamic && !isUnexpandedFloatingPane && !isTwoPane
  val isSettledPostLoaded by
    remember(pagerState, posts, initialPost, targetInitialPage) {
      derivedStateOf {
        resolveReaderPagePost(
          page = pagerState.settledPage,
          pagedItemCount = posts.itemCount,
          getPagedPost = { index -> runCatching { posts.peek(index) }.getOrNull() },
          initialPost = initialPost,
          targetInitialPage = targetInitialPage,
        ) != null
      }
    }

  LaunchedEffect(
    isDynamicColorEnabled,
    shouldBlockImage,
    useRootAmbientLayer,
    activeDynamicColorState,
    ambientBackdropController,
  ) {
    if (!isDynamicColorEnabled || shouldBlockImage) {
      if (useRootAmbientLayer) {
        ambientBackdropController.updateReaderSeedTransition(
          fromSeedColor = null,
          toSeedColor = null,
          progress = 0f,
        )
      } else {
        activeDynamicColorState.reset()
      }
    }
  }

  LaunchedEffect(
    pagerState,
    posts,
    isDynamicColorEnabled,
    shouldBlockImage,
    hasInitialTransitionSettled,
  ) {
    if (!isDynamicColorEnabled || shouldBlockImage) return@LaunchedEffect

    snapshotFlow {
        val itemCount = posts.itemCount
        val settledPage = pagerState.settledPage
        val loaded = runCatching { posts.peek(settledPage) }.getOrNull() != null
        Triple(settledPage, itemCount, loaded)
      }
      .distinctUntilChanged()
      .collect { (settledPage, itemCount, _) ->
        if (itemCount == 0) return@collect
        val pageRange =
          if (hasInitialTransitionSettled) {
            (settledPage - 1).coerceAtLeast(0)..(settledPage + 1).coerceAtMost(itemCount - 1)
          } else {
            settledPage.coerceIn(0, itemCount - 1)..settledPage.coerceIn(0, itemCount - 1)
          }

        for (page in pageRange) {
          val post = runCatching { posts.peek(page) }.getOrNull()
          if (post?.seedColor == null) {
            val seedUrl = post?.resolveDynamicThemeSeedUrl()
            if (!seedUrl.isNullOrBlank()) {
              launch { seedColorExtractor.calculateSeedColor(url = seedUrl) }
            }
          }
        }
      }
  }

  pagerState.CollectItemTransition(
    effectivePageCount,
    isSettledPostLoaded,
    isDynamicColorEnabled,
    shouldBlockImage,
    useRootAmbientLayer,
    activeDynamicColorState,
    ambientBackdropController,
    itemProvider = { index ->
      if (shouldBlockImage || index !in 0 until effectivePageCount) {
        null
      } else {
        resolveReaderPagePost(
          page = index,
          pagedItemCount = posts.itemCount,
          getPagedPost = { itemIndex -> runCatching { posts.peek(itemIndex) }.getOrNull() },
          initialPost = initialPost,
          targetInitialPage = targetInitialPage,
        )
      }
    },
  ) { fromItem, toItem, offset ->
    if (isDynamicColorEnabled) {
      val fromUrl = fromItem?.resolveDynamicThemeSeedUrl()
      val toUrl = toItem?.resolveDynamicThemeSeedUrl()
      val fromSeedColor =
        fromItem?.seedColor?.let { Color(it) }
          ?: seedColorExtractor.cachedSeedColor(url = fromUrl)
          ?: seedColorExtractor.calculateSeedColor(url = fromUrl)
      val toSeedColor =
        toItem?.seedColor?.let { Color(it) }
          ?: seedColorExtractor.cachedSeedColor(url = toUrl)
          ?: seedColorExtractor.calculateSeedColor(url = toUrl)

      if (useRootAmbientLayer) {
        ambientBackdropController.updateReaderSeedTransition(
          fromSeedColor = fromSeedColor,
          toSeedColor = toSeedColor,
          progress = offset,
        )
      } else {
        activeDynamicColorState.animate(
          fromSeedColor = fromSeedColor,
          toSeedColor = toSeedColor,
          progress = offset,
        )
      }
    }
  }

  SideEffect(state.openPaywall) {
    if (state.openPaywall) {
      openPaywall()
      viewModel.dispatch(ReaderEvent.MarkOpenPaywallDone)
    }
  }

  SideEffect(exitScreen) {
    if (exitScreen) {
      onBack()
    }
  }

  SideEffect(posts.itemCount, posts.loadState.refresh) {
    if (posts.itemCount == 0 && posts.loadState.refresh is NotLoading) {
      onBack()
    }
  }

  NavigationBackHandler(
    state = rememberNavigationEventState(NavigationEventInfo.None),
    isBackEnabled = state.isPanelExpanded,
  ) {
    when (val panel = state.panelContent) {
      is ReaderPanelContent.SleepTimer if panel.openedFromPlayer -> {
        viewModel.dispatch(
          ReaderEvent.ShowPanelContent(ReaderPanelContent.Player(panel.targetPostId))
        )
      }
      else -> viewModel.dispatch(ReaderEvent.CollapsePanel)
    }
  }

  NavigationBackHandler(
    state = rememberNavigationEventState(NavigationEventInfo.None),
    isBackEnabled = find.isActive,
    onBackCompleted = find::close,
  )

  val isParentThemeDark = AppTheme.isDark
  val isDarkTheme =
    remember(effectiveThemeVariant, isParentThemeDark) {
      effectiveThemeVariant.isDark(isParentThemeDark)
    }

  SideEffect(isDarkTheme, isFloatingPane) {
    if (!isFloatingPane) {
      toggleLightStatusBar(!isDarkTheme)
      toggleLightNavBar(!isDarkTheme)
    }
  }

  val snackbarHostState = remember { SnackbarHostState() }
  val resolvedReaderFont = effectiveReaderFont ?: effectiveAppFont
  val fontFamily = resolvedReaderFont.toFontFamily()
  val typography =
    remember(fontFamily, effectiveFontScaleFactor, effectiveLineHeightScaleFactor) {
      typography(
        fontFamily = fontFamily,
        fontScalingFactor = effectiveFontScaleFactor,
        lineHeightScalingFactor = effectiveLineHeightScaleFactor,
      )
    }

  CompositionLocalProvider(
    LocalDynamicColorState provides activeDynamicColorState,
    LocalUriHandler provides readerLinkHandler,
    LocalSnackbarHostState provides snackbarHostState,
  ) {
    val sourceColorScheme = AppTheme.colorScheme
    val systemDynamicColors =
      if (effectiveThemeVariant == ThemeVariant.SystemDynamic) {
        systemDynamicColorScheme(isDarkTheme)
      } else {
        null
      }
    val overriddenColorScheme =
      remember(effectiveThemeVariant, isDarkTheme, sourceColorScheme, systemDynamicColors) {
        systemDynamicColors ?: effectiveThemeVariant.getOverriddenColorScheme(isDarkTheme)
      }

    val darkAppColorScheme = appDynamicColorState.darkAppColorScheme
    val systemDynamicDarkColors =
      if (effectiveThemeVariant == ThemeVariant.SystemDynamic) {
        systemDynamicColorScheme(true)
      } else {
        null
      }
    val overriddenDarkColorScheme =
      remember(effectiveThemeVariant, darkAppColorScheme, systemDynamicDarkColors) {
        systemDynamicDarkColors ?: effectiveThemeVariant.getOverriddenColorScheme(true)
      }

    AppTheme(
      useDarkTheme = isDarkTheme,
      typography = typography,
      overriddenColorScheme = overriddenColorScheme,
    ) {
      val settledPost =
        if (effectivePageCount > 0 && pagerState.settledPage in 0 until effectivePageCount) {
          resolveReaderPagePost(
            page = pagerState.settledPage,
            pagedItemCount = posts.itemCount,
            getPagedPost = { index -> runCatching { posts.peek(index) }.getOrNull() },
            initialPost = initialPost,
            targetInitialPage = targetInitialPage,
          )
        } else {
          null
        }
      val settledPageViewModel = settledPost?.let { pageViewModelFactory.invoke(it) }
      val settledShowWebViewFlow =
        settledPageViewModel?.showWebView ?: remember { MutableStateFlow(false) }
      val settledShowWebView by settledShowWebViewFlow.collectAsStateWithLifecycle()
      val settledIsWebView = settledShowWebView && settledPageViewModel?.canShowWebView == true
      SideEffect { isSettledPageWebView = settledIsWebView }
      // In the web view the band behind the top bar takes the page's own colour, so light pages
      // don't get a dark block on top.
      // While swiping between articles the band blends from one page's colour to the next, so the
      // colour is already there when the swipe ends instead of appearing afterwards.
      val webBandColorAt: (Int) -> Color? = { page ->
        if (page in 0 until effectivePageCount) {
          resolveReaderPagePost(
              page = page,
              pagedItemCount = posts.itemCount,
              getPagedPost = { index -> runCatching { posts.peek(index) }.getOrNull() },
              initialPost = initialPost,
              targetInitialPage = targetInitialPage,
            )
            ?.link
            ?.takeIf { ReaderWebPages.webModeLinks[it] == true }
            ?.let { ReaderWebPages.pageColors[it] }
        } else {
          null
        }
      }
      val bandColorNow: () -> Color = {
        val page = pagerState.currentPage
        val offset = pagerState.currentPageOffsetFraction
        val from = webBandColorAt(page) ?: Color.Transparent
        val to =
          if (offset == 0f) from
          else webBandColorAt(if (offset > 0f) page + 1 else page - 1) ?: Color.Transparent
        lerp(from, to, abs(offset).coerceIn(0f, 1f))
      }
      val topBarBandModifier =
        Modifier.drawBehind {
          val color = bandColorNow()
          if (color.alpha > 0f) drawRect(color)
        }
      // Status bar icons follow the colour actually drawn behind them, also mid-swipe.
      val currentBandColorNow by rememberUpdatedState(bandColorNow)
      val darkStatusIcons by remember {
        derivedStateOf {
          val color = currentBandColorNow()
          color.alpha > 0.5f && color.copy(alpha = 1f).luminance() > 0.5f
        }
      }
      StatusBarDarkIcons(dark = darkStatusIcons)

      ShortcutHandler { event ->
        if (event.type != KeyEventType.KeyUp || find.isActive) return@ShortcutHandler false

        return@ShortcutHandler when (event.key) {
          Key.DirectionRight -> {
            coroutineScope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }

            true
          }
          Key.DirectionLeft -> {
            coroutineScope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }

            true
          }
          Key.B if settledPost != null -> {
            viewModel.dispatch(
              ReaderEvent.TogglePostBookmark(
                postId = settledPost.id,
                currentBookmarkStatus = settledPost.bookmarked,
              )
            )

            true
          }
          Key.U if settledPost != null -> {
            if (settledPageViewModel?.contentType is ReaderContentType.Podcast) {
              viewModel.dispatch(
                ReaderEvent.TogglePostReadStatus(
                  postId = settledPost.id,
                  currentReadStatus = settledPost.read,
                )
              )
            } else {
              viewModel.dispatch(ReaderEvent.OnMarkAsUnread(postId = settledPost.id))
            }

            true
          }
          Key.V if settledPost != null -> {
            coroutineScope.launch { linkHandler.openLink(settledPost.link) }

            true
          }
          Key.S -> {
            val nextPanel =
              if (state.panelContent == ReaderPanelContent.Customizations) {
                ReaderPanelContent.Actions
              } else {
                ReaderPanelContent.Customizations
              }
            viewModel.dispatch(ReaderEvent.ShowPanelContent(nextPanel))

            true
          }
          Key.Spacebar -> {
            val playback = viewModel.playbackState.value
            when {
              settledPost != null &&
                settledPageViewModel != null &&
                settledPageViewModel.contentType is ReaderContentType.Podcast &&
                settledPageViewModel.audioPlayer.isAvailable -> {
                if (playback.playingPostId == settledPost.id) {
                  if (playback.isPlaying || playback.buffering) {
                    viewModel.pauseAudio()
                  } else {
                    viewModel.resumeAudio()
                  }
                } else {
                  settledPageViewModel.playAudio()
                }
                true
              }
              playback.playingPostId != null -> {
                if (playback.isPlaying || playback.buffering) {
                  viewModel.pauseAudio()
                } else {
                  viewModel.resumeAudio()
                }
                true
              }
              else -> false
            }
          }
          Key.LeftBracket -> {
            if (viewModel.playbackState.value.playingPostId != null) {
              viewModel.seekBackward()
              true
            } else {
              false
            }
          }
          Key.RightBracket -> {
            if (viewModel.playbackState.value.playingPostId != null) {
              viewModel.seekForward()
              true
            } else {
              false
            }
          }
          Key.Escape -> {
            onBack()

            true
          }
          else -> false
        }
      }

      val colorScheme = AppTheme.colorScheme
      val readerSharedScope = state.fromScreen.toSharedElementScope()
      val isReaderSharedChromeEnabled = readerSharedScope != null

      if (useRootAmbientLayer) {
        val pagedItemCount = posts.itemCount
        val currentPage = pagerState.currentPage
        val rootEntries =
          if (effectivePageCount <= 0) {
            emptyList()
          } else {
            val clampedPage = currentPage.coerceIn(0, effectivePageCount - 1)
            val firstPage = (clampedPage - 1).coerceAtLeast(0)
            val lastPage = (clampedPage + 1).coerceAtMost(effectivePageCount - 1)
            buildList {
              for (page in firstPage..lastPage) {
                val post =
                  resolveReaderPagePost(
                    page = page,
                    pagedItemCount = pagedItemCount,
                    getPagedPost = { index -> runCatching { posts.peek(index) }.getOrNull() },
                    initialPost = initialPost,
                    targetInitialPage = targetInitialPage,
                  ) ?: continue
                val enrichedUrl = enrichedPodcastArtworkUrls[post.id]
                add(
                  AmbientSourceEntry(
                    page = page,
                    postId = post.id,
                    spec =
                      post.resolveReaderAmbientBackdropSpec(
                        isDarkTheme = isDarkTheme,
                        enrichedCoverArtUrl = enrichedUrl,
                      ),
                  )
                )
              }
            }
          }
        val readerExactPageProvider =
          remember(pagerState) { { pagerState.currentPage + pagerState.currentPageOffsetFraction } }
        SideEffect {
          ambientBackdropController.updateReaderSource(
            entries = rootEntries,
            exactPageProvider = readerExactPageProvider,
            scrollVisibilityProviders = pageBackdropVisibilityProviders,
          )
        }
        DisposableEffect(ambientBackdropController) {
          onDispose { ambientBackdropController.clearReaderSource() }
        }
      }

      val readerContainerColor =
        if (isFloatingPane) {
          foldablePaneSurfaceColor(
            colorScheme = colorScheme,
            isDarkTheme = isDarkTheme,
            useAmoled = LocalAmoledSetting.current,
          )
        } else {
          Color.Transparent
        }
      val interactionModifier =
        if (isAutoSelected && !hasPromotedAutoSelected) {
          Modifier.pointerInput(initialPostId) {
            awaitEachGesture {
              awaitPointerEvent(PointerEventPass.Initial)
              promoteAutoSelected()
            }
          }
        } else {
          Modifier
        }

      val edgeFadeSurfaceColor = if (isFloatingPane) readerContainerColor else Color.Unspecified

      // A solid-ish backing so the top bar buttons stay readable over light header images.
      val topBarButtonBackground = colorScheme.backdrop.copy(alpha = 0.72f)
      val topBarHiddenFractionProvider =
        remember(topBarHiddenFraction) { { topBarHiddenFraction.value } }
      CompositionLocalProvider(
        LocalEdgeFadeSurfaceColor provides edgeFadeSurfaceColor,
        LocalReaderTopBarHiddenFraction provides topBarHiddenFractionProvider,
        LocalReaderFind provides find,
      ) {
        Scaffold(
          modifier = modifier.fillMaxSize().then(interactionModifier),
          topBar = {
            if (find.isActive) {
              ReaderFindBar(
                state = find,
                buttonBackground = topBarButtonBackground,
                modifier = topBarBandModifier,
              )
              return@Scaffold
            }
            CenterAlignedTopAppBar(
              modifier =
                rememberReaderTopBarOverlayModifier(enabled = isReaderSharedChromeEnabled)
                  .then(topBarBandModifier)
                  .graphicsLayer {
                    val hidden = topBarHiddenFraction.value
                    translationY = -hidden * size.height
                    alpha = 1f - hidden
                  },
              expandedHeight = 56.dp,
              colors =
                TopAppBarDefaults.topAppBarColors(
                  containerColor = Color.Transparent,
                  scrolledContainerColor = Color.Transparent,
                ),
              navigationIcon = {
                when (navIcon) {
                  ReaderNavIcon.None -> Unit
                  ReaderNavIcon.Back -> {
                    CircularIconButton(
                      backgroundColor = topBarButtonBackground,
                      modifier = Modifier.padding(start = 12.dp),
                      icon = TwineIcons.ArrowBack,
                      label = stringResource(Res.string.buttonGoBack),
                      onClick = onBack,
                    )
                  }
                  ReaderNavIcon.Close -> {
                    CircularIconButton(
                      backgroundColor = topBarButtonBackground,
                      modifier = Modifier.padding(start = 12.dp),
                      icon = TwineIcons.Close,
                      label = stringResource(Res.string.buttonClose),
                      onClick = onClose,
                    )
                  }
                }
              },
              title = {
                Box(
                  modifier =
                    Modifier.clip(RoundedCornerShape(50))
                      .background(topBarButtonBackground)
                      .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                  ReaderTopBarTitle(pagerState = pagerState, totalPageCount = posts.itemCount)
                }
              },
              actions = {
                if (
                  settledIsWebView || settledPageViewModel?.contentType is ReaderContentType.Article
                ) {
                  CircularIconButton(
                    backgroundColor = topBarButtonBackground,
                    modifier = Modifier.padding(end = 12.dp),
                    icon = TwineIcons.Search,
                    label = stringResource(Res.string.readerFind),
                    onClick = find::open,
                  )
                }
                if (toggleReaderPaneExpanded != null) {
                  CircularIconButton(
                    backgroundColor = topBarButtonBackground,
                    modifier = Modifier.padding(end = 12.dp),
                    icon =
                      if (isReaderPaneExpanded) {
                        TwineIcons.CollapseContent
                      } else {
                        TwineIcons.ExpandContent
                      },
                    label =
                      stringResource(
                        if (isReaderPaneExpanded) {
                          Res.string.readerCollapseScreen
                        } else {
                          Res.string.readerExpandScreen
                        }
                      ),
                    onClick = toggleReaderPaneExpanded,
                  )
                }
              },
            )
          },
          snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
          containerColor = readerContainerColor,
          contentColor = Color.Unspecified,
        ) { paddingValues ->
          Box(modifier = Modifier.fillMaxSize()) {
            val layoutDirection = LocalLayoutDirection.current
            val sizeClass = LocalWindowSizeClass.current
            val readerContentMaxWidth =
              if (
                sizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_EXPANDED_LOWER_BOUND)
              ) {
                960.dp
              } else {
                700.dp
              }

            val topInset = paddingValues.calculateTopPadding()
            val panelBottomInset = readerActionsPanelBottomInset()
            val readerContentPadding =
              remember(topInset, panelBottomInset) {
                PaddingValues(
                  top = topInset,
                  bottom = panelBottomInset + READER_ACTIONS_PANEL_COLLAPSED_HEIGHT,
                )
              }
            val startInset = paddingValues.calculateStartPadding(layoutDirection)
            val endInset = paddingValues.calculateEndPadding(layoutDirection)

            val markdownComponents =
              remember(isDarkTheme) {
                markdownComponents(
                  text = { cm ->
                    SafeMarkdownText(
                      content = cm.node.safeUnescapedTextInNode(cm.content),
                      node = cm.node,
                      style = cm.typography.text,
                    )
                  },
                  heading1 = { cm ->
                    SafeMarkdownHeader(
                      content = cm.content,
                      node = cm.node,
                      style = cm.typography.h1,
                    )
                  },
                  heading2 = { cm ->
                    SafeMarkdownHeader(
                      content = cm.content,
                      node = cm.node,
                      style = cm.typography.h2,
                    )
                  },
                  heading3 = { cm ->
                    SafeMarkdownHeader(
                      content = cm.content,
                      node = cm.node,
                      style = cm.typography.h3,
                    )
                  },
                  heading4 = { cm ->
                    SafeMarkdownHeader(
                      content = cm.content,
                      node = cm.node,
                      style = cm.typography.h4,
                    )
                  },
                  heading5 = { cm ->
                    SafeMarkdownHeader(
                      content = cm.content,
                      node = cm.node,
                      style = cm.typography.h5,
                    )
                  },
                  heading6 = { cm ->
                    SafeMarkdownHeader(
                      content = cm.content,
                      node = cm.node,
                      style = cm.typography.h6,
                    )
                  },
                  setextHeading1 = { cm ->
                    SafeMarkdownHeader(
                      content = cm.content,
                      node = cm.node,
                      style = cm.typography.h1,
                      contentChildType = MarkdownTokenTypes.SETEXT_CONTENT,
                    )
                  },
                  setextHeading2 = { cm ->
                    SafeMarkdownHeader(
                      content = cm.content,
                      node = cm.node,
                      style = cm.typography.h2,
                      contentChildType = MarkdownTokenTypes.SETEXT_CONTENT,
                    )
                  },
                  paragraph = { cm ->
                    SafeMarkdownParagraph(
                      content = cm.content,
                      node = cm.node,
                      style = cm.typography.paragraph,
                    )
                  },
                  checkbox = { cm ->
                    SafeMarkdownCheckBox(
                      content = cm.content,
                      node = cm.node,
                      style = cm.typography.text,
                    )
                  },
                  table = { cm -> ReaderMarkdownTable(cm) },
                  codeBlock = { cm ->
                    SafeMarkdownHighlightedCodeBlock(
                      content = cm.content,
                      node = cm.node,
                      isDarkTheme = isDarkTheme,
                      showHeader = true,
                    )
                  },
                  codeFence = { cm ->
                    SafeMarkdownHighlightedCodeFence(
                      content = cm.content,
                      node = cm.node,
                      isDarkTheme = isDarkTheme,
                      showHeader = true,
                    )
                  },
                )
              }

            Box(modifier = Modifier.fillMaxSize()) {
              if (effectivePageCount > 0) {
                if (!useRootAmbientLayer) {
                  val backdropHeight =
                    topInset +
                      if (
                        sizeClass.isWidthAtLeastBreakpoint(
                          WindowSizeClass.WIDTH_DP_EXPANDED_LOWER_BOUND
                        )
                      ) {
                        360.dp
                      } else {
                        320.dp
                      }

                  ReaderAmbientBackdrop(
                    posts = posts,
                    pagerState = pagerState,
                    isDarkTheme = isDarkTheme,
                    enrichedPodcastArtworkUrls = enrichedPodcastArtworkUrls,
                    scrollVisibilityProviders = pageBackdropVisibilityProviders,
                    modifier =
                      Modifier.fillMaxWidth().height(backdropHeight).align(Alignment.TopCenter),
                    initialPost = initialPost,
                    initialPostPage = targetInitialPage,
                    scrimColor = if (isFloatingPane) readerContainerColor else null,
                  )
                }

                Box(
                  modifier =
                    Modifier.fillMaxSize()
                      .padding(start = startInset, end = endInset)
                      .nestedScroll(barVisibility.nestedScrollConnection)
                      .nestedScroll(pagerResistance)
                ) {
                  CompositionLocalProvider(LocalViewConfiguration provides pagerViewConfiguration) {
                    HorizontalPager(
                      modifier =
                        Modifier.widthIn(max = readerContentMaxWidth)
                          .fillMaxSize()
                          .align(Alignment.Center),
                      state = pagerState,
                      overscrollEffect = null,
                      flingBehavior =
                        DampedFlingBehavior(
                          base =
                            PagerDefaults.flingBehavior(
                              state = pagerState,
                              snapPositionalThreshold = READER_PAGER_SNAP_THRESHOLD,
                            ),
                          velocityFactor = READER_PAGER_FLING_VELOCITY_FACTOR,
                        ),
                      beyondViewportPageCount = if (hasInitialTransitionSettled) 1 else 0,
                      key = { page ->
                        resolveReaderPagePost(
                            page = page,
                            pagedItemCount = posts.itemCount,
                            getPagedPost = { index ->
                              runCatching { posts.peek(index) }.getOrNull()
                            },
                            initialPost = initialPost,
                            targetInitialPage = targetInitialPage,
                          )
                          ?.let { it.id + it.sourceId } ?: page
                      },
                    ) { page ->
                      CompositionLocalProvider(
                        LocalViewConfiguration provides baseViewConfiguration,
                        LocalReaderScrollReporter provides barVisibility::onContentScroll,
                      ) {
                        val readerPost =
                          if (page in 0 until posts.itemCount) {
                            posts[page] ?: initialPost?.takeIf { page == targetInitialPage }
                          } else {
                            initialPost?.takeIf { page == targetInitialPage }
                          }

                        if (readerPost != null) {
                          val pageViewModel = pageViewModelFactory.invoke(readerPost)
                          val showFullArticle by
                            pageViewModel.showFullArticle.collectAsStateWithLifecycle()

                          DisposableEffect(readerPost.id) {
                            onDispose {
                              podcastHeroVisibility.remove(readerPost.id)
                              pageBackdropVisibilityProviders.remove(readerPost.id)
                              enrichedPodcastArtworkUrls.remove(readerPost.id)
                            }
                          }

                          ReaderPage(
                            modifier = Modifier.fillMaxSize(),
                            contentPaddingValues = readerContentPadding,
                            pageViewModel = pageViewModel,
                            readerPost = readerPost,
                            showFullArticle = showFullArticle,
                            page = page,
                            pagerState = pagerState,
                            markdownComponents = markdownComponents,
                            playbackStateFlow = viewModel.playbackState,
                            isDarkTheme = isDarkTheme,
                            themeVariant = effectiveThemeVariant,
                            fromScreen = state.fromScreen,
                            sharedElementScope =
                              if (page == pagerState.currentPage) readerSharedScope else null,
                            onBookmarkClick = {
                              viewModel.dispatch(
                                ReaderEvent.TogglePostBookmark(
                                  postId = readerPost.id,
                                  currentBookmarkStatus = readerPost.bookmarked,
                                )
                              )
                            },
                            onMarkAsUnread = {
                              viewModel.dispatch(ReaderEvent.OnMarkAsUnread(postId = readerPost.id))
                            },
                            onTogglePostRead = {
                              viewModel.dispatch(
                                ReaderEvent.TogglePostReadStatus(
                                  postId = readerPost.id,
                                  currentReadStatus = readerPost.read,
                                )
                              )
                            },
                            onImageClick = onImageClick,
                            onWatchVideo = { url -> handleWatchVideo(url, false) },
                            onVideoClick = { video -> handleWatchVideo(video.src, video.isDirect) },
                            onOpenWebsite = {
                              coroutineScope.launch { linkHandler.openLink(readerPost.link) }
                            },
                            onPauseAudio = viewModel::pauseAudio,
                            onResumeAudio = viewModel::resumeAudio,
                            onSeekAudio = viewModel::seekAudio,
                            onSeekForward = viewModel::seekForward,
                            onSeekBackward = viewModel::seekBackward,
                            onPlaybackSpeedChange = viewModel::setPlaybackSpeed,
                            onOpenSleepTimer = {
                              viewModel.dispatch(
                                ReaderEvent.ShowPanelContent(
                                  ReaderPanelContent.SleepTimer(
                                    targetPostId = readerPost.id,
                                    openedFromPlayer = false,
                                  )
                                )
                              )
                            },
                            onHeroVisibilityChanged = { visible ->
                              podcastHeroVisibility[readerPost.id] = visible
                            },
                            onBackdropVisibilityProviderChanged = { provider ->
                              if (provider != null) {
                                pageBackdropVisibilityProviders[readerPost.id] = provider
                              } else {
                                pageBackdropVisibilityProviders.remove(readerPost.id)
                              }
                            },
                            onResolvedCoverArtUrlChanged = { url ->
                              if (!url.isNullOrBlank()) {
                                enrichedPodcastArtworkUrls[readerPost.id] = url
                              } else {
                                enrichedPodcastArtworkUrls.remove(readerPost.id)
                              }
                            },
                          )
                        }
                      }
                    }
                  }
                }
              }
            }

            if (state.isPanelExpanded) {
              Box(
                modifier =
                  Modifier.fillMaxSize()
                    .pointerInput(Unit) {
                      detectTapGestures { viewModel.dispatch(ReaderEvent.CollapsePanel) }
                    }
                    .align(Alignment.BottomCenter)
              )
            }

            if (settledPost != null && settledPageViewModel != null) {
              val barHiddenFraction =
                animateFloatAsState(
                  targetValue =
                    if (
                      (barVisibility.isVisible && !find.isActive) ||
                        state.panelContent != ReaderPanelContent.Actions
                    ) {
                      0f
                    } else {
                      1f
                    },
                  label = "readerBarHiddenFraction",
                )
              // The bar can be docked against a side (long press and drag it there). That only
              // applies to articles with the bar collapsed; panels always open at the bottom.
              val savedBarPosition by viewModel.barPosition.collectAsStateWithLifecycle()
              val barPosition =
                if (
                  state.panelContent == ReaderPanelContent.Actions &&
                    settledPageViewModel.contentType is ReaderContentType.Article
                ) {
                  savedBarPosition
                } else {
                  ReaderBarPosition.Bottom
                }
              val barDragOffset = remember { mutableStateOf(Offset.Zero) }
              val barDropTarget = remember { mutableStateOf<ReaderBarPosition?>(null) }
              ReaderBarDropPreview(
                target = barDropTarget.value,
                modifier = Modifier.matchParentSize().padding(start = startInset, end = endInset),
              )
              ReaderSettledActionsPanel(
                modifier =
                  Modifier.align(
                      when (barPosition) {
                        ReaderBarPosition.Bottom -> Alignment.BottomCenter
                        ReaderBarPosition.Left -> Alignment.CenterStart
                        ReaderBarPosition.Right -> Alignment.CenterEnd
                      }
                    )
                    .padding(start = startInset, end = endInset)
                    .graphicsLayer {
                      val hidden = barHiddenFraction.value
                      val drag = barDragOffset.value
                      translationX =
                        drag.x +
                          when (barPosition) {
                            ReaderBarPosition.Bottom -> 0f
                            ReaderBarPosition.Left -> -hidden * (size.width + 48.dp.toPx())
                            ReaderBarPosition.Right -> hidden * (size.width + 48.dp.toPx())
                          }
                      translationY =
                        drag.y +
                          if (barPosition == ReaderBarPosition.Bottom) {
                            hidden * (size.height + 48.dp.toPx())
                          } else {
                            0f
                          }
                    },
                barPosition = barPosition,
                dragModifier =
                  Modifier.readerBarDrag(dragOffset = barDragOffset, dropTarget = barDropTarget) {
                    target ->
                    viewModel.setBarPosition(target)
                  },
                sharedPillTransition =
                  rememberFloatingBottomBarSharedTransition(enabled = isReaderSharedChromeEnabled),
                settledPost = settledPost,
                settledPageViewModel = settledPageViewModel,
                viewModel = viewModel,
                isHeroVisible = podcastHeroVisibility[settledPost.id] ?: true,
                isParentThemeDark = isParentThemeDark,
                isDarkTheme = isDarkTheme,
                panelContent = state.panelContent,
                selectedFont = effectiveReaderFont,
                appFont = effectiveAppFont,
                selectedThemeVariant = effectiveThemeVariant,
                fontScaleFactor = effectiveFontScaleFactor,
                fontLineHeightFactor = effectiveLineHeightScaleFactor,
                isSubscribed = state.isSubscribed,
                overriddenDarkColorScheme = overriddenDarkColorScheme,
              )
            }
          }
        }
      }
    }
  }
}

/** While the bar is being dragged, a faint outline shows where it will land when released. */
@Composable
private fun ReaderBarDropPreview(target: ReaderBarPosition?, modifier: Modifier = Modifier) {
  val color = AppTheme.colorScheme.onSurface
  val shape = RoundedCornerShape(32.dp)
  Crossfade(targetState = target, modifier = modifier, label = "readerBarDropPreview") { dropTarget
    ->
    Box(modifier = Modifier.fillMaxSize()) {
      if (dropTarget != null) {
        val placement =
          when (dropTarget) {
            ReaderBarPosition.Bottom ->
              Modifier.align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 16.dp)
                .size(width = 300.dp, height = 64.dp)
            ReaderBarPosition.Left ->
              Modifier.align(Alignment.CenterStart)
                .padding(start = 12.dp)
                .size(width = 64.dp, height = 340.dp)
            ReaderBarPosition.Right ->
              Modifier.align(Alignment.CenterEnd)
                .padding(end = 12.dp)
                .size(width = 64.dp, height = 340.dp)
          }
        Box(
          modifier =
            placement
              .background(color.copy(alpha = 0.10f), shape)
              .border(1.5.dp, color.copy(alpha = 0.35f), shape)
        )
      }
    }
  }
}

@Composable
private fun ReaderTopBarTitle(pagerState: PagerState, totalPageCount: Int) {
  if (totalPageCount <= 1) return

  val pageIndicatorState =
    remember(pagerState, totalPageCount) {
      object : PageIndicatorState {
        override val pageOffset: Float
          get() = pagerState.currentPageOffsetFraction

        override val selectedPage: Int
          get() = pagerState.currentPage

        override val pageCount: Int
          get() = totalPageCount
      }
    }
  val colorScheme = AppTheme.colorScheme
  val textColorProducer = remember(colorScheme) { ColorProducer { colorScheme.onSurfaceVariant } }

  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    ReaderPageCountLabel(
      pagerState = pagerState,
      totalPageCount = totalPageCount,
      colorProducer = textColorProducer,
    )

    HorizontalPageIndicators(pageIndicatorState = pageIndicatorState)
  }
}

@Composable
private fun ReaderPageCountLabel(
  pagerState: PagerState,
  totalPageCount: Int,
  colorProducer: ColorProducer,
) {
  BasicText(
    text = stringResource(Res.string.readerPageCount, pagerState.currentPage + 1, totalPageCount),
    style = MaterialTheme.typography.labelSmall,
    color = colorProducer,
  )
}

@Composable
private fun rememberWatchVideoHandler(viewModel: ReaderViewModel): (String, Boolean) -> Unit {
  val linkHandler = LocalLinkHandler.current
  val videoPlayer = LocalVideoPlayer.current
  val coroutineScope = rememberCoroutineScope()
  return remember(videoPlayer, linkHandler, viewModel, coroutineScope) {
    { url, isDirect ->
      if (isDirect || UrlUtils.isDirectVideoUrl(url)) {
        viewModel.pauseAudio()
        videoPlayer.play(url)
      } else {
        coroutineScope.launch { linkHandler.openLink(url) }
      }
    }
  }
}

@Composable
private fun ReaderSettledActionsPanel(
  settledPost: ResolvedPost,
  settledPageViewModel: ReaderPageViewModel,
  viewModel: ReaderViewModel,
  isHeroVisible: Boolean,
  isParentThemeDark: Boolean,
  isDarkTheme: Boolean,
  panelContent: ReaderPanelContent,
  selectedFont: AppFont?,
  appFont: AppFont,
  selectedThemeVariant: ThemeVariant,
  fontScaleFactor: Float,
  fontLineHeightFactor: Float,
  isSubscribed: Boolean,
  overriddenDarkColorScheme: AppColorScheme?,
  modifier: Modifier = Modifier,
  sharedPillTransition: FloatingBottomBarSharedTransition = FloatingBottomBarSharedTransition.None,
  barPosition: ReaderBarPosition = ReaderBarPosition.Bottom,
  dragModifier: Modifier = Modifier,
) {
  val showFullArticle by settledPageViewModel.showFullArticle.collectAsStateWithLifecycle()
  val showWebView by settledPageViewModel.showWebView.collectAsStateWithLifecycle()
  val isWebView = showWebView && settledPageViewModel.canShowWebView
  val shareHandler = LocalShareHandler.current
  val resolvedCoverArtUrl by settledPageViewModel.resolvedCoverArtUrl.collectAsStateWithLifecycle()
  val linkHandler = LocalLinkHandler.current
  val coroutineScope = rememberCoroutineScope()
  val handleWatchVideo = rememberWatchVideoHandler(viewModel = viewModel)
  val translation by settledPageViewModel.translation.collectAsStateWithLifecycle()
  val snackbarHostState = LocalSnackbarHostState.current
  val translationAlreadySpanish = stringResource(Res.string.readerTranslationAlreadySpanish)
  val translationUnsupported = stringResource(Res.string.readerTranslationUnsupported)
  val translationFailed = stringResource(Res.string.readerTranslationFailed)
  LaunchedEffect(settledPageViewModel) {
    settledPageViewModel.translationMessages.collect { message ->
      snackbarHostState.showSnackbar(
        when (message) {
          ReaderTranslationMessage.AlreadyInSpanish -> translationAlreadySpanish
          ReaderTranslationMessage.UnsupportedLanguage -> translationUnsupported
          is ReaderTranslationMessage.Failed ->
            if (message.reason.isNullOrBlank()) translationFailed
            else "$translationFailed (${message.reason})"
        }
      )
    }
  }

  val onBookmarkClick = {
    viewModel.dispatch(
      ReaderEvent.TogglePostBookmark(
        postId = settledPost.id,
        currentBookmarkStatus = settledPost.bookmarked,
      )
    )
  }
  val onToggleReadClick = {
    viewModel.dispatch(
      ReaderEvent.TogglePostReadStatus(
        postId = settledPost.id,
        currentReadStatus = settledPost.read,
      )
    )
  }
  val openInBrowserClick = {
    coroutineScope.launch { linkHandler.openLink(ReaderWebPages.currentUrl(settledPost.link)) }
  }
  val openReaderViewSettings = {
    viewModel.dispatch(ReaderEvent.ShowPanelContent(ReaderPanelContent.Customizations))
  }

  if (barPosition != ReaderBarPosition.Bottom) {
    val surfaceColorScheme = AppTheme.colorScheme
    Box(
      modifier =
        modifier
          .padding(horizontal = 12.dp)
          .floatingSurfaceDropShadow(shape = ReaderActionsPanelShape, isDarkTheme = isDarkTheme)
          .clip(ReaderActionsPanelShape)
          .background(surfaceColorScheme.bottomSheet)
          .border(1.dp, surfaceColorScheme.bottomSheetBorder, ReaderActionsPanelShape)
          .pointerInput(Unit) {}
          .then(dragModifier)
    ) {
      ReaderActionsPanelTheme(overriddenColorScheme = overriddenDarkColorScheme) {
        ReaderSideActionPill(
          loadFullArticle = showFullArticle,
          selectedAppColorScheme = overriddenDarkColorScheme,
          openInBrowserClick = { openInBrowserClick() },
          loadFullArticleClick = { settledPageViewModel.toggleFullArticle() },
          openReaderViewSettings = openReaderViewSettings,
          postBookmarked = settledPost.bookmarked,
          postRead = settledPost.read,
          onBookmarkClick = onBookmarkClick,
          onToggleReadClick = onToggleReadClick,
          translation = translation,
          onTranslateClick = settledPageViewModel::toggleTranslation,
          isWebView = isWebView,
          postLink = settledPost.link,
          onShareClick = {
            coroutineScope.launch {
              shareHandler.share(ReaderWebPages.currentUrl(settledPost.link))
            }
          },
        )
      }
    }
    return
  }

  ReaderActionsPanel(
    modifier = modifier,
    dragModifier = dragModifier,
    sharedPillTransition = sharedPillTransition,
    settledPost = settledPost,
    contentType = settledPageViewModel.contentType,
    resolvedCoverArtUrl = resolvedCoverArtUrl,
    isHeroVisible = isHeroVisible,
    isParentThemeDark = isParentThemeDark,
    isDarkTheme = isDarkTheme,
    showFullArticle = showFullArticle,
    canLoadFullArticle = settledPageViewModel.canLoadFullArticle,
    isWebView = isWebView,
    panelContent = panelContent,
    playbackState = viewModel.playbackState,
    selectedFont = selectedFont,
    appFont = appFont,
    selectedThemeVariant = selectedThemeVariant,
    fontScaleFactor = fontScaleFactor,
    fontLineHeightFactor = fontLineHeightFactor,
    isSubscribed = isSubscribed,
    overriddenColorScheme = overriddenDarkColorScheme,
    openInBrowserClick = { openInBrowserClick() },
    loadFullArticleClick = { settledPageViewModel.toggleFullArticle() },
    watchVideoClick = {
      val videoType = settledPageViewModel.contentType as? ReaderContentType.Video
      if (videoType != null) {
        handleWatchVideo(videoType.videoUrl, false)
      }
    },
    openReaderViewSettings = openReaderViewSettings,
    openPlayer = { targetPostId ->
      viewModel.dispatch(ReaderEvent.ShowPanelContent(ReaderPanelContent.Player(targetPostId)))
    },
    openSleepTimer = { targetPostId, openedFromPlayer ->
      viewModel.dispatch(
        ReaderEvent.ShowPanelContent(
          ReaderPanelContent.SleepTimer(
            targetPostId = targetPostId,
            openedFromPlayer = openedFromPlayer,
          )
        )
      )
    },
    collapsePanel = { viewModel.dispatch(ReaderEvent.CollapsePanel) },
    onPlayClick = { settledPageViewModel.playAudio() },
    onPauseClick = viewModel::pauseAudio,
    onResumeClick = viewModel::resumeAudio,
    onStopClick = viewModel::stopAudio,
    onSeek = viewModel::seekAudio,
    onSeekForward = viewModel::seekForward,
    onSeekBackward = viewModel::seekBackward,
    onPlaybackSpeedChange = viewModel::setPlaybackSpeed,
    onSleepTimerOptionSelected = viewModel::setSleepTimer,
    onFontChange = { font -> viewModel.dispatch(ReaderEvent.UpdateReaderFont(font)) },
    onThemeVariantChange = { themeVariant ->
      viewModel.dispatch(ReaderEvent.UpdateThemeVariant(themeVariant))
    },
    onFontScaleFactorChange = { factor ->
      viewModel.dispatch(ReaderEvent.UpdateFontScaleFactor(factor))
    },
    onFontLineHeightFactorChange = { factor ->
      viewModel.dispatch(ReaderEvent.UpdateFontLineHeightFactor(factor))
    },
    onBookmarkClick = onBookmarkClick,
    translation = translation,
    onTranslateClick =
      if (settledPageViewModel.contentType is ReaderContentType.Article) {
        settledPageViewModel::toggleTranslation
      } else {
        null
      },
    onToggleReadClick = onToggleReadClick,
  )
}

@Composable
private fun ReaderActionsPanel(
  settledPost: ResolvedPost,
  contentType: ReaderContentType,
  resolvedCoverArtUrl: String?,
  isHeroVisible: Boolean,
  isParentThemeDark: Boolean,
  isDarkTheme: Boolean,
  showFullArticle: Boolean,
  canLoadFullArticle: Boolean,
  isWebView: Boolean,
  panelContent: ReaderPanelContent,
  playbackState: StateFlow<PlaybackState>,
  selectedFont: AppFont?,
  appFont: AppFont,
  selectedThemeVariant: ThemeVariant,
  fontScaleFactor: Float,
  fontLineHeightFactor: Float,
  isSubscribed: Boolean,
  openInBrowserClick: () -> Unit,
  loadFullArticleClick: () -> Unit,
  watchVideoClick: () -> Unit,
  openReaderViewSettings: () -> Unit,
  openPlayer: (targetPostId: String) -> Unit,
  openSleepTimer: (targetPostId: String, openedFromPlayer: Boolean) -> Unit,
  collapsePanel: () -> Unit,
  onPlayClick: () -> Unit,
  onPauseClick: () -> Unit,
  onResumeClick: () -> Unit,
  onStopClick: () -> Unit,
  onSeek: (Long) -> Unit,
  onSeekForward: () -> Unit,
  onSeekBackward: () -> Unit,
  onPlaybackSpeedChange: (Float) -> Unit,
  onSleepTimerOptionSelected: (SleepTimerOption) -> Unit,
  onFontChange: (AppFont?) -> Unit,
  onThemeVariantChange: (ThemeVariant) -> Unit,
  onFontScaleFactorChange: (Float) -> Unit,
  onFontLineHeightFactorChange: (Float) -> Unit,
  modifier: Modifier = Modifier,
  dragModifier: Modifier = Modifier,
  sharedPillTransition: FloatingBottomBarSharedTransition = FloatingBottomBarSharedTransition.None,
  overriddenColorScheme: AppColorScheme? = null,
  onBookmarkClick: (() -> Unit)? = null,
  onToggleReadClick: (() -> Unit)? = null,
  translation: ReaderTranslation = ReaderTranslation.Original,
  onTranslateClick: (() -> Unit)? = null,
) {
  val colorScheme = AppTheme.colorScheme
  val settledPostId = settledPost.id

  val initialActiveInfo = remember(playbackState) { playbackState.value.toActiveAudioSnapshot() }
  val activeAudio by
    remember(playbackState) {
        playbackState.map { it.toActiveAudioSnapshot() }.distinctUntilChanged()
      }
      .collectAsStateWithLifecycle(initialActiveInfo)

  val initialProgress = remember(playbackState) { playbackState.value.toPlaybackFraction() }
  val activeProgress by
    remember(playbackState) { playbackState.map { it.toPlaybackFraction() }.distinctUntilChanged() }
      .collectAsStateWithLifecycle(initialProgress)

  Box(
    modifier = Modifier.fillMaxWidth().wrapContentHeight().then(modifier),
    contentAlignment = Alignment.BottomCenter,
  ) {
    val isPanelExpanded = panelContent != ReaderPanelContent.Actions
    val playingPostId = activeAudio.playingPostId
    val showDockedStrip =
      playingPostId != null &&
        playingPostId != settledPostId &&
        panelContent == ReaderPanelContent.Actions

    Box(
      modifier =
        Modifier.padding(bottom = readerActionsPanelBottomInset())
          .padding(horizontal = 16.dp)
          .widthIn(max = 640.dp)
          .then(sharedPillTransition.modifier)
          .floatingSurfaceDropShadow(
            shape = ReaderActionsPanelShape,
            isDarkTheme = isDarkTheme,
            alphaProvider = sharedPillTransition.shadowAlphaProvider,
          )
          .clip(ReaderActionsPanelShape)
          .pointerInput(Unit) {}
          .then(if (isPanelExpanded) Modifier else dragModifier)
          .then(
            if (isPanelExpanded) {
              Modifier.pointerInput(collapsePanel) {
                var dragTotal = 0f
                val threshold = 24.dp.toPx()
                detectVerticalDragGestures(
                  onDragStart = { dragTotal = 0f },
                  onDragEnd = {
                    if (dragTotal > threshold) {
                      collapsePanel()
                    }
                  },
                ) { _, dragAmount ->
                  dragTotal += dragAmount
                }
              }
            } else {
              Modifier
            }
          )
          .drawWithCache {
            val outline = ReaderActionsPanelShape.createOutline(size, layoutDirection, this)
            val borderStroke = Stroke(width = 1.dp.toPx())
            onDrawWithContent {
              val surfaceAlpha = sharedPillTransition.surfaceAlphaProvider()
              if (surfaceAlpha > 0.001f) {
                drawRect(colorScheme.bottomSheet.copy(alpha = surfaceAlpha))
              }
              drawContent()
              if (surfaceAlpha > 0.001f) {
                drawOutline(
                  outline = outline,
                  color = colorScheme.bottomSheetBorder.copy(alpha = surfaceAlpha),
                  style = borderStroke,
                )
              }
            }
          }
    ) {
      ReaderActionsPanelTheme(overriddenColorScheme = overriddenColorScheme) {
        Column(
          modifier = Modifier.graphicsLayer { alpha = sharedPillTransition.contentAlphaProvider() },
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          AnimatedVisibility(
            visible = showDockedStrip,
            enter =
              fadeIn(tween(durationMillis = 180, delayMillis = 60)) +
                expandIn(
                  animationSpec = PanelSizeTransformSpec,
                  expandFrom = Alignment.BottomCenter,
                  initialSize = { fullSize -> IntSize((fullSize.width * 0.6f).roundToInt(), 0) },
                ),
            exit =
              fadeOut(tween(durationMillis = 100)) +
                shrinkOut(
                  animationSpec = PanelSizeTransformSpec,
                  shrinkTowards = Alignment.BottomCenter,
                  targetSize = { fullSize -> IntSize((fullSize.width * 0.6f).roundToInt(), 0) },
                ),
          ) {
            DockedNowPlayingStrip(
              coverUrl = activeAudio.coverUrl,
              title = activeAudio.title,
              artist = activeAudio.artist,
              isPlaying = activeAudio.isPlaying,
              isBuffering = activeAudio.isBuffering,
              progress = activeProgress,
              onOpenClick = { playingPostId?.let { openPlayer(it) } },
              onPlayPauseClick = {
                if (activeAudio.isPlaying) {
                  onPauseClick()
                } else {
                  onResumeClick()
                }
              },
              onStopClick = onStopClick,
            )
          }

          val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
          AnimatedContent(
            modifier = Modifier.requiredHeightIn(min = READER_ACTIONS_PANEL_COLLAPSED_HEIGHT),
            contentAlignment = Alignment.BottomCenter,
            targetState = panelContent,
            transitionSpec = {
              val isPlayerToSleepTimer =
                (initialState is ReaderPanelContent.Player &&
                  targetState is ReaderPanelContent.SleepTimer) ||
                  (initialState is ReaderPanelContent.SleepTimer &&
                    targetState is ReaderPanelContent.Player)
              if (isPlayerToSleepTimer) {
                horizontalStepTransform(
                  forward = targetState is ReaderPanelContent.SleepTimer,
                  isRtl = isRtl,
                )
              } else {
                fadeIn(tween(durationMillis = 200, delayMillis = 50)) togetherWith
                  fadeOut(FloatingExitEffectSpec) using
                  SizeTransform(clip = true) { _, _ -> PanelSizeTransformSpec }
              }
            },
          ) { targetState ->
            when (targetState) {
              ReaderPanelContent.Customizations -> {
                ReaderCustomizationsContent(
                  selectedFont = selectedFont,
                  appFont = appFont,
                  selectedThemeVariant = selectedThemeVariant,
                  fontScaleFactor = fontScaleFactor,
                  fontLineHeightFactor = fontLineHeightFactor,
                  isSubscribed = isSubscribed,
                  isParentThemeDark = isParentThemeDark,
                  onFontChange = onFontChange,
                  onThemeVariantChange = onThemeVariantChange,
                  onFontScaleFactorChange = onFontScaleFactorChange,
                  onFontLineHeightFactorChange = onFontLineHeightFactorChange,
                )
              }
              is ReaderPanelContent.Player -> {
                ReaderPanelPlayer(
                  playbackState = playbackState,
                  targetPostId = targetState.targetPostId,
                  settledPostId = settledPostId,
                  onPlayClick = onPlayClick,
                  onPauseClick = onPauseClick,
                  onResumeClick = onResumeClick,
                  onSeek = onSeek,
                  onSeekForward = onSeekForward,
                  onSeekBackward = onSeekBackward,
                  onPlaybackSpeedChange = onPlaybackSpeedChange,
                  onOpenSleepTimer = { openSleepTimer(targetState.targetPostId, true) },
                  onCollapsePanel = collapsePanel,
                )
              }
              is ReaderPanelContent.SleepTimer -> {
                ReaderPanelSleepTimer(
                  playbackState = playbackState,
                  targetPostId = targetState.targetPostId,
                  onSleepTimerOptionSelected = { option ->
                    onSleepTimerOptionSelected(option)
                    if (targetState.openedFromPlayer) {
                      openPlayer(targetState.targetPostId)
                    } else {
                      collapsePanel()
                    }
                  },
                  onBack = {
                    if (targetState.openedFromPlayer) {
                      openPlayer(targetState.targetPostId)
                    } else {
                      collapsePanel()
                    }
                  },
                  onCollapsePanel = collapsePanel,
                )
              }
              ReaderPanelContent.Actions -> {
                val isSettledLoaded = activeAudio.playingPostId == settledPostId
                val pillMode =
                  when (contentType) {
                    ReaderContentType.Article ->
                      ReaderPillMode.Article(
                        loadFullArticle = showFullArticle,
                        canLoadFullArticle = canLoadFullArticle,
                        isWebView = isWebView,
                      )
                    is ReaderContentType.Podcast -> {
                      if (contentType.isPlayerAvailable && !isHeroVisible) {
                        val fallbackProgress =
                          if (settledPost.audioDuration > 0L) {
                            (settledPost.audioProgress.toFloat() / settledPost.audioDuration)
                              .coerceIn(0f, 1f)
                          } else {
                            0f
                          }
                        ReaderPillMode.PodcastMiniPlayer(
                          coverUrl = resolvedCoverArtUrl,
                          isPlaying = isSettledLoaded && activeAudio.isPlaying,
                          isBuffering = isSettledLoaded && activeAudio.isBuffering,
                          progress = if (isSettledLoaded) activeProgress else fallbackProgress,
                        )
                      } else {
                        ReaderPillMode.PodcastUtility(
                          showFullArticle = showFullArticle,
                          canLoadFullArticle = canLoadFullArticle,
                        )
                      }
                    }
                    is ReaderContentType.Video -> ReaderPillMode.Video
                  }

                ReaderActionPill(
                  mode = pillMode,
                  postLink = settledPost.link,
                  selectedAppColorScheme = overriddenColorScheme,
                  openInBrowserClick = openInBrowserClick,
                  loadFullArticleClick = loadFullArticleClick,
                  watchVideoClick = watchVideoClick,
                  openReaderViewSettings = openReaderViewSettings,
                  onMiniPlayPauseClick = {
                    if (isSettledLoaded) {
                      if (activeAudio.isPlaying) {
                        onPauseClick()
                      } else {
                        onResumeClick()
                      }
                    } else {
                      onPlayClick()
                    }
                  },
                  onExpandPlayerClick = { openPlayer(settledPostId) },
                  postBookmarked = settledPost.bookmarked,
                  postRead = settledPost.read,
                  onBookmarkClick = onBookmarkClick,
                  onToggleReadClick = onToggleReadClick,
                  translation = translation,
                  onTranslateClick = onTranslateClick,
                )
              }
            }
          }
        }
      }
    }
  }
}

@Immutable
private data class ActiveAudioSnapshot(
  val playingPostId: String? = null,
  val isPlaying: Boolean = false,
  val isBuffering: Boolean = false,
  val coverUrl: String? = null,
  val title: String? = null,
  val artist: String? = null,
)

private fun PlaybackState.toActiveAudioSnapshot(): ActiveAudioSnapshot =
  ActiveAudioSnapshot(
    playingPostId = playingPostId,
    isPlaying = isPlaying,
    isBuffering = buffering,
    coverUrl = coverUrl,
    title = title,
    artist = artist,
  )

private fun PlaybackState.toPlaybackFraction(): Float =
  if (duration > 0L) {
    (currentPosition.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
  } else {
    0f
  }

@Composable
private fun ReaderActionsPanelTheme(
  overriddenColorScheme: AppColorScheme?,
  content: @Composable () -> Unit,
) {
  val useAmoled = LocalAmoledSetting.current
  val dynamicColorState = LocalDynamicColorState.current
  val sourceColorScheme = overriddenColorScheme ?: dynamicColorState.darkAppColorScheme
  val colorScheme =
    if (!useAmoled) {
      sourceColorScheme
    } else {
      val amoledColorScheme =
        remember(sourceColorScheme) {
          val initialValues = sourceColorScheme.peekValues()
          AppColorScheme(initialValues).apply {
            updateFromWithAnimationState(
              values = initialValues,
              amoled = true,
              isAnimating = sourceColorScheme.isAnimating,
            )
          }
        }

      SideEffect {
        amoledColorScheme.updateFromWithAnimationState(
          values = sourceColorScheme.peekValues(),
          amoled = true,
          isAnimating = sourceColorScheme.isAnimating,
        )
      }

      DisposableEffect(sourceColorScheme, amoledColorScheme) {
        val disposeObserver =
          sourceColorScheme.observeValues { values, isAnimating ->
            amoledColorScheme.updateFromWithAnimationState(
              values = values,
              amoled = true,
              isAnimating = isAnimating,
            )
          }
        onDispose { disposeObserver() }
      }

      amoledColorScheme
    }

  val localTranslucentStyles =
    remember(colorScheme) {
      TranslucentStyles(
        default =
          TranslucentStyle(
            backgroundGetter = { colorScheme.onSurface.copy(alpha = 0.08f) },
            foregroundGetter = { colorScheme.onSurface },
            outlineGetter = { colorScheme.onSurface.copy(alpha = 0.16f) },
          ),
        prominent =
          TranslucentStyle(
            backgroundGetter = { colorScheme.onSurface.copy(alpha = 0.16f) },
            foregroundGetter = { colorScheme.onSurface },
            outlineGetter = { colorScheme.onSurface.copy(alpha = 0.16f) },
          ),
      )
    }

  @Suppress("DEPRECATION")
  val rippleConfiguration =
    remember(colorScheme.settledSecondary) {
      RippleConfiguration(color = colorScheme.settledSecondary, rippleAlpha = DefaultRippleAlpha)
    }

  val softPressIndication =
    remember(colorScheme) { twineSoftPressIndication(color = { colorScheme.secondary }) }

  val panelFontFamily = LocalAppFont.current.toFontFamily()
  val panelTypography = remember(panelFontFamily) { typography(panelFontFamily) }

  CompositionLocalProvider(LocalIsDarkTheme provides true) {
    MaterialTheme(colorScheme = PanelDarkMaterialColorScheme, typography = panelTypography) {
      CompositionLocalProvider(
        LocalAppColorScheme provides colorScheme,
        LocalIndication provides softPressIndication,
        LocalRippleConfiguration provides rippleConfiguration,
        LocalTranslucentStyles provides localTranslucentStyles,
      ) {
        content()
      }
    }
  }
}

private fun PlaybackState.toSelectedSleepTimerOption(targetPostId: String): SleepTimerOption =
  if (playingPostId == targetPostId) selectedSleepTimerOption else SleepTimerOption.None

@Composable
private fun ReaderPanelPlayer(
  playbackState: StateFlow<PlaybackState>,
  targetPostId: String,
  settledPostId: String,
  onPlayClick: () -> Unit,
  onPauseClick: () -> Unit,
  onResumeClick: () -> Unit,
  onSeek: (Long) -> Unit,
  onSeekForward: () -> Unit,
  onSeekBackward: () -> Unit,
  onPlaybackSpeedChange: (Float) -> Unit,
  onOpenSleepTimer: () -> Unit,
  onCollapsePanel: () -> Unit,
) {
  LaunchedEffect(playbackState, targetPostId, settledPostId) {
    if (targetPostId != settledPostId) {
      playbackState
        .map { it.playingPostId }
        .distinctUntilChanged()
        .collect { playingId ->
          if (playingId == null) {
            onCollapsePanel()
          }
        }
    }
  }

  MediaControls(
    playbackStateFlow = playbackState,
    settledPostId = targetPostId,
    onPlayClick = {
      if (playbackState.value.playingPostId == targetPostId) {
        onResumeClick()
      } else if (targetPostId == settledPostId) {
        onPlayClick()
      }
    },
    onPauseClick = onPauseClick,
    onSeek = onSeek,
    onSeekForward = onSeekForward,
    onSeekBackward = onSeekBackward,
    onPlaybackSpeedChange = { currentSpeed ->
      onPlaybackSpeedChange(nextPlaybackSpeed(currentSpeed))
    },
    onSleepTimerClick = onOpenSleepTimer,
  )
}

@Composable
private fun ReaderPanelSleepTimer(
  playbackState: StateFlow<PlaybackState>,
  targetPostId: String,
  onSleepTimerOptionSelected: (SleepTimerOption) -> Unit,
  onBack: () -> Unit,
  onCollapsePanel: () -> Unit,
) {
  LaunchedEffect(playbackState, targetPostId) {
    if (playbackState.value.playingPostId != null) {
      playbackState
        .map { it.playingPostId }
        .distinctUntilChanged()
        .collect { playingId ->
          if (playingId == null) {
            onCollapsePanel()
          }
        }
    }
  }

  val initialSelectedOption =
    remember(playbackState, targetPostId) {
      playbackState.value.toSelectedSleepTimerOption(targetPostId)
    }
  val selectedOption by
    remember(playbackState, targetPostId) {
        playbackState
          .map { state -> state.toSelectedSleepTimerOption(targetPostId) }
          .distinctUntilChanged()
      }
      .collectAsStateWithLifecycle(initialSelectedOption)

  ReaderSleepTimerContent(
    selectedOption = selectedOption,
    onOptionSelected = onSleepTimerOptionSelected,
    onBack = onBack,
  )
}

private val Transition<*>.isTransitioning: Boolean
  get() = isRunning || currentState != targetState

internal fun resolveEffectiveReaderPageCount(
  pagedItemCount: Int,
  initialPostIndex: Int,
  hasInitialPost: Boolean,
): Int =
  when {
    pagedItemCount > 0 -> pagedItemCount
    hasInitialPost -> initialPostIndex.coerceAtLeast(0) + 1
    else -> 0
  }

internal fun resolveReaderPagePost(
  page: Int,
  pagedItemCount: Int,
  getPagedPost: (Int) -> ResolvedPost?,
  initialPost: ResolvedPost?,
  targetInitialPage: Int,
): ResolvedPost? {
  val paged = if (page in 0 until pagedItemCount) getPagedPost(page) else null
  return paged ?: initialPost?.takeIf { page == targetInitialPage }
}

internal fun resolveInitialReaderPage(
  initialPostIndex: Int,
  initialPostId: String,
  itemCount: Int,
  peekPostId: (Int) -> String?,
): Int {
  if (itemCount <= 0) return 0
  val clampedIndex = initialPostIndex.coerceIn(0, itemCount - 1)
  if (initialPostId.isBlank()) return clampedIndex

  if (peekPostId(clampedIndex) == initialPostId) {
    return clampedIndex
  }

  for (index in 0 until itemCount) {
    if (peekPostId(index) == initialPostId) {
      return index
    }
  }

  return clampedIndex
}

private const val ANCHOR_SEARCH_RADIUS = 25

private fun LazyPagingItems<ResolvedPost>.indexOfPostNear(
  postId: String,
  page: Int,
  itemCount: Int,
): Int? {
  for (offset in 0..ANCHOR_SEARCH_RADIUS) {
    for (index in intArrayOf(page - offset, page + offset)) {
      if (index < 0 || index >= itemCount) continue
      if (runCatching { peek(index) }.getOrNull()?.id == postId) return index
    }
  }
  return null
}

private fun LazyPagingItems<ResolvedPost>.indexOfPost(postId: String, itemCount: Int): Int? {
  for (index in 0 until itemCount) {
    if (runCatching { peek(index) }.getOrNull()?.id == postId) return index
  }
  return null
}

private val READER_ACTIONS_PANEL_COLLAPSED_HEIGHT = 64.dp

@Composable
private fun readerActionsPanelBottomInset(): Dp =
  if (LocalIsFloatingPane.current) {
    LocalFloatingPaneBottomBarPadding.current
  } else {
    WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding().coerceAtLeast(16.dp)
  }

private const val READER_PAGER_SNAP_THRESHOLD = 0.4f
private const val READER_PAGER_HAPTIC_THRESHOLD = 0.2f
private const val READER_PAGER_FLING_VELOCITY_FACTOR = 0.35f

/**
 * Requires a longer horizontal drag before the reader pager takes over a gesture, so vertical
 * scrolling with a slight sideways motion doesn't switch articles.
 */
private class ReaderPagerViewConfiguration(private val base: ViewConfiguration) :
  ViewConfiguration by base {
  override val touchSlop: Float
    get() = base.touchSlop * 4f
}
