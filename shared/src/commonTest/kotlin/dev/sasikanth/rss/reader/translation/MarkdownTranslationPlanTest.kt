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
package dev.sasikanth.rss.reader.translation

import kotlin.test.Test
import kotlin.test.assertEquals

class MarkdownTranslationPlanTest {

  @Test
  fun translatesTextAndKeepsMarkdownSyntax() {
    val markdown =
      """
      ## Hello world

      Read [the docs](https://example.com/docs) now.

      ![image](https://example.com/a.jpg)

      ```
      val code = 1
      ```
      - item one
      """
        .trimIndent()

    val plan = MarkdownTranslationPlan.create(markdown)

    assertEquals(listOf("Hello world", "Read [the docs] now.", "item one"), plan.texts)
    assertEquals(
      """
      ## HELLO WORLD

      READ [THE DOCS](https://example.com/docs) NOW.

      ![image](https://example.com/a.jpg)

      ```
      val code = 1
      ```
      - ITEM ONE
      """
        .trimIndent(),
      plan.rebuild(plan.texts.map { it.uppercase() }),
    )
  }

  @Test
  fun detectsSpanishText() {
    assertEquals(
      true,
      looksSpanish("El líder del PP ha reaccionado a la condena a 12 años de cárcel"),
    )
    assertEquals(false, looksSpanish("The leader of the party reacted to the sentence today"))
  }

  @Test
  fun dropsLinksWhenTranslationLosesBrackets() {
    val plan = MarkdownTranslationPlan.create("See [this](https://example.com) post")

    assertEquals("Mira esta entrada", plan.rebuild(listOf("Mira [esta entrada")))
  }
}
