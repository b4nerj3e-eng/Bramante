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
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import dev.sasikanth.rss.reader.app.LocalSnackbarHostState
import dev.sasikanth.rss.reader.components.ActionTooltip
import dev.sasikanth.rss.reader.components.image.AsyncImage
import dev.sasikanth.rss.reader.reader.page.ReaderTranslation
import dev.sasikanth.rss.reader.reader.page.ui.ReaderWebPages
import dev.sasikanth.rss.reader.resources.icons.ArticleShortcut
import dev.sasikanth.rss.reader.resources.icons.Bookmark
import dev.sasikanth.rss.reader.resources.icons.Bookmarked
import dev.sasikanth.rss.reader.resources.icons.CheckCircle
import dev.sasikanth.rss.reader.resources.icons.Close
import dev.sasikanth.rss.reader.resources.icons.OpenBrowser
import dev.sasikanth.rss.reader.resources.icons.Pause
import dev.sasikanth.rss.reader.resources.icons.Play
import dev.sasikanth.rss.reader.resources.icons.RSS
import dev.sasikanth.rss.reader.resources.icons.RadioUnselected
import dev.sasikanth.rss.reader.resources.icons.Settings
import dev.sasikanth.rss.reader.resources.icons.Share
import dev.sasikanth.rss.reader.resources.icons.TwineIcons
import dev.sasikanth.rss.reader.share.LocalShareHandler
import dev.sasikanth.rss.reader.share.ShareResult
import dev.sasikanth.rss.reader.ui.AppColorScheme
import dev.sasikanth.rss.reader.ui.AppTheme
import dev.sasikanth.rss.reader.ui.FloatingEnterEffectSpec
import dev.sasikanth.rss.reader.ui.FloatingExitEffectSpec
import dev.sasikanth.rss.reader.ui.floatingQuickSpring
import dev.sasikanth.rss.reader.ui.floatingSpatialSpring
import dev.sasikanth.rss.reader.utils.Constants
import dev.sasikanth.rss.reader.utils.LocalBlockImage
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import twine.shared.generated.resources.Res
import twine.shared.generated.resources.bookmark
import twine.shared.generated.resources.cdLoadFullArticle
import twine.shared.generated.resources.cdWatchVideo
import twine.shared.generated.resources.markAsRead
import twine.shared.generated.resources.markAsUnRead
import twine.shared.generated.resources.nowPlayingStop
import twine.shared.generated.resources.openWebsite
import twine.shared.generated.resources.pause
import twine.shared.generated.resources.play
import twine.shared.generated.resources.readerCollapseEpisodePage
import twine.shared.generated.resources.readerExpandPlayer
import twine.shared.generated.resources.readerLoadEpisodePage
import twine.shared.generated.resources.readerNowPlaying
import twine.shared.generated.resources.readerOpenCurrentEpisode
import twine.shared.generated.resources.readerSettings
import twine.shared.generated.resources.readerShowOriginal
import twine.shared.generated.resources.readerTranslate
import twine.shared.generated.resources.share
import twine.shared.generated.resources.shareLinkCopied
import twine.shared.generated.resources.unBookmark

private val PillShape = RoundedCornerShape(50)
private val BottomBarHeight = 64.dp
private val IconSlotWidth = 44.dp
private val MiniArtworkSize = 36.dp
private val MiniArtworkSlotSize = 42.dp
private val DockedArtworkSize = 28.dp
private val DockedArtworkSlotSize = 34.dp
private val ToggleSpringSpec = floatingQuickSpring(Dp.VisibilityThreshold)
private val PillModeSizeTransform = floatingSpatialSpring(IntSize.VisibilityThreshold)
private val PillSlideSpringSpec = floatingSpatialSpring(IntOffset.VisibilityThreshold)
private val PillContentCrossfadeSpec = FloatingEnterEffectSpec

@Immutable
internal sealed interface ReaderPillMode {
  data class Article(
    val loadFullArticle: Boolean,
    val canLoadFullArticle: Boolean = true,
    val isWebView: Boolean = false,
  ) : ReaderPillMode

  data class PodcastUtility(val showFullArticle: Boolean, val canLoadFullArticle: Boolean = true) :
    ReaderPillMode

  data class PodcastMiniPlayer(
    val coverUrl: String?,
    val isPlaying: Boolean,
    val isBuffering: Boolean,
    val progress: Float,
  ) : ReaderPillMode

  data object Video : ReaderPillMode
}

private enum class PillStartSlot {
  OpenBrowser,
  Share,
  MiniPlayerArtwork,
}

@Composable
internal fun ReaderActionPill(
  mode: ReaderPillMode,
  postLink: String,
  selectedAppColorScheme: AppColorScheme?,
  openInBrowserClick: () -> Unit,
  loadFullArticleClick: () -> Unit,
  watchVideoClick: () -> Unit,
  openReaderViewSettings: () -> Unit,
  onMiniPlayPauseClick: () -> Unit,
  onExpandPlayerClick: () -> Unit,
  modifier: Modifier = Modifier,
  postBookmarked: Boolean = false,
  postRead: Boolean = true,
  onBookmarkClick: (() -> Unit)? = null,
  onToggleReadClick: (() -> Unit)? = null,
  translation: ReaderTranslation = ReaderTranslation.Original,
  onTranslateClick: (() -> Unit)? = null,
) {
  val colorScheme = selectedAppColorScheme ?: AppTheme.colorScheme
  val shareHandler = LocalShareHandler.current
  val snackbarHostState = LocalSnackbarHostState.current
  val coroutineScope = rememberCoroutineScope()
  val linkCopiedLabel = stringResource(Res.string.shareLinkCopied)

  val onShareClick =
    remember(postLink, shareHandler, snackbarHostState, linkCopiedLabel) {
      {
        coroutineScope.launch {
          val link = ReaderWebPages.currentUrl(postLink)
          if (shareHandler.share(link) == ShareResult.CopiedToClipboard) {
            snackbarHostState.showSnackbar(linkCopiedLabel)
          }
        }
        Unit
      }
    }

  val isMiniPlayer = mode is ReaderPillMode.PodcastMiniPlayer
  var lastMiniPlayerMode by remember { mutableStateOf<ReaderPillMode.PodcastMiniPlayer?>(null) }
  if (mode is ReaderPillMode.PodcastMiniPlayer) {
    lastMiniPlayerMode = mode
  }

  val startSlot =
    when (mode) {
      is ReaderPillMode.Article,
      is ReaderPillMode.PodcastUtility -> PillStartSlot.OpenBrowser
      ReaderPillMode.Video -> PillStartSlot.Share
      is ReaderPillMode.PodcastMiniPlayer -> PillStartSlot.MiniPlayerArtwork
    }

  val isToggleActive =
    when (mode) {
      is ReaderPillMode.Article -> mode.loadFullArticle
      is ReaderPillMode.PodcastUtility -> mode.showFullArticle
      is ReaderPillMode.PodcastMiniPlayer -> mode.isPlaying
      ReaderPillMode.Video -> true
    }

  val transition = updateTransition(isToggleActive)
  val toggleWidthState =
    transition.animateDp(transitionSpec = { ToggleSpringSpec }) { if (it) 80.dp else 64.dp }
  val toggleVerticalPaddingState =
    transition.animateDp(transitionSpec = { ToggleSpringSpec }) { if (it) 8.dp else 12.dp }
  val toggleProgressState = transition.animateFloat { if (it) 1f else 0f }

  val startPadding by
    animateDpAsState(
      targetValue = if (isMiniPlayer) 11.dp else 12.dp,
      animationSpec = ToggleSpringSpec,
    )
  val endPadding by
    animateDpAsState(
      targetValue = if (isMiniPlayer && isToggleActive) 8.dp else 12.dp,
      animationSpec = ToggleSpringSpec,
    )

  Row(
    modifier =
      modifier
        .wrapContentWidth()
        .height(BottomBarHeight)
        .padding(start = startPadding, end = endPadding),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    AnimatedContent(
      targetState = startSlot,
      transitionSpec = {
        fadeIn(PillContentCrossfadeSpec) togetherWith
          fadeOut(PillContentCrossfadeSpec) using
          SizeTransform(clip = false) { _, _ -> PillModeSizeTransform }
      },
      contentAlignment = Alignment.Center,
    ) { targetStartSlot ->
      when (targetStartSlot) {
        PillStartSlot.OpenBrowser -> {
          PillIconButton(
            label = stringResource(Res.string.openWebsite),
            icon = TwineIcons.OpenBrowser,
            onClick = openInBrowserClick,
            contentColor = { colorScheme.onSurfaceVariant },
          )
        }
        PillStartSlot.Share -> {
          PillIconButton(
            label = stringResource(Res.string.share),
            icon = TwineIcons.Share,
            onClick = onShareClick,
            contentColor = { colorScheme.onSurfaceVariant },
          )
        }
        PillStartSlot.MiniPlayerArtwork -> {
          val miniMode = lastMiniPlayerMode
          if (miniMode != null) {
            val expandLabel = stringResource(Res.string.readerExpandPlayer)
            ActionTooltip(label = expandLabel) {
              CircularProgressArtwork(
                coverUrl = miniMode.coverUrl,
                progress = miniMode.progress,
                isBuffering = miniMode.isBuffering,
                slotSize = MiniArtworkSlotSize,
                artworkSize = MiniArtworkSize,
                fallbackIconSize = 16.dp,
                ringColor = colorScheme.primary,
                trackColor = colorScheme.onSurfaceVariant.copy(alpha = 0.25f),
                modifier =
                  Modifier.clip(CircleShape)
                    .semantics {
                      role = Role.Button
                      contentDescription = expandLabel
                    }
                    .clickable(onClick = onExpandPlayerClick),
              )
            }
          }
        }
      }
    }

    val isWebView = mode is ReaderPillMode.Article && mode.isWebView
    val readToggle: @Composable () -> Unit = {
      if (onToggleReadClick != null) {
        PillIconButton(
          label = stringResource(if (postRead) Res.string.markAsUnRead else Res.string.markAsRead),
          icon = if (postRead) TwineIcons.CheckCircle else TwineIcons.RadioUnselected,
          onClick = onToggleReadClick,
          contentColor = { if (postRead) colorScheme.primary else colorScheme.onSurfaceVariant },
        )
      }
    }

    if (isWebView) {
      // The web view has no full article, so its slot shares the page shown instead. It keeps the
      // same size as in the RSS view so the bar doesn't change width when switching views.
      Spacer(Modifier.width(4.dp))
      val shareLabel = stringResource(Res.string.share)
      ActionTooltip(label = shareLabel) {
        BottomBarToggleIconButton(
          label = shareLabel,
          icon = TwineIcons.Share,
          onClick = onShareClick,
          verticalPadding = { toggleVerticalPaddingState.value },
          backgroundColor = { colorScheme.surfaceContainerHighest },
          contentColor = { colorScheme.onSurface },
          minWidth = { toggleWidthState.value },
        )
      }
    } else {
      Spacer(Modifier.width(4.dp))

      val isCenterEnabled =
        when (mode) {
          is ReaderPillMode.Article -> mode.canLoadFullArticle
          is ReaderPillMode.PodcastUtility -> mode.canLoadFullArticle
          is ReaderPillMode.PodcastMiniPlayer,
          ReaderPillMode.Video -> true
        }

      val centerLabel =
        when (mode) {
          is ReaderPillMode.Article -> stringResource(Res.string.cdLoadFullArticle)
          is ReaderPillMode.PodcastUtility ->
            stringResource(
              if (mode.showFullArticle) {
                Res.string.readerCollapseEpisodePage
              } else {
                Res.string.readerLoadEpisodePage
              }
            )
          is ReaderPillMode.PodcastMiniPlayer ->
            stringResource(if (mode.isPlaying) Res.string.pause else Res.string.play)
          ReaderPillMode.Video -> stringResource(Res.string.cdWatchVideo)
        }
      val centerIcon =
        when (mode) {
          is ReaderPillMode.Article,
          is ReaderPillMode.PodcastUtility -> TwineIcons.ArticleShortcut
          is ReaderPillMode.PodcastMiniPlayer ->
            if (mode.isPlaying) TwineIcons.Pause else TwineIcons.Play
          ReaderPillMode.Video -> TwineIcons.Play
        }
      val centerOnClick =
        when (mode) {
          is ReaderPillMode.Article,
          is ReaderPillMode.PodcastUtility -> loadFullArticleClick
          is ReaderPillMode.PodcastMiniPlayer -> onMiniPlayPauseClick
          ReaderPillMode.Video -> watchVideoClick
        }
      val showProgress = mode is ReaderPillMode.PodcastMiniPlayer && mode.isBuffering

      ActionTooltip(label = centerLabel) {
        BottomBarToggleIconButton(
          label = centerLabel,
          icon = centerIcon,
          onClick = centerOnClick,
          enabled = isCenterEnabled,
          verticalPadding = { toggleVerticalPaddingState.value },
          backgroundColor = {
            val base =
              lerpColor(
                colorScheme.surfaceContainerHighest,
                colorScheme.primaryContainer,
                toggleProgressState.value,
              )
            if (isCenterEnabled) base else base.copy(alpha = 0.5f)
          },
          contentColor = {
            val base =
              lerpColor(
                colorScheme.onSurface,
                colorScheme.onPrimaryContainer,
                toggleProgressState.value,
              )
            if (isCenterEnabled) base else base.copy(alpha = 0.38f)
          },
          minWidth = { toggleWidthState.value },
          showProgress = showProgress,
        )
      }
    }

    AnimatedVisibility(
      visible = !isMiniPlayer,
      enter =
        fadeIn(PillContentCrossfadeSpec) +
          slideInHorizontally(animationSpec = PillSlideSpringSpec) { it / 2 } +
          expandHorizontally(animationSpec = PillModeSizeTransform, expandFrom = Alignment.Start),
      exit =
        fadeOut(FloatingExitEffectSpec) +
          slideOutHorizontally(animationSpec = PillSlideSpringSpec) { it / 2 } +
          shrinkHorizontally(animationSpec = PillModeSizeTransform, shrinkTowards = Alignment.Start),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Spacer(Modifier.width(4.dp))
        readToggle()
        if (onTranslateClick != null && isWebView) {
          // In the web view the page itself is translated in place.
          val webTranslated = ReaderWebPages.translatedPages[postLink] == true
          PillIconButton(
            label =
              stringResource(
                if (webTranslated) Res.string.readerShowOriginal else Res.string.readerTranslate
              ),
            icon = TranslateIcon,
            onClick = { ReaderWebPages.translatedPages[postLink] = !webTranslated },
            contentColor = {
              if (webTranslated) colorScheme.primary else colorScheme.onSurfaceVariant
            },
          )
        }
        if (onTranslateClick != null && !isWebView) {
          PillIconButton(
            label =
              stringResource(
                if (translation is ReaderTranslation.Translated) {
                  Res.string.readerShowOriginal
                } else {
                  Res.string.readerTranslate
                }
              ),
            icon = TranslateIcon,
            onClick = onTranslateClick,
            contentColor = {
              when (translation) {
                is ReaderTranslation.Translated -> colorScheme.primary
                ReaderTranslation.Translating -> colorScheme.primary.copy(alpha = 0.5f)
                ReaderTranslation.Original -> colorScheme.onSurfaceVariant
              }
            },
          )
        }
        if (onBookmarkClick != null) {
          PillIconButton(
            label =
              stringResource(if (postBookmarked) Res.string.unBookmark else Res.string.bookmark),
            icon = if (postBookmarked) TwineIcons.Bookmarked else TwineIcons.Bookmark,
            onClick = onBookmarkClick,
            contentColor = {
              if (postBookmarked) colorScheme.primary else colorScheme.onSurfaceVariant
            },
          )
        }
        Spacer(Modifier.width(4.dp))
        PillIconButton(
          label = stringResource(Res.string.readerSettings),
          icon = TwineIcons.Settings,
          onClick = openReaderViewSettings,
          contentColor = { colorScheme.onSurfaceVariant },
        )
      }
    }
  }
}

/** Width of the bar when it is docked against the left or right edge. */
internal val ReaderSideBarWidth = BottomBarHeight

/**
 * The article actions laid out in a column, for when the bar is docked against a side of the
 * screen: open website, full article, translate, bookmark, read status and settings.
 */
@Composable
internal fun ReaderSideActionPill(
  loadFullArticle: Boolean,
  selectedAppColorScheme: AppColorScheme?,
  openInBrowserClick: () -> Unit,
  loadFullArticleClick: () -> Unit,
  openReaderViewSettings: () -> Unit,
  modifier: Modifier = Modifier,
  postBookmarked: Boolean = false,
  postRead: Boolean = true,
  onBookmarkClick: (() -> Unit)? = null,
  onToggleReadClick: (() -> Unit)? = null,
  translation: ReaderTranslation = ReaderTranslation.Original,
  onTranslateClick: (() -> Unit)? = null,
  isWebView: Boolean = false,
  onShareClick: (() -> Unit)? = null,
  postLink: String? = null,
) {
  val colorScheme = selectedAppColorScheme ?: AppTheme.colorScheme
  Column(
    modifier = modifier.width(ReaderSideBarWidth).padding(vertical = 10.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    SideIconButton(
      label = stringResource(Res.string.openWebsite),
      icon = TwineIcons.OpenBrowser,
      onClick = openInBrowserClick,
      contentColor = { colorScheme.onSurfaceVariant },
    )
    if (isWebView) {
      if (onShareClick != null) {
        SideIconButton(
          label = stringResource(Res.string.share),
          icon = TwineIcons.Share,
          onClick = onShareClick,
          contentColor = { colorScheme.onSurface },
          backgroundColor = colorScheme.surfaceContainerHighest,
        )
      }
    } else {
      SideIconButton(
        label = stringResource(Res.string.cdLoadFullArticle),
        icon = TwineIcons.ArticleShortcut,
        onClick = loadFullArticleClick,
        contentColor = {
          if (loadFullArticle) colorScheme.onPrimaryContainer else colorScheme.onSurface
        },
        backgroundColor =
          if (loadFullArticle) colorScheme.primaryContainer else colorScheme.surfaceContainerHighest,
      )
    }
    if (onToggleReadClick != null) {
      SideIconButton(
        label = stringResource(if (postRead) Res.string.markAsUnRead else Res.string.markAsRead),
        icon = if (postRead) TwineIcons.CheckCircle else TwineIcons.RadioUnselected,
        onClick = onToggleReadClick,
        contentColor = { if (postRead) colorScheme.primary else colorScheme.onSurfaceVariant },
      )
    }
    if (onTranslateClick != null && isWebView && postLink != null) {
      val webTranslated = ReaderWebPages.translatedPages[postLink] == true
      SideIconButton(
        label =
          stringResource(
            if (webTranslated) Res.string.readerShowOriginal else Res.string.readerTranslate
          ),
        icon = TranslateIcon,
        onClick = { ReaderWebPages.translatedPages[postLink] = !webTranslated },
        contentColor = { if (webTranslated) colorScheme.primary else colorScheme.onSurfaceVariant },
      )
    }
    if (onTranslateClick != null && !isWebView) {
      SideIconButton(
        label =
          stringResource(
            if (translation is ReaderTranslation.Translated) {
              Res.string.readerShowOriginal
            } else {
              Res.string.readerTranslate
            }
          ),
        icon = TranslateIcon,
        onClick = onTranslateClick,
        contentColor = {
          when (translation) {
            is ReaderTranslation.Translated -> colorScheme.primary
            ReaderTranslation.Translating -> colorScheme.primary.copy(alpha = 0.5f)
            ReaderTranslation.Original -> colorScheme.onSurfaceVariant
          }
        },
      )
    }
    if (onBookmarkClick != null) {
      SideIconButton(
        label = stringResource(if (postBookmarked) Res.string.unBookmark else Res.string.bookmark),
        icon = if (postBookmarked) TwineIcons.Bookmarked else TwineIcons.Bookmark,
        onClick = onBookmarkClick,
        contentColor = { if (postBookmarked) colorScheme.primary else colorScheme.onSurfaceVariant },
      )
    }
    SideIconButton(
      label = stringResource(Res.string.readerSettings),
      icon = TwineIcons.Settings,
      onClick = openReaderViewSettings,
      contentColor = { colorScheme.onSurfaceVariant },
    )
  }
}

@Composable
private fun SideIconButton(
  label: String,
  icon: ImageVector,
  onClick: () -> Unit,
  contentColor: () -> Color,
  backgroundColor: Color = Color.Transparent,
) {
  ActionTooltip(label = label) {
    BottomBarIconButton(
      modifier =
        Modifier.padding(vertical = 4.dp)
          .then(
            if (backgroundColor != Color.Transparent) {
              Modifier.background(backgroundColor, PillShape)
            } else {
              Modifier
            }
          ),
      label = label,
      icon = icon,
      onClick = onClick,
      contentColor = contentColor,
      minWidth = { IconSlotWidth },
    )
  }
}

@Composable
private fun PillIconButton(
  label: String,
  icon: ImageVector,
  onClick: () -> Unit,
  contentColor: () -> Color,
) {
  ActionTooltip(label = label) {
    BottomBarIconButton(
      modifier = Modifier.padding(vertical = 12.dp),
      label = label,
      icon = icon,
      onClick = onClick,
      contentColor = contentColor,
      minWidth = { IconSlotWidth },
    )
  }
}

@Composable
internal fun DockedNowPlayingStrip(
  coverUrl: String?,
  title: String?,
  artist: String?,
  isPlaying: Boolean,
  isBuffering: Boolean,
  progress: Float,
  onOpenClick: () -> Unit,
  onPlayPauseClick: () -> Unit,
  onStopClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colorScheme = AppTheme.colorScheme
  val openLabel = stringResource(Res.string.readerOpenCurrentEpisode)
  val playPauseLabel = stringResource(if (isPlaying) Res.string.pause else Res.string.play)
  val stopLabel = stringResource(Res.string.nowPlayingStop)

  val nowPlayingFallback = stringResource(Res.string.readerNowPlaying)

  val displayLabel =
    remember(title, artist, nowPlayingFallback) {
      when {
        !title.isNullOrBlank() && !artist.isNullOrBlank() ->
          "$title ${Constants.BULLET_POINT} $artist"
        !title.isNullOrBlank() -> title
        !artist.isNullOrBlank() -> artist
        else -> nowPlayingFallback
      }
    }

  Column(modifier = modifier.widthIn(max = 332.dp).fillMaxWidth()) {
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .semantics {
            role = Role.Button
            contentDescription = openLabel
          }
          .clickable(onClick = onOpenClick)
          .padding(start = 18.dp, end = 12.dp, top = 12.dp, bottom = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      CircularProgressArtwork(
        coverUrl = coverUrl,
        progress = progress,
        isBuffering = isBuffering,
        slotSize = DockedArtworkSlotSize,
        artworkSize = DockedArtworkSize,
        fallbackIconSize = 14.dp,
        ringColor = colorScheme.primary,
        trackColor = colorScheme.onSurfaceVariant.copy(alpha = 0.25f),
      )

      Text(
        modifier =
          Modifier.weight(1f)
            .then(
              if (isPlaying) {
                Modifier.basicMarquee(iterations = Int.MAX_VALUE)
              } else {
                Modifier
              }
            ),
        text = displayLabel,
        style = MaterialTheme.typography.labelMedium,
        color = colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )

      ActionTooltip(label = playPauseLabel) {
        Box(
          modifier =
            Modifier.size(36.dp)
              .clip(CircleShape)
              .semantics {
                role = Role.Button
                contentDescription = playPauseLabel
              }
              .clickable(onClick = onPlayPauseClick),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            modifier = Modifier.size(18.dp),
            imageVector = if (isPlaying) TwineIcons.Pause else TwineIcons.Play,
            contentDescription = null,
            tint = colorScheme.onSurface,
          )
        }
      }

      ActionTooltip(label = stopLabel) {
        Box(
          modifier =
            Modifier.size(36.dp)
              .clip(CircleShape)
              .semantics {
                role = Role.Button
                contentDescription = stopLabel
              }
              .clickable(onClick = onStopClick),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            modifier = Modifier.size(18.dp),
            imageVector = TwineIcons.Close,
            contentDescription = null,
            tint = colorScheme.onSurfaceVariant,
          )
        }
      }
    }

    Box(
      modifier =
        Modifier.fillMaxWidth()
          .padding(horizontal = 20.dp)
          .height(1.dp)
          .background(colorScheme.bottomSheetBorder)
    )
  }
}

@Composable
private fun CircularProgressArtwork(
  coverUrl: String?,
  progress: Float,
  isBuffering: Boolean,
  slotSize: Dp,
  artworkSize: Dp,
  fallbackIconSize: Dp,
  ringColor: Color,
  trackColor: Color,
  modifier: Modifier = Modifier,
) {
  val colorScheme = AppTheme.colorScheme
  val shouldBlockImage = LocalBlockImage.current

  Box(
    modifier =
      modifier.size(slotSize).drawWithCache {
        val strokeWidth = 2.dp.toPx()
        val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round)
        val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)
        val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)

        onDrawBehind {
          drawArc(
            color = trackColor,
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = stroke,
          )

          val sweep = progress.coerceIn(0f, 1f) * 360f
          if (sweep > 0f) {
            drawArc(
              color = ringColor,
              startAngle = -90f,
              sweepAngle = sweep,
              useCenter = false,
              topLeft = topLeft,
              size = arcSize,
              style = stroke,
            )
          }
        }
      },
    contentAlignment = Alignment.Center,
  ) {
    Box(
      modifier = Modifier.requiredSize(artworkSize).clip(CircleShape),
      contentAlignment = Alignment.Center,
    ) {
      if (!coverUrl.isNullOrBlank() && !shouldBlockImage) {
        AsyncImage(
          url = coverUrl,
          contentDescription = null,
          contentScale = ContentScale.Crop,
          modifier = Modifier.requiredSize(artworkSize),
        )
      } else {
        Box(
          modifier =
            Modifier.requiredSize(artworkSize).background(colorScheme.surfaceContainerHigh),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            modifier = Modifier.requiredSize(fallbackIconSize),
            imageVector = TwineIcons.RSS,
            contentDescription = null,
            tint = colorScheme.onSurfaceVariant,
          )
        }
      }

      if (isBuffering) {
        Box(
          modifier = Modifier.requiredSize(artworkSize).background(Color.Black.copy(alpha = 0.45f))
        )
        CircularProgressIndicator(
          modifier = Modifier.requiredSize(16.dp),
          color = Color.White,
          strokeWidth = 2.dp,
        )
      }
    }
  }
}

@Composable
private fun BottomBarIconButton(
  label: String,
  icon: ImageVector,
  onClick: () -> Unit,
  contentColor: () -> Color,
  minWidth: () -> Dp,
  modifier: Modifier = Modifier,
) {
  val painter = rememberVectorPainter(icon)
  Box(
    modifier =
      Modifier.then(modifier)
        .layout { measurable, constraints ->
          val minWidthPx = minWidth().roundToPx().coerceAtLeast(constraints.minWidth)
          val placeable =
            measurable.measure(
              constraints.copy(
                minWidth = minWidthPx,
                maxWidth = maxOf(constraints.maxWidth, minWidthPx),
              )
            )
          layout(placeable.width, placeable.height) { placeable.placeRelative(0, 0) }
        }
        .clip(PillShape)
        .semantics {
          role = Role.Button
          contentDescription = label
        }
        .clickable { onClick() },
    contentAlignment = Alignment.Center,
  ) {
    Spacer(
      modifier =
        Modifier.padding(vertical = 10.dp).requiredSize(20.dp).drawBehind {
          with(painter) { draw(size = size, colorFilter = ColorFilter.tint(contentColor())) }
        }
    )
  }
}

@Composable
private fun BottomBarToggleIconButton(
  label: String,
  icon: ImageVector,
  onClick: () -> Unit,
  verticalPadding: () -> Dp,
  backgroundColor: () -> Color,
  contentColor: () -> Color,
  minWidth: () -> Dp,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  showProgress: Boolean = false,
) {
  Box(
    modifier =
      modifier
        .fillMaxHeight()
        .layout { measurable, constraints ->
          val vPadPx = verticalPadding().roundToPx()
          val minHeightPx = 40.dp.roundToPx()
          val targetHeight = (constraints.maxHeight - vPadPx * 2).coerceAtLeast(minHeightPx)
          val minWidthPx = minWidth().roundToPx()
          val placeable =
            measurable.measure(
              constraints.copy(
                minWidth = minWidthPx,
                maxWidth = maxOf(constraints.maxWidth, minWidthPx),
                minHeight = targetHeight,
                maxHeight = targetHeight,
              )
            )
          val layoutHeight = maxOf(constraints.maxHeight, placeable.height + vPadPx * 2)
          layout(placeable.width, layoutHeight) {
            placeable.placeRelative(0, (layoutHeight - placeable.height) / 2)
          }
        }
        .clip(PillShape)
        .drawBehind { drawRect(backgroundColor()) }
        .semantics {
          role = Role.Button
          contentDescription = label
        }
        .clickable(enabled = enabled) { onClick() },
    contentAlignment = Alignment.Center,
  ) {
    Crossfade(
      targetState = if (showProgress) null else icon,
      animationSpec = PillContentCrossfadeSpec,
    ) { targetIcon ->
      if (targetIcon == null) {
        ToggleProgressIndicator(color = contentColor)
      } else {
        val painter = rememberVectorPainter(targetIcon)
        Spacer(
          modifier =
            Modifier.requiredSize(20.dp).drawBehind {
              with(painter) { draw(size = size, colorFilter = ColorFilter.tint(contentColor())) }
            }
        )
      }
    }
  }
}

@Composable
private fun ToggleProgressIndicator(color: () -> Color) {
  CircularProgressIndicator(
    modifier = Modifier.requiredSize(20.dp),
    color = color(),
    strokeWidth = 2.dp,
  )
}

private fun lerpColor(start: Color, stop: Color, fraction: Float): Color =
  when {
    fraction <= 0f -> start
    fraction >= 1f -> stop
    else -> lerp(start, stop, fraction)
  }

private val TranslateIcon: ImageVector by lazy {
  ImageVector.Builder(
      name = "Translate",
      defaultWidth = 24.dp,
      defaultHeight = 24.dp,
      viewportWidth = 24f,
      viewportHeight = 24f,
    )
    .addPath(
      pathData =
        addPathNodes(
          "M12.87,15.07l-2.54,-2.51 0.03,-0.03c1.74,-1.94 2.98,-4.17 3.71,-6.53L17,6L17,4h-7L10,2L8,2v2L1,4v1.99h11.17C11.5,7.92 10.44,9.75 9,11.35 8.07,10.32 7.3,9.19 6.69,8h-2c0.73,1.63 1.73,3.17 2.98,4.56l-5.09,5.02L4,19l5,-5 3.11,3.11 0.76,-2.04zM18.5,10h-2L12,22h2l1.12,-3h4.75L21,22h2l-4.5,-12zM15.88,17l1.62,-4.33L19.12,17h-3.24z"
        ),
      fill = SolidColor(Color.Black),
    )
    .build()
}
