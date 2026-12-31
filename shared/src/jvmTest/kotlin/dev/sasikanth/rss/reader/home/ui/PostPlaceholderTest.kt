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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.LaunchedEffect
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

  /**
   * Coming back after reading many articles, the list jumps to one that isn't loaded. With empty
   * placeholders it ended up somewhere else, after reloading other parts of the list.
   */
  @Test
  fun listStaysAtThePostItJumpsTo() {
    HomeViewMode.entries.forEach { viewMode ->
      listOf(96, 260, 500).forEach { target ->
        val result = jumpTo(target, viewMode)

        assertEquals(target, result.firstVisibleItemIndex, "$viewMode, post $target")
        assertTrue(
          result.refreshes <= 2,
          "$viewMode, post $target: loaded ${result.refreshes} times",
        )
      }
    }
  }

  @OptIn(ExperimentalCoroutinesApi::class, ExperimentalComposeUiApi::class)
  private fun jumpTo(target: Int, viewMode: HomeViewMode): Result = runBlocking {
    var refreshes = 0
    val pager =
      Pager(config = PagingConfig(pageSize = 20, enablePlaceholders = true, jumpThreshold = 60)) {
        PostsSource(onRefresh = { refreshes++ })
      }
    val dispatcher = coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
    Dispatchers.setMain(dispatcher)
    val listState = LazyListState()
    val scene =
      ImageComposeScene(width = 400, height = 800, coroutineContext = dispatcher) {
        val posts = pager.flow.collectAsLazyPagingItems()
        LaunchedEffect(posts.itemCount > 0) {
          if (posts.itemCount > 0) listState.scrollToItem(target)
        }
        LazyColumn(state = listState) {
          items(
            count = posts.itemCount,
            key = { index -> posts.peek(index)?.let { "post_$it" } ?: index },
          ) { index ->
            if (posts[index] == null) {
              PostPlaceholder(viewMode)
            } else {
              Spacer(Modifier.height(300.dp))
            }
          }
        }
      }
    try {
      repeat(60) { frame ->
        scene.render(frame * 16_000_000L)
        delay(4)
      }
      Result(listState.firstVisibleItemIndex, refreshes)
    } finally {
      scene.close()
      Dispatchers.resetMain()
    }
  }

  private class Result(val firstVisibleItemIndex: Int, val refreshes: Int)

  private class PostsSource(private val onRefresh: () -> Unit) : PagingSource<Int, Int>() {
    override val jumpingSupported = true

    override fun getRefreshKey(state: PagingState<Int, Int>): Int? =
      state.anchorPosition?.let { (it - state.config.initialLoadSize / 2).coerceAtLeast(0) }

    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, Int> {
      if (params is LoadParams.Refresh) onRefresh()
      val key = params.key ?: 0
      val from = if (params is LoadParams.Prepend) (key - params.loadSize).coerceAtLeast(0) else key
      val to =
        if (params is LoadParams.Prepend) key else (key + params.loadSize).coerceAtMost(POST_COUNT)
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
