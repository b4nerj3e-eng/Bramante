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

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import coil3.compose.LocalPlatformContext
import dev.sasikanth.rss.reader.app.LocalSnackbarHostState
import dev.sasikanth.rss.reader.components.ModalSheet
import dev.sasikanth.rss.reader.core.network.utils.UrlUtils
import dev.sasikanth.rss.reader.platform.ImageDownloadResult
import dev.sasikanth.rss.reader.platform.LocalImageDownloader
import dev.sasikanth.rss.reader.resources.icons.CopyLink
import dev.sasikanth.rss.reader.resources.icons.Download
import dev.sasikanth.rss.reader.resources.icons.OpenBrowser
import dev.sasikanth.rss.reader.resources.icons.Share
import dev.sasikanth.rss.reader.resources.icons.TwineIcons
import dev.sasikanth.rss.reader.share.LocalShareHandler
import dev.sasikanth.rss.reader.ui.AppTheme
import dev.sasikanth.rss.reader.utils.toClipEntry
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import twine.shared.generated.resources.Res
import twine.shared.generated.resources.downloadImage
import twine.shared.generated.resources.imageSaveFailed
import twine.shared.generated.resources.imageSavePermissionDenied
import twine.shared.generated.resources.imageSaved
import twine.shared.generated.resources.mediaMenuCopyLink
import twine.shared.generated.resources.mediaMenuDownloadVideo
import twine.shared.generated.resources.mediaMenuLinkCopied
import twine.shared.generated.resources.mediaMenuOpenVideo
import twine.shared.generated.resources.mediaMenuOpenYouTube
import twine.shared.generated.resources.mediaMenuShareImage
import twine.shared.generated.resources.mediaMenuShareLink

@Immutable
internal sealed interface ReaderMedia {
  val url: String

  data class Image(override val url: String) : ReaderMedia

  data class Video(override val url: String) : ReaderMedia
}

/** Called when the user long presses an image or a video in the reader. */
internal val LocalOnMediaLongPress = staticCompositionLocalOf<((ReaderMedia) -> Unit)?> { null }

@Composable
internal fun ReaderMediaMenu(media: ReaderMedia, onDismiss: () -> Unit) {
  val imageDownloader = LocalImageDownloader.current
  val platformContext = LocalPlatformContext.current
  val shareHandler = LocalShareHandler.current
  val clipboard = LocalClipboard.current
  val uriHandler = LocalUriHandler.current
  val snackbarHostState = LocalSnackbarHostState.current
  val coroutineScope = rememberCoroutineScope()
  val imageSavedMessage = stringResource(Res.string.imageSaved)
  val imageSaveFailedMessage = stringResource(Res.string.imageSaveFailed)
  val imageSavePermissionDeniedMessage = stringResource(Res.string.imageSavePermissionDenied)
  val linkCopiedMessage = stringResource(Res.string.mediaMenuLinkCopied)

  fun dismissThen(action: suspend () -> Unit) {
    onDismiss()
    coroutineScope.launch { action() }
  }

  ModalSheet(onDismissRequest = onDismiss) {
    when (media) {
      is ReaderMedia.Image -> {
        MediaMenuItem(
          icon = TwineIcons.Download,
          label = stringResource(Res.string.downloadImage),
        ) {
          dismissThen {
            val message =
              when (imageDownloader.download(media.url)) {
                ImageDownloadResult.Success -> imageSavedMessage
                ImageDownloadResult.PermissionDenied -> imageSavePermissionDeniedMessage
                ImageDownloadResult.Failure -> imageSaveFailedMessage
                ImageDownloadResult.Cancelled -> null
              }
            if (message != null) snackbarHostState.showSnackbar(message)
          }
        }
        MediaMenuItem(
          icon = TwineIcons.Share,
          label = stringResource(Res.string.mediaMenuShareImage),
        ) {
          dismissThen {
            if (!imageDownloader.share(media.url)) {
              shareHandler.share(media.url)
            }
          }
        }
      }
      is ReaderMedia.Video -> {
        val openLabel =
          if (UrlUtils.youTubeVideoId(media.url) != null) {
            stringResource(Res.string.mediaMenuOpenYouTube)
          } else {
            stringResource(Res.string.mediaMenuOpenVideo)
          }
        MediaMenuItem(icon = TwineIcons.OpenBrowser, label = openLabel) {
          dismissThen { runCatching { uriHandler.openUri(media.url) } }
        }
        // Direct video files can be saved; YouTube, Vimeo or PeerTube pages and streams can't.
        val provider = UrlUtils.videoProviderName(media.url)
        if (
          canDownloadVideos &&
            (provider == null || provider == "Video") &&
            !media.url.substringBefore('?').endsWith(".m3u8", ignoreCase = true)
        ) {
          MediaMenuItem(
            icon = TwineIcons.Download,
            label = stringResource(Res.string.mediaMenuDownloadVideo),
          ) {
            onDismiss()
            downloadVideo(platformContext, media.url)
          }
        }
        MediaMenuItem(
          icon = TwineIcons.Share,
          label = stringResource(Res.string.mediaMenuShareLink),
        ) {
          dismissThen { shareHandler.share(media.url) }
        }
      }
    }

    MediaMenuItem(
      icon = TwineIcons.CopyLink,
      label = stringResource(Res.string.mediaMenuCopyLink),
    ) {
      dismissThen {
        clipboard.setClipEntry(media.url.toClipEntry())
        snackbarHostState.showSnackbar(linkCopiedMessage)
      }
    }

    Spacer(Modifier.navigationBarsPadding().padding(bottom = 16.dp))
  }
}

@Composable
private fun MediaMenuItem(icon: ImageVector, label: String, onClick: () -> Unit) {
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .clickable(onClick = onClick)
        .padding(horizontal = 24.dp, vertical = 16.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = AppTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.size(24.dp),
    )
    Spacer(Modifier.width(16.dp))
    Text(
      text = label,
      style = MaterialTheme.typography.bodyLarge,
      color = AppTheme.colorScheme.onSurface,
    )
  }
}
