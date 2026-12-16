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

import co.touchlab.kermit.Logger
import com.google.android.gms.tasks.Task
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine

private const val UNDETERMINED_LANGUAGE = "und"

internal actual suspend fun translateToSpanish(
  texts: List<String>,
  languageSample: String,
): TranslationOutcome {
  if (looksSpanish(languageSample)) return TranslationOutcome.AlreadyInTargetLanguage

  return try {
    val languageTag =
      try {
        val languageIdentifier = LanguageIdentification.getClient()
        try {
          languageIdentifier.identifyLanguage(languageSample).await()
        } finally {
          languageIdentifier.close()
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Logger.e(e) { "Language identification failed, assuming English" }
        TranslateLanguage.ENGLISH
      }

    if (languageTag == UNDETERMINED_LANGUAGE) return TranslationOutcome.UnsupportedLanguage
    val sourceLanguage =
      TranslateLanguage.fromLanguageTag(languageTag)
        ?: return TranslationOutcome.UnsupportedLanguage
    if (sourceLanguage == TranslateLanguage.SPANISH) {
      return TranslationOutcome.AlreadyInTargetLanguage
    }

    val translator =
      Translation.getClient(
        TranslatorOptions.Builder()
          .setSourceLanguage(sourceLanguage)
          .setTargetLanguage(TranslateLanguage.SPANISH)
          .build()
      )
    try {
      translator.downloadModelIfNeeded(DownloadConditions.Builder().build()).await()
      TranslationOutcome.Translated(texts.map { text -> translator.translate(text).await() })
    } finally {
      translator.close()
    }
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    Logger.e(e) { "Article translation failed" }
    TranslationOutcome.Failed(reason = e.message ?: e::class.simpleName)
  }
}

private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { continuation ->
  addOnSuccessListener { result -> continuation.resume(result) }
  addOnFailureListener { exception -> continuation.resumeWithException(exception) }
  addOnCanceledListener { continuation.cancel() }
}
