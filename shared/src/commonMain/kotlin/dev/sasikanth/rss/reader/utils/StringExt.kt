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

private val htmlEntityRegex = Regex("&(#\\d+|#[xX][0-9a-fA-F]+|[a-zA-Z][a-zA-Z0-9]*);")

/**
 * Decodes HTML entities that are still left in feed text, which happens when a feed escapes them
 * twice (for example `&amp;oacute;` ends up as `&oacute;` after parsing).
 */
fun String.decodeLeftoverHtmlEntities(): String {
  var decoded = this
  repeat(2) {
    if (!htmlEntityRegex.containsMatchIn(decoded)) return decoded
    decoded = Entities.unescape(decoded)
  }
  return decoded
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
