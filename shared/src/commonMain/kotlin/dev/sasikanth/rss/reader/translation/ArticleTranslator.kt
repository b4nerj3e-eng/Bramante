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

internal sealed interface TranslationOutcome {
  data class Translated(val texts: List<String>) : TranslationOutcome

  data object AlreadyInTargetLanguage : TranslationOutcome

  data object UnsupportedLanguage : TranslationOutcome

  data object Unavailable : TranslationOutcome

  data class Failed(val reason: String?) : TranslationOutcome
}

private val spanishMarkers =
  setOf(
    "el",
    "la",
    "los",
    "las",
    "de",
    "del",
    "que",
    "y",
    "en",
    "un",
    "una",
    "por",
    "con",
    "para",
    "se",
    "es",
    "al",
    "lo",
    "como",
    "más",
    "su",
    "sus",
    "pero",
    "ha",
    "han",
    "este",
    "esta",
  )

private val wordRegex = Regex("""\p{L}+""")

/** Cheap check so Spanish articles never need the language model. */
internal fun looksSpanish(text: String): Boolean {
  val words = wordRegex.findAll(text.lowercase()).map { it.value }.toList()
  if (words.size < 4) return false
  val markers = words.count { it in spanishMarkers }
  return markers.toFloat() / words.size >= 0.15f
}

/**
 * Translates [texts] to Spanish on the device. [languageSample] is used to detect the source
 * language. Downloads the language model the first time it's needed.
 */
internal expect suspend fun translateToSpanish(
  texts: List<String>,
  languageSample: String,
): TranslationOutcome
