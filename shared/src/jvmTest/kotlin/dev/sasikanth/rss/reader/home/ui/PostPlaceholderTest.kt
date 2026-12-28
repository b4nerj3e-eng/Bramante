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

package dev.sasikanth.rss.reader.home.ui

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingSource
import androidx.paging.PagingState
import androidx.paging.compose.collectAsLazyPagingItems
import dev.sasikanth.rss.reader.data.repository.HomeViewMode
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain

class PostPlaceholderTest {

  @Test
  fun listFarFromTheLoadedPostsSettles() {
    HomeViewMode.entries.forEach { viewMode ->
      val jumps = jumpsAfterOpeningFarFromTheTop { PostPlaceholder(viewMode) }

      assertTrue(jumps.first >= 1, "$viewMode: the posts on screen should have been loaded")
      assertEquals(0, jumps.second, "$viewMode: the list should have stopped jumping")
    }
  }

  @Test
  fun emptyPlaceholdersNeverSettle() {
    val jumps = jumpsAfterOpeningFarFromTheTop {}
    println("BRAMANTE empty placeholders: $jumps")
    assertTrue(jumps.second > 0)
  }

  /**
   * Opens a list of 700 posts at one that isn't loaded, as when coming back after reading many
   * articles. Returns the jumps to another part of the list at first, and once it should be still.
   */
  @OptIn(ExperimentalCoroutinesApi::class, ExperimentalComposeUiApi::class)
  private fun jumpsAfterOpeningFarFromTheTop(placeholder: @Composable () -> Unit): Pair<Int, Int> =
    runBlocking {
      var refreshes = 0
      val pager =
        Pager(config = PagingConfig(pageSize = 20, enablePlaceholders = true, jumpThreshold = 60)) {
          PostsSource(onRefresh = { refreshes++ })
        }
      val dispatcher = coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
      Dispatchers.setMain(dispatcher)
      val scene =
        ImageComposeScene(width = 400, height = 800, coroutineContext = dispatcher) {
          val posts = pager.flow.collectAsLazyPagingItems()
          if (posts.itemCount > 0) {
            LazyColumn(state = rememberLazyListState(initialFirstVisibleItemIndex = 96)) {
              items(count = posts.itemCount) { index ->
                if (posts[index] == null) placeholder() else Spacer(Modifier.height(220.dp))
              }
            }
          }
        }
      try {
        var time = 0L
        suspend fun runFrames(count: Int) {
          repeat(count) {
            scene.render(time)
            time += 16_000_000L
            delay(5)
          }
        }
        runFrames(60)
        // The first one is the initial load.
        val jumpsAtFirst = refreshes - 1
        runFrames(60)
        jumpsAtFirst to refreshes - 1 - jumpsAtFirst
      } finally {
        scene.close()
        Dispatchers.resetMain()
      }
    }

  private class PostsSource(private val onRefresh: () -> Unit) : PagingSource<Int, Int>() {
    override val jumpingSupported = true

    override fun getRefreshKey(state: PagingState<Int, Int>): Int? =
      state.anchorPosition?.let { (it - state.config.initialLoadSize / 2).coerceAtLeast(0) }

    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, Int> {
      if (params is LoadParams.Refresh) onRefresh()
      val key = params.key ?: 0
      val start = if (params is LoadParams.Prepend) key - params.loadSize else key
      val from = start.coerceAtLeast(0)
      val to = (start + params.loadSize).coerceAtMost(POST_COUNT)
      return LoadResult.Page(
        data = (from until to).toList(),
        prevKey = from.takeIf { it > 0 },
        nextKey = to.takeIf { it < POST_COUNT },
        itemsBefore = from,
        itemsAfter = POST_COUNT - to,
      )
    }
  }

  private companion object {
    const val POST_COUNT = 700
  }
}
