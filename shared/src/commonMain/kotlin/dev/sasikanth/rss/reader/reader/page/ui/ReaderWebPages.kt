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
import androidx.compose.ui.graphics.Color

/** What the in-app web view is showing for each article, keyed by the article's link. */
internal object ReaderWebPages {

  /** The page currently shown, which differs from the article link after following a link. */
  val currentUrls = mutableStateMapOf<String, String>()

  /** The colour at the top of the page, used for the band behind the reader's top bar. */
  val pageColors = mutableStateMapOf<String, Color>()

  /** Articles whose web page the user asked to see translated to Spanish. */
  val translatedPages = mutableStateMapOf<String, Boolean>()

  /** Articles currently shown in the web view (their page exists, maybe off screen). */
  val webModeLinks = mutableStateMapOf<String, Boolean>()

  fun currentUrl(articleLink: String): String = currentUrls[articleLink] ?: articleLink
}
