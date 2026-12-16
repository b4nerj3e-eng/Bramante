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

private val linePrefixRegex = Regex("""^(\s*(?:#{1,6}\s+|>\s*|[-*+]\s+|\d+[.)]\s+)*)""")
private val linkTargetRegex = Regex("""\]\(([^)\s]*(?:\s+"[^"]*")?)\)""")

/**
 * Splits markdown into the pieces of text worth translating, leaving code, images, tables and
 * markdown syntax untouched, and puts the translated pieces back in place.
 */
internal class MarkdownTranslationPlan private constructor(private val lines: List<Line>) {

  val texts: List<String> = lines.filterIsInstance<Line.Translatable>().map { it.text }

  fun rebuild(translatedTexts: List<String>): String {
    require(translatedTexts.size == texts.size)
    var index = 0
    return lines.joinToString(separator = "\n") { line ->
      when (line) {
        is Line.Verbatim -> line.content
        is Line.Translatable -> {
          val translated = translatedTexts[index++]
          line.prefix + restoreLinks(translated, line.linkTargets)
        }
      }
    }
  }

  private sealed interface Line {
    data class Verbatim(val content: String) : Line

    data class Translatable(val prefix: String, val text: String, val linkTargets: List<String>) :
      Line
  }

  companion object {

    fun create(markdown: String): MarkdownTranslationPlan {
      var inCodeFence = false
      val lines =
        markdown.lines().map { line ->
          val trimmed = line.trimStart()
          when {
            trimmed.startsWith("```") || trimmed.startsWith("~~~") -> {
              inCodeFence = !inCodeFence
              Line.Verbatim(line)
            }
            inCodeFence ||
              line.isBlank() ||
              line.contains("![") ||
              trimmed.startsWith("|") ||
              trimmed.startsWith("<") ||
              line.startsWith("    ") ||
              line.startsWith("\t") -> Line.Verbatim(line)
            else -> {
              val prefix = linePrefixRegex.find(line)?.value.orEmpty()
              val rest = line.substring(prefix.length)
              val linkTargets = linkTargetRegex.findAll(rest).map { it.groupValues[1] }.toList()
              val text = rest.replace(linkTargetRegex, "]")
              if (text.none { it.isLetter() }) {
                Line.Verbatim(line)
              } else {
                Line.Translatable(prefix = prefix, text = text, linkTargets = linkTargets)
              }
            }
          }
        }
      return MarkdownTranslationPlan(lines)
    }

    private fun restoreLinks(translated: String, linkTargets: List<String>): String {
      if (linkTargets.isEmpty()) return translated
      val closingBrackets = translated.count { it == ']' }
      if (closingBrackets != linkTargets.size) {
        return translated.replace("[", "").replace("]", "")
      }

      var index = 0
      return buildString {
        translated.forEach { char ->
          append(char)
          if (char == ']') {
            append('(').append(linkTargets[index++]).append(')')
          }
        }
      }
    }
  }
}
