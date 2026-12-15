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

import kotlin.test.Test
import kotlin.test.assertEquals

class OfflineImageDownloaderTest {

  @Test
  fun extractImageUrls_findsImageSources() {
    val html =
      """<p>Hola</p><img class="a" src="https://example.com/a.jpg?w=1&amp;h=2"><IMG SRC='https://example.com/b.png' />"""

    assertEquals(
      listOf("https://example.com/a.jpg?w=1&h=2", "https://example.com/b.png"),
      extractImageUrls(html),
    )
  }

  @Test
  fun extractImageUrls_handlesEmptyContent() {
    assertEquals(emptyList(), extractImageUrls(null))
    assertEquals(emptyList(), extractImageUrls(""))
  }
}
