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

package dev.sasikanth.rss.reader.markdown

import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import com.mikepenz.markdown.annotator.DefaultAnnotatorSettings
import com.mikepenz.markdown.model.markdownAnnotator
import kotlin.test.Test
import kotlin.test.assertEquals
import org.intellij.markdown.flavours.gfm.GFMFlavourDescriptor
import org.intellij.markdown.parser.MarkdownParser

class MarkdownFindTest {

  private fun find(content: String, query: String): List<MarkdownFindMatch> {
    val root = MarkdownParser(GFMFlavourDescriptor()).buildMarkdownTreeFromString(content)
    return findInMarkdown(
      content = content,
      blocks = root.children,
      query = query,
      annotatorSettings =
        DefaultAnnotatorSettings(
          linkTextSpanStyle = TextLinkStyles(),
          codeSpanStyle = SpanStyle(),
          annotator = markdownAnnotator(),
          highlightSpanStyle = SpanStyle(),
        ),
    )
  }

  @Test
  fun occurrencesIgnoreCaseAndAccents() {
    assertEquals(listOf(0, 8), findOccurrences("Canción CANCION", "cancion"))
    assertEquals(listOf(0), findOccurrences("ESPAÑA", "espana"))
    assertEquals(listOf(0, 2), findOccurrences("aaaa", "aa"))
    assertEquals(emptyList(), findOccurrences("text", " "))
  }

  @Test
  fun matchesFollowTheReadingOrder() {
    val content =
      """
      |# The word
      |
      |A **wo**rd and another word.
      |
      |- item
      |- word
      |
      |> quoted word
      """
        .trimMargin()

    val matches = find(content, "word")

    assertEquals(listOf(0, 0, 1, 0, 0), matches.map { it.occurrence })
    assertEquals(matches.sortedBy { it.nodeOffset }, matches)
    assertEquals(matches.sortedBy { it.blockIndex }, matches)
  }

  @Test
  fun tablesAndCodeAreSearchedButLinkAddressesAreNot() {
    val content =
      """
      || a | word |
      || - | ---- |
      || b | word |
      |
      |```
      |val word = 1
      |```
      |
      |[text](https://example.com/word)
      """
        .trimMargin()

    assertEquals(3, find(content, "word").size)
  }

  @Test
  fun videosAreNotSearched() {
    val content = "```twine-video\n{\"src\":\"https://example.com/word\"}\n```"

    assertEquals(emptyList(), find(content, "word"))
  }
}
