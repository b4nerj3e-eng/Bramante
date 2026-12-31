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
package dev.sasikanth.rss.reader.data.backup

import co.touchlab.kermit.Logger
import dev.sasikanth.rss.reader.data.repository.RssRepository
import dev.sasikanth.rss.reader.data.repository.SettingsRepository
import dev.sasikanth.rss.reader.di.scopes.AppScope
import dev.sasikanth.rss.reader.util.DispatchersProvider
import io.github.vinceglb.filekit.FileKit
import io.github.vinceglb.filekit.dialogs.FileKitType
import io.github.vinceglb.filekit.dialogs.openFilePicker
import io.github.vinceglb.filekit.dialogs.openFileSaver
import io.github.vinceglb.filekit.readBytes
import io.github.vinceglb.filekit.write
import kotlin.time.Clock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import me.tatarka.inject.annotations.Inject

sealed interface SettingsBackupResult {
  data object Cancelled : SettingsBackupResult

  data class Exported(val feedCount: Int) : SettingsBackupResult

  data class Imported(val feedCount: Int) : SettingsBackupResult

  data object Failed : SettingsBackupResult
}

class AutoSettingsBackup(val content: String, val hash: Int)

/**
 * Saves the app settings and the per feed preferences to a JSON file and restores them. Feeds are
 * matched by their link, so the backup keeps working after a reinstall or a fresh sync.
 */
@Inject
@AppScope
class SettingsBackupManager(
  private val settingsRepository: SettingsRepository,
  private val rssRepository: RssRepository,
  private val dispatchersProvider: DispatchersProvider,
) {

  private val json = Json { prettyPrint = true }

  suspend fun export(): SettingsBackupResult {
    return try {
      val (content, feedCount) = withContext(dispatchersProvider.io) { buildBackup() }
      val file =
        withContext(dispatchersProvider.main) {
          FileKit.openFileSaver(suggestedName = BACKUP_NAME, defaultExtension = BACKUP_EXTENSION)
        } ?: return SettingsBackupResult.Cancelled
      withContext(dispatchersProvider.io) { file.write(content.encodeToByteArray()) }
      SettingsBackupResult.Exported(feedCount)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Logger.e(e) { "Settings backup export failed" }
      SettingsBackupResult.Failed
    }
  }

  suspend fun import(): SettingsBackupResult {
    return try {
      val file =
        withContext(dispatchersProvider.main) { FileKit.openFilePicker(type = FileKitType.File()) }
          ?: return SettingsBackupResult.Cancelled
      val content = withContext(dispatchersProvider.io) { file.readBytes().decodeToString() }
      val feedCount = withContext(dispatchersProvider.io) { restoreBackup(content) }
      SettingsBackupResult.Imported(feedCount)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Logger.e(e) { "Settings backup import failed" }
      SettingsBackupResult.Failed
    }
  }

  /**
   * The backup to save on its own when the app leaves the screen, or null when there is nothing new
   * to save. A device without feeds is a fresh install, whose default settings aren't worth
   * keeping.
   *
   * @param force save even if nothing has changed since the last backup, because its file is gone.
   */
  suspend fun prepareAutoBackup(force: Boolean): AutoSettingsBackup? {
    if (!settingsRepository.autoBackup.first()) return null
    val (content, feedCount) = withContext(dispatchersProvider.io) { buildBackup() }
    if (feedCount == 0) return null
    val hash = content.hashCode()
    if (!force && hash == settingsRepository.autoBackupHash()) return null
    return AutoSettingsBackup(content = content, hash = hash)
  }

  suspend fun autoBackupSaved(backup: AutoSettingsBackup) {
    settingsRepository.autoBackupSaved(contentHash = backup.hash, savedAt = Clock.System.now())
  }

  private suspend fun buildBackup(): Pair<String, Int> {
    val preferences = settingsRepository.preferencesForBackup().entries.sortedBy { it.key }
    val webViewFeedIds = settingsRepository.webViewFeedIds.first()
    val translateFeedIds = settingsRepository.translateFeedIds.first()
    val feeds = rssRepository.allFeedsBlocking().filterNot { it.isDeleted }.sortedBy { it.link }

    val backup = buildJsonObject {
      put(KEY_VERSION, BACKUP_VERSION)
      put(
        KEY_PREFERENCES,
        buildJsonObject {
          preferences.forEach { (name, value) -> encodePreference(value)?.let { put(name, it) } }
        },
      )
      put(
        KEY_FEEDS,
        buildJsonArray {
          feeds.forEach { feed ->
            add(
              buildJsonObject {
                put(KEY_LINK, feed.link)
                put(KEY_ALWAYS_FETCH, feed.alwaysFetchSourceArticle)
                put(KEY_NOTIFICATIONS, feed.enableNotifications)
                put(KEY_HIDE_FROM_ALL, feed.hideFromAllFeeds)
                put(KEY_WEB_VIEW, feed.id in webViewFeedIds)
                put(KEY_TRANSLATE, feed.id in translateFeedIds)
              }
            )
          }
        },
      )
    }
    return json.encodeToString(JsonObject.serializer(), backup) to feeds.size
  }

  private suspend fun restoreBackup(content: String): Int {
    val backup = json.parseToJsonElement(content).jsonObject
    val preferences =
      backup[KEY_PREFERENCES]?.jsonObject.orEmpty().mapNotNull { (name, element) ->
        decodePreference(element)?.let { name to it }
      }
    settingsRepository.restorePreferencesFromBackup(preferences.toMap())

    val feedsByLink =
      rssRepository.allFeedsBlocking().filterNot { it.isDeleted }.associateBy { it.link }
    val webViewFeedIds = mutableSetOf<String>()
    val translateFeedIds = mutableSetOf<String>()
    var restoredFeeds = 0
    backup[KEY_FEEDS]?.jsonArray.orEmpty().forEach { element ->
      val entry = element.jsonObject
      val link = entry[KEY_LINK]?.jsonPrimitive?.contentOrNull ?: return@forEach
      val feed = feedsByLink[link] ?: return@forEach
      restoredFeeds++

      entry.boolean(KEY_ALWAYS_FETCH)?.let { value ->
        if (value != feed.alwaysFetchSourceArticle) {
          rssRepository.updateFeedAlwaysFetchSource(feed.id, value)
        }
      }
      entry.boolean(KEY_NOTIFICATIONS)?.let { value ->
        if (value != feed.enableNotifications) {
          rssRepository.updateFeedEnableNotifications(feed.id, value)
        }
      }
      entry.boolean(KEY_HIDE_FROM_ALL)?.let { value ->
        if (value != feed.hideFromAllFeeds) {
          rssRepository.updateFeedHideFromAllFeeds(feed.id, value)
        }
      }
      if (entry.boolean(KEY_WEB_VIEW) == true) webViewFeedIds += feed.id
      if (entry.boolean(KEY_TRANSLATE) == true) translateFeedIds += feed.id
    }
    settingsRepository.replaceFeedViewPreferences(webViewFeedIds, translateFeedIds)
    return restoredFeeds
  }

  private fun encodePreference(value: Any): JsonElement? =
    when (value) {
      is Boolean -> typed(TYPE_BOOLEAN, JsonPrimitive(value))
      is Int -> typed(TYPE_INT, JsonPrimitive(value))
      is Long -> typed(TYPE_LONG, JsonPrimitive(value))
      is Float -> typed(TYPE_FLOAT, JsonPrimitive(value))
      is String -> typed(TYPE_STRING, JsonPrimitive(value))
      is Set<*> ->
        typed(
          TYPE_STRING_SET,
          JsonArray(value.filterIsInstance<String>().sorted().map { JsonPrimitive(it) }),
        )
      else -> null
    }

  private fun typed(type: String, value: JsonElement) = buildJsonObject {
    put(KEY_TYPE, type)
    put(KEY_VALUE, value)
  }

  private fun decodePreference(element: JsonElement): Any? {
    val entry = element as? JsonObject ?: return null
    val type = entry[KEY_TYPE]?.jsonPrimitive?.contentOrNull ?: return null
    val value = entry[KEY_VALUE] ?: return null
    return when (type) {
      TYPE_BOOLEAN -> value.jsonPrimitive.booleanOrNull
      TYPE_INT -> value.jsonPrimitive.intOrNull
      TYPE_LONG -> value.jsonPrimitive.longOrNull
      TYPE_FLOAT -> value.jsonPrimitive.floatOrNull
      TYPE_STRING -> value.jsonPrimitive.contentOrNull
      TYPE_STRING_SET -> value.jsonArray.mapNotNull { it.jsonPrimitive.contentOrNull }.toSet()
      else -> null
    }
  }

  private fun JsonObject.boolean(key: String): Boolean? = this[key]?.jsonPrimitive?.booleanOrNull

  private companion object {
    const val BACKUP_NAME = "bramante_ajustes"
    const val BACKUP_EXTENSION = "json"
    const val BACKUP_VERSION = 1

    const val KEY_VERSION = "version"
    const val KEY_PREFERENCES = "preferences"
    const val KEY_FEEDS = "feeds"
    const val KEY_LINK = "link"
    const val KEY_ALWAYS_FETCH = "alwaysFetchFullArticle"
    const val KEY_NOTIFICATIONS = "notifications"
    const val KEY_HIDE_FROM_ALL = "hideFromAllFeeds"
    const val KEY_WEB_VIEW = "webView"
    const val KEY_TRANSLATE = "translate"
    const val KEY_TYPE = "type"
    const val KEY_VALUE = "value"

    const val TYPE_BOOLEAN = "boolean"
    const val TYPE_INT = "int"
    const val TYPE_LONG = "long"
    const val TYPE_FLOAT = "float"
    const val TYPE_STRING = "string"
    const val TYPE_STRING_SET = "stringSet"
  }
}
