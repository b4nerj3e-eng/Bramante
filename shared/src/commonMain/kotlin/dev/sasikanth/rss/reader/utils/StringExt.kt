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

package dev.sasikanth.rss.reader.utils

import com.fleeksoft.ksoup.nodes.Entities
import kotlinx.serialization.json.Json

val String?.asJSString: String
  get() {
    val data = Json.encodeToString(this.orEmpty())
    return data
  }

private val lineBreakRegex = Regex("[\\r\\n]+")

fun String.removeLineBreaks(): String {
  return this.replace(lineBreakRegex, " ")
}

internal const val DEFAULT_DISPLAY_TEXT_MAX_LENGTH = 500

private const val ENTITY_GAP = "[\\s\\p{Z}\\p{Cf}]"

private val htmlEntityRegex =
  Regex(
    "($ENTITY_GAP?)[&\\uFF06\\uFE60](?:$ENTITY_GAP*amp;)*($ENTITY_GAP*)" +
      "(#\\d+|#[xX][0-9a-fA-F]+|[a-zA-Z][a-zA-Z0-9]*);"
  )

/**
 * Decodes HTML entities that are still left in feed text, which happens when a feed escapes them
 * more than once (for example `&amp;amp;oacute;` ends up as `&amp;oacute;` after parsing). Some
 * feeds also mangle them into `A& Ntilde;OS`, so stray spaces and casing are tolerated as long as
 * the name resolves to a known entity.
 */
fun String.decodeLeftoverHtmlEntities(): String {
  var decoded = this
  repeat(3) {
    if (!htmlEntityRegex.containsMatchIn(decoded)) return decoded
    val source = decoded
    decoded =
      htmlEntityRegex.replace(source) { match ->
        val (leading, innerSpace, name) = match.destructured
        val resolved = resolveHtmlEntity(name) ?: return@replace match.value
        val before = source.getOrNull(match.range.first - 1)
        val glued =
          innerSpace.isNotEmpty() && before?.isLetter() == true && resolved.all { it.isLetter() }
        if (glued) resolved else leading + resolved
      }
    if (decoded == source) return decoded
  }
  return decoded
}

private fun resolveHtmlEntity(name: String): String? {
  val candidates =
    if (name.startsWith("#")) {
      listOf(name)
    } else {
      listOf(name, name.lowercase().replaceFirstChar { it.uppercaseChar() }, name.lowercase())
        .distinct()
    }
  for (candidate in candidates) {
    val raw = "&$candidate;"
    val unescaped = Entities.unescape(raw)
    if (unescaped != raw) return unescaped
  }
  return null
}

fun String.truncateForDisplay(maxLength: Int = DEFAULT_DISPLAY_TEXT_MAX_LENGTH): String {
  val text = decodeLeftoverHtmlEntities()
  return text.truncateDecodedForDisplay(maxLength)
}

private fun String.truncateDecodedForDisplay(maxLength: Int): String {
  if (maxLength <= 0) return ""
  if (length <= maxLength) return this

  var endIndex = maxLength
  if (this[endIndex - 1].isHighSurrogate()) {
    endIndex--
  }
  val truncated = substring(0, endIndex).trimEnd()
  return if (truncated.isEmpty()) "" else "$truncated\u2026"
}
