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

import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf

/** What the in-app web view is showing for each article, keyed by the article's link. */
internal object ReaderWebPages {

  /** The page currently shown, which differs from the article link after following a link. */
  val currentUrls = mutableStateMapOf<String, String>()

  fun currentUrl(articleLink: String): String = currentUrls[articleLink] ?: articleLink

  /**
   * Whether a finger is on the web view. The page only follows the top bar while it isn't: moving
   * it under the finger would make the web view scroll by the same amount, which would toggle the
   * bars again and loop.
   */
  val isTouching = mutableStateOf(false)
}
