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
import androidx.compose.runtime.Composable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingSource
import androidx.paging.PagingState
import androidx.paging.cachedIn
import androidx.paging.compose.collectAsLazyPagingItems
import dev.sasikanth.rss.reader.data.repository.HomeViewMode
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain

class PostPlaceholderTest {

  @Test
  fun matrix() {
    for (start in listOf(40, 96, 260, 500)) {
      for (loadMillis in listOf(5L, 40L)) {
        for (invalidate in listOf(false, true)) {
          val animate = true
          val empty = run(start, loadMillis, invalidate, animate) {}
          val sized =
            run(start, loadMillis, invalidate, animate) { PostPlaceholder(HomeViewMode.Default) }
          println("BRAMANTE start=$start load=$loadMillis marksRead=$invalidate")
          println("BRAMANTE    empty $empty")
          println("BRAMANTE    sized $sized")
        }
      }
    }
  }

  @OptIn(ExperimentalCoroutinesApi::class, ExperimentalComposeUiApi::class)
  private fun run(
    start: Int,
    loadMillis: Long,
    invalidate: Boolean,
    animate: Boolean,
    placeholder: @Composable () -> Unit,
  ): String = runBlocking {
    var refreshes = 0
    var source: PostsSource? = null
    var marked = 0
    val pager =
      Pager(config = PagingConfig(pageSize = 20, enablePlaceholders = true, jumpThreshold = 60)) {
        PostsSource(loadMillis, onRefresh = { refreshes++ }).also { source = it }
      }
    val dispatcher = coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
    val cacheScope =
      kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + dispatcher)
    val cached = pager.flow.cachedIn(cacheScope)
    Dispatchers.setMain(dispatcher)
    val state = androidx.compose.foundation.lazy.LazyListState(0)
    val scene =
      ImageComposeScene(width = 400, height = 800, coroutineContext = dispatcher) {
        val posts = cached.collectAsLazyPagingItems()
        androidx.compose.runtime.LaunchedEffect(posts.itemCount > 0) {
          if (posts.itemCount > 0) state.scrollToItem(start + 1, -60)
        }
        androidx.compose.runtime.LaunchedEffect(Unit) {
          if (!invalidate) return@LaunchedEffect
          // Posts that leave through the top are marked as read, which reloads the list.
          var previous = emptyMap<Any, Int>()
          androidx.compose.runtime
            .snapshotFlow { state.layoutInfo.visibleItemsInfo.associate { it.key to it.index } }
            .collect { visible ->
              val hidden =
                previous.filter {
                  it.key is String && it.key !in visible && it.value < state.firstVisibleItemIndex
                }
              previous = visible
              if (hidden.isNotEmpty()) {
                marked += hidden.size
                delay(100)
                source?.invalidate()
              }
            }
        }
        androidx.compose.ui.layout.LookaheadScope {
          LazyColumn(
            state = state,
            contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 200.dp),
          ) {
            item(key = "featured") { Spacer(Modifier) }
            items(count = posts.itemCount, key = { i -> posts.peek(i)?.let { "post_$it" } ?: i }) {
              index ->
              val modifier = if (animate) Modifier.animateItem() else Modifier
              val post = posts[index]
              if (post == null) placeholder() else Spacer(modifier.height((300 + post % 5 * 40).dp))
            }
          }
        }
      }
    try {
      var time = 0L
      val trace = mutableListOf<String>()
      val counts = mutableListOf<Int>()
      repeat(4) { round ->
        repeat(50) {
          scene.render(time)
          time += 16_000_000L
          delay(4)
          val now =
            "${state.firstVisibleItemIndex}/${state.layoutInfo.visibleItemsInfo.lastOrNull()?.index}"
          if (trace.lastOrNull() != now) trace += now
        }
        counts += refreshes
      }
      "refreshes=$counts marked=$marked positions=${trace.size} ${trace.takeLast(12)}"
    } finally {
      scene.close()
      cacheScope.coroutineContext[kotlinx.coroutines.Job]?.cancel()
      Dispatchers.resetMain()
    }
  }

  private class PostsSource(private val loadMillis: Long, private val onRefresh: () -> Unit) :
    PagingSource<Int, Int>() {
    override val jumpingSupported = true

    override fun getRefreshKey(state: PagingState<Int, Int>): Int? =
      state.anchorPosition?.let { (it - state.config.initialLoadSize / 2).coerceAtLeast(0) }

    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, Int> {
      if (params is LoadParams.Refresh) onRefresh()
      kotlinx.coroutines.withContext(Dispatchers.IO) { Thread.sleep(loadMillis) }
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
