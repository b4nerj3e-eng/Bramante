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
package dev.sasikanth.rss.reader.offline

import co.touchlab.kermit.Logger
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.size.Size
import dev.sasikanth.rss.reader.data.repository.PostContentRepository
import dev.sasikanth.rss.reader.data.repository.SettingsRepository
import dev.sasikanth.rss.reader.data.repository.WidgetDataRepository
import dev.sasikanth.rss.reader.data.sync.SyncCoordinator
import dev.sasikanth.rss.reader.data.sync.SyncState
import dev.sasikanth.rss.reader.di.scopes.AppScope
import dev.sasikanth.rss.reader.initializers.Initializer
import dev.sasikanth.rss.reader.util.DispatchersProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.sync.Mutex
import me.tatarka.inject.annotations.Inject

/** Saves the images of the newest unread articles in the image disk cache for offline reading. */
@Inject
@AppScope
class OfflineImageDownloader(
  private val platformContext: PlatformContext,
  private val imageLoader: ImageLoader,
  private val settingsRepository: SettingsRepository,
  private val widgetDataRepository: WidgetDataRepository,
  private val postContentRepository: PostContentRepository,
  private val syncCoordinator: SyncCoordinator,
  dispatchersProvider: DispatchersProvider,
) {
  private val scope = CoroutineScope(SupervisorJob() + dispatchersProvider.io)
  private val mutex = Mutex()

  fun observeSyncs() {
    syncCoordinator.syncState
      .map { it is SyncState.Complete }
      .distinctUntilChanged()
      .drop(1)
      .filter { it }
      .onEach { downloadIfEnabled() }
      .launchIn(scope)
  }

  suspend fun downloadIfEnabled() {
    if (!settingsRepository.offlineImages.first()) return
    if (settingsRepository.offlineWifiOnly.first() && !platformContext.isOnUnmeteredNetwork()) {
      return
    }
    if (!mutex.tryLock()) return

    try {
      val posts = widgetDataRepository.unreadPostsBlocking(numberOfPosts = MAX_POSTS)
      val imageUrls = LinkedHashSet<String>()
      posts.forEach { post ->
        post.image?.let { imageUrls += it }
        val content = postContentRepository.postContent(post.id).firstOrNull()
        imageUrls += extractImageUrls(content?.feedContent)
        imageUrls += extractImageUrls(content?.articleContent)
      }

      imageUrls
        .filter { it.startsWith("http://") || it.startsWith("https://") }
        .take(MAX_IMAGES)
        .forEach { url ->
          val request =
            ImageRequest.Builder(platformContext)
              .data(url)
              .size(Size(PREFETCH_DECODE_SIZE, PREFETCH_DECODE_SIZE))
              .memoryCachePolicy(CachePolicy.DISABLED)
              .diskCachePolicy(CachePolicy.ENABLED)
              .build()
          imageLoader.execute(request)
        }
    } catch (e: Exception) {
      Logger.e(e) { "Offline image download failed" }
    } finally {
      mutex.unlock()
    }
  }

  private companion object {
    const val MAX_POSTS = 200
    const val MAX_IMAGES = 1500
    const val PREFETCH_DECODE_SIZE = 64
  }
}

private val imgSrcRegex =
  Regex("""<img\b[^>]*?\bsrc\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)

internal fun extractImageUrls(html: String?): List<String> {
  if (html.isNullOrBlank()) return emptyList()
  return imgSrcRegex.findAll(html).map { it.groupValues[1].trim().replace("&amp;", "&") }.toList()
}

@Inject
@AppScope
class OfflineImageDownloaderInitializer(private val downloader: OfflineImageDownloader) :
  Initializer {

  override fun initialize() {
    downloader.observeSyncs()
  }
}
